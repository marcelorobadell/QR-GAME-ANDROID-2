package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.demo.DemoEcosystemState
import com.example.data.preferences.SessionSnapshot
import com.example.data.preferences.UserPreferences
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.ThemeMode
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrLevelEmblem
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun ProfileScreen(
  ecosystem: DemoEcosystemState,
  session: SessionSnapshot,
  pendingOutboxCount: Int,
  isBusy: Boolean,
  onUpdateProfile: (String, String) -> Unit,
  onAuthenticate: (Boolean, String, String, String) -> Unit,
  onSignOut: () -> Unit,
  onSyncOutbox: () -> Unit,
  onNavigate: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val currentTier = ecosystem.levels.firstOrNull { it.level == ecosystem.profile.level } ?: ecosystem.levels.first()
  var showEditModal by remember { mutableStateOf(false) }
  var showAuthModal by remember { mutableStateOf(false) }

  var editName by remember(ecosystem.profile.displayName) { mutableStateOf(ecosystem.profile.displayName) }
  var editHandle by remember(ecosystem.profile.handle) { mutableStateOf(ecosystem.profile.handle) }

  var authIsRegister by remember { mutableStateOf(false) }
  var authName by remember { mutableStateOf(ecosystem.profile.displayName) }
  var authEmail by remember { mutableStateOf(session.userEmail ?: "") }
  var authPassword by remember { mutableStateOf("") }

  BackHandler(enabled = showEditModal || showAuthModal) {
    showEditModal = false
    showAuthModal = false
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
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_btn")) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
            }
            Text("PERFIL", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
          }
          OutlinedButton(
            onClick = {
              editName = ecosystem.profile.displayName
              editHandle = ecosystem.profile.handle
              showEditModal = true
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("profile_edit_btn"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Editar", maxLines = 1, softWrap = false)
          }
        }
      }

      item {
        GlassVaultSurface(accentColor = Color(currentTier.primaryHex)) {
          Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            QrLevelEmblem(tier = currentTier, size = 86.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(ecosystem.profile.displayName, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text("${ecosystem.profile.handle} • ${ecosystem.profile.memberSince}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Surface(shape = RoundedCornerShape(50), color = colors.cyanNeon.copy(alpha = 0.16f)) {
              Text(
                text = "${ecosystem.profile.activeFrameName} • Nível ${currentTier.name}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.cyanNeon,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${ecosystem.profile.receiptsValidatedCount}", style = MaterialTheme.typography.titleLarge, color = colors.goldPrimary)
                Text("Notas", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${ecosystem.profile.dailyStreakDays}d", style = MaterialTheme.typography.titleLarge, color = colors.emeraldCredit)
                Text("Sequência", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ExactEconomyMath.formatInteger(ecosystem.wallet.qrXpBalance), style = MaterialTheme.typography.titleLarge, color = colors.cyanNeon)
                Text("QR-XP", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
              }
            }
          }
        }
      }

      // Account Session & Outbox Sync Card (Fase 02/03)
      item {
        GlassVaultSurface(accentColor = if (session.isAuthenticated) colors.emeraldCredit else colors.electricBlue) {
          Text("Conta & Sincronização", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = if (session.isAuthenticated) {
              "Sessão conectada: ${session.userEmail ?: session.userUuid ?: "Autenticada"}"
            } else {
              "Modo local demonstrativo ativo. Conecte uma conta quando o servidor Laravel estiver provisionado."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Fila idempotente local: $pendingOutboxCount operação(ões) pendente(s)",
            style = MaterialTheme.typography.labelSmall,
            color = if (pendingOutboxCount > 0) colors.goldPrimary else colors.emeraldCredit,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (session.isAuthenticated) {
              OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_signout_btn"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sair", maxLines = 1, softWrap = false)
              }
            } else {
              Button(
                onClick = { showAuthModal = true },
                enabled = !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_auth_btn"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Entrar / Conta", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
            }

            OutlinedButton(
              onClick = onSyncOutbox,
              enabled = !isBusy,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("profile_sync_btn"),
              shape = RoundedCornerShape(14.dp),
            ) {
              if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sincronizar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SecondaryMenuRow("Configurações e Preferências", Icons.Filled.Settings, "profile_settings_link") { onNavigate("settings") }
          SecondaryMenuRow("Segurança e LGPD", Icons.Filled.Security, "profile_security_link") { onNavigate("security") }
          SecondaryMenuRow("Suporte e Ajuda", Icons.AutoMirrored.Filled.HelpOutline, "profile_support_link") { onNavigate("support") }
          SecondaryMenuRow("Termos de Utilização", Icons.Filled.Description, "profile_terms_link") { onNavigate("terms") }
          SecondaryMenuRow("Política de Privacidade", Icons.Filled.PrivacyTip, "profile_privacy_link") { onNavigate("privacy") }
        }
      }
    }

    // Edit Profile Modal
    AnimatedVisibility(
      visible = showEditModal,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { showEditModal = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
          accentColor = colors.cyanNeon,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Editar Perfil", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(
              value = editName,
              onValueChange = { editName = it },
              label = { Text("Nome de exibição") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_edit_name_input"),
            )
            OutlinedTextField(
              value = editHandle,
              onValueChange = { editHandle = it },
              label = { Text("Identificador (@handle)") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_edit_handle_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showEditModal = false },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize(),
              ) {
                Text("Cancelar")
              }
              Button(
                onClick = {
                  onUpdateProfile(editName, editHandle)
                  showEditModal = false
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_edit_save_btn"),
              ) {
                Text("Salvar")
              }
            }
          }
        }
      }
    }

    // Account Login / Register Modal (Fase 03)
    AnimatedVisibility(
      visible = showAuthModal,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { showAuthModal = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier
            .widthIn(max = 460.dp)
            .clickable(enabled = false) {},
          accentColor = colors.electricBlue,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = if (authIsRegister) "Criar Conta" else "Entrar na Conta",
              style = MaterialTheme.typography.headlineSmall,
              color = colors.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = !authIsRegister,
                onClick = { authIsRegister = false },
                label = { Text("Entrar") },
              )
              FilterChip(
                selected = authIsRegister,
                onClick = { authIsRegister = true },
                label = { Text("Criar Conta") },
              )
            }
            if (authIsRegister) {
              OutlinedTextField(
                value = authName,
                onValueChange = { authName = it },
                label = { Text("Nome completo") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("auth_name_input"),
              )
            }
            OutlinedTextField(
              value = authEmail,
              onValueChange = { authEmail = it },
              label = { Text("E-mail") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input"),
            )
            OutlinedTextField(
              value = authPassword,
              onValueChange = { authPassword = it },
              label = { Text("Senha (mín. 8 caracteres)") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showAuthModal = false },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize(),
              ) {
                Text("Fechar")
              }
              Button(
                onClick = {
                  onAuthenticate(authIsRegister, authName, authEmail, authPassword)
                  showAuthModal = false
                },
                enabled = !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("auth_submit_btn"),
              ) {
                Text(if (authIsRegister) "Cadastrar" else "Conectar")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SecondaryMenuRow(
  title: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(colors.deepSurface.copy(alpha = 0.78f))
      .border(1.dp, colors.glassBorder, RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag(testTag)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, contentDescription = null, tint = colors.cyanNeon)
      Spacer(modifier = Modifier.width(12.dp))
      Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
    }
    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
  }
}

@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetReducedMotion: (Boolean) -> Unit,
  onSetHaptics: (Boolean) -> Unit,
  onSetSound: (Boolean) -> Unit,
  onNavigate: (String) -> Unit,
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
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("CONFIGURAÇÕES", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    // Theme Selection (Dark / Light / System Auto) persisted via DataStore
    item {
      GlassVaultSurface(accentColor = colors.cyberPurple) {
        Text("Aparência & Tema (Persistido)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        ThemeMode.entries.forEach { mode ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { onSetThemeMode(mode) }
              .testTag("settings_theme_${mode.name.lowercase()}")
              .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = preferences.themeMode == mode,
              onClick = { onSetThemeMode(mode) },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
          }
        }
      }
    }

    // Accessibility & Feedback Preferences
    item {
      GlassVaultSurface(accentColor = colors.cyanNeon) {
        Text("Preferências & Acessibilidade", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(10.dp))
        ToggleRow("Reduzir animações e partículas", preferences.reducedMotion, "settings_reduced_motion", onSetReducedMotion)
        ToggleRow("Vibração tátil contextual", preferences.hapticsEnabled, "settings_haptics", onSetHaptics)
        ToggleRow("Efeitos sonoros opcionais", preferences.soundEffectsEnabled, "settings_sounds", onSetSound)
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryMenuRow("Segurança e Exclusão de Conta", Icons.Filled.Security, "settings_security_link") { onNavigate("security") }
        SecondaryMenuRow("Suporte", Icons.AutoMirrored.Filled.HelpOutline, "settings_support_link") { onNavigate("support") }
        SecondaryMenuRow("Termos de Utilização", Icons.Filled.Description, "settings_terms_link") { onNavigate("terms") }
        SecondaryMenuRow("Política de Privacidade", Icons.Filled.PrivacyTip, "settings_privacy_link") { onNavigate("privacy") }
      }
    }
  }
}

@Composable
private fun ToggleRow(
  label: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
fun NotificationsScreen(
  ecosystem: DemoEcosystemState,
  onMarkAllRead: () -> Unit,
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
          }
          Text("NOTIFICAÇÕES", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
        TextButton(onClick = onMarkAllRead, modifier = Modifier.testTag("notifications_mark_read_btn")) {
          Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Ler tudo", color = colors.cyanNeon)
        }
      }
    }

    items(ecosystem.notifications, key = { it.id }) { n ->
      GlassVaultSurface(accentColor = if (n.isUnread) colors.cyanNeon else colors.glassBorder) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(n.categoryLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.cyanNeon)
          Text(n.timeAgo, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(n.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(n.message, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
      }
    }
  }
}

@Composable
fun StatsScreen(
  ecosystem: DemoEcosystemState,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val weeklyPoints = listOf(1200f, 3400f, 2100f, 5690f, 4100f, 8240f, 6200f)
  val maxVal = weeklyPoints.maxOrNull() ?: 1f

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding)
      .widthIn(max = 760.dp),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("ESTATÍSTICAS", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.electricBlue) {
        Text("Acúmulo Semanal de QR-COIN", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(14.dp))
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
        ) {
          val count = weeklyPoints.size
          val slotW = size.width / count
          val barW = slotW * 0.48f
          weeklyPoints.forEachIndexed { idx, value ->
            val barH = (value / maxVal) * (size.height * 0.85f)
            val x = idx * slotW + (slotW - barW) / 2f
            val y = size.height - barH
            drawRoundRect(
              brush = Brush.verticalGradient(listOf(colors.cyanNeon, colors.cyberPurple)),
              topLeft = Offset(x, y),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(10.dp.toPx()),
            )
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
          listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { day ->
            Text(day, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
          }
        }
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.goldPrimary) {
        Text("Resumo do Ecossistema", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text("• Notas fiscais validadas: ${ecosystem.profile.receiptsValidatedCount}", style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
        Text("• Conversões realizadas: ${ecosystem.conversions.size}", style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
        Text("• Saldo QR-XP atual: ${ExactEconomyMath.formatInteger(ecosystem.wallet.qrXpBalance)} QR-XP", style = MaterialTheme.typography.bodyLarge, color = colors.cyanNeon)
      }
    }
  }
}

@Composable
fun SecurityScreen(
  session: SessionSnapshot,
  pendingOutboxCount: Int,
  onShowFeedback: (String) -> Unit,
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
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("security_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("SEGURANÇA & LGPD", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.cyanNeon) {
        Text("Estado da Sessão e Conformidade", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "• Sessão: ${if (session.isAuthenticated) "Autenticada (${session.userEmail ?: "Bearer ativo"})" else "Modo local demonstrativo"}\n" +
            "• Operações pendentes na fila idempotente: $pendingOutboxCount\n" +
            "• Pedido de exclusão LGPD: ${if (session.accountDeletionRequested) "Registrado neste dispositivo" else "Nenhum pedido ativo"}",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.emeraldCredit) {
        Text("Arquitetura de Proteção", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "• Validação 100% server-side com idempotência e prevenção a replay.\n" +
            "• Hash único para cada chave NFC-e de 44 dígitos.\n" +
            "• Google Play Integrity e rate limiting por dispositivo.\n" +
            "• Zero segredos ou chaves privadas incorporados no aplicativo Android.\n" +
            "• Conformidade LGPD com transparência de coleta e exclusão definitiva de conta.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }

    item {
      OutlinedButton(
        onClick = { onShowFeedback("Solicitação de exclusão de conta registrada.") },
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("security_delete_account_btn"),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerCoral),
      ) {
        Icon(Icons.Filled.DeleteForever, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Solicitar Exclusão de Conta")
      }
    }
  }
}

@Composable
fun SupportScreen(
  onShowFeedback: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  var message by remember { mutableStateOf("") }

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
        IconButton(onClick = onBack, modifier = Modifier.testTag("support_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text("SUPORTE", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.cyanNeon) {
        Text("Perguntas Frequentes", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "• Como acumular QR-COIN? Escaneie notas fiscais elegíveis através do leitor NFC-e.\n" +
            "• Qual a taxa de conversão? 100.000 QR-COIN = 1 U\$-D.\n" +
            "• QR-XP pode virar dinheiro? Não. QR-XP é exclusivo para progressão, níveis e personalização.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.electricBlue) {
        Text("Abrir Chamado", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = message,
          onValueChange = { message = it },
          label = { Text("Descreva sua dúvida") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("support_input"),
          minLines = 3,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = {
            message = ""
            onShowFeedback("Mensagem enviada com sucesso para o suporte.")
          },
          enabled = message.isNotBlank(),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Enviar Mensagem")
        }
      }
    }
  }
}

@Composable
fun LegalDocumentScreen(
  title: String,
  bodyText: String,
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
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("legal_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colors.textPrimary)
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
      }
    }
    item {
      GlassVaultSurface(accentColor = colors.goldPrimary) {
        Text(bodyText, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
      }
    }
  }
}
