package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.AddedAndroidWidget
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.theme.LuminaAmber
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.tabular
import com.example.widgets.LauncherWidgetHostManager

@Composable
fun WeatherWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val w = state.weather
  val weatherIcon =
    when {
      !w.hasLocationPermission -> Icons.Rounded.LocationOff
      w.weatherCode == 0 -> Icons.Rounded.WbSunny
      w.weatherCode in 1..48 -> Icons.Rounded.WbCloudy
      w.weatherCode in 51..67 || w.weatherCode in 80..82 -> Icons.Rounded.Grain
      w.weatherCode in 71..86 -> Icons.Rounded.AcUnit
      w.weatherCode >= 95 -> Icons.Rounded.Thunderstorm
      else -> Icons.Rounded.WbSunny
    }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(152.dp)
          .testTag("widget_weather")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
      tintColor = Color(0xFF2563EB),
      glassAlphaScale = 0.72f,
      contentAlignment = Alignment.TopStart,
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = w.cityName,
              style = MaterialTheme.typography.titleMedium.copy(
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (w.hasLocationPermission) {
              Icon(
                imageVector = Icons.Rounded.NearMe,
                contentDescription = "Current location",
                tint = Color.White,
                modifier = Modifier.size(13.dp),
              )
            }
          }

          Text(
            text = w.tempF?.let { "${it}°" } ?: "--°",
            style = MaterialTheme.typography.displayLarge.tabular().copy(
              color = Color.White,
              fontSize = 44.sp,
              lineHeight = 48.sp,
              fontWeight = FontWeight.Light,
            ),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(
            imageVector = weatherIcon,
            contentDescription = w.conditionLabel,
            tint = if (w.weatherCode == 0 && w.hasLocationPermission) LuminaAmber else Color.White,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = w.conditionLabel,
            style = MaterialTheme.typography.labelMedium.copy(
              color = Color.White,
              fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (w.highF != null && w.lowF != null) "H:${w.highF}°  L:${w.lowF}°"
              else if (!w.hasLocationPermission) "Allow Location"
              else "Live GPS",
            style = MaterialTheme.typography.labelSmall.tabular().copy(
              color = Color.White.copy(alpha = 0.85f),
            ),
          )
        }
      }
    }

    Text(
      text = "Weather",
      style = MaterialTheme.typography.labelSmall.copy(
        color = Color.White,
        shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
      ),
    )
  }
}

@Composable
fun CalendarAgendaWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(152.dp)
          .testTag("widget_calendar")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
      contentAlignment = Alignment.TopStart,
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = state.currentDateLabel,
            style = MaterialTheme.typography.labelSmall.copy(
              color = LuminaCoral,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp,
            ),
          )
          Text(
            text = state.currentDayNumber,
            style = MaterialTheme.typography.displayMedium.tabular().copy(
              color = Color.White,
              fontSize = 32.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }

        if (state.calendarEvents.isEmpty()) {
          Text(
            text = "No Events Today",
            style = MaterialTheme.typography.bodyMedium.copy(
              color = Color.White.copy(alpha = 0.78f),
            ),
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.calendarEvents.take(2).forEach { event ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .width(3.dp)
                      .height(22.dp)
                      .clip(CircleShape)
                      .background(event.accentColor),
                )
                Column {
                  Text(
                    text = event.title,
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = event.timeRange,
                    style = MaterialTheme.typography.labelSmall.tabular().copy(
                      color = Color.White.copy(alpha = 0.66f),
                      fontSize = 10.sp,
                    ),
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }
    }

    Text(
      text = "Calendar",
      style = MaterialTheme.typography.labelSmall.copy(
        color = Color.White,
        shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
      ),
    )
  }
}

@Composable
fun AndroidWidgetHostCard(
  widget: AddedAndroidWidget,
  hostManager: LauncherWidgetHostManager,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val hostView = remember(widget.appWidgetId) { hostManager.createHostView(context, widget.appWidgetId) }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(if (widget.spanRows >= 2) 160.dp else 96.dp)
          .testTag("android_widget_${widget.appWidgetId}"),
      shape = LuminaSquircleShape,
      blurRadius = 26.dp,
      interactivePress = false,
    ) {
      if (hostView != null) {
        AndroidView(
          factory = { hostView },
          modifier = Modifier.fillMaxSize().padding(6.dp).clip(LuminaSquircleShape),
        )
      } else {
        Row(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.Widgets, contentDescription = widget.label, tint = Color.White)
          Text(
            text = widget.label,
            style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    Text(
      text = widget.label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = Color.White,
        shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
