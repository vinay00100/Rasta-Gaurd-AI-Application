# MODEL_SETUP.md — Verified YOLO Pothole Detection Model

## Model Summary
- **Asset File:** `app/src/main/assets/pothole2v.tflite` (10,552,936 bytes / ~10.06 MB)
- **Source:** [`tahaUgan/pothole-yolo11n`](https://huggingface.co/tahaUgan/pothole-yolo11n) (Hugging Face)
- **Architecture:** Ultralytics YOLO11n (`DetectionModel`)
- **License:** CC-BY-4.0 (model card) / Ultralytics export metadata
- **Classes:**
  - `0`: `Pothole`
  - `1`: `Sewage-Manhole`

## Verified Tensor Specifications (Inspected via LiteRT `2.4.1`)
- **Input Tensor `[0]`:**
  - Shape: `[1, 3, 320, 320]` (**NCHW**, float32)
  - Normalization: RGB `[0.0f .. 1.0f]` (`pixel / 255.0f`) with letterbox padding `(114, 114, 114)`
- **Output Tensor `[0]`:**
  - Shape: `[1, 6, 2100]` (float32)
  - Layout: `6` channels (`cx, cy, w, h, class0_pothole, class1_manhole`) × `2100` anchor grid cells
  - Coordinates: Normalized `[0..1]` relative to the `320×320` letterboxed canvas (`_NormalizeCoords` inside exported graph)
  - Post-processing: Confidence threshold filtering + class-aware greedy IoU NMS (`IoU = 0.45f`) + inverse-letterbox projection in `YoloPostProcessor.kt`

## Verification Results on Bundled Sample Images (`sample_images/`)
Executed with `ai-edge-litert` against `app/src/main/assets/pothole2v.tflite`:
- `sample_pothole_asphalt.jpg` (960×720): **Detected `Pothole`** (`conf = 0.9469`, `25.9 ms`)
- `sample_pothole_road.jpg` (960×1975): **Detected `Pothole`** (`conf = 0.7600`, `26.2 ms`)
- `sample_clean_highway.jpg` (960×1709): **0 detections** (`max_conf = 0.0217`, `25.5 ms`)
- `sample_pothole_bengaluru.jpg` (960×1275, gravel-filled): **0 detections** (`max_conf = 0.0217`, `25.2 ms`)

## Replacing or Updating the Model
1. Export any YOLO11/YOLOv8 `.pt` model to TFLite:
   ```python
   from ultralytics import YOLO
   YOLO("best.pt").export(format="tflite", imgsz=320)
   ```
2. Replace `app/src/main/assets/pothole2v.tflite`. `YoloPotholeDetector` reads `[N, C, H, W]` vs `[N, H, W, C]` and output tensor dimensions dynamically at load time.
3. Update `YoloPostProcessor.DEFAULT_LABELS` if your class indices differ.
