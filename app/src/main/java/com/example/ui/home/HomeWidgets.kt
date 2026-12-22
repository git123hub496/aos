package com.example.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.AddedAndroidWidget
import com.example.model.CalendarDayScope
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.theme.LuminaAmber
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.LuminaEmerald
import com.example.ui.theme.tabular
import com.example.widgets.LauncherWidgetHostManager
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun WeatherWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 152.dp,
  spanCols: Int = 2,
  spanRows: Int = 2,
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
          .height(cardHeight)
          .testTag("widget_weather")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
      tintColor = Color(0xFF2563EB),
      glassAlphaScale = 0.72f,
      contentAlignment = Alignment.TopStart,
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactHeight = spanRows <= 1 || maxHeight < 118.dp
        val isWide = spanCols >= 3 || maxWidth >= 220.dp
        val isTall = spanRows >= 3 || maxHeight >= 220.dp

        if (compactHeight) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = w.cityName,
                  style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (w.hasLocationPermission) {
                  Icon(
                    imageVector = Icons.Rounded.NearMe,
                    contentDescription = "Current location",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
              Text(
                text = w.conditionLabel,
                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.85f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = weatherIcon,
                contentDescription = w.conditionLabel,
                tint = if (w.weatherCode == 0 && w.hasLocationPermission) LuminaAmber else Color.White,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = w.tempF?.let { "${it}°" } ?: "--°",
                style = MaterialTheme.typography.headlineSmall.tabular().copy(
                  color = Color.White,
                  fontWeight = FontWeight.Light,
                ),
              )
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize().padding(if (isWide) 18.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = w.cityName,
                    style = MaterialTheme.typography.titleMedium.copy(
                      color = Color.White,
                      fontSize = if (isTall) 17.sp else 15.sp,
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
                    fontSize = if (isTall) 54.sp else 42.sp,
                    lineHeight = if (isTall) 58.sp else 46.sp,
                    fontWeight = FontWeight.Light,
                  ),
                )
              }

              if (isWide) {
                Icon(
                  imageVector = weatherIcon,
                  contentDescription = w.conditionLabel,
                  tint = if (w.weatherCode == 0 && w.hasLocationPermission) LuminaAmber else Color.White,
                  modifier = Modifier.size(if (isTall) 38.dp else 30.dp),
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              if (!isWide) {
                Icon(
                  imageVector = weatherIcon,
                  contentDescription = w.conditionLabel,
                  tint = if (w.weatherCode == 0 && w.hasLocationPermission) LuminaAmber else Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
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
      }
    }

    if (state.showHomeLabels) {
      Text(
        text = "Weather",
        style = MaterialTheme.typography.labelSmall.copy(
          color = Color.White,
          shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
        ),
      )
    }
  }
}

@Composable
fun CalendarAgendaWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 152.dp,
  spanCols: Int = 2,
  spanRows: Int = 2,
) {
  val snap = state.calendarSnapshot
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(cardHeight)
          .testTag("widget_calendar")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
      contentAlignment = Alignment.TopStart,
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactHeight = spanRows <= 1 || maxHeight < 118.dp
        val isWide = spanCols >= 3 || maxWidth >= 220.dp
        val isTall = spanRows >= 3 || maxHeight >= 220.dp
        val maxEventsToShow = if (isTall) 4 else if (compactHeight) 1 else 2

        if (compactHeight) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = state.currentDateLabel.take(3),
                style = MaterialTheme.typography.labelSmall.copy(
                  color = LuminaCoral,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp,
                ),
              )
              Text(
                text = state.currentDayNumber,
                style = MaterialTheme.typography.headlineSmall.tabular().copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              if (!snap.hasPermission) {
                Text(
                  text = "Allow Calendar",
                  style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                )
              } else if (snap.scope == CalendarDayScope.NONE || snap.events.isEmpty()) {
                Text(
                  text = "Nothing happening soon",
                  style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.90f)),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              } else {
                val first = snap.events.first()
                Text(
                  text = first.title,
                  style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = first.timeRange,
                  style = MaterialTheme.typography.labelSmall.tabular().copy(color = Color.White.copy(alpha = 0.74f)),
                  maxLines = 1,
                )
              }
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize().padding(if (isWide) 18.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = state.currentDateLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = LuminaCoral,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (snap.hasPermission && snap.scope == CalendarDayScope.TOMORROW) {
                  Text(
                    text = "TOMORROW",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = LuminaCyan,
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.5.sp,
                    ),
                  )
                }
              }
              Text(
                text = state.currentDayNumber,
                style = MaterialTheme.typography.displayMedium.tabular().copy(
                  color = Color.White,
                  fontSize = if (isTall) 38.sp else 32.sp,
                  fontWeight = FontWeight.Medium,
                ),
              )
            }

            when {
              !snap.hasPermission -> {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Allow Calendar",
                    style = MaterialTheme.typography.labelMedium.copy(
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  )
                  Text(
                    text = "Tap to show events",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = Color.White.copy(alpha = 0.72f),
                    ),
                  )
                }
              }
              snap.scope == CalendarDayScope.NONE || snap.events.isEmpty() -> {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Nothing happening soon",
                    style = MaterialTheme.typography.labelMedium.copy(
                      color = Color.White.copy(alpha = 0.90f),
                      fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Today & tomorrow clear",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = Color.White.copy(alpha = 0.64f),
                      fontSize = 10.sp,
                    ),
                    maxLines = 1,
                  )
                }
              }
              else -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  snap.events.take(maxEventsToShow).forEach { event ->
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
                            color = Color.White.copy(alpha = 0.72f),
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
        }
      }
    }

    if (state.showHomeLabels) {
      Text(
        text = "Calendar",
        style = MaterialTheme.typography.labelSmall.copy(
          color = Color.White,
          shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
        ),
      )
    }
  }
}

