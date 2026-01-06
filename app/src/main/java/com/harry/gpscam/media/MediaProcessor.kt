package com.harry.gpscam.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.location.Location
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

fun decodeBitmapFromFile(file: File): Bitmap {
    return BitmapFactory.decodeFile(file.absolutePath)
        ?: throw IllegalStateException("Decode file failed")
}

fun rotateByExif(bitmap: Bitmap, file: File): Bitmap {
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

fun drawTimeAndLocationWatermark(
    src: Bitmap,
    location: Location?,
    address: String?
): Bitmap {
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)

    val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        .format(System.currentTimeMillis())

    val locStr = if (location != null) {
        String.format(Locale.US, "Lat: %.6f, Lng: %.6f", location.latitude, location.longitude)
    } else "Location unavailable"

    val addrStr = address ?: "Address unavailable"

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = out.width * 0.042f
        setShadowLayer(6f, 2f, 2f, Color.BLACK)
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

fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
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
    var uri: Uri? = null
    try {
        uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IllegalStateException("MediaStore insert failed")

        resolver.openOutputStream(uri).use { out ->
            if (out == null) throw IllegalStateException("OpenOutputStream failed")
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            if (!ok) throw IllegalStateException("Bitmap compress failed")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
    } catch (e: Exception) {
        uri?.let { runCatching { resolver.delete(it, null, null) } }
        throw e
    }
}
