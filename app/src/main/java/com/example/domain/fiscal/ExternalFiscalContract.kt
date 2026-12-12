package com.example.domain.fiscal

/**
 * Contrato desacoplado para eventuais consultas fiscais externas (Seção 02 & Seção 13).
 *
 * Na arquitetura Local-First atual:
 * - A leitura, parser, validação estrutural (UF IBGE, CNPJ, modelo 65/59, Módulo-11) e o controle
 *   de duplicidade no dispositivo (hash SHA-256) são 100% locais.
 * - Validação estrutural local NÃO equivale à confirmação oficial de autenticidade junto à SEFAZ.
 * - Controle de duplicidade local NÃO impede utilização da mesma nota em dispositivos distintos.
 */
sealed class ExternalFiscalLookupStatus {
  data object NotConfiguredLocalOnly : ExternalFiscalLookupStatus()
  data class Verified(val uf: String, val authorizedTotalCents: Long) : ExternalFiscalLookupStatus()
  data class Unavailable(val reason: String) : ExternalFiscalLookupStatus()
}

interface ExternalFiscalLookupGateway {
  val isLiveSefazConfigured: Boolean
  suspend fun verifyReceiptOnline(accessKey: String, uf: String): ExternalFiscalLookupStatus
}

class LocalOnlyFiscalLookupGateway : ExternalFiscalLookupGateway {
  override val isLiveSefazConfigured: Boolean = false

  override suspend fun verifyReceiptOnline(accessKey: String, uf: String): ExternalFiscalLookupStatus {
    return ExternalFiscalLookupStatus.NotConfiguredLocalOnly
  }
}
