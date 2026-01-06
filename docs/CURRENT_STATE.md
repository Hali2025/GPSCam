# CURRENT_STATE.md

## What works now
- App launches into a single Compose screen (`MainActivity` -> `CameraScreen`).
- Camera preview displays (CameraX + PreviewView).
- Runtime permission requests for CAMERA and FINE LOCATION.
- Live overlay in preview:
  - Time updates every second.
  - Location + address refresh every ~4 seconds (when permission granted).
- Capture flow:
  - Tap button -> capture to temp JPEG -> decode -> EXIF rotate -> watermark (time/lat/lng/address) -> save to `Pictures/GPSCam` via MediaStore.
  - Status message shown for ~5 seconds.
- OrientationEventListener updates `imageCapture.targetRotation`.

## Key files
- `MainActivity.kt` - Compose entry.
- `CameraScreen.kt` - UI + camera + location + capture orchestration.
- `media/MediaProcessor.kt` - bitmap decode + EXIF rotate + watermark + MediaStore save.
- `AndroidManifest.xml` - permissions + portrait lock.
- `build.gradle.kts` - CameraX, ExifInterface, Play Services Location.
- `BitmapUtils.kt` - ImageProxy -> Bitmap MVP utility (not main path currently).

## Known risks / issues to watch
- **Landscape support is inconsistent**: code handles `isLandscape`, but manifest locks portrait.
- **Location may be null/stale** (`lastLocation`) -> watermark may show "unavailable".
- **Geocoder reliability** varies; may fail or return partial address.
- **Memory/GC pressure**: decoding full-res bitmap + copying for watermark.
- `WRITE_EXTERNAL_STORAGE` permission is included but minSdk=29 makes it effectively irrelevant (maxSdk=28).

## Next practical steps (high leverage)
1. Decide: keep portrait-only or enable landscape (remove manifest lock + test overlay positioning).
2. Improve location freshness (optional): request a single high-accuracy update when capturing.
3. Add a simple debug panel/logging for: rotation, location timestamp, geocoder result, save URI.
