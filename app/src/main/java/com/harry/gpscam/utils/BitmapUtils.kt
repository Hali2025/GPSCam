package com.harry.gpscam.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream

/**
 * MVP 版本：把 ImageProxy (YUV_420_888) 转成 Bitmap
 * 注意：性能不是最优，但足够跑通“水印合成”主链路。
 */
fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    val nv21 = yuv420888ToNv21(image)
    val yuvImage = YuvImage(
        nv21,
        ImageFormat.NV21,
        image.width,
        image.height,
        null
    )
    val out = ByteArrayOutputStream()
    yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 95, out)
    val jpegBytes = out.toByteArray()
    return BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
}

private fun yuv420888ToNv21(image: ImageProxy): ByteArray {
    val yPlane = image.planes[0].buffer
    val uPlane = image.planes[1].buffer
    val vPlane = image.planes[2].buffer

    val ySize = yPlane.remaining()
    val uSize = uPlane.remaining()
    val vSize = vPlane.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)

    // Y
    yPlane.get(nv21, 0, ySize)

    // NV21 = VU interleaved
    // 这里直接把 V + U 拼起来（常见实现方式），能满足大多数机型的 MVP 需求
    vPlane.get(nv21, ySize, vSize)
    uPlane.get(nv21, ySize + vSize, uSize)

    return nv21
}
