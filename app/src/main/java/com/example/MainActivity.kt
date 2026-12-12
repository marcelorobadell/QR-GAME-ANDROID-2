package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.delay
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.ActivitiesScreen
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

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      QrCashAppRoot()
    }
  }
}

@Composable
fun QrCashAppRoot(viewModel: QrCashViewModel = viewModel()) {
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val session by viewModel.session.collectAsStateWithLifecycle()
  val pendingOutboxCount by viewModel.pendingOutboxCount.collectAsStateWithLifecycle()
  val isSyncingOrAuthenticating by viewModel.isSyncingOrAuthenticating.collectAsStateWithLifecycle()
  val ecosystem by viewModel.ecosystem.collectAsStateWithLifecycle()
  val adMobState by viewModel.adMobState.collectAsStateWithLifecycle()
  val lastScannedReceipt by viewModel.lastScannedReceipt.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val xpMicrointeractionEvent by viewModel.xpMicrointeractionEvent.collectAsStateWithLifecycle()
  val haptics = LocalHapticFeedback.current

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: "splash"
  val snackbarHostState = remember { SnackbarHostState() }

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

  val primaryNavRoutes = remember { setOf("home", "activities", "scan", "rewards", "wallet") }
  val showPrimaryChrome = currentRoute in primaryNavRoutes

  fun navigateSingleTop(route: String) {
    navController.navigate(route) {
      launchSingleTop = true
      if (route in primaryNavRoutes) {
        popUpTo("home") { saveState = true }
        restoreState = true
      }
    }
  }

  QrCashTheme(themeMode = preferences.themeMode) {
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
                    onFinished = {
                      val next = if (preferences.onboardingCompleted) "home" else "onboarding"
                      navController.navigate(next) {
                        popUpTo("splash") { inclusive = true }
                      }
                    },
                  )
                }

                composable("onboarding") {
                  OnboardingScreen(
                    reducedMotion = preferences.reducedMotion,
                    onComplete = {
                      viewModel.completeOnboarding()
                      navController.navigate("home") {
                        popUpTo("onboarding") { inclusive = true }
                      }
                    },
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
                    onClaimMission = viewModel::claimDemoMission,
                    contentPadding = innerPadding,
                  )
                }

                composable("scan") {
                  ScanScreen(
                    reducedMotion = preferences.reducedMotion,
                    hapticsEnabled = preferences.hapticsEnabled,
                    lastScannedReceipt = lastScannedReceipt,
                    onSubmitFiscalPayload = viewModel::submitFiscalScan,
                    onTriggerDemoScan = viewModel::triggerDemoScan,
                    onDismissReward = viewModel::clearLastScannedReceipt,
                    onNavigateWallet = { navigateSingleTop("wallet") },
                    contentPadding = innerPadding,
                  )
                }

                composable("rewards") {
                  RewardsScreen(
                    ecosystem = ecosystem,
                    adMobState = adMobState,
                    isSyncing = isSyncingOrAuthenticating,
                    reducedMotion = preferences.reducedMotion,
                    onNavigate = ::navigateSingleTop,
                    onGrantUmpConsent = viewModel::grantUmpConsent,
                    onSimulateRewardedAd = viewModel::simulateRewardedAd,
                    onSyncCatalog = viewModel::refreshRewardsAndStoreFromServer,
                    contentPadding = innerPadding,
                  )
                }

                composable("wallet") {
                  WalletScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    onNavigate = ::navigateSingleTop,
                    contentPadding = innerPadding,
                    pendingOutboxCount = pendingOutboxCount,
                    isSyncing = isSyncingOrAuthenticating,
                    onSyncWallet = viewModel::refreshWalletFromServer,
                  )
                }

                composable("history") {
                  HistoryScreen(
                    ecosystem = ecosystem,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("exchange") {
                  ExchangeScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    hapticsEnabled = preferences.hapticsEnabled,
                    onConvert = viewModel::convertDemoQrCoins,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("friends") {
                  FriendsScreen(
                    ecosystem = ecosystem,
                    onShowFeedback = viewModel::postFeedback,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                    onApplyReferralCode = viewModel::applyReferralCode,
                  )
                }

                composable("missions") {
                  MissionsScreen(
                    ecosystem = ecosystem,
                    onClaimMission = viewModel::claimDemoMission,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("levels") {
                  LevelsScreen(
                    ecosystem = ecosystem,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("achievements") {
                  AchievementsScreen(
                    ecosystem = ecosystem,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("store") {
                  StoreScreen(
                    ecosystem = ecosystem,
                    reducedMotion = preferences.reducedMotion,
                    isSyncing = isSyncingOrAuthenticating,
                    onUnlockProduct = viewModel::unlockStoreItem,
                    onSyncStore = viewModel::refreshRewardsAndStoreFromServer,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("profile") {
                  ProfileScreen(
                    ecosystem = ecosystem,
                    session = session,
                    pendingOutboxCount = pendingOutboxCount,
                    isBusy = isSyncingOrAuthenticating,
                    onUpdateProfile = viewModel::updateProfile,
                    onAuthenticate = viewModel::authenticateAccount,
                    onSignOut = viewModel::signOutSession,
                    onSyncOutbox = viewModel::syncOutboxNow,
                    onNavigate = ::navigateSingleTop,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("settings") {
                  SettingsScreen(
                    preferences = preferences,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetReducedMotion = viewModel::setReducedMotion,
                    onSetHaptics = viewModel::setHapticsEnabled,
                    onSetSound = viewModel::setSoundEffectsEnabled,
                    onNavigate = ::navigateSingleTop,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("notifications") {
                  NotificationsScreen(
                    ecosystem = ecosystem,
                    onMarkAllRead = viewModel::markNotificationsRead,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("stats") {
                  StatsScreen(
                    ecosystem = ecosystem,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("security") {
                  SecurityScreen(
                    session = session,
                    pendingOutboxCount = pendingOutboxCount,
                    onShowFeedback = { viewModel.requestAccountDeletion() },
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("support") {
                  SupportScreen(
                    onShowFeedback = viewModel::postFeedback,
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("terms") {
                  LegalDocumentScreen(
                    title = "TERMOS DE UTILIZAÇÃO",
                    bodyText = "O QR CASH GAME é uma plataforma de gamificação com economia virtual exclusivamente interna baseada na leitura de notas fiscais elegíveis. Não constitui cassino, jogo de azar, instituição financeira, conta bancária ou sistema de recrutamento multinível.\n\n" +
                      "• QR-COIN e U\$-D são moedas virtuais exclusivas do jogo, sem equivalência em dinheiro real, saques financeiros ou transferências via PIX.\n" +
                      "• U\$-D é utilizado exclusivamente na QR Store; QR-XP destina-se apenas à progressão, níveis, missões e conquistas.",
                    onBack = { navController.popBackStack() },
                    contentPadding = innerPadding,
                  )
                }

                composable("privacy") {
                  LegalDocumentScreen(
                    title = "POLÍTICA DE PRIVACIDADE",
                    bodyText = "Tratamento transparente em conformidade com a LGPD (Lei 13.709/2018) e diretrizes Google Play:\n\n" +
                      "• Coleta mínima de dados estritamente necessários à validação fiscal e prevenção a fraudes.\n" +
                      "• Seleção de imagens via Android Photo Picker sem acesso amplo ao armazenamento.\n" +
                      "• Direito de acesso, retificação e exclusão definitiva de conta.",
                    onBack = { navController.popBackStack() },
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
