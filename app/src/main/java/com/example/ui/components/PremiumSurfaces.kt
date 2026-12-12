package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.UserLevelTier
import com.example.ui.theme.QrCashThemeTokens
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AtmosphericVaultBackground(
  modifier: Modifier = Modifier,
  reducedMotion: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  val infinite = rememberInfiniteTransition(label = "ambient_particles")
  val drift by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(14000, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "particle_drift",
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(colors.voidBackground),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      // Volumetric radial glows
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            colors.cyberPurple.copy(alpha = if (colors.isDark) 0.22f else 0.09f),
            Color.Transparent,
          ),
          center = Offset(w * 0.85f, h * 0.12f),
          radius = w * 0.72f,
        ),
        radius = w * 0.72f,
        center = Offset(w * 0.85f, h * 0.12f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            colors.cyanNeon.copy(alpha = if (colors.isDark) 0.14f else 0.07f),
            Color.Transparent,
          ),
          center = Offset(w * 0.15f, h * 0.35f),
          radius = w * 0.65f,
        ),
        radius = w * 0.65f,
        center = Offset(w * 0.15f, h * 0.35f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            colors.goldPrimary.copy(alpha = if (colors.isDark) 0.08f else 0.05f),
            Color.Transparent,
          ),
          center = Offset(w * 0.5f, h * 0.85f),
          radius = w * 0.6f,
        ),
        radius = w * 0.6f,
        center = Offset(w * 0.5f, h * 0.85f),
      )

      // Subtle floating orbital energy motes
      val effectiveDrift = if (reducedMotion) 0.5f else drift
      val motes = listOf(
        Triple(0.14f, 0.18f, colors.cyanNeon),
        Triple(0.82f, 0.24f, colors.goldPrimary),
        Triple(0.32f, 0.52f, colors.cyberPurple),
        Triple(0.74f, 0.68f, colors.emeraldCredit),
        Triple(0.20f, 0.82f, colors.electricBlue),
        Triple(0.90f, 0.45f, colors.hyperPink),
      )
      motes.forEachIndexed { idx, (fx, fy, color) ->
        val offsetY = sin((effectiveDrift * Math.PI * 2) + idx).toFloat() * 18f
        val offsetX = cos((effectiveDrift * Math.PI) + idx).toFloat() * 10f
        drawCircle(
          color = color.copy(alpha = if (colors.isDark) 0.45f else 0.25f),
          radius = (2.5f + (idx % 3) * 1.4f),
          center = Offset(w * fx + offsetX, h * fy + offsetY),
        )
      }
    }
    content()
  }
}

@Composable
fun GlassVaultSurface(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  accentColor: Color = QrCashThemeTokens.colors.cyanNeon,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = QrCashThemeTokens.colors
  val shape = RoundedCornerShape(cornerRadius)
  val borderBrush = Brush.linearGradient(
    colors = listOf(
      accentColor.copy(alpha = if (colors.isDark) 0.45f else 0.35f),
      colors.glassBorder,
      colors.cyberPurple.copy(alpha = if (colors.isDark) 0.30f else 0.20f),
    ),
  )

  val surfaceModifier = modifier
    .clip(shape)
    .background(
      brush = Brush.verticalGradient(
        colors = listOf(
          colors.glassSurface,
          colors.deepSurface.copy(alpha = if (colors.isDark) 0.92f else 0.96f),
        ),
      ),
    )
    .border(width = 1.dp, brush = borderBrush, shape = shape)
    .let { base ->
      if (onClick != null) base.clickable(onClick = onClick) else base
    }
    .padding(18.dp)

  Column(modifier = surfaceModifier, content = content)
}

@Composable
fun AnimatedLongCounter(
  targetValue: Long,
  reducedMotion: Boolean = false,
  suffix: String = "",
  style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMedium,
  color: Color = QrCashThemeTokens.colors.textPrimary,
) {
  val clamped = targetValue.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
  val animated by animateIntAsState(
    targetValue = clamped,
    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 750, easing = FastOutSlowInEasing),
    label = "counter_anim",
  )
  val formatted = ExactEconomyMath.formatInteger(animated.toLong())
  Text(
    text = if (suffix.isNotEmpty()) "$formatted $suffix" else formatted,
    style = style,
    color = color,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}

