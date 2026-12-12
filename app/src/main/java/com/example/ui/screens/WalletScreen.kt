package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.demo.DemoEcosystemState
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.EconomicConstants
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.LedgerDirection
import com.example.ui.components.AnimatedLongCounter
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCoin3D
import com.example.ui.components.QrXpCrystal
import com.example.ui.components.UsdUnitEmblem
import com.example.ui.theme.QrCashThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletScreen(
  ecosystem: DemoEcosystemState,
  reducedMotion: Boolean,
  onNavigate: (String) -> Unit,
  contentPadding: PaddingValues,
  pendingOutboxCount: Int = 0,
  isSyncing: Boolean = false,
  onSyncWallet: () -> Unit = {},
) {
  val colors = QrCashThemeTokens.colors
  var selectedUnitFilter by remember { mutableStateOf<CurrencyUnit?>(null) }
  var showUnlockPreview by remember { mutableStateOf(false) }
  var showRuleDetails by remember { mutableStateOf(false) }

  val wallet = ecosystem.wallet
  val goalMicros = EconomicConstants.INTERNAL_GOAL_USD_MICROS
  val remainingMicros = (goalMicros - wallet.usdUnitMicros).coerceAtLeast(0L)
  val progress = ExactEconomyMath.internalGoalProgressRatio(wallet.usdUnitMicros)
  val filteredLedger = ecosystem.ledger.filter { selectedUnitFilter == null || it.unit == selectedUnitFilter }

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
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.padding(end = 8.dp)) {
            Text(
              text = "QR WALLET",
              style = MaterialTheme.typography.headlineLarge,
              color = colors.textPrimary,
            )
            Text(
              text = if (ecosystem.isDemoMode) {
                "Carteira Digital • Cache Local"
              } else {
                "Carteira Digital • Sincronizada"
              },
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
          }

          Surface(
            onClick = { if (!isSyncing) onSyncWallet() },
            shape = RoundedCornerShape(50),
            color = colors.deepSurface.copy(alpha = 0.85f),
            border = BorderStroke(
              1.dp,
              if (pendingOutboxCount > 0) colors.goldPrimary.copy(alpha = 0.55f) else colors.cyanNeon.copy(alpha = 0.45f),
            ),
            modifier = Modifier
              .align(Alignment.CenterVertically)
              .minimumInteractiveComponentSize()
              .testTag("wallet_sync_btn"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (isSyncing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = colors.cyanNeon,
                )
              } else {
                Icon(
                  imageVector = Icons.Filled.Sync,
                  contentDescription = "Sincronizar carteira e extrato",
                  tint = if (pendingOutboxCount > 0) colors.goldPrimary else colors.cyanNeon,
                  modifier = Modifier.size(16.dp),
                )
              }
              Text(
                text = if (pendingOutboxCount > 0) "Sincronizar ($pendingOutboxCount)" else "Sincronizar",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }

      // Luxury 3-Currency Vault Showcase
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
              Brush.linearGradient(
                listOf(
                  colors.deepSurface,
                  colors.cyberPurple.copy(alpha = if (colors.isDark) 0.28f else 0.12f),
                  colors.deepSurface,
                ),
              ),
            )
            .border(1.dp, colors.emeraldCredit.copy(alpha = 0.4f), RoundedCornerShape(30.dp))
            .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // U$-D Internal Economy Unit + Responsive Rule Version Button
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .align(Alignment.CenterVertically)
                  .padding(end = 8.dp),
              ) {
                UsdUnitEmblem(size = 54.dp, reducedMotion = reducedMotion)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text(
                    text = "CRÉDITOS U\$-D",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldCredit,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = ExactEconomyMath.formatUsdUnit(wallet.usdUnitMicros),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Surface(
                onClick = { showRuleDetails = true },
                shape = RoundedCornerShape(50),
                color = colors.voidBackground.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, colors.glassBorder),
                modifier = Modifier
                  .align(Alignment.CenterVertically)
                  .minimumInteractiveComponentSize()
                  .testTag("wallet_rule_version_btn"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Detalhes da regra ${wallet.ruleVersion}",
                    tint = colors.cyanNeon,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Regra ${wallet.ruleVersion}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            // QR-COIN & QR-XP Side-by-Side
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(18.dp))
                  .background(colors.voidBackground.copy(alpha = if (colors.isDark) 0.55f else 0.72f))
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                QrCoin3D(size = 38.dp, reducedMotion = reducedMotion)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("QR-COIN", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
                  AnimatedLongCounter(
                    targetValue = wallet.qrCoinBalance,
                    reducedMotion = reducedMotion,
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
              }

              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(18.dp))
                  .background(colors.voidBackground.copy(alpha = if (colors.isDark) 0.55f else 0.72f))
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                QrXpCrystal(size = 38.dp, reducedMotion = reducedMotion)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("QR-XP", style = MaterialTheme.typography.labelSmall, color = colors.cyanNeon)
                  AnimatedLongCounter(
                    targetValue = wallet.qrXpBalance,
                    reducedMotion = reducedMotion,
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
              }
            }
          }
        }
      }

      // Action Shortcuts: Exchange & Fiscal History
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Button(
            onClick = { onNavigate("exchange") },
            modifier = Modifier
              .weight(1f)
              .height(52.dp)
              .testTag("wallet_exchange_btn"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldCredit, contentColor = Color(0xFF061614)),
          ) {
            Icon(Icons.Filled.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Converter", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
          }

          OutlinedButton(
            onClick = { onNavigate("history") },
            modifier = Modifier
              .weight(1f)
              .height(52.dp)
              .testTag("wallet_history_btn"),
            shape = RoundedCornerShape(18.dp),
          ) {
            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Notas Fiscais", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
      }

      // 500 U$-D Internal Milestone Module (No real-money withdrawals or PIX; U$-D used in QR Store)
      item {
        GlassVaultSurface(accentColor = if (wallet.hasReachedInternalGoal) colors.emeraldCredit else colors.goldPrimary) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (wallet.hasReachedInternalGoal) Icons.Filled.LockOpen else Icons.Filled.Lock,
                contentDescription = null,
                tint = colors.goldPrimary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = "Marco Interno da Carteira",
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "Meta: 500 U\$-D (uso interno)",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.goldPrimary,
                  maxLines = 1,
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(50),
              color = colors.emeraldCredit.copy(alpha = 0.16f),
              border = BorderStroke(1.dp, colors.emeraldCredit.copy(alpha = 0.45f)),
            ) {
              Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = colors.emeraldCredit,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(50)),
            color = colors.emeraldCredit,
            trackColor = colors.voidBackground.copy(alpha = 0.6f),
          )
          Spacer(modifier = Modifier.height(12.dp))

          // Balanced 2-column metric strip preventing mid-phrase wrapping
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackMetrics = maxWidth < 260.dp
            if (stackMetrics) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InternalGoalMetricPill(
                  label = "Acumulado",
                  value = ExactEconomyMath.formatUsdUnit(wallet.usdUnitMicros),
                  accent = colors.emeraldCredit,
                  modifier = Modifier.fillMaxWidth(),
                )
                InternalGoalMetricPill(
                  label = "Faltam",
                  value = ExactEconomyMath.formatUsdUnit(remainingMicros),
                  accent = colors.textPrimary,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                InternalGoalMetricPill(
                  label = "Acumulado",
                  value = ExactEconomyMath.formatUsdUnit(wallet.usdUnitMicros),
                  accent = colors.emeraldCredit,
                  modifier = Modifier.weight(1f),
                )
                InternalGoalMetricPill(
                  label = "Faltam",
                  value = ExactEconomyMath.formatUsdUnit(remainingMicros),
                  accent = colors.textPrimary,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Economia virtual exclusivamente interna: U\$-D é a moeda própria do jogo (sem equivalência em dinheiro real, saques ou PIX) e pode ser utilizada na QR Store. A finalidade oficial do marco de 500 U\$-D aguarda definição da gestão do produto.",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onNavigate("store") },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("wallet_open_store_btn"),
              shape = RoundedCornerShape(16.dp),
              colors = ButtonDefaults.buttonColors(containerColor = colors.goldPrimary, contentColor = Color(0xFF080A14)),
            ) {
              Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "QR Store",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = { showUnlockPreview = true },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("wallet_unlock_preview_btn"),
              shape = RoundedCornerShape(16.dp),
            ) {
              Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Sobre a Meta",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Ledger Filters & Entries
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Extrato Completo",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedUnitFilter == null,
              onClick = { selectedUnitFilter = null },
              label = { Text("Todos") },
            )
            FilterChip(
              selected = selectedUnitFilter == CurrencyUnit.QR_COIN,
              onClick = { selectedUnitFilter = CurrencyUnit.QR_COIN },
              label = { Text("QR-COIN") },
            )
            FilterChip(
              selected = selectedUnitFilter == CurrencyUnit.USD_UNIT,
              onClick = { selectedUnitFilter = CurrencyUnit.USD_UNIT },
              label = { Text("U\$-D") },
            )
            FilterChip(
              selected = selectedUnitFilter == CurrencyUnit.QR_XP,
              onClick = { selectedUnitFilter = CurrencyUnit.QR_XP },
              label = { Text("QR-XP") },
            )
          }
        }
      }

      items(filteredLedger, key = { it.id }) { entry ->
        val accent = when (entry.unit) {
          CurrencyUnit.QR_COIN -> colors.goldPrimary
          CurrencyUnit.USD_UNIT -> colors.emeraldCredit
          CurrencyUnit.QR_XP -> colors.cyanNeon
        }
        val formattedAmount = when (entry.unit) {
          CurrencyUnit.QR_COIN -> "${ExactEconomyMath.formatInteger(entry.amountRaw)} QR-COIN"
          CurrencyUnit.USD_UNIT -> ExactEconomyMath.formatUsdUnit(entry.amountRaw)
          CurrencyUnit.QR_XP -> "${ExactEconomyMath.formatInteger(entry.amountRaw)} QR-XP"
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.deepSurface.copy(alpha = 0.72f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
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
            text = if (entry.direction == LedgerDirection.CREDIT) "+$formattedAmount" else "-$formattedAmount",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
          )
        }
      }
    }

    // Special Wallet Unlock Preview Animation Modal
    AnimatedVisibility(
      visible = showUnlockPreview,
      enter = fadeIn() + scaleIn(initialScale = 0.9f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { showUnlockPreview = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier.widthIn(max = 440.dp),
          accentColor = colors.emeraldCredit,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            UsdUnitEmblem(size = 96.dp, reducedMotion = reducedMotion)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
              text = "MARCO INTERNO DA CARTEIRA",
              style = MaterialTheme.typography.labelLarge,
              color = colors.emeraldCredit,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Meta de 500 U\$-D",
              style = MaterialTheme.typography.headlineMedium,
              color = colors.textPrimary,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "U\$-D é a moeda virtual exclusiva do QR Cash Game, obtida por conversão de QR-COIN e indicações qualificadas, utilizada para adquirir itens na QR Store. Não há saques financeiros ou conversão em dinheiro real; o propósito oficial da meta de 500 U\$-D está reservado para definição da gestão do produto.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
              onClick = { showUnlockPreview = false },
              modifier = Modifier.testTag("wallet_unlock_preview_close"),
            ) {
              Text("Entendi")
            }
          }
        }
      }
    }

    // Active Economic Rule Version Details Modal
    AnimatedVisibility(
      visible = showRuleDetails,
      enter = fadeIn() + scaleIn(initialScale = 0.92f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { showRuleDetails = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier.widthIn(max = 460.dp),
          accentColor = colors.cyanNeon,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "REGRAS VIGENTES • VERSÃO ${wallet.ruleVersion}",
              style = MaterialTheme.typography.labelLarge,
              color = colors.cyanNeon,
            )
            Text(
              text = "Economia Virtual Interna",
              style = MaterialTheme.typography.headlineSmall,
              color = colors.textPrimary,
            )
            Text(
              text = "• QR-COIN: moeda de acumulação (2% de cashback de referência nas notas elegíveis).\n" +
                "• Conversão vigente: 100.000 QR-COIN = 1 U\$-D.\n" +
                "• U\$-D: moeda própria do jogo (sem equivalência em dinheiro real), usada na QR Store; indicação qualificada concede 5 U\$-D.\n" +
                "• Marco interno de 500 U\$-D: objetivo preservado aguardando definição oficial de benefícios internos.\n" +
                "• QR-XP: pontuação exclusiva de experiência, níveis, missões e conquistas (não usada na QR Store).",
              style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
              color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
              onClick = { showRuleDetails = false },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("wallet_rule_details_close"),
            ) {
              Text("Fechar")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InternalGoalMetricPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val colors = QrCashThemeTokens.colors
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(colors.voidBackground.copy(alpha = if (colors.isDark) 0.52f else 0.75f))
      .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.textSecondary,
      maxLines = 1,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = accent,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
