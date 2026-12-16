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
        self.dfdc_head = nn.Linear(self.backbone.num_features, 1)
        self.has_dfdc_head = False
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
                if stripped.startswith("encoder.") and not stripped.startswith("encoder.classifier."):
                    encoder_weights[stripped.removeprefix("encoder.")] = value
            missing, unexpected = self.backbone.load_state_dict(encoder_weights, strict=False)
            LOGGER.info("Loaded DFDC B7 checkpoint; missing=%s unexpected=%s", missing, unexpected)
            if len(missing) > 4 or unexpected:
                LOGGER.warning("Unexpectedly incomplete DFDC checkpoint loading; inspect keys above")
            fc_weights = {key.removeprefix("module.fc."): value for key, value in state_dict.items()
                          if key.removeprefix("module.") in {"fc.weight", "fc.bias"}}
            missing_fc, unexpected_fc = self.dfdc_head.load_state_dict(fc_weights, strict=False)
            self.has_dfdc_head = not missing_fc and not unexpected_fc
            if not self.has_dfdc_head:
                LOGGER.warning("DFDC classifier head was not loaded; using untrained binary head")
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

    def pretrained_fake_logits(self, feature_maps: Tensor) -> Tensor:
        return self.dfdc_head(feature_maps.mean(dim=(2, 3))).squeeze(1)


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

    def score_faces(self, frames: Tensor) -> tuple[Tensor, Tensor]:
        feature_maps = self.spatial.backbone.forward_features(frames)
        return self.spatial.pretrained_fake_logits(feature_maps), feature_maps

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
        untrained_binary, attribution = self.temporal(sequence)
        if self.spatial.has_dfdc_head:
            frame_logits = self.spatial.pretrained_fake_logits(feature_maps)
            fake_logit = frame_logits.mean().view(1)
            binary = torch.stack((torch.zeros_like(fake_logit), fake_logit), dim=1)
            scores = frame_logits.sigmoid()
        else:
            binary = untrained_binary
            scores = spatial.norm(dim=1)
        return binary, attribution, feature_maps, scores

    def forward(self, frames: Tensor) -> tuple[Tensor, Tensor, Tensor]:
        binary, attribution, maps, _ = self.forward_with_details(frames)
        return binary, attribution, maps
