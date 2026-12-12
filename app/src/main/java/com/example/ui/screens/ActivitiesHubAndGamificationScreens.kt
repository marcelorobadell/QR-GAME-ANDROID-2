package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.local.LocalEcosystemState
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.AchievementCategory
import com.example.domain.model.AchievementState
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.MissionCategory
import com.example.domain.model.ReferralStatus
import com.example.domain.referrals.RemoteRegistrationStatus
import com.example.domain.referrals.RemoteSyncPhase
import com.example.ui.components.AnimatedLongCounter
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCodeMatrixArt
import com.example.ui.components.QrLevelEmblem
import com.example.ui.components.QrXpCrystal
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun ActivitiesScreen(
  ecosystem: LocalEcosystemState,
  reducedMotion: Boolean,
  onNavigate: (String) -> Unit,
  onClaimMission: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val currentTier = ecosystem.levels.firstOrNull { it.level == ecosystem.profile.level } ?: ecosystem.levels.first()
  val nextTier = ecosystem.levels.firstOrNull { it.level == ecosystem.profile.level + 1 }
  val xpProgress = if (nextTier != null) {
    val span = (nextTier.minXp - currentTier.minXp).coerceAtLeast(1L)
    ((ecosystem.wallet.qrXpBalance - currentTier.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
  } else {
    1f
  }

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
        Column {
          Text("ATIVIDADES", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
          Text("Progressão, Missões & Comunidade", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
      }

      // Evolution & Level Hero Strip
      item {
        GlassVaultSurface(
          accentColor = Color(currentTier.primaryHex),
          onClick = { onNavigate("levels") },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            QrLevelEmblem(tier = currentTier, size = 68.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "NÍVEL ${String.format(Locale.US, "%02d", currentTier.level)} • ${currentTier.name.uppercase()}",
                style = MaterialTheme.typography.titleLarge,
                color = Color(currentTier.primaryHex),
              )
              AnimatedLongCounter(
                targetValue = ecosystem.wallet.qrXpBalance,
                reducedMotion = reducedMotion,
                suffix = "QR-XP",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
              )
              Spacer(modifier = Modifier.height(8.dp))
              LinearProgressIndicator(
                progress = { xpProgress },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(50)),
                color = colors.cyanNeon,
                trackColor = colors.voidBackground.copy(alpha = 0.6f),
              )
              if (nextTier != null) {
                Text(
                  text = "Próximo: ${nextTier.name} (${ExactEconomyMath.formatInteger(nextTier.minXp)} QR-XP)",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                  modifier = Modifier.padding(top = 4.dp),
                )
              }
            }
            QrXpCrystal(size = 38.dp, reducedMotion = reducedMotion)
          }
        }
      }

      // Asymmetric Module Portals
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityPortalTile(
              title = "Missões",
              subtitle = "${ecosystem.missions.count { !it.isClaimed }} ativas",
              icon = Icons.Filled.Flag,
              accent = colors.goldPrimary,
              modifier = Modifier.weight(1f),
              testTag = "activities_missions_tile",
              onClick = { onNavigate("missions") },
            )
            ActivityPortalTile(
              title = "Níveis",
              subtitle = "01 Bronze → 10 Supreme",
              icon = Icons.Filled.MilitaryTech,
              accent = colors.cyanNeon,
              modifier = Modifier.weight(1f),
              testTag = "activities_levels_tile",
              onClick = { onNavigate("levels") },
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityPortalTile(
              title = "Conquistas",
              subtitle = "${ecosystem.achievements.count { it.state == AchievementState.COMPLETED }}/${ecosystem.achievements.size} troféus",
              icon = Icons.Filled.EmojiEvents,
              accent = colors.cyberPurple,
              modifier = Modifier.weight(1f),
              testTag = "activities_achievements_tile",
              onClick = { onNavigate("achievements") },
            )
            ActivityPortalTile(
              title = "QR Friends",
              subtitle = "5 U\$-D para indicador e indicado",
              icon = Icons.Filled.GroupAdd,
              accent = colors.emeraldCredit,
              modifier = Modifier.weight(1f),
              testTag = "activities_friends_tile",
              onClick = { onNavigate("friends") },
            )
          }
          ActivityPortalTile(
            title = "Estatísticas & Desempenho",
            subtitle = "Gráficos de cashback, categorias e evolução de QR-XP",
            icon = Icons.Filled.BarChart,
            accent = colors.electricBlue,
            modifier = Modifier.fillMaxWidth(),
            testTag = "activities_stats_tile",
            onClick = { onNavigate("stats") },
          )
        }
      }

      // Highlighted Ready-to-Claim Mission
      item {
        val readyMission = ecosystem.missions.firstOrNull { !it.isClaimed && it.progressCurrent >= it.progressTarget }
        if (readyMission != null) {
          GlassVaultSurface(accentColor = colors.emeraldCredit) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("MISSÃO PRONTA PARA RESGATE", style = MaterialTheme.typography.labelSmall, color = colors.emeraldCredit)
                Text(readyMission.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text("+${readyMission.rewardXp} QR-XP", style = MaterialTheme.typography.bodyMedium, color = colors.cyanNeon)
              }
              Button(
                onClick = { onClaimMission(readyMission.id) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldCredit, contentColor = Color(0xFF061614)),
              ) {
                Text("Coletar", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ActivityPortalTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = QrCashThemeTokens.colors
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(
        Brush.linearGradient(
          listOf(accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f), colors.deepSurface),
        ),
      )
      .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(24.dp))
      .clickable(onClick = onClick)
      .testTag(testTag)
      .padding(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(accent.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = accent)
      }
      Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
  }
}

