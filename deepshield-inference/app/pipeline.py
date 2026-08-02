"""Video decoding, face cropping, model inference, and result assembly."""
from __future__ import annotations

import logging
import shutil
import tempfile
import uuid
from pathlib import Path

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


class VideoPipeline:
    def __init__(self, weights_path: Path, heatmaps_dir: Path) -> None:
        self.device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
        self.model = DeepShieldModel(weights_path).to(self.device).eval()
        self.heatmaps_dir = heatmaps_dir
        self.detector = MTCNN(keep_all=True, device=self.device)
        self.transform = v2.Compose([
            v2.Resize((224, 224), antialias=True), v2.ToImage(), v2.ToDtype(torch.float32, scale=True),
            v2.Normalize(mean=IMAGE_MEAN, std=IMAGE_STD),
        ])

    @staticmethod
    def _sample_indices(total: int) -> list[int]:
        if total <= 0:
            raise ValueError("Video contains no frames")
        step = max(1, total // 30)
        return list(range(0, total, step))[:30]

    def _read_frames(self, video_path: Path) -> tuple[list[np.ndarray], list[int]]:
        try:
            reader = decord.VideoReader(str(video_path))
            indices = self._sample_indices(len(reader))
            return [reader[index].asnumpy() for index in indices], indices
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
            return [np.asarray(Image.open(images[index]).convert("RGB")) for index in indices], indices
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

    def analyze(self, video_path: Path) -> dict:
        raw_frames, sampled_indices = self._read_frames(video_path)
        crops, frame_numbers = self._faces(raw_frames, sampled_indices)
        if not crops:
            raise ValueError("No faces detected in sampled video frames")
        frames = torch.stack(crops).to(self.device)
        cam = GradCAM(self.model.spatial.backbone.conv_head)
        try:
            self.model.zero_grad(set_to_none=True)
            binary, attribution, _maps, scores = self.model.forward_with_details(frames)
            probabilities = torch.softmax(binary[0], dim=0)
            prediction_index = int(probabilities.argmax().item())
            prediction = "FAKE" if prediction_index == 1 else "REAL"
            confidence = float(probabilities[prediction_index].item())
            top_count = min(5, len(frame_numbers))
            selected = torch.topk(scores, top_count).indices.detach().cpu().tolist()
            selected.sort()
            request_id = str(uuid.uuid4())
            names = cam.render(
                frames, binary[0, 1], selected, self.heatmaps_dir / request_id,
                frame_numbers, self._denormalize,
            )
            # TODO: replace with dedicated per-artifact classifiers once trained.
            fake = prediction == "FAKE"
            frequency_energy = float(self.model.dct_energies(frames).mean().detach().cpu())
            return {
                "prediction": prediction,
                "confidence": confidence,
                "heatmapImages": [f"heatmaps/{request_id}/{name}" for name in names],
                "suspiciousFrames": [frame_numbers[index] for index in selected],
                "artifacts": {"lighting": fake, "blending": fake, "eyeBlink": fake, "headPose": fake,
                              "fft": frequency_energy > 0.08},
                "metrics": {"framesAnalyzed": len(raw_frames), "facesDetected": len(crops),
                            "backboneSource": self.model.spatial.source, "headsUntrained": True},
                "modelVersion": MODEL_VERSION,
            }
        finally:
            cam.close()
