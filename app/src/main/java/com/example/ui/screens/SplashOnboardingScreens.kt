package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.UserLevelTier
import com.example.ui.components.AtmosphericVaultBackground
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCoin3D
import com.example.ui.components.QrLevelEmblem
import com.example.ui.components.QrXpCrystal
import com.example.ui.components.UsdUnitEmblem
import com.example.ui.theme.QrCashThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
  reducedMotion: Boolean,
  isReady: Boolean = true,
  onFinished: () -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  val scaleAnim = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
  val alphaAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
  var minDelayCompleted by remember { mutableStateOf(false) }
  var hasDispatchedFinish by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    launch {
      scaleAnim.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    launch {
      alphaAnim.animateTo(1f, tween(650))
    }
    delay(1500)
    minDelayCompleted = true
  }

  LaunchedEffect(minDelayCompleted, isReady) {
    if (minDelayCompleted && isReady && !hasDispatchedFinish) {
      hasDispatchedFinish = true
      onFinished()
    }
  }

  AtmosphericVaultBackground(reducedMotion = reducedMotion) {
    Image(
      painter = painterResource(id = R.drawable.img_cosmic_vault_hero),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxSize()
        .alpha(if (colors.isDark) 0.34f else 0.14f),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(32.dp)
        .clickable(enabled = isReady && !hasDispatchedFinish) {
          if (isReady && !hasDispatchedFinish) {
            hasDispatchedFinish = true
            onFinished()
          }
        },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .scale(scaleAnim.value)
          .alpha(alphaAnim.value),
        contentAlignment = Alignment.Center,
      ) {
        QrCoin3D(size = 132.dp, reducedMotion = reducedMotion)
      }

      Spacer(modifier = Modifier.height(28.dp))

      Text(
        text = "QR CASH GAME",
        style = MaterialTheme.typography.displayMedium,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(alphaAnim.value),
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "Escaneie. Acumule. Evolua.",
        style = MaterialTheme.typography.titleMedium,
        color = colors.cyanNeon,
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(alphaAnim.value),
      )
    }
  }
}

@Composable
fun OnboardingScreen(
  reducedMotion: Boolean,
  onComplete: () -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  val pagerState = rememberPagerState(pageCount = { 3 })
  val scope = rememberCoroutineScope()

  AtmosphericVaultBackground(reducedMotion = reducedMotion) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .widthIn(max = 600.dp)
        .align(Alignment.Center)
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onComplete,
          modifier = Modifier.testTag("onboarding_skip_button"),
        ) {
          Text("Pular", color = colors.textSecondary)
        }
      }

      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) { page ->
        when (page) {
          0 -> OnboardingStepScan(reducedMotion = reducedMotion)
          1 -> OnboardingStepEconomy(reducedMotion = reducedMotion)
          else -> OnboardingStepEvolution()
        }
      }

      // Page indicators
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(3) { idx ->
          val active = pagerState.currentPage == idx
          Box(
            modifier = Modifier
              .height(8.dp)
              .width(if (active) 28.dp else 8.dp)
              .clip(CircleShape)
              .background(if (active) colors.cyanNeon else colors.textSecondary.copy(alpha = 0.35f)),
          )
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Button(
        onClick = {
          if (pagerState.currentPage < 2) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
          } else {
            onComplete()
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .testTag("onboarding_next_button"),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = colors.electricBlue,
          contentColor = Color.White,
        ),
      ) {
        Text(
          text = if (pagerState.currentPage < 2) "Continuar" else "Entrar no Ecossistema",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun OnboardingStepScan(reducedMotion: Boolean) {
  val colors = QrCashThemeTokens.colors
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(240.dp)
        .clip(RoundedCornerShape(28.dp))
        .border(1.dp, colors.cyanNeon.copy(alpha = 0.4f), RoundedCornerShape(28.dp)),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_onboarding_scan),
        contentDescription = "Ilustração de leitura futurista de nota fiscal",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(14.dp),
      ) {
        QrCoin3D(size = 54.dp, reducedMotion = reducedMotion)
      }
    }
    Spacer(modifier = Modifier.height(28.dp))
    Text(
      text = "Transforme suas compras em recompensas.",
      style = MaterialTheme.typography.headlineLarge,
      color = colors.textPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "Escaneie o QR Code das suas notas fiscais, acumule QR-COIN, converta em U\$-D e desbloqueie itens exclusivos na QR Store.",
      style = MaterialTheme.typography.bodyLarge,
      color = colors.textSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun OnboardingStepEconomy(reducedMotion: Boolean) {
  val colors = QrCashThemeTokens.colors
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val emblemSize = if (maxWidth < 300.dp) 58.dp else 72.dp
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OnboardingCurrencyShowcaseItem(
          label = "QR-COIN",
          labelColor = colors.goldPrimary,
          modifier = Modifier.weight(1f),
        ) {
          QrCoin3D(size = emblemSize, reducedMotion = reducedMotion)
        }
        OnboardingCurrencyShowcaseItem(
          label = "U\$-D",
          labelColor = colors.emeraldCredit,
          modifier = Modifier.weight(1f),
        ) {
          UsdUnitEmblem(size = emblemSize, reducedMotion = reducedMotion)
        }
        OnboardingCurrencyShowcaseItem(
          label = "QR-XP",
          labelColor = colors.cyanNeon,
          modifier = Modifier.weight(1f),
        ) {
          QrXpCrystal(size = emblemSize, reducedMotion = reducedMotion)
        }
      }
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text(
      text = "Acumule e conquiste recompensas.",
      style = MaterialTheme.typography.headlineLarge,
      color = colors.textPrimary,
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("onboarding_economy_title"),
    )

    Spacer(modifier = Modifier.height(16.dp))

    GlassVaultSurface(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("onboarding_economy_card"),
      accentColor = colors.emeraldCredit,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OnboardingEconomyRow(
          unitPrefix = "QR-COIN:",
          description = " obtido ao validar notas fiscais.",
          accentColor = colors.goldPrimary,
          icon = { QrCoin3D(size = 22.dp, animate = false, reducedMotion = true) },
        )
        HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.45f))
        OnboardingEconomyRow(
          unitPrefix = "U\$-D:",
          description = " a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U\$-D. Sua meta inicial é alcançar 500 U\$-D.",
          accentColor = colors.emeraldCredit,
          icon = { UsdUnitEmblem(size = 22.dp, animate = false, reducedMotion = true) },
        )
        HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.45f))
        OnboardingEconomyRow(
          unitPrefix = "QR-XP:",
          description = " experiência para níveis, missões e conquistas.",
          accentColor = colors.cyanNeon,
          icon = { QrXpCrystal(size = 22.dp, animate = false, reducedMotion = true) },
        )
      }
    }
  }
}

