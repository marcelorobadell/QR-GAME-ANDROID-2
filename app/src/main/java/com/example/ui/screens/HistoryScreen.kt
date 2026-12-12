package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalEcosystemState
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.ReceiptStatus
import com.example.ui.components.GlassVaultSurface
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun HistoryScreen(
  ecosystem: LocalEcosystemState,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  var searchQuery by remember { mutableStateOf("") }
  var selectedStatus by remember { mutableStateOf<ReceiptStatus?>(null) }
  var sortByHighestValue by remember { mutableStateOf(false) }

  val filteredReceipts = ecosystem.receipts
    .filter { receipt ->
      val matchesStatus = selectedStatus == null || receipt.status == selectedStatus
      val matchesQuery = searchQuery.isBlank() ||
        receipt.merchantName.contains(searchQuery, ignoreCase = true) ||
        receipt.accessKey.contains(searchQuery)
      matchesStatus && matchesQuery
    }
    .let { list ->
      if (sortByHighestValue) list.sortedByDescending { it.purchaseAmountCents } else list
    }

  val totalPurchaseCents = ecosystem.receipts
    .filter { it.status == ReceiptStatus.VALIDATED }
    .sumOf { it.purchaseAmountCents }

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
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
          }
          Text("QR HISTORY", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
      }

      // Summary telemetry banner
      item {
        GlassVaultSurface(accentColor = colors.cyanNeon) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text("NOTAS VALIDADAS", style = MaterialTheme.typography.labelSmall, color = colors.cyanNeon)
              Text("${ecosystem.receipts.count { it.status == ReceiptStatus.VALIDATED }} documentos", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("VOLUME VALIDADO", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
              Text(ExactEconomyMath.formatBrlFromCents(totalPurchaseCents), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            }
          }
        }
      }

      // Search & Filters
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Buscar estabelecimento ou chave...") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("history_search_input"),
          )

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedStatus == null,
              onClick = { selectedStatus = null },
              label = { Text("Todas") },
            )
            ReceiptStatus.entries.forEach { st ->
              FilterChip(
                selected = selectedStatus == st,
                onClick = { selectedStatus = st },
                label = { Text(st.label) },
              )
            }
            FilterChip(
              selected = sortByHighestValue,
              onClick = { sortByHighestValue = !sortByHighestValue },
              label = { Text(if (sortByHighestValue) "Maior Valor" else "Mais Recentes") },
            )
          }
        }
      }

      // Refined visual timeline (not stacked uniform cards)
      itemsIndexed(filteredReceipts, key = { _, r -> r.id }) { idx, receipt ->
        val statusColor = when (receipt.status) {
          ReceiptStatus.VALIDATED -> colors.emeraldCredit
          ReceiptStatus.PENDING -> colors.goldPrimary
          ReceiptStatus.REJECTED -> colors.dangerCoral
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 8.dp),
          ) {
            Box(
              modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(statusColor),
            )
            if (idx < filteredReceipts.lastIndex) {
              Box(
                modifier = Modifier
                  .width(2.dp)
                  .height(78.dp)
                  .background(colors.glassBorder),
              )
            }
          }

          Spacer(modifier = Modifier.width(14.dp))

          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(20.dp))
              .background(colors.deepSurface.copy(alpha = 0.72f))
              .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
              .padding(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = receipt.merchantName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.16f),
              ) {
                Text(
                  text = receipt.status.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = statusColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "${receipt.merchantCategory} • UF ${receipt.uf} • ${receipt.issuedAtLabel}",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Compra: ${ExactEconomyMath.formatBrlFromCents(receipt.purchaseAmountCents)}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
              )
              Text(
                text = if (receipt.qrCoinAwarded > 0L) "+${ExactEconomyMath.formatInteger(receipt.qrCoinAwarded)} QR-COIN" else "0 QR-COIN",
                style = MaterialTheme.typography.labelLarge,
                color = if (receipt.qrCoinAwarded > 0L) colors.goldPrimary else colors.textSecondary,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "Chave: ${receipt.accessKey.take(16)}...${receipt.accessKey.takeLast(6)}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
              modifier = Modifier.padding(top = 4.dp),
            )
            receipt.rejectionReason?.let { reason ->
              Text(
                text = "Motivo: $reason",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.dangerCoral,
                modifier = Modifier.padding(top = 4.dp),
              )
            }
          }
        }
      }
    }
  }
}
