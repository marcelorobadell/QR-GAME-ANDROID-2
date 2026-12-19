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

enum class RemoteRegistrationStatus(val label: String) {
  NOT_REGISTERED("Não registrada no QR Friends"),
  PENDING("Registro pendente de envio"),
  REGISTERED("Ativa no QR Friends"),
  CONFLICT_LEGACY("ID já ocupada em outro aparelho"),
  KEY_LOST("Chave do aparelho ausente"),
  DELETION_PENDING("Exclusão integral pendente"),
  DELETION_CONFIRMED("Exclusão confirmada no QR Friends. Falta apagar os dados do aparelho."),
}

enum class RemoteSyncPhase {
  IDLE,
  CHECKING,
  SYNCING,
  SYNCED,
  PENDING_RETRY,
  ERROR,
}

@JsonClass(generateAdapter = true)
data class PublicReferralUserEntry(
  val id: String,
  @Json(name = "public_key") val publicKey: String? = null,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "referred_by") val referredBy: String? = null,
  @Json(name = "key_rotated_at") val keyRotatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class PublicReferralEventEntry(
  @Json(name = "event_id") val eventId: String,
  val type: String = "referral.created",
  val role: String? = null,
  @Json(name = "referrer_id") val referrerId: String,
  @Json(name = "referee_id") val refereeId: String,
  @Json(name = "created_at") val createdAt: String,
)

@JsonClass(generateAdapter = true)
data class PublicReferralRegistryDocument(
  val version: Int = 2,
  @Json(name = "updated_at") val updatedAt: String? = null,
  val users: List<PublicReferralUserEntry> = emptyList(),
  val referrals: List<PublicReferralEventEntry> = emptyList(),
)

data class ReferralPrivacyEvent(val eventId: String, val role: String, val createdAt: String)

sealed class RemotePrivacyOutcome {
  data class Confirmed(val events: List<ReferralPrivacyEvent>) : RemotePrivacyOutcome()
  data class Unavailable(val message: String) : RemotePrivacyOutcome()
}

data class RemoteHealthInfo(
  val status: String,
  val apiVersion: String,
  val schemaVersion: Int,
  val serverTimeSeconds: Long,
  val githubReachable: Boolean,
  val storageDurableObject: String,
  val registryPath: String,
)

sealed class ReferralIdAvailability {
  data class Available(val id: String, val serverTimeSeconds: Long) : ReferralIdAvailability()
  data class Occupied(val id: String, val reason: String, val serverTimeSeconds: Long?) : ReferralIdAvailability()
  data class InvalidFormat(val reason: String) : ReferralIdAvailability()
  data class NetworkError(val reason: String, val isRateLimited: Boolean = false) : ReferralIdAvailability()
}

sealed class ReferralValidationOutcome {
  data class Valid(
    val referrerId: String,
    val referrerCreatedAt: String?,
  ) : ReferralValidationOutcome()

  data class Rejected(
    val code: String,
    val reason: String,
  ) : ReferralValidationOutcome()

  data class NetworkError(
    val reason: String,
    val isRateLimited: Boolean = false,
  ) : ReferralValidationOutcome()
}

sealed class RemoteRegisterOutcome {
  data class Confirmed(
    val userId: String,
    val createdAt: String,
    val referredBy: String?,
    val referralEvent: PublicReferralEventEntry?,
    val commitSha: String?,
    val serverTimeSeconds: Long,
  ) : RemoteRegisterOutcome()

  data class ConflictAlreadyRegistered(val message: String) : RemoteRegisterOutcome()
  data class ReferrerNotFound(val message: String) : RemoteRegisterOutcome()
  data class Rejected(val code: String, val message: String) : RemoteRegisterOutcome()
  data class TransientError(
    val code: String,
    val message: String,
    val isRateLimited: Boolean = false,
  ) : RemoteRegisterOutcome()
}

sealed class RemoteSyncOutcome {
  data class Success(
    val userId: String,
    val events: List<PublicReferralEventEntry>,
    val count: Int,
    val totalMatching: Int,
    val cursor: String?,
    val hasMore: Boolean,
    val serverTimeSeconds: Long,
    val privacyEvents: List<ReferralPrivacyEvent> = emptyList(),
  ) : RemoteSyncOutcome()

  data class AuthError(val code: String, val message: String) : RemoteSyncOutcome()
  data class TransientError(
    val code: String,
    val message: String,
    val isRateLimited: Boolean = false,
  ) : RemoteSyncOutcome()
}

sealed class RemoteAuthVerifyOutcome {
  data class Verified(
    val userId: String,
    val createdAt: String?,
    val referredBy: String?,
    val serverTimeSeconds: Long,
  ) : RemoteAuthVerifyOutcome()

  data class AuthRejected(val code: String, val message: String) : RemoteAuthVerifyOutcome()
  data class TransientError(val code: String, val message: String) : RemoteAuthVerifyOutcome()
}

sealed class RemoteKeyRotateOutcome {
  data class Rotated(
    val userId: String,
    val commitSha: String?,
    val serverTimeSeconds: Long,
  ) : RemoteKeyRotateOutcome()

  data class AuthRejected(val code: String, val message: String) : RemoteKeyRotateOutcome()
  data class TransientError(val code: String, val message: String) : RemoteKeyRotateOutcome()
}

sealed class RemoteDeleteOutcome {
  data class Confirmed(val userId: String, val alreadyDeleted: Boolean) : RemoteDeleteOutcome()
  data class NotConfirmed(val code: String, val message: String) : RemoteDeleteOutcome()
}

/**
 * Contrato definitivo do cliente QR Friends integrado à API Cloudflare Worker (qr-game-api v1.2.0).
 * Nenhum segredo, PAT ou senha local trafega por este contrato.
 */
sealed class FiscalReview {
  data class Approved(val cents: Long) : FiscalReview()
  data object Pending : FiscalReview()
  data object Duplicate : FiscalReview()
  data object Offline : FiscalReview()
}

interface ReferralRegistryGateway {
  suspend fun reviewFiscal(id: String, alias: String, claim: String, key: String, cents: Long): FiscalReview = FiscalReview.Offline
  suspend fun checkReferralPrivacy(referralId: String, keyAlias: String, eventIds: List<String>): RemotePrivacyOutcome =
    RemotePrivacyOutcome.Unavailable("Reconciliação de privacidade indisponível.")

  // Default fails closed for offline/test/legacy implementations.
  suspend fun deletePlayer(referralId: String, keyAlias: String, idempotencyKey: String): RemoteDeleteOutcome =
    RemoteDeleteOutcome.NotConfirmed("DELETE_UNAVAILABLE", "Exclusão remota não disponível.")

  suspend fun checkHealth(): Result<RemoteHealthInfo>

  suspend fun checkIdAvailability(referralId: String): ReferralIdAvailability

  suspend fun validateReferral(
    candidateId: String,
    referredBy: String,
  ): ReferralValidationOutcome

  suspend fun registerPlayerId(
    referralId: String,
    referredBy: String?,
    keyAlias: String,
    idempotencyKey: String,
  ): RemoteRegisterOutcome

  suspend fun syncReferralsPage(
    referralId: String,
    keyAlias: String,
    since: String?,
    limit: Int = 100,
  ): RemoteSyncOutcome

  suspend fun verifyAuth(
    referralId: String,
    keyAlias: String,
  ): RemoteAuthVerifyOutcome

  suspend fun rotateKey(
    referralId: String,
    currentKeyAlias: String,
    newPublicKeyBase64Url: String,
    idempotencyKey: String,
  ): RemoteKeyRotateOutcome
}
