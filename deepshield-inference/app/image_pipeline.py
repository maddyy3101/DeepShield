"""Photo inference using the shared pretrained DFDC face classifier."""
from __future__ import annotations

import os
import shutil
import uuid
from pathlib import Path
from typing import Callable

import torch
from PIL import Image, ImageOps
from torchvision.transforms import v2

from .gradcam import GradCAM
from .model import DeepShieldModel
from .pipeline import VideoPipeline

MODEL_VERSION = "deepshield-image-dfdc-b7-v1"
MAX_IMAGE_BYTES = 50 * 1024 * 1024
MAX_IMAGE_PIXELS = 50_000_000
MAX_FACES = 5


class PhotoError(ValueError):
    status_code = 422


class NoFaceError(PhotoError):
    def __init__(self) -> None:
        super().__init__("No face detected in the image")


class FaceTooSmallError(PhotoError):
    def __init__(self) -> None:
        super().__init__("The face in the image is too small to analyse")


class DetectorWeightsError(PhotoError):
    status_code = 503

    def __init__(self) -> None:
        super().__init__("Detector weights not loaded")


class InvalidImageError(PhotoError):
    pass


def load_image(path: Path) -> Image.Image:
    try:
        with Image.open(path, formats=["JPEG", "PNG"]) as source:
            if source.width * source.height > MAX_IMAGE_PIXELS:
                raise InvalidImageError("Image exceeds 50 megapixels")
            source.seek(0)
            return ImageOps.exif_transpose(source).convert("RGB")
    except Image.DecompressionBombError as error:
        raise InvalidImageError("Image exceeds 50 megapixels") from error
    except (OSError, SyntaxError, ValueError) as error:
        if isinstance(error, InvalidImageError):
            raise
        raise InvalidImageError("Could not read the image") from error


def photo_artifact_scores(frames: torch.Tensor, denormalize: Callable[[torch.Tensor], torch.Tensor]) -> dict[str, float]:
    # Use the same spatial scale for the measurements at either classifier resolution.
    frames = v2.functional.resize(frames, [224, 224], antialias=True)
    red, green, blue = denormalize(frames).clamp(0, 1).unbind(dim=1)
    luminance = 0.2126 * red + 0.7152 * green + 0.0722 * blue
    lighting = (luminance.mean(dim=(1, 2)) - 0.5).abs().mean() * 2

    # The crop has a 20% margin on each side. Measure local brightness jumps
    # across the estimated boundary of the unpadded face region.
    start, end = 32, 192
    horizontal = (luminance[:, :, 1:] - luminance[:, :, :-1]).abs()
    vertical = (luminance[:, 1:, :] - luminance[:, :-1, :]).abs()
    edge_contrast = torch.stack([
        horizontal[:, start:end, start - 1], horizontal[:, start:end, end - 1],
        vertical[:, start - 1, start:end], vertical[:, end - 1, start:end],
    ]).mean()
    frequency = (DeepShieldModel.dct_energies(frames).mean() / 0.12).clamp(0, 1)
    return {"lighting": float(lighting), "blending": float(edge_contrast), "fft": float(frequency)}