@Composable
fun MissionsScreen(
  ecosystem: LocalEcosystemState,
  onClaimMission: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  var selectedCategory by remember { mutableStateOf<MissionCategory?>(null) }
  val filtered = ecosystem.missions.filter { selectedCategory == null || it.category == selectedCategory }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("missions_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("QR MISSIONS", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Todas") })
        MissionCategory.entries.forEach { cat ->
          FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
        }
      }
    }

    items(filtered, key = { it.id }) { mission ->
      val ready = mission.progressCurrent >= mission.progressTarget && !mission.isClaimed
      val ratio = (mission.progressCurrent.toFloat() / mission.progressTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
      GlassVaultSurface(accentColor = if (mission.isClaimed) colors.emeraldCredit else colors.goldPrimary) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(shape = RoundedCornerShape(50), color = colors.cyberPurple.copy(alpha = 0.2f)) {
            Text(
              text = mission.category.label,
              style = MaterialTheme.typography.labelSmall,
              color = colors.cyanNeon,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Text("+${mission.rewardXp} QR-XP", style = MaterialTheme.typography.labelLarge, color = colors.cyanNeon)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(mission.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(mission.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { ratio },
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50)),
          color = if (mission.isClaimed) colors.emeraldCredit else colors.goldPrimary,
          trackColor = colors.voidBackground.copy(alpha = 0.6f),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Progresso: ${mission.progressCurrent}/${mission.progressTarget}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
          )
          when {
            mission.isClaimed -> Text("Concluída", style = MaterialTheme.typography.labelLarge, color = colors.emeraldCredit)
            ready -> Button(
              onClick = { onClaimMission(mission.id) },
              modifier = Modifier.testTag("claim_mission_${mission.id}"),
            ) {
              Text("Receber QR-XP")
            }
            else -> Text("Em andamento", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
          }
        }
      }
    }
  }
}

