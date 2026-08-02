"""FastAPI entry point for DeepShield inference."""
from __future__ import annotations

import logging
import shutil
import tempfile
import time
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, Header, HTTPException, UploadFile
from fastapi.concurrency import run_in_threadpool
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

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


@asynccontextmanager
async def lifespan(app: FastAPI):
    HEATMAPS.mkdir(parents=True, exist_ok=True)
    app.state.pipeline = VideoPipeline(WEIGHTS, HEATMAPS)
    app.state.progress = {}
    yield


app = FastAPI(title="DeepShield Inference Service", lifespan=lifespan)
app.add_middleware(CORSMiddleware, allow_origins=["http://localhost:8443"], allow_methods=["GET", "POST"], allow_headers=["*"])
app.mount("/heatmaps", StaticFiles(directory=HEATMAPS), name="heatmaps")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "modelVersion": MODEL_VERSION}

@app.get("/api/progress/{request_id}")
def progress(request_id: str) -> dict:
    return app.state.progress.get(request_id, {"percent": 0, "stage": "Waiting to start"})


@app.post("/api/analyze", response_model=AnalysisResponse)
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
