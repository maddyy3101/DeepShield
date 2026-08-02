"""FastAPI entry point for DeepShield inference."""
from __future__ import annotations

import logging
import shutil
import tempfile
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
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
    yield


app = FastAPI(title="DeepShield Inference Service", lifespan=lifespan)
app.mount("/heatmaps", StaticFiles(directory=HEATMAPS), name="heatmaps")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "modelVersion": MODEL_VERSION}


@app.post("/api/analyze", response_model=AnalysisResponse)
async def analyze(videoFile: UploadFile = File(...)) -> dict:
    suffix = Path(videoFile.filename or "upload.mp4").suffix or ".mp4"
    temp_dir = Path(tempfile.mkdtemp(prefix="deepshield-upload-"))
    temp_file = temp_dir / f"video{suffix}"
    try:
        with temp_file.open("wb") as destination:
            while chunk := await videoFile.read(1024 * 1024):
                destination.write(chunk)
        return app.state.pipeline.analyze(temp_file)
    except Exception:
        LOGGER.exception("Could not process uploaded video")
        raise HTTPException(status_code=422, detail="Could not process video") from None
    finally:
        await videoFile.close()
        shutil.rmtree(temp_dir, ignore_errors=True)
