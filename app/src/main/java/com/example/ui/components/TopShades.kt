package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NotificationItem
import com.example.model.formatShortCountdown
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.theme.LocalLuminaTokens
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.LuminaEmerald
import com.example.ui.theme.LuminaIndigo
import com.example.ui.theme.LuminaOrange
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun QuickControlShadeOverlay(
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onOpenAirplaneSettings: () -> Unit,
  onOpenCellularSettings: () -> Unit,
  onOpenWifiSettings: () -> Unit,
  onOpenBluetoothSettings: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrev: () -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onToggleFlashlight: () -> Unit,
  onLaunchTimer: () -> Unit,
  onLaunchCalculator: () -> Unit,
  onToggleScreenRecord: () -> Unit,
  onToggleFocusMode: () -> Unit,
  onToggleTheme: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val progress = state.controlShadeProgress
  if (progress <= 0.01f) return

  val tokens = LocalLuminaTokens.current
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = (if (tokens.isMidnight) 0.44f else 0.22f) * progress))
        .pointerInput(Unit) {
          var dragUp = 0f
          detectVerticalDragGestures(
            onDragStart = { dragUp = 0f },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              dragUp += dragAmount
            },
            onDragEnd = {
              if (dragUp < -60f) onDismiss()
            },
          )
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        )
        .padding(
          top = statusTop + 20.dp,
          start = 18.dp,
          end = 18.dp,
          bottom = navBottom + 24.dp,
        ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            translationY = (1f - progress) * -110f
            scaleX = 0.94f + 0.06f * progress
            scaleY = 0.94f + 0.06f * progress
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top row: 2x2 Connectivity Cluster + 2x2 Now Playing Card
      Row(
        modifier = Modifier.fillMaxWidth().height(164.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              ConnectivityOrbButton(
                icon = Icons.Rounded.AirplanemodeActive,
                label = "Airplane",
                active = state.airplaneMode,
                activeColor = LuminaOrange,
                onClick = onOpenAirplaneSettings,
                modifier = Modifier.testTag("cc_airplane"),
              )
              ConnectivityOrbButton(
                icon = Icons.Rounded.CellTower,
                label = "Cellular",
                active = state.cellularEnabled && !state.airplaneMode,
                activeColor = LuminaEmerald,
                onClick = onOpenCellularSettings,
                modifier = Modifier.testTag("cc_cellular"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              ConnectivityOrbButton(
                icon = Icons.Rounded.Wifi,
                label = "Wi-Fi",
                active = state.wifiEnabled && !state.airplaneMode,
                activeColor = LuminaBlue,
                onClick = onOpenWifiSettings,
                modifier = Modifier.testTag("cc_wifi"),
              )
              ConnectivityOrbButton(
                icon = Icons.Rounded.Bluetooth,
                label = "Bluetooth",
                active = state.bluetoothEnabled,
                activeColor = LuminaBlue,
                onClick = onOpenBluetoothSettings,
                modifier = Modifier.testTag("cc_bluetooth"),
              )
            }
          }
        }

        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(40.dp)
                    .clip(LuminaSquircleShape)
                    .background(Brush.linearGradient(listOf(LuminaBlue, LuminaIndigo))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.MusicNote,
                  contentDescription = "Media",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (state.isMusicPlaying) "Playing Audio" else "Media Controls",
                  style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (state.isMusicPlaying) "Active Output" else "Tap Play to Resume",
                  style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 12.sp,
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
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
              }
              IconButton(onClick = onTogglePlayPause) {
                Icon(
                  imageVector = if (state.isMusicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (state.isMusicPlaying) "Pause" else "Play",
                  tint = Color.White,
                )
              }
              IconButton(onClick = onSkipNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
              }
            }
          }
        }
      }

      // Middle row: Real Device Brightness & Media Volume Sliders + Quick Action Tiles
      Row(
        modifier = Modifier.fillMaxWidth().height(176.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        VerticalGlassSlider(
          value = state.brightness,
          minValue = 0.10f,
          icon = Icons.Rounded.WbSunny,
          label = "${(state.brightness * 100).roundToInt()}%",
          onValueChange = onBrightnessChange,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_brightness_slider"),
        )
        VerticalGlassSlider(
          value = state.volume,
          minValue = 0f,
          icon = Icons.Rounded.VolumeUp,
          label = "${(state.volume * 100).roundToInt()}%",
          onValueChange = onVolumeChange,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_volume_slider"),
        )

        Column(
          modifier = Modifier.weight(2f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            QuickControlTile(
              icon = Icons.Rounded.FlashlightOn,
              label = "Torch",
              active = state.flashlightOn,
              activeColor = LuminaOrange,
              onClick = onToggleFlashlight,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_torch"),
            )
            QuickControlTile(
              icon = Icons.Rounded.Timer,
              label = if (state.timerActive) formatShortCountdown(state.timerRemainingSeconds) else "Timer",
              active = state.timerActive,
              activeColor = LuminaOrange,
              onClick = onLaunchTimer,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_timer"),
            )
          }
          Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            QuickControlTile(
              icon = Icons.Rounded.Calculate,
              label = "Calc",
              active = false,
              activeColor = LuminaBlue,
              onClick = onLaunchCalculator,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_calc"),
            )
            QuickControlTile(
              icon = Icons.Rounded.FiberManualRecord,
              label = "Record",
              active = state.screenRecording,
              activeColor = LuminaCoral,
              onClick = onToggleScreenRecord,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_record"),
            )
          }
        }
      }

      // Focus Mode + Daylight/Midnight Theme Toggle
      Row(
        modifier = Modifier.fillMaxWidth().height(72.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("cc_focus")
              .clickable(onClick = onToggleFocusMode),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
          tintColor = if (state.focusMode) LuminaIndigo else null,
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (state.focusMode) LuminaIndigo else Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Bedtime, contentDescription = "Focus mode", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
              Text(
                text = "Focus",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = if (state.focusMode) "Silenced" else "Off",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.72f)),
              )
            }
          }
        }

        LiquidGlassSurface(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("cc_theme_toggle")
              .clickable(onClick = onToggleTheme),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
          tintColor = if (!state.isMidnightMode) LuminaOrange.copy(alpha = 0.55f) else null,
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (state.isMidnightMode) Color.White.copy(alpha = 0.16f) else LuminaOrange),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (state.isMidnightMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = "Appearance mode",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
            Column {
              Text(
                text = if (state.isMidnightMode) "Midnight" else "Daylight",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = "Glass Theme",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.72f)),
              )
            }
          }
        }
      }

      // System Launcher Controls: Global Top-Edge Overlay & Default Home App
      Row(
        modifier = Modifier.fillMaxWidth().height(72.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("cc_edge_overlay")
              .clickable(onClick = onToggleEdgeOverlay),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
          tintColor = if (state.edgeOverlayEnabled) LuminaBlue else null,
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (state.edgeOverlayEnabled) LuminaBlue else Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Layers, contentDescription = "Global Edge Shade", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
              Text(
                text = "Edge Shade",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
              )
              Text(
                text = if (state.edgeOverlayEnabled) "Active" else "Off",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.72f)),
              )
            }
          }
        }

        LiquidGlassSurface(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("cc_default_home")
              .clickable(onClick = onRequestDefaultHome),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
          tintColor = if (state.isDefaultHomeApp) LuminaEmerald else null,
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (state.isDefaultHomeApp) LuminaEmerald else Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Home, contentDescription = "Default Home App", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
              Text(
                text = "Home App",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
              )
              Text(
                text = if (state.isDefaultHomeApp) "Default" else "Set Default",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.72f)),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConnectivityOrbButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(56.dp)
        .clip(CircleShape)
        .background(if (active) activeColor else Color.White.copy(alpha = 0.14f))
        .border(1.dp, Color.White.copy(alpha = if (active) 0.48f else 0.16f), CircleShape)
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = Color.White,
      modifier = Modifier.size(24.dp),
    )
  }
}

