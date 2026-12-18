package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.example.domain.config.PrivacyNotice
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.LocalEcosystemState
import com.example.data.preferences.LocalAuthSession
import com.example.data.preferences.UserPreferences
import com.example.data.security.BiometricAvailability
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.ReceiptStatus
import com.example.domain.model.ThemeMode
import com.example.domain.referrals.RemoteRegistrationStatus
import com.example.domain.referrals.RemoteSyncPhase
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrLevelEmblem
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun ProfileScreen(
  ecosystem: LocalEcosystemState,
  authSession: LocalAuthSession,
  isBusy: Boolean,
  pendingBackupEnvelopeJson: String?,
  onUpdateProfile: (String, String) -> Unit,
  readPhoto: suspend (String) -> android.graphics.Bitmap?,
  savePhoto: suspend (String, Uri) -> Unit,
  onLockSession: () -> Unit,
  onSignOut: () -> Unit,
  onPrepareBackupExport: (String) -> Unit,
  onClearPendingBackup: () -> Unit,
  onRestoreBackup: (String, String) -> Unit,
  onShowFeedback: (String) -> Unit,
  onNavigate: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  val colors = QrCashThemeTokens.colors
  val currentTier = ecosystem.levels.firstOrNull { it.level == ecosystem.profile.level } ?: ecosystem.levels.first()

  var photoOptions by remember(authSession.activeAccountId) { mutableStateOf(false) }
  var showEditModal by remember { mutableStateOf(false) }
  var showExportBackupModal by remember { mutableStateOf(false) }
  var restoreEnvelopeJson by remember { mutableStateOf<String?>(null) }

  var editName by remember(ecosystem.profile.displayName) { mutableStateOf(ecosystem.profile.displayName) }
  var editHandle by remember(ecosystem.profile.handle) { mutableStateOf(ecosystem.profile.handle) }
  var exportPassphrase by remember { mutableStateOf("") }
  var exportPassphraseConfirm by remember { mutableStateOf("") }
  var restorePassphrase by remember { mutableStateOf("") }

  val createBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri: Uri? ->
    val envelope = pendingBackupEnvelopeJson
    if (uri != null && !envelope.isNullOrBlank()) {
      val written = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
          writer.write(envelope)
        }
        true
      }.getOrDefault(false)
      onShowFeedback(
        if (written) {
          "Backup criptografado salvo com sucesso no armazenamento escolhido."
        } else {
          "Não foi possível gravar o arquivo de backup no destino selecionado."
        },
      )
    } else if (uri == null) {
      onShowFeedback("Exportação de backup cancelada.")
    }
    onClearPendingBackup()
  }

  val openBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      val content = runCatching {
        context.contentResolver.openInputStream(uri)?.use { com.example.data.security.LocalCryptoVault.readBoundedBackup(it) }
      }.getOrNull()
      if (content.isNullOrBlank()) {
        onShowFeedback("Não foi possível ler o arquivo de backup selecionado.")
      } else {
        restoreEnvelopeJson = content
        restorePassphrase = ""
      }
    }
  }

  LaunchedEffect(pendingBackupEnvelopeJson) {
    if (!pendingBackupEnvelopeJson.isNullOrBlank()) {
      val fileName = "qrcash_backup_${ecosystem.profile.referralCode}.json"
      runCatching {
        createBackupLauncher.launch(fileName)
      }.onFailure {
        onShowFeedback("Nenhum gerenciador de arquivos disponível neste dispositivo para salvar o backup.")
        onClearPendingBackup()
      }
    }
  }

  BackHandler(enabled = showEditModal || showExportBackupModal || restoreEnvelopeJson != null) {
    showEditModal = false
    showExportBackupModal = false
    restoreEnvelopeJson = null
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
            val accountId = authSession.activeAccountId
            if (authSession.isReadyAndUnlocked && accountId != null && accountId == ecosystem.profile.accountId) {
              androidx.compose.runtime.key(accountId) {
                ProfilePhotoFrame(accountId, currentTier, readPhoto, savePhoto, onShowFeedback, photoOptions) { photoOptions = it }
              }
            } else {
              QrLevelEmblem(tier = currentTier, size = 86.dp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(ecosystem.profile.displayName, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text(
              text = "${ecosystem.profile.handle} • ID ${ecosystem.profile.referralCode} • ${ecosystem.profile.memberSince}",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
              modifier = Modifier.clickable(enabled = authSession.isReadyAndUnlocked && accountId == ecosystem.profile.accountId) { photoOptions = true },
              shape = RoundedCornerShape(50),
              color = colors.cyanNeon.copy(alpha = 0.16f),
            ) {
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

      // Local Vault, Session Control & Encrypted Backup Card
      item {
        GlassVaultSurface(accentColor = if (ecosystem.integrityVerified) colors.emeraldCredit else colors.dangerCoral) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = null,
              tint = if (ecosystem.integrityVerified) colors.emeraldCredit else colors.dangerCoral,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cofre e backup", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Conta autenticada • Bloqueio automático: " +
              if (authSession.autoLockMinutes == 0) "Desativado" else "${authSession.autoLockMinutes} min",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = if (ecosystem.integrityVerified) {
              "Integridade do saldo Room + HMAC-SHA256: Verificada neste aparelho"
            } else {
              "Alerta: não foi possível confirmar a integridade da carteira"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (ecosystem.integrityVerified) colors.emeraldCredit else colors.dangerCoral,
          )

          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.goldPrimary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, colors.goldPrimary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
              Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = colors.goldPrimary, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "A desinstalação do app ou troca/perda do aparelho pode causar perda de dados. Para recuperá-los, exporte um backup protegido por senha.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = {
                exportPassphrase = ""
                exportPassphraseConfirm = ""
                showExportBackupModal = true
              },
              enabled = !isBusy,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("profile_export_backup_btn"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Exportar Backup", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
              onClick = {
                runCatching {
                  openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }.onFailure {
                  onShowFeedback("Nenhum gerenciador de arquivos disponível neste dispositivo para selecionar o backup.")
                }
              },
              enabled = !isBusy,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("profile_import_backup_btn"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Restaurar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onLockSession,
              enabled = !isBusy,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("profile_lock_btn"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Bloquear", maxLines = 1, softWrap = false)
            }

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
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SecondaryMenuRow("Configurações e Preferências", Icons.Filled.Settings, "profile_settings_link") { onNavigate("settings") }
          SecondaryMenuRow("Segurança e LGPD", Icons.Filled.Security, "profile_security_link") { onNavigate("security") }
          SecondaryMenuRow("Suporte e Ajuda", Icons.AutoMirrored.Filled.HelpOutline, "profile_support_link") { onNavigate("support") }
          SecondaryMenuRow(PrivacyNotice.combinedTitle, Icons.Filled.Description, "profile_terms_link") { onNavigate("terms") }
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

    // Export Encrypted Backup Modal
    AnimatedVisibility(
      visible = showExportBackupModal,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { showExportBackupModal = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier
            .widthIn(max = 450.dp)
            .clickable(enabled = false) {},
          accentColor = colors.goldPrimary,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Exportar Backup Criptografado", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Text(
              text = "Defina uma senha forte (mín. ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres) para proteger seu arquivo AES-256-GCM. Guarde essa senha com segurança. A chave recuperável do QR Friends integra o arquivo protegido. Para backup integral use pelo menos 12 caracteres. Quem possuir o arquivo e a senha pode utilizar a mesma identidade QR Friends em outro aparelho. A rotação revoga a chave anterior no servidor; após rotacionar, gere novo backup e descarte cópias antigas com segurança.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            OutlinedTextField(
              value = exportPassphrase,
              onValueChange = { exportPassphrase = it },
              label = { Text("Senha do backup") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_export_passphrase_input"),
            )
            OutlinedTextField(
              value = exportPassphraseConfirm,
              onValueChange = { exportPassphraseConfirm = it },
              label = { Text("Confirmar senha") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_export_passphrase_confirm_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showExportBackupModal = false },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Text("Cancelar")
              }
              Button(
                onClick = {
                  if (exportPassphrase.length < EconomyRulesConfig.MIN_PASSWORD_LENGTH) {
                    onShowFeedback("A senha do backup deve ter pelo menos ${EconomyRulesConfig.MIN_PASSWORD_LENGTH} caracteres.")
                  } else if (exportPassphrase != exportPassphraseConfirm) {
                    onShowFeedback("A confirmação da senha não confere.")
                  } else {
                    showExportBackupModal = false
                    onPrepareBackupExport(exportPassphrase)
                  }
                },
                enabled = !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_export_confirm_btn"),
              ) {
                Text("Gerar Arquivo")
              }
            }
          }
        }
      }
    }

    // Restore Encrypted Backup Passphrase Modal
    AnimatedVisibility(
      visible = restoreEnvelopeJson != null,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { restoreEnvelopeJson = null }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
          accentColor = colors.emeraldCredit,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Restaurar backup", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Text(
              text = "Informe a senha usada quando este backup criptografado foi exportado.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            OutlinedTextField(
              value = restorePassphrase,
              onValueChange = { restorePassphrase = it },
              label = { Text("Senha do backup") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_restore_passphrase_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { restoreEnvelopeJson = null },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Text("Cancelar")
              }
              Button(
                onClick = {
                  val env = restoreEnvelopeJson
                  if (!env.isNullOrBlank()) {
                    onRestoreBackup(env, restorePassphrase)
                    restoreEnvelopeJson = null
                  }
                },
                enabled = restorePassphrase.isNotBlank() && !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_restore_confirm_btn"),
              ) {
                Text("Restaurar")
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
  authSession: LocalAuthSession,
  biometricAvailability: BiometricAvailability,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetReducedMotion: (Boolean) -> Unit,
  onSetHaptics: (Boolean) -> Unit,
  onSetSound: (Boolean) -> Unit,
  onSetAutoLockMinutes: (Int) -> Unit,
  onSetBiometricEnabled: (Boolean) -> Unit,
  onNavigate: (String) -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
  adsPrivacyAvailable: Boolean = false,
  onAdsPrivacy: () -> Unit = {},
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

    // Local Session Security Controls (Auto-lock & Biometrics)
    item {
      GlassVaultSurface(accentColor = colors.goldPrimary) {
        Text("Bloqueio do cofre", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Tempo de inatividade para bloquear automaticamente a sessão:",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          EconomyRulesConfig.AUTO_LOCK_MINUTES_OPTIONS.forEach { mins ->
            val label = if (mins == 0) "Desativado" else "$mins min"
            FilterChip(
              selected = authSession.autoLockMinutes == mins,
              onClick = { onSetAutoLockMinutes(mins) },
              label = { Text(label) },
              modifier = Modifier.testTag("settings_autolock_$mins"),
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        ToggleRow(
          label = when (biometricAvailability) {
            BiometricAvailability.AVAILABLE -> "Desbloqueio por biometria (opcional)"
            BiometricAvailability.NOT_ENROLLED_OR_DISABLED -> "Biometria (nenhuma biometria cadastrada no aparelho)"
            BiometricAvailability.UNSUPPORTED_PLATFORM -> "Biometria (hardware indisponível)"
          },
          checked = authSession.biometricEnabled && biometricAvailability == BiometricAvailability.AVAILABLE,
          testTag = "settings_biometric_toggle",
          onCheckedChange = onSetBiometricEnabled,
        )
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
        SecondaryMenuRow(PrivacyNotice.combinedTitle, Icons.Filled.Description, "settings_terms_link") { onNavigate("terms") }
        if (adsPrivacyAvailable) {
          SecondaryMenuRow("Privacidade dos anúncios", Icons.Filled.PrivacyTip, "settings_ad_privacy_link", onAdsPrivacy)
        }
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
  ecosystem: LocalEcosystemState,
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

    if (ecosystem.notifications.isEmpty()) {
      item {
        GlassVaultSurface(accentColor = colors.glassBorder) {
          Text("Nenhuma notificação por enquanto.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
        }
      }
    } else {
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
  ecosystem: LocalEcosystemState,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
) {
  val colors = QrCashThemeTokens.colors
  val recentReceipts = ecosystem.receipts
    .filter { it.status == ReceiptStatus.VALIDATED && it.qrCoinAwarded > 0L }
    .take(7)
    .reversed()
  val points = recentReceipts.map { it.qrCoinAwarded.toFloat() }
  val maxVal = (points.maxOrNull() ?: 1f).coerceAtLeast(1f)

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
      GlassVaultSurface(modifier = Modifier.fillMaxWidth(), accentColor = colors.goldPrimary) {
        Text("Sua atividade", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))
        val metrics = listOf(
          Triple("Notas validadas", ecosystem.profile.receiptsValidatedCount.toString(), colors.textPrimary),
          Triple("Conversões", ecosystem.conversions.size.toString(), colors.textPrimary),
          Triple("QR-COIN", ExactEconomyMath.formatInteger(ecosystem.wallet.qrCoinBalance), colors.goldPrimary),
          Triple("U\$-D", ExactEconomyMath.formatUsdUnit(ecosystem.wallet.usdUnitMicros), colors.emeraldCredit),
          Triple("QR-XP", ExactEconomyMath.formatInteger(ecosystem.wallet.qrXpBalance), colors.cyanNeon),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
          val columns = if (maxWidth >= 360.dp) 2 else 1
          val tileWidth = (maxWidth - 8.dp * (columns - 1)) / columns
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.forEach { (label, value, accent) ->
              Column(
                Modifier.width(tileWidth).background(colors.glassSurface, RoundedCornerShape(12.dp)).padding(12.dp),
              ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
              }
            }
          }
        }
      }
    }
    item {
      GlassVaultSurface(modifier = Modifier.fillMaxWidth(), accentColor = colors.electricBlue) {
        Text("QR-COIN nas últimas notas", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(14.dp))
        if (points.isEmpty()) {
          Text(
            text = "Escaneie sua primeira nota fiscal para visualizar a distribuição real de QR-COIN.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
        } else {
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(170.dp),
          ) {
            val count = points.size
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceAtMost(44.dp.toPx())
            points.forEachIndexed { idx, value ->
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
          FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            recentReceipts.forEachIndexed { idx, rec ->
              Text("#${idx + 1} (+${rec.qrCoinAwarded})", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
          }
        }
      }
    }

  }
}

@Composable
fun SecurityScreen(
  authSession: LocalAuthSession,
  integrityVerified: Boolean,
  onDeleteLocalAccount: () -> Unit,
  onBack: () -> Unit,
  contentPadding: PaddingValues,
  ecosystem: LocalEcosystemState = LocalEcosystemState(),
  isSyncingReferrals: Boolean = false,
  onRotateKey: () -> Unit = {},
) {
  val colors = QrCashThemeTokens.colors
  val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
  var deletionFeedback by remember { mutableStateOf(false) }
  var confirmDeletion by remember { mutableStateOf(false) }
  var confirmRotation by remember(authSession.activeAccountId) { mutableStateOf(false) }
  val isRegistered = ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.REGISTERED
  val isBusySync = isSyncingReferrals || ecosystem.remoteSyncPhase == RemoteSyncPhase.SYNCING
  val canRotate = authSession.isReadyAndUnlocked && ecosystem.isAuthenticated && isRegistered &&
    (ecosystem.hasLocalEcdsaKey || ecosystem.hasPendingKeyRotation) && !isBusySync

  BackHandler(enabled = confirmDeletion) {
    confirmDeletion = false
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
        .align(Alignment.TopCenter)
        .testTag("security_list"),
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
        GlassVaultSurface(accentColor = if (integrityVerified) colors.cyanNeon else colors.dangerCoral) {
          Text("Estado do cofre", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "• Sessão atual: ${if (authSession.isReadyAndUnlocked) "Desbloqueada (${authSession.activeAccountId})" else "Bloqueada"}\n" +
              "• Bloqueio automático: ${if (authSession.autoLockMinutes == 0) "Desativado" else "${authSession.autoLockMinutes} minuto(s)"}\n" +
              "• Integridade da carteira: ${if (integrityVerified) "Verificada" else "Divergência detectada"}\n" +
              "• Versão das regras econômicas: ${EconomyRulesConfig.RULE_VERSION}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
        }
      }

      item {
        GlassVaultSurface(accentColor = colors.emeraldCredit) {
          Text("Proteções e transparências", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          Text("Salvaguardas", style = MaterialTheme.typography.labelLarge, color = colors.emeraldCredit)
          Text(
            text = "• Sua senha é armazenada de forma protegida.\n" +
              "• Bloqueio temporário após erros de senha (${EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS} tentativas).\n" +
              "• Os backups são protegidos por senha.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
        }
      }

      item {
        GlassVaultSurface(accentColor = colors.cyanNeon) {
          Text("Identidade criptográfica QR Friends", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            "A chave protege a autenticação da sua conta no QR Friends. Rotacionar substitui a chave atual, sem alterar seu ID, saldo ou indicações. Após a confirmação, gere um novo backup integral: backups com a chave antiga não autenticam mais no servidor.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          val keyStatus = when {
            ecosystem.hasPendingKeyRotation -> "Rotação pendente de confirmação. Retome a operação quando possível."
            ecosystem.remoteRegistrationStatus == RemoteRegistrationStatus.KEY_LOST || (isRegistered && !ecosystem.hasLocalEcdsaKey) -> "Chave indisponível. Restaure um backup integral com a chave vigente."
            !isRegistered -> "Registre sua conta no QR Friends antes de rotacionar a chave."
            else -> "Chave disponível."
          }
          Text(keyStatus, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
            modifier = Modifier.testTag("security_key_status"))
          if (ecosystem.hasPendingKeyRotation && !ecosystem.lastReferralSyncError.isNullOrBlank()) {
            Text(ecosystem.lastReferralSyncError, style = MaterialTheme.typography.bodySmall, color = colors.goldPrimary)
          }
          Spacer(modifier = Modifier.height(12.dp))
          OutlinedButton(
            onClick = { confirmRotation = true },
            enabled = canRotate,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("security_rotate_key_btn"),
          ) {
            if (isBusySync) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (ecosystem.hasPendingKeyRotation) "Retomar Rotação" else "Rotacionar Chave")
          }
        }
      }

      item {
        GlassVaultSurface(accentColor = colors.dangerCoral) {
          Text("Exclusão de conta QR Friends", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
          if (BuildConfig.QR_FRIENDS_STAGING) Text("HOMOLOGAÇÃO — use somente contas fictícias.", style = MaterialTheme.typography.bodySmall, color = colors.dangerCoral)
          Text("Use a exclusão integral abaixo. Se a confirmação remota não for possível, solicite assistência pelo canal privado. Não envie senha, chave privada ou backup.",
            style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
          OutlinedButton(
            onClick = {
              deletionFeedback = runCatching {
                uriHandler.openUri(com.example.domain.config.PrivacyNotice.DELETION_EMAIL_URI)
              }.isFailure
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("security_request_remote_deletion_btn"),
          ) { Text("Solicitar exclusão de conta QR Friends") }
          if (deletionFeedback) Text("Configure um aplicativo de e-mail para enviar a solicitação ou consulte o contato na política de privacidade.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
      }
      item {
        OutlinedButton(
          onClick = { confirmDeletion = true },
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("security_delete_account_btn"),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerCoral),
        ) {
          Icon(Icons.Filled.DeleteForever, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Excluir conta e todos os dados")
        }
      }
    }

    if (confirmRotation) {
      AlertDialog(
        onDismissRequest = { confirmRotation = false },
        title = { Text(if (ecosystem.hasPendingKeyRotation) "Retomar rotação da chave?" else "Rotacionar chave do QR Friends?") },
        text = { Text("A operação mantém sua conta e recompensas. Quando a nova chave for confirmada, exporte um novo backup para preservar o acesso remoto.") },
        confirmButton = {
          TextButton(
            enabled = canRotate,
            onClick = {
              confirmRotation = false
              if (canRotate) onRotateKey()
            },
            modifier = Modifier.testTag("security_confirm_rotate_btn"),
          ) { Text("Confirmar") }
        },
        dismissButton = {
          TextButton(onClick = { confirmRotation = false }, modifier = Modifier.testTag("security_cancel_rotate_btn")) {
            Text("Cancelar")
          }
        },
      )
    }

    AnimatedVisibility(
      visible = confirmDeletion,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xDD060812))
          .clickable { confirmDeletion = false }
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassVaultSurface(
          modifier = Modifier
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
          accentColor = colors.dangerCoral,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Confirmar exclusão integral?", style = MaterialTheme.typography.headlineSmall, color = colors.dangerCoral)
            Text(
              text = "O QR Friends precisa confirmar a exclusão e revogação da ID. Somente depois serão apagados os dados e a chave deste aparelho. A ID não poderá ser reutilizada; backups externos não são apagados automaticamente. Se houver falha, retome nesta tela.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = { confirmDeletion = false },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Text("Cancelar")
              }
              Button(
                onClick = {
                  confirmDeletion = false
                  onDeleteLocalAccount()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.dangerCoral, contentColor = Color.White),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("security_confirm_delete_btn"),
              ) {
                Text("Excluir conta")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SupportScreen(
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
        Text("Perguntas frequentes", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        val questions = listOf(
          "Como acumular QR-COIN?" to "Use a opção Escanear para ler notas fiscais elegíveis.",
          "Qual é a taxa de conversão?" to "${ExactEconomyMath.formatInteger(EconomyRulesConfig.QR_COIN_PER_USD_UNIT)} QR-COIN equivalem a 1 U\$-D.",
          "Onde ficam meus dados?" to "Sua carteira e suas notas ficam guardadas por segurança no seu aparelho, como em uma carteira de hardware. Você pode exportar um backup protegido por senha no Perfil.",
          "Posso trocar QR-XP por U\$-D?" to "QRXP serve para avançar em níveis e conquistas.",
        )
        questions.forEach { (question, answer) ->
          Spacer(Modifier.height(12.dp))
          Text(question, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
          Text(answer, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
      }
    }

    item {
      GlassVaultSurface(accentColor = colors.electricBlue) {
        Text("Registrar anotação de suporte", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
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
          },
          enabled = message.isNotBlank(),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Registrar")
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
