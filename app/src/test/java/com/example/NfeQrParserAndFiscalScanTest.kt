package com.example

import com.example.domain.fiscal.ExternalFiscalLookupStatus
import com.example.domain.fiscal.FiscalDocumentModel
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.LocalOnlyFiscalLookupGateway
import com.example.domain.fiscal.NfeQrParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NfeQrParserAndFiscalScanTest {

  private val validNfcePrefix43 = "3526121122233300018165001000001234100001234"
  private val validNfceKey = validNfcePrefix43 + NfeQrParser.computeModulo11Dv(validNfcePrefix43)

  @Test
  fun `valid 44 digit SP NFC-e key passes modulo 11 CNPJ and IBGE UF validation`() {
    val result = NfeQrParser.parse(validNfceKey)
    assertTrue(result is FiscalParseResult.Valid)
    val parsed = (result as FiscalParseResult.Valid).data
    assertEquals("SP", parsed.ufSigla)
    assertEquals("11.222.333/0001-81", parsed.cnpjFormatted)
    assertEquals(FiscalDocumentModel.NFCE, parsed.model)
    assertEquals("12/2026", parsed.yearMonthLabel)
    assertEquals(64, parsed.accessKeyHash.length)
  }

  @Test
  fun `SEFAZ NFC-e QR URL and CF-e SAT payload extract key and SAT amount accurately`() {
    val url = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=$validNfceKey|2|1|1|ABCD"
    val urlResult = NfeQrParser.parse(url)
    assertTrue(urlResult is FiscalParseResult.Valid)
    assertEquals(validNfceKey, (urlResult as FiscalParseResult.Valid).data.accessKey)

    val satPrefix = "3526121122233300018159001000009999100009999"
    val satKey = satPrefix + NfeQrParser.computeModulo11Dv(satPrefix)
    val satPayload = "$satKey|20261211140000|185.40||SIG"
    val satResult = NfeQrParser.parse(satPayload)
    assertTrue(satResult is FiscalParseResult.Valid)
    val satParsed = (satResult as FiscalParseResult.Valid).data
    assertEquals(FiscalDocumentModel.CFE_SAT, satParsed.model)
    assertEquals(18_540L, satParsed.extractedAmountCents)
  }

  @Test
  fun `NFC-e environment is never used as the purchase amount`() {
    for (version in listOf(2, 3)) for (environment in listOf(1, 2)) {
      val query = "$validNfceKey|$version|$environment" + if (version == 2) "|1|ABCD" else ""
      val parsed = (NfeQrParser.parse("https://example.invalid/nfce?p=$query") as FiscalParseResult.Valid).data
      assertEquals(validNfceKey, parsed.accessKey)
      org.junit.Assert.assertNull(parsed.extractedAmountCents)
    }
  }

  @Test
  fun `invalid check digit CNPJ or non-retail model is rejected`() {
    val badDv = validNfcePrefix43 + ((NfeQrParser.computeModulo11Dv(validNfcePrefix43) + 1) % 10)
    assertTrue(NfeQrParser.parse(badDv) is FiscalParseResult.Invalid)

    val badCnpjPrefix = "3526120000000000000065001000001234100001234"
    val badCnpj = badCnpjPrefix + NfeQrParser.computeModulo11Dv(badCnpjPrefix)
    assertTrue(NfeQrParser.parse(badCnpj) is FiscalParseResult.Invalid)

    val model55Prefix = "3526121122233300018155001000001234100001234"
    val model55Key = model55Prefix + NfeQrParser.computeModulo11Dv(model55Prefix)
    assertTrue(NfeQrParser.parse(model55Key) is FiscalParseResult.Invalid)
  }

  @Test
  fun `local-only fiscal lookup gateway cleanly declares structural offline mode without simulating SEFAZ`() = runBlocking {
    val parsed = (NfeQrParser.parse(validNfceKey) as FiscalParseResult.Valid).data
    val gateway = LocalOnlyFiscalLookupGateway()
    val result = gateway.verifyReceiptOnline(parsed.accessKey, parsed.ufSigla)
    assertTrue(result is ExternalFiscalLookupStatus.NotConfiguredLocalOnly)
  }
}
