package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class QrFriendsSignedHeaders(
  val timestampSeconds: Long,
  val nonce: String,
  val signatureBase64Url: String,
  val canonicalString: String,
  val publicKeyBase64Url: String,
)

interface EcdsaKeyProvider {
  val supportsPortableKeys: Boolean get() = false
  fun exportPortableKey(alias: String): String? = null
  fun importPortableKey(alias: String, encoded: String): Boolean = false
  fun hasKey(alias: String): Boolean
  fun getOrCreateKeyPair(alias: String): PublicKey
  fun getPublicKey(alias: String): PublicKey?
  fun signSha256WithEcdsaDer(alias: String, data: ByteArray): ByteArray
  fun deleteKey(alias: String)
}

class AndroidKeyStoreEcdsaKeyProvider : EcdsaKeyProvider {
  override fun hasKey(alias: String): Boolean {
    return runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.containsAlias(alias) && ks.getCertificate(alias)?.publicKey != null
    }.getOrDefault(false)
  }

  override fun getOrCreateKeyPair(alias: String): PublicKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existingPriv = runCatching { ks.getKey(alias, null) as? PrivateKey }.getOrNull()
    val existingPub = runCatching { ks.getCertificate(alias)?.publicKey }.getOrNull()
    if (existingPriv != null && existingPub != null) {
      return existingPub
    }

    runCatching {
      if (ks.containsAlias(alias)) ks.deleteEntry(alias)
    }

    val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      alias,
      KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
    )
      .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
      .setDigests(KeyProperties.DIGEST_SHA256)
      .build()
    kpg.initialize(spec)
    return kpg.generateKeyPair().public
  }

  override fun getPublicKey(alias: String): PublicKey? {
    return runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.getCertificate(alias)?.publicKey
    }.getOrNull()
  }

  override fun signSha256WithEcdsaDer(alias: String, data: ByteArray): ByteArray {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val privateKey = ks.getKey(alias, null) as? PrivateKey
      ?: throw IllegalStateException("Chave privada ECDSA ausente no Android Keystore para alias $alias.")
    val signature = Signature.getInstance("SHA256withECDSA")
    signature.initSign(privateKey)
    signature.update(data)
    return signature.sign()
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
 * Provedor ECDSA P-256 em memória para testes unitários JVM / Robolectric.
 */
class InMemoryTestEcdsaKeyProvider(override val supportsPortableKeys: Boolean = false) : EcdsaKeyProvider {
  override fun exportPortableKey(alias: String): String? = if (supportsPortableKeys) pairs[alias]?.let(PortableEcdsaKeyCodec::encode) else null
  override fun importPortableKey(alias: String, encoded: String): Boolean {
    if (!supportsPortableKeys) return false
    val pair = PortableEcdsaKeyCodec.decode(encoded)
    val old = pairs[alias]
    if (old != null) return old.public.encoded.contentEquals(pair.public.encoded)
    pairs[alias] = pair
    return true
  }
  private val pairs = mutableMapOf<String, KeyPair>()

  override fun hasKey(alias: String): Boolean = pairs.containsKey(alias)

  override fun getOrCreateKeyPair(alias: String): PublicKey {
    return pairs.getOrPut(alias) {
      val kpg = KeyPairGenerator.getInstance("EC")
      kpg.initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
      kpg.generateKeyPair()
    }.public
  }

  override fun getPublicKey(alias: String): PublicKey? = pairs[alias]?.public

  override fun signSha256WithEcdsaDer(alias: String, data: ByteArray): ByteArray {
    val privateKey = pairs[alias]?.private
      ?: throw IllegalStateException("Chave privada de teste ausente para alias $alias.")
    val signature = Signature.getInstance("SHA256withECDSA")
    signature.initSign(privateKey)
    signature.update(data)
    return signature.sign()
  }

  override fun deleteKey(alias: String) {
    pairs.remove(alias)
  }
}

/**
 * Camada criptográfica oficial do QR Friends (ECDSA P-256 / SHA-256 + protocolo QRGAME-V1).
 * - Chave legada não exportável; chaves portáteis cifradas localmente e no backup explícito.
 * - Chave pública exportada exclusivamente como ponto SEC1 não comprimido (0x04 || X(32) || Y(32), 65 bytes)
 *   em base64url sem padding (87 caracteres).
 * - Assinatura convertida estritamente de ASN.1 DER para IEEE P1363 (r || s, 64 bytes) em base64url sem padding.
 */
@OptIn(ExperimentalEncodingApi::class)
class QrFriendsCrypto(
  private val keyProvider: EcdsaKeyProvider = AndroidKeyStoreEcdsaKeyProvider(),
  private val secureRandom: SecureRandom = SecureRandom(),
) {
  private val base64UrlNoPad = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

  fun defaultAlias(accountId: String, generation: Int = 1): String {
    return if (generation <= 1) {
      "qr_friends_ecdsa_v1_$accountId"
    } else {
      "qr_friends_ecdsa_v1_${accountId}_g$generation"
    }
  }

  val supportsPortableKeys: Boolean get() = keyProvider.supportsPortableKeys
  fun exportPortableKey(alias: String): String? = keyProvider.exportPortableKey(alias)
  fun restorePortableKey(alias: String, encoded: String, expectedPublicKey: String): Boolean = runCatching {
    val pair = PortableEcdsaKeyCodec.decode(encoded)
    require(encodeSec1UncompressedBase64Url(pair.public) == expectedPublicKey)
    keyProvider.importPortableKey(alias, encoded) && getSec1Base64UrlOrNull(alias) == expectedPublicKey
  }.getOrDefault(false)
  fun hasKey(alias: String): Boolean = keyProvider.hasKey(alias)

  fun ensureKeyPairAndGetSec1Base64Url(alias: String): String {
    val pub = keyProvider.getOrCreateKeyPair(alias)
    return encodeSec1UncompressedBase64Url(pub)
  }

  fun getSec1Base64UrlOrNull(alias: String): String? {
    val pub = keyProvider.getPublicKey(alias) ?: return null
    return runCatching { encodeSec1UncompressedBase64Url(pub) }.getOrNull()
  }

  fun deleteKey(alias: String) {
    keyProvider.deleteKey(alias)
  }

  fun generateNonce(): String {
    val bytes = ByteArray(24)
    secureRandom.nextBytes(bytes)
    return base64UrlNoPad.encode(bytes) // 32 caracteres base64url (dentro da faixa 16–64)
  }

  fun signRequest(
    alias: String,
    method: String,
    path: String,
    rawBodyBytes: ByteArray,
    timestampSeconds: Long,
    nonce: String = generateNonce(),
  ): QrFriendsSignedHeaders {
    val pubKeyB64 = getSec1Base64UrlOrNull(alias)
      ?: throw IllegalStateException("Chave pública ECDSA não encontrada para o alias $alias.")
    val canonical = buildCanonicalString(
      method = method,
      path = path,
      timestampSeconds = timestampSeconds,
      nonce = nonce,
      rawBodyBytes = rawBodyBytes,
    )
    val derSignature = keyProvider.signSha256WithEcdsaDer(alias, canonical.toByteArray(StandardCharsets.UTF_8))
    val p1363Signature = derToP1363(derSignature)
    val signatureB64 = base64UrlNoPad.encode(p1363Signature)
    return QrFriendsSignedHeaders(
      timestampSeconds = timestampSeconds,
      nonce = nonce,
      signatureBase64Url = signatureB64,
      canonicalString = canonical,
      publicKeyBase64Url = pubKeyB64,
    )
  }

  fun encodeSec1UncompressedBase64Url(publicKey: PublicKey): String {
    val ecKey = publicKey as? ECPublicKey
      ?: throw IllegalArgumentException("Chave pública não é ECPublicKey.")
    val sec1 = encodeSec1UncompressedBytes(ecKey)
    val encoded = base64UrlNoPad.encode(sec1)
    require(encoded.length == 87) {
      "Chave pública SEC1 em base64url deve possuir exatamente 87 caracteres; obtido ${encoded.length}."
    }
    return encoded
  }

  fun encodeSec1UncompressedBytes(ecKey: ECPublicKey): ByteArray {
    val x = toFixedUnsigned32(ecKey.w.affineX)
    val y = toFixedUnsigned32(ecKey.w.affineY)
    return ByteArray(65).apply {
      this[0] = 0x04
      System.arraycopy(x, 0, this, 1, 32)
      System.arraycopy(y, 0, this, 33, 32)
    }
  }

  fun decodeSec1UncompressedBase64Url(base64Url: String): ECPublicKey {
    require(base64Url.length == 87) { "Chave pública SEC1 inválida (tamanho != 87)." }
    val bytes = base64UrlNoPad.decode(base64Url)
    require(bytes.size == 65 && bytes[0] == 0x04.toByte()) {
      "Ponto SEC1 não comprimido inválido."
    }
    val x = BigInteger(1, bytes.copyOfRange(1, 33))
    val y = BigInteger(1, bytes.copyOfRange(33, 65))
    val spec = p256ParameterSpec()
    val kf = KeyFactory.getInstance("EC")
    return kf.generatePublic(ECPublicKeySpec(ECPoint(x, y), spec)) as ECPublicKey
  }

  fun verifyCanonicalWithP1363(
    publicKeyBase64Url: String,
    canonicalString: String,
    p1363SignatureBase64Url: String,
  ): Boolean {
    return runCatching {
      val ecPub = decodeSec1UncompressedBase64Url(publicKeyBase64Url)
      val p1363 = base64UrlNoPad.decode(p1363SignatureBase64Url)
      val der = p1363ToDer(p1363)
      val sig = Signature.getInstance("SHA256withECDSA")
      sig.initVerify(ecPub)
      sig.update(canonicalString.toByteArray(StandardCharsets.UTF_8))
      sig.verify(der)
    }.getOrDefault(false)
  }

  companion object {
    fun buildCanonicalString(
      method: String,
      path: String,
      timestampSeconds: Long,
      nonce: String,
      rawBodyBytes: ByteArray,
    ): String {
      val bodyShaHex = sha256Hex(rawBodyBytes)
      return listOf(
        "QRGAME-V1",
        method.trim().uppercase(Locale.US),
        path.trim(),
        timestampSeconds.toString(),
        nonce,
        bodyShaHex,
      ).joinToString("\n")
    }

    fun sha256Hex(bytes: ByteArray): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
      return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun toFixedUnsigned32(value: BigInteger): ByteArray {
      require(value.signum() >= 0) { "Coordenada/escalar ECDSA deve ser não-negativo." }
      val raw = value.toByteArray()
      var offset = 0
      while (offset < raw.size - 1 && raw[offset] == 0.toByte()) {
        offset++
      }
      val significantLen = raw.size - offset
      require(significantLen <= 32) {
        "Valor excede 32 bytes para curva P-256 (tamanho=$significantLen)."
      }
      val out = ByteArray(32)
      System.arraycopy(raw, offset, out, 32 - significantLen, significantLen)
      return out
    }

    /**
     * Converte assinatura ECDSA ASN.1 DER (SEQUENCE { INTEGER r, INTEGER s })
     * em IEEE P1363 fixa de 64 bytes (r[32] || s[32]).
     */
    fun derToP1363(der: ByteArray): ByteArray {
      require(der.size >= 8 && der[0] == 0x30.toByte()) { "Assinatura ASN.1 DER inválida." }
      var idx = 1
      val seqLenByte = der[idx++].toInt() and 0xFF
      val seqLen = if ((seqLenByte and 0x80) == 0) {
        seqLenByte
      } else {
        val lenBytesCount = seqLenByte and 0x7F
        require(lenBytesCount in 1..2 && idx + lenBytesCount <= der.size) {
          "Comprimento DER inválido."
        }
        var len = 0
        repeat(lenBytesCount) {
          len = (len shl 8) or (der[idx++].toInt() and 0xFF)
        }
        len
      }
      require(idx + seqLen == der.size) { "Tamanho da sequência DER inconsistente." }

      require(idx < der.size && der[idx++] == 0x02.toByte()) { "Tag INTEGER ausente para R." }
      val rLen = der[idx++].toInt() and 0xFF
      require(rLen > 0 && idx + rLen <= der.size) { "Comprimento inválido para R." }
      val rRaw = der.copyOfRange(idx, idx + rLen)
      idx += rLen

      require(idx < der.size && der[idx++] == 0x02.toByte()) { "Tag INTEGER ausente para S." }
      val sLen = der[idx++].toInt() and 0xFF
      require(sLen > 0 && idx + sLen == der.size) { "Comprimento inválido para S." }
      val sRaw = der.copyOfRange(idx, idx + sLen)

      val r32 = toFixedUnsigned32(BigInteger(1, rRaw))
      val s32 = toFixedUnsigned32(BigInteger(1, sRaw))
      return ByteArray(64).apply {
        System.arraycopy(r32, 0, this, 0, 32)
        System.arraycopy(s32, 0, this, 32, 32)
      }
    }

    /**
     * Converte IEEE P1363 (64 bytes r||s) de volta para ASN.1 DER para verificação via Java JCA.
     */
    fun p1363ToDer(p1363: ByteArray): ByteArray {
      require(p1363.size == 64) { "Assinatura P1363 P-256 deve ter exatamente 64 bytes." }
      val rInt = BigInteger(1, p1363.copyOfRange(0, 32)).toByteArray()
      val sInt = BigInteger(1, p1363.copyOfRange(32, 64)).toByteArray()
      val contentLen = 2 + rInt.size + 2 + sInt.size
      val out = mutableListOf<Byte>()
      out.add(0x30.toByte())
      if (contentLen >= 128) {
        out.add(0x81.toByte())
      }
      out.add(contentLen.toByte())
      out.add(0x02.toByte())
      out.add(rInt.size.toByte())
      rInt.forEach { out.add(it) }
      out.add(0x02.toByte())
      out.add(sInt.size.toByte())
      sInt.forEach { out.add(it) }
      return out.toByteArray()
    }

    private fun p256ParameterSpec(): ECParameterSpec {
      val kpg = KeyPairGenerator.getInstance("EC")
      kpg.initialize(ECGenParameterSpec("secp256r1"))
      return (kpg.generateKeyPair().public as ECPublicKey).params
    }
  }
}
