package com.example.domain.fiscal

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

enum class FiscalDocumentModel(val code: String, val label: String, val isEligibleForQrCash: Boolean) {
  NFCE("65", "NFC-e (Consumidor)", true),
  CFE_SAT("59", "CF-e SAT", true),
  NFE("55", "NF-e (Modelo 55)", false),
}

data class ParsedFiscalKey(
  val accessKey: String,
  val accessKeyHash: String,
  val ufCode: String,
  val ufSigla: String,
  val yearMonthLabel: String,
  val cnpjRaw: String,
  val cnpjFormatted: String,
  val model: FiscalDocumentModel,
  val series: String,
  val documentNumber: String,
  val extractedAmountCents: Long?,
  val sourceFormat: String,
)

sealed class FiscalParseResult {
  data class Valid(val data: ParsedFiscalKey) : FiscalParseResult()
  data class Invalid(val reason: String, val extractedDigits: String? = null) : FiscalParseResult()
}

/**
 * Pure Kotlin parser & structural validator for Brazilian NFC-e / CF-e QR payloads and 44-digit access keys.
 * Validates IBGE UF code, AAMM, CNPJ check digits, fiscal model (65/59), and NF-e Modulo-11 check digit.
 * Does NOT perform live SEFAZ portal validation (that happens server-side in backend SefazAdapterResolver).
 */
object NfeQrParser {

  private val ufByIbgeCode = mapOf(
    "11" to "RO", "12" to "AC", "13" to "AM", "14" to "RR", "15" to "PA", "16" to "AP", "17" to "TO",
    "21" to "MA", "22" to "PI", "23" to "CE", "24" to "RN", "25" to "PB", "26" to "PE", "27" to "AL", "28" to "SE", "29" to "BA",
    "31" to "MG", "32" to "ES", "33" to "RJ", "35" to "SP",
    "41" to "PR", "42" to "SC", "43" to "RS",
    "50" to "MS", "51" to "MT", "52" to "GO", "53" to "DF",
  )

  private val key44Regex = Regex("(?<!\\d)(\\d{44})(?!\\d)")

  fun parse(rawInput: String): FiscalParseResult {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank()) {
      return FiscalParseResult.Invalid("Informe a chave de 44 dígitos ou cole a URL do QR Code NFC-e/CF-e.")
    }

    val isUrl = trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)
    val match = key44Regex.find(trimmed)
    val digitsOnlyFallback = trimmed.filter(Char::isDigit)
    val key = match?.groupValues?.get(1) ?: if (digitsOnlyFallback.length == 44) digitsOnlyFallback else null

    if (key == null || key.length != 44) {
      return FiscalParseResult.Invalid(
        reason = "Não foi possível localizar uma chave fiscal válida de 44 dígitos no conteúdo informado.",
        extractedDigits = digitsOnlyFallback.takeIf { it.isNotEmpty() },
      )
    }

    val ufCode = key.substring(0, 2)
    val ufSigla = ufByIbgeCode[ufCode]
      ?: return FiscalParseResult.Invalid("Código UF IBGE inválido ($ufCode) na chave de acesso.", key)

    val yy = key.substring(2, 4)
    val mm = key.substring(4, 6).toIntOrNull()
    if (mm == null || mm !in 1..12) {
      return FiscalParseResult.Invalid("Mês de emissão inválido na chave de acesso (AAMM=${key.substring(2, 6)}).", key)
    }

    val cnpj = key.substring(6, 20)
    if (!isValidCnpj(cnpj)) {
      return FiscalParseResult.Invalid("CNPJ do emitente inválido na chave fiscal.", key)
    }

    val modelCode = key.substring(20, 22)
    val model = FiscalDocumentModel.entries.find { it.code == modelCode }
      ?: return FiscalParseResult.Invalid("Modelo fiscal ($modelCode) não reconhecido; apenas NFC-e (65) e CF-e SAT (59) são elegíveis.", key)

    if (!model.isEligibleForQrCash) {
      return FiscalParseResult.Invalid("Modelo ${model.label} não é elegível; escaneie uma NFC-e (65) ou CF-e SAT (59).", key)
    }

    val expectedDv = computeModulo11Dv(key.substring(0, 43))
    val actualDv = key.substring(43, 44).toInt()
    if (expectedDv != actualDv) {
      return FiscalParseResult.Invalid("Dígito verificador Módulo-11 inválido (esperado $expectedDv, encontrado $actualDv).", key)
    }

    val series = key.substring(22, 25)
    val docNumber = key.substring(25, 34)
    val satAmountCents = if (model == FiscalDocumentModel.CFE_SAT && !isUrl) extractSatAmountCents(trimmed) else null
    val sourceFormat = when {
      isUrl -> "URL QR Code NFC-e"
      trimmed.contains("|") -> "Payload CF-e / QR Pipe"
      else -> "Chave de Acesso 44 dígitos"
    }

    return FiscalParseResult.Valid(
      ParsedFiscalKey(
        accessKey = key,
        accessKeyHash = sha256(key),
        ufCode = ufCode,
        ufSigla = ufSigla,
        yearMonthLabel = "%02d/20%s".format(Locale.US, mm, yy),
        cnpjRaw = cnpj,
        cnpjFormatted = "${cnpj.substring(0, 2)}.${cnpj.substring(2, 5)}.${cnpj.substring(5, 8)}/${cnpj.substring(8, 12)}-${cnpj.substring(12, 14)}",
        model = model,
        series = series,
        documentNumber = docNumber,
        extractedAmountCents = satAmountCents,
        sourceFormat = sourceFormat,
      ),
    )
  }

  fun computeModulo11Dv(first43Digits: String): Int {
    require(first43Digits.length == 43 && first43Digits.all(Char::isDigit)) {
      "A base para o dígito verificador deve conter exatamente 43 dígitos numéricos."
    }
    var sum = 0
    var weight = 2
    for (i in 42 downTo 0) {
      val digit = first43Digits[i] - '0'
      sum += digit * weight
      weight = if (weight == 9) 2 else weight + 1
    }
    val remainder = sum % 11
    return if (remainder == 0 || remainder == 1) 0 else 11 - remainder
  }

  fun isValidCnpj(cnpj: String): Boolean {
    if (cnpj.length != 14 || !cnpj.all(Char::isDigit)) return false
    if (cnpj.all { it == cnpj[0] }) return false

    val weights1 = intArrayOf(5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)
    val weights2 = intArrayOf(6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)

    val sum1 = weights1.indices.sumOf { (cnpj[it] - '0') * weights1[it] }
    val rem1 = sum1 % 11
    val d1 = if (rem1 < 2) 0 else 11 - rem1
    if (d1 != (cnpj[12] - '0')) return false

    val sum2 = weights2.indices.sumOf { (cnpj[it] - '0') * weights2[it] }
    val rem2 = sum2 % 11
    val d2 = if (rem2 < 2) 0 else 11 - rem2
    return d2 == (cnpj[13] - '0')
  }

  fun sha256(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(Locale.US, it) }
  }

  private fun extractSatAmountCents(payload: String): Long? {
    if (!payload.contains("|")) return null
    val parts = payload.split("|")
    if (parts.size >= 3 && key44Regex.matches(parts[0].trim())) {
      val rawAmount = parts[2].trim().replace(',', '.')
      val bd = rawAmount.toBigDecimalOrNull() ?: return null
      if (bd > BigDecimal.ZERO) {
        return runCatching {
          val scaled = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.DOWN)
          if (scaled > BigDecimal(10_000_000_000L)) return null
          scaled.longValueExact()
        }.getOrNull()
      }
    }
    return null
  }
}
