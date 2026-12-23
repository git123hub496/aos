package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.theme.LuminaMotion
import androidx.compose.animation.core.animateFloatAsState as animateFloat
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Dp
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
  onToggleDoNotDisturb: () -> Unit,
  onOpenHotspotSettings: () -> Unit = {},
  onOpenCastSettings: () -> Unit = {},
  onOpenQuickShare: () -> Unit = {},
  onOpenDrivingMode: () -> Unit = {},
  onOpenBatterySaver: () -> Unit = {},
  onOpenSystemSettings: () -> Unit = {},
  onToggleTheme: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onRequestMediaAccess: () -> Unit = {},
  /** Insets to use when this is drawn in a window that does not report system-bar insets. */
  topInsetOverride: Dp? = null,
  bottomInsetOverride: Dp? = null,
  modifier: Modifier = Modifier,
) {
  // While the finger is dragging the shade follows it 1:1; on release it glides with a spring.
  val animated = animateFloat(
    targetValue = state.controlShadeProgress,
    animationSpec = LuminaMotion.glideFloat(),
    label = "shadeProgress",
  )
  val dragRef = rememberUpdatedState(state.shadeDragging to state.controlShadeProgress)
  val progressFn: () -> Float = remember {
    { if (dragRef.value.first) dragRef.value.second else animated.value }
  }
  val visible by remember { derivedStateOf { progressFn() > 0.01f } }
  if (!visible) return

  val tokens = LocalLuminaTokens.current
  val statusTop = topInsetOverride ?: WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = bottomInsetOverride ?: WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val baseBackdrop = LocalLuminaBackdrop.current
  val glassBackdrop = remember(baseBackdrop) { baseBackdrop.copy(blurScale = progressFn) }

  CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .drawBehind {
          drawRect(Color.Black.copy(alpha = (if (tokens.isMidnight) 0.38f else 0.18f) * progressFn().coerceIn(0f, 1f)))
        }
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
    QuickControlContent(
      state = state,
      onOpenAirplaneSettings = onOpenAirplaneSettings,
      onOpenCellularSettings = onOpenCellularSettings,
      onOpenWifiSettings = onOpenWifiSettings,
      onOpenBluetoothSettings = onOpenBluetoothSettings,
      onTogglePlayPause = onTogglePlayPause,
      onSkipNext = onSkipNext,
      onSkipPrev = onSkipPrev,
      onBrightnessChange = onBrightnessChange,
      onVolumeChange = onVolumeChange,
      onToggleFlashlight = onToggleFlashlight,
      onLaunchTimer = onLaunchTimer,
      onLaunchCalculator = onLaunchCalculator,
      onToggleScreenRecord = onToggleScreenRecord,
      onToggleDoNotDisturb = onToggleDoNotDisturb,
      onOpenHotspotSettings = onOpenHotspotSettings,
      onOpenCastSettings = onOpenCastSettings,
      onOpenQuickShare = onOpenQuickShare,
      onOpenDrivingMode = onOpenDrivingMode,
      onOpenBatterySaver = onOpenBatterySaver,
      onOpenSystemSettings = onOpenSystemSettings,
      onToggleTheme = onToggleTheme,
      onToggleEdgeOverlay = onToggleEdgeOverlay,
      onRequestDefaultHome = onRequestDefaultHome,
      onRequestMediaAccess = onRequestMediaAccess,
      modifier =
        Modifier
          .fillMaxWidth()
          .graphicsLayer {
            val p = progressFn().coerceIn(0f, 1f)
            alpha = p
            translationY = (1f - p) * -110f
            scaleX = 0.94f + 0.06f * p
            scaleY = 0.94f + 0.06f * p
          },
    )
  }
  }
}

