package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class HashedPassword(
  val saltBase64: String,
  val hashBase64: String,
  val algorithm: String = LocalCryptoVault.PBKDF2_ALGORITHM,
  val iterations: Int = LocalCryptoVault.PBKDF2_ITERATIONS,
)

@JsonClass(generateAdapter = true)
data class EncryptedBackupEnvelope(
  val formatVersion: Int = 1,
  val appId: String = "QR_CASH_GAME_LOCAL_FIRST",
  val createdAtEpochMs: Long,
  val kdfAlgorithm: String = LocalCryptoVault.PBKDF2_ALGORITHM,
  val kdfIterations: Int = LocalCryptoVault.LEGACY_PBKDF2_ITERATIONS,
  val saltBase64: String,
  val ivBase64: String,
  val ciphertextBase64: String,
  val payloadSha256: String,
)

sealed class BackupDecryptResult {
  data class Success(val plaintextJson: String) : BackupDecryptResult()
  data class Failure(val reason: String) : BackupDecryptResult()
}

interface SecretKeyProvider {
  fun getOrCreateAesKey(alias: String): SecretKey
  fun getOrCreateHmacKey(alias: String): SecretKey
  fun deleteKey(alias: String) = Unit
}

class AndroidKeyStoreSecretKeyProvider : SecretKeyProvider {
  override fun getOrCreateAesKey(alias: String): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = runCatching { ks.getKey(alias, null) as? SecretKey }.getOrNull()
    if (existing != null) return existing

    runCatching {
      if (ks.containsAlias(alias)) ks.deleteEntry(alias)
    }

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      alias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  override fun getOrCreateHmacKey(alias: String): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    if (ks.containsAlias(alias)) {
      return ks.getKey(alias, null) as? SecretKey
        ?: error("Chave HMAC existente indisponível; recuperação explícita necessária.")
    }

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      alias,
      KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
    ).build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  override fun deleteKey(alias: String) {
    runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (ks.containsAlias(alias)) ks.deleteEntry(alias)
    }
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
  }
}

/**
 * Fallback deterministic provider used only inside pure-JVM unit tests where AndroidKeyStore
 * provider is unavailable. Never used on Android runtime when KeyStore succeeds.
 */
class InMemoryTestSecretKeyProvider : SecretKeyProvider {
  private val aesKeys = mutableMapOf<String, SecretKey>()
  private val hmacKeys = mutableMapOf<String, SecretKey>()

  override fun getOrCreateAesKey(alias: String): SecretKey = aesKeys.getOrPut(alias) {
    val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
    SecretKeySpec(bytes, "AES")
  }

  override fun getOrCreateHmacKey(alias: String): SecretKey = hmacKeys.getOrPut(alias) {
    val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
    SecretKeySpec(bytes, "HmacSHA256")
  }

  override fun deleteKey(alias: String) {
    aesKeys.remove(alias)
    hmacKeys.remove(alias)
  }
}

/**
 * Cofre criptográfico Local-First (Seção 05 e Seção 12):
 * - Hashing de senha com PBKDF2WithHmacSHA256 + salt aleatório por usuário + comparação constant-time.
 * - Assinatura de integridade de carteira (HMAC-SHA256 via Android Keystore).
 * - Proteção de campos locais via AES-256-GCM (Android Keystore).
 * - Criptografia de backup portátil via senha escolhida pelo usuário (PBKDF2 + AES-256-GCM).
 * - Base64 via kotlin.io.encoding.Base64 para compatibilidade plena a partir do Android 7.0 (minSdk 24) e JVM.
 */
