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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Storefront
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
import com.example.ui.components.MvpAdBanner
import com.example.data.local.LocalEcosystemState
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
  ecosystem: LocalEcosystemState,
  adMobState: AdMobModuleState = AdMobModuleState(),
  reducedMotion: Boolean,
  onNavigate: (String) -> Unit,
  onGrantUmpConsent: () -> Unit = {},
  onSimulateRewardedAd: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val rewardedConfig = adMobState.configs[AdFormat.REWARDED]
  val bannerConfig = adMobState.configs[AdFormat.BANNER]

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 760.dp),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item {
        Column {
          Text("RECOMPENSAS", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
          Text("Campanhas Locais, Benefícios & QR Store", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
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
      if (rewardedConfig?.enabled == true && (!adMobState.canLoadAds || adMobState.privacyOptionsRequired)) {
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
              text = "Gerencie suas preferências de publicidade na plataforma de privacidade do Google. A escolha não impede o uso das outras funções.",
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
              Text("Opções de privacidade dos anúncios", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Voluntary rewarded format (QR-XP ONLY).
      if (rewardedConfig?.enabled == true) item {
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
            text = "Assista a um anúncio e, se concluir a recompensa, receba +${rewardedConfig?.rewardAmount ?: 80L} QR-XP",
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
            !adMobState.canLoadAds -> "Publicidade indisponível no momento"
            adMobState.isFullscreenAdActive -> "Anúncio em andamento"
            adMobState.todayRewardedCount >= adMobState.rewardedDailyCap -> "Limite diário atingido"
            cooldownSec > 0L -> "Próximo anúncio em ${cooldownSec}s"
            else -> "Assistir anúncio (+${rewardedConfig?.rewardAmount ?: 80L} QR-XP)"
          }
          Button(
            onClick = onSimulateRewardedAd,
            enabled = adMobState.canLoadAds && !adMobState.isFullscreenAdActive &&
              cooldownSec == 0L && adMobState.todayRewardedCount < adMobState.rewardedDailyCap,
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

    }
    // Separate fixed banner from scrolling content and the navigation bar.
    if (adMobState.canLoadAds && bannerConfig?.enabled == true && !adMobState.isFullscreenAdActive) {
      MvpAdBanner(bannerConfig.adUnitId)
    }
  }
}

@Composable
fun StoreScreen(
  ecosystem: LocalEcosystemState,
  reducedMotion: Boolean = false,
  onUnlockProduct: (String) -> Unit,
  onEquipProduct: (String) -> Unit = {},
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
          text = "Compras na QR Store utilizam exclusivamente créditos virtuais U\$-D (moeda própria do jogo, sem equivalência em dinheiro real) e ficam salvas no inventário local. QR-XP é preservado apenas para níveis e progressão.",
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
          }
          Spacer(modifier = Modifier.width(12.dp))
          if (item.isUnlocked) {
            if (item.isEquipped) {
              Surface(shape = RoundedCornerShape(50), color = colors.emeraldCredit.copy(alpha = 0.2f)) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.emeraldCredit, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Aplicado",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldCredit,
                  )
                }
              }
            } else {
              OutlinedButton(
                onClick = { onEquipProduct(item.id) },
                modifier = Modifier.testTag("store_equip_${item.id}"),
              ) {
                Text("Aplicar", color = accent)
              }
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
