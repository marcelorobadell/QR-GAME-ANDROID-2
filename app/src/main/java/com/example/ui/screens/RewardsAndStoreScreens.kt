package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.demo.DemoEcosystemState
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdMobModuleState
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.StoreCategory
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrXpCrystal
import com.example.ui.components.UsdUnitEmblem
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun RewardsScreen(
  ecosystem: DemoEcosystemState,
  adMobState: AdMobModuleState = AdMobModuleState(),
  isSyncing: Boolean = false,
  reducedMotion: Boolean,
  onNavigate: (String) -> Unit,
  onGrantUmpConsent: () -> Unit = {},
  onSimulateRewardedAd: () -> Unit,
  onSyncCatalog: () -> Unit = {},
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val rewardedConfig = adMobState.configs[AdFormat.REWARDED]
  val bannerConfig = adMobState.configs[AdFormat.BANNER]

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
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("RECOMPENSAS", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Text("Campanhas, Benefícios & Loja Interna", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
          }
          Spacer(modifier = Modifier.width(12.dp))
          OutlinedButton(
            onClick = onSyncCatalog,
            enabled = !isSyncing,
            modifier = Modifier.testTag("rewards_sync_btn"),
            border = BorderStroke(1.dp, colors.cyanNeon.copy(alpha = 0.6f)),
          ) {
            Icon(Icons.Filled.Sync, contentDescription = "Sincronizar catálogo", tint = colors.cyanNeon, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isSyncing) "..." else "Sincronizar", color = colors.cyanNeon)
          }
        }
      }

      // Portal to QR Store
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable { onNavigate("store") }
            .testTag("rewards_open_store_btn"),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_store_banner),
            contentDescription = "Abrir QR Store",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp),
          )
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(
                Brush.horizontalGradient(listOf(Color(0xEB080A14), Color(0x88080A14))),
              )
              .padding(18.dp),
          ) {
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Storefront, contentDescription = null, tint = colors.goldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("QR STORE (CATÁLOGO EXPANSÍVEL)", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text("Temas, Molduras & Efeitos", style = MaterialTheme.typography.titleLarge, color = Color.White)
              Text("Adquira itens virtuais com seus U\$-D", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD6E0FF))
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Ir para Loja",
              tint = Color.White,
              modifier = Modifier.align(Alignment.CenterEnd),
            )
          }
        }
      }

      // UMP Privacy Consent Gate (Phase 10 AdMob compliance)
      if (!adMobState.canLoadAds) {
        item {
          GlassVaultSurface(
            accentColor = colors.goldPrimary,
            modifier = Modifier.testTag("rewards_ump_consent_card"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = colors.goldPrimary)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "PRIVACIDADE & CONSENTIMENTO (UMP)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.goldPrimary,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Antes de carregar formatos de anúncio, confirme suas preferências de privacidade conforme políticas Google AdMob / UMP.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = onGrantUmpConsent,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rewards_ump_confirm_btn"),
              colors = ButtonDefaults.buttonColors(containerColor = colors.goldPrimary, contentColor = Color(0xFF080A14)),
            ) {
              Text("Confirmar Consentimento UMP", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // AdMob Compliant Rewarded Module (QR-XP ONLY)
      item {
        GlassVaultSurface(accentColor = colors.cyberPurple) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(50),
              color = colors.cyberPurple.copy(alpha = 0.22f),
              border = BorderStroke(1.dp, colors.cyberPurple),
            ) {
              Text(
                text = "PUBLICIDADE • RECOMPENSA QR-XP",
                style = MaterialTheme.typography.labelSmall,
                color = colors.cyanNeon,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            QrXpCrystal(size = 34.dp, reducedMotion = reducedMotion)
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Oferta disponível: assista ao vídeo e receba +${rewardedConfig?.rewardAmount ?: 80L} QR-XP",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Recompensa interna exclusiva em QR-XP (sem vínculo com U$-D). Cota hoje: ${adMobState.todayRewardedCount}/${adMobState.rewardedDailyCap} • ${adMobState.environment.label}.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(12.dp))
          val cooldownSec = adMobState.rewardedCooldownRemainingSec
          val buttonLabel = when {
            !adMobState.canLoadAds -> "Confirme o Consentimento UMP acima"
            cooldownSec > 0L -> "Cooldown ativo • aguarde ${cooldownSec}s"
            else -> "Assistir Vídeo Recompensado (+${rewardedConfig?.rewardAmount ?: 80L} QR-XP)"
          }
          Button(
            onClick = onSimulateRewardedAd,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rewards_simulate_ad_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = colors.cyberPurple, contentColor = Color.White),
          ) {
            Icon(Icons.Filled.PlayCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(buttonLabel, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        Text("Campanhas & Oportunidades", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
      }

      items(ecosystem.rewards, key = { it.id }) { offer ->
        GlassVaultSurface(accentColor = colors.emeraldCredit) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(offer.origin.label, style = MaterialTheme.typography.labelSmall, color = colors.cyanNeon)
            Surface(shape = RoundedCornerShape(50), color = colors.emeraldCredit.copy(alpha = 0.2f)) {
              Text(
                text = offer.benefitBadge,
                style = MaterialTheme.typography.labelSmall,
                color = colors.emeraldCredit,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(offer.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Text("Parceiro: ${offer.partnerName}", style = MaterialTheme.typography.bodyMedium, color = colors.goldPrimary)
          Spacer(modifier = Modifier.height(4.dp))
          Text("Elegibilidade: ${offer.eligibilityRule}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
          Text(offer.validityLabel, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, modifier = Modifier.padding(top = 4.dp))
        }
      }

      // Sponsored Native Ad Card + Modular Banner Slot Indicator
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.deepSurface.copy(alpha = 0.55f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(20.dp))
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(shape = RoundedCornerShape(6.dp), color = colors.goldPrimary.copy(alpha = 0.2f)) {
                Text("Publicidade", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
              }
              Text(
                text = if (adMobState.canLoadAds && bannerConfig?.enabled == true) "Slot Teste Ativo" else "Aguardando UMP",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Espaço patrocinado integrado para ofertas e campanhas de parceiros.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
          }
        }
      }
    }
  }
}

@Composable
fun StoreScreen(
  ecosystem: DemoEcosystemState,
  reducedMotion: Boolean = false,
  isSyncing: Boolean = false,
  onUnlockProduct: (String) -> Unit,
  onSyncStore: () -> Unit = {},
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  var selectedCat by remember { mutableStateOf<StoreCategory?>(null) }
  val products = ecosystem.storeProducts.filter { selectedCat == null || it.category == selectedCat }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("store_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
          }
          Text("QR STORE", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onSyncStore,
            enabled = !isSyncing,
            modifier = Modifier.testTag("store_sync_btn"),
          ) {
            Icon(Icons.Filled.Sync, contentDescription = "Sincronizar QR Store", tint = colors.emeraldCredit)
          }
          UsdUnitEmblem(size = 26.dp, reducedMotion = reducedMotion)
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = ExactEconomyMath.formatUsdUnit(ecosystem.wallet.usdUnitMicros),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.emeraldCredit,
            modifier = Modifier.testTag("store_usd_balance"),
          )
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.emeraldCredit.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, colors.emeraldCredit.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Compras na QR Store utilizam exclusivamente créditos virtuais U\$-D (preços demonstrativos sujeitos à aprovação da gestão do produto). QR-XP é exclusivo para níveis e progressão.",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text("Todos") })
        StoreCategory.entries.forEach { cat ->
          FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat.label) })
        }
      }
    }

    items(products, key = { it.id }) { item ->
      val accent = Color(item.accentHex)
      val canAfford = ecosystem.wallet.usdUnitMicros >= item.priceUsdMicros
      GlassVaultSurface(accentColor = accent) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(item.category.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
            Text(item.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(item.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            if (item.isDemoPrice) {
              Text(
                text = "Valor demonstrativo em U\$-D",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          if (item.isUnlocked) {
            Surface(shape = RoundedCornerShape(50), color = colors.emeraldCredit.copy(alpha = 0.2f)) {
              Text(
                text = "Adquirido",
                style = MaterialTheme.typography.labelSmall,
                color = colors.emeraldCredit,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          } else {
            Button(
              onClick = { onUnlockProduct(item.id) },
              modifier = Modifier.testTag("store_unlock_${item.id}"),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (canAfford) accent else colors.deepSurface,
                contentColor = if (canAfford) Color(0xFF080A14) else colors.textSecondary,
              ),
            ) {
              Text(ExactEconomyMath.formatUsdUnit(item.priceUsdMicros), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
