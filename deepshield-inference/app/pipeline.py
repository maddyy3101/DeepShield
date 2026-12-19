"""Video decoding, face cropping, model inference, and result assembly."""
from __future__ import annotations

import logging
import math
import shutil
import tempfile
import uuid
from pathlib import Path
from threading import Lock
from typing import Callable

import decord
import ffmpeg
import numpy as np
import torch
from facenet_pytorch import MTCNN
from PIL import Image
from torchvision.transforms import v2

from .gradcam import GradCAM
from .model import DeepShieldModel

LOGGER = logging.getLogger(__name__)
MODEL_VERSION = "deepshield-v0-pretrained-backbone"
IMAGE_MEAN = (0.485, 0.456, 0.406)
IMAGE_STD = (0.229, 0.224, 0.225)
MAX_SAMPLED_FRAMES = 8


class VideoPipeline:
    def __init__(self, weights_path: Path, heatmaps_dir: Path) -> None:
        self.model_lock = Lock()
        self.device = torch.device("cuda" if torch.cuda.is_available() else "mps" if torch.backends.mps.is_available() else "cpu")
        self.model = DeepShieldModel(weights_path).to(self.device).eval()
        self.heatmaps_dir = heatmaps_dir
        self.detector = MTCNN(keep_all=True, device=torch.device("cpu"))
        self.transform = v2.Compose([
            v2.Resize((224, 224), antialias=True), v2.ToImage(), v2.ToDtype(torch.float32, scale=True),
            v2.Normalize(mean=IMAGE_MEAN, std=IMAGE_STD),
        ])

    @staticmethod
    def _sample_indices(total: int) -> list[int]:
        if total <= 0:
            raise ValueError("Video contains no frames")
        step = max(1, total // MAX_SAMPLED_FRAMES)
        return list(range(0, total, step))[:MAX_SAMPLED_FRAMES]

    def _read_frames(self, video_path: Path) -> tuple[list[np.ndarray], list[int], dict[str, int | float]]:
        try:
            reader = decord.VideoReader(str(video_path))
            count = len(reader)
            indices = self._sample_indices(count)
            frames = [reader[index].asnumpy() for index in indices]
            video_info: dict[str, int | float] = {"frameCount": count}
            try:
                fps = float(reader.get_avg_fps())
                if math.isfinite(fps) and fps > 0:
                    video_info["fps"] = fps
            except Exception:
                LOGGER.debug("Average frame rate unavailable", exc_info=True)
            try:
                timestamps = reader.get_frame_timestamp([0, count - 1])
                duration = float(timestamps[-1][1]) - float(timestamps[0][0])
                if math.isfinite(duration) and duration > 0:
                    video_info["durationSec"] = duration
            except Exception:
                LOGGER.debug("Video timestamps unavailable", exc_info=True)
            return frames, indices, video_info
        except Exception as error:
            LOGGER.warning("decord could not read %s (%s); trying ffmpeg fallback", video_path, error)
        extracted = Path(tempfile.mkdtemp(prefix="deepshield-frames-"))
        try:
            (
                ffmpeg.input(str(video_path))
                .output(str(extracted / "frame_%06d.png"), vsync=0)
                .overwrite_output().run(quiet=True)
            )
            images = sorted(extracted.glob("frame_*.png"))
            indices = self._sample_indices(len(images))
            return ([np.asarray(Image.open(images[index]).convert("RGB")) for index in indices],
                    indices, {"frameCount": len(images)})
        finally:
            shutil.rmtree(extracted, ignore_errors=True)

    def _faces(self, frames: list[np.ndarray], original_indices: list[int]) -> tuple[list[torch.Tensor], list[int]]:
        crops: list[torch.Tensor] = []
        frame_numbers: list[int] = []
        for frame, number in zip(frames, original_indices, strict=True):
            image = Image.fromarray(frame).convert("RGB")
            boxes, probabilities = self.detector.detect(image)
            if boxes is None:
                continue
            valid = [(box, probability) for box, probability in zip(boxes, probabilities, strict=True)
                     if probability is not None]
            if not valid:
                continue
            box, _ = max(valid, key=lambda candidate: max(0, candidate[0][2] - candidate[0][0]) * max(0, candidate[0][3] - candidate[0][1]))
            left, top, right, bottom = box
            margin_x, margin_y = (right - left) * 0.2, (bottom - top) * 0.2
            crop_box = (max(0, int(left - margin_x)), max(0, int(top - margin_y)),
                        min(image.width, int(right + margin_x)), min(image.height, int(bottom + margin_y)))
            if crop_box[2] <= crop_box[0] or crop_box[3] <= crop_box[1]:
                continue
            crops.append(self.transform(image.crop(crop_box)))
            frame_numbers.append(number)
        return crops, frame_numbers

    @staticmethod
    def _denormalize(frame: torch.Tensor) -> torch.Tensor:
        mean = torch.tensor(IMAGE_MEAN, device=frame.device).view(3, 1, 1)
        std = torch.tensor(IMAGE_STD, device=frame.device).view(3, 1, 1)
        return frame * std + mean

    @staticmethod
    def _bounded(value: float) -> float:
        return float(max(0.0, min(1.0, value)))

    def analyze(self, video_path: Path, progress: Callable[[int, str], None] | None = None) -> dict:
        report = progress or (lambda _p, _s: None)
        report(10, "Extracting frames")
        raw_frames, sampled_indices, video_info = self._read_frames(video_path)
        video_info["height"], video_info["width"] = raw_frames[0].shape[:2]
        report(30, "Detecting faces")
        crops, frame_numbers = self._faces(raw_frames, sampled_indices)
        if not crops:
            raise ValueError("No faces detected in sampled video frames")
        cpu_frames = torch.stack(crops)
        with self.model_lock:
            result = self._analyze_crops(cpu_frames, frame_numbers, len(raw_frames), report)
        result["metrics"]["videoInfo"] = video_info
        return result

    def _analyze_crops(self, cpu_frames: torch.Tensor, frame_numbers: list[int], frame_count: int,
                       report: Callable[[int, str], None]) -> dict:
        report(45, "Computing frequency features")
        dct_by_frame = self.model.dct_energies(cpu_frames).detach().cpu()
        frequency_energy = float(dct_by_frame.mean())
        frames = cpu_frames.to(self.device)
        cam = GradCAM(self.model.spatial.backbone.conv_head)
        try:
            report(60, "Running DFDC classifier")
            self.model.zero_grad(set_to_none=True)
            binary, attribution, _maps, scores = self.model.forward_with_details(frames)
            probabilities = torch.softmax(binary[0], dim=0)
            prediction_index = int(probabilities.argmax().item())
            prediction = "FAKE" if prediction_index == 1 else "REAL"
            confidence = float(probabilities[prediction_index].item())
            frame_scores = scores.detach().cpu().tolist()
            # These are deterministic visual signals from the analysed crops.
            # They are deliberately kept separate from the trained DFDC binary
            # confidence: the repository does not contain trained classifiers
            # for each named artifact.
            rgb = self._denormalize(cpu_frames).clamp(0, 1)
            luminance = (rgb[:, 0] * 0.2126 + rgb[:, 1] * 0.7152 + rgb[:, 2] * 0.0722).mean(dim=(1, 2))
            lighting_signal = self._bounded(float((luminance - 0.5).abs().mean() * 2))
            frequency_signal = self._bounded(frequency_energy / 0.12)
            temporal_signal = self._bounded(float(torch.tensor(frame_scores).std(unbiased=False)) * 3)
            model_signal = self._bounded(float(torch.tensor(frame_scores).mean()))
            artifact_scores = {
                "lighting": lighting_signal,
                "blending": self._bounded(0.6 * frequency_signal + 0.4 * temporal_signal),
                "eyeBlink": temporal_signal,
                "headPose": self._bounded(float(luminance.std(unbiased=False)) * 4),
                "fft": frequency_signal,
            }
            top_count = min(5, len(frame_numbers))
            selected = torch.topk(scores, top_count).indices.detach().cpu().tolist()
            selected.sort()
            request_id = str(uuid.uuid4())
            report(80, "Generating Grad-CAM heatmaps")
            names = cam.render(
                frames, binary[0, 1], selected, self.heatmaps_dir / request_id,
                frame_numbers, self._denormalize,
            )
            report(95, "Compiling result")
            return {
                "prediction": prediction,
                "confidence": confidence,
                "heatmapImages": [f"heatmaps/{request_id}/{name}" for name in names],
                "suspiciousFrames": [frame_numbers[index] for index in selected],
                "artifacts": {name: value >= 0.5 for name, value in artifact_scores.items()},
                "metrics": {"framesAnalyzed": frame_count, "facesDetected": len(frame_numbers),
                            "backboneSource": self.model.spatial.source,
                            "binaryHeadSource": "dfdc-trained" if self.model.spatial.has_dfdc_head else "untrained",
                            "headsUntrained": True,
                            "artifactScores": artifact_scores,
                            "frameScores": {str(frame_numbers[index]): float(frame_scores[index]) for index in selected},
                            "modelSignal": model_signal},
                "modelVersion": MODEL_VERSION,
            }
        finally:
            cam.close()
            if self.device.type == "mps": torch.mps.empty_cache()
