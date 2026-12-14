package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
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
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      QrCashAppRoot()
    }
  }
}

object AppRouteGatePolicy {
  val publicRoutes: Set<String> = setOf("splash", "onboarding", "auth", "terms", "privacy", "support")
  val primaryNavRoutes: Set<String> = setOf("home", "activities", "scan", "rewards", "wallet")

  fun requiresAuthentication(route: String?): Boolean {
    if (route.isNullOrBlank()) return false
    return route !in publicRoutes
  }
}

@Composable
fun QrCashAppRoot(viewModel: QrCashViewModel = viewModel()) {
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

  fun navigateBackSafely() {
    if (navController.previousBackStackEntry != null) {
      navController.popBackStack()
    }
  }

  fun navigateSingleTop(route: String) {
    if (AppRouteGatePolicy.requiresAuthentication(route) && !authSession.isReadyAndUnlocked) {
      navController.navigate("auth") { launchSingleTop = true }
      return
    }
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
                    onNavigateLegalOrSupport = ::navigateSingleTop,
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
                    onSubmitFiscalPayload = viewModel::submitFiscalScan,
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
                    onGrantUmpConsent = viewModel::grantUmpConsent,
                    onSimulateRewardedAd = viewModel::triggerRewardedAd,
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
                  SupportScreen(
                    onShowFeedback = viewModel::postFeedback,
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("terms") {
                  LegalDocumentScreen(
                    title = "TERMOS DE UTILIZAÇÃO (RASCUNHO INTERNO)",
                    bodyText = "O QR CASH GAME é uma plataforma Local-First de gamificação com economia virtual exclusivamente interna. Não constitui cassino, jogo de azar, instituição financeira, conta bancária ou recrutamento multinível.\n\n" +
                      "• QR-COIN e U\$-D são moedas virtuais exclusivas do jogo, sem equivalência em dinheiro real, saques financeiros ou PIX.\n" +
                      "• U\$-D é utilizado exclusivamente na QR Store; QR-XP destina-se apenas à progressão, níveis, missões e conquistas.\n" +
                      "• Credenciais locais, carteira e histórico fiscal ficam no aparelho. O QR Friends mantém uma identidade numérica e vínculos de indicação em registro remoto público; veja a Política de Privacidade. Exporte backups criptografados para portabilidade.\n" +
                      "• Este texto é técnico/interno e não substitui a publicação jurídica homologada após definição do controlador.",
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
                }

                composable("privacy") {
                  LegalDocumentScreen(
                    title = "POLÍTICA DE PRIVACIDADE (RASCUNHO INTERNO)",
                    bodyText = "Arquitetura Local-First orientada à minimização de dados (LGPD Lei 13.709/2018 e políticas Google Play):\n\n" +
                      "• Credenciais, carteira, histórico fiscal e conquistas permanecem exclusivamente no banco Room do seu dispositivo.\n" +
                      "• Backups portáteis são protegidos por criptografia AES-256-GCM com senha escolhida por você.\n" +
                      "• A desinstalação do app sem backup exportado acarreta perda permanente dos dados locais.\n" +
                      "• O QR Friends envia ao serviço remoto a ID numérica, a chave pública ECDSA, a ID do indicador (se informada) e dados de autenticação/sincronização. O registro público no GitHub contém IDs, chaves públicas, vínculos e datas de registro/indicação. A senha da conta, chave privada, valores de notas e saldos não integram esse registro.\n" +
                      "• A seleção de imagens utiliza o Android Photo Picker; a câmera exige permissão. A validação fiscal é estrutural e local, não uma consulta oficial à SEFAZ.\n" +
                      "• Excluir os dados locais em Segurança não remove o registro remoto do QR Friends, nem as cópias de backup que você guardou fora do app. O canal de exclusão remota e a versão final da política devem ser disponibilizados antes da publicação.",
                    onBack = ::navigateBackSafely,
                    contentPadding = innerPadding,
                  )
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
