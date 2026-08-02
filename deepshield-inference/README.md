# DeepShield Inference Service

Python 3.11/FastAPI service for `POST /api/analyze`. It uses decord/ffmpeg for video decoding, MTCNN for face cropping, and writes Grad-CAM PNGs under `heatmaps/`, which are exposed at `/heatmaps/...`.

## Install and run

```bash
python3.11 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
mkdir -p weights
wget -O weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23 \
  https://github.com/selimsef/dfdc_deepfake_challenge/releases/download/0.0.1/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23
uvicorn app.main:app --reload
```

The intended spatial backbone weights are from Seferbekov, S., *DFDC Deepfake Detection Challenge 1st place solution*, https://github.com/selimsef/dfdc_deepfake_challenge (MIT License). If that checkpoint is absent, the service logs a warning and falls back to timm's ImageNet/noisy-student EfficientNet-B7 weights.

Only the spatial CNN backbone is pretrained. The attention, frequency/DCT branch, temporal BiLSTM/Transformer, binary head, and attribution head are newly initialized and untrained; therefore end-to-end confidence, prediction, artifact flags, and attribution should not be treated as meaningful until training. `metrics` reports this explicitly.

`heatmapImages` are relative paths, such as `heatmaps/<request-id>/frame_0042.png`. The Spring backend must decide whether to proxy/copy these files or have the frontend fetch them from this service's base URL; this service exposes them directly at `GET /heatmaps/<request-id>/frame_0042.png`.
