"""Small, dependency-free Grad-CAM implementation."""
from __future__ import annotations

from pathlib import Path
from typing import Callable

import torch
import torch.nn.functional as F
from PIL import Image


class GradCAM:
    def __init__(self, target_layer: torch.nn.Module) -> None:
        self.activations: torch.Tensor | None = None
        self.gradients: torch.Tensor | None = None
        self._forward = target_layer.register_forward_hook(self._capture_activations)
        self._backward = target_layer.register_full_backward_hook(self._capture_gradients)

    def _capture_activations(self, _module, _inputs, output) -> None:
        self.activations = output

    def _capture_gradients(self, _module, _grad_inputs, grad_outputs) -> None:
        self.gradients = grad_outputs[0]

    def render(self, frames: torch.Tensor, fake_logit: torch.Tensor, indices: list[int], output_dir: Path,
               frame_numbers: list[int], denormalize: Callable[[torch.Tensor], torch.Tensor],
               prefix: str = "frame") -> list[str]:
        output_dir.mkdir(parents=True, exist_ok=True)
        fake_logit.backward(retain_graph=False)
        if self.activations is None or self.gradients is None:
            raise RuntimeError("Grad-CAM hooks did not capture a feature map")
        weights = self.gradients.mean(dim=(2, 3), keepdim=True)
        cam = F.relu((weights * self.activations).sum(dim=1, keepdim=True))
        cam = F.interpolate(cam, size=frames.shape[-2:], mode="bilinear", align_corners=False).squeeze(1)
        paths: list[str] = []
        for index in indices:
            item = cam[index]
            item = (item - item.min()) / (item.max() - item.min() + 1e-8)
            heat = Image.fromarray((item.detach().cpu().numpy() * 255).astype("uint8"))
            red = Image.new("RGB", heat.size, (255, 0, 0))
            base = denormalize(frames[index]).permute(1, 2, 0).detach().cpu().numpy()
            face = Image.fromarray((base.clip(0, 1) * 255).astype("uint8"))
            composited = Image.composite(red, face, heat)
            overlay = Image.blend(composited, face, 0.45)
            name = f"{prefix}_{frame_numbers[index]:04d}.png"
            # Keep the exact face crop used by the model beside its Grad-CAM
            # output.  The UI uses this for a genuine original/heatmap split,
            # rather than applying a visual effect to a placeholder image.
            face.save(output_dir / f"{prefix}_{frame_numbers[index]:04d}_original.png", "PNG")
            overlay.save(output_dir / name, "PNG")
            paths.append(name)
        return paths

    def close(self) -> None:
        self._forward.remove()
        self._backward.remove()