@Composable
fun ClockWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 152.dp,
  spanCols: Int = 2,
  spanRows: Int = 2,
) {
  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(1000L)
      nowMillis = System.currentTimeMillis()
    }
  }
  val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
  val hour = cal.get(Calendar.HOUR)
  val minute = cal.get(Calendar.MINUTE)
  val second = cal.get(Calendar.SECOND)

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(cardHeight)
          .testTag("widget_clock")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
    ) {
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        val compactHeight = spanRows <= 1 || maxHeight < 96.dp
        val isWide = spanCols >= 3 || maxWidth >= 220.dp
        val dialSize = (min(maxWidth.value, maxHeight.value) * (if (compactHeight) 0.82f else 0.74f))
          .coerceIn(48f, 168f).dp

        if (compactHeight && isWide) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            AnalogClockFace(
              hour = hour,
              minute = minute,
              second = second,
              modifier = Modifier.size(dialSize),
            )
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = state.currentTimeText,
                style = MaterialTheme.typography.headlineMedium.tabular().copy(
                  color = Color.White,
                  fontWeight = FontWeight.Light,
                ),
              )
              Text(
                text = "${state.currentDateLabel.take(3)}, ${state.currentDayNumber}",
                style = MaterialTheme.typography.labelSmall.copy(color = LuminaCyan),
              )
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isWide) Arrangement.SpaceEvenly else Arrangement.Center,
          ) {
            Box(contentAlignment = Alignment.Center) {
              AnalogClockFace(
                hour = hour,
                minute = minute,
                second = second,
                modifier = Modifier.size(dialSize),
              )
              if (!isWide && !compactHeight) {
                Text(
                  text = state.currentTimeText,
                  style = MaterialTheme.typography.labelSmall.tabular().copy(
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  modifier = Modifier.align(Alignment.BottomCenter),
                )
              }
            }
            if (isWide) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = state.currentTimeText,
                  style = MaterialTheme.typography.displaySmall.tabular().copy(
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                  ),
                )
                Text(
                  text = "${state.currentDateLabel} ${state.currentDayNumber}",
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = LuminaCoral,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
              }
            }
          }
        }
      }
    }

    if (state.showHomeLabels) {
      Text(
        text = "Clock",
        style = MaterialTheme.typography.labelSmall.copy(
          color = Color.White,
          shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
        ),
      )
    }
  }
}

