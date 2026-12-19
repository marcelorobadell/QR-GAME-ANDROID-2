package com.example.data.local

import com.example.domain.referrals.FiscalReview
import androidx.room.withTransaction
import com.example.data.remote.DisconnectedTestTransport
import com.example.data.remote.QrFriendsApiGateway
import com.example.data.security.BackupDecryptResult
import com.example.data.security.InMemoryTestEcdsaKeyProvider
import com.example.data.security.LocalCryptoVault
import com.example.data.security.QrFriendsCrypto
import com.example.domain.ads.AdFormat
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.review.ReviewAccessPolicy
import com.example.domain.fiscal.ExternalFiscalLookupGateway
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.LocalOnlyFiscalLookupGateway
import com.example.domain.fiscal.NfeQrParser
import com.example.domain.fiscal.ParsedFiscalKey
import com.example.domain.model.AchievementItem
import com.example.domain.model.AchievementState
import com.example.domain.model.ConversionRecord
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.FiscalReceipt
import com.example.domain.model.LedgerDirection
import com.example.domain.model.LedgerEntry
import com.example.domain.model.MissionCategory
import com.example.domain.model.MissionItem
import com.example.domain.model.NotificationItem
import com.example.domain.model.ReceiptStatus
import com.example.domain.model.ReferralGuest
import com.example.domain.model.ReferralStatus
import com.example.domain.model.RewardOffer
import com.example.domain.model.StoreCategory
import com.example.domain.model.StoreProduct
import com.example.domain.model.UserLevelTier
import com.example.domain.model.UserProfile
import com.example.domain.model.WalletSnapshot
import com.example.domain.referrals.PublicReferralEventEntry
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.example.domain.referrals.ReferralRegistryGateway
import com.example.domain.referrals.ReferralValidationOutcome
import com.example.domain.referrals.RemoteAuthVerifyOutcome
import com.example.domain.referrals.RemoteDeleteOutcome
import com.example.domain.referrals.RemoteKeyRotateOutcome
import com.example.domain.referrals.RemoteRegisterOutcome
import com.example.domain.referrals.RemoteRegistrationStatus
import com.example.domain.referrals.RemoteSyncOutcome
import com.example.domain.referrals.RemoteSyncPhase
import com.example.ui.components.QrXpMicrointeractionEvent
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class FiscalScanOutcome {
  data class Accepted(val receipt: FiscalReceipt, val parsed: ParsedFiscalKey) : FiscalScanOutcome()
  data class Pending(val message: String) : FiscalScanOutcome()
  data class Duplicate(val reason: String) : FiscalScanOutcome()
  data class Invalid(val reason: String) : FiscalScanOutcome()
}

sealed class ReferralLinkOutcome {
  data class Accepted(val normalizedId: String, val externalStatusNote: String) : ReferralLinkOutcome()
  data class Rejected(val reason: String) : ReferralLinkOutcome()
}

sealed class AuthActionOutcome {
  data class Success(val accountId: String, val referralId: String, val message: String) : AuthActionOutcome()
  data class Failure(val reason: String, val countAsInvalidCredentials: Boolean = true) : AuthActionOutcome()
}

sealed class StorePurchaseOutcome {
  data class Purchased(val product: StoreProduct) : StorePurchaseOutcome()
  data class Rejected(val reason: String) : StorePurchaseOutcome()
}

sealed class BackupOperationOutcome {
  data class ExportReady(val encryptedEnvelopeJson: String, val summary: String) : BackupOperationOutcome()
  data class Imported(val accountId: String, val username: String, val message: String) : BackupOperationOutcome()
  data class Failure(val reason: String) : BackupOperationOutcome()
}

sealed class RemoteSyncTriggerOutcome {
  data class Synced(val newEventsCount: Int, val newReferralsRewarded: Int, val message: String) : RemoteSyncTriggerOutcome()
  data class Pending(val message: String) : RemoteSyncTriggerOutcome()
  data class Failed(val message: String) : RemoteSyncTriggerOutcome()
}

sealed class AccountDeletionOutcome {
  data class Completed(val message: String) : AccountDeletionOutcome()
  data class NotCompleted(val message: String) : AccountDeletionOutcome()
}

private fun String.isDeletionInProgress(): Boolean = this == RemoteRegistrationStatus.DELETION_PENDING.name ||
  this == RemoteRegistrationStatus.DELETION_CONFIRMED.name

data class LocalEcosystemState(
  val isAuthenticated: Boolean = false,
  val integrityVerified: Boolean = true,
  val profile: UserProfile = emptyProfile(),
  val wallet: WalletSnapshot = emptyWallet(),
  val dailyCheckInDone: Boolean = false,
  val appliedReferralCode: String? = null,
  val referralQualified: Boolean = false,
  val remoteRegistrationStatus: RemoteRegistrationStatus = RemoteRegistrationStatus.NOT_REGISTERED,
  val remoteSyncPhase: RemoteSyncPhase = RemoteSyncPhase.IDLE,
  val lastReferralSyncEpochMs: Long = 0L,
  val lastReferralSyncError: String? = null,
  val hasLocalEcdsaKey: Boolean = false,
  val hasPendingKeyRotation: Boolean = false,
  val receipts: List<FiscalReceipt> = emptyList(),
  val ledger: List<LedgerEntry> = emptyList(),
  val conversions: List<ConversionRecord> = emptyList(),
  val missions: List<MissionItem> = EconomyRulesConfig.initialMissions,
  val levels: List<UserLevelTier> = EconomyRulesConfig.levelTiers,
  val achievements: List<AchievementItem> = EconomyRulesConfig.initialAchievements,
  val referrals: List<ReferralGuest> = emptyList(),
  val rewards: List<RewardOffer> = EconomyRulesConfig.initialRewardOffers,
  val storeProducts: List<StoreProduct> = EconomyRulesConfig.storeCatalog,
  val notifications: List<NotificationItem> = emptyList(),
) {
  companion object {
    fun emptyProfile(): UserProfile = UserProfile(
      displayName = "Visitante",
      handle = "@visitante",
      memberSince = "Visitante",
      level = 1,
      levelName = "Bronze",
      referralCode = "0000",
      activeFrameName = "Moldura Inicial Bronze",
      dailyStreakDays = 0,
      receiptsValidatedCount = 0,
    )

    fun emptyWallet(): WalletSnapshot = WalletSnapshot(
      qrCoinBalance = 0L,
      usdUnitMicros = 0L,
      qrXpBalance = 0L,
      pendingQrCoin = 0L,
      hasReachedInternalGoal = false,
      ruleVersion = EconomyRulesConfig.RULE_VERSION,
    )
  }
}

