package com.example.di

import com.example.BuildConfig
import android.content.Context
import com.example.data.local.DatabaseProvider
import com.example.data.local.LocalEcosystemRepository
import com.example.data.local.QrCashDatabase
import com.example.data.preferences.LocalAuthStore
import com.example.data.preferences.UserPreferencesStore
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.HttpsUrlConnectionTransport
import com.example.data.remote.QrFriendsApiGateway
import com.example.data.security.AndroidKeyStoreSecretKeyProvider
import com.example.data.security.SecretKeyProvider
import com.example.data.security.PortableEcdsaKeyProvider
import com.example.data.security.LocalCryptoVault
import com.example.data.security.QrFriendsCrypto
import com.example.domain.ads.AdMobCoordinator
import com.example.domain.ads.AdEnvironment
import com.example.domain.ads.RealAdMobRuntime
import com.example.domain.fiscal.ExternalFiscalLookupGateway
import com.example.domain.fiscal.LocalOnlyFiscalLookupGateway
import com.example.domain.referrals.ReferralRegistryGateway
import com.squareup.moshi.Moshi

/**
 * Container de dependências Local-First com integração definitiva QR Friends (`qr-game-api` v1.2.0).
 */
class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val moshi: Moshi by lazy {
    Moshi.Builder().build()
  }

  val cryptoVault: LocalCryptoVault by lazy {
    val provider = AndroidKeyStoreSecretKeyProvider()
    val scopedProvider = if (BuildConfig.QR_FRIENDS_STAGING) object : SecretKeyProvider {
      override fun getOrCreateAesKey(alias: String) = provider.getOrCreateAesKey("staging_$alias")
      override fun getOrCreateHmacKey(alias: String) = provider.getOrCreateHmacKey("staging_$alias")
      override fun deleteKey(alias: String) = provider.deleteKey("staging_$alias")
    } else provider
    LocalCryptoVault(keyProvider = scopedProvider, moshi = moshi)
  }

  val qrFriendsCrypto: QrFriendsCrypto by lazy {
    QrFriendsCrypto(keyProvider = PortableEcdsaKeyProvider(appContext))
  }

  val preferencesStore: UserPreferencesStore by lazy {
    UserPreferencesStore(appContext)
  }

  val localAuthStore: LocalAuthStore by lazy {
    LocalAuthStore(appContext)
  }

  val database: QrCashDatabase by lazy {
    DatabaseProvider.getDatabase(appContext)
  }

  val connectivityObserver: ConnectivityObserver by lazy {
    ConnectivityObserver(appContext)
  }

  val referralGateway: ReferralRegistryGateway by lazy {
    QrFriendsApiGateway(
      crypto = qrFriendsCrypto,
      transport = HttpsUrlConnectionTransport(),
      moshi = moshi,
      baseUrl = if (BuildConfig.QR_FRIENDS_STAGING) QrFriendsApiGateway.STAGING_BASE_URL else QrFriendsApiGateway.OFFICIAL_BASE_URL,
    )
  }

  val externalFiscalGateway: ExternalFiscalLookupGateway by lazy {
    LocalOnlyFiscalLookupGateway()
  }

  val ecosystemRepository: LocalEcosystemRepository by lazy {
    LocalEcosystemRepository(
      database = database,
      profilePhotos = com.example.data.local.ProfilePhotoStore(appContext),
      cryptoVault = cryptoVault,
      qrFriendsCrypto = qrFriendsCrypto,
      referralGateway = referralGateway,
      externalFiscalGateway = externalFiscalGateway,
      moshi = moshi,
      allowBackupTransfer = !BuildConfig.QR_FRIENDS_STAGING,
      requirePrivacyReconciliation = true,
    )
  }

  val adMobCoordinator: AdMobCoordinator by lazy {
    AdMobCoordinator().apply {
      configureMvp(
        if (BuildConfig.DEBUG) AdEnvironment.TEST_DEVELOPMENT else AdEnvironment.PRODUCTION,
        if (BuildConfig.ADMOB_ENABLED) BuildConfig.ADMOB_BANNER_ID else "",
        if (BuildConfig.ADMOB_ENABLED) BuildConfig.ADMOB_REWARDED_ID else "",
      )
    }
  }

  val adMobRuntime: RealAdMobRuntime by lazy { RealAdMobRuntime(appContext) }
}
