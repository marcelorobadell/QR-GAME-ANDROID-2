package com.example

import com.example.domain.fiscal.ReceiptText
import org.junit.Assert.*
import org.junit.Test

class ReceiptTextTest {
  @Test fun selectsTotalFromReceiptWithCashAndChange() {
    assertEquals(319L, ReceiptText.total(listOf("VL. TOTAL", "VALOR A PAGAR R$ 3,19", "VALOR PAGO R$ 5,00", "TROCO 1,81")))
  }
  @Test fun noGuessWhenAmbiguousOrPartial() {
    assertNull(ReceiptText.total(listOf("TOTAL 3,19", "TOTAL 1,81")))
    assertNull(ReceiptText.total(listOf("TOTAL DE TRIBUTOS 1,13", "DINHEIRO 5,00", "TROCO 1,81")))
    assertEquals(123456L, ReceiptText.total(listOf("VALOR TOTAL R$", "1.234,56")))
  }
}