/**
 * Repositório autoritativo Local-First (Seções 04, 05, 06, 07, 08, 09, 10, 11, 12).
 * Toda a economia virtual é persistida localmente em Room com transações atômicas,
 * aritmética exata sem ponto flutuante, idempotência por chave e integridade via LocalCryptoVault.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LocalEcosystemRepository(
  private val database: QrCashDatabase,
  private val cryptoVault: LocalCryptoVault,
  private val qrFriendsCrypto: QrFriendsCrypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider()),
  private val referralGateway: ReferralRegistryGateway = QrFriendsApiGateway(
    crypto = qrFriendsCrypto,
    transport = DisconnectedTestTransport(),
    moshi = Moshi.Builder().build(),
  ),
  private val externalFiscalGateway: ExternalFiscalLookupGateway = LocalOnlyFiscalLookupGateway(),
  private val moshi: Moshi = Moshi.Builder().build(),
  private val nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
  scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
  private val allowBackupTransfer: Boolean = true,
  // Legacy isolated repository fixtures may opt out; all actual app containers use the strict default.
  private val requireConfirmedRegistration: Boolean = true,
  // AppContainer enables this for the real application; old isolated fixtures model legacy API contracts.
  private val requirePrivacyReconciliation: Boolean = false,
  private val profilePhotos: ProfilePhotoStore? = null,
  private val fiscalReviewer: suspend (String, String, String, String, Long) -> FiscalReview = referralGateway::reviewFiscal,
) {
  private val activeAccountId = MutableStateFlow<String?>(null)
  private val _lastXpEvent = MutableStateFlow<QrXpMicrointeractionEvent?>(null)
  val lastXpEvent: StateFlow<QrXpMicrointeractionEvent?> = _lastXpEvent.asStateFlow()

  private val _remoteSyncPhase = MutableStateFlow(RemoteSyncPhase.IDLE)
  val remoteSyncPhase: StateFlow<RemoteSyncPhase> = _remoteSyncPhase.asStateFlow()

  private val syncMutex = Mutex()
  private val reviewProvisioningMutex = Mutex()
  private val secureRandom = SecureRandom()
  private val backupSnapshotAdapter = moshi.adapter(LocalBackupSnapshot::class.java)

  val state: StateFlow<LocalEcosystemState> = activeAccountId
    .flatMapLatest { accountId ->
      if (accountId.isNullOrBlank()) {
        flowOf(LocalEcosystemState(isAuthenticated = false))
      } else {
        observeAccountState(accountId).catch {
          emit(LocalEcosystemState(isAuthenticated = false))
        }
      }
    }
    .stateIn(
      scope = scope,
      started = SharingStarted.Eagerly,
      initialValue = LocalEcosystemState(isAuthenticated = false),
    )

  fun setActiveAccountId(accountId: String?) {
    activeAccountId.value = accountId
  }

  fun clearLastXpEvent() {
    _lastXpEvent.value = null
  }

  private fun walletIntegrityValid(wallet: LocalWalletEntity): Boolean =
    cryptoVault.verifyWalletIntegrityDigest(wallet.integrityDigest, wallet.accountId,
      wallet.qrCoinBalance, wallet.usdUnitMicros, wallet.qrXpBalance, wallet.pendingQrCoin, wallet.ruleVersion)

  private suspend fun verifiedWallet(accountId: String): LocalWalletEntity? =
    database.walletDao().getWallet(accountId)?.takeIf(::walletIntegrityValid)

  private fun protectFiscalKey(value: String): String =
    "enc-v1:" + cryptoVault.encryptWithKeystore(value)

  private fun revealFiscalKey(value: String, hash: String): String? {
    val plain = if (value.startsWith("enc-v1:")) cryptoVault.decryptWithKeystore(value.removePrefix("enc-v1:")) else value
    return plain?.takeIf { cryptoVault.sha256Hex(it) == hash }
  }

  private suspend fun protectLegacyFiscalKeys(accountId: String) {
    database.withTransaction {
      database.receiptDao().listByAccount(accountId).filterNot { it.accessKey.startsWith("enc-v1:") }.forEach { receipt ->
        val plain = revealFiscalKey(receipt.accessKey, receipt.accessKeyHash) ?: return@forEach
        database.receiptDao().protectAccessKey(accountId, receipt.id, receipt.accessKey, protectFiscalKey(plain))
      }
    }
  }

  private fun observeAccountState(accountId: String): Flow<LocalEcosystemState> {
    val coreFlow = combine(
      database.accountDao().observeAccount(accountId),
      database.walletDao().observeWallet(accountId),
      database.receiptDao().observeReceipts(accountId),
      database.ledgerDao().observeLedger(accountId),
      database.conversionDao().observeConversions(accountId),
    ) { account, wallet, receipts, ledger, conversions ->
      CoreBundle(account, wallet, receipts, ledger, conversions)
    }

    val gamificationFlow = combine(
      database.missionDao().observeMissions(accountId),
      database.achievementDao().observeAchievements(accountId),
      database.storeInventoryDao().observeInventory(accountId),
      database.referralDao().observeReferrals(accountId),
      database.notificationDao().observeNotifications(accountId),
    ) { missions, achievements, inventory, referrals, notifications ->
      GamificationBundle(missions, achievements, inventory, referrals, notifications)
    }

    return combine(coreFlow, gamificationFlow, _remoteSyncPhase) { core, gam, syncPhase ->
      val acct = core.account
      val wal = core.wallet
      if (acct == null || wal == null) {
        return@combine LocalEcosystemState(isAuthenticated = false)
      }

      val integrityOk = cryptoVault.verifyWalletIntegrityDigest(
        digest = wal.integrityDigest,
        accountId = acct.accountId,
        qrCoinBalance = wal.qrCoinBalance,
        usdUnitMicros = wal.usdUnitMicros,
        qrXpBalance = wal.qrXpBalance,
        pendingQrCoin = wal.pendingQrCoin,
        ruleVersion = wal.ruleVersion,
      )
      if (core.receipts.any { !it.accessKey.startsWith("enc-v1:") }) {
        try { protectLegacyFiscalKeys(accountId) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { /* Preserve unreadable legacy data. */ }
      }
      val tier = EconomyRulesConfig.computeLevel(wal.qrXpBalance)
      val todayKey = currentDayKey()
      val invByProd = gam.inventory.associateBy { it.productId }
      val regStatus = runCatching {
        RemoteRegistrationStatus.valueOf(acct.remoteRegistrationStatus)
      }.getOrDefault(RemoteRegistrationStatus.NOT_REGISTERED)
      val hasKey = acct.remoteKeyAlias?.let { qrFriendsCrypto.hasKey(it) } ?: false
      val hasPendingRotation = !acct.pendingRotationKeyAlias.isNullOrBlank()

      LocalEcosystemState(
        isAuthenticated = true,
        integrityVerified = integrityOk,
        profile = UserProfile(
          accountId = acct.accountId,
          username = acct.username,
          displayName = acct.displayName,
          handle = acct.handle,
          memberSince = acct.memberSinceLabel.removePrefix("Local • "),
          level = tier.level,
          levelName = tier.name,
          referralCode = acct.referralId,
          activeFrameName = acct.activeFrameName,
          dailyStreakDays = acct.dailyStreakDays,
          receiptsValidatedCount = acct.receiptsValidatedCount,
          activeThemeId = acct.activeThemeId,
          activeEmblemName = acct.activeEmblemName,
          activeEffectName = acct.activeEffectName,
          advancedAnalyticsUnlocked = acct.advancedAnalyticsUnlocked,
        ),
        wallet = WalletSnapshot(
          qrCoinBalance = wal.qrCoinBalance,
          usdUnitMicros = wal.usdUnitMicros,
          qrXpBalance = wal.qrXpBalance,
          pendingQrCoin = wal.pendingQrCoin,
          hasReachedInternalGoal = wal.usdUnitMicros >= EconomyRulesConfig.INTERNAL_GOAL_USD_MICROS,
          ruleVersion = wal.ruleVersion,
        ),
        dailyCheckInDone = acct.lastCheckInDayKey == todayKey,
        appliedReferralCode = acct.referredByReferralId,
        referralQualified = acct.referralQualified,
        remoteRegistrationStatus = regStatus,
        remoteSyncPhase = syncPhase,
        lastReferralSyncEpochMs = acct.lastReferralSyncEpochMs,
        lastReferralSyncError = acct.lastReferralSyncError,
        hasLocalEcdsaKey = hasKey,
        hasPendingKeyRotation = hasPendingRotation,
        receipts = core.receipts.map { r ->
          FiscalReceipt(
            id = r.id,
            accessKey = revealFiscalKey(r.accessKey, r.accessKeyHash).orEmpty(),
            merchantName = r.merchantName,
            merchantCategory = r.merchantCategory,
            uf = r.uf,
            purchaseAmountCents = r.purchaseAmountCents,
            issuedAtLabel = r.issuedAtLabel,
            qrCoinAwarded = r.qrCoinAwarded,
            status = runCatching { ReceiptStatus.valueOf(r.statusName) }.getOrDefault(ReceiptStatus.VALIDATED),
            rejectionReason = r.rejectionReason,
          )
        },
        ledger = core.ledger.map { l ->
          LedgerEntry(
            id = l.id,
            title = l.title,
            subtitle = l.subtitle,
            unit = runCatching { CurrencyUnit.valueOf(l.unitName) }.getOrDefault(CurrencyUnit.QR_XP),
            direction = runCatching { LedgerDirection.valueOf(l.directionName) }.getOrDefault(LedgerDirection.CREDIT),
            amountRaw = l.amountRaw,
            timestampLabel = l.timestampLabel,
            ruleVersion = l.ruleVersion,
          )
        },
        conversions = core.conversions.map { c ->
          ConversionRecord(
            id = c.id,
            qrCoinSpent = c.qrCoinSpent,
            usdMicrosReceived = c.usdMicrosReceived,
            rateLabel = c.rateLabel,
            timestampLabel = c.timestampLabel,
          )
        },
        missions = if (gam.missions.isEmpty()) {
          EconomyRulesConfig.initialMissions
        } else {
          gam.missions.map { m ->
            val template = EconomyRulesConfig.initialMissions.find { it.id == m.missionId }
            MissionItem(
              id = m.missionId,
              title = m.title,
              description = template?.description ?: m.description,
              category = runCatching { MissionCategory.valueOf(m.categoryName) }
                .getOrDefault(template?.category ?: MissionCategory.DAILY),
              progressCurrent = m.progressCurrent,
              progressTarget = m.progressTarget,
              rewardXp = m.rewardXp,
              isClaimed = m.isClaimed,
            )
          }
        },
        levels = EconomyRulesConfig.levelTiers,
        achievements = if (gam.achievements.isEmpty()) {
          EconomyRulesConfig.initialAchievements
        } else {
          gam.achievements.map { a ->
            val template = EconomyRulesConfig.initialAchievements.find { it.id == a.achievementId }
            AchievementItem(
              id = a.achievementId,
              title = a.title,
              description = a.description,
              category = template?.category ?: com.example.domain.model.AchievementCategory.SCANNING,
              state = runCatching { AchievementState.valueOf(a.stateName) }.getOrDefault(AchievementState.LOCKED),
              rewardXp = a.rewardXp,
              progressPercent = a.progressPercent,
            )
          }
        },
        referrals = gam.referrals.map { g ->
          val syncTag = when (g.syncStatusName) {
            "SYNCED_REMOTE" -> " • Confirmado QR Friends"
            "PENDING_REMOTE" -> " • Pendente QR Friends"
            else -> ""
          }
          ReferralGuest(
            id = g.id,
            displayName = if (g.guestReferralId.isBlank()) "Jogador excluído" else "${g.guestDisplayName} (#${g.guestReferralId})",
            joinedLabel = "${g.joinedLabel}$syncTag",
            status = runCatching { ReferralStatus.valueOf(g.statusName) }.getOrDefault(ReferralStatus.PENDING),
            rewardMicros = g.rewardMicros,
          )
        },
        rewards = EconomyRulesConfig.initialRewardOffers,
        storeProducts = EconomyRulesConfig.storeCatalog.map { prod ->
          val owned = invByProd[prod.id]
          prod.copy(
            isUnlocked = owned?.isUnlocked == true,
            isEquipped = owned?.isEquipped == true,
          )
        },
        notifications = gam.notifications.map { n ->
          NotificationItem(
            id = n.id,
            title = n.title,
            message = n.message,
            categoryLabel = n.categoryLabel,
            timeAgo = n.timeAgoLabel,
            isUnread = n.isUnread,
          )
        },
      )
    }
  }

  suspend fun hasAnyRegisteredAccount(): Boolean = withContext(Dispatchers.IO) {
    database.accountDao().countAccounts() > 0
  }

  suspend fun generateAvailableReferralId(): String = withContext(Dispatchers.IO) {
    repeat(12) { attempt ->
      val candidate = "%06d".format(Locale.US, secureRandom.nextInt(1_000_000))
      if (database.accountDao().getByReferralId(candidate) != null) return@repeat
      if (attempt < 3) {
        when (referralGateway.checkIdAvailability(candidate)) {
          is ReferralIdAvailability.Available -> return@withContext candidate
          is ReferralIdAvailability.NetworkError -> return@withContext candidate
          else -> Unit
        }
      } else {
        return@withContext candidate
      }
    }
    "%08d".format(Locale.US, secureRandom.nextInt(100_000_000))
  }

  suspend fun checkRemoteIdAvailability(rawId: String): ReferralIdAvailability = withContext(Dispatchers.IO) {
    val clean = when (val check = ReferralIdValidator.validate(rawId)) {
      is ReferralIdValidationResult.Valid -> check.normalizedId
      is ReferralIdValidationResult.Invalid -> return@withContext ReferralIdAvailability.InvalidFormat(check.reason)
    }
    if (database.accountDao().getByReferralId(clean) != null) {
      return@withContext ReferralIdAvailability.Occupied(
        id = clean,
        reason = "Esta ID numérica ($clean) está indisponível. Escolha outra ID numérica.",
        serverTimeSeconds = null,
      )
    }
    referralGateway.checkIdAvailability(clean)
  }

  suspend fun validateRemoteReferrer(
    rawReferrerId: String,
    candidateOwnId: String?,
  ): ReferralValidationOutcome = withContext(Dispatchers.IO) {
    val cleanRef = when (val check = ReferralIdValidator.validate(rawReferrerId)) {
      is ReferralIdValidationResult.Valid -> check.normalizedId
      is ReferralIdValidationResult.Invalid -> {
        return@withContext ReferralValidationOutcome.Rejected("INVALID_ID_FORMAT", check.reason)
      }
    }
    val cleanCandidate = candidateOwnId?.let(ReferralIdValidator::normalize)
      ?.takeIf { ReferralIdValidator.isValid(it) }
      ?: "00000000".let { if (cleanRef == it) "00000001" else it }

    if (cleanCandidate == cleanRef) {
      return@withContext ReferralValidationOutcome.Rejected(
        code = "SELF_REFERRAL",
        reason = "Autoindicação bloqueada: o ID do indicador deve ser diferente da sua ID.",
      )
    }
    referralGateway.validateReferral(candidateId = cleanCandidate, referredBy = cleanRef)
  }

  suspend fun registerAccount(
    rawUsername: String,
    rawDisplayName: String,
    password: String,
    desiredReferralIdRaw: String? = null,
    referredByIdRaw: String? = null,
    reviewProvisioning: Boolean = false,
  ): AuthActionOutcome = withContext(Dispatchers.IO) {
    val username = normalizeUsername(rawUsername)
    val displayName = rawDisplayName.trim()
    if (reviewProvisioning && !ReviewAccessPolicy.matches(username, password)) {
      return@withContext AuthActionOutcome.Failure("Dados de demonstração inválidos.")
    }
    if (!reviewProvisioning && username == ReviewAccessPolicy.USERNAME) {
      return@withContext AuthActionOutcome.Failure("Este nome está reservado para a demonstração. Escolha outro usuário.")
    }
    if (username.length < EconomyRulesConfig.MIN_USERNAME_LENGTH || !username.all { it.isLetterOrDigit() || it == '.' || it == '_' }) {
      return@withContext AuthActionOutcome.Failure(
        "Informe um nome de usuário válido (mín. ${EconomyRulesConfig.MIN_USERNAME_LENGTH} caracteres: letras, números, '.' ou '_').",
      )
    }
    if (displayName.length < 2) {
      return@withContext AuthActionOutcome.Failure("Informe um nome de exibição com pelo menos 2 caracteres.")
    }
    if (password.length < EconomyRulesConfig.MIN_PASSWORD_LENGTH) {
      return@withContext AuthActionOutcome.Failure(
        "A senha deve ter pelo menos ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres.",
      )
    }

    val chosenReferralId = if (desiredReferralIdRaw.isNullOrBlank()) {
      generateAvailableReferralId()
    } else {
      when (val check = ReferralIdValidator.validate(desiredReferralIdRaw)) {
        is ReferralIdValidationResult.Valid -> check.normalizedId
        is ReferralIdValidationResult.Invalid -> return@withContext AuthActionOutcome.Failure(check.reason)
      }
    }

    val normalizedReferrerId = if (referredByIdRaw.isNullOrBlank()) {
      null
    } else {
      when (val check = ReferralIdValidator.validate(referredByIdRaw)) {
        is ReferralIdValidationResult.Valid -> {
          if (check.normalizedId == chosenReferralId) {
            return@withContext AuthActionOutcome.Failure("Autoindicação bloqueada: o ID do indicador deve ser diferente da sua ID.")
          }
          check.normalizedId
        }
        is ReferralIdValidationResult.Invalid -> {
          return@withContext AuthActionOutcome.Failure("ID do indicador inválida: ${check.reason}")
        }
      }
    }

    if (database.accountDao().getByUsername(username) != null) {
      return@withContext AuthActionOutcome.Failure("Este nome de usuário já está em uso neste dispositivo.")
    }
    if (database.accountDao().getByReferralId(chosenReferralId) != null) {
      return@withContext AuthActionOutcome.Failure("Esta ID numérica ($chosenReferralId) está indisponível. Escolha outra ID numérica.")
    }

    // A consulta é apenas pré-validação. A reserva definitiva é a escrita atômica do backend.
    when (val availability = referralGateway.checkIdAvailability(chosenReferralId)) {
      is ReferralIdAvailability.Occupied -> return@withContext AuthActionOutcome.Failure(availability.reason)
      is ReferralIdAvailability.InvalidFormat -> return@withContext AuthActionOutcome.Failure(availability.reason)
      is ReferralIdAvailability.NetworkError -> if (requireConfirmedRegistration) {
        return@withContext AuthActionOutcome.Failure("Não foi possível confirmar a disponibilidade global da ID. ${availability.reason}")
      }
      is ReferralIdAvailability.Available -> if (requireConfirmedRegistration && availability.id != chosenReferralId) {
        return@withContext AuthActionOutcome.Failure("A confirmação de disponibilidade pertence a outra ID.")
      }
    }
    if (normalizedReferrerId != null) {
      when (val refCheck = referralGateway.validateReferral(chosenReferralId, normalizedReferrerId)) {
        is ReferralValidationOutcome.Rejected -> return@withContext AuthActionOutcome.Failure(refCheck.reason)
        is ReferralValidationOutcome.NetworkError -> if (requireConfirmedRegistration) {
          return@withContext AuthActionOutcome.Failure("Não foi possível validar o indicador. ${refCheck.reason}")
        }
        is ReferralValidationOutcome.Valid -> if (requireConfirmedRegistration && refCheck.referrerId != normalizedReferrerId) {
          return@withContext AuthActionOutcome.Failure("A confirmação pertence a outro indicador.")
        }
      }
    }

    val nowMs = nowEpochMsProvider()
    val accountId = (if (reviewProvisioning) ReviewAccessPolicy.ACCOUNT_ID_PREFIX else "") + UUID.randomUUID().toString()
    val hashed = cryptoVault.hashPassword(password)
    val memberSince = SimpleDateFormat("MMM yyyy", Locale("pt", "BR")).format(Date(nowMs))
    val handle = "@$username"

    val keyAlias = qrFriendsCrypto.defaultAlias(accountId)
    val pubKeyB64 = runCatching { qrFriendsCrypto.ensureKeyPairAndGetSec1Base64Url(keyAlias) }.getOrNull()
    if (requireConfirmedRegistration && pubKeyB64 == null) {
      return@withContext AuthActionOutcome.Failure("Não foi possível preparar a chave de segurança. O cadastro não foi iniciado.")
    }
    val idempotencyKey = "reg-$accountId"

    val createdOutcome = database.withTransaction {
      val account = LocalAccountEntity(
        accountId = accountId,
        username = username,
        displayName = displayName,
        handle = handle,
        referralId = chosenReferralId,
        referredByReferralId = normalizedReferrerId,
        referralQualified = false,
        passwordSaltBase64 = hashed.saltBase64,
        passwordHashBase64 = hashed.hashBase64,
        passwordIterations = hashed.iterations,
        memberSinceLabel = memberSince,
        createdAtEpochMs = nowMs,
        remoteRegistrationStatus = RemoteRegistrationStatus.PENDING.name,
        remoteKeyAlias = keyAlias,
        remotePublicKeyBase64 = pubKeyB64,
        pendingRegIdempotencyKey = idempotencyKey,
      )
      database.accountDao().insert(account)

      val digest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = 0L,
        usdUnitMicros = 0L,
        qrXpBalance = 0L,
        pendingQrCoin = 0L,
        ruleVersion = EconomyRulesConfig.RULE_VERSION,
      )
      database.walletDao().upsert(
        LocalWalletEntity(
          accountId = accountId,
          qrCoinBalance = 0L,
          usdUnitMicros = 0L,
          qrXpBalance = 0L,
          pendingQrCoin = 0L,
          ruleVersion = EconomyRulesConfig.RULE_VERSION,
          integrityDigest = digest,
          updatedAtEpochMs = nowMs,
        ),
      )

      seedInitialMissionsAndAchievements(accountId)

      database.notificationDao().insert(
        LocalNotificationEntity(
          id = "not-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          title = "Conta Criada • ID $chosenReferralId",
          message = "Sua carteira está ativa. Exporte backups criptografados periodicamente. Guarde o arquivo e a senha com segurança.",
          categoryLabel = "Segurança",
          timeAgoLabel = "Agora",
          isUnread = true,
          createdAtEpochMs = nowMs,
        ),
      )

      AuthActionOutcome.Success(
        accountId = accountId,
        referralId = chosenReferralId,
        message = "Conta criada! Sua ID exclusiva é $chosenReferralId.",
      )
    }

    // Persistir antes de enviar permite repetir os mesmos bytes/chave/idempotência após resposta perdida.
    // Uma conta provisória não recebe sessão autenticada nem acesso à economia normal.
    if (!requireConfirmedRegistration) activeAccountId.value = accountId
    val regSyncResult = attemptRemoteRegistrationAndSync(accountId)
    val registered = database.accountDao().getById(accountId)?.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED.name
    if (requireConfirmedRegistration && !registered) {
      val detail = when (regSyncResult) {
        is RemoteSyncTriggerOutcome.Synced -> regSyncResult.message
        is RemoteSyncTriggerOutcome.Pending -> regSyncResult.message
        is RemoteSyncTriggerOutcome.Failed -> regSyncResult.message
      }
      return@withContext AuthActionOutcome.Failure("Cadastro ainda não confirmado. Seus dados provisórios e sua chave foram preservados. Entre com o mesmo usuário e senha para retomar. $detail", countAsInvalidCredentials = false)
    }
    activeAccountId.value = accountId
    if (requireConfirmedRegistration) {
      return@withContext createdOutcome.copy(message = "Conta criada e ID $chosenReferralId confirmada no registro global do QR Friends.")
    }
    val finalMsg = when (regSyncResult) {
      is RemoteSyncTriggerOutcome.Synced ->
        "Conta criada e ID $chosenReferralId registrada no QR Friends!"
      is RemoteSyncTriggerOutcome.Pending ->
        "Conta criada (ID $chosenReferralId). O registro no QR Friends está pendente."
      is RemoteSyncTriggerOutcome.Failed ->
        "Conta criada (ID $chosenReferralId). Aviso QR Friends: ${regSyncResult.message}"
    }
    return@withContext createdOutcome.copy(message = finalMsg)
  }

  /**
   * Provision one ordinary isolated test identity per installation, on the first
   * successful review login. The shared review credentials never unlock any
   * existing account unless its own stored password matches as usual.
   */
  suspend fun loginOrProvisionReviewAccount(username: String, password: String): AuthActionOutcome =
    withContext(Dispatchers.IO) {
      if (!ReviewAccessPolicy.matches(username, password)) {
        return@withContext AuthActionOutcome.Failure("Usuário ou senha inválidos.")
      }
      reviewProvisioningMutex.withLock {
        val existing = database.accountDao().getByUsername(ReviewAccessPolicy.USERNAME)
        if (existing != null) {
          return@withLock verifyLoginCredentials(username, password)
        }
        var candidate: String? = null
        repeat(8) {
          if (candidate == null) {
            val id = "%08d".format(Locale.US, secureRandom.nextInt(100_000_000))
            if (database.accountDao().getByReferralId(id) == null &&
              referralGateway.checkIdAvailability(id) is ReferralIdAvailability.Available) candidate = id
          }
        }
        val availableId = candidate
          ?: return@withLock AuthActionOutcome.Failure("Não foi possível preparar a demonstração. Verifique sua conexão e tente novamente.", countAsInvalidCredentials = false)
        registerAccount(
          rawUsername = ReviewAccessPolicy.USERNAME,
          rawDisplayName = "Google Play Review",
          password = password,
          desiredReferralIdRaw = availableId,
          reviewProvisioning = true,
        )
      }
    }

  suspend fun verifyLoginCredentials(rawUsername: String, password: String): AuthActionOutcome =
    withContext(Dispatchers.IO) {
      val username = normalizeUsername(rawUsername)
      if (username.isBlank() || password.isEmpty()) {
        return@withContext AuthActionOutcome.Failure("Informe usuário e senha.")
      }
      val account = database.accountDao().getByUsername(username)
        ?: return@withContext AuthActionOutcome.Failure("Usuário ou senha inválidos.")

      val valid = cryptoVault.verifyPassword(
        password = password,
        expectedSaltBase64 = account.passwordSaltBase64,
        expectedHashBase64 = account.passwordHashBase64,
        iterations = account.passwordIterations,
      )
      if (!valid) {
        return@withContext AuthActionOutcome.Failure("Usuário ou senha inválidos.")
      }
      upgradePasswordHashIfNeeded(account, password)
      if (requireConfirmedRegistration && account.remoteRegistrationStatus == RemoteRegistrationStatus.PENDING.name) {
        val result = attemptRemoteRegistrationAndSync(account.accountId)
        if (database.accountDao().getById(account.accountId)?.remoteRegistrationStatus != RemoteRegistrationStatus.REGISTERED.name) {
          val detail = when (result) {
            is RemoteSyncTriggerOutcome.Synced -> result.message
            is RemoteSyncTriggerOutcome.Pending -> result.message
            is RemoteSyncTriggerOutcome.Failed -> result.message
          }
          return@withContext AuthActionOutcome.Failure("Senha verificada, mas o cadastro remoto ainda não foi confirmado. $detail", countAsInvalidCredentials = false)
        }
      }
      if (requireConfirmedRegistration && account.remoteRegistrationStatus == RemoteRegistrationStatus.CONFLICT_LEGACY.name) {
        return@withContext AuthActionOutcome.Failure("Esta ID está indisponível no registro global. Seus dados foram preservados; procure o suporte para recuperar o acesso.", countAsInvalidCredentials = false)
      }
      activeAccountId.value = account.accountId
      AuthActionOutcome.Success(
        accountId = account.accountId,
        referralId = account.referralId,
        message = "Bem-vindo de volta, ${account.displayName}!",
      )
    }

  suspend fun verifyPasswordForAccount(accountId: String, password: String): Boolean =
    withContext(Dispatchers.IO) {
      val account = database.accountDao().getById(accountId) ?: return@withContext false
      val verified = cryptoVault.verifyPassword(
        password = password,
        expectedSaltBase64 = account.passwordSaltBase64,
        expectedHashBase64 = account.passwordHashBase64,
        iterations = account.passwordIterations,
      )
      if (verified) upgradePasswordHashIfNeeded(account, password)
      verified
    }

  private suspend fun upgradePasswordHashIfNeeded(account: LocalAccountEntity, password: String) {
    if (account.passwordIterations >= LocalCryptoVault.PBKDF2_ITERATIONS) return
    val upgraded = cryptoVault.hashPassword(password)
    database.withTransaction {
      val current = database.accountDao().getById(account.accountId) ?: return@withTransaction
      if (current.passwordHashBase64 == account.passwordHashBase64 &&
        current.passwordSaltBase64 == account.passwordSaltBase64 &&
        current.passwordIterations == account.passwordIterations) {
        database.accountDao().update(current.copy(passwordSaltBase64 = upgraded.saltBase64,
          passwordHashBase64 = upgraded.hashBase64, passwordIterations = upgraded.iterations))
      }
    }
  }

  suspend fun getAccountSummary(accountId: String): LocalAccountEntity? = withContext(Dispatchers.IO) {
    database.accountDao().getById(accountId)
  }

  suspend fun readProfilePhoto(accountId: String): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
    if (accountId == activeAccountId.value) profilePhotos?.read(accountId) else null
  }

  suspend fun saveProfilePhoto(accountId: String, uri: android.net.Uri) = withContext(Dispatchers.IO) {
    val store = checkNotNull(profilePhotos)
    val image = store.thumbnail(uri)
    syncMutex.withLock {
      check(accountId == activeAccountId.value)
      val account = checkNotNull(database.accountDao().getById(accountId))
      check(!account.remoteRegistrationStatus.isDeletionInProgress())
      store.write(accountId, image)
    }
  }

  suspend fun updateProfile(displayName: String, handle: String): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    val cleanName = displayName.trim()
    val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
    if (cleanName.length < 2 || cleanHandle.length < 3) return@withContext false
    database.withTransaction {
      val current = database.accountDao().getById(accountId) ?: return@withTransaction false
      database.accountDao().update(current.copy(displayName = cleanName, handle = cleanHandle))
      true
    }
  }

  private suspend fun reserveFiscal(accountId: String, parsed: ParsedFiscalKey, cents: Long, nowMs: Long) = database.withTransaction {
    val dao = database.receiptDao()
    val previous = dao.byHash(accountId, parsed.accessKeyHash)
    if (previous != null) previous to false else {
      val receipt = LocalReceiptEntity(
        id = "rcp-${UUID.randomUUID()}", accountId = accountId, accessKey = protectFiscalKey(parsed.accessKey),
        accessKeyHash = parsed.accessKeyHash, merchantName = "Nota ${parsed.model.label}", merchantCategory = "",
        uf = parsed.ufSigla, purchaseAmountCents = cents, issuedAtLabel = formatNowLabel(nowMs),
        qrCoinAwarded = 0L, statusName = ReceiptStatus.PENDING.name, createdAtEpochMs = nowMs,
      )
      dao.insert(receipt)
      receipt to true
    }
  }

  suspend fun queueReceipt(key: String, cents: Long): Pair<LocalReceiptEntity, Boolean> {
    val account = requireNotNull(activeAccountId.value)
    val parsed = (NfeQrParser.parse(key) as? FiscalParseResult.Valid)?.data ?: error("Nota inválida.")
    require(cents in 1L..10_000_000_000L)
    return reserveFiscal(account, parsed, cents, nowEpochMsProvider())
  }

  suspend fun processQueued(receipt: LocalReceiptEntity): FiscalScanOutcome {
    val key = revealFiscalKey(receipt.accessKey, receipt.accessKeyHash) ?: return FiscalScanOutcome.Invalid("Chave indisponível.")
    return withContext(Dispatchers.IO) { settleFiscal(receipt.accountId, key, null, receipt.purchaseAmountCents) }
  }

  suspend fun submitFiscalScan(
    rawPayloadOrKey: String,
    merchantNameOverride: String? = null,
    purchaseCentsOverride: Long? = null,
  ): FiscalScanOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext FiscalScanOutcome.Invalid("Autentique sua conta antes de registrar notas fiscais.")
    settleFiscal(accountId, rawPayloadOrKey, merchantNameOverride, purchaseCentsOverride)
  }

  private suspend fun settleFiscal(accountId: String, rawPayloadOrKey: String, merchantNameOverride: String?,
    purchaseCentsOverride: Long?): FiscalScanOutcome = withContext(Dispatchers.IO) {
    val parsedResult = NfeQrParser.parse(rawPayloadOrKey)
    if (parsedResult is FiscalParseResult.Invalid) {
      return@withContext FiscalScanOutcome.Invalid(parsedResult.reason)
    }
    val parsed = (parsedResult as FiscalParseResult.Valid).data

    val claimed = parsed.extractedAmountCents ?: purchaseCentsOverride
    if (claimed == null || claimed !in 1L..10_000_000_000L)
      return@withContext FiscalScanOutcome.Invalid("Informe o total da nota com até duas casas decimais.")
    val account = database.accountDao().getById(accountId) ?: return@withContext FiscalScanOutcome.Invalid("Conta indisponível.")
    val nowMs = nowEpochMsProvider()
    val receiptDao = database.receiptDao()
    val candidate = reserveFiscal(accountId, parsed, claimed, nowMs).first
    if (candidate.statusName != ReceiptStatus.PENDING.name) return@withContext FiscalScanOutcome.Duplicate("Nota já registrada.")
    val review = fiscalReviewer(account.referralId, account.remoteKeyAlias.orEmpty(), candidate.id,
      parsed.accessKey, candidate.purchaseAmountCents)
    val effectiveCents = when (review) {
      FiscalReview.Pending -> return@withContext FiscalScanOutcome.Pending("Nota em análise. O resultado será atualizado automaticamente.")
      FiscalReview.Offline -> return@withContext FiscalScanOutcome.Pending("Nota na fila. O envio será retomado automaticamente.")
      FiscalReview.Duplicate -> {
        val reason = "Esta nota já recebeu aprovação em outra solicitação."
        database.withTransaction {
          val current = receiptDao.byHash(accountId, parsed.accessKeyHash)
          if (current != null && current.id == candidate.id && current.statusName == ReceiptStatus.PENDING.name)
            receiptDao.updateReceipt(current.copy(statusName = ReceiptStatus.REJECTED.name, rejectionReason = reason))
        }
        return@withContext FiscalScanOutcome.Duplicate(reason)
      }
      is FiscalReview.Approved -> review.cents
    }
    var leveledUpTier: UserLevelTier? = null
    val outcome = database.withTransaction {
      val current = receiptDao.byHash(accountId, parsed.accessKeyHash)
      if (current == null || current.id != candidate.id || current.statusName != ReceiptStatus.PENDING.name)
        return@withTransaction FiscalScanOutcome.Duplicate("Nota já processada.")
      val account = database.accountDao().getById(accountId) ?: return@withTransaction FiscalScanOutcome.Invalid("Conta não encontrada.")
      val wallet = verifiedWallet(accountId) ?: return@withTransaction FiscalScanOutcome.Invalid("Carteira não encontrada.")
      val effectiveMerchant = merchantNameOverride?.trim()?.takeIf { it.isNotBlank() }
        ?: "Estabelecimento ${parsed.model.label} (${parsed.ufSigla})"
      val rewardQrCoin = ExactEconomyMath.calculateDemoCashbackQrCoins(
        purchaseAmountCents = effectiveCents,
        cashbackBps = EconomyRulesConfig.PROVISIONAL_CASHBACK_BPS,
      )
      val xpGain = EconomyRulesConfig.FISCAL_SCAN_XP_REWARD

      val receiptEntity = LocalReceiptEntity(
        id = candidate.id,
        accountId = accountId,
        accessKey = protectFiscalKey(parsed.accessKey),
        accessKeyHash = parsed.accessKeyHash,
        merchantName = effectiveMerchant,
        merchantCategory = "Supermercado",
        uf = parsed.ufSigla,
        purchaseAmountCents = effectiveCents,
        issuedAtLabel = formatNowLabel(nowMs),
        qrCoinAwarded = rewardQrCoin,
        statusName = ReceiptStatus.VALIDATED.name,
        createdAtEpochMs = nowMs,
      )
      receiptDao.updateReceipt(receiptEntity)

      val oldLevel = EconomyRulesConfig.computeLevel(wallet.qrXpBalance)
      val newQrCoin = wallet.qrCoinBalance + rewardQrCoin
      val newXp = wallet.qrXpBalance + xpGain
      val newLevel = EconomyRulesConfig.computeLevel(newXp)
      if (newLevel.level > oldLevel.level) leveledUpTier = newLevel

      val updatedReceiptCount = account.receiptsValidatedCount + 1

      database.accountDao().update(
        account.copy(
          receiptsValidatedCount = updatedReceiptCount,
        ),
      )

      val newDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = newQrCoin,
        usdUnitMicros = wallet.usdUnitMicros,
        qrXpBalance = newXp,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          qrCoinBalance = newQrCoin,
          qrXpBalance = newXp,
          integrityDigest = newDigest,
          updatedAtEpochMs = nowMs,
        ),
      )

      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "scan-coin-${accountId}-${parsed.accessKeyHash}",
          title = "NFC-e • $effectiveMerchant",
          subtitle = "Cashback ref. 2% sobre ${ExactEconomyMath.formatBrlFromCents(effectiveCents)}",
          unitName = CurrencyUnit.QR_COIN.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = rewardQrCoin,
          balanceAfterRaw = newQrCoin,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )
      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "scan-xp-${accountId}-${parsed.accessKeyHash}",
          title = "Bônus de Leitura",
          subtitle = "Validação estrutural NFC-e (${parsed.ufSigla})",
          unitName = CurrencyUnit.QR_XP.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = xpGain,
          balanceAfterRaw = newXp,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs + 1L,
        ),
      )

      // Atualiza missões e conquistas de escaneamento/economia/nível
      updateMissionsProgressForScan(accountId, updatedReceiptCount)
      updateAchievementStates(
        accountId = accountId,
        receiptsCount = updatedReceiptCount,
        qrCoinBalance = newQrCoin,
        xpBalance = newXp,
        streakDays = account.dailyStreakDays,
      )

      val domainReceipt = FiscalReceipt(
        id = receiptEntity.id,
        accessKey = parsed.accessKey,
        merchantName = receiptEntity.merchantName,
        merchantCategory = receiptEntity.merchantCategory,
        uf = receiptEntity.uf,
        purchaseAmountCents = receiptEntity.purchaseAmountCents,
        issuedAtLabel = receiptEntity.issuedAtLabel,
        qrCoinAwarded = receiptEntity.qrCoinAwarded,
        status = ReceiptStatus.VALIDATED,
      )
      FiscalScanOutcome.Accepted(receipt = domainReceipt, parsed = parsed)
    }

    if (outcome is FiscalScanOutcome.Accepted) {
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = EconomyRulesConfig.FISCAL_SCAN_XP_REWARD,
        sourceLabel = "Leitura NFC-e",
        leveledUpTo = leveledUpTier,
      )
    }
    return@withContext outcome
  }

  suspend fun convertQrCoins(qrCoinsToConvert: Long): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    if (qrCoinsToConvert <= 0L) return@withContext false
    val usdMicrosGained = ExactEconomyMath.convertQrCoinToUsdMicros(qrCoinsToConvert)
    if (usdMicrosGained <= 0L) return@withContext false
    val nowMs = nowEpochMsProvider()

    database.withTransaction {
      val wallet = verifiedWallet(accountId) ?: return@withTransaction false
      if (wallet.qrCoinBalance < qrCoinsToConvert) return@withTransaction false

      val nextCoins = wallet.qrCoinBalance - qrCoinsToConvert
      val nextUsd = wallet.usdUnitMicros + usdMicrosGained
      if (nextCoins < 0L || nextUsd < wallet.usdUnitMicros) return@withTransaction false

      val nextDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = nextCoins,
        usdUnitMicros = nextUsd,
        qrXpBalance = wallet.qrXpBalance,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          qrCoinBalance = nextCoins,
          usdUnitMicros = nextUsd,
          integrityDigest = nextDigest,
          updatedAtEpochMs = nowMs,
        ),
      )

      val txKey = "conv-$accountId-${UUID.randomUUID()}"
      database.conversionDao().insertIgnore(
        LocalConversionEntity(
          id = "cnv-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = txKey,
          qrCoinSpent = qrCoinsToConvert,
          usdMicrosReceived = usdMicrosGained,
          rateLabel = "100.000 QR-COIN = 1 U\$-D",
          timestampLabel = formatNowLabel(nowMs),
          createdAtEpochMs = nowMs,
        ),
      )
      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "$txKey-debit",
          title = "Conversão • Debitado QR-COIN",
          subtitle = "Taxa 100.000 : 1",
          unitName = CurrencyUnit.QR_COIN.name,
          directionName = LedgerDirection.DEBIT.name,
          amountRaw = qrCoinsToConvert,
          balanceAfterRaw = nextCoins,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )
      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "$txKey-credit",
          title = "Conversão QR-COIN → U\$-D",
          subtitle = "${ExactEconomyMath.formatInteger(qrCoinsToConvert)} QR-COIN convertidos",
          unitName = CurrencyUnit.USD_UNIT.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = usdMicrosGained,
          balanceAfterRaw = nextUsd,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs + 1L,
        ),
      )

      incrementMissionProgress(accountId, "mis-3", 1)
      markAchievementCompleted(accountId, "ach-4")
      true
    }
  }

  suspend fun unlockStoreProduct(productId: String): StorePurchaseOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext StorePurchaseOutcome.Rejected("Faça login na conta para comprar na QR Store.")
    val product = EconomyRulesConfig.storeCatalog.find { it.id == productId }
      ?: return@withContext StorePurchaseOutcome.Rejected("Produto não encontrado no catálogo v1.0.")
    if (product.priceUsdMicros <= 0L) {
      return@withContext StorePurchaseOutcome.Rejected("Preço inválido para este produto.")
    }
    val nowMs = nowEpochMsProvider()

    database.withTransaction {
      val existing = database.storeInventoryDao().getItem(accountId, productId)
      if (existing != null && existing.isUnlocked) {
        return@withTransaction StorePurchaseOutcome.Rejected("Você já possui ${product.name} no seu inventário.")
      }
      val wallet = verifiedWallet(accountId)
        ?: return@withTransaction StorePurchaseOutcome.Rejected("Carteira indisponível.")
      if (wallet.usdUnitMicros < product.priceUsdMicros) {
        return@withTransaction StorePurchaseOutcome.Rejected("Saldo insuficiente em U\$-D para adquirir ${product.name}.")
      }
      val account = database.accountDao().getById(accountId)
        ?: return@withTransaction StorePurchaseOutcome.Rejected("Conta indisponível.")

      val newUsdMicros = wallet.usdUnitMicros - product.priceUsdMicros
      val newDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = wallet.qrCoinBalance,
        usdUnitMicros = newUsdMicros,
        qrXpBalance = wallet.qrXpBalance, // QR-XP nunca é gasto na loja
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          usdUnitMicros = newUsdMicros,
          integrityDigest = newDigest,
          updatedAtEpochMs = nowMs,
        ),
      )

      unequipSameCategoryItems(accountId, product.category)
      database.storeInventoryDao().insertIgnore(
        LocalStoreInventoryEntity(
          rowId = "$accountId:$productId",
          accountId = accountId,
          productId = productId,
          isUnlocked = true,
          isEquipped = true,
          paidUsdMicros = product.priceUsdMicros,
          acquiredAtEpochMs = nowMs,
        ),
      )

      applyEquippedCustomizationToAccount(account, product)

      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "store-buy-$accountId-$productId",
          title = "QR Store: ${product.name}",
          subtitle = "Aquisição de ${product.category.label} com U\$-D",
          unitName = CurrencyUnit.USD_UNIT.name,
          directionName = LedgerDirection.DEBIT.name,
          amountRaw = product.priceUsdMicros,
          balanceAfterRaw = newUsdMicros,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )

      incrementMissionProgress(accountId, "mis-5", 1)
      markAchievementCompleted(accountId, "ach-6")

      StorePurchaseOutcome.Purchased(product.copy(isUnlocked = true, isEquipped = true))
    }
  }

  suspend fun equipStoreProduct(productId: String): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    val product = EconomyRulesConfig.storeCatalog.find { it.id == productId } ?: return@withContext false
    database.withTransaction {
      val owned = database.storeInventoryDao().getItem(accountId, productId) ?: return@withTransaction false
      if (!owned.isUnlocked) return@withTransaction false
      val account = database.accountDao().getById(accountId) ?: return@withTransaction false

      unequipSameCategoryItems(accountId, product.category)
      database.storeInventoryDao().update(owned.copy(isEquipped = true))
      applyEquippedCustomizationToAccount(account, product)
      true
    }
  }

  private suspend fun unequipSameCategoryItems(accountId: String, category: StoreCategory) {
    val sameCatIds = EconomyRulesConfig.storeCatalog
      .filter { it.category == category }
      .map { it.id }
      .toSet()
    database.storeInventoryDao().listByAccount(accountId).forEach { inv ->
      if (inv.productId in sameCatIds && inv.isEquipped) {
        database.storeInventoryDao().update(inv.copy(isEquipped = false))
      }
    }
  }

  private suspend fun applyEquippedCustomizationToAccount(account: LocalAccountEntity, product: StoreProduct) {
    val updated = when (product.category) {
      StoreCategory.THEME -> account.copy(activeThemeId = product.id)
      StoreCategory.FRAME -> account.copy(activeFrameName = product.name)
      StoreCategory.EMBLEM -> account.copy(activeEmblemName = product.name)
      StoreCategory.EFFECT -> account.copy(activeEffectName = product.name)
      StoreCategory.FEATURE -> account.copy(advancedAnalyticsUnlocked = true)
    }
    database.accountDao().update(updated)
  }

  suspend fun performDailyCheckIn(): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    val nowMs = nowEpochMsProvider()
    val todayKey = currentDayKey(nowMs)
    val bonusXp = EconomyRulesConfig.DAILY_CHECKIN_XP_REWARD
    var leveledUpTier: UserLevelTier? = null

    val done = database.withTransaction {
      val account = database.accountDao().getById(accountId) ?: return@withTransaction false
      if (account.lastCheckInDayKey == todayKey) return@withTransaction false
      val wallet = verifiedWallet(accountId) ?: return@withTransaction false

      val oldTier = EconomyRulesConfig.computeLevel(wallet.qrXpBalance)
      val nextXp = wallet.qrXpBalance + bonusXp
      val nextTier = EconomyRulesConfig.computeLevel(nextXp)
      if (nextTier.level > oldTier.level) leveledUpTier = nextTier
      val nextStreak = account.dailyStreakDays + 1

      database.accountDao().update(
        account.copy(
          dailyStreakDays = nextStreak,
          lastCheckInDayKey = todayKey,
        ),
      )

      val nextDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = wallet.qrCoinBalance,
        usdUnitMicros = wallet.usdUnitMicros,
        qrXpBalance = nextXp,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          qrXpBalance = nextXp,
          integrityDigest = nextDigest,
          updatedAtEpochMs = nowMs,
        ),
      )

      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "checkin-$accountId-$todayKey",
          title = "Check-in Diário ($nextStreak dias)",
          subtitle = "Progressão diária em QR-XP",
          unitName = CurrencyUnit.QR_XP.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = bonusXp,
          balanceAfterRaw = nextXp,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )

      updateAchievementStates(
        accountId = accountId,
        receiptsCount = account.receiptsValidatedCount,
        qrCoinBalance = wallet.qrCoinBalance,
        xpBalance = nextXp,
        streakDays = nextStreak,
      )
      true
    }

    if (done) {
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = bonusXp,
        sourceLabel = "Check-in Diário",
        leveledUpTo = leveledUpTier,
      )
    }
    done
  }

  suspend fun claimMission(missionId: String): MissionItem? = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext null
    val nowMs = nowEpochMsProvider()
    var leveledUpTier: UserLevelTier? = null

    val claimed = database.withTransaction {
      val mission = database.missionDao().getMission(accountId, missionId) ?: return@withTransaction null
      if (mission.isClaimed || mission.progressCurrent < mission.progressTarget) return@withTransaction null
      val wallet = verifiedWallet(accountId) ?: return@withTransaction null
      val account = database.accountDao().getById(accountId) ?: return@withTransaction null

      val oldTier = EconomyRulesConfig.computeLevel(wallet.qrXpBalance)
      val nextXp = wallet.qrXpBalance + mission.rewardXp
      val nextTier = EconomyRulesConfig.computeLevel(nextXp)
      if (nextTier.level > oldTier.level) leveledUpTier = nextTier

      database.missionDao().upsert(mission.copy(isClaimed = true))

      val nextDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = wallet.qrCoinBalance,
        usdUnitMicros = wallet.usdUnitMicros,
        qrXpBalance = nextXp,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          qrXpBalance = nextXp,
          integrityDigest = nextDigest,
          updatedAtEpochMs = nowMs,
        ),
      )

      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "mission-$accountId-$missionId",
          title = "Missão: ${mission.title}",
          subtitle = "Recompensa de missão em QR-XP",
          unitName = CurrencyUnit.QR_XP.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = mission.rewardXp,
          balanceAfterRaw = nextXp,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )

      val claimedCount = database.missionDao().listByAccount(accountId).count { it.isClaimed }
      if (claimedCount >= 3) {
        markAchievementCompleted(accountId, "ach-8")
      } else {
        updateAchievementProgress(accountId, "ach-8", ((claimedCount * 100) / 3).coerceIn(0, 99), AchievementState.AVAILABLE)
      }
      updateAchievementStates(
        accountId = accountId,
        receiptsCount = account.receiptsValidatedCount,
        qrCoinBalance = wallet.qrCoinBalance,
        xpBalance = nextXp,
        streakDays = account.dailyStreakDays,
      )

      MissionItem(
        id = mission.missionId,
        title = mission.title,
        description = mission.description,
        category = runCatching { MissionCategory.valueOf(mission.categoryName) }.getOrDefault(MissionCategory.DAILY),
        progressCurrent = mission.progressCurrent,
        progressTarget = mission.progressTarget,
        rewardXp = mission.rewardXp,
        isClaimed = true,
      )
    }

    claimed?.let { target ->
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = target.rewardXp,
        sourceLabel = "Missão: ${target.title}",
        leveledUpTo = leveledUpTier,
      )
    }
    claimed
  }

  suspend fun recordRewardedAdXp(
    adNetworkTxId: String,
    format: AdFormat,
    rewardXp: Long,
    expectedAccountId: String? = null,
  ): Boolean = withContext(Dispatchers.IO) {
    // An SDK callback belongs to the account which explicitly started the ad, never a later session.
    val accountId = expectedAccountId ?: activeAccountId.value ?: return@withContext false
    val safeGain = rewardXp.coerceAtLeast(1L)
    val nowMs = nowEpochMsProvider()
    val todayKey = currentDayKey(nowMs)
    var leveledUpTier: UserLevelTier? = null

    val recorded = database.withTransaction {
      val wallet = verifiedWallet(accountId) ?: return@withTransaction false
      val account = database.accountDao().getById(accountId) ?: return@withTransaction false
      val inserted = database.adRewardDao().insertIgnore(
        LocalAdRewardEntity(
          id = "ad-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          adNetworkTxId = adNetworkTxId,
          formatName = format.name,
          rewardXp = safeGain,
          dayKey = todayKey,
          createdAtEpochMs = nowMs,
        ),
      )
      if (inserted <= 0L) return@withTransaction false

      val oldTier = EconomyRulesConfig.computeLevel(wallet.qrXpBalance)
      val nextXp = wallet.qrXpBalance + safeGain
      val nextTier = EconomyRulesConfig.computeLevel(nextXp)
      if (nextTier.level > oldTier.level) leveledUpTier = nextTier

      val nextDigest = cryptoVault.computeWalletIntegrityDigest(
        accountId = accountId,
        qrCoinBalance = wallet.qrCoinBalance,
        usdUnitMicros = wallet.usdUnitMicros,
        qrXpBalance = nextXp,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      )
      database.walletDao().upsert(
        wallet.copy(
          qrXpBalance = nextXp,
          integrityDigest = nextDigest,
          updatedAtEpochMs = nowMs,
        ),
      )
      database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = "ad-xp-$adNetworkTxId",
          title = "Anúncio Recompensado",
          subtitle = "Apenas QR-XP • Exclusivo para progressão",
          unitName = CurrencyUnit.QR_XP.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = safeGain,
          balanceAfterRaw = nextXp,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )
      updateAchievementStates(
        accountId = accountId,
        receiptsCount = account.receiptsValidatedCount,
        qrCoinBalance = wallet.qrCoinBalance,
        xpBalance = nextXp,
        streakDays = account.dailyStreakDays,
      )
      true
    }

    if (recorded && activeAccountId.value == accountId) {
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = safeGain,
        sourceLabel = "Vídeo Recompensado",
        leveledUpTo = leveledUpTier,
      )
    }
    recorded
  }

  suspend fun loadAdUsageForActiveAccount(): Triple<Int, Long?, Set<String>> = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext Triple(0, null, emptySet())
    val todayKey = currentDayKey()
    val count = database.adRewardDao().countToday(accountId, todayKey)
    val lastTs = database.adRewardDao().getLastRewardTimestamp(accountId)
    val txIds = database.adRewardDao().listTxIds(accountId).toSet()
    Triple(count, lastTs, txIds)
  }

  /**
   * Atualiza o indicador pré-registro para contas ainda NÃO registradas na API qr-game-api
   * (contas legadas v0.9.x ou pendentes de envio). Contas já registradas não permitem alteração tardia.
   */
  suspend fun linkReferralCode(rawReferralId: String): ReferralLinkOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext ReferralLinkOutcome.Rejected("Autentique sua conta antes de vincular uma indicação.")

    val normalized = when (val check = ReferralIdValidator.validate(rawReferralId)) {
      is ReferralIdValidationResult.Valid -> check.normalizedId
      is ReferralIdValidationResult.Invalid -> return@withContext ReferralLinkOutcome.Rejected(check.reason)
    }

    val account = database.accountDao().getById(accountId)
      ?: return@withContext ReferralLinkOutcome.Rejected("Conta não encontrada.")

    if (account.remoteRegistrationStatus.isDeletionInProgress()) return@withContext ReferralLinkOutcome.Rejected("Exclusão integral em andamento.")
    if (account.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED.name) {
      return@withContext ReferralLinkOutcome.Rejected(
        "Pelo contrato da API QR Friends v1.2.0, o indicador é definido apenas no momento do registro global.",
      )
    }
    if (normalized == account.referralId) {
      return@withContext ReferralLinkOutcome.Rejected(
        "Autoindicação bloqueada: você não pode vincular a própria ID (${account.referralId}).",
      )
    }
    if (!account.referredByReferralId.isNullOrBlank()) {
      return@withContext ReferralLinkOutcome.Rejected(
        "Esta conta já possui a ID ${account.referredByReferralId} vinculada.",
      )
    }

    when (val remoteCheck = referralGateway.validateReferral(account.referralId, normalized)) {
      is ReferralValidationOutcome.Rejected -> {
        return@withContext ReferralLinkOutcome.Rejected(remoteCheck.reason)
      }
      else -> Unit
    }

    database.withTransaction {
      val current = database.accountDao().getById(accountId) ?: return@withTransaction
      database.accountDao().update(current.copy(referredByReferralId = normalized, lastReferralSyncError = null))
    }
    ReferralLinkOutcome.Accepted(
      normalizedId = normalized,
      externalStatusNote = "Indicador #$normalized salvo. Clique em \"Registrar no QR Friends\" para concluir o envio.",
    )
  }

  /**
   * Registra uma conta legada (NOT_REGISTERED) ou reenvia uma conta pendente (PENDING) na API qr-game-api.
   */
  suspend fun registerActiveAccountRemotely(optionalReferrerIdRaw: String? = null): RemoteSyncTriggerOutcome =
    withContext(Dispatchers.IO) {
      val accountId = activeAccountId.value
        ?: return@withContext RemoteSyncTriggerOutcome.Failed("Nenhuma conta autenticada.")
      val account = database.accountDao().getById(accountId)
        ?: return@withContext RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")

      if (account.remoteRegistrationStatus.isDeletionInProgress()) return@withContext RemoteSyncTriggerOutcome.Failed("Exclusão integral em andamento; retome em Segurança.")
      if (account.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED.name) {
        return@withContext syncReferrals(force = true)
      }
      if (account.remoteRegistrationStatus == RemoteRegistrationStatus.KEY_LOST.name) {
        return@withContext RemoteSyncTriggerOutcome.Failed(
          "Chave ECDSA do aparelho original ausente (conta restaurada de backup).",
        )
      }

      val cleanOptionalReferrer = optionalReferrerIdRaw?.let(ReferralIdValidator::normalize)?.takeIf { it.isNotBlank() }
      if (cleanOptionalReferrer != null) {
        if (!ReferralIdValidator.isValid(cleanOptionalReferrer)) {
          return@withContext RemoteSyncTriggerOutcome.Failed("ID do indicador inválida (use 4 a 8 dígitos).")
        }
        if (cleanOptionalReferrer == account.referralId) {
          return@withContext RemoteSyncTriggerOutcome.Failed("Autoindicação bloqueada.")
        }
      }

      val keyAlias = account.remoteKeyAlias ?: qrFriendsCrypto.defaultAlias(accountId)
      val pubKeyB64 = runCatching { qrFriendsCrypto.ensureKeyPairAndGetSec1Base64Url(keyAlias) }.getOrNull()
      val idempotencyKey = account.pendingRegIdempotencyKey ?: "reg-$accountId"
      val effectiveReferrer = account.referredByReferralId ?: cleanOptionalReferrer

      val registrationPrepared = database.withTransaction {
        val current = database.accountDao().getById(accountId) ?: return@withTransaction false
        if (current.remoteRegistrationStatus.isDeletionInProgress()) return@withTransaction false
        database.accountDao().update(
          current.copy(
            referredByReferralId = effectiveReferrer,
            remoteRegistrationStatus = RemoteRegistrationStatus.PENDING.name,
            remoteKeyAlias = keyAlias,
            remotePublicKeyBase64 = pubKeyB64,
            pendingRegIdempotencyKey = idempotencyKey,
            lastReferralSyncError = null,
          ),
        )
        true
      }
      if (!registrationPrepared) return@withContext RemoteSyncTriggerOutcome.Failed("Exclusão integral em andamento.")

      attemptRemoteRegistrationAndSync(accountId)
    }

  suspend fun syncReferrals(force: Boolean = false): RemoteSyncTriggerOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext RemoteSyncTriggerOutcome.Failed("Nenhuma conta autenticada.")
    val account = database.accountDao().getById(accountId)
      ?: return@withContext RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")

    val status = runCatching {
      RemoteRegistrationStatus.valueOf(account.remoteRegistrationStatus)
    }.getOrDefault(RemoteRegistrationStatus.NOT_REGISTERED)

    if (!force && status == RemoteRegistrationStatus.REGISTERED) {
      val elapsed = nowEpochMsProvider() - account.lastReferralSyncEpochMs
      if (elapsed in 0 until MIN_SYNC_THROTTLE_MS) {
        return@withContext RemoteSyncTriggerOutcome.Synced(0, 0, "Sincronização recente.")
      }
    }

    when (status) {
      RemoteRegistrationStatus.DELETION_PENDING,
      RemoteRegistrationStatus.DELETION_CONFIRMED -> RemoteSyncTriggerOutcome.Pending("Retome a exclusão integral em Segurança.")
      RemoteRegistrationStatus.NOT_REGISTERED -> RemoteSyncTriggerOutcome.Pending(
        "Conta antiga ainda não registrada no QR Friends.",
      )
      RemoteRegistrationStatus.CONFLICT_LEGACY -> RemoteSyncTriggerOutcome.Failed(
        account.lastReferralSyncError ?: "ID ${account.referralId} já ocupada por outro aparelho no registro global.",
      )
      RemoteRegistrationStatus.KEY_LOST -> RemoteSyncTriggerOutcome.Failed(
        "Chave ECDSA deste aparelho ausente após restauração/reinstalação.",
      )
      RemoteRegistrationStatus.PENDING,
      RemoteRegistrationStatus.REGISTERED -> attemptRemoteRegistrationAndSync(accountId)
    }
  }

  suspend fun syncOnConnectivityRestoredIfPending(): RemoteSyncTriggerOutcome? = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext null
    val account = database.accountDao().getById(accountId) ?: return@withContext null
    val status = runCatching {
      RemoteRegistrationStatus.valueOf(account.remoteRegistrationStatus)
    }.getOrDefault(RemoteRegistrationStatus.NOT_REGISTERED)
    if (status == RemoteRegistrationStatus.PENDING ||
      !account.pendingRotationKeyAlias.isNullOrBlank() ||
      (status == RemoteRegistrationStatus.REGISTERED && !account.lastReferralSyncError.isNullOrBlank())
    ) {
      syncReferrals(force = true)
    } else {
      null
    }
  }

  /**
   * Complementa localmente recompensas de indicação aprovadas (ex.: eventos `referral.created` de indicado
   * previamente gravados com 0 micros antes da aprovação definitiva de 5 U$-D para o indicado), sem duplicar créditos.
   */
  suspend fun reconcileApprovedReferralRewards(): Int = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext 0
    // Do not credit a legacy event before checking privacy with the authoritative service.
    if (requirePrivacyReconciliation) return@withContext 0
    syncMutex.withLock {
      reconcileApprovedReferralRewardsLocked(accountId)
    }
  }

  private suspend fun reconcileApprovedReferralRewardsLocked(accountId: String): Int {
    val nowMs = nowEpochMsProvider()
    return database.withTransaction {
      val account = database.accountDao().getById(accountId) ?: return@withTransaction 0
      val events = database.referralEventDao().listByAccount(accountId)
      val refereeEvents = events.filter {
        it.eventType == "referral.created" &&
          it.role == "referee" &&
          it.refereeId == account.referralId &&
          ReferralIdValidator.isValid(it.referrerId) &&
          it.referrerId != account.referralId &&
          (account.referredByReferralId.isNullOrBlank() || account.referredByReferralId == it.referrerId)
      }
      if (refereeEvents.isEmpty()) return@withTransaction 0

      val alreadyRewardedElsewhere = refereeEvents.any {
        it.rewardMicros >= EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
      } || database.ledgerDao().countByIdempotencyKey("ref-referee-$accountId") > 0

      if (alreadyRewardedElsewhere) return@withTransaction 0

      val targetEvent = refereeEvents.firstOrNull {
        it.rewardMicros < EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
      } ?: return@withTransaction 0

      val complement = (EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS - targetEvent.rewardMicros)
        .coerceAtLeast(0L)
      if (complement <= 0L) return@withTransaction 0

      val wallet = verifiedWallet(accountId)
        ?: error("Carteira ausente ao complementar recompensa de indicado.")
      val idempotencyKey = "qr-friends-evt-$accountId-${targetEvent.eventId}"
      val nextUsd = wallet.usdUnitMicros + complement

      val ledgerInserted = database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          idempotencyKey = idempotencyKey,
          title = "QR Friends • Bônus de Indicado #${targetEvent.referrerId}",
          subtitle = "Recompensa oficial de indicado (5 U\$-D)",
          unitName = CurrencyUnit.USD_UNIT.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = complement,
          balanceAfterRaw = nextUsd,
          timestampLabel = "Agora",
          ruleVersion = wallet.ruleVersion,
          createdAtEpochMs = nowMs,
        ),
      )

      if (ledgerInserted > 0L) {
        val nextDigest = cryptoVault.computeWalletIntegrityDigest(
          accountId = accountId,
          qrCoinBalance = wallet.qrCoinBalance,
          usdUnitMicros = nextUsd,
          qrXpBalance = wallet.qrXpBalance,
          pendingQrCoin = wallet.pendingQrCoin,
          ruleVersion = wallet.ruleVersion,
        )
        database.walletDao().upsert(
          wallet.copy(
            usdUnitMicros = nextUsd,
            integrityDigest = nextDigest,
            updatedAtEpochMs = nowMs,
          ),
        )
        database.referralEventDao().update(
          targetEvent.copy(
            rewardMicros = EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS,
            processedAtEpochMs = nowMs,
          ),
        )
        database.accountDao().update(
          account.copy(
            referredByReferralId = account.referredByReferralId ?: targetEvent.referrerId,
            referralQualified = true,
          ),
        )
        database.notificationDao().insert(
          LocalNotificationEntity(
            id = "not-${UUID.randomUUID().toString().take(8)}",
            accountId = accountId,
            title = "Bônus QR Friends Liberado",
            message = "+${ExactEconomyMath.formatUsdUnit(complement)} creditado(s) pela sua participação como indicado por #${targetEvent.referrerId}.",
            categoryLabel = "QR Friends",
            timeAgoLabel = "Agora",
            isUnread = true,
            createdAtEpochMs = nowMs,
          ),
        )
        1
      } else {
        0
      }
    }
  }

  /**
   * Rotação resiliente de chave ECDSA:
   * 1. Se já existir rotação pendente persistida no Room, retoma sem gerar chave concorrente.
   * 2. Gera e persiste alias/chave pública/Idempotency-Key no Room ANTES do envio HTTP.
   * 3. Preserva ambas as chaves durante respostas inconclusivas ou reinicialização do app.
   * 4. Verifica a nova chave via /v1/auth/verify e só exclui a chave antiga após confirmação remota e commit no Room.
   */
  suspend fun rotateRemoteKey(): RemoteSyncTriggerOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext RemoteSyncTriggerOutcome.Failed("Nenhuma conta autenticada.")
    syncMutex.withLock {
      val account = database.accountDao().getById(accountId)
        ?: return@withLock RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")
      if (account.remoteRegistrationStatus != RemoteRegistrationStatus.REGISTERED.name) {
        return@withLock RemoteSyncTriggerOutcome.Failed("Registre sua ID no QR Friends antes de rotacionar a chave.")
      }

      val existingPendingAlias = account.pendingRotationKeyAlias?.takeIf { it.isNotBlank() }
      if (existingPendingAlias == null) {
        val currentAlias = account.remoteKeyAlias
        if (currentAlias.isNullOrBlank() || !qrFriendsCrypto.hasKey(currentAlias)) {
          return@withLock RemoteSyncTriggerOutcome.Failed("Chave atual não encontrada no Android Keystore.")
        }

        val nowMs = nowEpochMsProvider()
        val rawAlias = "qr_friends_ecdsa_v1_${accountId}_rot_$nowMs"
        val nextAlias = if (rawAlias == currentAlias) "${rawAlias}_next" else rawAlias
        val newPubB64 = runCatching {
          qrFriendsCrypto.ensureKeyPairAndGetSec1Base64Url(nextAlias)
        }.getOrElse {
          return@withLock RemoteSyncTriggerOutcome.Failed("Falha ao gerar nova chave ECDSA no Android Keystore.")
        }
        val idempotencyKey = "rot-$accountId-$nowMs"

        database.withTransaction {
          val latest = database.accountDao().getById(accountId) ?: return@withTransaction
          database.accountDao().update(
            latest.copy(
              pendingRotationKeyAlias = nextAlias,
              pendingRotationPublicKeyBase64 = newPubB64,
              pendingRotationIdempotencyKey = idempotencyKey,
              lastReferralSyncError = null,
            ),
          )
        }
      }

      reconcilePendingKeyRotationLocked(accountId)
    }
  }

  private suspend fun reconcilePendingKeyRotationLocked(accountId: String): RemoteSyncTriggerOutcome {
    val account = database.accountDao().getById(accountId)
      ?: return RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")
    val pendingAlias = account.pendingRotationKeyAlias?.takeIf { it.isNotBlank() }
      ?: return RemoteSyncTriggerOutcome.Synced(0, 0, "Nenhuma rotação de chave pendente.")
    val oldAlias = account.remoteKeyAlias

    if (!qrFriendsCrypto.hasKey(pendingAlias)) {
      val msg = "Nova chave pendente ausente no Keystore; chave anterior preservada."
      if (!oldAlias.isNullOrBlank() && qrFriendsCrypto.hasKey(oldAlias)) {
        val oldVerify = referralGateway.verifyAuth(account.referralId, oldAlias)
        if (oldVerify is RemoteAuthVerifyOutcome.Verified) {
          database.withTransaction {
            val latest = database.accountDao().getById(accountId) ?: return@withTransaction
            database.accountDao().update(
              latest.copy(
                pendingRotationKeyAlias = null,
                pendingRotationPublicKeyBase64 = null,
                pendingRotationIdempotencyKey = null,
                lastReferralSyncError = msg,
              ),
            )
          }
          _remoteSyncPhase.value = RemoteSyncPhase.ERROR
          return RemoteSyncTriggerOutcome.Failed(msg)
        }
      }
      _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
      return RemoteSyncTriggerOutcome.Pending(msg)
    }

    val pendingPub = account.pendingRotationPublicKeyBase64
      ?: qrFriendsCrypto.getSec1Base64UrlOrNull(pendingAlias)
      ?: return RemoteSyncTriggerOutcome.Failed("Falha ao ler chave pública pendente no Keystore.")
    val idempotencyKey = account.pendingRotationIdempotencyKey ?: "rot-$accountId-${nowEpochMsProvider()}"

    _remoteSyncPhase.value = RemoteSyncPhase.SYNCING

    // Passo 1: verifica se a nova chave já está ativa no servidor (recuperação pós-timeout/crash pós-commit)
    when (val preVerify = referralGateway.verifyAuth(account.referralId, pendingAlias)) {
      is RemoteAuthVerifyOutcome.Verified -> {
        return finalizeConfirmedRotation(accountId, account.referralId, oldAlias, pendingAlias, pendingPub)
      }
      is RemoteAuthVerifyOutcome.TransientError -> {
        val msg = "Confirmação da nova chave pendente (${preVerify.message}). Ambas as chaves foram preservadas."
        persistPendingRotationError(accountId, msg)
        _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
        return RemoteSyncTriggerOutcome.Pending(msg)
      }
      is RemoteAuthVerifyOutcome.AuthRejected -> Unit // Servidor ainda não ativou a nova chave; prossegue para rotateKey
    }

    // Passo 2: envia rotateKey assinado pela chave antiga com Idempotency-Key persistida
    if (oldAlias.isNullOrBlank() || !qrFriendsCrypto.hasKey(oldAlias)) {
      val msg = "Chave anterior ausente para concluir rotação; nova chave pendente preservada."
      persistPendingRotationError(accountId, msg)
      _remoteSyncPhase.value = RemoteSyncPhase.ERROR
      return RemoteSyncTriggerOutcome.Failed(msg)
    }

    val rotateOutcome = referralGateway.rotateKey(
      referralId = account.referralId,
      currentKeyAlias = oldAlias,
      newPublicKeyBase64Url = pendingPub,
      idempotencyKey = idempotencyKey,
    )

    return when (rotateOutcome) {
      is RemoteKeyRotateOutcome.Rotated -> {
        when (val postVerify = referralGateway.verifyAuth(account.referralId, pendingAlias)) {
          is RemoteAuthVerifyOutcome.Verified -> {
            finalizeConfirmedRotation(accountId, account.referralId, oldAlias, pendingAlias, pendingPub)
          }
          is RemoteAuthVerifyOutcome.TransientError,
          is RemoteAuthVerifyOutcome.AuthRejected -> {
            val detail = when (postVerify) {
              is RemoteAuthVerifyOutcome.TransientError -> postVerify.message
              is RemoteAuthVerifyOutcome.AuthRejected -> postVerify.message
              else -> ""
            }
            val msg = "Rotação enviada, mas verificação remota da nova chave ainda inconclusiva ($detail). Ambas as chaves preservadas."
            persistPendingRotationError(accountId, msg)
            _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
            RemoteSyncTriggerOutcome.Pending(msg)
          }
        }
      }
      is RemoteKeyRotateOutcome.TransientError -> {
        // Resposta HTTP perdida/timeout: verifica se o servidor já concluiu a rotação
        when (val fallbackVerify = referralGateway.verifyAuth(account.referralId, pendingAlias)) {
          is RemoteAuthVerifyOutcome.Verified -> {
            finalizeConfirmedRotation(accountId, account.referralId, oldAlias, pendingAlias, pendingPub)
          }
          else -> {
            val msg = "Rotação pendente (${rotateOutcome.message}). Chave antiga e nova preservadas para recuperação segura."
            persistPendingRotationError(accountId, msg)
            _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
            RemoteSyncTriggerOutcome.Pending(msg)
          }
        }
      }
      is RemoteKeyRotateOutcome.AuthRejected -> {
        // Re-checa a nova chave caso outra tentativa idempotente tenha concluído no servidor
        if (referralGateway.verifyAuth(account.referralId, pendingAlias) is RemoteAuthVerifyOutcome.Verified) {
          return finalizeConfirmedRotation(accountId, account.referralId, oldAlias, pendingAlias, pendingPub)
        }
        // Apenas limpa a nova chave se a chave antiga estiver comprovadamente ativa e o servidor rejeitou explicitamente a chave pública
        if (rotateOutcome.code == "INVALID_PUBLIC_KEY" &&
          referralGateway.verifyAuth(account.referralId, oldAlias) is RemoteAuthVerifyOutcome.Verified
        ) {
          database.withTransaction {
            val latest = database.accountDao().getById(accountId) ?: return@withTransaction
            database.accountDao().update(
              latest.copy(
                pendingRotationKeyAlias = null,
                pendingRotationPublicKeyBase64 = null,
                pendingRotationIdempotencyKey = null,
                lastReferralSyncError = rotateOutcome.message,
              ),
            )
          }
          qrFriendsCrypto.deleteKey(pendingAlias)
        } else {
          persistPendingRotationError(accountId, rotateOutcome.message)
        }
        _remoteSyncPhase.value = RemoteSyncPhase.ERROR
        RemoteSyncTriggerOutcome.Failed(rotateOutcome.message)
      }
    }
  }

  private suspend fun finalizeConfirmedRotation(
    accountId: String,
    referralId: String,
    oldAlias: String?,
    newAlias: String,
    newPublicKeyBase64: String,
  ): RemoteSyncTriggerOutcome {
    val nowMs = nowEpochMsProvider()
    val committed = database.withTransaction {
      val latest = database.accountDao().getById(accountId) ?: return@withTransaction false
      database.accountDao().update(
        latest.copy(
          remoteKeyAlias = newAlias,
          remotePublicKeyBase64 = newPublicKeyBase64,
          pendingRotationKeyAlias = null,
          pendingRotationPublicKeyBase64 = null,
          pendingRotationIdempotencyKey = null,
          lastReferralSyncError = null,
        ),
      )
      database.notificationDao().insert(
        LocalNotificationEntity(
          id = "not-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          title = "Chave QR Friends Rotacionada",
          message = "Nova chave ECDSA P-256 verificada remotamente e ativada para a ID $referralId.",
          categoryLabel = "Segurança",
          timeAgoLabel = "Agora",
          isUnread = true,
          createdAtEpochMs = nowMs,
        ),
      )
      true
    }
    if (!committed) {
      _remoteSyncPhase.value = RemoteSyncPhase.ERROR
      return RemoteSyncTriggerOutcome.Failed("Não foi possível salvar a troca de chave. As duas chaves foram preservadas.")
    }
    if (!oldAlias.isNullOrBlank() && oldAlias != newAlias) {
      qrFriendsCrypto.deleteKey(oldAlias)
    }
    _remoteSyncPhase.value = RemoteSyncPhase.SYNCED
    return RemoteSyncTriggerOutcome.Synced(0, 0, "Chave criptográfica verificada e rotacionada com segurança.")
  }

  private suspend fun persistPendingRotationError(accountId: String, message: String) {
    database.withTransaction {
      val latest = database.accountDao().getById(accountId) ?: return@withTransaction
      database.accountDao().update(latest.copy(lastReferralSyncError = message))
    }
  }

  private suspend fun attemptRemoteRegistrationAndSync(accountId: String): RemoteSyncTriggerOutcome =
    syncMutex.withLock {
      var account = database.accountDao().getById(accountId)
        ?: return@withLock RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")
      if (account.remoteRegistrationStatus.isDeletionInProgress()) return@withLock RemoteSyncTriggerOutcome.Pending("Retome a exclusão integral em Segurança.")
      if (!requirePrivacyReconciliation) reconcileApprovedReferralRewardsLocked(accountId)
      account = database.accountDao().getById(accountId) ?: return@withLock RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")

      if (account.remoteRegistrationStatus == RemoteRegistrationStatus.PENDING.name) {
        _remoteSyncPhase.value = RemoteSyncPhase.SYNCING
        val keyAlias = account.remoteKeyAlias ?: qrFriendsCrypto.defaultAlias(accountId)
        val pubB64 = account.remotePublicKeyBase64
          ?: runCatching { qrFriendsCrypto.ensureKeyPairAndGetSec1Base64Url(keyAlias) }.getOrNull()
        val idempotencyKey = account.pendingRegIdempotencyKey ?: "reg-$accountId"

        if (pubB64 == null) {
          _remoteSyncPhase.value = RemoteSyncPhase.ERROR
          return@withLock RemoteSyncTriggerOutcome.Failed("Falha ao acessar chave de autenticação.")
        }

        val regRes = referralGateway.registerPlayerId(
          referralId = account.referralId,
          referredBy = account.referredByReferralId,
          keyAlias = keyAlias,
          idempotencyKey = idempotencyKey,
        )

        when (regRes) {
          is RemoteRegisterOutcome.Confirmed -> {
            if (regRes.userId != account.referralId) {
              _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
              return@withLock RemoteSyncTriggerOutcome.Pending("Confirmação de registro para outra ID recusada.")
            }
            val nowMs = nowEpochMsProvider()
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(
                latest.copy(
                  remoteRegistrationStatus = RemoteRegistrationStatus.REGISTERED.name,
                  remoteKeyAlias = keyAlias,
                  remotePublicKeyBase64 = pubB64,
                  pendingRegIdempotencyKey = null,
                  lastReferralSyncError = null,
                  referralQualified = latest.referralQualified || (regRes.referralEvent != null),
                ),
              )
              if (regRes.referralEvent != null) {
                applyReferralEventInsideTransaction(
                  accountId = accountId,
                  event = regRes.referralEvent.copy(role = "referee"),
                  nowMs = nowMs,
                )
              }
            }
            account = database.accountDao().getById(accountId) ?: account
          }

          is RemoteRegisterOutcome.ConflictAlreadyRegistered -> {
            val verify = referralGateway.verifyAuth(account.referralId, keyAlias)
            if (verify is RemoteAuthVerifyOutcome.Verified && verify.userId == account.referralId) {
              database.withTransaction {
                val latest = database.accountDao().getById(accountId) ?: return@withTransaction
                database.accountDao().update(
                  latest.copy(
                    remoteRegistrationStatus = RemoteRegistrationStatus.REGISTERED.name,
                    remoteKeyAlias = keyAlias,
                    remotePublicKeyBase64 = pubB64,
                    pendingRegIdempotencyKey = null,
                    referredByReferralId = verify.referredBy ?: latest.referredByReferralId,
                    lastReferralSyncError = null,
                  ),
                )
              }
              account = database.accountDao().getById(accountId) ?: account
            } else if (verify is RemoteAuthVerifyOutcome.TransientError || verify is RemoteAuthVerifyOutcome.Verified) {
              // Sem confirmação de titularidade não transformar falha transitória em conflito definitivo.
              _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
              return@withLock RemoteSyncTriggerOutcome.Pending("Não foi possível confirmar a titularidade da ID. A chave e a tentativa original foram preservadas.")
            } else {
              val conflictMsg = "A ID ${account.referralId} já está registrada no QR Friends e não pertence a esta chave. Seus dados foram preservados."
              database.withTransaction {
                val latest = database.accountDao().getById(accountId) ?: return@withTransaction
                database.accountDao().update(
                  latest.copy(
                    remoteRegistrationStatus = RemoteRegistrationStatus.CONFLICT_LEGACY.name,
                    pendingRegIdempotencyKey = null,
                    lastReferralSyncError = conflictMsg,
                  ),
                )
              }
              _remoteSyncPhase.value = RemoteSyncPhase.ERROR
              return@withLock RemoteSyncTriggerOutcome.Failed(conflictMsg)
            }
          }

          is RemoteRegisterOutcome.ReferrerNotFound -> {
            val errMsg = "Indicador #${account.referredByReferralId} não encontrado no QR Friends."
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(latest.copy(lastReferralSyncError = errMsg))
            }
            _remoteSyncPhase.value = RemoteSyncPhase.ERROR
            return@withLock RemoteSyncTriggerOutcome.Failed(errMsg)
          }

          is RemoteRegisterOutcome.Rejected -> {
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(latest.copy(lastReferralSyncError = regRes.message))
            }
            _remoteSyncPhase.value = RemoteSyncPhase.ERROR
            return@withLock RemoteSyncTriggerOutcome.Failed(regRes.message)
          }

          is RemoteRegisterOutcome.TransientError -> {
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(
                latest.copy(
                  remoteRegistrationStatus = RemoteRegistrationStatus.PENDING.name,
                  remoteKeyAlias = keyAlias,
                  remotePublicKeyBase64 = pubB64,
                  pendingRegIdempotencyKey = idempotencyKey,
                  lastReferralSyncError = regRes.message,
                ),
              )
            }
            _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
            return@withLock RemoteSyncTriggerOutcome.Pending(regRes.message)
          }
        }
      }

      if (account.remoteRegistrationStatus != RemoteRegistrationStatus.REGISTERED.name) {
        _remoteSyncPhase.value = RemoteSyncPhase.IDLE
        return@withLock RemoteSyncTriggerOutcome.Pending("Registro remoto pendente.")
      }

      // Recuperação automática de rotação pendente após queda/reinicialização
      if (!account.pendingRotationKeyAlias.isNullOrBlank()) {
        val rotOutcome = reconcilePendingKeyRotationLocked(accountId)
        account = database.accountDao().getById(accountId) ?: account
        if (!account.pendingRotationKeyAlias.isNullOrBlank()) {
          return@withLock rotOutcome
        }
      }

      val keyAlias = account.remoteKeyAlias
      if (keyAlias.isNullOrBlank() || !qrFriendsCrypto.hasKey(keyAlias)) {
        val msg = "Chave ECDSA do aparelho ausente no Android Keystore."
        database.withTransaction {
          val latest = database.accountDao().getById(accountId) ?: return@withTransaction
          database.accountDao().update(
            latest.copy(
              remoteRegistrationStatus = RemoteRegistrationStatus.KEY_LOST.name,
              lastReferralSyncError = msg,
            ),
          )
        }
        _remoteSyncPhase.value = RemoteSyncPhase.ERROR
        return@withLock RemoteSyncTriggerOutcome.Failed(msg)
      }

      _remoteSyncPhase.value = RemoteSyncPhase.SYNCING
      if (requirePrivacyReconciliation) {
        val known = database.referralEventDao().listByAccount(accountId)
          .filter { it.referrerId.isNotBlank() && it.refereeId.isNotBlank() }
          .map { it.eventId }.distinct()
        // Independent batches, no assumption that a creation cursor detects later redactions.
        for (ids in known.chunked(50)) {
          when (val privacy = referralGateway.checkReferralPrivacy(account.referralId, keyAlias, ids)) {
            is com.example.domain.referrals.RemotePrivacyOutcome.Confirmed -> database.withTransaction {
              privacy.events.forEach { applyPrivacyEventInsideTransaction(accountId, it, nowEpochMsProvider()) }
            }
            is com.example.domain.referrals.RemotePrivacyOutcome.Unavailable -> {
              database.withTransaction {
                val latest = database.accountDao().getById(accountId) ?: return@withTransaction
                database.accountDao().update(latest.copy(lastReferralSyncError = privacy.message))
              }
              _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
              return@withLock RemoteSyncTriggerOutcome.Pending(privacy.message)
            }
          }
        }
        reconcileApprovedReferralRewardsLocked(accountId)
        account = database.accountDao().getById(accountId) ?: return@withLock RemoteSyncTriggerOutcome.Failed("Conta não encontrada.")
      }
      var currentSince: String? = account.lastReferralSyncCursor
      var totalNewEvents = 0
      var totalNewRewards = 0
      var totalRewardedMicros = 0L
      var totalInconsistentSkipped = 0
      var pageCounter = 0
      var stalledCursorMessage: String? = null
      var hasPendingPages = false

      while (true) {
        if (pageCounter >= MAX_SYNC_PAGES) {
          hasPendingPages = true
          break
        }
        pageCounter++
        val pageRes = referralGateway.syncReferralsPage(
          referralId = account.referralId,
          keyAlias = keyAlias,
          since = currentSince,
          limit = 100,
        )

        when (pageRes) {
          is RemoteSyncOutcome.Success -> {
            val nowMs = nowEpochMsProvider()
            var newInPage = 0
            var rewardedInPage = 0
            var microsInPage = 0L
            var skippedInPage = 0

            val nextCursor = pageRes.cursor
            val isStalledCursor = pageRes.hasMore && (nextCursor.isNullOrBlank() || nextCursor == currentSince)

            database.withTransaction {
              pageRes.privacyEvents.forEach { applyPrivacyEventInsideTransaction(accountId, it, nowMs) }
              pageRes.events.forEach { ev ->
                val result = applyReferralEventInsideTransaction(accountId, ev, nowMs)
                if (result.inserted) newInPage++
                if (result.rewarded) {
                  rewardedInPage++
                  microsInPage += result.rewardedMicros
                }
                if (result.skippedInconsistent) skippedInPage++
              }
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              val errorNote = if (isStalledCursor) {
                "Paginação bloqueada: cursor '$nextCursor' não avançou com has_more=true (empate de timestamp sem desempate na API)."
              } else if (skippedInPage > 0) {
                "Alguns eventos remotos inconsistentes foram ignorados por proteção de integridade."
              } else {
                null
              }
              database.accountDao().update(
                latest.copy(
                  lastReferralSyncCursor = if (!isStalledCursor && !nextCursor.isNullOrBlank()) nextCursor else latest.lastReferralSyncCursor,
                  lastReferralSyncEpochMs = nowMs,
                  lastReferralSyncError = errorNote,
                ),
              )
            }

            totalNewEvents += newInPage
            totalNewRewards += rewardedInPage
            totalRewardedMicros += microsInPage
            totalInconsistentSkipped += skippedInPage

            if (!pageRes.hasMore) {
              break
            }
            if (isStalledCursor) {
              stalledCursorMessage =
                "Paginação bloqueada na página $pageCounter: cursor '$nextCursor' não avançou com has_more=true. " +
                "A API /v1/referrals/sync pagina apenas por 'since' sem cursor composto."
              break
            }
            currentSince = nextCursor
          }

          is RemoteSyncOutcome.AuthError -> {
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(latest.copy(lastReferralSyncError = pageRes.message))
            }
            _remoteSyncPhase.value = RemoteSyncPhase.ERROR
            return@withLock RemoteSyncTriggerOutcome.Failed(pageRes.message)
          }

          is RemoteSyncOutcome.TransientError -> {
            database.withTransaction {
              val latest = database.accountDao().getById(accountId) ?: return@withTransaction
              database.accountDao().update(latest.copy(lastReferralSyncError = pageRes.message))
            }
            _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
            return@withLock RemoteSyncTriggerOutcome.Pending(
              "Sincronização interrompida (${pageRes.message}). Os eventos já salvos foram preservados para retomada segura.",
            )
          }
        }
      }

      if (stalledCursorMessage != null) {
        _remoteSyncPhase.value = RemoteSyncPhase.ERROR
        return@withLock RemoteSyncTriggerOutcome.Failed(stalledCursorMessage)
      }

      if (hasPendingPages) {
        val pendingMsg = "Sincronização parcial: limite de $MAX_SYNC_PAGES páginas atingido com páginas pendentes no servidor."
        database.withTransaction {
          val latest = database.accountDao().getById(accountId) ?: return@withTransaction
          database.accountDao().update(latest.copy(lastReferralSyncError = pendingMsg))
        }
        _remoteSyncPhase.value = RemoteSyncPhase.PENDING_RETRY
        return@withLock RemoteSyncTriggerOutcome.Pending(pendingMsg)
      }

      _remoteSyncPhase.value = RemoteSyncPhase.SYNCED
      val summary = when {
        totalNewRewards > 0 ->
          "$totalNewRewards nova(s) recompensa(s) de indicação confirmada(s)! +${ExactEconomyMath.formatUsdUnit(totalRewardedMicros)} creditado(s)."
        totalInconsistentSkipped > 0 ->
          "Sincronização concluída ($totalInconsistentSkipped evento(s) inconsistente(s) bloqueado(s))."
        totalNewEvents > 0 ->
          "Sincronização QR Friends concluída ($totalNewEvents evento(s) atualizado(s))."
        else ->
          "QR Friends sincronizado e atualizado."
      }
      RemoteSyncTriggerOutcome.Synced(totalNewEvents, totalNewRewards, summary)
    }

  /** Called only inside a Room transaction, from an authenticated, validated server response. */
  private suspend fun applyPrivacyEventInsideTransaction(
    accountId: String, event: com.example.domain.referrals.ReferralPrivacyEvent, nowMs: Long,
  ) {
    val account = database.accountDao().getById(accountId) ?: return
    require(event.eventId.isNotBlank() && event.createdAt.isNotBlank() && event.role in setOf("referrer", "referee"))
    val previous = database.referralEventDao().getByAccountAndEvent(accountId, event.eventId)
    if (previous != null) {
      require(previous.role == event.role && previous.remoteCreatedAt == event.createdAt &&
        (if (event.role == "referrer") previous.referrerId else previous.refereeId) == account.referralId)
      val peer = if (event.role == "referrer") previous.refereeId else previous.referrerId
      if (ReferralIdValidator.isValid(peer)) {
        val marker = Regex("#" + Regex.escape(peer) + "(?![0-9])")
        fun redact(value: String) = marker.replace(value, "jogador excluído")
        if (event.role == "referrer") {
          database.referralDao().listByOwner(accountId).filter { it.guestReferralId == peer }.forEach { guest ->
            database.referralDao().update(guest.copy(guestReferralId = "", guestAccountId = "anonymous-" + event.eventId, guestDisplayName = "Jogador excluído"))
          }
        } else if (account.referredByReferralId == peer) {
          database.accountDao().update(account.copy(referredByReferralId = null))
        }
        database.ledgerDao().listByAccount(accountId).filter {
          it.idempotencyKey == "qr-friends-evt-$accountId-${event.eventId}" ||
            it.idempotencyKey.startsWith("ref-qual-") || it.idempotencyKey.startsWith("ref-referee-") ||
            it.title.startsWith("QR Friends")
        }.forEach { entry ->
          val title = redact(entry.title); val subtitle = redact(entry.subtitle)
          if (title != entry.title || subtitle != entry.subtitle) database.ledgerDao().update(entry.copy(title = title, subtitle = subtitle))
        }
        database.notificationDao().listByAccount(accountId).filter { it.categoryLabel == "QR Friends" }.forEach { notice ->
          val title = redact(notice.title); val message = redact(notice.message)
          if (title != notice.title || message != notice.message) database.notificationDao().update(notice.copy(title = title, message = message))
        }
        database.referralEventDao().update(previous.copy(
          referrerId = if (event.role == "referrer") account.referralId else "",
          refereeId = if (event.role == "referee") account.referralId else "",
        ))
      }
    } else {
      // No new reward for a redacted event that has never been credited. Keep the event ID
      // as a durable deduplication marker without storing the peer identity.
      database.referralEventDao().insertIgnore(LocalReferralEventEntity(
        rowId = "$accountId:${event.eventId}", accountId = accountId, eventId = event.eventId,
        eventType = "referral.created", role = event.role,
        referrerId = if (event.role == "referrer") account.referralId else "",
        refereeId = if (event.role == "referee") account.referralId else "",
        remoteCreatedAt = event.createdAt, rewardMicros = 0L, processedAtEpochMs = nowMs,
      ))
    }
  }

  private data class EventApplyResult(
    val inserted: Boolean,
    val rewarded: Boolean,
    val rewardedMicros: Long = 0L,
    val skippedInconsistent: Boolean = false,
  )

  private suspend fun applyReferralEventInsideTransaction(
    accountId: String,
    event: PublicReferralEventEntry,
    nowMs: Long,
  ): EventApplyResult {
    val account = database.accountDao().getById(accountId) ?: return EventApplyResult(false, false)

    // Validação estrita de integridade e pertencimento à conta autenticada (ANOTAÇÃO 006)
    if (event.eventId.isBlank() ||
      event.type != "referral.created" ||
      event.createdAt.isBlank() ||
      !ReferralIdValidator.isValid(event.referrerId) ||
      !ReferralIdValidator.isValid(event.refereeId) ||
      event.referrerId == event.refereeId
    ) {
      return EventApplyResult(inserted = false, rewarded = false, skippedInconsistent = true)
    }

    val effectiveRole = when (event.role?.lowercase(Locale.US)) {
      "referrer" -> "referrer"
      "referee" -> "referee"
      else -> return EventApplyResult(inserted = false, rewarded = false, skippedInconsistent = true)
    }

    val belongsToAccount = when (effectiveRole) {
      "referrer" -> event.referrerId == account.referralId
      "referee" -> event.refereeId == account.referralId &&
        (account.referredByReferralId.isNullOrBlank() || account.referredByReferralId == event.referrerId)
      else -> false
    }
    if (!belongsToAccount) {
      return EventApplyResult(inserted = false, rewarded = false, skippedInconsistent = true)
    }

    // Re-verificação idempotente (inclui eventual complemento de indicado que recebeu 0 na v0.9.2)
    val existingEvent = database.referralEventDao().getByAccountAndEvent(accountId, event.eventId)
    if (existingEvent != null) {
      // An already-redacted event can never be re-identified or recredited by a replay.
      if (existingEvent.referrerId.isBlank() || existingEvent.refereeId.isBlank()) return EventApplyResult(false, false)
      if (effectiveRole == "referee" && existingEvent.rewardMicros < EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS) {
        val otherRefereePaid = database.referralEventDao().listByAccount(accountId).any {
          it.eventId != existingEvent.eventId &&
            it.role == "referee" &&
            it.rewardMicros >= EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
        } || database.ledgerDao().countByIdempotencyKey("ref-referee-$accountId") > 0

        if (!otherRefereePaid) {
          val complement = (EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS - existingEvent.rewardMicros)
            .coerceAtLeast(0L)
          if (complement > 0L) {
            val wallet = verifiedWallet(accountId)
              ?: error("Carteira ausente para complemento de indicado.")
            val idempotencyKey = "qr-friends-evt-$accountId-${event.eventId}"
            val nextUsd = wallet.usdUnitMicros + complement
            val ledgerInserted = database.ledgerDao().insertIgnore(
              LocalLedgerEntity(
                id = "ldg-${UUID.randomUUID().toString().take(8)}",
                accountId = accountId,
                idempotencyKey = idempotencyKey,
                title = "QR Friends • Bônus de Indicado #${event.referrerId}",
                subtitle = "Complemento aprovado (5 U\$-D)",
                unitName = CurrencyUnit.USD_UNIT.name,
                directionName = LedgerDirection.CREDIT.name,
                amountRaw = complement,
                balanceAfterRaw = nextUsd,
                timestampLabel = "Agora",
                ruleVersion = wallet.ruleVersion,
                createdAtEpochMs = nowMs,
              ),
            )
            if (ledgerInserted > 0L) {
              val nextDigest = cryptoVault.computeWalletIntegrityDigest(
                accountId = accountId,
                qrCoinBalance = wallet.qrCoinBalance,
                usdUnitMicros = nextUsd,
                qrXpBalance = wallet.qrXpBalance,
                pendingQrCoin = wallet.pendingQrCoin,
                ruleVersion = wallet.ruleVersion,
              )
              database.walletDao().upsert(
                wallet.copy(
                  usdUnitMicros = nextUsd,
                  integrityDigest = nextDigest,
                  updatedAtEpochMs = nowMs,
                ),
              )
              database.referralEventDao().update(
                existingEvent.copy(
                  rewardMicros = EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS,
                  processedAtEpochMs = nowMs,
                ),
              )
              database.notificationDao().insert(
                LocalNotificationEntity(
                  id = "not-${UUID.randomUUID().toString().take(8)}",
                  accountId = accountId,
                  title = "Bônus QR Friends Liberado",
                  message = "+${ExactEconomyMath.formatUsdUnit(complement)} creditado(s) pela indicação recebida de #${event.referrerId}.",
                  categoryLabel = "QR Friends",
                  timeAgoLabel = "Agora",
                  isUnread = true,
                  createdAtEpochMs = nowMs,
                ),
              )
              return EventApplyResult(inserted = false, rewarded = true, rewardedMicros = complement)
            }
          }
        }
      }
      return EventApplyResult(inserted = false, rewarded = false)
    }

    val wallet = verifiedWallet(accountId)
      ?: error("Carteira ausente ao processar evento QR Friends.")
    val idempotencyKey = "qr-friends-evt-$accountId-${event.eventId}"

    if (effectiveRole == "referrer") {
      val existingGuest = database.referralDao().findByOwnerAndGuestReferralId(accountId, event.refereeId)
      val legacyLedgerPaid = database.ledgerDao().listByAccount(accountId)
        .filter {
          it.unitName == CurrencyUnit.USD_UNIT.name &&
            it.directionName == LedgerDirection.CREDIT.name &&
            (
              (it.idempotencyKey.startsWith("ref-qual-") &&
                (it.title.contains("#${event.refereeId}") || it.subtitle.contains("#${event.refereeId}"))) ||
                (existingGuest != null && it.idempotencyKey == existingGuest.eventIdempotencyKey)
              )
        }
        .sumOf { it.amountRaw }

      val guestPaid = if (existingGuest != null && existingGuest.statusName == ReferralStatus.QUALIFIED.name) {
        existingGuest.rewardMicros
      } else {
        0L
      }
      val alreadyPaidMicros = maxOf(guestPaid, legacyLedgerPaid)
      val rewardToCredit = (EconomyRulesConfig.REFERRAL_REFERRER_REWARD_USD_MICROS - alreadyPaidMicros)
        .coerceAtLeast(0L)

      var creditedNow = false
      if (rewardToCredit > 0L) {
        val nextUsd = wallet.usdUnitMicros + rewardToCredit
        val ledgerInserted = database.ledgerDao().insertIgnore(
          LocalLedgerEntity(
            id = "ldg-${UUID.randomUUID().toString().take(8)}",
            accountId = accountId,
            idempotencyKey = idempotencyKey,
            title = "QR Friends • Indicação #${event.refereeId}",
            subtitle = "Evento confirmado na API QR Friends",
            unitName = CurrencyUnit.USD_UNIT.name,
            directionName = LedgerDirection.CREDIT.name,
            amountRaw = rewardToCredit,
            balanceAfterRaw = nextUsd,
            timestampLabel = "Agora",
            ruleVersion = wallet.ruleVersion,
            createdAtEpochMs = nowMs,
          ),
        )
        if (ledgerInserted > 0L) {
          val nextDigest = cryptoVault.computeWalletIntegrityDigest(
            accountId = accountId,
            qrCoinBalance = wallet.qrCoinBalance,
            usdUnitMicros = nextUsd,
            qrXpBalance = wallet.qrXpBalance,
            pendingQrCoin = wallet.pendingQrCoin,
            ruleVersion = wallet.ruleVersion,
          )
          database.walletDao().upsert(
            wallet.copy(
              usdUnitMicros = nextUsd,
              integrityDigest = nextDigest,
              updatedAtEpochMs = nowMs,
            ),
          )
          creditedNow = true
        }
      }

      val finalGuestRewardMicros = maxOf(alreadyPaidMicros + (if (creditedNow) rewardToCredit else 0L), EconomyRulesConfig.REFERRAL_REFERRER_REWARD_USD_MICROS)
      if (existingGuest != null) {
        database.referralDao().update(
          existingGuest.copy(
            statusName = ReferralStatus.QUALIFIED.name,
            syncStatusName = "SYNCED_REMOTE",
            rewardMicros = maxOf(existingGuest.rewardMicros, finalGuestRewardMicros),
            joinedLabel = if (existingGuest.joinedLabel.contains("Confirmado em")) existingGuest.joinedLabel else "Confirmado em ${formatShortDate(nowMs)}",
          ),
        )
      } else {
        database.referralDao().insertIgnore(
          LocalReferralEntity(
            id = "ref-${UUID.randomUUID().toString().take(8)}",
            ownerAccountId = accountId,
            guestAccountId = "remote-${event.refereeId}",
            guestReferralId = event.refereeId,
            guestDisplayName = "Jogador",
            statusName = ReferralStatus.QUALIFIED.name,
            syncStatusName = "SYNCED_REMOTE",
            rewardMicros = finalGuestRewardMicros,
            joinedLabel = "Confirmado em ${formatShortDate(nowMs)}",
            eventIdempotencyKey = idempotencyKey,
            createdAtEpochMs = nowMs,
          ),
        )
      }

      val qualifiedCount = database.referralDao().listByOwner(accountId)
        .count { it.statusName == ReferralStatus.QUALIFIED.name }
      updateReferralAchievement(accountId, qualifiedCount)

      if (creditedNow) {
        database.notificationDao().insert(
          LocalNotificationEntity(
            id = "not-${UUID.randomUUID().toString().take(8)}",
            accountId = accountId,
            title = "Indicação Confirmada • #${event.refereeId}",
            message = "+${ExactEconomyMath.formatUsdUnit(rewardToCredit)} creditado(s) via sincronização QR Friends.",
            categoryLabel = "QR Friends",
            timeAgoLabel = "Agora",
            isUnread = true,
            createdAtEpochMs = nowMs,
          ),
        )
      }

      // Somente marca o evento como processado após crédito/ledger/carteira concluírem com sucesso
      database.referralEventDao().insertIgnore(
        LocalReferralEventEntity(
          rowId = "$accountId:${event.eventId}",
          accountId = accountId,
          eventId = event.eventId,
          eventType = event.type,
          role = effectiveRole,
          referrerId = event.referrerId,
          refereeId = event.refereeId,
          remoteCreatedAt = event.createdAt,
          rewardMicros = if (creditedNow) rewardToCredit else alreadyPaidMicros,
          processedAtEpochMs = nowMs,
        ),
      )

      return EventApplyResult(
        inserted = true,
        rewarded = creditedNow,
        rewardedMicros = if (creditedNow) rewardToCredit else 0L,
      )
    } else {
      // effectiveRole == "referee"
      val alreadyPaidAsReferee = database.referralEventDao().listByAccount(accountId).any {
        it.role == "referee" && it.rewardMicros >= EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
      } || database.ledgerDao().countByIdempotencyKey("ref-referee-$accountId") > 0

      val rewardToCredit = if (alreadyPaidAsReferee) 0L else EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
      var creditedNow = false

      if (rewardToCredit > 0L) {
        val nextUsd = wallet.usdUnitMicros + rewardToCredit
        val ledgerInserted = database.ledgerDao().insertIgnore(
          LocalLedgerEntity(
            id = "ldg-${UUID.randomUUID().toString().take(8)}",
            accountId = accountId,
            idempotencyKey = idempotencyKey,
            title = "QR Friends • Bônus de Indicado #${event.referrerId}",
            subtitle = "Indicação confirmada no registro QR Friends",
            unitName = CurrencyUnit.USD_UNIT.name,
            directionName = LedgerDirection.CREDIT.name,
            amountRaw = rewardToCredit,
            balanceAfterRaw = nextUsd,
            timestampLabel = "Agora",
            ruleVersion = wallet.ruleVersion,
            createdAtEpochMs = nowMs,
          ),
        )
        if (ledgerInserted > 0L) {
          val nextDigest = cryptoVault.computeWalletIntegrityDigest(
            accountId = accountId,
            qrCoinBalance = wallet.qrCoinBalance,
            usdUnitMicros = nextUsd,
            qrXpBalance = wallet.qrXpBalance,
            pendingQrCoin = wallet.pendingQrCoin,
            ruleVersion = wallet.ruleVersion,
          )
          database.walletDao().upsert(
            wallet.copy(
              usdUnitMicros = nextUsd,
              integrityDigest = nextDigest,
              updatedAtEpochMs = nowMs,
            ),
          )
          creditedNow = true
        }
      }

      database.accountDao().update(
        account.copy(
          referredByReferralId = account.referredByReferralId ?: event.referrerId,
          referralQualified = true,
        ),
      )

      database.notificationDao().insert(
        LocalNotificationEntity(
          id = "not-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          title = "Vínculo QR Friends Confirmado",
          message = if (creditedNow) {
            "+${ExactEconomyMath.formatUsdUnit(rewardToCredit)} creditado(s) pela sua participação como indicado por #${event.referrerId}."
          } else {
            "Sua participação como indicado por #${event.referrerId} foi confirmada no registro global."
          },
          categoryLabel = "QR Friends",
          timeAgoLabel = "Agora",
          isUnread = true,
          createdAtEpochMs = nowMs,
        ),
      )

      // Somente marca o evento como processado após crédito/ledger/carteira concluírem com sucesso
      database.referralEventDao().insertIgnore(
        LocalReferralEventEntity(
          rowId = "$accountId:${event.eventId}",
          accountId = accountId,
          eventId = event.eventId,
          eventType = event.type,
          role = effectiveRole,
          referrerId = event.referrerId,
          refereeId = event.refereeId,
          remoteCreatedAt = event.createdAt,
          rewardMicros = if (creditedNow) rewardToCredit else 0L,
          processedAtEpochMs = nowMs,
        ),
      )

      return EventApplyResult(
        inserted = true,
        rewarded = creditedNow,
        rewardedMicros = if (creditedNow) rewardToCredit else 0L,
      )
    }
  }

  suspend fun markAllNotificationsRead() = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext
    database.notificationDao().markAllRead(accountId)
  }

  suspend fun exportEncryptedBackup(passphrase: String): BackupOperationOutcome = withContext(Dispatchers.IO) {
    if (!allowBackupTransfer) return@withContext BackupOperationOutcome.Failure("Transferência de backups bloqueada nesta build de homologação isolada.")
    val accountId = activeAccountId.value
      ?: return@withContext BackupOperationOutcome.Failure("Nenhuma conta ativa para exportar.")
    if (passphrase.length < EconomyRulesConfig.MIN_PASSWORD_LENGTH) {
      return@withContext BackupOperationOutcome.Failure(
        "Escolha uma senha de backup com pelo menos ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres.",
      )
    }
    if (requirePrivacyReconciliation) {
      // Never package known peer identities before a fresh, authenticated reconciliation.
      val status = database.accountDao().getById(accountId)?.remoteRegistrationStatus
      if (status == RemoteRegistrationStatus.REGISTERED.name && syncReferrals(force = true) !is RemoteSyncTriggerOutcome.Synced) {
        return@withContext BackupOperationOutcome.Failure("Não foi possível confirmar a privacidade do histórico. Sincronize com o QR Friends antes de exportar.")
      }
      if (status != RemoteRegistrationStatus.REGISTERED.name) {
        return@withContext BackupOperationOutcome.Failure("Confirme sua identidade no QR Friends antes de exportar o backup.")
      }
    }
    val snapshot = syncMutex.withLock {
      runCatching { database.withTransaction { buildBackupSnapshot(accountId) } }.getOrNull()
    } ?: return@withContext BackupOperationOutcome.Failure("Falha ao ler dados ou rotação pendente. Sincronize antes de exportar.")
    if (qrFriendsCrypto.supportsPortableKeys && snapshot.account.wasRemotelyRegistered &&
      snapshot.account.portableEcdsaKey == null &&
      snapshot.account.remoteKeyAlias?.let { qrFriendsCrypto.hasKey(it) } == true) {
      return@withContext BackupOperationOutcome.Failure("Chave antiga não exportável. No QR Friends, rotacione a chave e exporte novamente.")
    }
    if (snapshot.account.portableEcdsaKey != null && passphrase.length < 12) {
      return@withContext BackupOperationOutcome.Failure("Use pelo menos 12 caracteres na senha do backup integral.")
    }

    val json = backupSnapshotAdapter.toJson(snapshot)
    val encryptedEnvelope = runCatching { cryptoVault.encryptBackupJson(json, passphrase, nowEpochMsProvider()) }
      .getOrElse { return@withContext BackupOperationOutcome.Failure("Não foi possível criptografar o backup dentro dos limites de segurança.") }
    BackupOperationOutcome.ExportReady(
      encryptedEnvelopeJson = encryptedEnvelope,
      summary = "Backup criptografado AES-256-GCM pronto (${snapshot.receipts.size} notas, ${snapshot.ledger.size} lançamentos).",
    )
  }

  suspend fun importEncryptedBackup(envelopeJson: String, passphrase: String): BackupOperationOutcome =
    withContext(Dispatchers.IO) {
      if (!allowBackupTransfer) return@withContext BackupOperationOutcome.Failure("Não importe backups reais na build de homologação.")
      val decrypted = when (val res = cryptoVault.decryptBackupJson(envelopeJson, passphrase)) {
        is BackupDecryptResult.Success -> res.plaintextJson
        is BackupDecryptResult.Failure -> return@withContext BackupOperationOutcome.Failure(res.reason)
      }
      val snapshot = runCatching { backupSnapshotAdapter.fromJson(decrypted) }.getOrNull()
        ?: return@withContext BackupOperationOutcome.Failure("Conteúdo do backup corrompido ou incompatível.")

      if (snapshot.wallet.qrCoinBalance < 0L || snapshot.wallet.usdUnitMicros < 0L || snapshot.wallet.qrXpBalance < 0L) {
        return@withContext BackupOperationOutcome.Failure("Backup rejeitado: saldos negativos detectados.")
      }
      if (ReferralIdValidator.validate(snapshot.account.referralId) is ReferralIdValidationResult.Invalid) {
        return@withContext BackupOperationOutcome.Failure("Backup rejeitado: ID de indicação inválida.")
      }

      val acctDto = snapshot.account
      if (snapshot.schemaVersion !in 1..2) return@withContext BackupOperationOutcome.Failure("Versão de backup incompatível.")
      if (acctDto.portableEcdsaKey != null && passphrase.length < 12) {
        return@withContext BackupOperationOutcome.Failure("Backup de identidade portátil exige senha de pelo menos 12 caracteres.")
      }
      if (!snapshot.hasConsistentEconomy() ||
        snapshot.receipts.any { it.accessKey.length != 44 || cryptoVault.sha256Hex(it.accessKey) != it.accessKeyHash } ||
        !acctDto.accountId.matches(Regex("[A-Za-z0-9-]{1,80}")) ||
        acctDto.passwordIterations !in LocalCryptoVault.LEGACY_PBKDF2_ITERATIONS..LocalCryptoVault.PBKDF2_ITERATIONS) {
        return@withContext BackupOperationOutcome.Failure("Backup rejeitado: dados econômicos ou identidade inconsistentes.")
      }
      val expectedAlias = acctDto.remoteKeyAlias ?: qrFriendsCrypto.defaultAlias(acctDto.accountId)
      val aliasBase = qrFriendsCrypto.defaultAlias(acctDto.accountId)
      if (expectedAlias != aliasBase &&
        !expectedAlias.matches(Regex(Regex.escape(aliasBase) + "(?:_rot_[0-9]+(?:_next)?|_g[0-9]+)"))) {
        return@withContext BackupOperationOutcome.Failure("Backup rejeitado: alias de chave não pertence à conta.")
      }
      val nowMs = nowEpochMsProvider()

      val restored = syncMutex.withLock {
        var createdAlias: String? = null
        try {
          database.withTransaction {
        // Evita colisão de username ou referralId com outra conta distinta
        val sameUsername = database.accountDao().getByUsername(acctDto.username)
        if (sameUsername != null && sameUsername.accountId != acctDto.accountId) {
          return@withTransaction false
        }
        val sameRef = database.accountDao().getByReferralId(acctDto.referralId)
        if (sameRef != null && sameRef.accountId != acctDto.accountId) {
          return@withTransaction false
        }

        val existingAccount = database.accountDao().getById(acctDto.accountId)
        if (existingAccount?.pendingRotationKeyAlias != null || existingAccount?.remoteRegistrationStatus?.isDeletionInProgress() == true) return@withTransaction false
        if (existingAccount != null && (existingAccount.username != acctDto.username ||
          existingAccount.referralId != acctDto.referralId ||
          (existingAccount.remotePublicKeyBase64 != null && existingAccount.remotePublicKeyBase64 != acctDto.remotePublicKeyBase64))) return@withTransaction false
        if (acctDto.portableEcdsaKey != null && acctDto.remotePublicKeyBase64 == null) return@withTransaction false
        clearAccountTables(acctDto.accountId)
        val localPubOnDevice = if (acctDto.portableEcdsaKey != null) acctDto.remotePublicKeyBase64
          else qrFriendsCrypto.getSec1Base64UrlOrNull(expectedAlias)
        val restoredRemoteStatus: String
        val restoredKeyAlias: String?
        val restoredSyncError: String?

        if (acctDto.wasRemotelyRegistered) {
          if (localPubOnDevice != null && localPubOnDevice == acctDto.remotePublicKeyBase64) {
            restoredRemoteStatus = RemoteRegistrationStatus.REGISTERED.name
            restoredKeyAlias = expectedAlias
            restoredSyncError = null
          } else {
            restoredRemoteStatus = RemoteRegistrationStatus.KEY_LOST.name
            restoredKeyAlias = null
            restoredSyncError = "Backup sem a chave necessária para acessar o QR Friends."
          }
        } else {
          restoredRemoteStatus = RemoteRegistrationStatus.NOT_REGISTERED.name
          restoredKeyAlias = null
          restoredSyncError = null
        }

        val restoredAccount = LocalAccountEntity(
            accountId = acctDto.accountId,
            username = acctDto.username,
            displayName = acctDto.displayName,
            handle = acctDto.handle,
            referralId = acctDto.referralId,
            referredByReferralId = acctDto.referredByReferralId,
            referralQualified = acctDto.referralQualified,
            passwordSaltBase64 = acctDto.passwordSaltBase64,
            passwordHashBase64 = acctDto.passwordHashBase64,
            passwordIterations = acctDto.passwordIterations,
            memberSinceLabel = acctDto.memberSinceLabel,
            dailyStreakDays = acctDto.dailyStreakDays,
            lastCheckInDayKey = acctDto.lastCheckInDayKey,
            receiptsValidatedCount = acctDto.receiptsValidatedCount,
            activeThemeId = acctDto.activeThemeId,
            activeFrameName = acctDto.activeFrameName,
            activeEmblemName = acctDto.activeEmblemName,
            activeEffectName = acctDto.activeEffectName,
            advancedAnalyticsUnlocked = acctDto.advancedAnalyticsUnlocked,
            createdAtEpochMs = acctDto.createdAtEpochMs,
            remoteRegistrationStatus = restoredRemoteStatus,
            remoteKeyAlias = restoredKeyAlias,
            remotePublicKeyBase64 = acctDto.remotePublicKeyBase64,
            lastReferralSyncError = restoredSyncError,
          )
        if (existingAccount == null) database.accountDao().insert(restoredAccount)
        else database.accountDao().update(restoredAccount)

        val freshDigest = cryptoVault.computeWalletIntegrityDigest(
          accountId = acctDto.accountId,
          qrCoinBalance = snapshot.wallet.qrCoinBalance,
          usdUnitMicros = snapshot.wallet.usdUnitMicros,
          qrXpBalance = snapshot.wallet.qrXpBalance,
          pendingQrCoin = snapshot.wallet.pendingQrCoin,
          ruleVersion = snapshot.wallet.ruleVersion,
        )
        database.walletDao().upsert(
          LocalWalletEntity(
            accountId = acctDto.accountId,
            qrCoinBalance = snapshot.wallet.qrCoinBalance,
            usdUnitMicros = snapshot.wallet.usdUnitMicros,
            qrXpBalance = snapshot.wallet.qrXpBalance,
            pendingQrCoin = snapshot.wallet.pendingQrCoin,
            ruleVersion = snapshot.wallet.ruleVersion,
            integrityDigest = freshDigest,
            updatedAtEpochMs = nowMs,
          ),
        )

        database.receiptDao().insertAll(
          snapshot.receipts.map { r ->
            LocalReceiptEntity(
              id = r.id,
              accountId = acctDto.accountId,
              accessKey = protectFiscalKey(r.accessKey),
              accessKeyHash = r.accessKeyHash,
              merchantName = r.merchantName,
              merchantCategory = r.merchantCategory,
              uf = r.uf,
              purchaseAmountCents = r.purchaseAmountCents,
              issuedAtLabel = r.issuedAtLabel,
              qrCoinAwarded = r.qrCoinAwarded,
              statusName = r.statusName,
              rejectionReason = r.rejectionReason,
              createdAtEpochMs = r.createdAtEpochMs,
            )
          },
        )
        database.ledgerDao().insertAll(
          snapshot.ledger.map { l ->
            LocalLedgerEntity(
              id = l.id,
              accountId = acctDto.accountId,
              idempotencyKey = l.idempotencyKey,
              title = l.title,
              subtitle = l.subtitle,
              unitName = l.unitName,
              directionName = l.directionName,
              amountRaw = l.amountRaw,
              balanceAfterRaw = l.balanceAfterRaw,
              timestampLabel = l.timestampLabel,
              ruleVersion = l.ruleVersion,
              createdAtEpochMs = l.createdAtEpochMs,
            )
          },
        )
        database.conversionDao().insertAll(
          snapshot.conversions.map { c ->
            LocalConversionEntity(
              id = c.id,
              accountId = acctDto.accountId,
              idempotencyKey = c.idempotencyKey,
              qrCoinSpent = c.qrCoinSpent,
              usdMicrosReceived = c.usdMicrosReceived,
              rateLabel = c.rateLabel,
              timestampLabel = c.timestampLabel,
              createdAtEpochMs = c.createdAtEpochMs,
            )
          },
        )

        val missionMap = snapshot.missions.associateBy { it.missionId }
        database.missionDao().upsertAll(
          EconomyRulesConfig.initialMissions.map { tpl ->
            val saved = missionMap[tpl.id]
            LocalMissionEntity(
              rowId = "${acctDto.accountId}:${tpl.id}",
              accountId = acctDto.accountId,
              missionId = tpl.id,
              title = tpl.title,
              description = tpl.description,
              categoryName = tpl.category.name,
              progressCurrent = saved?.progressCurrent ?: tpl.progressCurrent,
              progressTarget = tpl.progressTarget,
              rewardXp = tpl.rewardXp,
              isClaimed = saved?.isClaimed ?: tpl.isClaimed,
            )
          },
        )

        val achMap = snapshot.achievements.associateBy { it.achievementId }
        database.achievementDao().upsertAll(
          EconomyRulesConfig.initialAchievements.map { tpl ->
            val saved = achMap[tpl.id]
            LocalAchievementEntity(
              rowId = "${acctDto.accountId}:${tpl.id}",
              accountId = acctDto.accountId,
              achievementId = tpl.id,
              title = tpl.title,
              description = tpl.description,
              categoryName = tpl.category.name,
              stateName = saved?.stateName ?: tpl.state.name,
              rewardXp = tpl.rewardXp,
              progressPercent = saved?.progressPercent ?: tpl.progressPercent,
            )
          },
        )

        database.storeInventoryDao().upsertAll(
          snapshot.storeInventory.map { s ->
            LocalStoreInventoryEntity(
              rowId = "${acctDto.accountId}:${s.productId}",
              accountId = acctDto.accountId,
              productId = s.productId,
              isUnlocked = s.isUnlocked,
              isEquipped = s.isEquipped,
              paidUsdMicros = s.paidUsdMicros,
              acquiredAtEpochMs = s.acquiredAtEpochMs,
            )
          },
        )

        database.adRewardDao().insertAll(
          snapshot.adRewards.map { a ->
            LocalAdRewardEntity(
              id = a.id,
              accountId = acctDto.accountId,
              adNetworkTxId = a.adNetworkTxId,
              formatName = a.formatName,
              rewardXp = a.rewardXp,
              dayKey = a.dayKey,
              createdAtEpochMs = a.createdAtEpochMs,
            )
          },
        )

        database.referralDao().insertAll(
          snapshot.referrals.map { g ->
            LocalReferralEntity(
              id = g.id,
              ownerAccountId = acctDto.accountId,
              guestAccountId = g.guestAccountId,
              guestReferralId = g.guestReferralId,
              guestDisplayName = g.guestDisplayName,
              statusName = g.statusName,
              syncStatusName = g.syncStatusName,
              rewardMicros = g.rewardMicros,
              joinedLabel = g.joinedLabel,
              eventIdempotencyKey = g.eventIdempotencyKey,
              createdAtEpochMs = g.createdAtEpochMs,
            )
          },
        )

        snapshot.referralEvents.forEach { e ->
          database.referralEventDao().insertIgnore(LocalReferralEventEntity(
            rowId = "${acctDto.accountId}:${e.eventId}", accountId = acctDto.accountId,
            eventId = e.eventId, eventType = e.eventType, role = e.role,
            referrerId = e.referrerId, refereeId = e.refereeId, remoteCreatedAt = e.remoteCreatedAt,
            rewardMicros = e.rewardMicros, processedAtEpochMs = e.processedAtEpochMs,
          ))
        }
        database.notificationDao().insert(
          LocalNotificationEntity(
            id = "not-${UUID.randomUUID().toString().take(8)}",
            accountId = acctDto.accountId,
            title = "Backup Restaurado com Sucesso",
            message = "Conta @${acctDto.username} (ID ${acctDto.referralId}) restaurada a partir do arquivo criptografado.",
            categoryLabel = "Backup",
            timeAgoLabel = "Agora",
            isUnread = true,
            createdAtEpochMs = nowMs,
          ),
        )
        // Install portable key only after every SQL operation has succeeded. If commit fails,
        // remove only a key newly introduced by this import; never remove an existing alias.
        if (acctDto.portableEcdsaKey != null) {
          val existed = qrFriendsCrypto.hasKey(expectedAlias) || qrFriendsCrypto.getSec1Base64UrlOrNull(expectedAlias) != null
          check(qrFriendsCrypto.restorePortableKey(expectedAlias, acctDto.portableEcdsaKey, requireNotNull(acctDto.remotePublicKeyBase64)))
          if (!existed) createdAlias = expectedAlias
        }
        // A backup can predate revocations or privacy changes. Authenticate the restored key and
        // reconcile its event IDs before committing replacement data. Failure rolls back Room.
        if (requirePrivacyReconciliation && restoredRemoteStatus == RemoteRegistrationStatus.REGISTERED.name) {
          val verified = referralGateway.verifyAuth(acctDto.referralId, expectedAlias)
          check(verified is RemoteAuthVerifyOutcome.Verified && verified.userId == acctDto.referralId)
          val known = database.referralEventDao().listByAccount(acctDto.accountId)
            .filter { it.referrerId.isNotBlank() && it.refereeId.isNotBlank() }.map { it.eventId }.distinct()
          for (ids in known.chunked(50)) {
            val privacy = referralGateway.checkReferralPrivacy(acctDto.referralId, expectedAlias, ids)
            check(privacy is com.example.domain.referrals.RemotePrivacyOutcome.Confirmed)
            privacy.events.forEach { applyPrivacyEventInsideTransaction(acctDto.accountId, it, nowMs) }
          }
        }
        true
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          createdAlias?.let { qrFriendsCrypto.deleteKey(it) }
          throw e
        } catch (_: Exception) {
          createdAlias?.let { qrFriendsCrypto.deleteKey(it) }
          false
        }
      }
      if (!restored) return@withContext BackupOperationOutcome.Failure("Backup rejeitado: conflito de dados, identidade, chave ou integridade. Dados existentes preservados.")

      activeAccountId.value = acctDto.accountId
      BackupOperationOutcome.Imported(
        accountId = acctDto.accountId,
        username = acctDto.username,
        message = "Backup restaurado! Conta @${acctDto.username} ativa com ${snapshot.receipts.size} notas e saldos preservados.",
      )
    }

  /** A remote confirmation is mandatory, including after timeout/restart.
   * The existing Room status column persists the deletion phase without a schema change.
   */
  suspend fun deleteActiveAccountCompletely(): AccountDeletionOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext AccountDeletionOutcome.NotCompleted("Nenhuma conta autenticada.")
    syncMutex.withLock {
      if (activeAccountId.value != accountId) return@withLock AccountDeletionOutcome.NotCompleted("Conta ativa alterada.")
      val account = database.accountDao().getById(accountId) ?: return@withLock AccountDeletionOutcome.NotCompleted("Conta não encontrada.")
      if (account.remoteRegistrationStatus != RemoteRegistrationStatus.DELETION_CONFIRMED.name) {
        if (!account.pendingRotationKeyAlias.isNullOrBlank()) return@withLock AccountDeletionOutcome.NotCompleted("Conclua a rotação pendente antes de excluir a conta.")
        val alias = account.remoteKeyAlias?.takeIf { it.isNotBlank() }
          ?: return@withLock AccountDeletionOutcome.NotCompleted("Identidade remota indisponível. Solicite a exclusão pelo canal de suporte; seus dados foram preservados.")
        val publicKey = qrFriendsCrypto.getSec1Base64UrlOrNull(alias)
        if (publicKey == null || publicKey != account.remotePublicKeyBase64) return@withLock AccountDeletionOutcome.NotCompleted("Chave vigente indisponível. Preserve seus dados e utilize o canal de suporte.")
        val health = referralGateway.checkHealth().getOrNull()
        if (health == null || health.status != "ok" || health.apiVersion !in setOf("1.3.2", "1.3.3") || health.schemaVersion != 2 || !health.githubReachable || health.storageDurableObject != "true") {
          return@withLock AccountDeletionOutcome.NotCompleted("Exclusão remota indisponível neste momento. Nenhum dado foi apagado.")
        }
        val marked = database.withTransaction {
          val current = database.accountDao().getById(accountId) ?: return@withTransaction false
          if (activeAccountId.value != accountId || current.referralId != account.referralId || current.remoteKeyAlias != alias || current.remotePublicKeyBase64 != publicKey || !current.pendingRotationKeyAlias.isNullOrBlank()) return@withTransaction false
          database.accountDao().update(current.copy(remoteRegistrationStatus = RemoteRegistrationStatus.DELETION_PENDING.name))
          true
        }
        if (!marked) return@withLock AccountDeletionOutcome.NotCompleted("Identidade alterada; retente a exclusão.")
        when (val remote = referralGateway.deletePlayer(account.referralId, alias, "del-$accountId")) {
          is RemoteDeleteOutcome.NotConfirmed -> return@withLock AccountDeletionOutcome.NotCompleted("${remote.message} Os dados e a chave foram preservados.")
          is RemoteDeleteOutcome.Confirmed -> if (remote.userId != account.referralId) return@withLock AccountDeletionOutcome.NotCompleted("Confirmação de outra ID recusada.")
        }
        database.withTransaction {
          val current = database.accountDao().getById(accountId) ?: error("Conta desapareceu durante exclusão.")
          database.accountDao().update(current.copy(remoteRegistrationStatus = RemoteRegistrationStatus.DELETION_CONFIRMED.name))
        }
      }
      // Only after durable remote confirmation. Retry local cleanup if process dies here.
      val aliases = listOfNotNull(account.remoteKeyAlias, account.pendingRotationKeyAlias, qrFriendsCrypto.defaultAlias(accountId))
        .filter { it.isNotBlank() }.distinct()
      for (alias in aliases) {
        qrFriendsCrypto.deleteKey(alias)
        if (qrFriendsCrypto.hasKey(alias)) return@withLock AccountDeletionOutcome.NotCompleted("Exclusão remota confirmada; retome a remoção da chave do aparelho.")
      }
      profilePhotos?.delete(accountId)
      database.withTransaction {
        clearAccountTables(accountId)
        database.accountDao().deleteById(accountId)
      }
      if (activeAccountId.value == accountId) {
        activeAccountId.value = null
        _lastXpEvent.value = null
        _remoteSyncPhase.value = RemoteSyncPhase.IDLE
      }
      AccountDeletionOutcome.Completed("Exclusão remota confirmada e dados desta conta removidos deste dispositivo. Backups externos não são apagados automaticamente.")
    }
  }

  suspend fun deleteActiveAccountLocally(): Boolean = withContext(Dispatchers.IO) {
    // Only the explicitly isolated legacy test fixtures may exercise local-only deletion.
    if (requireConfirmedRegistration) return@withContext false
    val accountId = activeAccountId.value ?: return@withContext false
    syncMutex.withLock {
      if (activeAccountId.value != accountId) return@withLock false
      val account = database.accountDao().getById(accountId) ?: return@withLock false
      profilePhotos?.delete(accountId)
      database.withTransaction {
        clearAccountTables(accountId)
        database.accountDao().deleteById(accountId)
      }
      listOfNotNull(account.remoteKeyAlias, account.pendingRotationKeyAlias, qrFriendsCrypto.defaultAlias(accountId))
        .filter { it.isNotBlank() }.distinct().forEach { qrFriendsCrypto.deleteKey(it) }
      if (activeAccountId.value == accountId) {
        activeAccountId.value = null
        _lastXpEvent.value = null
        _remoteSyncPhase.value = RemoteSyncPhase.IDLE
      }
      true
    }
  }

  private suspend fun clearAccountTables(accountId: String) {
    database.walletDao().deleteByAccount(accountId)
    database.receiptDao().deleteByAccount(accountId)
    database.ledgerDao().deleteByAccount(accountId)
    database.conversionDao().deleteByAccount(accountId)
    database.missionDao().deleteByAccount(accountId)
    database.achievementDao().deleteByAccount(accountId)
    database.storeInventoryDao().deleteByAccount(accountId)
    database.adRewardDao().deleteByAccount(accountId)
    database.referralDao().deleteByOwner(accountId)
    database.referralEventDao().deleteByAccount(accountId)
    database.notificationDao().deleteByAccount(accountId)
  }

  private suspend fun buildBackupSnapshot(accountId: String): LocalBackupSnapshot {
    val acct = database.accountDao().getById(accountId) ?: error("Conta não encontrada")
    val wal = verifiedWallet(accountId) ?: error("Carteira não encontrada ou integridade inválida")
    check(acct.pendingRotationKeyAlias.isNullOrBlank() && !acct.remoteRegistrationStatus.isDeletionInProgress())
    return LocalBackupSnapshot(
      schemaVersion = 2,
      exportedAtEpochMs = nowEpochMsProvider(),
      account = BackupAccountDto(
        accountId = acct.accountId,
        username = acct.username,
        displayName = acct.displayName,
        handle = acct.handle,
        referralId = acct.referralId,
        referredByReferralId = acct.referredByReferralId,
        referralQualified = acct.referralQualified,
        passwordSaltBase64 = acct.passwordSaltBase64,
        passwordHashBase64 = acct.passwordHashBase64,
        passwordIterations = acct.passwordIterations,
        memberSinceLabel = acct.memberSinceLabel,
        dailyStreakDays = acct.dailyStreakDays,
        lastCheckInDayKey = acct.lastCheckInDayKey,
        receiptsValidatedCount = acct.receiptsValidatedCount,
        activeThemeId = acct.activeThemeId,
        activeFrameName = acct.activeFrameName,
        activeEmblemName = acct.activeEmblemName,
        activeEffectName = acct.activeEffectName,
        advancedAnalyticsUnlocked = acct.advancedAnalyticsUnlocked,
        createdAtEpochMs = acct.createdAtEpochMs,
        wasRemotelyRegistered = acct.remoteRegistrationStatus in setOf(RemoteRegistrationStatus.REGISTERED.name, RemoteRegistrationStatus.KEY_LOST.name),
        remotePublicKeyBase64 = acct.remotePublicKeyBase64,
        remoteKeyAlias = acct.remoteKeyAlias,
        portableEcdsaKey = acct.remoteKeyAlias?.let { qrFriendsCrypto.exportPortableKey(it) },
      ),
      wallet = BackupWalletDto(
        qrCoinBalance = wal.qrCoinBalance,
        usdUnitMicros = wal.usdUnitMicros,
        qrXpBalance = wal.qrXpBalance,
        pendingQrCoin = wal.pendingQrCoin,
        ruleVersion = wal.ruleVersion,
        updatedAtEpochMs = wal.updatedAtEpochMs,
      ),
      receipts = database.receiptDao().listByAccount(accountId).map {
        BackupReceiptDto(
          id = it.id,
          accessKey = requireNotNull(revealFiscalKey(it.accessKey, it.accessKeyHash)) { "Chave fiscal indisponível." },
          accessKeyHash = it.accessKeyHash,
          merchantName = it.merchantName,
          merchantCategory = it.merchantCategory,
          uf = it.uf,
          purchaseAmountCents = it.purchaseAmountCents,
          issuedAtLabel = it.issuedAtLabel,
          qrCoinAwarded = it.qrCoinAwarded,
          statusName = it.statusName,
          rejectionReason = it.rejectionReason,
          createdAtEpochMs = it.createdAtEpochMs,
        )
      },
      ledger = database.ledgerDao().listByAccount(accountId).map {
        BackupLedgerDto(
          id = it.id,
          idempotencyKey = it.idempotencyKey,
          title = it.title,
          subtitle = it.subtitle,
          unitName = it.unitName,
          directionName = it.directionName,
          amountRaw = it.amountRaw,
          balanceAfterRaw = it.balanceAfterRaw,
          timestampLabel = it.timestampLabel,
          ruleVersion = it.ruleVersion,
          createdAtEpochMs = it.createdAtEpochMs,
        )
      },
      conversions = database.conversionDao().listByAccount(accountId).map {
        BackupConversionDto(
          id = it.id,
          idempotencyKey = it.idempotencyKey,
          qrCoinSpent = it.qrCoinSpent,
          usdMicrosReceived = it.usdMicrosReceived,
          rateLabel = it.rateLabel,
          timestampLabel = it.timestampLabel,
          createdAtEpochMs = it.createdAtEpochMs,
        )
      },
      missions = database.missionDao().listByAccount(accountId).map {
        BackupMissionDto(missionId = it.missionId, progressCurrent = it.progressCurrent, isClaimed = it.isClaimed)
      },
      achievements = database.achievementDao().listByAccount(accountId).map {
        BackupAchievementDto(achievementId = it.achievementId, stateName = it.stateName, progressPercent = it.progressPercent)
      },
      storeInventory = database.storeInventoryDao().listByAccount(accountId).map {
        BackupStoreItemDto(
          productId = it.productId,
          isUnlocked = it.isUnlocked,
          isEquipped = it.isEquipped,
          paidUsdMicros = it.paidUsdMicros,
          acquiredAtEpochMs = it.acquiredAtEpochMs,
        )
      },
      adRewards = database.adRewardDao().listByAccount(accountId).map {
        BackupAdRewardDto(
          id = it.id,
          adNetworkTxId = it.adNetworkTxId,
          formatName = it.formatName,
          rewardXp = it.rewardXp,
          dayKey = it.dayKey,
          createdAtEpochMs = it.createdAtEpochMs,
        )
      },
      referralEvents = database.referralEventDao().listByAccount(accountId).map {
        BackupReferralEventDto(it.eventId, it.eventType, it.role, it.referrerId, it.refereeId, it.remoteCreatedAt, it.rewardMicros, it.processedAtEpochMs)
      },
      referrals = database.referralDao().listByOwner(accountId).map {
        BackupReferralDto(
          id = it.id,
          guestAccountId = it.guestAccountId,
          guestReferralId = it.guestReferralId,
          guestDisplayName = it.guestDisplayName,
          statusName = it.statusName,
          syncStatusName = it.syncStatusName,
          rewardMicros = it.rewardMicros,
          joinedLabel = it.joinedLabel,
          eventIdempotencyKey = it.eventIdempotencyKey,
          createdAtEpochMs = it.createdAtEpochMs,
        )
      },
    )
  }

  private suspend fun seedInitialMissionsAndAchievements(accountId: String) {
    database.missionDao().upsertAll(
      EconomyRulesConfig.initialMissions.map { tpl ->
        LocalMissionEntity(
          rowId = "$accountId:${tpl.id}",
          accountId = accountId,
          missionId = tpl.id,
          title = tpl.title,
          description = tpl.description,
          categoryName = tpl.category.name,
          progressCurrent = tpl.progressCurrent,
          progressTarget = tpl.progressTarget,
          rewardXp = tpl.rewardXp,
          isClaimed = tpl.isClaimed,
        )
      },
    )
    database.achievementDao().upsertAll(
      EconomyRulesConfig.initialAchievements.map { tpl ->
        LocalAchievementEntity(
          rowId = "$accountId:${tpl.id}",
          accountId = accountId,
          achievementId = tpl.id,
          title = tpl.title,
          description = tpl.description,
          categoryName = tpl.category.name,
          stateName = tpl.state.name,
          rewardXp = tpl.rewardXp,
          progressPercent = tpl.progressPercent,
        )
      },
    )
  }

  private suspend fun updateMissionsProgressForScan(accountId: String, totalReceipts: Int) {
    setMissionProgressAtMostTarget(accountId, "mis-1", totalReceipts)
    setMissionProgressAtMostTarget(accountId, "mis-2", totalReceipts)
    setMissionProgressAtMostTarget(accountId, "mis-4", totalReceipts)
  }

  private suspend fun setMissionProgressAtMostTarget(accountId: String, missionId: String, newValue: Int) {
    val mission = database.missionDao().getMission(accountId, missionId) ?: return
    val clamped = newValue.coerceIn(mission.progressCurrent, mission.progressTarget)
    if (clamped != mission.progressCurrent) {
      database.missionDao().upsert(mission.copy(progressCurrent = clamped))
    }
  }

  private suspend fun incrementMissionProgress(accountId: String, missionId: String, delta: Int) {
    val mission = database.missionDao().getMission(accountId, missionId) ?: return
    val next = (mission.progressCurrent + delta).coerceAtMost(mission.progressTarget)
    if (next != mission.progressCurrent) {
      database.missionDao().upsert(mission.copy(progressCurrent = next))
    }
  }

  private suspend fun updateAchievementStates(
    accountId: String,
    receiptsCount: Int,
    qrCoinBalance: Long,
    xpBalance: Long,
    streakDays: Int,
  ) {
    if (receiptsCount >= 1) {
      markAchievementCompleted(accountId, "ach-1")
    }
    if (streakDays >= 7) {
      markAchievementCompleted(accountId, "ach-2")
    } else if (streakDays > 0) {
      updateAchievementProgress(accountId, "ach-2", ((streakDays * 100) / 7).coerceIn(1, 99), AchievementState.AVAILABLE)
    }
    if (qrCoinBalance >= 1_000_000L) {
      markAchievementCompleted(accountId, "ach-3")
    } else if (qrCoinBalance > 0L) {
      val pct = ((qrCoinBalance * 100L) / 1_000_000L).toInt().coerceIn(1, 99)
      updateAchievementProgress(accountId, "ach-3", pct, AchievementState.AVAILABLE)
    }
    val level = EconomyRulesConfig.computeLevel(xpBalance).level
    if (level >= 5) {
      markAchievementCompleted(accountId, "ach-5")
    } else {
      updateAchievementProgress(accountId, "ach-5", ((xpBalance * 100L) / 7_000L).toInt().coerceIn(0, 99), AchievementState.AVAILABLE)
    }
    if (level >= 10) {
      markAchievementCompleted(accountId, "ach-9")
    } else {
      updateAchievementProgress(accountId, "ach-9", ((xpBalance * 100L) / 80_000L).toInt().coerceIn(0, 99), AchievementState.LOCKED)
    }
  }

  private suspend fun updateReferralAchievement(accountId: String, qualifiedCount: Int) {
    if (qualifiedCount >= 3) {
      markAchievementCompleted(accountId, "ach-7")
    } else if (qualifiedCount > 0) {
      updateAchievementProgress(accountId, "ach-7", ((qualifiedCount * 100) / 3).coerceIn(1, 99), AchievementState.AVAILABLE)
    }
  }

  private suspend fun markAchievementCompleted(accountId: String, achievementId: String) {
    updateAchievementProgress(accountId, achievementId, 100, AchievementState.COMPLETED)
  }

  private suspend fun updateAchievementProgress(
    accountId: String,
    achievementId: String,
    percent: Int,
    state: AchievementState,
  ) {
    val list = database.achievementDao().listByAccount(accountId)
    val item = list.find { it.achievementId == achievementId } ?: return
    if (item.stateName == AchievementState.COMPLETED.name) return
    database.achievementDao().upsertAll(
      listOf(item.copy(stateName = state.name, progressPercent = percent.coerceIn(0, 100))),
    )
  }

  private fun normalizeUsername(raw: String): String = raw.trim().lowercase(Locale.US).removePrefix("@")

  private fun currentDayKey(epochMs: Long = nowEpochMsProvider()): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))
  }

  private fun formatNowLabel(epochMs: Long): String {
    return SimpleDateFormat("dd MMM • HH:mm", Locale("pt", "BR")).format(Date(epochMs))
  }

  private fun formatShortDate(epochMs: Long): String {
    return SimpleDateFormat("dd MMM", Locale("pt", "BR")).format(Date(epochMs))
  }

  private data class CoreBundle(
    val account: LocalAccountEntity?,
    val wallet: LocalWalletEntity?,
    val receipts: List<LocalReceiptEntity>,
    val ledger: List<LocalLedgerEntity>,
    val conversions: List<LocalConversionEntity>,
  )

  private data class GamificationBundle(
    val missions: List<LocalMissionEntity>,
    val achievements: List<LocalAchievementEntity>,
    val inventory: List<LocalStoreInventoryEntity>,
    val referrals: List<LocalReferralEntity>,
    val notifications: List<LocalNotificationEntity>,
  )

  private companion object {
    const val MIN_SYNC_THROTTLE_MS = 10_000L
    const val MAX_SYNC_PAGES = 50
  }
}