@Composable
fun LevelsScreen(
  ecosystem: LocalEcosystemState,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("levels_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("QR LEVELS", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      Text(
        text = "Trilha de evolução baseada em QR-XP. Níveis representam conquistas e personalização interna, sem vínculo com recrutamento ou promessas financeiras.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
      )
    }

    items(ecosystem.levels, key = { it.level }) { tier ->
      val unlocked = ecosystem.wallet.qrXpBalance >= tier.minXp
      val isCurrent = tier.level == ecosystem.profile.level
      val accent = Color(tier.primaryHex)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(if (isCurrent) accent.copy(alpha = 0.16f) else colors.deepSurface.copy(alpha = 0.78f))
          .border(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (unlocked) accent.copy(alpha = 0.65f) else colors.glassBorder,
            shape = RoundedCornerShape(22.dp),
          )
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        QrLevelEmblem(tier = tier, size = 56.dp, isUnlocked = unlocked)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${String.format(Locale.US, "%02d", tier.level)} • ${tier.name}",
            style = MaterialTheme.typography.titleMedium,
            color = if (unlocked) accent else colors.textSecondary,
          )
          Text(
            text = tier.perkSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
          )
          Text(
            text = "Requisito: ${ExactEconomyMath.formatInteger(tier.minXp)} QR-XP",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
          )
        }
        if (isCurrent) {
          Surface(shape = RoundedCornerShape(50), color = accent) {
            Text(
              text = "ATUAL",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF080A14),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        } else if (!unlocked) {
          Icon(Icons.Filled.Lock, contentDescription = "Bloqueado", tint = colors.textSecondary)
        } else {
          Icon(Icons.Filled.CheckCircle, contentDescription = "Desbloqueado", tint = colors.emeraldCredit)
        }
      }
    }
  }
}

@Composable
fun AchievementsScreen(
  ecosystem: LocalEcosystemState,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  var selectedCat by remember { mutableStateOf<AchievementCategory?>(null) }
  val items = ecosystem.achievements.filter { selectedCat == null || it.category == selectedCat }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("achievements_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("CONQUISTAS", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text("Todas (9 cat.)") })
        AchievementCategory.entries.forEach { cat ->
          FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat.label) })
        }
      }
    }

    items(items, key = { it.id }) { ach ->
      val stateColor = when (ach.state) {
        AchievementState.COMPLETED -> colors.emeraldCredit
        AchievementState.AVAILABLE -> colors.goldPrimary
        AchievementState.LOCKED -> colors.textSecondary
      }
      GlassVaultSurface(accentColor = stateColor) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(stateColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (ach.state == AchievementState.LOCKED) Icons.Filled.Lock else Icons.Filled.EmojiEvents,
              contentDescription = ach.state.label,
              tint = stateColor,
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("${ach.title} • ${ach.category.label}", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(ach.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
              progress = { ach.progressPercent / 100f },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
              color = stateColor,
              trackColor = colors.voidBackground.copy(alpha = 0.5f),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(horizontalAlignment = Alignment.End) {
            Text(ach.state.label, style = MaterialTheme.typography.labelSmall, color = stateColor)
            Text("+${ExactEconomyMath.formatInteger(ach.rewardXp)} QR-XP", style = MaterialTheme.typography.labelLarge, color = colors.cyanNeon)
          }
        }
      }
    }
  }
}

