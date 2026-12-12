package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.DeepAmberGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RoyalGold
import kotlin.math.cos
import kotlin.math.sin

/**
 * QR-COIN: Primary 3D metallic gold coin with QR-matrix core, serrated rim,
 * dynamic specular reflection, and gentle orbital rotation.
 */
@Composable
fun QrCoin3D(
  modifier: Modifier = Modifier,
  size: Dp = 72.dp,
  animate: Boolean = true,
  reducedMotion: Boolean = false,
  contentDescriptionText: String = "Moeda digital QR-COIN",
) {
  val transition = rememberInfiniteTransition(label = "qr_coin_anim")
  val shimmerPhase by transition.animateFloat(
    initialValue = -0.4f,
    targetValue = 1.4f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "coin_shimmer",
  )
  val tiltAngle by transition.animateFloat(
    initialValue = -10f,
    targetValue = 10f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "coin_tilt",
  )

  val effectiveTilt = if (animate && !reducedMotion) tiltAngle else 0f
  val effectiveShimmer = if (animate && !reducedMotion) shimmerPhase else 0.35f

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = contentDescriptionText }
      .graphicsLayer {
        rotationY = effectiveTilt
        cameraDistance = 12f * density
      },
  ) {
    val w = this.size.width
    val h = this.size.height
    val radius = minOf(w, h) * 0.46f
    val center = Offset(w / 2f, h / 2f)

    // Soft golden ambient aura
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(RoyalGold.copy(alpha = 0.38f), Color.Transparent),
        center = center,
        radius = radius * 1.18f,
      ),
      radius = radius * 1.18f,
      center = center,
    )

    // 3D depth rim shadow
    drawCircle(
      color = Color(0xFF7A4900),
      radius = radius,
      center = Offset(center.x + radius * 0.04f, center.y + radius * 0.06f),
    )

    // Metallic outer body
    drawCircle(
      brush = Brush.linearGradient(
        colors = listOf(
          Color(0xFFFFE799),
          RoyalGold,
          DeepAmberGold,
          Color(0xFFFFDF78),
        ),
        start = Offset(0f, 0f),
        end = Offset(w, h),
      ),
      radius = radius,
      center = center,
    )

    // Serrated coin edge ticks
    val tickCount = 24
    for (i in 0 until tickCount) {
      val angle = (i * 360f / tickCount) * (Math.PI / 180.0)
      val rIn = radius * 0.89f
      val rOut = radius * 0.96f
      drawLine(
        color = Color(0xFF8C5500).copy(alpha = 0.55f),
        start = Offset(center.x + (cos(angle) * rIn).toFloat(), center.y + (sin(angle) * rIn).toFloat()),
        end = Offset(center.x + (cos(angle) * rOut).toFloat(), center.y + (sin(angle) * rOut).toFloat()),
        strokeWidth = (radius * 0.03f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
      )
    }

    // Inner recessed obsidian medallion for high-contrast QR emblem
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFF1A1508), Color(0xFF0A0906)),
        center = center,
        radius = radius * 0.72f,
      ),
      radius = radius * 0.72f,
      center = center,
    )

    // Inner beveled gold ring
    drawCircle(
      color = RoyalGold.copy(alpha = 0.85f),
      radius = radius * 0.72f,
      center = center,
      style = Stroke(width = radius * 0.055f),
    )

    // Stylized geometric QR Finder Squares inside coin
    val q = radius * 0.34f
    val box = q * 0.62f
    val strokeW = (radius * 0.055f).coerceAtLeast(1.5f)
    val qrPositions = listOf(
      Offset(center.x - q, center.y - q),
      Offset(center.x + q - box, center.y - q),
      Offset(center.x - q, center.y + q - box),
    )
    qrPositions.forEach { topLeft ->
      drawRoundRect(
        color = RoyalGold,
        topLeft = topLeft,
        size = Size(box, box),
        cornerRadius = CornerRadius(box * 0.22f),
        style = Stroke(width = strokeW),
      )
      drawRoundRect(
        color = NeonCyan,
        topLeft = Offset(topLeft.x + box * 0.3f, topLeft.y + box * 0.3f),
        size = Size(box * 0.4f, box * 0.4f),
        cornerRadius = CornerRadius(box * 0.1f),
      )
    }
    // Bottom-right QR matrix data dots
    val dotSize = box * 0.36f
    drawRoundRect(
      color = RoyalGold,
      topLeft = Offset(center.x + q * 0.15f, center.y + q * 0.15f),
      size = Size(dotSize, dotSize),
      cornerRadius = CornerRadius(2f),
    )
    drawRoundRect(
      color = NeonCyan,
      topLeft = Offset(center.x + q * 0.62f, center.y + q * 0.62f),
      size = Size(dotSize, dotSize),
      cornerRadius = CornerRadius(2f),
    )

    // Dynamic metallic specular sweep
    val sweepX = w * effectiveShimmer
    drawCircle(
      brush = Brush.linearGradient(
        colors = listOf(
          Color.Transparent,
          Color.White.copy(alpha = 0.28f),
          Color.Transparent,
        ),
        start = Offset(sweepX - radius * 0.4f, 0f),
        end = Offset(sweepX + radius * 0.4f, h),
      ),
      radius = radius,
      center = center,
    )
  }
}

