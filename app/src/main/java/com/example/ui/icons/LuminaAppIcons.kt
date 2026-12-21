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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.InstalledApp
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape

@Composable
fun LuminaSquircleIcon(
  app: InstalledApp,
  size: Dp = 62.dp,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(
    modifier = modifier.size(size),
    shape = LuminaSquircleShape,
    blurRadius = 20.dp,
    tintColor = null,
    elevationShadow = 10.dp,
    refractionStrength = 10f,
    // The opaque app art covers the glass, so sampling a backdrop here would be wasted GPU work.
    showBackdrop = false,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .clip(LuminaSquircleShape)
          .background(app.iconBgColor),
      contentAlignment = Alignment.Center,
    ) {
      if (app.icon != null) {
        Image(
          bitmap = app.icon,
          contentDescription = app.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.Apps,
          contentDescription = app.title,
          tint = Color(0xFF0F172A),
          modifier = Modifier.size(size * 0.52f),
        )
      }
    }
  }
}