@Composable
fun FriendsScreen(
  ecosystem: LocalEcosystemState,
  onShowFeedback: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
  isSyncingReferrals: Boolean = false,
  onApplyReferralCode: (String) -> Unit = {},
  onSyncNow: () -> Unit = {},
  onRegisterRemotely: (String?) -> Unit = {},
  onRotateKey: () -> Unit = {},
) {
  val colors = QrCashThemeTokens.colors
  val clipboard = LocalClipboardManager.current
  val qualifiedCount = ecosystem.referrals.count { it.status == ReferralStatus.QUALIFIED }
  val pendingCount = ecosystem.referrals.count { it.status == ReferralStatus.PENDING }
  val totalRewardMicros = ecosystem.referrals.sumOf { it.rewardMicros }
  val inviteLink = "https://qrcashgame.app/convite/${ecosystem.profile.referralCode}"
  var referralInput by remember { mutableStateOf("") }

  val isBusySync = isSyncingReferrals || ecosystem.remoteSyncPhase == RemoteSyncPhase.SYNCING
  val isKeyLost = ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.KEY_LOST ||
    (ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED && !ecosystem.hasLocalEcdsaKey)
  val remoteAccent = when {
    isKeyLost || ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.CONFLICT_LEGACY -> colors.dangerCoral
    ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED -> colors.emeraldCredit
    ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.PENDING -> colors.goldPrimary
    else -> colors.cyanNeon
  }
  val lastSyncFormatted = remember(ecosystem.lastReferralSyncEpochMs) {
    if (ecosystem.lastReferralSyncEpochMs > 0L) {
      SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(ecosystem.lastReferralSyncEpochMs))
    } else {
      "Ainda não sincronizado"
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp)
      .testTag("friends_list"),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("friends_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("QR FRIENDS", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.emeraldCredit) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text("5 U\$-D para indicador e indicado", style = MaterialTheme.typography.titleLarge, color = colors.emeraldCredit)
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Sua ID numérica (4 a 8 dígitos) é autenticada no registro global QR Friends com assinatura ECDSA P-256. Indicador e indicado recebem +5 U\$-D cada após confirmação remota, sem exigência de 1ª NFC-e.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(16.dp))
          QrCodeMatrixArt(seedText = ecosystem.profile.referralCode, size = 154.dp)
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = "ID ${ecosystem.profile.referralCode}",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.goldPrimary,
            modifier = Modifier.testTag("friends_my_referral_id"),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = {
              clipboard.setText(AnnotatedString(inviteLink))
              onShowFeedback("Link com ID ${ecosystem.profile.referralCode} copiado!")
            },
            modifier = Modifier.testTag("friends_copy_link_btn"),
          ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copiar Link de Convite")
          }
        }
      }
    }

    // Remote Status, Auth & Sync Card
    item {
      GlassVaultSurface(accentColor = remoteAccent) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = when {
                isKeyLost || ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.CONFLICT_LEGACY -> Icons.Filled.WarningAmber
                ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED -> Icons.Filled.CloudDone
                else -> Icons.Filled.CloudOff
              },
              contentDescription = null,
              tint = remoteAccent,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = if (isKeyLost) RemoteRegistrationStatus.KEY_LOST.label else ecosystem.remoteRegistrationStatus.label,
                style = MaterialTheme.typography.titleMedium,
                color = remoteAccent,
                modifier = Modifier.testTag("friends_remote_status"),
              )
              Text(
                text = "Última sincronização: $lastSyncFormatted",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
              )
            }
          }
        }

        if (!ecosystem.lastReferralSyncError.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = ecosystem.lastReferralSyncError,
            style = MaterialTheme.typography.bodySmall,
            color = colors.goldPrimary,
            modifier = Modifier.testTag("friends_sync_error"),
          )
        }

        if (ecosystem.hasPendingKeyRotation) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Rotação de chave ECDSA em recuperação: chave antiga e nova chave pendente estão preservadas com segurança até confirmação remota.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.goldPrimary,
            modifier = Modifier.testTag("friends_pending_rotation_banner"),
          )
        }

        if (isKeyLost) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Conta restaurada sem a chave ECDSA privada do aparelho original (protegida no Android Keystore). Saldos, notas e histórico locais foram preservados, mas a sincronização remota com esta ID exige o aparelho original.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.dangerCoral,
            modifier = Modifier.testTag("friends_key_lost_banner"),
          )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.NOT_REGISTERED ||
            ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.PENDING
          ) {
            Button(
              onClick = {
                onRegisterRemotely(referralInput.ifBlank { null })
              },
              enabled = !isBusySync,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("friends_register_remote_btn"),
            ) {
              if (isBusySync) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
              }
              Text("Registrar no QR Friends")
            }
          }

          if (ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED && !isKeyLost) {
            Button(
              onClick = onSyncNow,
              enabled = !isBusySync,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("friends_sync_now_btn"),
            ) {
              if (isBusySync) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
              } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sincronizar Agora")
            }

            OutlinedButton(
              onClick = onRotateKey,
              enabled = !isBusySync,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("friends_rotate_key_btn"),
            ) {
              Icon(Icons.Filled.Key, contentDescription = "Rotacionar chave ECDSA", modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Rotacionar Chave")
            }
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassVaultSurface(modifier = Modifier.weight(1f), accentColor = colors.emeraldCredit) {
          Text("CONFIRMADAS", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
          Text("$qualifiedCount", style = MaterialTheme.typography.headlineMedium, color = colors.emeraldCredit)
        }
        GlassVaultSurface(modifier = Modifier.weight(1f), accentColor = colors.goldPrimary) {
          Text("PENDENTES", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
          Text("$pendingCount", style = MaterialTheme.typography.headlineMedium, color = colors.goldPrimary)
        }
        GlassVaultSurface(modifier = Modifier.weight(1f), accentColor = colors.cyanNeon) {
          Text("RECEBIDO", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
          Text(ExactEconomyMath.formatUsdUnit(totalRewardMicros), style = MaterialTheme.typography.titleMedium, color = colors.cyanNeon)
        }
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.cyberPurple) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Shield, contentDescription = null, tint = colors.cyberPurple)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Vínculo de Indicação & Proteção", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Autoindicação, duplicidades e eventos já processados são bloqueados tanto na API QR Friends quanto no ledger local (idempotência por event_id).",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (!ecosystem.appliedReferralCode.isNullOrBlank()) {
          Text(
            text = "ID do indicador vinculada: #${ecosystem.appliedReferralCode} (${if (ecosystem.referralQualified) "Confirmada no QR Friends" else "Pendente de confirmação remota"})",
            style = MaterialTheme.typography.labelLarge,
            color = colors.emeraldCredit,
          )
        } else if (ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED ||
          ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.CONFLICT_LEGACY ||
          isKeyLost
        ) {
          Text(
            text = "Nenhuma ID de indicador informada no registro. Pelo protocolo QR Friends v1.2.0, o indicador é definido apenas no momento do cadastro inicial.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
          )
        } else {
          OutlinedTextField(
            value = referralInput,
            onValueChange = { next ->
              referralInput = next.filter(Char::isDigit).take(EconomyRulesConfig.REFERRAL_ID_MAX_LENGTH)
            },
            label = { Text("ID numérica do indicador (4–8 dígitos)") },
            placeholder = { Text("Ex.: 012345") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("friends_referral_input"),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = { onApplyReferralCode(referralInput) },
            enabled = !isBusySync && referralInput.length >= EconomyRulesConfig.REFERRAL_ID_MIN_LENGTH,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("friends_apply_code_btn"),
          ) {
            Text("Salvar Indicador Pré-Registro")
          }
        }
      }
    }

    items(ecosystem.referrals, key = { it.id }) { guest ->
      val badgeColor = when (guest.status) {
        ReferralStatus.QUALIFIED -> colors.emeraldCredit
        ReferralStatus.PENDING -> colors.goldPrimary
        ReferralStatus.BLOCKED -> colors.dangerCoral
      }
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
        Column(modifier = Modifier.weight(1f)) {
          Text(guest.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Text(guest.joinedLabel, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Column(horizontalAlignment = Alignment.End) {
          Text(guest.status.label, style = MaterialTheme.typography.labelSmall, color = badgeColor)
          if (guest.rewardMicros > 0L) {
            Text("+${ExactEconomyMath.formatUsdUnit(guest.rewardMicros)}", style = MaterialTheme.typography.labelLarge, color = colors.emeraldCredit)
          }
        }
      }
    }
  }
}