/**
 * U$-D: Modern layered emerald-green banknote icon with metallic security stripe,
 * central seal, and crisp vector "$" emblem aligned with the app's premium palette.
 */
@Composable
fun UsdUnitEmblem(
  modifier: Modifier = Modifier,
  size: Dp = 56.dp,
  animate: Boolean = true,
  reducedMotion: Boolean = false,
  contentDescriptionText: String = "Unidade de crédito U\$-D",
) {
  val transition = rememberInfiniteTransition(label = "usd_unit_anim")
  val floatOffset by transition.animateFloat(
    initialValue = -1.5f,
    targetValue = 1.5f,
    animationSpec = infiniteRepeatable(
      animation = tween(2200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "usd_float",
  )
  val shimmer by transition.animateFloat(
    initialValue = -0.3f,
    targetValue = 1.3f,
    animationSpec = infiniteRepeatable(
      animation = tween(2800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "usd_shimmer",
  )
  val effectiveFloat = if (animate && !reducedMotion) floatOffset else 0f
  val effectiveShimmer = if (animate && !reducedMotion) shimmer else 0.4f

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = contentDescriptionText },
  ) {
    val w = this.size.width
    val h = this.size.height
    val c = Offset(w / 2f, h / 2f + (effectiveFloat * density))
    val noteW = w * 0.78f
    val noteH = h * 0.46f
    val corner = CornerRadius(noteH * 0.18f)

    // Soft emerald ambient glow
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(EmeraldGreen.copy(alpha = 0.34f), Color.Transparent),
        center = c,
        radius = minOf(w, h) * 0.52f,
      ),
      radius = minOf(w, h) * 0.52f,
      center = c,
    )

    // Back fanned green banknote
    rotate(degrees = -12f, pivot = c) {
      val backTopLeft = Offset(c.x - noteW / 2f - w * 0.03f, c.y - noteH / 2f - h * 0.05f)
      drawRoundRect(
        brush = Brush.linearGradient(
          colors = listOf(Color(0xFF0A5C43), Color(0xFF063D2D)),
          start = backTopLeft,
          end = Offset(backTopLeft.x + noteW, backTopLeft.y + noteH),
        ),
        topLeft = backTopLeft,
        size = Size(noteW, noteH),
        cornerRadius = corner,
      )
      drawRoundRect(
        color = EmeraldGreen.copy(alpha = 0.45f),
        topLeft = backTopLeft,
        size = Size(noteW, noteH),
        cornerRadius = corner,
        style = Stroke(width = (w * 0.022f).coerceAtLeast(1.2f)),
      )
    }

    // Front hero green banknote
    rotate(degrees = 5f, pivot = c) {
      val frontTopLeft = Offset(c.x - noteW / 2f + w * 0.02f, c.y - noteH / 2f + h * 0.04f)
      val frontCenter = Offset(frontTopLeft.x + noteW / 2f, frontTopLeft.y + noteH / 2f)

      // Depth shadow under front note
      drawRoundRect(
        color = Color(0xFF021F16).copy(alpha = 0.75f),
        topLeft = Offset(frontTopLeft.x + w * 0.015f, frontTopLeft.y + h * 0.03f),
        size = Size(noteW, noteH),
        cornerRadius = corner,
      )

      // Main emerald gradient body
      drawRoundRect(
        brush = Brush.linearGradient(
          colors = listOf(
            Color(0xFF22F3AF),
            EmeraldGreen,
            Color(0xFF0B8F65),
            Color(0xFF0F6B4E),
          ),
          start = frontTopLeft,
          end = Offset(frontTopLeft.x + noteW, frontTopLeft.y + noteH),
        ),
        topLeft = frontTopLeft,
        size = Size(noteW, noteH),
        cornerRadius = corner,
      )

      // Recessed inner security frame
      val inset = noteH * 0.12f
      drawRoundRect(
        color = Color(0xFF053828).copy(alpha = 0.72f),
        topLeft = Offset(frontTopLeft.x + inset, frontTopLeft.y + inset),
        size = Size(noteW - inset * 2f, noteH - inset * 2f),
        cornerRadius = CornerRadius(noteH * 0.11f),
        style = Stroke(width = (w * 0.02f).coerceAtLeast(1.1f)),
      )

      // Metallic cyan/gold security stripe
      val stripeX = frontTopLeft.x + noteW * 0.22f
      drawRect(
        brush = Brush.verticalGradient(
          listOf(NeonCyan.copy(alpha = 0.85f), RoyalGold.copy(alpha = 0.85f), EmeraldGreen),
        ),
        topLeft = Offset(stripeX, frontTopLeft.y + inset * 0.5f),
        size = Size(noteW * 0.055f, noteH - inset),
      )

      // Central recessed medallion seal
      val sealRadius = noteH * 0.34f
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(Color(0xFF072B20), Color(0xFF041C15)),
          center = frontCenter,
          radius = sealRadius,
        ),
        radius = sealRadius,
        center = frontCenter,
      )
      drawCircle(
        color = Color(0xFFB7FFE7).copy(alpha = 0.85f),
        radius = sealRadius,
        center = frontCenter,
        style = Stroke(width = (w * 0.024f).coerceAtLeast(1.2f)),
      )

      // Stylized modern "$" glyph inside central seal
      val sw = (sealRadius * 0.2f).coerceAtLeast(1.6f)
      val sh = sealRadius * 0.58f
      val sx = sealRadius * 0.34f
      // Vertical bar
      drawLine(
        color = RoyalGold,
        start = Offset(frontCenter.x, frontCenter.y - sh * 1.15f),
        end = Offset(frontCenter.x, frontCenter.y + sh * 1.15f),
        strokeWidth = sw * 0.85f,
        cap = StrokeCap.Round,
      )
      // S-curve path
      val dollarS = Path().apply {
        moveTo(frontCenter.x + sx, frontCenter.y - sh * 0.58f)
        cubicTo(
          frontCenter.x + sx * 0.4f, frontCenter.y - sh * 0.95f,
          frontCenter.x - sx * 1.25f, frontCenter.y - sh * 0.78f,
          frontCenter.x - sx * 0.9f, frontCenter.y - sh * 0.22f,
        )
        cubicTo(
          frontCenter.x - sx * 0.6f, frontCenter.y + sh * 0.1f,
          frontCenter.x + sx * 1.1f, frontCenter.y - sh * 0.05f,
          frontCenter.x + sx * 0.92f, frontCenter.y + sh * 0.36f,
        )
        cubicTo(
          frontCenter.x + sx * 0.78f, frontCenter.y + sh * 0.82f,
          frontCenter.x - sx * 0.6f, frontCenter.y + sh * 0.92f,
          frontCenter.x - sx, frontCenter.y + sh * 0.56f,
        )
      }
      drawPath(
        path = dollarS,
        color = Color(0xFFF5FFF9),
        style = Stroke(width = sw, cap = StrokeCap.Round),
      )

      // Corner detail dots on front banknote
      val dotR = (w * 0.022f).coerceAtLeast(1.3f)
      val dotColor = Color(0xFFD6FFF0).copy(alpha = 0.85f)
      drawCircle(dotColor, dotR, Offset(frontTopLeft.x + inset * 1.7f, frontTopLeft.y + inset * 1.7f))
      drawCircle(dotColor, dotR, Offset(frontTopLeft.x + noteW - inset * 1.7f, frontTopLeft.y + inset * 1.7f))
      drawCircle(dotColor, dotR, Offset(frontTopLeft.x + inset * 1.7f, frontTopLeft.y + noteH - inset * 1.7f))
      drawCircle(dotColor, dotR, Offset(frontTopLeft.x + noteW - inset * 1.7f, frontTopLeft.y + noteH - inset * 1.7f))

      // Subtle holographic shimmer sweep across front note
      val sweepX = frontTopLeft.x + noteW * effectiveShimmer
      drawRoundRect(
        brush = Brush.linearGradient(
          colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.24f), Color.Transparent),
          start = Offset(sweepX - noteW * 0.25f, frontTopLeft.y),
          end = Offset(sweepX + noteW * 0.25f, frontTopLeft.y + noteH),
        ),
        topLeft = frontTopLeft,
        size = Size(noteW, noteH),
        cornerRadius = corner,
      )

      // Outer crisp metallic rim
      drawRoundRect(
        color = Color(0xFFB7FFE7).copy(alpha = 0.65f),
        topLeft = frontTopLeft,
        size = Size(noteW, noteH),
        cornerRadius = corner,
        style = Stroke(width = (w * 0.022f).coerceAtLeast(1.2f)),
      )
    }
  }
}

