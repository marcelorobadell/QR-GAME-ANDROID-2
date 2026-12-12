package com.example.data.local

import androidx.room.withTransaction
import com.example.data.security.BackupDecryptResult
import com.example.data.security.LocalCryptoVault
import com.example.domain.ads.AdFormat
import com.example.domain.config.EconomyRulesConfig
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
import com.example.domain.referrals.PendingApprovalReferralGateway
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.example.domain.referrals.ReferralRegistryGateway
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class FiscalScanOutcome {
  data class Accepted(val receipt: FiscalReceipt, val parsed: ParsedFiscalKey) : FiscalScanOutcome()
  data class Duplicate(val reason: String) : FiscalScanOutcome()
  data class Invalid(val reason: String) : FiscalScanOutcome()
}

sealed class ReferralLinkOutcome {
  data class Accepted(val normalizedId: String, val externalStatusNote: String) : ReferralLinkOutcome()
  data class Rejected(val reason: String) : ReferralLinkOutcome()
}

sealed class AuthActionOutcome {
  data class Success(val accountId: String, val referralId: String, val message: String) : AuthActionOutcome()
  data class Failure(val reason: String) : AuthActionOutcome()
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

data class LocalEcosystemState(
  val isAuthenticated: Boolean = false,
  val integrityVerified: Boolean = true,
  val profile: UserProfile = emptyProfile(),
  val wallet: WalletSnapshot = emptyWallet(),
  val dailyCheckInDone: Boolean = false,
  val appliedReferralCode: String? = null,
  val referralQualified: Boolean = false,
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
      displayName = "Visitante Local",
      handle = "@local",
      memberSince = "Conta Local",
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
  private val referralGateway: ReferralRegistryGateway = PendingApprovalReferralGateway(),
  private val externalFiscalGateway: ExternalFiscalLookupGateway = LocalOnlyFiscalLookupGateway(),
  private val moshi: Moshi = Moshi.Builder().build(),
  private val nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
  scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
  private val activeAccountId = MutableStateFlow<String?>(null)
  private val _lastXpEvent = MutableStateFlow<QrXpMicrointeractionEvent?>(null)
  val lastXpEvent: StateFlow<QrXpMicrointeractionEvent?> = _lastXpEvent.asStateFlow()

  private val secureRandom = SecureRandom()
  private val backupSnapshotAdapter = moshi.adapter(LocalBackupSnapshot::class.java)

  val state: StateFlow<LocalEcosystemState> = activeAccountId
    .flatMapLatest { accountId ->
      if (accountId.isNullOrBlank()) {
        flowOf(LocalEcosystemState(isAuthenticated = false))
      } else {
        observeAccountState(accountId)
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

    return combine(coreFlow, gamificationFlow) { core, gam ->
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
      val tier = EconomyRulesConfig.computeLevel(wal.qrXpBalance)
      val todayKey = currentDayKey()
      val invByProd = gam.inventory.associateBy { it.productId }

      LocalEcosystemState(
        isAuthenticated = true,
        integrityVerified = integrityOk,
        profile = UserProfile(
          accountId = acct.accountId,
          username = acct.username,
          displayName = acct.displayName,
          handle = acct.handle,
          memberSince = acct.memberSinceLabel,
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
        receipts = core.receipts.map { r ->
          FiscalReceipt(
            id = r.id,
            accessKey = r.accessKey,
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
              description = m.description,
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
          val syncTag = if (g.syncStatusName == "PENDING_EXTERNAL_REGISTRY") " • Pendente reg. externo" else " • Local"
          ReferralGuest(
            id = g.id,
            displayName = "${g.guestDisplayName} (#${g.guestReferralId})",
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
    repeat(32) {
      val candidate = "%06d".format(Locale.US, secureRandom.nextInt(1_000_000))
      if (database.accountDao().getByReferralId(candidate) == null) {
        return@withContext candidate
      }
    }
    "%08d".format(Locale.US, secureRandom.nextInt(100_000_000))
  }

  suspend fun registerAccount(
    rawUsername: String,
    rawDisplayName: String,
    password: String,
    desiredReferralIdRaw: String? = null,
    referredByIdRaw: String? = null,
  ): AuthActionOutcome = withContext(Dispatchers.IO) {
    val username = normalizeUsername(rawUsername)
    val displayName = rawDisplayName.trim()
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
        "A senha local deve ter pelo menos ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres.",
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
      return@withContext AuthActionOutcome.Failure("Esta ID numérica ($chosenReferralId) já está ocupada neste dispositivo.")
    }

    val nowMs = nowEpochMsProvider()
    val accountId = UUID.randomUUID().toString()
    val hashed = cryptoVault.hashPassword(password)
    val memberSince = "Local • ${SimpleDateFormat("MMM yyyy", Locale("pt", "BR")).format(Date(nowMs))}"
    val handle = "@$username"

    val outcome = database.withTransaction {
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

      if (normalizedReferrerId != null) {
        val localReferrer = database.accountDao().getByReferralId(normalizedReferrerId)
        if (localReferrer != null && localReferrer.accountId != accountId) {
          database.referralDao().insertIgnore(
            LocalReferralEntity(
              id = "ref-${UUID.randomUUID().toString().take(8)}",
              ownerAccountId = localReferrer.accountId,
              guestAccountId = accountId,
              guestReferralId = chosenReferralId,
              guestDisplayName = displayName,
              statusName = ReferralStatus.PENDING.name,
              syncStatusName = "LOCAL_ONLY",
              rewardMicros = 0L,
              joinedLabel = "Aguardando 1ª NFC-e válida",
              eventIdempotencyKey = "ref-link-${localReferrer.accountId}-$accountId",
              createdAtEpochMs = nowMs,
            ),
          )
        }
      }

      database.notificationDao().insert(
        LocalNotificationEntity(
          id = "not-${UUID.randomUUID().toString().take(8)}",
          accountId = accountId,
          title = "Conta Local Criada • ID $chosenReferralId",
          message = "Sua carteira local está ativa. Faça backups criptografados periódicos para proteger seus dados em caso de perda ou desinstalação.",
          categoryLabel = "Segurança",
          timeAgoLabel = "Agora",
          isUnread = true,
          createdAtEpochMs = nowMs,
        ),
      )

      AuthActionOutcome.Success(
        accountId = accountId,
        referralId = chosenReferralId,
        message = "Conta local criada! Sua ID exclusiva é $chosenReferralId.",
      )
    }

    if (outcome is AuthActionOutcome.Success) {
      activeAccountId.value = accountId
    }
    return@withContext outcome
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
      cryptoVault.verifyPassword(
        password = password,
        expectedSaltBase64 = account.passwordSaltBase64,
        expectedHashBase64 = account.passwordHashBase64,
        iterations = account.passwordIterations,
      )
    }

  suspend fun getAccountSummary(accountId: String): LocalAccountEntity? = withContext(Dispatchers.IO) {
    database.accountDao().getById(accountId)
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

  suspend fun submitFiscalScan(
    rawPayloadOrKey: String,
    merchantNameOverride: String? = null,
    purchaseCentsOverride: Long? = null,
  ): FiscalScanOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext FiscalScanOutcome.Invalid("Autentique sua conta local antes de registrar notas fiscais.")
    val parsedResult = NfeQrParser.parse(rawPayloadOrKey)
    if (parsedResult is FiscalParseResult.Invalid) {
      return@withContext FiscalScanOutcome.Invalid(parsedResult.reason)
    }
    val parsed = (parsedResult as FiscalParseResult.Valid).data

    // Contrato futuro de consulta fiscal externa (nesta etapa retorna NotConfiguredLocalOnly)
    externalFiscalGateway.verifyReceiptOnline(parsed.accessKey, parsed.ufSigla)

    val nowMs = nowEpochMsProvider()
    var leveledUpTier: UserLevelTier? = null

    val outcome = database.withTransaction {
      if (database.receiptDao().countByAccessKeyHash(accountId, parsed.accessKeyHash) > 0) {
        return@withTransaction FiscalScanOutcome.Duplicate(
          "Chave fiscal já registrada nesta conta (${parsed.ufSigla} • nº ${parsed.documentNumber}). Duplicidade local bloqueada.",
        )
      }

      val account = database.accountDao().getById(accountId)
        ?: return@withTransaction FiscalScanOutcome.Invalid("Conta local não encontrada.")
      val wallet = database.walletDao().getWallet(accountId)
        ?: return@withTransaction FiscalScanOutcome.Invalid("Carteira local não encontrada.")

      val effectiveCents = parsed.extractedAmountCents
        ?: purchaseCentsOverride?.takeIf { it > 0L }
        ?: 19_850L
      val effectiveMerchant = merchantNameOverride?.trim()?.takeIf { it.isNotBlank() }
        ?: "Estabelecimento ${parsed.model.label} (${parsed.ufSigla})"
      val rewardQrCoin = ExactEconomyMath.calculateDemoCashbackQrCoins(
        purchaseAmountCents = effectiveCents,
        cashbackBps = EconomyRulesConfig.PROVISIONAL_CASHBACK_BPS,
      )
      val xpGain = EconomyRulesConfig.FISCAL_SCAN_XP_REWARD

      val receiptEntity = LocalReceiptEntity(
        id = "rcp-${UUID.randomUUID().toString().take(8)}",
        accountId = accountId,
        accessKey = parsed.accessKey,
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
      database.receiptDao().insert(receiptEntity)

      val oldLevel = EconomyRulesConfig.computeLevel(wallet.qrXpBalance)
      val newQrCoin = wallet.qrCoinBalance + rewardQrCoin
      val newXp = wallet.qrXpBalance + xpGain
      val newLevel = EconomyRulesConfig.computeLevel(newXp)
      if (newLevel.level > oldLevel.level) leveledUpTier = newLevel

      val updatedReceiptCount = account.receiptsValidatedCount + 1
      val shouldQualifyReferral = !account.referredByReferralId.isNullOrBlank() && !account.referralQualified

      database.accountDao().update(
        account.copy(
          receiptsValidatedCount = updatedReceiptCount,
          referralQualified = account.referralQualified || shouldQualifyReferral,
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

      // Qualificação automática de indicação na 1ª NFC-e válida
      if (shouldQualifyReferral) {
        qualifyReferralLocallyIfPossible(account, nowMs)
      }

      val domainReceipt = FiscalReceipt(
        id = receiptEntity.id,
        accessKey = receiptEntity.accessKey,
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

  private suspend fun qualifyReferralLocallyIfPossible(guestAccount: LocalAccountEntity, nowMs: Long) {
    val referrerCode = guestAccount.referredByReferralId ?: return
    val referrerAccount = database.accountDao().getByReferralId(referrerCode)
    val rewardMicros = EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS

    if (referrerAccount != null && referrerAccount.accountId != guestAccount.accountId) {
      val ownerId = referrerAccount.accountId
      val refWallet = database.walletDao().getWallet(ownerId) ?: return
      val existingRef = database.referralDao().findByGuestAccountId(guestAccount.accountId)
      val idempotencyKey = "ref-qual-$ownerId-${guestAccount.accountId}"

      val ledgerInserted = database.ledgerDao().insertIgnore(
        LocalLedgerEntity(
          id = "ldg-${UUID.randomUUID().toString().take(8)}",
          accountId = ownerId,
          idempotencyKey = idempotencyKey,
          title = "Indicação Qualificada • ${guestAccount.displayName}",
          subtitle = "ID ${guestAccount.referralId} • 1ª NFC-e válida",
          unitName = CurrencyUnit.USD_UNIT.name,
          directionName = LedgerDirection.CREDIT.name,
          amountRaw = rewardMicros,
          balanceAfterRaw = refWallet.usdUnitMicros + rewardMicros,
          timestampLabel = "Agora",
          ruleVersion = EconomyRulesConfig.RULE_VERSION,
          createdAtEpochMs = nowMs,
        ),
      )

      if (ledgerInserted > 0L) {
        val nextUsd = refWallet.usdUnitMicros + rewardMicros
        val nextDigest = cryptoVault.computeWalletIntegrityDigest(
          accountId = ownerId,
          qrCoinBalance = refWallet.qrCoinBalance,
          usdUnitMicros = nextUsd,
          qrXpBalance = refWallet.qrXpBalance,
          pendingQrCoin = refWallet.pendingQrCoin,
          ruleVersion = refWallet.ruleVersion,
        )
        database.walletDao().upsert(
          refWallet.copy(
            usdUnitMicros = nextUsd,
            integrityDigest = nextDigest,
            updatedAtEpochMs = nowMs,
          ),
        )
        if (existingRef != null) {
          database.referralDao().update(
            existingRef.copy(
              statusName = ReferralStatus.QUALIFIED.name,
              syncStatusName = "LOCAL_ONLY",
              rewardMicros = rewardMicros,
              joinedLabel = "Qualificada em ${formatShortDate(nowMs)}",
            ),
          )
        } else {
          database.referralDao().insertIgnore(
            LocalReferralEntity(
              id = "ref-${UUID.randomUUID().toString().take(8)}",
              ownerAccountId = ownerId,
              guestAccountId = guestAccount.accountId,
              guestReferralId = guestAccount.referralId,
              guestDisplayName = guestAccount.displayName,
              statusName = ReferralStatus.QUALIFIED.name,
              syncStatusName = "LOCAL_ONLY",
              rewardMicros = rewardMicros,
              joinedLabel = "Qualificada em ${formatShortDate(nowMs)}",
              eventIdempotencyKey = "ref-link-$ownerId-${guestAccount.accountId}",
              createdAtEpochMs = nowMs,
            ),
          )
        }
        val qualifiedCount = database.referralDao().listByOwner(ownerId).count { it.statusName == ReferralStatus.QUALIFIED.name }
        updateReferralAchievement(ownerId, qualifiedCount)
      }
    } else {
      // Indicador externo ao dispositivo: registro remoto aguarda aprovação do broker/JSON externo
      database.notificationDao().insert(
        LocalNotificationEntity(
          id = "not-${UUID.randomUUID().toString().take(8)}",
          accountId = guestAccount.accountId,
          title = "Indicação $referrerCode qualificada localmente",
          message = "Sua 1ª NFC-e foi validada. O envio público ao indicador externo aguarda aprovação da arquitetura de registro de indicações.",
          categoryLabel = "QR Friends",
          timeAgoLabel = "Agora",
          isUnread = true,
          createdAtEpochMs = nowMs,
        ),
      )
    }
  }

  suspend fun convertQrCoins(qrCoinsToConvert: Long): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    if (qrCoinsToConvert <= 0L) return@withContext false
    val usdMicrosGained = ExactEconomyMath.convertQrCoinToUsdMicros(qrCoinsToConvert)
    if (usdMicrosGained <= 0L) return@withContext false
    val nowMs = nowEpochMsProvider()

    database.withTransaction {
      val wallet = database.walletDao().getWallet(accountId) ?: return@withTransaction false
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
      ?: return@withContext StorePurchaseOutcome.Rejected("Faça login na conta local para comprar na QR Store.")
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
      val wallet = database.walletDao().getWallet(accountId)
        ?: return@withTransaction StorePurchaseOutcome.Rejected("Carteira local indisponível.")
      if (wallet.usdUnitMicros < product.priceUsdMicros) {
        return@withTransaction StorePurchaseOutcome.Rejected("Saldo insuficiente em U\$-D para adquirir ${product.name}.")
      }
      val account = database.accountDao().getById(accountId)
        ?: return@withTransaction StorePurchaseOutcome.Rejected("Conta local indisponível.")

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
      val wallet = database.walletDao().getWallet(accountId) ?: return@withTransaction false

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
      val wallet = database.walletDao().getWallet(accountId) ?: return@withTransaction null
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
  ): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    val safeGain = rewardXp.coerceAtLeast(1L)
    val nowMs = nowEpochMsProvider()
    val todayKey = currentDayKey(nowMs)
    var leveledUpTier: UserLevelTier? = null

    val recorded = database.withTransaction {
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

      val wallet = database.walletDao().getWallet(accountId) ?: return@withTransaction false
      val account = database.accountDao().getById(accountId) ?: return@withTransaction false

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

    if (recorded) {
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

  suspend fun linkReferralCode(rawReferralId: String): ReferralLinkOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext ReferralLinkOutcome.Rejected("Autentique sua conta local antes de vincular uma indicação.")

    val normalized = when (val check = ReferralIdValidator.validate(rawReferralId)) {
      is ReferralIdValidationResult.Valid -> check.normalizedId
      is ReferralIdValidationResult.Invalid -> return@withContext ReferralLinkOutcome.Rejected(check.reason)
    }

    val nowMs = nowEpochMsProvider()
    database.withTransaction {
      val account = database.accountDao().getById(accountId)
        ?: return@withTransaction ReferralLinkOutcome.Rejected("Conta local não encontrada.")
      if (normalized == account.referralId) {
        return@withTransaction ReferralLinkOutcome.Rejected(
          "Autoindicação bloqueada: você não pode vincular a própria ID (${account.referralId}).",
        )
      }
      if (!account.referredByReferralId.isNullOrBlank()) {
        return@withTransaction ReferralLinkOutcome.Rejected(
          "Esta conta já possui a ID ${account.referredByReferralId} vinculada.",
        )
      }

      val localReferrer = database.accountDao().getByReferralId(normalized)
      val shouldQualifyNow = account.receiptsValidatedCount > 0 && !account.referralQualified

      database.accountDao().update(
        account.copy(
          referredByReferralId = normalized,
          referralQualified = account.referralQualified || shouldQualifyNow,
        ),
      )

      if (localReferrer != null && localReferrer.accountId != account.accountId) {
        database.referralDao().insertIgnore(
          LocalReferralEntity(
            id = "ref-${UUID.randomUUID().toString().take(8)}",
            ownerAccountId = localReferrer.accountId,
            guestAccountId = account.accountId,
            guestReferralId = account.referralId,
            guestDisplayName = account.displayName,
            statusName = if (shouldQualifyNow) ReferralStatus.QUALIFIED.name else ReferralStatus.PENDING.name,
            syncStatusName = "LOCAL_ONLY",
            rewardMicros = 0L,
            joinedLabel = "Vinculada em ${formatShortDate(nowMs)}",
            eventIdempotencyKey = "ref-link-${localReferrer.accountId}-${account.accountId}",
            createdAtEpochMs = nowMs,
          ),
        )
        if (shouldQualifyNow) {
          qualifyReferralLocallyIfPossible(account.copy(referredByReferralId = normalized), nowMs)
        }
      }

      // Consulta/registro externo via contrato (nesta etapa retorna PendingExternalApproval)
      referralGateway.checkIdAvailability(normalized)
      val extMsg = if (localReferrer != null) {
        "ID $normalized vinculada localmente! ${if (shouldQualifyNow) "+5 U\$-D creditados ao indicador." else "Qualifica após a 1ª NFC-e válida."}"
      } else {
        "ID $normalized registrada localmente. A validação externa global aguarda aprovação da arquitetura de registro de indicações."
      }
      ReferralLinkOutcome.Accepted(normalized, extMsg)
    }
  }

  suspend fun markAllNotificationsRead() = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext
    database.notificationDao().markAllRead(accountId)
  }

  suspend fun exportEncryptedBackup(passphrase: String): BackupOperationOutcome = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value
      ?: return@withContext BackupOperationOutcome.Failure("Nenhuma conta local ativa para exportar.")
    if (passphrase.length < EconomyRulesConfig.MIN_PASSWORD_LENGTH) {
      return@withContext BackupOperationOutcome.Failure(
        "Escolha uma senha de backup com pelo menos ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres.",
      )
    }
    val snapshot = runCatching { buildBackupSnapshot(accountId) }.getOrNull()
      ?: return@withContext BackupOperationOutcome.Failure("Falha ao ler dados locais da conta.")

    val json = backupSnapshotAdapter.toJson(snapshot)
    val encryptedEnvelope = cryptoVault.encryptBackupJson(json, passphrase, nowEpochMsProvider())
    BackupOperationOutcome.ExportReady(
      encryptedEnvelopeJson = encryptedEnvelope,
      summary = "Backup criptografado AES-256-GCM pronto (${snapshot.receipts.size} notas, ${snapshot.ledger.size} lançamentos).",
    )
  }

  suspend fun importEncryptedBackup(envelopeJson: String, passphrase: String): BackupOperationOutcome =
    withContext(Dispatchers.IO) {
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
      val nowMs = nowEpochMsProvider()

      database.withTransaction {
        // Evita colisão de username ou referralId com outra conta local distinta
        val sameUsername = database.accountDao().getByUsername(acctDto.username)
        if (sameUsername != null && sameUsername.accountId != acctDto.accountId) {
          database.accountDao().deleteById(sameUsername.accountId)
        }
        val sameRef = database.accountDao().getByReferralId(acctDto.referralId)
        if (sameRef != null && sameRef.accountId != acctDto.accountId) {
          database.accountDao().deleteById(sameRef.accountId)
        }

        // Limpa registros anteriores dessa accountId antes de restaurar integralmente
        clearAccountTables(acctDto.accountId)

        database.accountDao().upsert(
          LocalAccountEntity(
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
          ),
        )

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
              accessKey = r.accessKey,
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
      }

      activeAccountId.value = acctDto.accountId
      BackupOperationOutcome.Imported(
        accountId = acctDto.accountId,
        username = acctDto.username,
        message = "Backup restaurado! Conta @${acctDto.username} ativa com ${snapshot.receipts.size} notas e saldos preservados.",
      )
    }

  suspend fun deleteActiveAccountLocally(): Boolean = withContext(Dispatchers.IO) {
    val accountId = activeAccountId.value ?: return@withContext false
    database.withTransaction {
      clearAccountTables(accountId)
      database.accountDao().deleteById(accountId)
    }
    activeAccountId.value = null
    true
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
    database.referralDao().deleteRelatedToAccount(accountId)
    database.notificationDao().deleteByAccount(accountId)
  }

  private suspend fun buildBackupSnapshot(accountId: String): LocalBackupSnapshot {
    val acct = database.accountDao().getById(accountId) ?: error("Conta não encontrada")
    val wal = database.walletDao().getWallet(accountId) ?: error("Carteira não encontrada")
    return LocalBackupSnapshot(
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
          accessKey = it.accessKey,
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
}