@Composable
private fun AnalogClockFace(
  hour: Int,
  minute: Int,
  second: Int,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)

    drawCircle(
      color = Color.White.copy(alpha = 0.14f),
      radius = radius,
      center = center,
    )
    drawCircle(
      color = Color.White.copy(alpha = 0.36f),
      radius = radius,
      center = center,
      style = Stroke(width = 1.4.dp.toPx()),
    )

    for (i in 0 until 12) {
      val angleRad = Math.toRadians((i * 30 - 90).toDouble())
      val innerR = radius * (if (i % 3 == 0) 0.78f else 0.85f)
      val outerR = radius * 0.94f
      drawLine(
        color = Color.White.copy(alpha = if (i % 3 == 0) 0.90f else 0.45f),
        start = Offset(
          center.x + (cos(angleRad) * innerR).toFloat(),
          center.y + (sin(angleRad) * innerR).toFloat(),
        ),
        end = Offset(
          center.x + (cos(angleRad) * outerR).toFloat(),
          center.y + (sin(angleRad) * outerR).toFloat(),
        ),
        strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }

    val hourDeg = (hour + minute / 60f) * 30f - 90f
    val minDeg = (minute + second / 60f) * 6f - 90f
    val secDeg = second * 6f - 90f

    fun handEnd(deg: Float, frac: Float): Offset {
      val rad = Math.toRadians(deg.toDouble())
      return Offset(
        center.x + (cos(rad) * radius * frac).toFloat(),
        center.y + (sin(rad) * radius * frac).toFloat(),
      )
    }

    drawLine(
      color = Color.White,
      start = center,
      end = handEnd(hourDeg, 0.48f),
      strokeWidth = 3.dp.toPx(),
      cap = StrokeCap.Round,
    )
    drawLine(
      color = Color.White.copy(alpha = 0.92f),
      start = center,
      end = handEnd(minDeg, 0.72f),
      strokeWidth = 2.dp.toPx(),
      cap = StrokeCap.Round,
    )
    drawLine(
      color = LuminaCoral,
      start = center,
      end = handEnd(secDeg, 0.78f),
      strokeWidth = 1.4.dp.toPx(),
      cap = StrokeCap.Round,
    )
    drawCircle(color = LuminaCoral, radius = 2.8.dp.toPx(), center = center)
  }
}

@Composable
fun BatteryWidgetCard(
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 152.dp,
  spanCols: Int = 2,
  spanRows: Int = 2,
) {
  val pct = state.batteryPercent.coerceIn(0, 100)
  val ringColor =
    when {
      state.isBatteryCharging -> LuminaEmerald
      pct <= 20 -> LuminaCoral
      state.batterySaverEnabled -> LuminaAmber
      else -> LuminaEmerald
    }
  val statusLabel =
    when {
      state.isBatteryCharging -> "Charging"
      state.batterySaverEnabled -> "Power Saver"
      else -> "Device Battery"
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
          .height(cardHeight)
          .testTag("widget_battery")
          .clickable(onClick = onClick),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        val compactHeight = spanRows <= 1 || maxHeight < 92.dp
        val isWide = spanCols >= 3 || maxWidth >= 210.dp
        val gaugeSize = (min(maxWidth.value, maxHeight.value) * (if (compactHeight) 0.78f else 0.68f))
          .coerceIn(48f, 136f).dp

        if (compactHeight || isWide) {
          Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
          ) {
            BatteryGaugeRing(
              pct = pct,
              ringColor = ringColor,
              charging = state.isBatteryCharging,
              statusLabel = statusLabel,
              modifier = Modifier.size(gaugeSize),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.headlineSmall.tabular().copy(
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                ),
              )
              Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                  color = Color.White.copy(alpha = 0.85f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            BatteryGaugeRing(
              pct = pct,
              ringColor = ringColor,
              charging = state.isBatteryCharging,
              statusLabel = statusLabel,
              modifier = Modifier.size(gaugeSize),
            )
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.88f),
                fontWeight = FontWeight.Medium,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    if (state.showHomeLabels) {
      Text(
        text = "Battery",
        style = MaterialTheme.typography.labelSmall.copy(
          color = Color.White,
          shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
        ),
      )
    }
  }
}

@Composable
private fun BatteryGaugeRing(
  pct: Int,
  ringColor: Color,
  charging: Boolean,
  statusLabel: String,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stroke = (size.minDimension * 0.085f).coerceIn(4.dp.toPx(), 10.dp.toPx())
      val inset = stroke / 2f
      val arcSize = Size(size.width - stroke, size.height - stroke)
      drawArc(
        color = Color.White.copy(alpha = 0.16f),
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
      drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = 360f * (pct / 100f),
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(
        imageVector =
          if (charging) Icons.Rounded.BatteryChargingFull
          else Icons.Rounded.BatteryFull,
        contentDescription = statusLabel,
        tint = ringColor,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = "$pct%",
        style = MaterialTheme.typography.titleMedium.tabular().copy(
          color = Color.White,
          fontWeight = FontWeight.Bold,
        ),
      )
    }
  }
}