@Composable
private fun VerticalGlassSlider(
  value: Float,
  minValue: Float,
  icon: ImageVector,
  label: String,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val normalized = ((value - minValue) / (1f - minValue)).coerceIn(0f, 1f)
  val animatedFraction by animateFloatAsState(
    targetValue = normalized,
    animationSpec = spring(stiffness = 460f, dampingRatio = 0.84f),
    label = "sliderFill",
  )

  LiquidGlassSurface(
    modifier =
      modifier.pointerInput(minValue, value) {
        detectVerticalDragGestures { change, dragAmount ->
          change.consume()
          val h = size.height.toFloat().coerceAtLeast(1f)
          val delta = -dragAmount / h
          val currentNorm = ((value - minValue) / (1f - minValue)).coerceIn(0f, 1f)
          val nextNorm = (currentNorm + delta).coerceIn(0f, 1f)
          onValueChange(minValue + nextNorm * (1f - minValue))
        }
      },
    shape = LuminaSquircleShape,
    blurRadius = 24.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .fillMaxHeight(animatedFraction)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.82f), Color.White.copy(alpha = 0.56f)),
              ),
            ),
      )
      Column(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = if (animatedFraction > 0.28f) Color(0xFF0F172A) else Color.White,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.tabular().copy(
            color = if (animatedFraction > 0.16f) Color(0xFF0F172A) else Color.White,
            fontWeight = FontWeight.SemiBold,
          ),
        )
      }
    }
  }
}

@Composable
private fun QuickControlTile(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(
    modifier = modifier.clickable(onClick = onClick),
    shape = LuminaSquircleShape,
    blurRadius = 22.dp,
    tintColor = if (active) activeColor else null,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = Color.White,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.tabular().copy(
          color = Color.White.copy(alpha = 0.90f),
          fontWeight = FontWeight.Medium,
        ),
      )
    }
  }
}

