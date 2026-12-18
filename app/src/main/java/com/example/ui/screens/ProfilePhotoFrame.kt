package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserLevelTier
import com.example.ui.components.QrLevelEmblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ProfilePhotoFrame(
  accountId: String,
  tier: UserLevelTier,
  readPhoto: suspend (String) -> Bitmap?,
  savePhoto: suspend (String, Uri) -> Unit,
  onShowFeedback: (String) -> Unit,
  showOptions: Boolean,
  onShowOptions: (Boolean) -> Unit,
) {
  var photo by remember { mutableStateOf<Bitmap?>(null) }
  var revision by remember { mutableStateOf(0) }
  var saving by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  LaunchedEffect(revision) {
    try {
      photo = readPhoto(accountId)
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      onShowFeedback("Não foi possível abrir a foto do perfil.")
    }
  }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) scope.launch {
      saving = true
      try {
        savePhoto(accountId, uri)
        revision++
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        onShowFeedback("Não foi possível salvar a foto. Tente outra imagem.")
      } finally {
        saving = false
      }
    }
  }
  Box(
    modifier = Modifier.size(86.dp).clip(CircleShape)
      .clickable(enabled = !saving, role = Role.Button) { onShowOptions(true) }
      .semantics { contentDescription = "Foto do perfil" },
    contentAlignment = Alignment.Center,
  ) {
    QrLevelEmblem(tier = tier, size = 86.dp)
    photo?.let { image ->
      Image(
        bitmap = image.asImageBitmap(), contentDescription = null,
        contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp).clip(CircleShape),
      )
    }
  }
  if (showOptions && !saving) {
    AlertDialog(
      onDismissRequest = { onShowOptions(false) },
      title = { Text("Foto do perfil") },
      confirmButton = {
        TextButton(onClick = {
          onShowOptions(false)
          try {
            picker.launch("image/*")
          } catch (_: android.content.ActivityNotFoundException) {
            onShowFeedback("Não foi possível abrir o seletor de fotos.")
          }
        }) { Text(if (photo == null) "Adicionar foto" else "Trocar foto") }
      },
      dismissButton = { TextButton(onClick = { onShowOptions(false) }) { Text("Cancelar") } },
    )
  }
}
