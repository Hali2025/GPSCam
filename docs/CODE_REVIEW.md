# CODE_REVIEW.md

Build status: `./gradlew assembleDebug` timed out after ~14s; build not fully verified yet.

## Top 10 risks (highest severity first)
1. **Potential OOM/GC spikes on capture** due to full-res decode + copy for watermark; high-res photos can exceed memory, especially on low-end devices. File: `app/src/main/java/com/harry/gpscam/media/MediaProcessor.kt`. Verify: capture multiple photos on a low-memory device and watch for crashes or frame drops in logcat.
2. **MediaStore insert/write failure can leave orphaned or pending entries** because failures after `insert` do not delete the created URI. File: `app/src/main/java/com/harry/gpscam/media/MediaProcessor.kt`. Verify: force an IO failure (e.g., revoke storage access or fill disk) and confirm no stuck items in the gallery.
3. **Bitmap compression failure is not checked** (`compress` returns false silently), which can create empty/invalid files without surfacing errors. File: `app/src/main/java/com/harry/gpscam/media/MediaProcessor.kt`. Verify: simulate `compress` returning false (mock or instrument) and confirm error handling shows a failure status.
4. **Location freshness is unverified**; using `lastLocation` without timestamp can produce stale or wrong watermark data. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: disable GPS, move location, then capture and confirm whether watermark reflects stale values.
5. **Geocoder reliability is variable and failures are silent**; no logging makes diagnosing address issues hard. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: run on a device without Geocoder backend and ensure UI still behaves and status is understandable.
6. **Permission denial path provides minimal recovery**; once denied, the app does not guide users to settings, which can make location features appear broken. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: deny location permission and confirm there is a clear recovery path.
7. **Temp-file capture path depends on cache availability**; low storage or cache cleanup can fail capture without a distinct error path. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: reduce device storage and attempt capture, then inspect status and logs.
8. **Preview overlay and saved watermark may drift** if capture happens between location refresh cycles; captured data can differ from what users see. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: capture immediately after moving and compare overlay vs saved image metadata.
9. **Orientation behavior is complex under portrait lock**; orientation listener updates rotation even though the activity is locked, which can lead to unexpected output on some devices. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`, `app/src/main/AndroidManifest.xml`. Verify: rotate device while capturing and check final image orientation on multiple OEMs.
10. **No structured error reporting for capture failures** beyond status text; root causes are hard to debug. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: force `ImageCapture` errors (e.g., revoke camera permission mid-session) and check visibility of diagnostics.

## Quick wins (<= 1 hour each)
1. **Handle `compress` return value and fail fast** in `saveBitmapToGallery`. File: `app/src/main/java/com/harry/gpscam/media/MediaProcessor.kt`. Verify: unit/instrumented test where `compress` returns false and confirm UI shows failure.
2. **Delete MediaStore entry on exceptions** after `insert` to avoid orphaned items. File: `app/src/main/java/com/harry/gpscam/media/MediaProcessor.kt`. Verify: simulate write failure and confirm no dangling images in gallery.
3. **Add lightweight logging for capture pipeline failures** (decode/rotate/watermark/save) to improve diagnosis. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: trigger a failure and confirm logs include a clear error and stage.
4. **Surface location timestamp staleness** in overlay (e.g., show "stale" if older than X minutes). File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: capture with an old `lastLocation` and confirm overlay indicates staleness.
5. **Extract preview overlay formatting helpers** to reduce UI clutter and make testing easier. File: `app/src/main/java/com/harry/gpscam/CameraScreen.kt`. Verify: no visual change in overlay text or layout.

## Mid-term refactors (with split plan)
1. **Introduce a `location/` module**: move permission checks, `getLastLocation`, `reverseGeocode`, and caching into `location/LocationRepository.kt`. Keep `CameraScreen` as a consumer. Verify: location overlay and watermark match current output for the same lat/lng.
2. **Introduce a `camera/` module**: move CameraX binding and `ImageCapture` setup into `camera/CameraController.kt` while preserving single-screen UI. Verify: preview still starts, capture still works, and rotation matches current behavior.
3. **Introduce a `ui/state/` layer**: create a small `CameraUiState` and update functions for preview text + status banner. Verify: no change in UI strings or update cadence (1s time, 4s location).
