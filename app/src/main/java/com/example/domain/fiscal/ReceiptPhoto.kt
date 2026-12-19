package com.example.domain.fiscal

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.android.gms.tasks.Tasks

object ReceiptPhoto {
  suspend fun total(context: Context, uri: Uri, key: String): Long = withContext(Dispatchers.IO) {
    val image = InputImage.fromFilePath(context, uri)
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
      val text = Tasks.await(reader.process(image))
      val qr = FiscalQrDecoder.decodePhoto(context.contentResolver, uri)
      val parsed = qr?.let { NfeQrParser.parse(it) } as? FiscalParseResult.Valid
      val printed = Regex("""(?<!\d)(?:\d[ \t\r\n]*){43}\d(?!\d)""")
        .findAll(text.text).map { it.value.filter(Char::isDigit) }
      require(parsed?.data?.accessKey == key || (parsed == null && key in printed)) {
        "Inclua a chave ou o QR da mesma nota na foto."
      }
      // Put OCR fragments from the same printed row together, including right-aligned prices.
      val lines = text.textBlocks.flatMap { it.lines }.filter { it.boundingBox != null }
        .sortedBy { it.boundingBox!!.centerY() }
      val rows = mutableListOf<MutableList<com.google.mlkit.vision.text.Text.Line>>()
      for (line in lines) {
        val first = rows.lastOrNull()?.firstOrNull()?.boundingBox
        val box = line.boundingBox!!
        if (first != null && kotlin.math.abs(first.centerY() - box.centerY()) <= minOf(first.height(), box.height()) / 2)
          rows.last().add(line)
        else rows.add(mutableListOf(line))
      }
      requireNotNull(ReceiptText.total(rows.map { row -> row.sortedBy { it.boundingBox!!.left }.joinToString(" ") { it.text } })) {
        "O total ficou ilegível ou ambíguo. Fotografe a nota novamente."
      }
    } finally { reader.close() }
  }
}
