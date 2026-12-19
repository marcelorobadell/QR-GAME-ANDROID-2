package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import com.example.domain.referrals.RemoteRegistrationStatus
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import com.example.domain.ads.findAdActivity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.QrCashViewModel
import com.example.ui.components.AtmosphericVaultBackground
import com.example.ui.components.QrCashBottomBar
import com.example.ui.components.QrCashNavRail
import com.example.ui.components.QrXpMicrointeractionPulseBanner
import com.example.ui.components.dispatchQrXpMicrointeractionFeedback
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.ExchangeScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.LevelsScreen
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.QrCashTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
  private val openReceipt = androidx.compose.runtime.mutableStateOf(false)
  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    if (intent.action == "com.example.OPEN_RECEIPTS") openReceipt.value = true
  }
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    openReceipt.value = savedInstanceState == null && intent.action == "com.example.OPEN_RECEIPTS"
    enableEdgeToEdge()
    setContent {
      QrCashAppRoot(receiptRequested = openReceipt.value, onReceiptOpened = { openReceipt.value = false })
    }
  }
}

object AppRouteGatePolicy {
  val publicRoutes: Set<String> = setOf("splash", "onboarding", "auth", "terms", "privacy")
  val primaryNavRoutes: Set<String> = setOf("home", "activities", "scan", "rewards", "wallet")

  fun requiresAuthentication(route: String?): Boolean {
    if (route.isNullOrBlank()) return false
    return route !in publicRoutes
  }
}

