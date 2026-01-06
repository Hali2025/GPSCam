# PROJECT_BRIEF.md

## Project
**GPSCam** — a minimal Android camera app that captures a photo, stamps it with **time + GPS coordinates + reverse-geocoded address**, and saves the result to the device gallery.

## Primary user flow
1. Launch app → camera preview shows live overlay (time / location / address).
2. Tap capture button → take photo (CameraX) → rotate by EXIF if needed → fetch last known location → reverse geocode → draw watermark onto bitmap.
3. Save JPEG to MediaStore (album path: `Pictures/GPSCam`) → show status toast/text.

## Scope (MVP)
- Back camera preview + capture
- Runtime permissions: CAMERA + FINE LOCATION
- Watermark both in preview (overlay) and in final saved image
- Save to gallery via MediaStore

## Non-goals (for now)
- Continuous tracking / high-accuracy location pipeline
- Cloud sync / sharing workflow
- Multi-screen navigation, persistence, analytics
- Image editing UI / templates

## Key constraints
- Min SDK 29 (Android 10) and Java/Kotlin target 11
- Must work without location permission (degrade gracefully)
