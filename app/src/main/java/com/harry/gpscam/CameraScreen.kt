package com.harry.gpscam.ui

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.Geocoder
import kotlin.math.round
import kotlinx.coroutines.delay
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import android.view.OrientationEventListener
import android.view.Surface
import androidx.compose.runtime.DisposableEffect

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasLocationPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    DisposableEffect(Unit) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return

                val rotation = when (orientation) {
                    in 45..134 -> Surface.ROTATION_270
                    in 135..224 -> Surface.ROTATION_180
                    in 225..314 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
                imageCapture.targetRotation = rotation
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }
    var isCapturing by remember { mutableStateOf(false) }
    var lastStatus by remember { mutableStateOf("") }

    fun showStatus(msg: String) {
        lastStatus = msg
        scope.launch {
            delay(5000)
            // 只有当这 5 秒内状态没被新消息覆盖时才清空
            if (lastStatus == msg) {
                lastStatus = ""
            }
        }
    }

    var previewTimeText by remember { mutableStateOf("--") }
    var previewLocText by remember { mutableStateOf("Loc: --") }
    var previewAddrText by remember { mutableStateOf("Address: --") }
// 1) 时间每秒刷新
    LaunchedEffect(Unit) {
        while (true) {
            previewTimeText = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(System.currentTimeMillis())
            delay(1000)
        }
    }

// 2) 定位+地址每4秒刷新一次（前台可见时）
    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            previewLocText = "Loc: permission denied"
            previewAddrText = "Address: permission denied"
            return@LaunchedEffect
        }

        // 初始化提示，避免一直显示 --
        previewLocText = "Loc: locating..."
        previewAddrText = "Address: locating..."

        while (true) {
            val loc = getLastLocation(context)  // 你目前的函数名就是 getLastLocation :contentReference[oaicite:4]{index=4}
            if (loc != null) {
                previewLocText = String.format(
                    Locale.US,
                    "Loc: %.6f, %.6f",
                    loc.latitude,
                    loc.longitude
                )

                val addr = reverseGeocode(context, loc)
                previewAddrText = "Address: " + (addr ?: "unavailable")
            } else {
                previewLocText = "Loc: unavailable"
                previewAddrText = "Address: unavailable"
            }

            delay(4000)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!hasCameraPermission) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Need Camera Permission")
            }
            return
        }

        // 预览层
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder().build().apply {
                        setSurfaceProvider(previewView.surfaceProvider)
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            }
        )
// 预览水印覆盖层（所见即所得）
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = 16.dp,
                    bottom = if (isLandscape) 90.dp else 120.dp
                )
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(previewAddrText, color = Color.White)
            Text(previewLocText, color = Color.White)
            Text(previewTimeText, color = Color.White)
        }

        // 拍照按钮
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = {
                    if (isCapturing) return@Button
                    isCapturing = true
                    lastStatus = ""

                    val tmpFile = File(context.cacheDir, "tmp_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(tmpFile).build()

                    imageCapture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                scope.launch {
                                    val (_, msg) = withContext(Dispatchers.IO) {
                                        try {
                                            val bitmap = BitmapFactory.decodeFile(tmpFile.absolutePath)
                                                ?: throw IllegalStateException("Decode file failed")

                                            val rotated = rotateByExif(bitmap, tmpFile)

                                            val location = if (hasLocationPermission) {
                                                getLastLocation(context)
                                            } else {
                                                null
                                            }

                                            val address = if (location != null) reverseGeocode(context, location) else null

                                            val watermarked = drawTimeAndLocationWatermark(
                                                rotated,
                                                location,
                                                address
                                            )

                                            saveBitmapToGallery(context, watermarked)

                                            if (watermarked != rotated) watermarked.recycle()
                                            if (rotated != bitmap) rotated.recycle()
                                            bitmap.recycle()

                                            true to "Saved with watermark"
                                        } catch (e: Exception) {
                                            false to "Save failed: ${e.message}"
                                        } finally {
                                            runCatching { tmpFile.delete() }
                                        }
                                    }

                                    isCapturing = false
                                    showStatus(msg)
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                showStatus("Capture failed: ${exception.message}")
                            }
                        }
                    )
                },
                shape = CircleShape,
                modifier = Modifier.size(80.dp),
                enabled = !isCapturing
            ) {
                if (isCapturing) CircularProgressIndicator(color = Color.White)
            }
        }

        if (lastStatus.isNotBlank()) {
            Text(
                text = lastStatus,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = Color.White
            )
        }
    }
}

