package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.AtomicFile
import com.example.BuildConfig
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest

/** Only the resized image is retained, inside the app's private, non-backed-up directory. */
class ProfilePhotoStore(context: Context) {
  private val resolver = context.applicationContext.contentResolver
  private val directory = File(context.noBackupFilesDir, if (BuildConfig.QR_FRIENDS_STAGING) "qa-profile-photos" else "profile-photos")

  private fun file(accountId: String): AtomicFile {
    val digest = MessageDigest.getInstance("SHA-256").digest(accountId.toByteArray(Charsets.UTF_8))
    return AtomicFile(File(directory, digest.joinToString("") { "%02x".format(it) } + ".jpg"))
  }

  @Synchronized
  fun read(accountId: String): Bitmap? = try {
    file(accountId).openRead().use { BitmapFactory.decodeStream(it) }
  } catch (_: FileNotFoundException) {
    null
  }

  fun thumbnail(uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Imagem inválida" }
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    while (longest / options.inSampleSize > 768) {
      options.inSampleSize *= 2
    }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
      ?: throw IOException("Não foi possível abrir a imagem")
    val orientation = try {
      resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
      }
    } catch (_: IOException) {
      null
    }
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
    }
    return if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  @Synchronized
  fun write(accountId: String, bitmap: Bitmap) {
    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Pasta de fotos indisponível")
    val target = file(accountId)
    val output = target.startWrite()
    try {
      if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) throw IOException("Falha ao salvar foto")
      target.finishWrite(output)
    } catch (error: Exception) {
      target.failWrite(output)
      throw error
    }
  }

  @Synchronized
  fun delete(accountId: String) {
    val target = file(accountId)
    target.delete()
    check(!target.baseFile.exists()) { "Não foi possível remover a foto" }
  }
}
