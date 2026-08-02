"""Neural network modules for DeepShield inference."""
from __future__ import annotations

import logging
from pathlib import Path

import timm
import torch
from torch import Tensor, nn

LOGGER = logging.getLogger(__name__)
torch.manual_seed(42)


class SpatialEncoder(nn.Module):
    # Spatial backbone weights from Seferbekov, S., DFDC Deepfake Detection
    # Challenge 1st place solution, https://github.com/selimsef/dfdc_deepfake_challenge
    # (MIT License).
    # 224px input is deliberately used to keep local CPU inference practical; B7's
    # native 380px configuration can be enabled later for higher-cost inference.
    def __init__(self, checkpoint_path: Path) -> None:
        super().__init__()
        self.backbone = timm.create_model(
            "tf_efficientnet_b7_ns", pretrained=False, num_classes=0
        )
        self.source = "dfdc-effnet-b7"
        self._load_weights(checkpoint_path)
        channels = self.backbone.num_features
        self.reduce = nn.Linear(channels, 512)
        self.attention = nn.MultiheadAttention(512, num_heads=4, batch_first=True)
        self.norm = nn.LayerNorm(512)

    def _load_weights(self, checkpoint_path: Path) -> None:
        if checkpoint_path.exists():
            checkpoint = torch.load(checkpoint_path, map_location="cpu", weights_only=False)
            state_dict = checkpoint.get("state_dict", checkpoint)
            encoder_weights = {}
            for key, value in state_dict.items():
                stripped = key.removeprefix("module.")
                if stripped.startswith("encoder."):
                    encoder_weights[stripped.removeprefix("encoder.")] = value
            missing, unexpected = self.backbone.load_state_dict(encoder_weights, strict=False)
            LOGGER.info("Loaded DFDC B7 checkpoint; missing=%s unexpected=%s", missing, unexpected)
            if len(missing) > 4 or unexpected:
                LOGGER.warning("Unexpectedly incomplete DFDC checkpoint loading; inspect keys above")
            return

        # This downloads timm's ImageNet/noisy-student checkpoint if network is available.
        LOGGER.warning(
            "DFDC checkpoint absent at %s; falling back to ImageNet/noisy-student weights. "
            "This is weaker than the intended DFDC-fine-tuned backbone.", checkpoint_path
        )
        self.backbone = timm.create_model("tf_efficientnet_b7_ns", pretrained=True, num_classes=0)
        self.source = "imagenet-noisy-student-effnet-b7"

    def forward(self, frames: Tensor) -> tuple[Tensor, Tensor]:
        feature_maps = self.backbone.forward_features(frames)
        tokens = feature_maps.flatten(2).transpose(1, 2)
        tokens = self.reduce(tokens)
        attended, _ = self.attention(tokens, tokens, tokens, need_weights=False)
        embedding = self.norm(tokens + attended).mean(dim=1)
        return embedding, feature_maps


class FrequencyEncoder(nn.Module):
    """Randomly initialized encoder of one high-frequency DCT energy per 8x8 block."""
    def __init__(self, input_size: int = 784) -> None:
        super().__init__()
        self.network = nn.Sequential(
            nn.Linear(input_size, 512), nn.GELU(), nn.Dropout(0.1), nn.Linear(512, 256)
        )

    def forward(self, energies: Tensor) -> Tensor:
        return self.network(energies)


class TemporalFusion(nn.Module):
    """Randomly initialized sequence fusion and classification heads."""
    def __init__(self, dimension: int = 512) -> None:
        super().__init__()
        self.lstm = nn.LSTM(dimension, dimension // 2, num_layers=2, batch_first=True, bidirectional=True)
        layer = nn.TransformerEncoderLayer(d_model=dimension, nhead=4, batch_first=True, dropout=0.1)
        self.transformer = nn.TransformerEncoder(layer, num_layers=2)
        self.cls_token = nn.Parameter(torch.zeros(1, 1, dimension))
        nn.init.normal_(self.cls_token, std=0.02)
        self.binary_head = nn.Linear(dimension, 2)
        self.attribution_head = nn.Linear(dimension, 4)

    def forward(self, sequence: Tensor) -> tuple[Tensor, Tensor]:
        encoded, _ = self.lstm(sequence)
        cls = self.cls_token.expand(sequence.shape[0], -1, -1)
        pooled = self.transformer(torch.cat((cls, encoded), dim=1))[:, 0]
        return self.binary_head(pooled), self.attribution_head(pooled)


class DeepShieldModel(nn.Module):
    """DFDC spatial features plus untrained frequency, temporal, and output heads."""
    def __init__(self, checkpoint_path: Path) -> None:
        super().__init__()
        self.spatial = SpatialEncoder(checkpoint_path)
        self.frequency = FrequencyEncoder()
        self.fusion = nn.Linear(512 + 256, 512)
        self.temporal = TemporalFusion()

    @staticmethod
    def dct_energies(frames: Tensor) -> Tensor:
        # Luma approximation, 8x8 blocks, then mean absolute coefficients excluding low frequencies.
        gray = 0.299 * frames[:, 0] + 0.587 * frames[:, 1] + 0.114 * frames[:, 2]
        blocks = gray.unfold(1, 8, 8).unfold(2, 8, 8)
        positions = torch.arange(8, dtype=frames.dtype, device=frames.device)
        frequencies = positions[:, None]
        transform = torch.cos(torch.pi / 8 * (positions[None, :] + 0.5) * frequencies)
        transform[0] /= 8**0.5
        transform[1:] *= (2 / 8) ** 0.5
        dct = torch.einsum("ij,bxyjk,kl->bxyil", transform, blocks, transform.transpose(0, 1)).abs()
        mask = torch.ones((8, 8), dtype=torch.bool, device=frames.device)
        mask[:3, :3] = False
        return dct[..., mask].mean(dim=-1).flatten(1)

    def forward_with_details(self, frames: Tensor) -> tuple[Tensor, Tensor, Tensor, Tensor]:
        spatial, feature_maps = self.spatial(frames)
        frequencies = self.frequency(self.dct_energies(frames))
        sequence = self.fusion(torch.cat((spatial, frequencies), dim=1)).unsqueeze(0)
        binary, attribution = self.temporal(sequence)
        # Activation magnitude is only a selection heuristic, not a per-frame probability.
        scores = spatial.norm(dim=1)
        return binary, attribution, feature_maps, scores

    def forward(self, frames: Tensor) -> tuple[Tensor, Tensor, Tensor]:
        binary, attribution, maps, _ = self.forward_with_details(frames)
        return binary, attribution, maps