class ImagePipeline:
    def __init__(self, video: VideoPipeline) -> None:
        self.video = video
        self.input_size = int(os.getenv("IMAGE_INPUT_SIZE", "224"))
        self.min_face_px = int(os.getenv("MIN_FACE_PX", "48"))
        self.threshold = float(os.getenv("IMAGE_FAKE_THRESHOLD", "0.5"))
        if min(self.input_size, self.min_face_px) <= 0 or not 0 <= self.threshold <= 1:
            raise ValueError("Invalid photo detector configuration")
        self.transform = video.transform if self.input_size == 224 else v2.Compose([
            v2.Resize((self.input_size, self.input_size), antialias=True),
            *video.transform.transforms[1:],
        ])

    def face_boxes(self, image: Image.Image) -> tuple[int, list[list[int]]]:
        boxes, probabilities = self.video.detector.detect(image)
        if boxes is None:
            raise NoFaceError()
        detected = []
        for box, probability in zip(boxes, probabilities, strict=True):
            if probability is None or not probability >= 0.9:
                continue
            left, top, right, bottom = box
            clipped = (max(0, left), max(0, top), min(image.width, right), min(image.height, bottom))
            detected.append((box, clipped))
        if not detected:
            raise NoFaceError()

        eligible = []
        for box, (left, top, right, bottom) in detected:
            width, height = right - left, bottom - top
            if min(width, height) >= self.min_face_px:
                eligible.append((width * height, box))
        if not eligible:
            raise FaceTooSmallError()

        crops = []
        for _, (left, top, right, bottom) in sorted(eligible, key=lambda face: face[0], reverse=True)[:MAX_FACES]:
            margin_x, margin_y = (right - left) * 0.2, (bottom - top) * 0.2
            crops.append([max(0, int(left - margin_x)), max(0, int(top - margin_y)),
                          min(image.width, int(right + margin_x)), min(image.height, int(bottom + margin_y))])
        return len(detected), crops

    def _prepare_photo(self, path: Path) -> tuple[Image.Image, int, list[list[int]], torch.Tensor]:
        image = load_image(path)
        detected, boxes = self.face_boxes(image)
        frames = torch.stack([self.transform(image.crop(tuple(box))) for box in boxes])
        return image, detected, boxes, frames

    def measure_photo(self, path: Path) -> dict[str, float]:
        _, _, _, frames = self._prepare_photo(path)
        return photo_artifact_scores(frames, self.video._denormalize)

    def analyze_image(self, path: Path, progress: Callable[[int, str], None] | None = None) -> dict:
        report = progress or (lambda _percent, _stage: None)
        model = self.video.model
        if not model.spatial.has_dfdc_head:
            raise DetectorWeightsError()

        report(30, "Detecting faces")
        image, detected, boxes, cpu_frames = self._prepare_photo(path)
        frames = cpu_frames.to(self.video.device)
        indices = list(range(len(boxes)))
        output_dir = self.video.heatmaps_dir / str(uuid.uuid4())

        # Both paths hook the same layer and work with the same model gradients.
        with self.video.model_lock, torch.enable_grad():
            cam = GradCAM(model.spatial.backbone.conv_head)
            try:
                report(60, "Running image classifier")
                model.zero_grad(set_to_none=True)
                logits, _ = model.score_faces(frames)
                scores = logits.detach().sigmoid().cpu().tolist()
                report(80, "Generating Grad-CAM heatmap")
                names = cam.render(frames, logits.sum(), indices, output_dir,
                                   indices, self.video._denormalize, prefix="face")
            except Exception:
                shutil.rmtree(output_dir, ignore_errors=True)
                raise
            finally:
                cam.close()
                model.zero_grad(set_to_none=True)
                if self.video.device.type == "mps":
                    torch.mps.empty_cache()

        report(95, "Compiling report")
        artifact_scores = photo_artifact_scores(cpu_frames, self.video._denormalize)
        fake_probability = max(scores)
        is_fake = fake_probability >= self.threshold
        return {
            "prediction": "FAKE" if is_fake else "REAL",
            "confidence": fake_probability if is_fake else 1 - fake_probability,
            "heatmapImages": [f"heatmaps/{output_dir.name}/{name}" for name in names],
            "suspiciousFrames": indices,
            "artifacts": {name: value >= 0.5 for name, value in artifact_scores.items()},
            "metrics": {
                "mediaType": "image", "facesDetected": detected, "facesAnalyzed": len(boxes),
                "inputSize": self.input_size, "threshold": self.threshold,
                "imageWidth": image.width, "imageHeight": image.height,
                "backboneSource": model.spatial.source, "binaryHeadSource": "dfdc-trained",
                "untrainedLayersUsed": False, "frameScores": dict(zip(map(str, indices), scores)),
                "faceBoxes": dict(zip(map(str, indices), boxes)), "artifactScores": artifact_scores,
            },
            "modelVersion": MODEL_VERSION,
        }
