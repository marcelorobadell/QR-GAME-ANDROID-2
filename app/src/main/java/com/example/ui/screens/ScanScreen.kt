package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.NfeQrParser
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.FiscalReceipt
import com.example.ui.components.AnimatedLongCounter
import com.example.ui.components.CameraScannerPreview
import com.example.ui.components.GlassVaultSurface
import com.example.ui.components.QrCoin3D
import com.example.ui.theme.QrCashThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ScanScreen(
  reducedMotion: Boolean,
  hapticsEnabled: Boolean,
  lastScannedReceipt: FiscalReceipt?,
  onSubmitFiscalPayload: (rawPayloadOrKey: String, merchantNameOverride: String?, purchaseCentsOverride: Long?) -> Unit,
  onDismissReward: () -> Unit,
  onNavigateWallet: () -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  val colors = QrCashThemeTokens.colors
  val haptics = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
    )
  }
  var cameraActive by remember { mutableStateOf(false) }
  var torchEnabled by remember { mutableStateOf(false) }
  var autoFocusEnabled by remember { mutableStateOf(true) }
  var showManualEntry by remember { mutableStateOf(false) }
  var manualPayloadOrKey by remember { mutableStateOf("") }
  var manualPurchaseReais by remember { mutableStateOf(if (com.example.BuildConfig.DEBUG) "185,40" else "") }
  var isProcessing by remember { mutableStateOf(false) }
  var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
  var demoCounter by remember { mutableIntStateOf(1) }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasCameraPermission = granted
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      pickedImageUri = uri
    }
  }

  val liveParsePreview = remember(manualPayloadOrKey) {
    if (manualPayloadOrKey.isBlank()) null else NfeQrParser.parse(manualPayloadOrKey)
  }

  val infinite = rememberInfiniteTransition(label = "scanner_laser")
  val laserProgress by infinite.animateFloat(
    initialValue = 0.08f,
    targetValue = 0.92f,
    animationSpec = infiniteRepeatable(
      animation = tween(1900, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "laser_y",
  )

  fun generateSampleValidKey(sequence: Int): String {
    val docNum = "%09d".format(1230 + sequence)
    val cnf = "%08d".format(9000 + sequence)
    val prefix43 = "3526121122233300018165001${docNum}1$cnf"
    val dv = NfeQrParser.computeModulo11Dv(prefix43)
    return "$prefix43$dv"
  }

  fun runSampleValidScan() {
    if (isProcessing) return
    scope.launch {
      isProcessing = true
      delay(450)
      isProcessing = false
      if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      val sampleKey = generateSampleValidKey(demoCounter)
      demoCounter += 1
      onSubmitFiscalPayload(sampleKey, "Supermercado Estrela", 24_600L)
    }
  }

  fun runParsedSubmission(rawPayload: String, amountCents: Long?) {
    if (isProcessing) return
    scope.launch {
      isProcessing = true
      delay(450)
      isProcessing = false
      if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      onSubmitFiscalPayload(rawPayload, null, amountCents)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .align(Alignment.TopCenter)
        .verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Column {
        Text(
          text = "QR SCANNER",
          style = MaterialTheme.typography.headlineLarge,
          color = colors.textPrimary,
        )
        Text(
          text = "Câmera ao vivo (Camera2) e validação estrutural NFC-e / CF-e",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(290.dp)
          .clip(RoundedCornerShape(30.dp))
          .background(
            Brush.verticalGradient(
              listOf(Color(0xFF050814), Color(0xFF101938), Color(0xFF060913)),
            ),
          )
          .border(1.5.dp, colors.cyanNeon.copy(alpha = 0.45f), RoundedCornerShape(30.dp)),
      ) {
        if (hasCameraPermission) {
          CameraScannerPreview(
            torchEnabled = torchEnabled,
            autoFocusEnabled = autoFocusEnabled,
            onCameraAvailabilityChanged = { cameraActive = it },
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = 0.25f)),
          )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val boxW = w * 0.68f
          val boxH = h * 0.64f
          val left = (w - boxW) / 2f
          val top = (h - boxH) / 2f
          val right = left + boxW
          val bottom = top + boxH
          val corner = 28.dp.toPx()
          val stroke = 3.5.dp.toPx()

          val gridStep = 28.dp.toPx()
          var gx = gridStep
          while (gx < w) {
            drawLine(
              color = colors.cyanNeon.copy(alpha = if (cameraActive) 0.08f else 0.06f),
              start = Offset(gx, 0f),
              end = Offset(gx, h),
              strokeWidth = 1f,
            )
            gx += gridStep
          }

          drawLine(colors.cyanNeon, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
          drawLine(colors.cyanNeon, Offset(left, top), Offset(left, top + corner), stroke, StrokeCap.Round)
          drawLine(colors.cyanNeon, Offset(right, top), Offset(right - corner, top), stroke, StrokeCap.Round)
          drawLine(colors.cyanNeon, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)
          drawLine(colors.goldPrimary, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)
          drawLine(colors.goldPrimary, Offset(left, bottom), Offset(left, bottom - corner), stroke, StrokeCap.Round)
          drawLine(colors.goldPrimary, Offset(right, bottom), Offset(right - corner, bottom), stroke, StrokeCap.Round)
          drawLine(colors.goldPrimary, Offset(right, bottom), Offset(right, bottom - corner), stroke, StrokeCap.Round)

          val yPos = top + boxH * (if (reducedMotion) 0.5f else laserProgress)
          drawLine(
            brush = Brush.horizontalGradient(
              listOf(Color.Transparent, colors.cyanNeon, Color.White, colors.cyanNeon, Color.Transparent),
            ),
            start = Offset(left + 10.dp.toPx(), yPos),
            end = Offset(right - 10.dp.toPx(), yPos),
            strokeWidth = 2.6.dp.toPx(),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(1.dp, colors.cyanNeon.copy(alpha = 0.4f)),
          ) {
            Text(
              text = when {
                hasCameraPermission && cameraActive -> if (autoFocusEnabled) "CÂMERA AO VIVO • AF" else "CÂMERA AO VIVO • MF"
                hasCameraPermission -> "CÂMERA INDISPONÍVEL"
                else -> "PERMISSÃO DE CÂMERA"
              },
              style = MaterialTheme.typography.labelSmall,
              color = colors.cyanNeon,
              modifier = Modifier
                .clickable { autoFocusEnabled = !autoFocusEnabled }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = { autoFocusEnabled = !autoFocusEnabled },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .testTag("scan_autofocus_btn"),
            ) {
              Icon(
                imageVector = Icons.Filled.CenterFocusStrong,
                contentDescription = "Alternar foco automático",
                tint = if (autoFocusEnabled) colors.cyanNeon else Color.White,
              )
            }
            IconButton(
              onClick = { torchEnabled = !torchEnabled },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .testTag("scan_torch_btn"),
            ) {
              Icon(
                imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                contentDescription = "Alternar lanterna",
                tint = if (torchEnabled) colors.goldPrimary else Color.White,
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (isProcessing) {
            CircularProgressIndicator(color = colors.cyanNeon)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Validando chave fiscal e prevenindo duplicidade...",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
              textAlign = TextAlign.Center,
            )
          } else if (!hasCameraPermission) {
            Icon(
              imageVector = Icons.Filled.CameraAlt,
              contentDescription = null,
              tint = colors.cyanNeon.copy(alpha = 0.85f),
              modifier = Modifier.size(38.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Ative a câmera para visualizar o leitor ao vivo ou use URL/chave manual",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD6E0FF),
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = { runCatching { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) } },
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = colors.electricBlue, contentColor = Color.White),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("scan_request_camera_btn"),
            ) {
              Text("Ativar Câmera")
            }
          } else {
            if (pickedImageUri != null) {
              Text(
                text = "Imagem selecionada via Photo Picker\n(decodificação automática de pixels aguarda ML Kit)",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD6E0FF),
                textAlign = TextAlign.Center,
              )
            } else if (!cameraActive) {
              Icon(
                imageVector = Icons.Filled.QrCodeScanner,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Visor em modo fallback (sem câmera traseira ativa); use QR/chave manual abaixo",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD6E0FF),
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      if (com.example.BuildConfig.DEBUG) Button(
        onClick = { runSampleValidScan() },
        enabled = !isProcessing,
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .testTag("scan_simulate_button"),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = colors.cyanNeon,
          contentColor = Color(0xFF080A14),
        ),
      ) {
        Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "Testar Leitura NFC-e (R\$ 246,00)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = {
            runCatching {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            }
          },
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("scan_import_image_btn"),
          shape = RoundedCornerShape(18.dp),
        ) {
          Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Importar Imagem", maxLines = 1)
        }

        OutlinedButton(
          onClick = { showManualEntry = !showManualEntry },
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("scan_manual_toggle_btn"),
          shape = RoundedCornerShape(18.dp),
        ) {
          Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Chave / URL QR", maxLines = 1)
        }
      }

      AnimatedVisibility(visible = showManualEntry) {
        GlassVaultSurface(accentColor = colors.electricBlue) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Validador NFC-e / CF-e (44 dígitos ou URL)",
              style = MaterialTheme.typography.titleMedium,
              color = colors.textPrimary,
              modifier = Modifier.weight(1f),
            )
            if (com.example.BuildConfig.DEBUG) TextButton(
              onClick = {
                manualPayloadOrKey = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=${generateSampleValidKey(99)}|2|1|1|DEMO"
              },
              modifier = Modifier.testTag("scan_prefill_valid_qr_btn"),
            ) {
              Text("Exemplo QR", color = colors.cyanNeon)
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = manualPayloadOrKey,
            onValueChange = { manualPayloadOrKey = it },
            label = { Text("URL do QR Code SEFAZ ou chave de 44 dígitos") },
            placeholder = { Text("https://... ?p=3526... ou 44 dígitos") },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("scan_manual_key_input"),
            maxLines = 3,
          )

          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = manualPurchaseReais,
            onValueChange = { manualPurchaseReais = it },
            label = { Text("Valor estimado da compra (R$)") },
            placeholder = { Text("Ex: 185,40") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("scan_manual_amount_input"),
            singleLine = true,
          )

          liveParsePreview?.let { parsed ->
            Spacer(modifier = Modifier.height(10.dp))
            when (parsed) {
              is FiscalParseResult.Valid -> {
                val info = parsed.data
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = colors.emeraldCredit.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, colors.emeraldCredit.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.emeraldCredit, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = "${info.model.label} • UF ${info.ufSigla} • Módulo-11 OK",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.emeraldCredit,
                      )
                    }
                    Text(
                      text = "CNPJ: ${info.cnpjFormatted} • Emissão: ${info.yearMonthLabel} • Nº ${info.documentNumber}",
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.textPrimary,
                    )
                    Text(
                      text = "Hash SHA-256: ${info.accessKeyHash.take(16)}...",
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.textSecondary,
                    )
                  }
                }
              }
              is FiscalParseResult.Invalid -> {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = colors.dangerCoral.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, colors.dangerCoral.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = colors.dangerCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = parsed.reason,
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.textPrimary,
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = {
              val cents = runCatching {
                manualPurchaseReais.trim().replace(",", ".").toBigDecimal()
                  .multiply(java.math.BigDecimal(100)).longValueExact()
              }.getOrNull()?.takeIf { it > 0L }
              runParsedSubmission(manualPayloadOrKey, cents)
            },
            enabled = liveParsePreview is FiscalParseResult.Valid && !isProcessing,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("scan_manual_submit_btn"),
          ) {
            Text("Validar e Registrar Nota Fiscal")
          }
        }
      }

      GlassVaultSurface(accentColor = colors.goldPrimary) {
        Row(verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = colors.goldPrimary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Validação Estrutural Local NFC-e",
              style = MaterialTheme.typography.titleMedium,
              color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Parser real para chaves de 44 dígitos (IBGE UF, CNPJ, modelo 65/59, Módulo-11 e hash SHA-256 anti-duplicidade nesta conta local). O preview usa Camera2 nativo; a validação é estritamente estrutural e local (não consulta SEFAZ em tempo real nem substitui integração fiscal oficial).",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = lastScannedReceipt != null,
      enter = fadeIn() + scaleIn(initialScale = 0.88f),
      exit = fadeOut(),
    ) {
      lastScannedReceipt?.let { receipt ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDC050711))
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          GlassVaultSurface(
            modifier = Modifier.widthIn(max = 460.dp),
            accentColor = colors.goldPrimary,
          ) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Surface(
                shape = RoundedCornerShape(50),
                color = colors.emeraldCredit.copy(alpha = 0.2f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.emeraldCredit, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("NOTA FISCAL VALIDADA", style = MaterialTheme.typography.labelSmall, color = colors.emeraldCredit)
                }
              }

              Spacer(modifier = Modifier.height(18.dp))
              QrCoin3D(size = 112.dp, reducedMotion = reducedMotion)
              Spacer(modifier = Modifier.height(14.dp))

              Text(
                text = receipt.merchantName,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "Compra: ${ExactEconomyMath.formatBrlFromCents(receipt.purchaseAmountCents)} • UF ${receipt.uf}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )

              Spacer(modifier = Modifier.height(14.dp))
              AnimatedLongCounter(
                targetValue = receipt.qrCoinAwarded,
                reducedMotion = reducedMotion,
                suffix = "QR-COIN",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.goldPrimary,
              )
              Text(
                text = "+45 QR-XP de progressão • Cashback ref. 2%",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyanNeon,
              )

              Spacer(modifier = Modifier.height(22.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onDismissReward,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("scan_reward_close_btn"),
                ) {
                  Text("Fechar")
                }
                Button(
                  onClick = {
                    onDismissReward()
                    onNavigateWallet()
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("scan_reward_wallet_btn"),
                  colors = ButtonDefaults.buttonColors(containerColor = colors.goldPrimary, contentColor = Color(0xFF080A14)),
                ) {
                  Text("Ver Carteira", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }
}
