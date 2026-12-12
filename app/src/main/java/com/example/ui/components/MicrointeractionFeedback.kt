package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.UserLevelTier
import com.example.ui.theme.QrCashThemeTokens
import java.util.Locale

data class QrXpMicrointeractionEvent(
  val id: String,
  val deltaXp: Long,
  val sourceLabel: String,
  val isDebit: Boolean = false,
  val leveledUpTo: UserLevelTier? = null,
)

/**
 * Triggers project-wide contextual tactile and optional acoustic microinteraction feedback
 * strictly respecting user accessibility/preference toggles.
 */
fun dispatchQrXpMicrointeractionFeedback(
  haptics: HapticFeedback,
  hapticsEnabled: Boolean,
  soundEffectsEnabled: Boolean,
  isLevelUp: Boolean = false,
) {
  if (hapticsEnabled) {
    runCatching {
      haptics.performHapticFeedback(
        if (isLevelUp) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
      )
    }
  }
  if (soundEffectsEnabled) {
    runCatching {
      val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
      tone.startTone(
        if (isLevelUp) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP,
        if (isLevelUp) 130 else 75,
      )
      tone.release()
    }
  }
}

@Composable
fun QrXpMicrointeractionPulseBanner(
  event: QrXpMicrointeractionEvent?,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = QrCashThemeTokens.colors

  AnimatedVisibility(
    visible = event != null,
    enter = if (reducedMotion) fadeIn() else fadeIn() + slideInVertically { -it / 2 } + scaleIn(initialScale = 0.92f),
    exit = if (reducedMotion) fadeOut() else fadeOut() + slideOutVertically { -it / 2 },
    modifier = modifier
      .statusBarsPadding()
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    event?.let { ev ->
      val accent = when {
        ev.leveledUpTo != null -> colors.goldPrimary
        ev.isDebit -> colors.cyberPurple
        else -> colors.cyanNeon
      }
      val signedXp = if (ev.isDebit) {
        "-${ExactEconomyMath.formatInteger(ev.deltaXp)} QR-XP"
      } else {
        "+${ExactEconomyMath.formatInteger(ev.deltaXp)} QR-XP"
      }

      Surface(
        shape = RoundedCornerShape(50),
        color = colors.deepSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.75f)),
        shadowElevation = 10.dp,
        modifier = Modifier.testTag("qrxp_microinteraction_banner"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          QrXpCrystal(
            size = 26.dp,
            animate = !reducedMotion,
            reducedMotion = reducedMotion,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = signedXp,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = accent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = ev.leveledUpTo?.let { "Evolução: Nível ${String.format(Locale.US, "%02d", it.level)} ${it.name}" }
                ?: ev.sourceLabel,
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
