# ARCHITECTURE.md

## High-level structure (current)
This is a **single-screen Compose app** with UI, camera, and location logic concentrated in `CameraScreen.kt`, while media processing lives in `media/`.

### Entry
- `MainActivity.kt`
  - Sets Compose content and renders `CameraScreen()`.

### UI + Orchestration
- `CameraScreen.kt` (`com.harry.gpscam.ui`)
  - Compose UI layout: PreviewView (AndroidView) + overlay + capture button + status banner.
  - Owns side effects:
    - permission request launchers (camera + location)
    - orientation listener -> updates `imageCapture.targetRotation`
    - time ticker (1s)
    - location/address refresh loop (4s, when permission granted)

### Camera
- CameraX:
  - Preview: `PreviewView` + `ProcessCameraProvider.bindToLifecycle`
  - Capture: `ImageCapture.takePicture(OutputFileOptions(tmpFile))`

### Image processing (save pipeline)
- `media/MediaProcessor.kt` helpers:
  - `decodeBitmapFromFile(file)` - decode temp JPEG
  - `rotateByExif(bitmap, file)` - corrects orientation from captured file EXIF
  - `drawTimeAndLocationWatermark(bitmap, location, address)` - Canvas drawText bottom-left
  - `saveBitmapToGallery(context, bitmap)` - MediaStore insert + write JPEG (Q+ uses `IS_PENDING`)

### Location + Geocoding
- Fused location (`LocationServices.getFusedLocationProviderClient(context).lastLocation`)
- Reverse geocode via `Geocoder.getFromLocation(...)` on IO dispatcher
- Simple coarse cache: round lat/lng -> reuse last address if location unchanged (approx 10-20m)

### Utilities (currently separate)
- `BitmapUtils.kt` (`com.harry.gpscam.utils`)
  - `imageProxyToBitmap(ImageProxy)` - YUV_420_888 -> NV21 -> JPEG -> Bitmap (MVP helper; currently not the main pipeline)

### Platform configuration
- `AndroidManifest.xml`
  - Permissions: CAMERA, ACCESS_FINE_LOCATION, INTERNET, WRITE_EXTERNAL_STORAGE (maxSdk 28)
  - Activity currently configured `screenOrientation="portrait"`

## Module boundary note (future refactor target)
UI, camera, location, and geocode are still mixed in one file; media processing is now separated.
A clean split later would be:
- `ui/` (Compose screens + state)
- `camera/` (CameraX binding + capture)
- `location/` (permissions + fused location)
- `media/` (watermark + exif rotate + MediaStore saving)
