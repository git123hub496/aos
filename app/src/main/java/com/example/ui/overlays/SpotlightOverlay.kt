package com.example.ui.overlays

import com.example.ui.theme.LuminaMotion
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InstalledApp
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.glass.compatBlur
import com.example.ui.icons.LuminaSquircleIcon
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.tabular
import java.util.Locale

@Composable
fun SpotlightSearchOverlay(
  state: LuminaUiState,
  originRect: Rect,
  rootWidthPx: Float,
  rootHeightPx: Float,
  onQueryChange: (String) -> Unit,
  onDismiss: () -> Unit,
  onLaunchApp: (InstalledApp) -> Unit,
  onLaunchCalculator: () -> Unit,
) {
  val morphProgress by animateFloatAsState(
    targetValue = if (state.spotlightOpen) 1f else 0f,
    animationSpec = LuminaMotion.fluid(),
    label = "spotlightMorph",
  )

  val morphBlur by animateDpAsState(
    targetValue = if (state.spotlightOpen) 0.dp else 18.dp,
    animationSpec = LuminaMotion.fluid(),
    label = "spotlightMorphBlur",
  )

  if (morphProgress <= 0.01f && !state.spotlightOpen) return

  val pivotX =
    if (!originRect.isEmpty && rootWidthPx > 0f) (originRect.center.x / rootWidthPx).coerceIn(0.1f, 0.9f)
    else 0.5f
  val pivotY =
    if (!originRect.isEmpty && rootHeightPx > 0f) (originRect.center.y / rootHeightPx).coerceIn(0.1f, 0.92f)
    else 0.82f

  val query = state.spotlightQuery.trim()
  val filteredApps =
    remember(query, state.installedApps) {
      if (query.isEmpty()) state.installedApps.take(8)
      else state.installedApps.filter {
        it.title.contains(query, ignoreCase = true) ||
          it.packageName.contains(query, ignoreCase = true) ||
          it.category.title.contains(query, ignoreCase = true)
      }
    }
  val conversionResult = remember(query) { evaluateSpotlightConversionOrMath(query) }

  val scale = (0.35f + 0.65f * morphProgress).coerceAtLeast(0.05f)

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.24f * morphProgress.coerceIn(0f, 1f)))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        )
        .padding(top = 64.dp, start = 18.dp, end = 18.dp, bottom = 36.dp),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 580.dp)
          .fillMaxSize()
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = morphProgress.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(pivotX, pivotY)
          }
          .compatBlur(morphBlur)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("spotlight_input_bar"),
        shape = RoundedCornerShape(50),
        blurRadius = 28.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(20.dp))
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (state.spotlightQuery.isEmpty()) {
              Text(
                text = "Search apps, math (e.g. 24*15, 72f to c)",
                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.68f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = state.spotlightQuery,
              onValueChange = onQueryChange,
              singleLine = true,
              cursorBrush = SolidColor(LuminaCyan),
              textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium),
              modifier = Modifier.fillMaxWidth().testTag("spotlight_text_field"),
            )
          }
          if (state.spotlightQuery.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
              Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = Color.White)
            }
          } else {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Search", tint = Color.White)
            }
          }
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (conversionResult != null) {
          item {
            LiquidGlassSurface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("spotlight_conversion_card")
                  .clickable(onClick = onLaunchCalculator),
              shape = LuminaSquircleShape,
              blurRadius = 28.dp,
              tintColor = LuminaCyan,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                Column {
                  Text(
                    text = conversionResult.first,
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.78f)),
                  )
                  Text(
                    text = conversionResult.second,
                    style = MaterialTheme.typography.headlineMedium.tabular().copy(color = Color.White),
                  )
                }
              }
            }
          }
        }

        if (filteredApps.isNotEmpty()) {
          item {
            LiquidGlassSurface(
              modifier = Modifier.fillMaxWidth(),
              shape = LuminaSquircleShape,
              blurRadius = 28.dp,
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = if (query.isEmpty()) "Suggested Apps" else "Applications",
                  style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.75f)),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                  items(filteredApps, key = { it.id }) { app ->
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                      modifier =
                        Modifier
                          .width(64.dp)
                          .testTag("spotlight_app_${app.packageName}")
                          .clickable { onLaunchApp(app) },
                    ) {
                      LuminaSquircleIcon(
                        app = app,
                        size = 54.dp,
                        iconStyle = state.iconStyle,
                        iconTintColor = state.iconTint.color,
                        styledBitmap = state.styledIcons[app.id],
                      )
                      Text(
                        text = app.title,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }
            }
          }

          if (query.isNotEmpty()) {
            items(filteredApps, key = { "row_${it.id}" }) { app ->
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().clickable { onLaunchApp(app) },
                shape = LuminaSquircleShape,
                blurRadius = 26.dp,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  LuminaSquircleIcon(
                    app = app,
                    size = 40.dp,
                    iconStyle = state.iconStyle,
                    iconTintColor = state.iconTint.color,
                    styledBitmap = state.styledIcons[app.id],
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = app.title,
                      style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = app.category.title,
                      style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.7f)),
                    )
                  }
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open ${app.title}",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun evaluateSpotlightConversionOrMath(raw: String): Pair<String, String>? {
  if (raw.isBlank()) return null
  val lower = raw.lowercase(Locale.US).replace(" ", "")

  val unitMatch = Regex("^(-?\\d+(?:\\.\\d+)?)(f|c|km|mi|kg|lb)to(f|c|km|mi|kg|lb)$").find(lower)
  if (unitMatch != null) {
    val value = unitMatch.groupValues[1].toDoubleOrNull() ?: return null
    val from = unitMatch.groupValues[2]
    val to = unitMatch.groupValues[3]
    val converted =
      when ("$from->$to") {
        "f->c" -> String.format(Locale.US, "%.1f °C", (value - 32.0) * 5.0 / 9.0)
        "c->f" -> String.format(Locale.US, "%.1f °F", value * 9.0 / 5.0 + 32.0)
        "km->mi" -> String.format(Locale.US, "%.2f mi", value * 0.621371)
        "mi->km" -> String.format(Locale.US, "%.2f km", value * 1.60934)
        "kg->lb" -> String.format(Locale.US, "%.2f lb", value * 2.20462)
        "lb->kg" -> String.format(Locale.US, "%.2f kg", value / 2.20462)
        else -> return null
      }
    return "Unit Conversion ($from to $to)" to converted
  }

  val mathMatch = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").find(lower)
  if (mathMatch != null) {
    val a = mathMatch.groupValues[1].toDoubleOrNull() ?: return null
    val op = mathMatch.groupValues[2]
    val b = mathMatch.groupValues[3].toDoubleOrNull() ?: return null
    val res =
      when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b == 0.0) return null else a / b
        else -> return null
      }
    val formatted =
      if (res == res.toLong().toDouble()) res.toLong().toString()
      else String.format(Locale.US, "%.4f", res).trimEnd('0').trimEnd('.')
    return "Quick Calculation" to formatted
  }

  return null
}
