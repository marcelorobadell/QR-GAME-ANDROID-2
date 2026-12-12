package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalEcosystemState
import com.example.domain.model.ExactEconomyMath
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCoin3D
import com.example.ui.components.UsdUnitEmblem
import com.example.ui.theme.QrCashThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ExchangeScreen(
  ecosystem: LocalEcosystemState,
  reducedMotion: Boolean,
  hapticsEnabled: Boolean,
  onConvert: (Long, (Boolean) -> Unit) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val haptics = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  var amountInput by remember { mutableStateOf("100000") }
  var isMorphing by remember { mutableStateOf(false) }

  val parsedAmount = amountInput.toLongOrNull() ?: 0L
  val previewMicros = ExactEconomyMath.convertQrCoinToUsdMicros(parsedAmount)
  val canConvert = parsedAmount in 100L..ecosystem.wallet.qrCoinBalance && previewMicros > 0L

  val morphScale by animateFloatAsState(
    targetValue = if (isMorphing && !reducedMotion) 1.24f else 1f,
    animationSpec = tween(420, easing = FastOutSlowInEasing),
    label = "morph_scale",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("exchange_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
          }
          Text("QR EXCHANGE", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
      }

      // Coin-to-Unit Visual Conversion Chamber
      item {
        GlassVaultSurface(accentColor = colors.emeraldCredit) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              QrCoin3D(
                size = 76.dp,
                reducedMotion = reducedMotion,
                modifier = Modifier.alpha(if (isMorphing) 0.45f else 1f),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text("QR-COIN", style = MaterialTheme.typography.labelLarge, color = colors.goldPrimary)
            }

            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Converter para",
              tint = if (isMorphing) colors.emeraldCredit else colors.cyanNeon,
              modifier = Modifier.scale(morphScale),
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              UsdUnitEmblem(
                size = 76.dp,
                reducedMotion = reducedMotion,
                modifier = Modifier.scale(morphScale),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text("U\$-D", style = MaterialTheme.typography.labelLarge, color = colors.emeraldCredit)
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          Text(
            text = "Disponível: ${ExactEconomyMath.formatInteger(ecosystem.wallet.qrCoinBalance)} QR-COIN",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Text(
            text = "Taxa vigente: 100.000 QR-COIN = 1,00 U\$-D",
            style = MaterialTheme.typography.labelLarge,
            color = colors.cyanNeon,
          )

          Spacer(modifier = Modifier.height(12.dp))

          OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = it.filter(Char::isDigit).take(10) },
            label = { Text("Quantidade de QR-COIN") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("exchange_amount_input"),
          )

          Spacer(modifier = Modifier.height(10.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "100k" to 100_000L,
              "250k" to 250_000L,
              "500k" to 500_000L,
              "Máx" to ecosystem.wallet.qrCoinBalance,
            ).forEach { (label, value) ->
              FilterChip(
                selected = parsedAmount == value,
                onClick = { amountInput = value.toString() },
                label = { Text(label) },
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.voidBackground.copy(alpha = 0.65f))
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Equivalência estimada:", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text(
              text = ExactEconomyMath.formatUsdUnit(previewMicros),
              style = MaterialTheme.typography.titleLarge,
              color = colors.emeraldCredit,
              fontWeight = FontWeight.Bold,
            )
          }

          Spacer(modifier = Modifier.height(14.dp))

          Button(
            onClick = {
              scope.launch {
                isMorphing = true
                delay(420)
                onConvert(parsedAmount) { ok ->
                  isMorphing = false
                  if (ok && hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  }
                }
              }
            },
            enabled = canConvert && !isMorphing,
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("exchange_confirm_btn"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldCredit, contentColor = Color(0xFF061614)),
          ) {
            Text(
              text = if (isMorphing) "Convertendo..." else "Confirmar Conversão",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          AnimatedVisibility(visible = parsedAmount > ecosystem.wallet.qrCoinBalance) {
            Text(
              text = "Saldo insuficiente de QR-COIN.",
              style = MaterialTheme.typography.labelLarge,
              color = colors.dangerCoral,
              modifier = Modifier.padding(top = 8.dp),
            )
          }
        }
      }

      item {
        Text(
          text = "Histórico de Conversões",
          style = MaterialTheme.typography.titleLarge,
          color = colors.textPrimary,
        )
      }

      items(ecosystem.conversions, key = { it.id }) { item ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.deepSurface.copy(alpha = 0.72f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "${ExactEconomyMath.formatInteger(item.qrCoinSpent)} QR-COIN → ${ExactEconomyMath.formatUsdUnit(item.usdMicrosReceived)}",
              style = MaterialTheme.typography.titleMedium,
              color = colors.textPrimary,
            )
            Text(
              text = "${item.rateLabel} • ${item.timestampLabel}",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
          }
        }
      }
    }
  }
}
