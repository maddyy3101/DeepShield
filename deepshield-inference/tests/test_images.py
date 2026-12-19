from io import BytesIO
from threading import Lock
from types import SimpleNamespace

import pytest
import torch
from fastapi.testclient import TestClient
from PIL import Image
from torch import nn
from torchvision.transforms import v2

from app import main
from app.image_pipeline import (
    FaceTooSmallError, ImagePipeline, InvalidImageError,
    NoFaceError, load_image,
)
from app.model import DeepShieldModel, SpatialEncoder


class TinyBackbone(nn.Module):
    def __init__(self):
        super().__init__()
        self.conv_head = nn.Conv2d(3, 1, 1)

    def forward_features(self, frames):
        return self.conv_head(frames)


@pytest.fixture
def photo(tmp_path):
    path = tmp_path / "photo.png"
    Image.new("RGBA", (400, 400)).save(path)
    return path


@pytest.fixture
def shared(tmp_path, monkeypatch):
    for key in ("IMAGE_INPUT_SIZE", "MIN_FACE_PX", "IMAGE_FAKE_THRESHOLD"):
        monkeypatch.delenv(key, raising=False)
    model = DeepShieldModel.__new__(DeepShieldModel)
    nn.Module.__init__(model)
    model.spatial = SpatialEncoder.__new__(SpatialEncoder)
    nn.Module.__init__(model.spatial)
    model.spatial.backbone = TinyBackbone()
    model.spatial.dfdc_head = nn.Linear(1, 1)
    model.spatial.has_dfdc_head = True
    model.spatial.source = "test"
    detector = SimpleNamespace(detect=lambda _: ([[30, 30, 110, 110]], [0.95]))
    return SimpleNamespace(
        model=model, transform=v2.Compose([v2.Resize((224, 224)), v2.ToImage(),
                                          v2.ToDtype(torch.float32, scale=True)]),
        detector=detector, model_lock=Lock(), device=torch.device("cpu"),
        heatmaps_dir=tmp_path, _denormalize=lambda frame: frame,
    )


@pytest.mark.parametrize("logits,prediction,confidence", [
    ([-2, 2], "FAKE", 0.880797),
    ([-2, 0], "FAKE", 0.5),
    ([-2, -1], "REAL", 0.731059),
])
def test_verdict_and_heatmaps(photo, shared, monkeypatch, logits, prediction, confidence):
    monkeypatch.setenv("IMAGE_INPUT_SIZE", "64")
    shared.detector.detect = lambda _: ([[20, 20, 100, 100], [200, 200, 300, 300]], [0.95, 0.96])
    score = shared.model.score_faces
    shared.model.score_faces = lambda frames: (score(frames)[0] * 0 + torch.tensor(logits), None)
    result = ImagePipeline(shared).analyze_image(photo)
    assert result["prediction"] == prediction
    assert result["confidence"] == pytest.approx(confidence, abs=1e-6)
    assert set(result["artifacts"]) == {"lighting", "blending", "fft"}
    assert result["metrics"]["artifactScores"] == pytest.approx({"lighting": 1, "blending": 0, "fft": 0})
    assert result["suspiciousFrames"] == [0, 1]
    assert result["metrics"]["faceBoxes"]["0"] == [180, 180, 320, 320]
    for index, name in enumerate(result["heatmapImages"]):
        overlay = shared.heatmaps_dir / name.removeprefix("heatmaps/")
        assert overlay.name == f"face_{index:04d}.png"
        assert overlay.is_file()
        assert overlay.with_name(overlay.stem + "_original.png").is_file()


def test_score_faces_shape(shared):
    logits, maps = shared.model.score_faces(torch.rand(3, 3, 12, 12))
    assert logits.shape == (3,)
    assert maps.shape == (3, 1, 12, 12)


def test_detection_errors_and_face_limit(photo, shared):
    image = load_image(photo)
    pipeline = ImagePipeline(shared)
    shared.detector.detect = lambda _: (None, None)
    with pytest.raises(NoFaceError):
        pipeline.face_boxes(image)
    shared.detector.detect = lambda _: ([[0, 0, 80, 80]], [0.89])
    with pytest.raises(NoFaceError):
        pipeline.face_boxes(image)
    shared.detector.detect = lambda _: ([[0, 0, 47, 60]], [0.9])
    with pytest.raises(FaceTooSmallError):
        pipeline.face_boxes(image)
    shared.detector.detect = lambda _: ([[0, 0, n, n] for n in range(50, 110, 10)], [0.9] * 6)
    detected, boxes = pipeline.face_boxes(image)
    assert detected == 6
    assert [box[2] for box in boxes] == [120, 108, 96, 84, 72]