@Composable
fun QrLevelEmblem(
  tier: UserLevelTier,
  modifier: Modifier = Modifier,
  size: Dp = 56.dp,
  isUnlocked: Boolean = true,
) {
  val primary = Color(tier.primaryHex)
  val secondary = Color(tier.secondaryHex)
  val alpha = if (isUnlocked) 1f else 0.35f

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = "Emblema Nível ${tier.level} ${tier.name}" },
  ) {
    val w = this.size.width
    val h = this.size.height
    val c = Offset(w / 2f, h / 2f)
    val r = minOf(w, h) * 0.45f
    val sides = (5 + (tier.level % 4)).coerceAtLeast(5)

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(primary.copy(alpha = 0.35f * alpha), Color.Transparent),
        center = c,
        radius = r * 1.2f,
      ),
      radius = r * 1.2f,
      center = c,
    )

    val poly = Path().apply {
      for (i in 0 until sides) {
        val angle = ((i * 360.0 / sides) - 90.0) * (Math.PI / 180.0)
        val px = c.x + (cos(angle) * r).toFloat()
        val py = c.y + (sin(angle) * r).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
      }
      close()
    }
    drawPath(
      path = poly,
      brush = Brush.linearGradient(
        colors = listOf(primary.copy(alpha = alpha), secondary.copy(alpha = alpha)),
        start = Offset(0f, 0f),
        end = Offset(w, h),
      ),
    )

    val inner = Path().apply {
      val ir = r * 0.62f
      for (i in 0 until sides) {
        val angle = ((i * 360.0 / sides) - 90.0) * (Math.PI / 180.0)
        val px = c.x + (cos(angle) * ir).toFloat()
        val py = c.y + (sin(angle) * ir).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
      }
      close()
    }
    drawPath(path = inner, color = Color(0xFF0A0D1A).copy(alpha = 0.78f))
    drawPath(
      path = poly,
      color = Color.White.copy(alpha = 0.4f * alpha),
      style = Stroke(width = (r * 0.06f).coerceAtLeast(1.5f)),
    )
    drawCircle(
      color = primary.copy(alpha = alpha),
      radius = r * 0.22f,
      center = c,
    )
  }
}

@Composable
fun QrCodeMatrixArt(
  seedText: String,
  modifier: Modifier = Modifier,
  size: Dp = 160.dp,
) {
  val colors = QrCashThemeTokens.colors
  Canvas(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(20.dp))
      .background(Color.White)
      .padding(14.dp)
      .semantics { contentDescription = "QR Code de indicação $seedText" },
  ) {
    val grid = 11
    val cell = this.size.width / grid
    val dark = Color(0xFF080A14)
    val accent = colors.cyberPurple

    fun drawFinder(ox: Int, oy: Int) {
      for (y in 0..2) {
        for (x in 0..2) {
          val isBorder = x == 0 || x == 2 || y == 0 || y == 2
          val isCenter = x == 1 && y == 1
          if (isBorder || isCenter) {
            drawRect(
              color = if (isCenter) accent else dark,
              topLeft = Offset((ox + x) * cell, (oy + y) * cell),
              size = androidx.compose.ui.geometry.Size(cell * 0.9f, cell * 0.9f),
            )
          }
        }
      }
    }
    drawFinder(0, 0)
    drawFinder(grid - 3, 0)
    drawFinder(0, grid - 3)

    val hash = seedText.hashCode()
    for (y in 0 until grid) {
      for (x in 0 until grid) {
        val inTopLeft = x < 4 && y < 4
        val inTopRight = x >= grid - 4 && y < 4
        val inBotLeft = x < 4 && y >= grid - 4
        if (!inTopLeft && !inTopRight && !inBotLeft) {
          val bit = ((hash xor (x * 31 + y * 17)) and 3) != 0
          if (bit && ((x + y) % 2 == 0 || (x * y) % 3 == 0)) {
            drawRect(
              color = dark,
              topLeft = Offset(x * cell, y * cell),
              size = androidx.compose.ui.geometry.Size(cell * 0.86f, cell * 0.86f),
            )
          }
        }
      }
    }
  }
}

