package com.example.domain.fiscal

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.IOException
import java.nio.ByteBuffer

object FiscalQrDecoder {
  private fun decode(source: LuminanceSource): String? = try {
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
  } catch (_: ReaderException) {
    null
  }

  // Only the luminance plane is needed. A camera row may have padding.
  fun decodePlane(buffer: ByteBuffer, rowStride: Int, pixelStride: Int, crop: Rect): String? {
    val width = crop.width()
    val height = crop.height()
    if (width <= 0 || height <= 0) return null
    val input = buffer.duplicate()
    val base = input.position() + crop.top * rowStride + crop.left * pixelStride
    if (base < 0 || base.toLong() + (height - 1L) * rowStride + (width - 1L) * pixelStride >= input.limit()) return null
    val pixels = ByteArray(width * height)
    for (row in 0 until height) {
      val start = base + row * rowStride
      if (pixelStride == 1) {
        input.position(start)
        input.get(pixels, row * width, width)
      } else {
        for (x in 0 until width) pixels[row * width + x] = input.get(start + x * pixelStride)
      }
    }
    return decode(PlanarYUVLuminanceSource(pixels, width, height, 0, 0, width, height, false))
  }

  fun decodePhoto(resolver: ContentResolver, uri: Uri): String? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Imagem ilegível")
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 2560 ||
      (bounds.outWidth.toLong() / options.inSampleSize) * (bounds.outHeight / options.inSampleSize) > 2_500_000) {
      options.inSampleSize *= 2
    }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
      ?: throw IOException("Imagem ilegível")
    return try {
      val w = bitmap.width
      val h = bitmap.height
      val pixels = IntArray(w * h)
      bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
      decode(RGBLuminanceSource(w, h, pixels))
    } finally {
      bitmap.recycle()
    }
  }
}