/**
 * QR-XP: Non-redeemable experience crystal fragment in electric blue and cyber purple.
 */
@Composable
fun QrXpCrystal(
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
  animate: Boolean = true,
  reducedMotion: Boolean = false,
  contentDescriptionText: String = "Cristal de experiência QR-XP",
) {
  val transition = rememberInfiniteTransition(label = "xp_crystal_anim")
  val rot by transition.animateFloat(
    initialValue = -6f,
    targetValue = 6f,
    animationSpec = infiniteRepeatable(
      animation = tween(2600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "xp_rot",
  )

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = contentDescriptionText },
  ) {
    val w = this.size.width
    val h = this.size.height
    val c = Offset(w / 2f, h / 2f)
    val r = minOf(w, h) * 0.44f

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(CyberPurple.copy(alpha = 0.36f), Color.Transparent),
        center = c,
        radius = r * 1.25f,
      ),
      radius = r * 1.25f,
      center = c,
    )

    rotate(degrees = if (animate && !reducedMotion) rot else 0f, pivot = c) {
      val crystal = Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + r * 0.65f, c.y - r * 0.25f)
        lineTo(c.x + r * 0.45f, c.y + r * 0.75f)
        lineTo(c.x, c.y + r)
        lineTo(c.x - r * 0.45f, c.y + r * 0.75f)
        lineTo(c.x - r * 0.65f, c.y - r * 0.25f)
        close()
      }
      drawPath(
        path = crystal,
        brush = Brush.linearGradient(
          colors = listOf(NeonCyan, ElectricBlue, CyberPurple),
          start = Offset(c.x - r, c.y - r),
          end = Offset(c.x + r, c.y + r),
        ),
      )
      // Highlight facet
      val facet = Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + r * 0.65f, c.y - r * 0.25f)
        lineTo(c.x, c.y + r * 0.15f)
        close()
      }
      drawPath(path = facet, color = Color.White.copy(alpha = 0.26f))
      drawPath(
        path = crystal,
        color = Color.White.copy(alpha = 0.45f),
        style = Stroke(width = (r * 0.06f).coerceAtLeast(1.4f)),
      )
    }
  }
}