@Composable
private fun OnboardingCurrencyShowcaseItem(
  label: String,
  labelColor: Color,
  modifier: Modifier = Modifier,
  emblem: @Composable () -> Unit,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    emblem()
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = labelColor,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun OnboardingEconomyRow(
  unitPrefix: String,
  description: String,
  accentColor: Color,
  icon: @Composable () -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(accentColor.copy(alpha = if (colors.isDark) 0.14f else 0.10f))
        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      icon()
    }
    Text(
      text = buildAnnotatedString {
        withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)) {
          append(unitPrefix)
        }
        append(description)
      },
      style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
      color = colors.textPrimary,
      textAlign = TextAlign.Start,
      modifier = Modifier
        .weight(1f)
        .align(Alignment.CenterVertically),
    )
  }
}

@Composable
private fun OnboardingStepEvolution() {
  val colors = QrCashThemeTokens.colors
  val sampleTiers = listOf(
    UserLevelTier(1, "Bronze", 0L, 0xFFCD7F32, 0xFF8C4A1F, ""),
    UserLevelTier(5, "Diamante", 7_000L, 0xFF00D9FF, 0xFF4268FF, ""),
    UserLevelTier(10, "Supreme", 80_000L, 0xFF00D9FF, 0xFFFFC857, ""),
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      sampleTiers.forEach { tier ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          QrLevelEmblem(tier = tier, size = if (tier.level == 10) 84.dp else 64.dp)
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = tier.name,
            style = MaterialTheme.typography.labelLarge,
            color = Color(tier.primaryHex),
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(28.dp))
    Text(
      text = "Sua evolução abre novas possibilidades.",
      style = MaterialTheme.typography.headlineLarge,
      color = colors.textPrimary,
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("onboarding_evolution_title"),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = buildAnnotatedString {
        append("Complete missões, desbloqueie conquistas, convide amigos qualificados e personalize seu perfil enquanto evolui no universo\n")
        withStyle(SpanStyle(color = colors.cyanNeon, fontWeight = FontWeight.Bold)) {
          append("QR Cash Game.")
        }
      },
      style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
      color = colors.textSecondary,
      textAlign = TextAlign.Center,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("onboarding_evolution_description"),
    )
  }
}
