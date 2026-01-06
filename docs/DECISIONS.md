# DECISIONS.md

## ADR-001 — Single-screen Compose MVP
**Decision:** Use Compose with a single `CameraScreen()` for MVP to minimize wiring and navigation overhead.  
**Trade-off:** Fast iteration now, but responsibilities are concentrated and will need modularization later.

## ADR-002 — CameraX with PreviewView + ImageCapture
**Decision:** Use CameraX (`PreviewView` + `ImageCapture`) and bind to lifecycle.  
**Reason:** Stable baseline and fewer device-specific camera issues than legacy camera APIs.

## ADR-003 — Capture to temp file then decode bitmap
**Decision:** `ImageCapture.takePicture()` writes to a temp JPEG file; decode bitmap from file.  
**Reason:** Simplifies EXIF rotation handling and avoids dealing with YUV/bitmap conversion in the critical path.  
**Trade-off:** Extra IO + memory overhead vs in-memory pipeline.

## ADR-004 — EXIF-based rotation correction
**Decision:** Rotate decoded bitmap according to EXIF orientation from the captured file.  
**Reason:** Ensures saved image orientation matches what users expect across devices.

## ADR-005 — Watermark via Canvas drawText
**Decision:** Render watermark text onto the bitmap using Canvas + Paint (shadow) at bottom-left with padding proportional to width.  
**Reason:** Predictable output, minimal dependencies, matches “what you see is what you get” preview overlay intent.

## ADR-006 — Save via MediaStore (scoped storage friendly)
**Decision:** Insert and write using MediaStore; on Android Q+ use `RELATIVE_PATH` + `IS_PENDING`.  
**Reason:** Correct modern approach for saving media; avoids direct file path issues.

## ADR-007 — Location strategy = last known location
**Decision:** Use fused provider `lastLocation` (no continuous updates).  
**Reason:** MVP simplicity and lower battery use.  
**Trade-off:** Location may be null/stale; accuracy can be insufficient.

## ADR-008 — Reverse geocoding via Geocoder + coarse caching
**Decision:** Use Android `Geocoder` and cache address by rounded lat/lng key.  
**Reason:** Reduce repeated geocode cost; keep implementation minimal.  
**Trade-off:** Geocoder reliability varies; requires INTERNET permission on some devices/ROMs.

## ADR-009 — Manifest locks activity to portrait (current)
**Decision:** `android:screenOrientation="portrait"` set in manifest.  
**Reason:** Reduce layout/orientation complexity during MVP.  
**Trade-off:** Limits landscape support even though code already detects orientation.