@Composable
fun NotificationLockCoverOverlay(
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onDismissNotification: (String) -> Unit,
  onClearAll: () -> Unit,
  onOpenNotification: (NotificationItem) -> Unit,
  onToggleFlashlight: () -> Unit,
  onLaunchCamera: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val progress = state.notificationShadeProgress
  if (progress <= 0.01f) return

  val tokens = LocalLuminaTokens.current
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = (if (tokens.isMidnight) 0.42f else 0.18f) * progress))
        .pointerInput(Unit) {
          var dragUp = 0f
          detectVerticalDragGestures(
            onDragStart = { dragUp = 0f },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              dragUp += dragAmount
            },
            onDragEnd = {
              if (dragUp < -60f) onDismiss()
            },
          )
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            translationY = (1f - progress) * -140f
          }
          .padding(
            top = statusTop + 28.dp,
            start = 20.dp,
            end = 20.dp,
            bottom = navBottom + 24.dp,
          ),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "${state.currentDateLabel.lowercase().replaceFirstChar { it.uppercase() }} ${state.currentDayNumber}",
        style = MaterialTheme.typography.titleMedium.copy(
          color = Color.White.copy(alpha = 0.88f),
          fontWeight = FontWeight.Medium,
        ),
      )
      Text(
        text = state.currentTimeText,
        style = MaterialTheme.typography.displayLarge.tabular().copy(
          fontSize = 72.sp,
          lineHeight = 76.sp,
          color = Color.White.copy(alpha = 0.86f),
          fontWeight = FontWeight.SemiBold,
        ),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Notification Center",
          style = MaterialTheme.typography.titleMedium.copy(
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        if (state.notifications.isNotEmpty()) {
          LiquidGlassSurface(
            modifier =
              Modifier
                .clickable(onClick = onClearAll)
                .padding(horizontal = 2.dp),
            shape = RoundedCornerShape(50),
            blurRadius = 18.dp,
          ) {
            Text(
              text = "Clear All",
              style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (state.notifications.isEmpty()) {
          item {
            LiquidGlassSurface(
              modifier = Modifier.fillMaxWidth(),
              shape = LuminaSquircleShape,
              blurRadius = 22.dp,
            ) {
              Text(
                text = "No new notifications",
                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White.copy(alpha = 0.78f)),
                modifier = Modifier.padding(vertical = 26.dp, horizontal = 20.dp),
              )
            }
          }
        } else {
          items(state.notifications, key = { it.id }) { item ->
            SwipeableNotificationCard(
              item = item,
              onSwipeDismiss = { onDismissNotification(item.id) },
              onClick = { onOpenNotification(item) },
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .size(52.dp)
              .clickable(onClick = onToggleFlashlight),
          shape = CircleShape,
          blurRadius = 20.dp,
          tintColor = if (state.flashlightOn) LuminaOrange else null,
        ) {
          Icon(Icons.Rounded.FlashlightOn, contentDescription = "Torch", tint = Color.White)
        }

        LiquidGlassSurface(
          modifier =
            Modifier
              .size(52.dp)
              .clickable(onClick = onLaunchCamera),
          shape = CircleShape,
          blurRadius = 20.dp,
        ) {
          Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera", tint = Color.White)
        }
      }
    }
  }
}

@Composable
private fun SwipeableNotificationCard(
  item: NotificationItem,
  onSwipeDismiss: () -> Unit,
  onClick: () -> Unit,
) {
  var offsetX by remember { mutableFloatStateOf(0f) }

  LiquidGlassSurface(
    modifier =
      Modifier
        .fillMaxWidth()
        .offset { IntOffset(offsetX.roundToInt(), 0) }
        .alpha((1f - (kotlin.math.abs(offsetX) / 420f)).coerceIn(0.2f, 1f))
        .pointerInput(item.id) {
          detectHorizontalDragGestures(
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              offsetX += dragAmount
            },
            onDragEnd = {
              if (kotlin.math.abs(offsetX) > 180f) {
                onSwipeDismiss()
              } else {
                offsetX = 0f
              }
            },
          )
        }
        .clickable(onClick = onClick),
    shape = LuminaSquircleShape,
    blurRadius = 24.dp,
    contentAlignment = Alignment.CenterStart,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      LiquidGlassSurface(
        modifier = Modifier.size(40.dp),
        shape = LuminaSquircleShape,
        blurRadius = 18.dp,
        tintColor = LuminaBlue,
        interactivePress = false,
      ) {
        Icon(
          imageVector = Icons.Rounded.Notifications,
          contentDescription = item.title,
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium.copy(
              color = Color.White,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          Text(
            text = item.timeAgo,
            style = MaterialTheme.typography.labelSmall.copy(
              color = Color.White.copy(alpha = 0.65f),
            ),
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = item.body,
          style = MaterialTheme.typography.bodyMedium.copy(
            color = Color.White.copy(alpha = 0.84f),
          ),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
