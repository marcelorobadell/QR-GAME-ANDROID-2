package com.example.di

import android.content.Context
import com.example.data.local.DatabaseProvider
import com.example.data.local.LocalEcosystemRepository
import com.example.data.local.QrCashDatabase
import com.example.data.preferences.LocalAuthStore
import com.example.data.preferences.UserPreferencesStore
import com.example.data.security.LocalCryptoVault
import com.example.domain.ads.AdMobCoordinator
import com.example.domain.fiscal.ExternalFiscalLookupGateway
import com.example.domain.fiscal.LocalOnlyFiscalLookupGateway
import com.example.domain.referrals.PendingApprovalReferralGateway
import com.example.domain.referrals.ReferralRegistryGateway
import com.squareup.moshi.Moshi

/**
 * Container de dependências Local-First (Seção 02 / Seção 14).
 * Sem dependências de Retrofit, OkHttp, servidor Laravel remoto ou fila Outbox.
 */
class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val moshi: Moshi by lazy {
    Moshi.Builder().build()
  }

  val cryptoVault: LocalCryptoVault by lazy {
    LocalCryptoVault(moshi = moshi)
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

  val referralGateway: ReferralRegistryGateway by lazy {
    PendingApprovalReferralGateway()
  }

  val externalFiscalGateway: ExternalFiscalLookupGateway by lazy {
    LocalOnlyFiscalLookupGateway()
  }

  val ecosystemRepository: LocalEcosystemRepository by lazy {
    LocalEcosystemRepository(
      database = database,
      cryptoVault = cryptoVault,
      referralGateway = referralGateway,
      externalFiscalGateway = externalFiscalGateway,
      moshi = moshi,
    )
  }

  val adMobCoordinator: AdMobCoordinator by lazy {
    AdMobCoordinator()
  }
}
