# DeepShield Inference Service

Python 3.11/FastAPI service for `POST /api/analyze`. It uses Decord/FFmpeg for video decoding, MTCNN for face cropping, the DFDC EfficientNet-B7 classifier for the binary verdict, and Grad-CAM for explainability. It writes overlays and original face crops to `INFERENCE_HEATMAP_DIR`, which defaults to this service's `heatmaps/` directory. Set the backend's `HEATMAP_DIR` to the same storage directory and mount a shared volume when running the services in separate containers.

## Install and run

```bash
python3.11 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
mkdir -p weights
curl -L -o weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23 \
  https://github.com/selimsef/dfdc_deepfake_challenge/releases/download/0.0.1/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23
uvicorn app.main:app --host "${INFERENCE_HOST:-0.0.0.0}" --port 8000
```

The checkpoint is from Seferbekov's *DFDC Deepfake Detection Challenge 1st place solution*: https://github.com/selimsef/dfdc_deepfake_challenge (MIT License). If it is absent, the service logs a warning and falls back to timm's ImageNet/noisy-student EfficientNet-B7 weights; this fallback is weaker and does not provide the trained DFDC classifier head.

When the checkpoint is present, the spatial CNN and DFDC binary classifier head are trained weights. The attention, frequency/DCT branch, temporal BiLSTM/Transformer, and attribution head are newly initialized and untrained. The API therefore reports the trained DFDC binary/per-frame scores separately from deterministic visual artifact signals; artifact and attribution values are not independently validated classifier confidence.

`heatmapImages` carries storage paths such as `heatmaps/<request-id>/frame_0042.png`. The backend serves the overlay at `/api/analysis/{analysisId}/heatmaps/{index}` and serves the matching original face crop when `original=true` is present. Both requests require access to the case.

Set `INFERENCE_API_KEY` to the same value on the backend and inference service. Analysis, photo metrics,
and progress require `X-Internal-Key` when a key is configured. `/health` remains public. Without a key,
the service logs a warning and accepts local requests. `INFERENCE_CORS_ORIGINS` takes a comma-separated
list of origins and defaults to `http://localhost:8443`. In production, bind inference to a private interface
using `INFERENCE_HOST` and restrict port 8000 to trusted clients.

## Endpoints

- `GET /health` — service and model health
- `GET /api/progress/{request_id}` — current percentage and stage
- `POST /api/analyze` — multipart upload using the `videoFile` field
- `POST /api/analyze-image` — photo analysis using the `imageFile` field
- `POST /api/image-metrics` — visual measurements using the `imageFile` field

The backend must be configured with `INFERENCE_URL=http://localhost:8000`. There is no mock-analysis fallback in the backend; inference failures are returned to the caller and logged.
