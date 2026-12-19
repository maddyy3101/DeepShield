"""FastAPI entry point for DeepShield inference."""
from __future__ import annotations

import logging
import os
import secrets
import shutil
import tempfile
import time
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import Depends, FastAPI, File, Header, HTTPException, Request, UploadFile
from fastapi.concurrency import run_in_threadpool
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

from .image_pipeline import MAX_IMAGE_BYTES, ImagePipeline, PhotoError
from .pipeline import MODEL_VERSION, VideoPipeline

logging.basicConfig(level=logging.INFO)
LOGGER = logging.getLogger(__name__)
ROOT = Path(__file__).resolve().parents[1]
HEATMAPS = ROOT / "heatmaps"
WEIGHTS = ROOT / "weights" / "final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23"
HEATMAPS.mkdir(parents=True, exist_ok=True)


class Artifacts(BaseModel):
    lighting: bool
    blending: bool
    eyeBlink: bool
    headPose: bool
    fft: bool


class AnalysisResponse(BaseModel):
    prediction: str
    confidence: float
    heatmapImages: list[str]
    suspiciousFrames: list[int]
    artifacts: Artifacts
    metrics: dict[str, object]
    modelVersion: str


class ImageAnalysisResponse(AnalysisResponse):
    artifacts: dict[str, bool]


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.internal_key = os.getenv("INFERENCE_API_KEY", "").encode("utf-8")
    if not app.state.internal_key:
        LOGGER.warning("INFERENCE_API_KEY is unset. Inference endpoints are open to reachable clients.")
    HEATMAPS.mkdir(parents=True, exist_ok=True)
    app.state.pipeline = VideoPipeline(WEIGHTS, HEATMAPS)
    app.state.image_pipeline = ImagePipeline(app.state.pipeline)
    app.state.progress = {}
    yield


app = FastAPI(title="DeepShield Inference Service", lifespan=lifespan)
cors_origins = os.getenv("INFERENCE_CORS_ORIGINS", "http://localhost:8443")
app.add_middleware(CORSMiddleware, allow_origins=[origin.strip() for origin in cors_origins.split(",") if origin.strip()],
                   allow_methods=["GET", "POST"], allow_headers=["*"])
app.mount("/heatmaps", StaticFiles(directory=HEATMAPS), name="heatmaps")


def require_internal_key(request: Request, x_internal_key: str | None = Header(default=None)) -> None:
    expected = request.app.state.internal_key
    if expected and not secrets.compare_digest(expected, (x_internal_key or "").encode("utf-8")):
        raise HTTPException(status_code=401, detail="Authentication required")


@app.get("/health")
def health() -> dict[str, str | bool]:
    return {"status": "ok", "modelVersion": MODEL_VERSION,
            "dfdcHeadLoaded": app.state.pipeline.model.spatial.has_dfdc_head}

@app.get("/api/progress/{request_id}", dependencies=[Depends(require_internal_key)])
def progress(request_id: str) -> dict:
    return app.state.progress.get(request_id, {"percent": 0, "stage": "Waiting to start"})


@app.post("/api/analyze", response_model=AnalysisResponse, dependencies=[Depends(require_internal_key)])
async def analyze(videoFile: UploadFile = File(...), x_inference_request_id: str | None = Header(default=None)) -> dict:
    request_id = x_inference_request_id or str(time.time_ns())
    app.state.progress[request_id] = {"percent": 1, "stage": "Receiving upload"}
    suffix = Path(videoFile.filename or "upload.mp4").suffix or ".mp4"
    temp_dir = Path(tempfile.mkdtemp(prefix="deepshield-upload-"))
    temp_file = temp_dir / f"video{suffix}"
    try:
        with temp_file.open("wb") as destination:
            while chunk := await videoFile.read(1024 * 1024):
                destination.write(chunk)
        def report(percent: int, stage: str) -> None:
            app.state.progress[request_id] = {"percent": percent, "stage": stage}
        result = await run_in_threadpool(app.state.pipeline.analyze, temp_file, report)
        app.state.progress[request_id] = {"percent": 100, "stage": "Complete"}
        return result
    except Exception:
        app.state.progress[request_id] = {"percent": 100, "stage": "Failed", "failed": True}
        LOGGER.exception("Could not process uploaded video")
        raise HTTPException(status_code=422, detail="Could not process video") from None
    finally:
        await videoFile.close()
        shutil.rmtree(temp_dir, ignore_errors=True)


@asynccontextmanager
async def validated_photo(upload: UploadFile):
    if upload.size is not None and upload.size > MAX_IMAGE_BYTES:
        raise HTTPException(413, "Image exceeds 50 MB")
    signature = await upload.read(8)
    if not signature.startswith(b"\xff\xd8\xff") and signature != b"\x89PNG\r\n\x1a\n":
        raise HTTPException(415, "Only JPG and PNG images are supported")

    with tempfile.TemporaryDirectory(prefix="deepshield-photo-") as directory:
        path = Path(directory) / "image"
        size = len(signature)
        with path.open("wb") as destination:
            destination.write(signature)
            while chunk := await upload.read(1024 * 1024):
                size += len(chunk)
                if size > MAX_IMAGE_BYTES:
                    raise HTTPException(413, "Image exceeds 50 MB")
                destination.write(chunk)
        yield path


@app.post("/api/image-metrics", dependencies=[Depends(require_internal_key)])
async def measure_photo(imageFile: UploadFile = File(...)) -> dict[str, dict[str, float]]:
    try:
        async with validated_photo(imageFile) as path:
            scores = await run_in_threadpool(app.state.image_pipeline.measure_photo, path)
            return {"artifactScores": scores}
    except PhotoError as error:
        raise HTTPException(error.status_code, str(error)) from error
    finally:
        await imageFile.close()


@app.post("/api/analyze-image", response_model=ImageAnalysisResponse, dependencies=[Depends(require_internal_key)])
async def analyze_image(imageFile: UploadFile = File(...),
                        x_inference_request_id: str | None = Header(default=None)) -> dict:
    request_id = x_inference_request_id or str(time.time_ns())

    def report(percent: int, stage: str) -> None:
        app.state.progress[request_id] = {"percent": percent, "stage": stage}

    report(1, "Receiving upload")
    try:
        async with validated_photo(imageFile) as path:
            result = await run_in_threadpool(app.state.image_pipeline.analyze_image, path, report)

        report(100, "Complete")
        return result
    except (PhotoError, HTTPException) as error:
        app.state.progress[request_id] = {"percent": 100, "stage": "Failed", "failed": True}
        LOGGER.info("Photo request %s rejected: %s", request_id, error)
        if isinstance(error, PhotoError):
            raise HTTPException(error.status_code, str(error)) from error
        raise
    except Exception:
        app.state.progress[request_id] = {"percent": 100, "stage": "Failed", "failed": True}
        LOGGER.exception("Could not process uploaded image")
        raise HTTPException(500, "Could not process image") from None
    finally:
        await imageFile.close()
