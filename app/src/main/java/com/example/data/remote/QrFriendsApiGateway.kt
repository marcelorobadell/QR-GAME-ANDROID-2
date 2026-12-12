package com.example.data.remote

import com.example.data.security.QrFriendsCrypto
import com.example.domain.referrals.PublicReferralEventEntry
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.example.domain.referrals.ReferralRegistryGateway
import com.example.domain.referrals.ReferralValidationOutcome
import com.example.domain.referrals.RemoteAuthVerifyOutcome
import com.example.domain.referrals.RemoteHealthInfo
import com.example.domain.referrals.RemoteKeyRotateOutcome
import com.example.domain.referrals.RemoteRegisterOutcome
import com.example.domain.referrals.RemoteSyncOutcome
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection
import kotlin.math.abs

data class HttpRequestSpec(
  val method: String,
  val url: String,
  val headers: Map<String, String> = emptyMap(),
  val bodyBytes: ByteArray? = null,
)

data class HttpResponseData(
  val statusCode: Int,
  val bodyText: String,
)

interface HttpTransport {
  @Throws(IOException::class)
  fun execute(request: HttpRequestSpec): HttpResponseData
}

class HttpsUrlConnectionTransport(
  private val connectTimeoutMs: Int = 10_000,
  private val readTimeoutMs: Int = 15_000,
) : HttpTransport {
  override fun execute(request: HttpRequestSpec): HttpResponseData {
    val connection = (URL(request.url).openConnection() as? HttpsURLConnection)
      ?: throw IOException("Conexão HTTPS obrigatória para QR Friends.")
    return try {
      connection.requestMethod = request.method
      connection.connectTimeout = connectTimeoutMs
      connection.readTimeout = readTimeoutMs
      connection.useCaches = false
      connection.doInput = true
      request.headers.forEach { (key, value) ->
        connection.setRequestProperty(key, value)
      }
      val body = request.bodyBytes
      if (body != null && (request.method == "POST" || request.method == "PUT")) {
        connection.doOutput = true
        connection.setFixedLengthStreamingMode(body.size)
        connection.outputStream.use { os ->
          os.write(body)
          os.flush()
        }
      }
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
      HttpResponseData(statusCode = code, bodyText = text)
    } finally {
      connection.disconnect()
    }
  }
}

/**
 * Transporte offline seguro para testes locais que não configuram mock HTTP explícito.
 * Impede qualquer disparo acidental para produção durante testes unitários.
 */
class DisconnectedTestTransport : HttpTransport {
  override fun execute(request: HttpRequestSpec): HttpResponseData {
    throw IOException("Transporte HTTP offline em ambiente de teste isolado.")
  }
}

@JsonClass(generateAdapter = true)
data class UserCheckRequestDto(val id: String)

@JsonClass(generateAdapter = true)
data class UserRegisterRequestDto(
  val id: String,
  @Json(name = "public_key") val publicKey: String,
  @Json(name = "referred_by") val referredBy: String? = null,
)

@JsonClass(generateAdapter = true)
data class ReferralValidateRequestDto(
  val id: String,
  @Json(name = "referred_by") val referredBy: String,
)

@JsonClass(generateAdapter = true)
data class ReferralSyncRequestDto(
  val since: String? = null,
  val limit: Int = 100,
)

@JsonClass(generateAdapter = true)
data class RotateKeyRequestDto(
  @Json(name = "new_public_key") val newPublicKey: String,
)

/**
 * Implementação definitiva do cliente QR Friends conectado ao Worker Cloudflare `qr-game-api` v1.2.0.
 * - Nenhuma credencial local (login, senha, saldo, dados fiscais) é enviada.
 * - Assinatura canônica `QRGAME-V1` usando exatamente os bytes UTF-8 transmitidos.
 */
