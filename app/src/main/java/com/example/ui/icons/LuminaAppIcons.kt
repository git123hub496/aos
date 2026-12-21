package com.example.ui.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.IconStyleMode
import com.example.model.InstalledApp
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape

@Composable
fun LuminaSquircleIcon(
  app: InstalledApp,
  size: Dp = 62.dp,
  iconStyle: IconStyleMode = IconStyleMode.DEFAULT,
  iconTintColor: Color? = null,
  styledBitmap: ImageBitmap? = null,
  modifier: Modifier = Modifier,
) {
  val isGlass = iconStyle == IconStyleMode.GLASS
  val isDark = iconStyle == IconStyleMode.DARK

  val effectiveBitmap =
    remember(app.id, app.icon, iconStyle, iconTintColor, styledBitmap) {
      styledBitmap ?: IconThemeEngine.transformIcon(app.icon, iconStyle, iconTintColor)
    }

  val containerBg =
    when {
      isGlass -> Color.Transparent
      isDark -> Color(0xFF141822)
      else -> app.iconBgColor
    }

  LiquidGlassSurface(
    modifier = modifier.size(size),
    shape = LuminaSquircleShape,
    blurRadius = if (isGlass) 24.dp else 20.dp,
    tintColor = if (isGlass) iconTintColor else null,
    elevationShadow = 10.dp,
    refractionStrength = if (isGlass) 14f else 10f,
    // Sample live backdrop when Glass mode is selected so icons look genuinely translucent.
    showBackdrop = isGlass,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .clip(LuminaSquircleShape)
          .background(containerBg),
      contentAlignment = Alignment.Center,
    ) {
      if (effectiveBitmap != null) {
        Image(
          bitmap = effectiveBitmap,
          contentDescription = app.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.Apps,
          contentDescription = app.title,
          tint = if (isGlass || isDark) (iconTintColor ?: Color.White) else Color(0xFF0F172A),
          modifier = Modifier.size(size * 0.52f),
        )
      }
    }
  }
}
