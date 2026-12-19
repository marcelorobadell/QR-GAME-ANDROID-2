package com.example.domain.fiscal

import java.text.Normalizer
import java.util.Locale

object ReceiptText {
  private val label = Regex("""^(?:(?:VALOR|VLR|VL)\.?\s+(?:TOTAL|A PAGAR)|TOTAL(?:\s+(?:A PAGAR|DA (?:NOTA|COMPRA)))?)\b""")
  private val price = Regex("""(?:R\$\s*)?(\d{1,3}(?:\.\d{3})+|\d+),(\d{2})\s*$""")

  fun total(lines: List<String>): Long? {
    val clean = lines.map { Normalizer.normalize(it.uppercase(Locale.ROOT), Normalizer.Form.NFD)
      .replace(Regex("\\p{M}+"), "").trim() }
    val amounts = mutableSetOf<Long>()
    for ((index, line) in clean.withIndex()) {
      val prefix = label.find(line) ?: continue
      val rest = line.substring(prefix.range.last + 1).trim().trimStart(':').trim()
      val field = if (rest.isEmpty() || rest == "R$") clean.getOrNull(index + 1).orEmpty() else rest
      val match = price.matchEntire(field) ?: continue
      val cents = (match.groupValues[1].replace(".", "") + match.groupValues[2]).toLongOrNull() ?: continue
      if (cents in 1..10_000_000_000L) amounts.add(cents)
    }
    return amounts.singleOrNull()
  }
}