@OptIn(ExperimentalEncodingApi::class)
class LocalCryptoVault(
  private val keyProvider: SecretKeyProvider = AndroidKeyStoreSecretKeyProvider(),
  private val moshi: Moshi = Moshi.Builder().build(),
) {
  private val secureRandom = SecureRandom()
  private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)

  fun hashPassword(password: String, existingSaltBase64: String? = null): HashedPassword {
    val salt = if (existingSaltBase64 != null) {
      Base64.Default.decode(existingSaltBase64)
    } else {
      ByteArray(16).also { secureRandom.nextBytes(it) }
    }
    val derived = derivePbkdf2(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
    return HashedPassword(
      saltBase64 = Base64.Default.encode(salt),
      hashBase64 = Base64.Default.encode(derived),
      algorithm = PBKDF2_ALGORITHM,
      iterations = PBKDF2_ITERATIONS,
    )
  }

  fun verifyPassword(
    password: String,
    expectedSaltBase64: String,
    expectedHashBase64: String,
    iterations: Int = PBKDF2_ITERATIONS,
  ): Boolean {
    return runCatching {
      val salt = Base64.Default.decode(expectedSaltBase64)
      val expectedHash = Base64.Default.decode(expectedHashBase64)
      require(iterations in LEGACY_PBKDF2_ITERATIONS..PBKDF2_ITERATIONS)
      require(salt.size == 16 && expectedHash.size == 32)
      val actualHash = derivePbkdf2(password.toCharArray(), salt, iterations, 256)
      MessageDigest.isEqual(expectedHash, actualHash)
    }.getOrDefault(false)
  }

  fun computeWalletIntegrityDigest(
    accountId: String,
    qrCoinBalance: Long,
    usdUnitMicros: Long,
    qrXpBalance: Long,
    pendingQrCoin: Long,
    ruleVersion: String,
  ): String {
    val canonicalPayload = buildString {
      append(accountId).append('|')
      append(qrCoinBalance).append('|')
      append(usdUnitMicros).append('|')
      append(qrXpBalance).append('|')
      append(pendingQrCoin).append('|')
      append(ruleVersion)
    }
    return signWithHmac(canonicalPayload)
  }

  private fun signWithHmac(canonicalPayload: String): String {
    val key = keyProvider.getOrCreateHmacKey(WALLET_HMAC_ALIAS)
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(key)
    val sig = mac.doFinal(canonicalPayload.toByteArray(StandardCharsets.UTF_8))
    return "hmac:" + Base64.Default.encode(sig)
  }

  fun verifyWalletIntegrityDigest(
    digest: String,
    accountId: String,
    qrCoinBalance: Long,
    usdUnitMicros: Long,
    qrXpBalance: Long,
    pendingQrCoin: Long,
    ruleVersion: String,
  ): Boolean {
    if (!digest.startsWith("hmac:")) return false
    val expected = runCatching { computeWalletIntegrityDigest(
      accountId = accountId,
      qrCoinBalance = qrCoinBalance,
      usdUnitMicros = usdUnitMicros,
      qrXpBalance = qrXpBalance,
      pendingQrCoin = pendingQrCoin,
      ruleVersion = ruleVersion,
    ) }.getOrElse { return false }
    return MessageDigest.isEqual(
      expected.toByteArray(StandardCharsets.UTF_8),
      digest.toByteArray(StandardCharsets.UTF_8),
    )
  }

  fun encryptWithKeystore(plaintext: String): String {
    return runCatching {
      performAesGcmEncrypt(plaintext)
    }.recoverCatching {
      keyProvider.deleteKey(LOCAL_VAULT_AES_ALIAS)
      performAesGcmEncrypt(plaintext)
    }.getOrDefault("")
  }

  private fun performAesGcmEncrypt(plaintext: String): String {
    val key = keyProvider.getOrCreateAesKey(LOCAL_VAULT_AES_ALIAS)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val ivB64 = Base64.Default.encode(iv)
    val ctB64 = Base64.Default.encode(encrypted)
    return "$ivB64:$ctB64"
  }

  fun decryptWithKeystore(payload: String): String? {
    val parts = payload.split(':')
    if (parts.size != 2) return null
    return runCatching {
      val iv = Base64.Default.decode(parts[0])
      val ciphertext = Base64.Default.decode(parts[1])
      val key = keyProvider.getOrCreateAesKey(LOCAL_VAULT_AES_ALIAS)
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()
  }

  fun encryptBackupJson(plaintextJson: String, passphrase: String, nowEpochMs: Long = System.currentTimeMillis()): String {
    require(passphrase.length >= 8) {
      "A senha do backup criptografado deve ter ao menos 8 caracteres."
    }
    val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
    val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
    val aesBytes = derivePbkdf2(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
    val secretKey = SecretKeySpec(aesBytes, "AES")

    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    val plainBytes = plaintextJson.toByteArray(StandardCharsets.UTF_8)
    require(plainBytes.size <= MAX_BACKUP_PAYLOAD_BYTES) { "Backup excede limite de tamanho." }
    val encrypted = cipher.doFinal(plainBytes)

    val envelope = EncryptedBackupEnvelope(
      createdAtEpochMs = nowEpochMs,
      kdfIterations = PBKDF2_ITERATIONS,
      saltBase64 = Base64.Default.encode(salt),
      ivBase64 = Base64.Default.encode(iv),
      ciphertextBase64 = Base64.Default.encode(encrypted),
      payloadSha256 = sha256Hex(plaintextJson),
    )
    return envelopeAdapter.toJson(envelope)
  }

  fun decryptBackupJson(envelopeJson: String, passphrase: String): BackupDecryptResult {
    if (passphrase.isBlank()) {
      return BackupDecryptResult.Failure("Informe a senha usada ao criar o backup criptografado.")
    }
    if (envelopeJson.length > MAX_BACKUP_ENVELOPE_BYTES ||
      envelopeJson.toByteArray(StandardCharsets.UTF_8).size > MAX_BACKUP_ENVELOPE_BYTES) {
      return BackupDecryptResult.Failure("Arquivo de backup excede o tamanho permitido.")
    }
    val envelope = runCatching { envelopeAdapter.fromJson(envelopeJson) }.getOrNull()
      ?: return BackupDecryptResult.Failure("Arquivo de backup inválido ou incompatível com o QR Cash Game.")

    if (envelope.appId != "QR_CASH_GAME_LOCAL_FIRST" || envelope.formatVersion != 1) {
      return BackupDecryptResult.Failure("Versão ou assinatura do pacote de backup não reconhecida.")
    }

    if (envelope.kdfAlgorithm != PBKDF2_ALGORITHM ||
      envelope.kdfIterations !in LEGACY_PBKDF2_ITERATIONS..PBKDF2_ITERATIONS ||
      envelope.saltBase64.length != 24 || envelope.ivBase64.length != 16 ||
      envelope.ciphertextBase64.length > ((MAX_BACKUP_PAYLOAD_BYTES + 16 + 2) / 3) * 4 ||
      !envelope.payloadSha256.matches(Regex("[0-9a-f]{64}"))) {
      return BackupDecryptResult.Failure("Parâmetros criptográficos do backup inválidos.")
    }

    return runCatching {
      val salt = Base64.Default.decode(envelope.saltBase64)
      val iv = Base64.Default.decode(envelope.ivBase64)
      val ciphertext = Base64.Default.decode(envelope.ciphertextBase64)
      require(salt.size == 16 && iv.size == 12 && ciphertext.size in 16..(MAX_BACKUP_PAYLOAD_BYTES + 16))
      val aesBytes = derivePbkdf2(passphrase.toCharArray(), salt, envelope.kdfIterations, 256)
      val secretKey = SecretKeySpec(aesBytes, "AES")

      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      val plainBytes = cipher.doFinal(ciphertext)
      val plaintextJson = String(plainBytes, StandardCharsets.UTF_8)

      val actualSha = sha256Hex(plaintextJson)
      if (!MessageDigest.isEqual(
          actualSha.toByteArray(StandardCharsets.UTF_8),
          envelope.payloadSha256.toByteArray(StandardCharsets.UTF_8),
        )
      ) {
        return BackupDecryptResult.Failure("Falha de integridade: hash SHA-256 divergente.")
      }
      BackupDecryptResult.Success(plaintextJson)
    }.getOrElse {
      BackupDecryptResult.Failure("Senha do backup incorreta ou arquivo adulterado/corrompido.")
    }
  }

  fun sha256Hex(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(Locale.US, it) }
  }

  private fun derivePbkdf2(password: CharArray, salt: ByteArray, iterations: Int, keyLengthBits: Int): ByteArray {
    val spec = PBEKeySpec(password, salt, iterations, keyLengthBits)
    val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
    return try {
      factory.generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }

  companion object {
    const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val LEGACY_PBKDF2_ITERATIONS = 120_000
    const val PBKDF2_ITERATIONS = 600_000
    const val MAX_BACKUP_ENVELOPE_BYTES = 16 * 1024 * 1024
    const val MAX_BACKUP_PAYLOAD_BYTES = 11 * 1024 * 1024

    fun readBoundedBackup(input: java.io.InputStream): String {
      val output = java.io.ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        require(output.size() <= MAX_BACKUP_ENVELOPE_BYTES - count) { "Backup excede limite de tamanho." }
        output.write(buffer, 0, count)
      }
      return String(output.toByteArray(), StandardCharsets.UTF_8)
    }
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val WALLET_HMAC_ALIAS = "qr_cash_wallet_integrity_hmac_v1"
    private const val LOCAL_VAULT_AES_ALIAS = "qr_cash_local_vault_aes_v1"
  }
}