data class MainNavTab(
  val route: String,
  val label: String,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val testTag: String,
)

val PrimaryNavTabs = listOf(
  MainNavTab("home", "Início", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
  MainNavTab("activities", "Atividades", Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_activities"),
  MainNavTab("scan", "Escanear", Icons.Filled.QrCodeScanner, Icons.Filled.QrCodeScanner, "nav_scan"),
  MainNavTab("rewards", "Recompensas", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_rewards"),
  MainNavTab("wallet", "Carteira", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
)

@Composable
fun QrCashBottomBar(
  currentRoute: String,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = QrCashThemeTokens.colors

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    // Floating glass capsule bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(68.dp)
        .shadow(16.dp, RoundedCornerShape(30.dp), ambientColor = colors.cyberPurple.copy(alpha = 0.25f))
        .clip(RoundedCornerShape(30.dp))
        .background(
          Brush.horizontalGradient(
            listOf(
              colors.deepSurface.copy(alpha = 0.96f),
              colors.glassSurface.copy(alpha = 0.98f),
              colors.deepSurface.copy(alpha = 0.96f),
            ),
          ),
        )
        .border(1.dp, colors.glassBorder, RoundedCornerShape(30.dp))
        .padding(horizontal = 6.dp),
      horizontalArrangement = Arrangement.SpaceAround,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PrimaryNavTabs.forEach { tab ->
        val selected = currentRoute == tab.route
        if (tab.route == "scan") {
          // Spacer for elevated central Scan orb
          Spacer(modifier = Modifier.width(68.dp))
        } else {
          Column(
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(20.dp))
              .clickable { onNavigate(tab.route) }
              .testTag(tab.testTag)
              .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
              contentDescription = tab.label,
              tint = if (selected) colors.cyanNeon else colors.textSecondary,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = if (selected) colors.cyanNeon else colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Elevated central Scan orb
    val scanSelected = currentRoute == "scan"
    Box(
      modifier = Modifier
        .offset(y = (-16).dp)
        .size(66.dp)
        .shadow(
          elevation = 18.dp,
          shape = CircleShape,
          ambientColor = colors.cyanNeon,
          spotColor = colors.cyberPurple,
        )
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            colors = if (scanSelected) {
              listOf(colors.goldPrimary, colors.cyanNeon)
            } else {
              listOf(colors.cyberPurple, colors.electricBlue, colors.cyanNeon)
            },
          ),
        )
        .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
        .clickable { onNavigate("scan") }
        .testTag("nav_scan")
        .semantics { contentDescription = "Escanear nota fiscal" },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.QrCodeScanner,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(30.dp),
      )
    }
  }
}

@Composable
fun QrCashNavRail(
  currentRoute: String,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = QrCashThemeTokens.colors
  NavigationRail(
    modifier = modifier,
    containerColor = colors.deepSurface.copy(alpha = 0.94f),
    windowInsets = WindowInsets(0, 0, 0, 0),
  ) {
    Spacer(modifier = Modifier.height(16.dp))
    PrimaryNavTabs.forEach { tab ->
      val selected = currentRoute == tab.route
      NavigationRailItem(
        selected = selected,
        onClick = { onNavigate(tab.route) },
        modifier = Modifier.testTag(tab.testTag),
        icon = {
          Icon(
            imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
            contentDescription = tab.label,
            tint = if (tab.route == "scan") colors.goldPrimary else if (selected) colors.cyanNeon else colors.textSecondary,
          )
        },
        label = {
          Text(
            text = tab.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
      )
    }
  }
}