class QrFriendsApiGateway(
  private val crypto: QrFriendsCrypto,
  private val transport: HttpTransport = HttpsUrlConnectionTransport(),
  private val moshi: Moshi = Moshi.Builder().build(),
  private val baseUrl: String = OFFICIAL_BASE_URL,
  private val nowEpochSecondsProvider: () -> Long = { System.currentTimeMillis() / 1000L },
) : ReferralRegistryGateway {

  @Volatile
  private var serverClockOffsetSeconds: Long = 0L

  private val checkReqAdapter = moshi.adapter(UserCheckRequestDto::class.java)
  private val registerReqAdapter = moshi.adapter(UserRegisterRequestDto::class.java)
  private val validateReqAdapter = moshi.adapter(ReferralValidateRequestDto::class.java)
  private val syncReqAdapter = moshi.adapter(ReferralSyncRequestDto::class.java)
  private val rotateReqAdapter = moshi.adapter(RotateKeyRequestDto::class.java)

  override suspend fun checkHealth(): Result<RemoteHealthInfo> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = transport.execute(
        HttpRequestSpec(
          method = "GET",
          url = "$baseUrl/v1/health",
          headers = mapOf("Accept" to "application/json"),
        ),
      )
      if (resp.statusCode !in 200..299) {
        val err = parseError(resp.bodyText)
        throw IOException(err.message ?: "Falha ao consultar saúde do serviço (${resp.statusCode}).")
      }
      val root = JSONObject(resp.bodyText)
      if (!root.optBoolean("ok", false)) {
        throw IOException("Resposta inválida do endpoint /v1/health.")
      }
      val data = root.getJSONObject("data")
      val serverTime = data.optLong("server_time", 0L)
      updateClockOffsetIfPresent(serverTime)
      RemoteHealthInfo(
        apiVersion = data.optString("api_version", "unknown"),
        schemaVersion = data.optInt("schema_version", 2),
        serverTimeSeconds = serverTime,
        githubReachable = data.optJSONObject("github")?.optBoolean("reachable", false) == true,
      )
    }
  }

  override suspend fun checkIdAvailability(referralId: String): ReferralIdAvailability =
    withContext(Dispatchers.IO) {
      val normalized = when (val validation = ReferralIdValidator.validate(referralId)) {
        is ReferralIdValidationResult.Valid -> validation.normalizedId
        is ReferralIdValidationResult.Invalid -> return@withContext ReferralIdAvailability.InvalidFormat(validation.reason)
      }

      val bodyBytes = checkReqAdapter.toJson(UserCheckRequestDto(id = normalized))
        .toByteArray(StandardCharsets.UTF_8)

      val resp = try {
        transport.execute(
          HttpRequestSpec(
            method = "POST",
            url = "$baseUrl/v1/users/check",
            headers = mapOf(
              "Accept" to "application/json",
              "Content-Type" to "application/json",
            ),
            bodyBytes = bodyBytes,
          ),
        )
      } catch (e: IOException) {
        return@withContext ReferralIdAvailability.NetworkError(
          reason = "Sem conexão para consultar disponibilidade da ID $normalized.",
        )
      }

      if (resp.statusCode == 429) {
        return@withContext ReferralIdAvailability.NetworkError(
          reason = "Muitas consultas em sequência. Aguarde alguns segundos e tente novamente.",
          isRateLimited = true,
        )
      }

      val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
        ?: return@withContext ReferralIdAvailability.NetworkError("Resposta inválida ao consultar ID $normalized.")

      if (!root.optBoolean("ok", false) || resp.statusCode !in 200..299) {
        val err = parseError(resp.bodyText)
        return@withContext when (err.code) {
          "INVALID_ID_FORMAT", "INVALID_ID_TYPE" -> ReferralIdAvailability.InvalidFormat(err.message ?: "Formato de ID inválido.")
          "RATE_LIMITED" -> ReferralIdAvailability.NetworkError(err.message ?: "Limite de consultas atingido.", isRateLimited = true)
          else -> ReferralIdAvailability.NetworkError(err.message ?: "Falha temporária (${resp.statusCode}).")
        }
      }

      val data = root.optJSONObject("data")
        ?: return@withContext ReferralIdAvailability.NetworkError("Payload incompleto de disponibilidade.")
      val serverTime = data.optLong("server_time", 0L)
      updateClockOffsetIfPresent(serverTime)
      val validFormat = data.optBoolean("valid_format", true)
      val available = data.optBoolean("available", false)
      val registered = data.optBoolean("registered", false)
      val reason = data.optString("reason", "")

      when {
        !validFormat -> ReferralIdAvailability.InvalidFormat("Formato inválido para ID $normalized ($reason).")
        available && !registered -> ReferralIdAvailability.Available(normalized, serverTime)
        else -> ReferralIdAvailability.Occupied(
          id = normalized,
          reason = "ID $normalized já está registrada no QR Friends.",
          serverTimeSeconds = serverTime,
        )
      }
    }

  override suspend fun validateReferral(
    candidateId: String,
    referredBy: String,
  ): ReferralValidationOutcome = withContext(Dispatchers.IO) {
    val cleanCandidate = ReferralIdValidator.normalize(candidateId)
    val cleanReferrer = ReferralIdValidator.normalize(referredBy)
    if (!ReferralIdValidator.isValid(cleanCandidate) || !ReferralIdValidator.isValid(cleanReferrer)) {
      return@withContext ReferralValidationOutcome.Rejected(
        code = "INVALID_ID_FORMAT",
        reason = "As IDs devem conter entre 4 e 8 dígitos numéricos.",
      )
    }
    if (cleanCandidate == cleanReferrer) {
      return@withContext ReferralValidationOutcome.Rejected(
        code = "SELF_REFERRAL",
        reason = "Autoindicação bloqueada: um jogador não pode indicar a si mesmo.",
      )
    }

    val bodyBytes = validateReqAdapter.toJson(
      ReferralValidateRequestDto(id = cleanCandidate, referredBy = cleanReferrer),
    ).toByteArray(StandardCharsets.UTF_8)

    val resp = try {
      transport.execute(
        HttpRequestSpec(
          method = "POST",
          url = "$baseUrl/v1/referrals/validate",
          headers = mapOf(
            "Accept" to "application/json",
            "Content-Type" to "application/json",
          ),
          bodyBytes = bodyBytes,
        ),
      )
    } catch (_: IOException) {
      return@withContext ReferralValidationOutcome.NetworkError(
        reason = "Sem conexão para validar o indicador #$cleanReferrer.",
      )
    }

    if (resp.statusCode == 429) {
      return@withContext ReferralValidationOutcome.NetworkError(
        reason = "Limite de validações atingido. Aguarde instantes.",
        isRateLimited = true,
      )
    }

    val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
      ?: return@withContext ReferralValidationOutcome.NetworkError("Resposta inválida do servidor.")

    if (!root.optBoolean("ok", false) || resp.statusCode !in 200..299) {
      val err = parseError(resp.bodyText)
      return@withContext when (err.code) {
        "RATE_LIMITED" -> ReferralValidationOutcome.NetworkError(err.message ?: "Limite atingido.", isRateLimited = true)
        "GITHUB_READ_FAILED", "STATE_UNAVAILABLE" -> ReferralValidationOutcome.NetworkError(err.message ?: "Serviço temporariamente indisponível.")
        else -> ReferralValidationOutcome.Rejected(
          code = err.code ?: "REJECTED",
          reason = err.message ?: "Não foi possível validar o indicador #$cleanReferrer.",
        )
      }
    }

    val data = root.optJSONObject("data")
      ?: return@withContext ReferralValidationOutcome.NetworkError("Payload incompleto na validação.")
    val valid = data.optBoolean("valid", false)
    val reasonCode = data.optString("reason", "UNKNOWN")
    val message = data.optString("message", "").takeIf { it.isNotBlank() }
    val referrerExists = data.optBoolean("referrer_exists", false)
    val referrerObj = data.optJSONObject("referrer")

    if (valid && referrerExists) {
      ReferralValidationOutcome.Valid(
        referrerId = referrerObj?.optString("id", cleanReferrer) ?: cleanReferrer,
        referrerCreatedAt = referrerObj?.optString("created_at")?.takeIf { it.isNotBlank() },
      )
    } else {
      val friendly = message ?: when (reasonCode) {
        "REFERRER_NOT_FOUND" -> "O ID do indicador #$cleanReferrer não foi encontrado no QR Friends."
        "SELF_REFERRAL" -> "Um jogador não pode indicar a si mesmo."
        "ID_ALREADY_REGISTERED" -> "O ID #$cleanCandidate já está registrado no QR Friends."
        else -> if (!referrerExists) "Indicador #$cleanReferrer não encontrado." else "Indicação inválida ($reasonCode)."
      }
      ReferralValidationOutcome.Rejected(code = reasonCode, reason = friendly)
    }
  }

  override suspend fun registerPlayerId(
    referralId: String,
    referredBy: String?,
    keyAlias: String,
    idempotencyKey: String,
  ): RemoteRegisterOutcome = withContext(Dispatchers.IO) {
    val cleanId = ReferralIdValidator.normalize(referralId)
    val cleanReferredBy = referredBy?.let(ReferralIdValidator::normalize)?.takeIf { it.isNotBlank() }
    if (!ReferralIdValidator.isValid(cleanId)) {
      return@withContext RemoteRegisterOutcome.Rejected("INVALID_ID_FORMAT", "ID numérica inválida ($referralId).")
    }
    if (cleanReferredBy != null && cleanReferredBy == cleanId) {
      return@withContext RemoteRegisterOutcome.Rejected("SELF_REFERRAL", "Um jogador não pode indicar a si mesmo.")
    }

    val pubKeyB64 = runCatching {
      crypto.ensureKeyPairAndGetSec1Base64Url(keyAlias)
    }.getOrElse { err ->
      return@withContext RemoteRegisterOutcome.TransientError(
        code = "KEYSTORE_ERROR",
        message = err.localizedMessage ?: "Falha ao preparar chave ECDSA P-256 local.",
      )
    }

    val rawBody = registerReqAdapter.toJson(
      UserRegisterRequestDto(
        id = cleanId,
        publicKey = pubKeyB64,
        referredBy = cleanReferredBy,
      ),
    ).toByteArray(StandardCharsets.UTF_8)

    val resp = executeSignedPostWithClockRetry(
      path = "/v1/users/register",
      referralId = cleanId,
      keyAlias = keyAlias,
      rawBody = rawBody,
      extraHeaders = mapOf("Idempotency-Key" to idempotencyKey),
    ) ?: return@withContext RemoteRegisterOutcome.TransientError(
      code = "NETWORK_IO",
      message = "Sem conexão com o QR Friends. O registro ficará salvo como pendente para envio seguro.",
    )

    val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
      ?: return@withContext RemoteRegisterOutcome.TransientError(
        code = "HTTP_${resp.statusCode}",
        message = "Resposta inesperada ao registrar ID (${resp.statusCode}).",
      )

    if (root.optBoolean("ok", false) && resp.statusCode in 200..299) {
      val data = root.optJSONObject("data")
        ?: return@withContext RemoteRegisterOutcome.TransientError("INVALID_PAYLOAD", "Resposta sem objeto data.")
      val userObj = data.optJSONObject("user")
      val refObj = data.optJSONObject("referral")
      val serverTime = data.optLong("server_time", 0L)
      updateClockOffsetIfPresent(serverTime)

      val referralEvent = if (refObj != null) {
        PublicReferralEventEntry(
          eventId = refObj.optString("event_id"),
          type = "referral.created",
          role = "referee",
          referrerId = refObj.optString("referrer_id"),
          refereeId = refObj.optString("referee_id"),
          createdAt = refObj.optString("created_at"),
        )
      } else {
        null
      }

      return@withContext RemoteRegisterOutcome.Confirmed(
        userId = userObj?.optString("id", cleanId) ?: cleanId,
        createdAt = userObj?.optString("created_at").orEmpty(),
        referredBy = userObj?.optString("referred_by")?.takeIf { it.isNotBlank() && it != "null" },
        referralEvent = referralEvent,
        commitSha = data.optString("commit")?.takeIf { it.isNotBlank() },
        serverTimeSeconds = serverTime,
      )
    }

    val err = parseError(resp.bodyText)
    return@withContext when (err.code) {
      "ID_ALREADY_REGISTERED" -> RemoteRegisterOutcome.ConflictAlreadyRegistered(
        err.message ?: "Esta ID ($cleanId) já está registrada no QR Friends.",
      )
      "REFERRER_NOT_FOUND" -> RemoteRegisterOutcome.ReferrerNotFound(
        err.message ?: "A ID do indicador informada não existe no QR Friends.",
      )
      "SELF_REFERRAL", "INVALID_ID_FORMAT", "INVALID_ID_TYPE", "INVALID_PUBLIC_KEY",
      "REFERRAL_ALREADY_EXISTS", "IDEMPOTENCY_KEY_REUSED" -> RemoteRegisterOutcome.Rejected(
        code = err.code ?: "REJECTED",
        message = err.message ?: "Registro recusado pelo QR Friends (${err.code}).",
      )
      "RATE_LIMITED" -> RemoteRegisterOutcome.TransientError(
        code = "RATE_LIMITED",
        message = err.message ?: "Muitas tentativas de registro. Aguarde instantes.",
        isRateLimited = true,
      )
      else -> RemoteRegisterOutcome.TransientError(
        code = err.code ?: "HTTP_${resp.statusCode}",
        message = err.message ?: "Falha temporária no registro (${resp.statusCode}).",
      )
    }
  }

  override suspend fun syncReferralsPage(
    referralId: String,
    keyAlias: String,
    since: String?,
    limit: Int,
  ): RemoteSyncOutcome = withContext(Dispatchers.IO) {
    val cleanId = ReferralIdValidator.normalize(referralId)
    val safeLimit = limit.coerceIn(1, 100)
    val rawBody = syncReqAdapter.toJson(
      ReferralSyncRequestDto(since = since?.takeIf { it.isNotBlank() }, limit = safeLimit),
    ).toByteArray(StandardCharsets.UTF_8)

    val resp = executeSignedPostWithClockRetry(
      path = "/v1/referrals/sync",
      referralId = cleanId,
      keyAlias = keyAlias,
      rawBody = rawBody,
    ) ?: return@withContext RemoteSyncOutcome.TransientError(
      code = "NETWORK_IO",
      message = "Sem conexão com a internet para sincronizar indicações.",
    )

    val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
      ?: return@withContext RemoteSyncOutcome.TransientError(
        code = "HTTP_${resp.statusCode}",
        message = "Resposta inválida na sincronização (${resp.statusCode}).",
      )

    if (root.optBoolean("ok", false) && resp.statusCode in 200..299) {
      val data = root.optJSONObject("data")
        ?: return@withContext RemoteSyncOutcome.TransientError("INVALID_PAYLOAD", "Payload sem data.")
      val serverTime = data.optLong("server_time", 0L)
      updateClockOffsetIfPresent(serverTime)
      val eventsArr = data.optJSONArray("events")
      val events = buildList {
        if (eventsArr != null) {
          for (i in 0 until eventsArr.length()) {
            val ev = eventsArr.optJSONObject(i) ?: continue
            val eventId = ev.optString("event_id", "")
            val referrer = ev.optString("referrer_id", "")
            val referee = ev.optString("referee_id", "")
            val createdAt = ev.optString("created_at", "")
            if (eventId.isNotBlank() && referrer.isNotBlank() && referee.isNotBlank()) {
              add(
                PublicReferralEventEntry(
                  eventId = eventId,
                  type = ev.optString("type", "referral.created"),
                  role = ev.optString("role", "").takeIf { it.isNotBlank() },
                  referrerId = referrer,
                  refereeId = referee,
                  createdAt = createdAt,
                ),
              )
            }
          }
        }
      }
      val cursor = data.optString("cursor", "").takeIf { it.isNotBlank() && it != "null" }
      return@withContext RemoteSyncOutcome.Success(
        userId = data.optString("id", cleanId),
        events = events,
        count = data.optInt("count", events.size),
        totalMatching = data.optInt("total_matching", events.size),
        cursor = cursor,
        hasMore = data.optBoolean("has_more", false),
        serverTimeSeconds = serverTime,
      )
    }

    val err = parseError(resp.bodyText)
    return@withContext when (err.code) {
      "INVALID_SIGNATURE", "USER_NOT_FOUND", "LEGACY_USER_NO_KEY", "AUTH_ID_MISSING", "AUTH_HEADERS_MISSING" ->
        RemoteSyncOutcome.AuthError(
          code = err.code ?: "AUTH_ERROR",
          message = err.message ?: "Autenticação criptográfica rejeitada (${err.code}).",
        )
      "RATE_LIMITED" -> RemoteSyncOutcome.TransientError(
        code = "RATE_LIMITED",
        message = err.message ?: "Limite de sincronizações atingido. Aguarde instantes.",
        isRateLimited = true,
      )
      else -> RemoteSyncOutcome.TransientError(
        code = err.code ?: "HTTP_${resp.statusCode}",
        message = err.message ?: "Falha temporária ao sincronizar (${resp.statusCode}).",
      )
    }
  }

  override suspend fun verifyAuth(
    referralId: String,
    keyAlias: String,
  ): RemoteAuthVerifyOutcome = withContext(Dispatchers.IO) {
    val cleanId = ReferralIdValidator.normalize(referralId)
    val rawBody = "{}".toByteArray(StandardCharsets.UTF_8)

    val resp = executeSignedPostWithClockRetry(
      path = "/v1/auth/verify",
      referralId = cleanId,
      keyAlias = keyAlias,
      rawBody = rawBody,
    ) ?: return@withContext RemoteAuthVerifyOutcome.TransientError(
      code = "NETWORK_IO",
      message = "Sem conexão para verificar assinatura.",
    )

    val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
      ?: return@withContext RemoteAuthVerifyOutcome.TransientError("HTTP_${resp.statusCode}", "Resposta inválida.")

    if (root.optBoolean("ok", false) && resp.statusCode in 200..299) {
      val data = root.optJSONObject("data")
      val serverTime = data?.optLong("server_time", 0L) ?: 0L
      updateClockOffsetIfPresent(serverTime)
      return@withContext RemoteAuthVerifyOutcome.Verified(
        userId = data?.optString("id", cleanId) ?: cleanId,
        createdAt = data?.optString("created_at")?.takeIf { it.isNotBlank() },
        referredBy = data?.optString("referred_by")?.takeIf { it.isNotBlank() && it != "null" },
        serverTimeSeconds = serverTime,
      )
    }

    val err = parseError(resp.bodyText)
    return@withContext when (err.code) {
      "INVALID_SIGNATURE", "USER_NOT_FOUND", "LEGACY_USER_NO_KEY", "AUTH_ID_MISSING", "AUTH_HEADERS_MISSING" ->
        RemoteAuthVerifyOutcome.AuthRejected(err.code ?: "AUTH_ERROR", err.message ?: "Chave não autorizada.")
      else ->
        RemoteAuthVerifyOutcome.TransientError(err.code ?: "HTTP_${resp.statusCode}", err.message ?: "Erro temporário.")
    }
  }

  override suspend fun rotateKey(
    referralId: String,
    currentKeyAlias: String,
    newPublicKeyBase64Url: String,
    idempotencyKey: String,
  ): RemoteKeyRotateOutcome = withContext(Dispatchers.IO) {
    val cleanId = ReferralIdValidator.normalize(referralId)
    val rawBody = rotateReqAdapter.toJson(
      RotateKeyRequestDto(newPublicKey = newPublicKeyBase64Url),
    ).toByteArray(StandardCharsets.UTF_8)

    val resp = executeSignedPostWithClockRetry(
      path = "/v1/auth/rotate-key",
      referralId = cleanId,
      keyAlias = currentKeyAlias,
      rawBody = rawBody,
      extraHeaders = mapOf("Idempotency-Key" to idempotencyKey),
    ) ?: return@withContext RemoteKeyRotateOutcome.TransientError(
      code = "NETWORK_IO",
      message = "Sem conexão para rotacionar a chave criptográfica.",
    )

    val root = runCatching { JSONObject(resp.bodyText) }.getOrNull()
      ?: return@withContext RemoteKeyRotateOutcome.TransientError("HTTP_${resp.statusCode}", "Resposta inválida.")

    if (root.optBoolean("ok", false) && resp.statusCode in 200..299) {
      val data = root.optJSONObject("data")
      val serverTime = data?.optLong("server_time", 0L) ?: 0L
      updateClockOffsetIfPresent(serverTime)
      val rotated = data?.optBoolean("rotated", false) == true
      return@withContext if (rotated) {
        RemoteKeyRotateOutcome.Rotated(
          userId = data?.optString("id", cleanId) ?: cleanId,
          commitSha = data?.optString("commit")?.takeIf { it.isNotBlank() },
          serverTimeSeconds = serverTime,
        )
      } else {
        RemoteKeyRotateOutcome.TransientError("ROTATE_INCOMPLETE", "Servidor não confirmou rotação da chave.")
      }
    }

    val err = parseError(resp.bodyText)
    return@withContext when (err.code) {
      "INVALID_SIGNATURE", "USER_NOT_FOUND", "LEGACY_USER_NO_KEY", "INVALID_PUBLIC_KEY" ->
        RemoteKeyRotateOutcome.AuthRejected(err.code ?: "AUTH_ERROR", err.message ?: "Rotação recusada.")
      else ->
        RemoteKeyRotateOutcome.TransientError(err.code ?: "HTTP_${resp.statusCode}", err.message ?: "Falha temporária na rotação.")
    }
  }

  private fun executeSignedPostWithClockRetry(
    path: String,
    referralId: String,
    keyAlias: String,
    rawBody: ByteArray,
    extraHeaders: Map<String, String> = emptyMap(),
  ): HttpResponseData? {
    val firstResp = try {
      sendSignedPostAttempt(path, referralId, keyAlias, rawBody, extraHeaders)
    } catch (_: IOException) {
      return null
    } catch (_: IllegalStateException) {
      return HttpResponseData(
        statusCode = 401,
        bodyText = """{"ok":false,"error":{"code":"KEY_MISSING_LOCALLY","message":"Chave ECDSA ausente no Keystore deste aparelho."}}""",
      )
    }

    if (firstResp.statusCode in 200..299) return firstResp
    val err = parseError(firstResp.bodyText)
    if (err.code == "TIMESTAMP_OUT_OF_WINDOW" && err.serverTimeFromDetails != null) {
      serverClockOffsetSeconds = err.serverTimeFromDetails - nowEpochSecondsProvider()
      return try {
        sendSignedPostAttempt(path, referralId, keyAlias, rawBody, extraHeaders)
      } catch (_: IOException) {
        null
      }
    }
    return firstResp
  }

  private fun sendSignedPostAttempt(
    path: String,
    referralId: String,
    keyAlias: String,
    rawBody: ByteArray,
    extraHeaders: Map<String, String>,
  ): HttpResponseData {
    val timestamp = nowEpochSecondsProvider() + serverClockOffsetSeconds
    val signed = crypto.signRequest(
      alias = keyAlias,
      method = "POST",
      path = path,
      rawBodyBytes = rawBody,
      timestampSeconds = timestamp,
    )
    val headers = buildMap {
      put("Accept", "application/json")
      put("Content-Type", "application/json")
      put("X-QR-Id", referralId)
      put("X-QR-Timestamp", signed.timestampSeconds.toString())
      put("X-QR-Nonce", signed.nonce)
      put("X-QR-Signature", signed.signatureBase64Url)
      putAll(extraHeaders)
    }
    return transport.execute(
      HttpRequestSpec(
        method = "POST",
        url = "$baseUrl$path",
        headers = headers,
        bodyBytes = rawBody,
      ),
    )
  }

  private fun updateClockOffsetIfPresent(serverTimeSeconds: Long) {
    if (serverTimeSeconds <= 0L) return
    val diff = serverTimeSeconds - nowEpochSecondsProvider()
    serverClockOffsetSeconds = if (abs(diff) > 30L) diff else 0L
  }

  private data class ParsedApiError(
    val code: String?,
    val message: String?,
    val serverTimeFromDetails: Long?,
  )

  private fun parseError(bodyText: String): ParsedApiError {
    val root = runCatching { JSONObject(bodyText) }.getOrNull()
      ?: return ParsedApiError(null, null, null)
    val errObj = root.optJSONObject("error") ?: return ParsedApiError(null, null, null)
    val details = errObj.optJSONObject("details")
    val serverTime = details?.optLong("server_time", 0L)?.takeIf { it > 0L }
    return ParsedApiError(
      code = errObj.optString("code", "").takeIf { it.isNotBlank() },
      message = errObj.optString("message", "").takeIf { it.isNotBlank() },
      serverTimeFromDetails = serverTime,
    )
  }

  companion object {
    const val OFFICIAL_BASE_URL = "https://qr-game-api.dietasmilenares.workers.dev"
  }
}
