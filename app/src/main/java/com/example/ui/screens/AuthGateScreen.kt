package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.example.domain.config.PrivacyNotice
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.preferences.LocalAuthSession
import com.example.data.security.BiometricAvailability
import com.example.data.security.BiometricUnlockHelper
import com.example.domain.config.EconomyRulesConfig
import com.example.ui.IdCheckUiState
import com.example.ui.ReferrerCheckUiState
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCoin3D
import com.example.ui.theme.QrCashThemeTokens

@Composable
fun AuthGateScreen(
  authSession: LocalAuthSession,
  hasRegisteredAccount: Boolean,
  biometricAvailability: BiometricAvailability,
  reducedMotion: Boolean,
  isBusy: Boolean,
  idCheckState: IdCheckUiState = IdCheckUiState.Idle,
  referrerCheckState: ReferrerCheckUiState = ReferrerCheckUiState.Idle,
  onLogin: (username: String, password: String) -> Unit,
  onRegister: (username: String, displayName: String, password: String, referralId: String?, referredById: String?) -> Unit,
  onUnlockWithPassword: (password: String) -> Unit,
  onBiometricSucceeded: () -> Unit,
  onSignOut: () -> Unit,
  onRequestSuggestedReferralId: ((String) -> Unit) -> Unit,
  onCheckIdAvailability: (String) -> Unit = {},
  onClearIdCheckState: () -> Unit = {},
  onValidateReferrerId: (referrerId: String, ownId: String?) -> Unit = { _, _ -> },
  onClearReferrerCheckState: () -> Unit = {},
  onRestoreBackup: (envelopeJson: String, passphrase: String) -> Unit,
  onShowFeedback: (String) -> Unit,
) {
  val context = LocalContext.current
  val colors = QrCashThemeTokens.colors
  val isLockedSession = authSession.hasActiveAccount && !authSession.isSessionUnlocked

  var isRegisterMode by remember(hasRegisteredAccount) { mutableStateOf(!hasRegisteredAccount) }
  var passwordVisible by remember(isRegisterMode, isLockedSession) { mutableStateOf(false) }
  var acceptedTerms by remember(isRegisterMode) { mutableStateOf(false) }
  var showTerms by remember(isRegisterMode) { mutableStateOf(false) }
  var username by remember { mutableStateOf("") }
  var displayName by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var chosenReferralId by remember { mutableStateOf("") }
  var referredById by remember { mutableStateOf("") }

  var unlockPassword by remember { mutableStateOf("") }
  var restoreEnvelopeJson by remember { mutableStateOf<String?>(null) }
  var restorePassphrase by remember { mutableStateOf("") }

  val backupPickerLauncher = rememberLauncherForActivityResult(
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

  LaunchedEffect(isRegisterMode) {
    if (isRegisterMode && chosenReferralId.isBlank()) {
      onRequestSuggestedReferralId { suggested ->
        if (chosenReferralId.isBlank()) chosenReferralId = suggested
      }
    }
  }

  BackHandler(enabled = restoreEnvelopeJson != null) {
    restoreEnvelopeJson = null
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 540.dp)
        .align(Alignment.TopCenter)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Spacer(modifier = Modifier.height(6.dp))
      QrCoin3D(size = 76.dp, reducedMotion = reducedMotion)
      Text(
        text = "QR CASH GAME",
        style = MaterialTheme.typography.headlineLarge,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = if (isLockedSession) {
          "Desbloqueie o cofre para continuar"
        } else {
          "Acesse sua conta ou crie uma para começar"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = colors.cyanNeon,
        textAlign = TextAlign.Center,
      )

      if (isLockedSession) {
        GlassVaultSurface(accentColor = colors.goldPrimary) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.goldPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Sessão Protegida",
              style = MaterialTheme.typography.titleLarge,
              color = colors.textPrimary,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Por segurança, o acesso à carteira, scanner, loja e histórico exige o desbloqueio da conta.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(14.dp))
          OutlinedTextField(
            value = unlockPassword,
            onValueChange = { unlockPassword = it },
            label = { Text("Senha") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (passwordVisible) "Ocultar senha" else "Mostrar senha",
                )
              }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("auth_unlock_password_input"),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = { onUnlockWithPassword(unlockPassword) },
            enabled = !isBusy && unlockPassword.isNotEmpty(),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("auth_unlock_btn"),
          ) {
            if (isBusy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Text("Desbloquear Sessão", fontWeight = FontWeight.Bold)
            }
          }

          if (authSession.biometricEnabled && biometricAvailability == BiometricAvailability.AVAILABLE) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
              onClick = {
                BiometricUnlockHelper.promptBiometricUnlock(
                  context = context,
                  onSuccess = onBiometricSucceeded,
                  onFallbackOrError = onShowFeedback,
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("auth_biometric_btn"),
            ) {
              Icon(Icons.Filled.Fingerprint, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Desbloquear com Biometria")
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = {
              unlockPassword = ""
              onSignOut()
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("auth_switch_account_btn"),
          ) {
            Text("Sair e entrar com outra conta", color = colors.textSecondary)
          }
        }
      } else {
        GlassVaultSurface(accentColor = colors.electricBlue) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = !isRegisterMode,
              onClick = { isRegisterMode = false },
              label = { Text("Entrar") },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = colors.emeraldCredit.copy(alpha = 0.12f),
                labelColor = colors.textPrimary,
                selectedContainerColor = colors.emeraldCredit,
                selectedLabelColor = Color(0xFF102019),
              ),
              modifier = Modifier.testTag("auth_tab_login"),
            )
            FilterChip(
              selected = isRegisterMode,
              onClick = { isRegisterMode = true },
              label = { Text("Criar conta") },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = Color(0xFFF29437).copy(alpha = 0.12f),
                labelColor = colors.textPrimary,
                selectedContainerColor = Color(0xFFF29437),
                selectedLabelColor = Color(0xFF102019),
              ),
              modifier = Modifier.testTag("auth_tab_register"),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          if (isRegisterMode) {
            OutlinedTextField(
              value = displayName,
              onValueChange = { displayName = it },
              label = { Text("Nome de exibição") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_register_name_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
          }

          OutlinedTextField(
            value = username,
            onValueChange = { username = it.filter { ch -> ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '@' }.take(28) },
            label = { Text("Usuário") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("auth_username_input"),
          )

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Senha") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (passwordVisible) "Ocultar senha" else "Mostrar senha",
                )
              }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("auth_password_input"),
          )

          if (isRegisterMode) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = chosenReferralId,
                onValueChange = { next ->
                  val digits = next.filter(Char::isDigit).take(EconomyRulesConfig.REFERRAL_ID_MAX_LENGTH)
                  if (digits != chosenReferralId) {
                    chosenReferralId = digits
                    onClearIdCheckState()
                  }
                },
                label = { Text("Sua ID numérica (${EconomyRulesConfig.REFERRAL_ID_MIN_LENGTH}–${EconomyRulesConfig.REFERRAL_ID_MAX_LENGTH} dígitos)") },
                placeholder = { Text("Ex.: 012345") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                  .weight(1f)
                  .testTag("auth_referral_id_input"),
              )
              Spacer(modifier = Modifier.width(6.dp))
              IconButton(
                onClick = {
                  onRequestSuggestedReferralId { suggested ->
                    chosenReferralId = suggested
                    onClearIdCheckState()
                  }
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("auth_generate_id_btn"),
              ) {
                Icon(Icons.Filled.Casino, contentDescription = "Gerar ID numérica", tint = colors.cyanNeon)
              }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              OutlinedButton(
                onClick = { onCheckIdAvailability(chosenReferralId) },
                enabled = !isBusy && idCheckState !is IdCheckUiState.Checking && chosenReferralId.isNotBlank(),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("auth_check_id_btn"),
              ) {
                if (idCheckState is IdCheckUiState.Checking) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Verificar ID")
              }
              Spacer(modifier = Modifier.width(8.dp))
              val idStatusText = when (idCheckState) {
                IdCheckUiState.Idle -> "Valide antes de criar a conta"
                IdCheckUiState.Checking -> "Consultando registro global..."
                is IdCheckUiState.Available -> idCheckState.note
                is IdCheckUiState.Occupied -> idCheckState.reason
                is IdCheckUiState.Invalid -> idCheckState.reason
                is IdCheckUiState.NetworkError -> idCheckState.reason
              }
              val idStatusColor = when (idCheckState) {
                is IdCheckUiState.Available -> colors.emeraldCredit
                is IdCheckUiState.Occupied, is IdCheckUiState.Invalid -> colors.dangerCoral
                is IdCheckUiState.NetworkError -> colors.goldPrimary
                else -> colors.textSecondary
              }
              Text(
                text = idStatusText,
                style = MaterialTheme.typography.bodySmall,
                color = idStatusColor,
                modifier = Modifier
                  .weight(1f)
                  .testTag("auth_id_check_status"),
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = referredById,
                onValueChange = { next ->
                  val digits = next.filter(Char::isDigit).take(EconomyRulesConfig.REFERRAL_ID_MAX_LENGTH)
                  if (digits != referredById) {
                    referredById = digits
                    onClearReferrerCheckState()
                  }
                },
                label = { Text("ID do indicador") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                  .weight(1f)
                  .testTag("auth_referrer_input"),
              )
              Spacer(modifier = Modifier.width(6.dp))
              OutlinedButton(
                onClick = { onValidateReferrerId(referredById, chosenReferralId.ifBlank { null }) },
                enabled = !isBusy && referrerCheckState !is ReferrerCheckUiState.Checking && referredById.isNotBlank(),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("auth_validate_referrer_btn"),
              ) {
                if (referrerCheckState is ReferrerCheckUiState.Checking) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Text("Validar")
                }
              }
            }
            if (referrerCheckState !is ReferrerCheckUiState.Idle) {
              Spacer(modifier = Modifier.height(4.dp))
              val (refText, refColor) = when (referrerCheckState) {
                ReferrerCheckUiState.Idle -> "" to colors.textSecondary
                ReferrerCheckUiState.Checking -> "Validando indicador no QR Friends..." to colors.textSecondary
                is ReferrerCheckUiState.Valid -> "Indicador #${referrerCheckState.referrerId} válido no QR Friends." to colors.emeraldCredit
                is ReferrerCheckUiState.InvalidOrMissing -> referrerCheckState.reason to colors.dangerCoral
                is ReferrerCheckUiState.NetworkError -> "Sem conexão para validar agora; o envio será tentado no registro." to colors.goldPrimary
              }
              Text(
                text = refText,
                style = MaterialTheme.typography.bodySmall,
                color = refColor,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("auth_referrer_check_status"),
              )
            }
          }

          if (isRegisterMode) {
            TextButton(onClick = { showTerms = true }) {
              Text(PrivacyNotice.combinedTitle)
            }
            Row(
              modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF18243A), RoundedCornerShape(12.dp))
                .toggleable(
                  value = acceptedTerms,
                  role = Role.Checkbox,
                  onValueChange = { acceptedTerms = it },
                )
                .minimumInteractiveComponentSize()
                .testTag("auth_accept_terms")
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = acceptedTerms,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                  uncheckedColor = Color.White,
                  checkedColor = Color(0xFF007A57),
                  checkmarkColor = Color.White,
                ),
              )
              Spacer(Modifier.width(8.dp))
              Text("Li e aceito os termos de utilização e a política de privacidade.", color = Color.White)
            }
          }
          Spacer(modifier = Modifier.height(14.dp))
          Button(
            onClick = {
              if (isRegisterMode) {
                onRegister(
                  username,
                  displayName,
                  password,
                  chosenReferralId.ifBlank { null },
                  referredById.ifBlank { null },
                )
              } else {
                onLogin(username, password)
              }
            },
            enabled = !isBusy && (!isRegisterMode || acceptedTerms),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("auth_submit_btn"),
            colors = ButtonDefaults.buttonColors(
              containerColor = colors.electricBlue,
              contentColor = Color.White,
            ),
          ) {
            if (isBusy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Icon(
                imageVector = if (isRegisterMode) Icons.Filled.PersonAdd else Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (isRegisterMode) "Criar conta" else "Acessar",
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = {
              runCatching {
                backupPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              }.onFailure {
                onShowFeedback("Nenhum gerenciador de arquivos disponível neste dispositivo para selecionar o backup.")
              }
            },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("auth_restore_backup_btn"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Restaurar Backup Criptografado")
          }
        }
      }

    }

    if (showTerms) {
      AlertDialog(
        onDismissRequest = { showTerms = false },
        title = { Text(PrivacyNotice.combinedTitle) },
        text = { Text(PrivacyNotice.combinedBody, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { showTerms = false }) { Text("Voltar ao cadastro") } },
      )
    }

    // Encrypted Backup Passphrase Modal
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
            Text("Descriptografar Backup", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Text(
              text = "Digite a senha definida no momento em que o backup foi exportado.",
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
                .testTag("auth_restore_passphrase_input"),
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
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("auth_restore_confirm_btn"),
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
