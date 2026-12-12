package com.example.domain.referrals

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

sealed class ReferralIdValidationResult {
  data class Valid(val normalizedId: String) : ReferralIdValidationResult()
  data class Invalid(val reason: String) : ReferralIdValidationResult()
}

/**
 * Validação estrita do identificador numérico de indicação (4 a 8 dígitos).
 * Preserva integralmente zeros à esquerda (ex.: "0123", "00004567").
 */
object ReferralIdValidator {
  private val numeric4to8Regex = Regex("^\\d{4,8}$")

  fun normalize(raw: String): String = raw.trim()

  fun isValid(raw: String): Boolean = numeric4to8Regex.matches(normalize(raw))

  fun validate(raw: String): ReferralIdValidationResult {
    val clean = normalize(raw)
    val err = validationErrorOrNull(clean)
    return if (err == null) {
      ReferralIdValidationResult.Valid(clean)
    } else {
      ReferralIdValidationResult.Invalid(err)
    }
  }

  fun validationErrorOrNull(raw: String): String? {
    val clean = normalize(raw)
    return when {
      clean.isEmpty() -> "Informe uma ID numérica entre 4 e 8 dígitos."
      !clean.all { it in '0'..'9' } -> "A ID deve conter apenas dígitos numéricos (0-9), preservando zeros à esquerda."
      clean.length !in 4..8 -> "A ID numérica deve possuir entre 4 e 8 dígitos (ex.: 0123 ou 12345678)."
      else -> null
    }
  }
}

/**
 * Estrutura conceitual do registro público externo (Seção 08), estritamente sem dados privados:
 * proibido incluir senhas, hashes, e-mails, logins, saldos, evolução ou dados fiscais.
 */
@JsonClass(generateAdapter = true)
data class PublicReferralUserEntry(
  val id: String,
  @Json(name = "public_alias") val publicAlias: String? = null,
)

@JsonClass(generateAdapter = true)
data class PublicReferralEventEntry(
  @Json(name = "event_id") val eventId: String,
  @Json(name = "referrer_id") val referrerId: String,
  @Json(name = "referred_id") val referredId: String,
  val status: String,
)

@JsonClass(generateAdapter = true)
data class PublicReferralRegistryDocument(
  val version: String = "1",
  val users: List<PublicReferralUserEntry> = emptyList(),
  val referrals: List<PublicReferralEventEntry> = emptyList(),
)

data class ReferralEventRecord(
  val eventId: String,
  val referrerId: String,
  val referredId: String,
  val status: String,
  val ownershipProofFingerprint: String,
)

sealed class ReferralIdAvailability {
  data object Available : ReferralIdAvailability()
  data class Unavailable(val reason: String) : ReferralIdAvailability()
  data class PendingExternalApproval(val message: String) : ReferralIdAvailability()
}

sealed class ReferralGatewayResult {
  data class Confirmed(val message: String) : ReferralGatewayResult()
  data class QueuedPendingApproval(val message: String) : ReferralGatewayResult()
  data class Rejected(val reason: String) : ReferralGatewayResult()
}

/**
 * Contrato para futura integração externa do sistema QR Friends (Seções 08, 09 e 20).
 * A infraestrutura externa (ex.: leitor JSON público no GitHub + intermediário mínimo autorizado)
 * permanece pendente de aprovação arquitetural; nenhum token/segredo é incorporado no APK.
 */
interface ReferralRegistryGateway {
  val isExternalInfrastructureApproved: Boolean

  suspend fun checkIdAvailability(referralId: String): ReferralIdAvailability

  suspend fun registerPlayerId(
    referralId: String,
    publicAlias: String,
    ownershipProofFingerprint: String,
  ): ReferralGatewayResult

  suspend fun submitReferralEvent(event: ReferralEventRecord): ReferralGatewayResult

  suspend fun fetchValidatedEventsForReferrer(referrerId: String): List<ReferralEventRecord>
}

class PendingApprovalReferralGateway : ReferralRegistryGateway {
  override val isExternalInfrastructureApproved: Boolean = false

  override suspend fun checkIdAvailability(referralId: String): ReferralIdAvailability {
    val err = ReferralIdValidator.validationErrorOrNull(referralId)
    if (err != null) return ReferralIdAvailability.Unavailable(err)
    return ReferralIdAvailability.PendingExternalApproval(
      "Formato válido (${ReferralIdValidator.normalize(referralId)}). Registro global aguarda aprovação da infraestrutura externa.",
    )
  }

  override suspend fun registerPlayerId(
    referralId: String,
    publicAlias: String,
    ownershipProofFingerprint: String,
  ): ReferralGatewayResult {
    val err = ReferralIdValidator.validationErrorOrNull(referralId)
    if (err != null) return ReferralGatewayResult.Rejected(err)
    return ReferralGatewayResult.QueuedPendingApproval(
      "ID $referralId vinculada localmente; publicação externa aguarda aprovação da infraestrutura.",
    )
  }

  override suspend fun submitReferralEvent(event: ReferralEventRecord): ReferralGatewayResult {
    return ReferralGatewayResult.QueuedPendingApproval(
      "Evento ${event.eventId} registrado localmente para processamento idempotente quando o serviço externo for aprovado.",
    )
  }

  override suspend fun fetchValidatedEventsForReferrer(referrerId: String): List<ReferralEventRecord> {
    return emptyList()
  }
}
