package com.example.data.security

import com.example.BuildConfig
import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
internal object PortableEcdsaKeyCodec {
  fun encode(pair: KeyPair): String =
    Base64.Default.encode(pair.private.encoded) + ":" + Base64.Default.encode(pair.public.encoded)

  fun decode(encoded: String): KeyPair {
    require(encoded.length <= 2048)
    val parts = encoded.split(':')
    require(parts.size == 2)
    val factory = KeyFactory.getInstance("EC")
    val privBytes = Base64.Default.decode(parts[0])
    val privateKey = try { factory.generatePrivate(PKCS8EncodedKeySpec(privBytes)) as ECPrivateKey }
    finally { privBytes.fill(0) }
    val publicKey = factory.generatePublic(X509EncodedKeySpec(Base64.Default.decode(parts[1]))) as ECPublicKey
    val expected = KeyPairGenerator.getInstance("EC").apply {
      initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair().public as ECPublicKey
    require(publicKey.params.curve == expected.params.curve &&
      publicKey.params.generator == expected.params.generator &&
      publicKey.params.order == expected.params.order &&
      publicKey.params.cofactor == expected.params.cofactor)
    val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
    val signature = Signature.getInstance("SHA256withECDSA").run {
      initSign(privateKey); update(challenge); sign()
    }
    require(Signature.getInstance("SHA256withECDSA").run {
      initVerify(publicKey); update(challenge); verify(signature)
    })
    return KeyPair(publicKey, privateKey)
  }
}

/** Legacy ECDSA aliases remain usable until authenticated rotation.
 * Portable keys are encrypted at rest by a non-exportable AES key.
 */
class PortableEcdsaKeyProvider(context: Context) : EcdsaKeyProvider {
  private val directory = File(context.noBackupFilesDir, if (BuildConfig.QR_FRIENDS_STAGING) "qr-friends-staging-keys" else "qr-friends-keys")
  private val wrappingAlias = if (BuildConfig.QR_FRIENDS_STAGING) "qr_friends_staging_wrap_v1" else "qr_friends_portable_wrap_v1"
  private fun legacyAlias(alias: String) = if (BuildConfig.QR_FRIENDS_STAGING) "staging_$alias" else alias
  private val legacy = AndroidKeyStoreEcdsaKeyProvider()
  private val wrapping = AndroidKeyStoreSecretKeyProvider()
  override val supportsPortableKeys = true
  private fun file(alias: String) = AtomicFile(File(directory,
    QrFriendsCrypto.sha256Hex(alias.toByteArray(Charsets.UTF_8)) + ".enc"))
  private fun exists(alias: String) = file(alias).baseFile.exists() ||
    File(file(alias).baseFile.path + ".bak").exists()
  private fun read(alias: String): KeyPair {
    val encrypted = file(alias).readFully()
    require(encrypted.size in 29..4096)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, wrapping.getOrCreateAesKey(wrappingAlias),
      GCMParameterSpec(128, encrypted.copyOfRange(0, 12)))
    cipher.updateAAD(alias.toByteArray(Charsets.UTF_8))
    val plain = cipher.doFinal(encrypted.copyOfRange(12, encrypted.size))
    return try { PortableEcdsaKeyCodec.decode(String(plain, Charsets.UTF_8)) }
    finally { plain.fill(0) }
  }
  private fun write(alias: String, pair: KeyPair) {
    check(directory.isDirectory || directory.mkdirs())
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, wrapping.getOrCreateAesKey(wrappingAlias))
    cipher.updateAAD(alias.toByteArray(Charsets.UTF_8))
    require(cipher.iv.size == 12)
    val plain = PortableEcdsaKeyCodec.encode(pair).toByteArray(Charsets.UTF_8)
    val encrypted = try { cipher.iv + cipher.doFinal(plain) } finally { plain.fill(0) }
    val atomic = file(alias)
    val stream = atomic.startWrite()
    try { stream.write(encrypted); atomic.finishWrite(stream) }
    catch (e: Exception) { atomic.failWrite(stream); throw e }
  }
  @Synchronized override fun hasKey(alias: String): Boolean =
    if (exists(alias)) runCatching { read(alias); true }.getOrDefault(false) else legacy.hasKey(legacyAlias(alias))
  @Synchronized override fun getOrCreateKeyPair(alias: String): PublicKey {
    if (exists(alias)) return read(alias).public
    if (legacy.hasKey(legacyAlias(alias))) return legacy.getOrCreateKeyPair(legacyAlias(alias))
    val pair = KeyPairGenerator.getInstance("EC").apply {
      initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
    }.generateKeyPair()
    write(alias, pair)
    return pair.public
  }
  @Synchronized override fun getPublicKey(alias: String): PublicKey? =
    if (exists(alias)) runCatching { read(alias).public }.getOrNull() else legacy.getPublicKey(legacyAlias(alias))
  @Synchronized override fun signSha256WithEcdsaDer(alias: String, data: ByteArray): ByteArray {
    if (!exists(alias)) return legacy.signSha256WithEcdsaDer(legacyAlias(alias), data)
    return Signature.getInstance("SHA256withECDSA").run {
      initSign(read(alias).private); update(data); sign()
    }
  }
  @Synchronized override fun exportPortableKey(alias: String): String? =
    if (exists(alias)) PortableEcdsaKeyCodec.encode(read(alias)) else null
  @Synchronized override fun importPortableKey(alias: String, encoded: String): Boolean {
    val pair = PortableEcdsaKeyCodec.decode(encoded)
    val existing = getPublicKey(alias)
    if (existing != null) return existing.encoded.contentEquals(pair.public.encoded)
    if (exists(alias) || legacy.hasKey(legacyAlias(alias))) return false
    write(alias, pair)
    return true
  }
  @Synchronized override fun deleteKey(alias: String) {
    file(alias).delete()
    legacy.deleteKey(legacyAlias(alias))
  }
}
