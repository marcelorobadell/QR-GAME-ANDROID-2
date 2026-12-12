package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import java.util.Locale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalEcosystemState
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.LedgerDirection
import com.example.ui.components.AnimatedLongCounter
import com.example.ui.components.QrCoin3D
import com.example.ui.components.QrLevelEmblem
import com.example.ui.components.QrXpCrystal
import com.example.ui.components.UsdUnitEmblem
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun HomeScreen(
  ecosystem: LocalEcosystemState,
  reducedMotion: Boolean,
  hapticsEnabled: Boolean,
  onNavigate: (String) -> Unit,
  onDailyCheckIn: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val haptics = LocalHapticFeedback.current
  val currentTier = ecosystem.levels.firstOrNull { it.level == ecosystem.profile.level } ?: ecosystem.levels.first()
  val unreadCount = ecosystem.notifications.count { it.isUnread }
  val internalGoalRatio = ExactEconomyMath.internalGoalProgressRatio(ecosystem.wallet.usdUnitMicros)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      // 1. Asymmetric Top Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(50))
              .clickable { onNavigate("profile") }
              .minimumInteractiveComponentSize()
              .testTag("home_profile_chip")
              .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            QrLevelEmblem(tier = currentTier, size = 44.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = ecosystem.profile.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Nível ${String.format(Locale.US, "%02d", currentTier.level)} • ${currentTier.name}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.cyanNeon,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
              IconButton(
                onClick = { onNavigate("notifications") },
                modifier = Modifier.testTag("home_notifications_btn"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Notifications,
                  contentDescription = "Notificações",
                  tint = colors.textPrimary,
                )
              }
              if (unreadCount > 0) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(colors.hyperPink),
                )
              }
            }
            IconButton(
              onClick = { onNavigate("settings") },
              modifier = Modifier.testTag("home_settings_btn"),
            ) {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Configurações",
                tint = colors.textPrimary,
              )
            }
          }
        }
      }

      // Slogan & Reference Rate Row
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Escaneie. Acumule. Evolua.",
            style = MaterialTheme.typography.labelLarge,
            color = colors.cyanNeon,
          )
          Text(
            text = "Cashback ref.: 2%",
            style = MaterialTheme.typography.labelSmall,
            color = colors.goldPrimary,
          )
        }
      }

      // 2. Orbital Balance Reactor (Bespoke spatial centerpiece, NOT a standard card)
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(34.dp))
            .background(
              Brush.radialGradient(
                colors = listOf(
                  colors.cyberPurple.copy(alpha = if (colors.isDark) 0.34f else 0.14f),
                  colors.deepSurface.copy(alpha = if (colors.isDark) 0.88f else 0.96f),
                ),
              ),
            )
            .border(
              width = 1.dp,
              brush = Brush.linearGradient(
                listOf(colors.cyanNeon.copy(alpha = 0.5f), colors.goldPrimary.copy(alpha = 0.35f)),
              ),
              shape = RoundedCornerShape(34.dp),
            ),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_cosmic_vault_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .matchParentSize()
              .alpha(if (colors.isDark) 0.32f else 0.10f),
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            // Circular Goal Arc around QrCoin3D
            Box(
              modifier = Modifier.size(168.dp),
              contentAlignment = Alignment.Center,
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 10.dp.toPx()
                val pad = stroke / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                // Track
                drawArc(
                  color = colors.textSecondary.copy(alpha = 0.18f),
                  startAngle = -90f,
                  sweepAngle = 360f,
                  useCenter = false,
                  topLeft = Offset(pad, pad),
                  size = arcSize,
                  style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // Inner delicate orbit ring
                drawCircle(
                  color = colors.cyanNeon.copy(alpha = 0.25f),
                  radius = (size.minDimension / 2f) - 22.dp.toPx(),
                  style = Stroke(width = 1.2.dp.toPx()),
                )
                // Progress Arc toward 500 U$-D
                drawArc(
                  brush = Brush.sweepGradient(
                    listOf(colors.cyanNeon, colors.emeraldCredit, colors.goldPrimary, colors.cyanNeon),
                  ),
                  startAngle = -90f,
                  sweepAngle = (360f * internalGoalRatio).coerceAtLeast(18f),
                  useCenter = false,
                  topLeft = Offset(pad, pad),
                  size = arcSize,
                  style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
              }

              QrCoin3D(
                size = 94.dp,
                reducedMotion = reducedMotion,
                contentDescriptionText = "Moeda principal QR-COIN",
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "SALDO PRINCIPAL QR-COIN",
              style = MaterialTheme.typography.labelSmall,
              color = colors.goldPrimary,
            )
            AnimatedLongCounter(
              targetValue = ecosystem.wallet.qrCoinBalance,
              reducedMotion = reducedMotion,
              style = MaterialTheme.typography.displayMedium,
              color = colors.textPrimary,
            )
            Text(
              text = "+${ExactEconomyMath.formatInteger(ecosystem.wallet.pendingQrCoin)} em análise",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.cyanNeon,
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Orbiting Secondary Units Strip (U$-D & QR-XP)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(20.dp))
                  .background(colors.voidBackground.copy(alpha = if (colors.isDark) 0.56f else 0.72f))
                  .border(1.dp, colors.emeraldCredit.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                  .clickable { onNavigate("wallet") }
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                UsdUnitEmblem(size = 36.dp, reducedMotion = reducedMotion)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = ExactEconomyMath.formatUsdUnit(ecosystem.wallet.usdUnitMicros),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.emeraldCredit,
                    maxLines = 1,
                  )
                  Text(
                    text = "Meta 500 (${(internalGoalRatio * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                  )
                }
              }

              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(20.dp))
                  .background(colors.voidBackground.copy(alpha = if (colors.isDark) 0.56f else 0.72f))
                  .border(1.dp, colors.cyberPurple.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                  .clickable { onNavigate("levels") }
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                QrXpCrystal(size = 36.dp, reducedMotion = reducedMotion)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  AnimatedLongCounter(
                    targetValue = ecosystem.wallet.qrXpBalance,
                    reducedMotion = reducedMotion,
                    suffix = "QR-XP",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.cyanNeon,
                  )
                  Text(
                    text = "${currentTier.name} • Nv.${currentTier.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      // 3. Smart Orbital Shortcuts (No boxy card grid)
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          OrbitalActionNode(
            label = "Escanear",
            icon = Icons.Filled.QrCodeScanner,
            accent = colors.cyanNeon,
            testTag = "home_quick_scan",
            onClick = { onNavigate("scan") },
          )
          OrbitalActionNode(
            label = "Converter",
            icon = Icons.Filled.CurrencyExchange,
            accent = colors.emeraldCredit,
            testTag = "home_quick_exchange",
            onClick = { onNavigate("exchange") },
          )
          OrbitalActionNode(
            label = "Missões",
            icon = Icons.Filled.Flag,
            accent = colors.goldPrimary,
            testTag = "home_quick_missions",
            onClick = { onNavigate("missions") },
          )
          OrbitalActionNode(
            label = "Indicar",
            icon = Icons.Filled.GroupAdd,
            accent = colors.hyperPink,
            testTag = "home_quick_friends",
            onClick = { onNavigate("friends") },
          )
        }
      }

      // 4. Daily Check-in Energy Ribbon
      item {
        val done = ecosystem.dailyCheckInDone
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
              Brush.horizontalGradient(
                listOf(
                  colors.electricBlue.copy(alpha = if (colors.isDark) 0.28f else 0.14f),
                  colors.cyberPurple.copy(alpha = if (colors.isDark) 0.24f else 0.10f),
                ),
              ),
            )
            .border(1.dp, colors.electricBlue.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
            .clickable(enabled = !done) {
              if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onDailyCheckIn()
            }
            .testTag("home_daily_checkin")
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.LocalFireDepartment,
              contentDescription = null,
              tint = if (done) colors.emeraldCredit else colors.goldPrimary,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = if (done) "Check-in de hoje concluído" else "Check-in Diário • Sequência ${ecosystem.profile.dailyStreakDays}d",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
              )
              Text(
                text = if (done) "+120 QR-XP registrados" else "Toque para receber +120 QR-XP",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )
            }
          }
          if (!done) {
            Surface(
              shape = RoundedCornerShape(50),
              color = colors.goldPrimary,
            ) {
              Text(
                text = "+120 QR-XP",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF080A14),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      // 5. Featured Campaign Banner
      item {
        val highlight = ecosystem.rewards.firstOrNull()
        if (highlight != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(26.dp))
              .clickable { onNavigate("rewards") }
              .testTag("home_featured_campaign"),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_store_banner),
              contentDescription = "Campanha em destaque",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            )
            Box(
              modifier = Modifier
                .matchParentSize()
                .background(
                  Brush.horizontalGradient(
                    listOf(
                      Color(0xE6080A14),
                      Color(0x99080A14),
                      Color(0x33080A14),
                    ),
                  ),
                )
                .padding(18.dp),
            ) {
              Column(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = colors.emeraldCredit.copy(alpha = 0.22f),
                  border = androidx.compose.foundation.BorderStroke(1.dp, colors.emeraldCredit),
                ) {
                  Text(
                    text = highlight.benefitBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldCredit,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                  )
                }
                Text(
                  text = highlight.title,
                  style = MaterialTheme.typography.titleLarge,
                  color = Color.White,
                )
                Text(
                  text = "${highlight.origin.label} • ${highlight.validityLabel}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFFD0D8F5),
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Ver recompensas",
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd),
              )
            }
          }
        }
      }

      // 6. Recent Activity Timeline Stream (Open timeline aesthetic, not card stack)
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Fluxo Recente",
              style = MaterialTheme.typography.titleLarge,
              color = colors.textPrimary,
            )
            TextButton(
              onClick = { onNavigate("history") },
              modifier = Modifier.testTag("home_view_history"),
            ) {
              Text("Histórico Fiscal", color = colors.cyanNeon)
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          ecosystem.ledger.take(4).forEachIndexed { idx, entry ->
            val accent = when (entry.unit) {
              CurrencyUnit.QR_COIN -> colors.goldPrimary
              CurrencyUnit.USD_UNIT -> colors.emeraldCredit
              CurrencyUnit.QR_XP -> colors.cyanNeon
            }
            val valueStr = when (entry.unit) {
              CurrencyUnit.QR_COIN -> "+${ExactEconomyMath.formatInteger(entry.amountRaw)} QR-COIN"
              CurrencyUnit.USD_UNIT -> "+${ExactEconomyMath.formatUsdUnit(entry.amountRaw)}"
              CurrencyUnit.QR_XP -> "+${ExactEconomyMath.formatInteger(entry.amountRaw)} QR-XP"
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                  modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(accent),
                )
                if (idx < 3) {
                  Box(
                    modifier = Modifier
                      .width(2.dp)
                      .height(26.dp)
                      .background(colors.glassBorder),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${entry.subtitle} • ${entry.timestampLabel}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (entry.direction == LedgerDirection.CREDIT) valueStr else "-$valueStr",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OrbitalActionNode(
  label: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  Column(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .testTag(testTag)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .size(56.dp)
        .clip(CircleShape)
        .background(
          Brush.radialGradient(
            listOf(accent.copy(alpha = 0.24f), colors.deepSurface),
          ),
        )
        .border(1.2.dp, accent.copy(alpha = 0.6f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = accent,
        modifier = Modifier.size(24.dp),
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = colors.textPrimary,
    )
  }
}