def test_loading(photo, tmp_path, monkeypatch):
    assert load_image(photo).mode == "RGB"
    rotated = tmp_path / "rotated.jpg"
    orientation = Image.Exif()
    orientation[274] = 6
    Image.new("RGB", (12, 20)).save(rotated, exif=orientation)
    assert load_image(rotated).size == (20, 12)
    multi = tmp_path / "animated.png"
    Image.new("RGB", (5, 5), "red").save(
        multi, save_all=True, append_images=[Image.new("RGB", (5, 5), "blue")])
    assert load_image(multi).getpixel((0, 0)) == (255, 0, 0)
    corrupt = tmp_path / "broken.png"
    corrupt.write_bytes(b"\x89PNG\r\n\x1a\n")
    with pytest.raises(InvalidImageError, match="Could not read"):
        load_image(corrupt)
    monkeypatch.setattr("app.image_pipeline.MAX_IMAGE_PIXELS", 100)
    with pytest.raises(InvalidImageError, match="50 megapixels"):
        load_image(photo)


@pytest.mark.parametrize("kind,status,message", [
    ("JPEG", 200, None), ("PNG", 200, None), ("oversized", 413, "Image exceeds 50 MB"),
    ("text", 415, "Only JPG and PNG images are supported"),
    ("no-face", 422, "No face detected in the image"),
    ("too-small", 422, "The face in the image is too small to analyse"),
    ("missing-weights", 503, "Detector weights not loaded"),
])
def test_endpoint(shared, monkeypatch, kind, status, message):
    payload = BytesIO()
    Image.new("RGB", (400, 400)).save(payload, format="JPEG" if kind == "JPEG" else "PNG")
    data = payload.getvalue()
    monkeypatch.setenv("IMAGE_INPUT_SIZE", "64")
    monkeypatch.setattr(main, "VideoPipeline", lambda *_: shared)
    if kind == "oversized":
        monkeypatch.setattr(main, "MAX_IMAGE_BYTES", len(data) - 1)
    if kind == "text":
        data = b"notes"
    if kind == "no-face":
        shared.detector.detect = lambda _: (None, None)
    if kind == "too-small":
        shared.detector.detect = lambda _: ([[0, 0, 40, 40]], [0.99])
    if kind == "missing-weights":
        shared.model.spatial.has_dfdc_head = False
    with TestClient(main.app) as client:
        assert client.get("/health").json()["dfdcHeadLoaded"] is (kind != "missing-weights")
        response = client.post("/api/analyze-image", files={"imageFile": ("upload.jpg", data)},
                               headers={"X-Inference-Request-Id": "photo-test"})
        assert response.status_code == status
        progress = client.get("/api/progress/photo-test").json()
        assert progress["percent"] == 100
        if message:
            assert response.json()["detail"] == message
            assert progress["failed"] is True
        else:
            assert set(response.json()["artifacts"]) == {"lighting", "blending", "fft"}
            assert progress["stage"] == "Complete"


def test_measures_older_photo_without_classifier(photo, shared, monkeypatch):
    shared.model.spatial.has_dfdc_head = False
    monkeypatch.setattr(main, "VideoPipeline", lambda *args: shared)
    with TestClient(main.app) as client:
        with photo.open("rb") as upload:
            response = client.post("/api/image-metrics", files={"imageFile": ("photo.png", upload, "image/png")})

    assert response.status_code == 200
    assert response.json()["artifactScores"] == pytest.approx({"lighting": 1, "blending": 0, "fft": 0})
    assert not list(shared.heatmaps_dir.glob("*/face_*.png"))


@pytest.mark.parametrize("method,path", [
    ("POST", "/api/analyze"), ("POST", "/api/analyze-image"),
    ("POST", "/api/image-metrics"), ("GET", "/api/progress/request"),
])
def test_inference_endpoints_require_configured_key(shared, monkeypatch, method, path):
    monkeypatch.setenv("INFERENCE_API_KEY", "test-internal-key")
    monkeypatch.setattr(main, "VideoPipeline", lambda *_: shared)
    accepted_status = 200 if method == "GET" else 422
    with TestClient(main.app) as client:
        assert client.get("/health").status_code == 200
        assert client.request(method, path).status_code == 401
        assert client.request(method, path, headers={"X-Internal-Key": "incorrect"}).status_code == 401
        assert client.request(method, path, headers={"X-Internal-Key": "test-internal-key"}).status_code == accepted_status


def test_key_is_optional_in_local_development(shared, monkeypatch, caplog):
    monkeypatch.delenv("INFERENCE_API_KEY", raising=False)
    monkeypatch.setattr(main, "VideoPipeline", lambda *_: shared)
    with TestClient(main.app) as client:
        assert client.get("/api/progress/request").status_code == 200
    assert "INFERENCE_API_KEY is unset" in caplog.text


def test_inference_does_not_serve_saved_images(shared, monkeypatch, tmp_path):
    images = tmp_path / "heatmaps"
    images.mkdir()
    Image.new("RGB", (1, 1)).save(images / "saved.png")
    monkeypatch.setattr(main, "HEATMAPS", images)
    monkeypatch.setattr(main, "VideoPipeline", lambda *_: shared)
    with TestClient(main.app) as client:
        assert client.get("/heatmaps/saved.png").status_code == 404
    assert not any(route.path == "/heatmaps" for route in main.app.routes)