private fun rotateByExif(bitmap: Bitmap, file: File): Bitmap {
    val exif = ExifInterface(file)
    val orientation = exif.getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL
    )
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return bitmap
    val m = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
}

private fun drawTimeAndLocationWatermark(
    src: Bitmap,
    location: android.location.Location?,
    address: String?
): Bitmap {
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)

    val timeStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        .format(System.currentTimeMillis())

    val locStr = if (location != null) {
        String.format(java.util.Locale.US, "Lat: %.6f, Lng: %.6f", location.latitude, location.longitude)
    } else "Location unavailable"

    val addrStr = address ?: "Address unavailable"

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = out.width * 0.042f
        setShadowLayer(6f, 2f, 2f, android.graphics.Color.BLACK)
    }

    val padding = out.width * 0.04f
    var y = out.height - padding

    canvas.drawText(addrStr, padding, y, paint)
    y -= paint.textSize * 1.3f
    canvas.drawText(locStr, padding, y, paint)
    y -= paint.textSize * 1.3f
    canvas.drawText(timeStr, padding, y, paint)

    return out
}

private fun saveBitmapToGallery(context: android.content.Context, bitmap: Bitmap) {
    val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        .format(System.currentTimeMillis())

    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "GPSCam_$name")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GPSCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        ?: throw IllegalStateException("MediaStore insert failed")

    resolver.openOutputStream(uri).use { out ->
        if (out == null) throw IllegalStateException("OpenOutputStream failed")
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        contentValues.clear()
        contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, contentValues, null, null)
    }
}

@SuppressLint("MissingPermission")
private suspend fun getLastLocation(context: Context): Location? {
    // 1) 再做一次权限门禁（Lint 最认可，也最安全）
    val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!granted) return null

    // 2) 即使 granted，也必须兜底 SecurityException（权限可能被系统瞬时收回）
    return try {
        val client = LocationServices.getFusedLocationProviderClient(context)
        suspendCancellableCoroutine { cont ->
            client.lastLocation
                .addOnSuccessListener { location -> cont.resume(location) }
                .addOnFailureListener { cont.resume(null) }
        }
    } catch (se: SecurityException) {
        null
    }
}

private var cachedKey: String? = null
private var cachedAddress: String? = null

private fun locationKey(lat: Double, lng: Double): String {
    // 粗粒度缓存：约 10~20m 级别（你也可以改成 4 位/5 位）
    fun r(x: Double) = round(x * 10000.0) / 10000.0
    return "${r(lat)},${r(lng)}"
}

private suspend fun reverseGeocode(
    context: android.content.Context,
    location: android.location.Location
): String? = withContext(Dispatchers.IO) {
    val key = locationKey(location.latitude, location.longitude)
    if (key == cachedKey && !cachedAddress.isNullOrBlank()) return@withContext cachedAddress

    try {
        val geocoder = Geocoder(context, Locale.getDefault())
        @Suppress("DEPRECATION")
        val results = geocoder.getFromLocation(location.latitude, location.longitude, 1)
        val addr = results?.firstOrNull()

        val text = listOfNotNull(
            addr?.adminArea,      // 省/州
            addr?.locality,       // 市
            addr?.subLocality,    // 区
            addr?.thoroughfare    // 路
        ).joinToString(" ").trim()

        val finalText = text.ifBlank { null }
        cachedKey = key
        cachedAddress = finalText
        finalText
    } catch (_: Exception) {
        null
    }
}