@Composable
fun QrCashAppRoot(viewModel: QrCashViewModel = viewModel(), receiptRequested: Boolean = false, onReceiptOpened: () -> Unit = {}) {
  val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val authSession by viewModel.authSession.collectAsStateWithLifecycle()
  val isStartupHydrated by viewModel.isStartupHydrated.collectAsStateWithLifecycle()
  val hasRegisteredAccount by viewModel.hasRegisteredAccount.collectAsStateWithLifecycle()
  val ecosystem by viewModel.ecosystem.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val pendingBackupEnvelopeJson by viewModel.pendingBackupEnvelopeJson.collectAsStateWithLifecycle()
  val adMobState by viewModel.adMobState.collectAsStateWithLifecycle()
  val lastScannedReceipt by viewModel.lastScannedReceipt.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val xpMicrointeractionEvent by viewModel.xpMicrointeractionEvent.collectAsStateWithLifecycle()
  val idCheckState by viewModel.idCheckState.collectAsStateWithLifecycle()
  val referrerCheckState by viewModel.referrerCheckState.collectAsStateWithLifecycle()
  val isSyncingReferrals by viewModel.isSyncingReferrals.collectAsStateWithLifecycle()
  val haptics = LocalHapticFeedback.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val adActivity = LocalContext.current.findAdActivity()

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: "splash"
  val snackbarHostState = remember { SnackbarHostState() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
        Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Request UMP once per app session, with a resumed Activity and working connection.
  DisposableEffect(lifecycleOwner, adActivity, isOnline, isStartupHydrated) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && isOnline && isStartupHydrated) {
        adActivity?.let(viewModel::prepareAds)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    if (isOnline && isStartupHydrated && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      adActivity?.let(viewModel::prepareAds)
    }
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Do not compose navigation, scanner, ad, or economy screens behind this gate.
  // The ViewModel/session remain alive so in-flight transactions can finish safely.
  if (!isOnline) {
    QrCashTheme(themeMode = preferences.themeMode, activeThemeId = ecosystem.profile.activeThemeId) {
      InternetRequiredScreen(onRetry = viewModel::retryInternetConnection)
    }
    return
  }
  // Previously persisted legacy/unconfirmed identities may only enter a recovery screen.
  if (authSession.isReadyAndUnlocked && (!ecosystem.isAuthenticated || ecosystem.profile.accountId != authSession.activeAccountId)) {
    QrCashTheme(themeMode = preferences.themeMode, activeThemeId = ecosystem.profile.activeThemeId) {
      RestrictedAccountScreen("Verificando conta", "Verificando os dados da conta.", false, false, {}, viewModel::signOutSession)
    }
    return
  }
  if (authSession.isReadyAndUnlocked && ecosystem.remoteRegistrationStatus in setOf(
      RemoteRegistrationStatus.PENDING, RemoteRegistrationStatus.NOT_REGISTERED,
      RemoteRegistrationStatus.CONFLICT_LEGACY, RemoteRegistrationStatus.KEY_LOST)) {
    val status = ecosystem.remoteRegistrationStatus
    QrCashTheme(themeMode = preferences.themeMode, activeThemeId = ecosystem.profile.activeThemeId) {
      RestrictedAccountScreen(
        "Registro global necessário",
        when (status) {
          RemoteRegistrationStatus.PENDING, RemoteRegistrationStatus.NOT_REGISTERED -> "Confirme sua ID no QR Friends para acessar as funcionalidades. Seus dados estão preservados."
          else -> "Não foi possível confirmar a titularidade da ID. Seus dados foram preservados. Utilize o suporte: sistemacodigolucrativo@gmail.com."
        } + (feedbackMessage?.let { "\n\n$it" } ?: ""),
        status == RemoteRegistrationStatus.PENDING || status == RemoteRegistrationStatus.NOT_REGISTERED,
        isSyncingReferrals,
        { viewModel.registerLegacyQrFriendsAccount(null) },
        viewModel::signOutSession,
      )
    }
    return
  }

  if (authSession.isReadyAndUnlocked && ecosystem.remoteRegistrationStatus in setOf(
      RemoteRegistrationStatus.DELETION_PENDING, RemoteRegistrationStatus.DELETION_CONFIRMED)) {
    QrCashTheme(themeMode = preferences.themeMode, activeThemeId = ecosystem.profile.activeThemeId) {
      RestrictedAccountScreen(
        "Exclusão de conta em andamento",
        "Retome a exclusão integral para concluir a operação. Seus dados não serão apagados antes da confirmação remota. Suporte: sistemacodigolucrativo@gmail.com." +
          (feedbackMessage?.let { "\n\n$it" } ?: ""),
        true, isBusy, viewModel::deleteLocalAccount, viewModel::signOutSession,
        retryLabel = "Retomar exclusão",
      )
    }
    return
  }

  // Strict Auth Gate protecting all non-public destinations
  LaunchedEffect(currentRoute, authSession.isReadyAndUnlocked) {
    if (AppRouteGatePolicy.requiresAuthentication(currentRoute) && !authSession.isReadyAndUnlocked) {
      navController.navigate("auth") {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
      }
    } else if (currentRoute == "auth" && authSession.isReadyAndUnlocked) {
      navController.navigate("home") {
        popUpTo("auth") { inclusive = true }
        launchSingleTop = true
      }
    }
  }

  LaunchedEffect(feedbackMessage) {
    feedbackMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedbackMessage()
    }
  }

  LaunchedEffect(xpMicrointeractionEvent?.id) {
    xpMicrointeractionEvent?.let { event ->
      dispatchQrXpMicrointeractionFeedback(
        haptics = haptics,
        hapticsEnabled = preferences.hapticsEnabled,
        soundEffectsEnabled = preferences.soundEffectsEnabled,
        isLevelUp = event.leveledUpTo != null,
      )
      delay(2400L)
      viewModel.clearXpMicrointeractionEvent()
    }
  }

  val showPrimaryChrome = currentRoute in AppRouteGatePolicy.primaryNavRoutes && authSession.isReadyAndUnlocked

  val fromNotification = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
  LaunchedEffect(receiptRequested, currentRoute, authSession.isReadyAndUnlocked) {
    if (receiptRequested && authSession.isReadyAndUnlocked && currentRoute !in AppRouteGatePolicy.publicRoutes) {
      navController.navigate("history") { launchSingleTop = true }
      viewModel.recordAdNavigation()
      fromNotification.value = true
      onReceiptOpened()
    }
  }
  fun navigateBackSafely() {
    if (fromNotification.value && currentRoute == "history") {
      viewModel.recordAdNavigation()
      fromNotification.value = false
      adActivity?.let(viewModel::showReceiptInterstitial)
    }
    if (navController.previousBackStackEntry != null) {
      navController.popBackStack()
    }
  }

  fun navigateSingleTop(route: String) {
    if (AppRouteGatePolicy.requiresAuthentication(route) && !authSession.isReadyAndUnlocked) {
      navController.navigate("auth") { launchSingleTop = true }
      return
    }
    viewModel.recordAdNavigation()
    viewModel.touchUserActivity()
    navController.navigate(route) {
      launchSingleTop = true
      if (route in AppRouteGatePolicy.primaryNavRoutes) {
        popUpTo("home") { saveState = true }
        restoreState = true
      }
    }
  }

  QrCashTheme(
    themeMode = preferences.themeMode,
    activeThemeId = ecosystem.profile.activeThemeId,
  ) {
    AtmosphericVaultBackground(reducedMotion = preferences.reducedMotion) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          bottomBar = {
            if (showPrimaryChrome && !useNavRail) {
              QrCashBottomBar(
                currentRoute = currentRoute,
                onNavigate = ::navigateSingleTop,
              )
            }
          },
        ) { innerPadding ->
          Row(modifier = Modifier.fillMaxSize()) {
            if (showPrimaryChrome && useNavRail) {
              QrCashNavRail(
                currentRoute = currentRoute,
                onNavigate = ::navigateSingleTop,
              )
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
              NavHost(
                navController = navController,
                startDestination = "splash",
              ) {
                composable("splash") {
                  SplashScreen(
                    reducedMotion = preferences.reducedMotion,
                    isReady = isStartupHydrated,
                    onFinished = {
                      if (navController.currentBackStackEntry?.destination?.route != "splash") return@SplashScreen
                      val next = when {
                        !preferences.onboardingCompleted -> "onboarding"
                        authSession.isReadyAndUnlocked -> "home"
                        else -> "auth"
                      }
                      navController.navigate(next) {
                        popUpTo("splash") { inclusive = true }
                        launchSingleTop = true
                      }
                    },
                  )
                }

                composable("onboarding") {
                  OnboardingScreen(
                    reducedMotion = preferences.reducedMotion,
                    onComplete = {
                      if (navController.currentBackStackEntry?.destination?.route != "onboarding") return@OnboardingScreen
                      viewModel.completeOnboarding()
                      val next = if (authSession.isReadyAndUnlocked) "home" else "auth"
                      navController.navigate(next) {
                        popUpTo("onboarding") { inclusive = true }
                        launchSingleTop = true
                      }
                    },
                  )
                }

                composable("auth") {
                  AuthGateScreen(
                    authSession = authSession,
                    hasRegisteredAccount = hasRegisteredAccount,
                    biometricAvailability = viewModel.biometricAvailability,
                    reducedMotion = preferences.reducedMotion,
                    isBusy = isBusy,
                    idCheckState = idCheckState,
                    referrerCheckState = referrerCheckState,
                    onLogin = viewModel::loginLocalAccount,
                    onRegister = viewModel::registerLocalAccount,
                    onUnlockWithPassword = viewModel::unlockWithPassword,
                    onBiometricSucceeded = viewModel::unlockWithBiometricsSucceeded,
                    onSignOut = viewModel::signOutSession,
                    onRequestSuggestedReferralId = viewModel::generateSuggestedReferralId,
                    onCheckIdAvailability = viewModel::checkReferralIdAvailability,
                    onClearIdCheckState = viewModel::clearIdCheckState,
                    onValidateReferrerId = viewModel::validateReferrerId,
                    onClearReferrerCheckState = viewModel::clearReferrerCheckState,
                    onRestoreBackup = viewModel::restoreEncryptedBackup,
                    onShowFeedback = viewModel::postFeedback,
                  )
                }

                composable("home") {
                  HomeScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    hapticsEnabled = preferences.hapticsEnabled,
                    onNavigate = ::navigateSingleTop,
                    onDailyCheckIn = viewModel::performDailyCheckIn,
                    contentPadding = innerPadding,
                  )
                }

                composable("activities") {
                  ActivitiesScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    onNavigate = ::navigateSingleTop,
                    onClaimMission = viewModel::claimMission,
                    contentPadding = innerPadding,
                  )
                }

                composable("scan") {
                  ScanScreen(
                    reducedMotion = preferences.reducedMotion,
                    hapticsEnabled = preferences.hapticsEnabled,
                    lastScannedReceipt = lastScannedReceipt,
                    onSubmitFiscalPayload = { key, _, cents ->
                      if (cents != null) viewModel.submitPhotographedReceipt(key, cents) {
                        if (navController.currentDestination?.route == "scan") {
                          navigateSingleTop("history")
                          adActivity?.let(viewModel::showReceiptInterstitial)
                        }
                      }
                    },
                    onDismissReward = viewModel::clearLastScannedReceipt,
                    onNavigateWallet = { navigateSingleTop("wallet") },
                    contentPadding = innerPadding,
                  )
                }

                composable("rewards") {
                  RewardsScreen(
                    ecosystem = ecosystem,
                    adMobState = adMobState,
                    reducedMotion = preferences.reducedMotion,
                    onNavigate = ::navigateSingleTop,
                    onGrantUmpConsent = { adActivity?.let(viewModel::reviewAdsPrivacy) },
                    onSimulateRewardedAd = {
                      adActivity?.let { activity ->
                        viewModel.triggerRewardedAd(activity) { navController.currentDestination?.route == "rewards" }
                      }
                    },
                    contentPadding = innerPadding,
                  )
                }

                composable("wallet") {
                  WalletScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    onNavigate = ::navigateSingleTop,
                    contentPadding = innerPadding,
                  )
                }

                composable("history") {
                  BackHandler(enabled = fromNotification.value) { navigateBackSafely() }
                  HistoryScreen(
                    ecosystem = ecosystem,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("exchange") {
                  ExchangeScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    hapticsEnabled = preferences.hapticsEnabled,
                    onConvert = viewModel::convertQrCoins,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("friends") {
                  LaunchedEffect(Unit) {
                    viewModel.onEnterFriendsScreen()
                  }
                  FriendsScreen(
                    ecosystem = ecosystem,
                    onShowFeedback = viewModel::postFeedback,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                    isSyncingReferrals = isSyncingReferrals,
                    onApplyReferralCode = viewModel::applyReferralCode,
                    onSyncNow = viewModel::syncQrFriendsNow,
                    onRegisterRemotely = viewModel::registerLegacyQrFriendsAccount,
                  )
                }

                composable("missions") {
                  MissionsScreen(
                    ecosystem = ecosystem,
                    onClaimMission = viewModel::claimMission,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("levels") {
                  LevelsScreen(
                    ecosystem = ecosystem,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("achievements") {
                  AchievementsScreen(
                    ecosystem = ecosystem,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("store") {
                  StoreScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    onUnlockProduct = viewModel::unlockStoreItem,
                    onEquipProduct = viewModel::equipStoreItem,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("profile") {
                  ProfileScreen(
                    ecosystem = ecosystem,
                    authSession = authSession,
                    isBusy = isBusy,
                    pendingBackupEnvelopeJson = pendingBackupEnvelopeJson,
                    onUpdateProfile = viewModel::updateProfile,
                    readPhoto = viewModel::readProfilePhoto,
                    savePhoto = viewModel::saveProfilePhoto,
                    onLockSession = viewModel::lockSessionNow,
                    onSignOut = viewModel::signOutSession,
                    onPrepareBackupExport = viewModel::prepareEncryptedBackupExport,
                    onClearPendingBackup = viewModel::clearPendingBackupExport,
                    onRestoreBackup = viewModel::restoreEncryptedBackup,
                    onShowFeedback = viewModel::postFeedback,
                    onNavigate = ::navigateSingleTop,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("settings") {
                  SettingsScreen(
                    preferences = preferences,
                    authSession = authSession,
                    biometricAvailability = viewModel.biometricAvailability,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetReducedMotion = viewModel::setReducedMotion,
                    onSetHaptics = viewModel::setHapticsEnabled,
                    onSetSound = viewModel::setSoundEffectsEnabled,
                    onSetAutoLockMinutes = viewModel::setAutoLockMinutes,
                    onSetBiometricEnabled = viewModel::setBiometricEnabled,
                    adsPrivacyAvailable = BuildConfig.ADMOB_ENABLED && adMobState.privacyOptionsRequired,
                    onAdsPrivacy = { adActivity?.let(viewModel::reviewAdsPrivacy) },
                    onNavigate = ::navigateSingleTop,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("notifications") {
                  NotificationsScreen(
                    ecosystem = ecosystem,
                    onMarkAllRead = viewModel::markNotificationsRead,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("stats") {
                  StatsScreen(
                    ecosystem = ecosystem,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("security") {
                  SecurityScreen(
                    authSession = authSession,
                    integrityVerified = ecosystem.integrityVerified,
                    onDeleteLocalAccount = viewModel::deleteLocalAccount,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                    ecosystem = ecosystem,
                    isSyncingReferrals = isSyncingReferrals,
                    onRotateKey = viewModel::rotateQrFriendsKey,
                  )
                }

                composable("support") {
                  if (authSession.isReadyAndUnlocked) SupportScreen(
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                listOf("terms", "privacy").forEach { route ->
                  composable(route) {
                    LegalDocumentScreen(
                      title = com.example.domain.config.PrivacyNotice.combinedTitle,
                      bodyText = com.example.domain.config.PrivacyNotice.combinedBody,
                      onBack = ::navigateBackSafely,
                      contentPadding = innerPadding,
                    )
                  }
                }
              }
            }
          }
        }

        QrXpMicrointeractionPulseBanner(
          event = xpMicrointeractionEvent,
          reducedMotion = preferences.reducedMotion,
          modifier = Modifier.align(Alignment.TopCenter),
        )
      }
    }
  }
}

/** Full-screen fail-closed gate, without active application controls behind it. */
@Composable
fun InternetRequiredScreen(onRetry: () -> Unit) {
  BackHandler { /* Keep application functions inaccessible while disconnected. */ }
  Surface(modifier = Modifier.fillMaxSize().testTag("internet-required-screen"), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text("Você está sem internet", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
      Text("Verifique sua conexão Wi-Fi ou dados móveis e tente novamente.", modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
      Button(onClick = onRetry, modifier = Modifier.padding(top = 24.dp).widthIn(max = 360.dp).fillMaxWidth()) {
        Text("Tentar novamente")
      }
    }
  }
}

@Composable
private fun RestrictedAccountScreen(title: String, message: String, canRetry: Boolean, busy: Boolean, onRetry: () -> Unit, onSignOut: () -> Unit, retryLabel: String = "Confirmar registro") {
  BackHandler {}
  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
      Text(message, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
      if (canRetry) Button(onClick = onRetry, enabled = !busy, modifier = Modifier.padding(top = 24.dp)) { Text(if (busy) "Verificando…" else retryLabel) }
      TextButton(onClick = onSignOut, enabled = !busy) { Text("Sair da conta") }
    }
  }
}
