package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.fiscal.FiscalQrDecoder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.ByteBuffer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FiscalQrDecoderTest {
  private val payload = "https://example.invalid/nfce?p=35261211222333000181650010000012341000012340|2|1|1|SAMPLE"
  private val side = 280
  private val qr = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, side, side)

  @Test fun cameraReadsRotatedQrWithCropRowPaddingAndBufferOffset() {
    val margin = 9
    val stride = side + margin * 2 + 16
    val start = 7
    val frame = ByteBuffer.allocate(start + stride * (side + margin * 2))
    for (y in 0 until side) for (x in 0 until side) {
      val luminance = if (qr[y, side - x - 1]) 0 else 255
      frame.put(start + (y + margin) * stride + x + margin, luminance.toByte())
    }
    frame.position(start)
    assertEquals(payload, FiscalQrDecoder.decodePlane(frame, stride, 1, Rect(margin, margin, margin + side, margin + side)))
    assertEquals(start, frame.position())
  }

  @Test fun selectedJpegReturnsQrAndBlankPhotoReturnsNoResult() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val photo = File.createTempFile("qr-test-", ".jpg", context.cacheDir)
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(side * side) { if (qr[it % side, it / side]) Color.BLACK else Color.WHITE }
    try {
      bitmap.setPixels(pixels, 0, side, 0, 0, side, side)
      photo.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
      assertEquals(payload, FiscalQrDecoder.decodePhoto(context.contentResolver, Uri.fromFile(photo)))
      bitmap.eraseColor(Color.WHITE)
      photo.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
      assertNull(FiscalQrDecoder.decodePhoto(context.contentResolver, Uri.fromFile(photo)))
    } finally {
      bitmap.recycle()
      photo.delete()
    }
  }
}