@Composable
fun MusicNowPlayingWidgetCard(
  state: LuminaUiState,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrev: () -> Unit,
  onOpenPlayer: () -> Unit,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 92.dp,
  spanCols: Int = 4,
  spanRows: Int = 1,
) {
  val np = state.nowPlaying
  val playing = np?.isPlaying ?: state.isMusicPlaying
  val title = np?.title?.takeIf { it.isNotBlank() } ?: "No Media Playing"
  val artist = np?.artist?.takeIf { it.isNotBlank() } ?: "Tap to open music"

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(cardHeight)
          .testTag("widget_music")
          .clickable(onClick = onOpenPlayer),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
      tintColor = LuminaBlue,
      glassAlphaScale = 0.35f,
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactWidth = spanCols <= 2 || maxWidth < 210.dp
        val isTall = spanRows >= 2 && maxHeight >= 132.dp
        val mediaAppIcon =
          np?.appPackage?.let { pkg ->
            state.installedApps.firstOrNull { it.packageName == pkg }?.icon
          }

        if (isTall) {
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(if (compactWidth) 46.dp else 64.dp)
                    .clip(LuminaSquircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1)))),
                contentAlignment = Alignment.Center,
              ) {
                if (mediaAppIcon != null) {
                  Image(
                    bitmap = mediaAppIcon,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Now Playing",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(26.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "NOW PLAYING",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = LuminaCyan,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                  ),
                  maxLines = 1,
                )
                Text(
                  text = title,
                  style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = artist,
                  style = MaterialTheme.typography.bodySmall.copy(
                    color = Color.White.copy(alpha = 0.74f),
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = onSkipPrev) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = Color.White)
              }
              IconButton(onClick = onTogglePlayPause) {
                Icon(
                  imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (playing) "Pause" else "Play",
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
              IconButton(onClick = onSkipNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = Color.White)
              }
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (!compactWidth) {
              Box(
                modifier =
                  Modifier
                    .size(56.dp)
                    .clip(LuminaSquircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1)))),
                contentAlignment = Alignment.Center,
              ) {
                if (mediaAppIcon != null) {
                  Image(
                    bitmap = mediaAppIcon,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Now Playing",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "NOW PLAYING",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = LuminaCyan,
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.7.sp,
                ),
                maxLines = 1,
              )
              Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall.copy(
                  color = Color.White.copy(alpha = 0.74f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              if (!compactWidth) {
                IconButton(onClick = onSkipPrev) {
                  Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              IconButton(onClick = onTogglePlayPause) {
                Icon(
                  imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (playing) "Pause" else "Play",
                  tint = Color.White,
                  modifier = Modifier.size(24.dp),
                )
              }
              IconButton(onClick = onSkipNext) {
                Icon(
                  imageVector = Icons.Rounded.SkipNext,
                  contentDescription = "Next track",
                  tint = Color.White,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }
      }
    }

    if (state.showHomeLabels && spanRows >= 2) {
      Text(
        text = "Music",
        style = MaterialTheme.typography.labelSmall.copy(
          color = Color.White,
          shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f),
        ),
      )
    }
  }
}

@Composable
fun AndroidWidgetHostCard(
  widget: AddedAndroidWidget,
  hostManager: LauncherWidgetHostManager,
  modifier: Modifier = Modifier,
  cardHeight: Dp = if (widget.spanRows >= 2) 152.dp else 92.dp,
  showLabel: Boolean = true,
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
          .height(cardHeight)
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
    if (showLabel) {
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
}
