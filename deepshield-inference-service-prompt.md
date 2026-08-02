# DeepShield Inference Service — Build Specification

New standalone service: `deepshield-inference` (Python/FastAPI). Read fully before writing code — the API contract in Section 2 is fixed and must match exactly, since the Spring Boot backend already expects it.

**Honest scope note:** this builds the real, complete architecture. The spatial backbone (Section 4) uses real pretrained weights (an EfficientNet-B7 originally trained on ImageNet + noisy-student, then fine-tuned on the DFDC dataset by the 1st-place solution to Kaggle's 2020 Deepfake Detection Challenge — see Section 4a for provenance/license/citation), so spatial per-frame predictions are meaningfully non-random from day one. Every other module — the frequency/DCT branch, temporal LSTM, Transformer fusion, and the manipulation-attribution head, which are this project's actual novel contribution — is newly built and randomly initialized, so end-to-end confidence scores and attribution labels will not be meaningful until *those* are trained on a labeled dataset (Section 8). Do not fabricate accuracy claims anywhere in code comments, README, or logs; be precise that only the spatial backbone is pretrained.

## 1. Tech Stack (fixed)
- Python 3.11, FastAPI + uvicorn
- PyTorch + torchvision
- `timm` (provides the `tf_efficientnet_b7_ns` architecture definition — see Section 4a for the pretrained weights themselves)
- `facenet-pytorch` (MTCNN face detection/crop)
- `decord` (video frame reading) + `ffmpeg-python` (frame extraction/transcoding fallback)
- **No OpenCV anywhere** (departmental constraint — use decord/torchvision.io/ffmpeg-python/facenet-pytorch instead)
- `python-multipart` (multipart file upload), `pydantic` (response models), `numpy`, `Pillow`
- No `pytorch-grad-cam` dependency — implement Grad-CAM manually via forward/backward hooks (Section 6), it's ~30 lines and avoids an extra dependency

## 2. API Contract (must match exactly — this is what the Java backend already calls)
**Endpoint:** `POST /api/analyze`
**Request:** `multipart/form-data`, field name `videoFile` (a video file: mp4/avi/mov/mkv)

**Response (200 JSON), matching `InferenceDtos.Response` in the Spring backend exactly:**
```json
{
  "prediction": "FAKE",
  "confidence": 0.87,
  "heatmapImages": ["heatmaps/<uuid>/frame_0042.png", "..."],
  "suspiciousFrames": [42, 108, 240],
  "artifacts": {
    "lighting": true,
    "blending": true,
    "eyeBlink": false,
    "headPose": true,
    "fft": true
  },
  "metrics": { "framesAnalyzed": 300, "facesDetected": 298, "backboneSource": "dfdc-effnet-b7", "headsUntrained": true },
  "modelVersion": "deepshield-v0-pretrained-backbone"
}
```
- `artifacts` keys must be exactly these 5 lowercase-camelCase strings (the Java side maps `lighting`→LIGHTING, `blending`→FACE_BLENDING, `fft`→FREQUENCY, `eyeBlink`→EYE_BLINK, `headPose`→HEAD_POSE — do not rename these keys).
- `heatmapImages` are relative paths; write actual PNG files to a local `heatmaps/` output directory (Section 7) and return their relative paths — the Java backend will need to serve/copy these (flag this to Madhesh as a follow-up integration point, don't try to solve Java-side file serving in this Python codebase).
- Return HTTP 422 with a JSON `{"detail": "..."}` body for corrupt/unreadable video files (FastAPI's default `HTTPException` shape is fine — the Java backend already treats any non-2xx as a retryable failure and falls back to its mock).

## 3. Pipeline Stages (in `app/pipeline.py`)
1. **Frame extraction:** open the uploaded video with `decord.VideoReader`; sample 1 frame every N frames (target ~30 total sampled frames per video regardless of length — compute N from total frame count). If `decord` fails to open the file, fall back to `ffmpeg-python` to extract frames to a temp directory first, then re-read.
2. **Face detection/crop:** run `facenet-pytorch`'s `MTCNN` on each sampled frame; crop to the largest detected face with 20% margin, resize to 224×224. If no face is found in a frame, skip that frame (don't crash).
3. **Spatial branch:** run each cropped face through the CNN backbone (Section 4) to get a per-frame embedding + the last conv layer's feature map (needed later for Grad-CAM).
4. **Frequency branch:** convert each cropped face to grayscale, split into 8×8 blocks, compute 2D DCT per block (`torch.fft` or `scipy.fft.dctn`), take the mean absolute high-frequency coefficient energy per block, flatten into a fixed-size vector, pass through a small MLP to get a frequency embedding per frame.
5. **Fuse spatial + frequency embeddings** (concatenate, then a linear projection back to a common dimension) per frame.
6. **Temporal branch:** feed the sequence of fused per-frame embeddings through a 2-layer BiLSTM.
7. **Transformer fusion:** feed the LSTM output sequence through a small Transformer encoder (2 layers, 4 heads), prepend a learned `[CLS]` token, take its output as the final pooled representation.
8. **Classification heads (both off the pooled `[CLS]` representation):**
   - Binary head → REAL/FAKE + confidence (softmax).
   - Attribution head → one of `FACE_SWAP` / `REENACTMENT` / `ATTRIBUTE_EDIT` / `NONE` (softmax) — only meaningful/reported when prediction is FAKE.
9. **Suspicious frame selection:** rank sampled frames by per-frame spatial-branch activation magnitude (or per-frame binary-head logit if you compute it per-frame as well as pooled); take the top ~5 as `suspiciousFrames`.
10. **Artifact flags:** derive the 5 boolean artifact flags heuristically from intermediate signals you already computed — e.g. `fft: true` if frequency-branch energy exceeds a fixed threshold, `blending`/`lighting`/`headPose`/`eyeBlink` can initially just mirror whether the overall prediction is FAKE (`true` if FAKE, `false` if REAL) since there's no trained per-artifact classifier yet — mark this clearly with a code comment (`# TODO: replace with dedicated per-artifact classifiers once trained`) rather than pretending these are independently detected.

## 4. Model Code (in `app/model.py`)

### 4a. Spatial backbone provenance (read before implementing)
Use the pretrained EfficientNet-B7 weights from **selimsef/dfdc_deepfake_challenge** (MIT license, github.com/selimsef/dfdc_deepfake_challenge) — the 1st-place solution to Kaggle's 2020 Deepfake Detection Challenge (DFDC). These weights start from ImageNet + noisy-student pretraining and are further fine-tuned on the DFDC dataset, so they carry real, meaningful deepfake-relevant features, unlike a plain ImageNet-only backbone.

- Download exactly one checkpoint (the repo ships 7, from a 5-model ensemble — one is enough for a backbone, don't download all 7):
  ```
  wget -O weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23 \
    https://github.com/selimsef/dfdc_deepfake_challenge/releases/download/0.0.1/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23
  ```
  (~255 MB, GitHub Release tag `0.0.1`, MIT licensed.)
- **Loading it:** the checkpoint is a state dict from their `DeepFakeClassifier` class, which has three parts: `encoder.*` (the actual EfficientNet-B7 backbone — what we want), `avg_pool`, and `fc.*` (their own REAL/FAKE head — discard this, we replace it with our own heads). Load like this:
  ```python
  backbone = timm.create_model('tf_efficientnet_b7_ns', pretrained=False, num_classes=0)
  checkpoint = torch.load('weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23', map_location='cpu')
  state_dict = checkpoint.get('state_dict', checkpoint)
  encoder_weights = {
      k.replace('encoder.', ''): v for k, v in state_dict.items()
      if k.startswith('encoder.') or k.startswith('module.encoder.')
  }
  missing, unexpected = backbone.load_state_dict(encoder_weights, strict=False)
  # log `missing`/`unexpected` — expect them to be empty or near-empty; investigate if not
  ```
- **Do not reuse their preprocessing pipeline** — their `kernel_utils.py`/training augmentation code calls `cv2` directly (`cv2.VideoCapture`, Albumentations' `IsotropicResize`/`PadIfNeeded`), which violates the no-OpenCV constraint. The loading approach above only pulls the checkpoint's tensor weights, not their code, so this is naturally avoided as long as you don't `import` anything from their repo.
- Preprocessing you write for it instead: resize the MTCNN face crop to 224×224 (or the backbone's native input size — confirm from `timm`'s model config; the original model was trained at 380×380 "native" EfficientNet-B7/B4 size per their README, so match that if feasible for your compute budget, otherwise 224×224 with `pretrained_cfg` interpolation is an acceptable simplification — note which you chose in a comment), normalize with standard ImageNet mean/std (`[0.485, 0.456, 0.406]` / `[0.229, 0.224, 0.225]`), using `torchvision.transforms` (no cv2).
- **Attribution requirement:** add a code comment at the top of `SpatialEncoder` and a line in the README citing: "Spatial backbone weights from Seferbekov, S., DFDC Deepfake Detection Challenge 1st place solution, https://github.com/selimsef/dfdc_deepfake_challenge (MIT License)." Also cite this in your conference paper's references.
- If the weight download is unreachable in your build environment (no internet access at build time), fall back to `timm.create_model('tf_efficientnet_b7_ns', pretrained=True, num_classes=0)` (ImageNet+noisy-student only, no DFDC fine-tuning) and log a clear warning; note this fallback explicitly in the README so it's not silently weaker than intended.

### 4b. Modules
- `SpatialEncoder`: the pretrained EfficientNet-B7 per Section 4a, with its classifier head removed (`num_classes=0`), plus a small multi-head self-attention block (`nn.MultiheadAttention`) applied over the backbone's final spatial feature map (flattened to a token sequence) before global pooling. This is the "attention-based spatial branch" — the attention block itself is new/randomly-initialized, only the CNN backbone underneath it is pretrained.
- `FrequencyEncoder`: small CNN/MLP taking the DCT block-energy vector (Section 3 step 4), outputting a fixed-size embedding. Randomly initialized.
- `TemporalFusion`: BiLSTM + Transformer encoder as in pipeline steps 6–7. Randomly initialized.
- `DeepShieldModel`: composes all of the above, exposes `.forward(frames) -> (logits_binary, logits_attribution, spatial_feature_maps)`.
- Set `torch.manual_seed(42)` at startup so the randomly-initialized modules are at least deterministic run-to-run. Set `modelVersion: "deepshield-v0-pretrained-backbone"` (not `-untrained`, since the backbone now carries real weights) and `metrics.backboneSource: "dfdc-effnet-b7"` / `metrics.headsUntrained: true` in every response, so it's always clear downstream which parts are real and which parts (frequency branch, temporal fusion, both classification heads) still need training.

## 5. Grad-CAM (in `app/gradcam.py`)
Manual implementation (no extra library):
- Register a forward hook on the spatial backbone's last conv layer to capture activations.
- Register a backward hook to capture gradients w.r.t. that layer during a backward pass on the binary-FAKE logit.
- Compute Grad-CAM weights = global-average-pooled gradients; weighted sum of activation channels; ReLU; upsample to 224×224; normalize to 0–255.
- Overlay the heatmap on the original cropped face (simple alpha blend, using `Pillow`, not OpenCV) and save as PNG to `heatmaps/<request_id>/frame_<N>.png` for each of the `suspiciousFrames`.

## 6. FastAPI App (in `app/main.py`)
- Single `POST /api/analyze` endpoint per Section 2.
- Save the uploaded file to a temp path, run the pipeline, clean up the temp video file afterward (keep the generated heatmap PNGs — don't delete those).
- Wrap the whole pipeline call in try/except; on any exception, log the full traceback server-side and return HTTP 422 with a generic `{"detail": "Could not process video"}" (don't leak stack traces to the client).
- Add a `GET /health` endpoint returning `{"status": "ok", "modelVersion": "deepshield-v0-pretrained-backbone"}` for basic liveness checking.

## 7. Serving heatmap images
Mount the `heatmaps/` directory as static files via FastAPI's `StaticFiles`, so paths returned in `heatmapImages` are fetchable at `GET /heatmaps/<request_id>/frame_<N>.png` from this same service. **Flag to Madhesh:** the Spring Boot backend currently just stores whatever string path comes back in `heatmapImages` — confirm whether it expects to proxy/copy these images itself or whether the frontend should fetch them directly from this Python service's base URL; this needs a decision on the Java side, don't guess it here.

## 8. Non-Goals for This Task (explicitly out of scope — don't attempt)
- No training loop / no training data loading — this task only builds the inference pipeline, using the pretrained backbone (Section 4a) as-is with no fine-tuning.
- No accuracy claims for the system as a whole — the backbone is real/pretrained, but the frequency branch, temporal fusion, and attribution head are untrained, so end-to-end output is not yet meaningful. Say so precisely (see Section 1's scope note), don't round up to "the model is pretrained" without the qualifier.
- No GPU-cluster or distributed-training setup.
- No modification to or re-hosting of the selimsef weights beyond downloading the official checkpoint — don't fork/re-upload it elsewhere.
- Full training of the frequency/temporal/attribution modules is a separate later phase, against FaceForensics++ / Celeb-DF v2 / DFDC — don't attempt to download or wire up any of these full datasets now (the DFDC-trained *weights* used here are a separate, already-trained artifact from that dataset, not the dataset itself).

## 9. Execution Order
1. Scaffold FastAPI app + `/health` endpoint. Verify `uvicorn app.main:app` starts.
2. Download and place the pretrained backbone weights per Section 4a; verify they load into `tf_efficientnet_b7_ns` with `load_state_dict()` without key-mismatch errors (log which keys, if any, were skipped/remapped).
3. Frame extraction + face detection (Section 3, steps 1–2). Verify on one real sample video: correct frame count sampled, faces actually cropped (save a couple of debug crops locally to eyeball).
4. Model architecture (Section 4) — verify a forward pass runs on a batch of dummy tensors without shape errors before wiring it to real frames.
5. Full pipeline (Section 3 end-to-end) + Grad-CAM (Section 5) on one real video, confirm PNG heatmaps are written and look like sensible overlays, and confirm the binary FAKE/REAL score now responds sensibly to obviously-real vs. obviously-manipulated sample clips (spot-check a couple) since the backbone is pretrained — the frequency/temporal/attribution outputs are still expected to be noisy.
6. Wire the `/api/analyze` endpoint end-to-end (Section 6–7).
7. Point the Spring Boot backend's `app.inference.base-url` at this service locally and confirm a real "Analyze" click in the frontend gets a *varying* (not hardcoded-mock) response for different videos.

After step 7, also apply this companion backend fix (small, separate from the Python work): in `deepshield-backend`'s `AnalysisService.analyze()`, add code to persist `response.heatmapImages()` and `response.suspiciousFrames()` into the `Heatmap` entity/repository — currently this data is read into the response DTO but never saved, so the frontend's heatmap gallery will stay empty even with this service running.