@Composable
fun QuickControlContent(
  state: LuminaUiState,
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
  onToggleDoNotDisturb: () -> Unit,
  onOpenHotspotSettings: () -> Unit = {},
  onOpenCastSettings: () -> Unit = {},
  onOpenQuickShare: () -> Unit = {},
  onOpenDrivingMode: () -> Unit = {},
  onOpenBatterySaver: () -> Unit = {},
  onOpenSystemSettings: () -> Unit = {},
  onToggleTheme: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onRequestMediaAccess: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var inspectedConnectivity by remember { mutableStateOf<InspectedConnectivity?>(null) }
  val haptics = LocalHapticFeedback.current

  BoxWithConstraints(modifier = modifier) {
    val fitFullScreen = maxHeight >= 450.dp && maxHeight != Dp.Infinity
    val rowSpacing = if (fitFullScreen && maxHeight < 560.dp) 8.dp else 10.dp
    val colModifier =
      if (fitFullScreen) {
        Modifier.fillMaxSize()
      } else {
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
      }

    Column(
      modifier = colModifier,
      verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
      // Row 1: 2x2 Connectivity Cluster + 2x2 Now Playing Card
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(if (fitFullScreen) Modifier.weight(1.42f) else Modifier.height(148.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          shape = LuminaSquircleShape,
          blurRadius = 24.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp),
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
                onLongClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  inspectedConnectivity = InspectedConnectivity.WIFI
                },
                modifier = Modifier.testTag("cc_wifi"),
              )
              ConnectivityOrbButton(
                icon = Icons.Rounded.Bluetooth,
                label = "Bluetooth",
                active = state.bluetoothEnabled,
                activeColor = LuminaBlue,
                onClick = onOpenBluetoothSettings,
                onLongClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  inspectedConnectivity = InspectedConnectivity.BLUETOOTH
                },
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
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(34.dp)
                    .clip(LuminaSquircleShape)
                    .background(Brush.linearGradient(listOf(LuminaBlue, LuminaIndigo))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.MusicNote,
                  contentDescription = "Media",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
              val np = state.nowPlaying
              val title =
                when {
                  np != null -> np.title
                  state.isMusicPlaying -> "Audio is playing"
                  else -> "Nothing playing"
                }
              val subtitle =
                when {
                  np != null -> np.artist
                  state.isMusicPlaying && !state.mediaAccessGranted -> "Allow media access"
                  !state.mediaAccessGranted -> "Tap for media access"
                  else -> ""
                }
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .clickable(
                      enabled = !state.mediaAccessGranted && np == null,
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      onClick = onRequestMediaAccess,
                    ),
              ) {
                Text(
                  text = title,
                  style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                  Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      color = Color.White.copy(alpha = 0.68f),
                      fontSize = 11.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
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
                  imageVector = if (state.nowPlaying?.isPlaying ?: state.isMusicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (state.nowPlaying?.isPlaying ?: state.isMusicPlaying) "Pause" else "Play",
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

      // Row 2: Real Device Brightness & Media Volume Sliders + 2x2 Quick Action Tiles
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(if (fitFullScreen) Modifier.weight(1.42f) else Modifier.height(152.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
          icon = Icons.AutoMirrored.Rounded.VolumeUp,
          label = "${(state.volume * 100).roundToInt()}%",
          onValueChange = onVolumeChange,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_volume_slider"),
        )

        Column(
          modifier = Modifier.weight(2f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(rowSpacing),
        ) {
          Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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

      // Row 3: Connectivity & Sharing Quick Tiles
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(if (fitFullScreen) Modifier.weight(0.66f) else Modifier.height(68.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        QuickControlTile(
          icon = Icons.Rounded.WifiTethering,
          label = "Hotspot",
          active = state.hotspotEnabled,
          activeColor = LuminaEmerald,
          onClick = onOpenHotspotSettings,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_hotspot"),
        )
        QuickControlTile(
          icon = Icons.Rounded.Cast,
          label = "Cast",
          active = state.castActive,
          activeColor = LuminaBlue,
          onClick = onOpenCastSettings,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_cast"),
        )
        QuickControlTile(
          icon = Icons.Rounded.Share,
          label = "Share",
          active = false,
          activeColor = LuminaBlue,
          onClick = onOpenQuickShare,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_quick_share"),
        )
        QuickControlTile(
          icon = Icons.Rounded.DirectionsCar,
          label = "Driving",
          active = state.drivingModeActive,
          activeColor = LuminaBlue,
          onClick = onOpenDrivingMode,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_driving_mode"),
        )
      }

      // Row 4: Device Modes, Appearance & Settings
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(if (fitFullScreen) Modifier.weight(0.66f) else Modifier.height(68.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        QuickControlTile(
          icon = Icons.Rounded.BatterySaver,
          label = "Saver ${state.batteryPercent}%",
          active = state.batterySaverEnabled,
          activeColor = LuminaOrange,
          onClick = onOpenBatterySaver,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_battery_saver"),
        )
        QuickControlTile(
          icon = Icons.Rounded.DoNotDisturbOn,
          label = "DND",
          active = state.doNotDisturbEnabled,
          activeColor = LuminaIndigo,
          onClick = onToggleDoNotDisturb,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_dnd"),
        )
        QuickControlTile(
          icon = if (state.isMidnightMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
          label = if (state.isMidnightMode) "Midnight" else "Daylight",
          active = !state.isMidnightMode,
          activeColor = LuminaOrange,
          onClick = onToggleTheme,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_theme_toggle"),
        )
        QuickControlTile(
          icon = Icons.Rounded.Settings,
          label = "Settings",
          active = false,
          activeColor = LuminaBlue,
          onClick = onOpenSystemSettings,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("cc_settings"),
        )
      }

      // Row 5: System Launcher Controls: Global Top-Edge Overlay & Default Home App
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(if (fitFullScreen) Modifier.weight(0.60f) else Modifier.height(64.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(if (state.edgeOverlayEnabled) LuminaBlue else Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Layers, contentDescription = "Global Edge Shade", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column {
              Text(
                text = "aOS Shades",
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (state.edgeOverlayEnabled) "Over all apps" else "Tap to enable",
                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(if (state.isDefaultHomeApp) LuminaEmerald else Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Home, contentDescription = "Default Home App", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column {
              Text(
                text = "Home App",
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (state.isDefaultHomeApp) "Default" else "Set Default",
                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    inspectedConnectivity?.let { target ->
      ConnectivityDetailPopoverCard(
        target = target,
        state = state,
        onOpenWifiSettings = {
          inspectedConnectivity = null
          onOpenWifiSettings()
        },
        onOpenBluetoothSettings = {
          inspectedConnectivity = null
          onOpenBluetoothSettings()
        },
        onDismiss = { inspectedConnectivity = null },
      )
    }
  }
}

private enum class InspectedConnectivity {
  WIFI,
  BLUETOOTH,
}

@Composable
private fun ConnectivityDetailPopoverCard(
  target: InspectedConnectivity,
  state: LuminaUiState,
  onOpenWifiSettings: () -> Unit,
  onOpenBluetoothSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.36f))
        .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .testTag("cc_connectivity_detail_card")
          .pointerInput(Unit) { detectTapGestures {} },
      shape = LuminaSquircleShape,
      blurRadius = 30.dp,
      tintColor = null,
      uniformBlur = true,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(Color(0x2E000000))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (target == InspectedConnectivity.WIFI) {
          val wifi = state.wifiInfo
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (wifi.enabled) LuminaBlue else Color.White.copy(alpha = 0.18f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Wifi, contentDescription = "Wi-Fi", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Wi-Fi Network",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.78f)),
              )
              Text(
                text =
                  when {
                    !wifi.enabled -> "Wi-Fi Turned Off"
                    !wifi.ssid.isNullOrBlank() -> wifi.ssid
                    wifi.connected -> "Connected to Wi-Fi"
                    else -> "Not Connected"
                  },
                style = MaterialTheme.typography.titleMedium.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("cc_wifi_detail_title"),
              )
            }
          }
          Text(
            text = wifi.detail,
            style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.84f)),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LiquidGlassSurface(
              modifier =
                Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clickable(onClick = onOpenWifiSettings),
              shape = RoundedCornerShape(50),
              blurRadius = 18.dp,
              tintColor = LuminaBlue,
            ) {
              Text(
                text = "Wi-Fi Settings",
                style = MaterialTheme.typography.labelLarge.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            LiquidGlassSurface(
              modifier =
                Modifier
                  .height(48.dp)
                  .clickable(onClick = onDismiss),
              shape = RoundedCornerShape(50),
              blurRadius = 18.dp,
              tintColor = null,
            ) {
              Text(
                text = "Close",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                modifier = Modifier.padding(horizontal = 18.dp),
              )
            }
          }
        } else {
          val bt = state.bluetoothInfo
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (bt.enabled) LuminaBlue else Color.White.copy(alpha = 0.18f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Bluetooth, contentDescription = "Bluetooth", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Bluetooth Devices",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.78f)),
              )
              Text(
                text =
                  when {
                    !bt.hasPermission -> "Permission Needed"
                    !bt.enabled -> "Bluetooth Turned Off"
                    bt.connectedDevices.isNotEmpty() -> bt.connectedDevices.joinToString(", ")
                    else -> "No Device Connected"
                  },
                style = MaterialTheme.typography.titleMedium.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("cc_bluetooth_detail_title"),
              )
            }
          }
          if (bt.hasPermission && bt.enabled && bt.pairedDevices.isNotEmpty()) {
            Text(
              text = "Paired: ${bt.pairedDevices.joinToString(", ")}",
              style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.80f)),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LiquidGlassSurface(
              modifier =
                Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clickable(onClick = onOpenBluetoothSettings),
              shape = RoundedCornerShape(50),
              blurRadius = 18.dp,
              tintColor = LuminaBlue,
            ) {
              Text(
                text = "Bluetooth Settings",
                style = MaterialTheme.typography.labelLarge.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            LiquidGlassSurface(
              modifier =
                Modifier
                  .height(48.dp)
                  .clickable(onClick = onDismiss),
              shape = RoundedCornerShape(50),
              blurRadius = 18.dp,
              tintColor = null,
            ) {
              Text(
                text = "Close",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                modifier = Modifier.padding(horizontal = 18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConnectivityOrbButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(if (active) activeColor else Color.White.copy(alpha = 0.14f))
        .border(1.dp, Color.White.copy(alpha = if (active) 0.48f else 0.16f), CircleShape)
        .combinedClickable(
          onClick = onClick,
          onLongClick = onLongClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = Color.White,
      modifier = Modifier.size(22.dp),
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
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(normalized) }
  val currentNorm by rememberUpdatedState(normalized)
  val currentMin by rememberUpdatedState(minValue)
  val currentOnChange by rememberUpdatedState(onValueChange)

  val targetFraction = if (isDragging) dragFraction else normalized
  val animatedFraction by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = if (isDragging) snap() else LuminaMotion.snappyFloat(),
    label = "sliderFill",
  )

  LiquidGlassSurface(
    modifier =
      modifier
        .pointerInput(Unit) {
          detectVerticalDragGestures(
            onDragStart = {
              isDragging = true
              dragFraction = currentNorm
            },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              val h = size.height.toFloat().coerceAtLeast(1f)
              dragFraction = (dragFraction - dragAmount / h).coerceIn(0f, 1f)
              val minV = currentMin
              currentOnChange(minV + dragFraction * (1f - minV))
            },
            onDragEnd = { isDragging = false },
            onDragCancel = { isDragging = false },
          )
        }
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            val h = size.height.toFloat().coerceAtLeast(1f)
            val tappedNorm = (1f - (offset.y / h)).coerceIn(0f, 1f)
            dragFraction = tappedNorm
            val minV = currentMin
            currentOnChange(minV + tappedNorm * (1f - minV))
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
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 6.dp),
      )
    }
  }
}
