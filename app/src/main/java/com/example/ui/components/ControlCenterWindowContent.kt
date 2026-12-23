package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.data.SystemDeviceRepository
import com.example.media.MediaMonitor
import com.example.service.AosShadeService
import com.example.state.LuminaViewModel
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.glass.LuminaBackdropInfo
import com.example.ui.glass.compatBlur
import com.example.ui.glass.recordBackdrop
import com.example.ui.glass.recordBackdropHidden
import com.example.ui.theme.LuminaTheme
import kotlin.math.max
import kotlinx.coroutines.flow.StateFlow

/**
 * Content of the system-wide unified Quick Settings + Notifications shade window (drawn over any
 * app by [AosShadeService]).
 *
 * [backdrop] is a screenshot of whatever was on screen when the pull-down started. It is blurred
 * gradually as the shade opens and recorded into a layer that every glass tile samples.
 */
@Composable
fun ControlCenterWindowContent(
  viewModel: LuminaViewModel,
  backdrop: StateFlow<ImageBitmap?>,
  topInsetPx: Int,
  bottomInsetPx: Int,
  onClose: () -> Unit,
  onLaunchedSomething: () -> Unit,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsState()
  val shot by backdrop.collectAsState()
  val density = LocalDensity.current
  val topInset = with(density) { topInsetPx.toDp() }
  val bottomInset = with(density) { bottomInsetPx.toDp() }

  LuminaTheme(isMidnight = state.isMidnightMode) {
    val layer = rememberGraphicsLayer()
    val blurTarget = max(state.controlShadeProgress, state.notificationShadeProgress)
    Box(modifier = Modifier.fillMaxSize()) {
      Box(modifier = Modifier.fillMaxSize().recordBackdrop(layer)) {
        val bmp = shot
        if (bmp != null) {
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize().compatBlur((28f * blurTarget).dp),
          )
        } else if (blurTarget > 0.01f) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    if (state.isMidnightMode) {
                      listOf(Color(0xE80A0F1C), Color(0xDC11192B), Color(0xE8080C16))
                    } else {
                      listOf(Color(0xD8152033), Color(0xCC1D2C44), Color(0xD8111A29))
                    },
                  ),
                ),
          )
        }
      }

      val info =
        remember(layer, state.glassBlurRadiusDp, state.isPlainSurfaceMode) {
          LuminaBackdropInfo(
            layer = layer,
            glassBlurRadiusDp = state.glassBlurRadiusDp,
            isPlainSurfaceMode = state.isPlainSurfaceMode,
          )
        }
      CompositionLocalProvider(LocalLuminaBackdrop provides info) {
        val launching: (() -> Unit) -> () -> Unit = { action ->
          {
            action()
            onLaunchedSomething()
          }
        }
        UnifiedShadeOverlay(
          state = state,
          onDismiss = onClose,
          onOpenAirplaneSettings = launching { viewModel.handleAirplaneControl(context) },
          onOpenCellularSettings = launching { viewModel.handleCellularControl(context) },
          onOpenWifiSettings = launching { viewModel.handleWifiControl(context) },
          onOpenBluetoothSettings = launching { viewModel.handleBluetoothControl(context) },
          onTogglePlayPause = { viewModel.toggleMusicPlayPause(context) },
          onSkipNext = { viewModel.skipNextTrack(context) },
          onSkipPrev = { viewModel.skipPreviousTrack(context) },
          onBrightnessChange = { viewModel.setDeviceBrightness(context, null, it) },
          onVolumeChange = { viewModel.setDeviceVolume(context, it) },
          onToggleFlashlight = { viewModel.toggleFlashlight(context) },
          onLaunchTimer = launching { viewModel.launchTimerFromControlCenter(context) },
          onLaunchCalculator = launching { viewModel.launchCalculatorFromControlCenter(context) },
          onToggleScreenRecord = { viewModel.toggleScreenRecording() },
          onToggleDoNotDisturb = { viewModel.handleDoNotDisturbControl(context) },
          onOpenHotspotSettings = launching { viewModel.handleHotspotControl(context) },
          onOpenCastSettings = launching { viewModel.handleCastControl(context) },
          onOpenQuickShare = launching { viewModel.handleQuickShareControl(context) },
          onOpenDrivingMode = launching { viewModel.handleDrivingModeControl(context) },
          onOpenBatterySaver = launching { viewModel.handleBatterySaverControl(context) },
          onOpenSystemSettings =
            launching {
              SystemDeviceRepository.launchSystemAction(
                context,
                Intent(Settings.ACTION_SETTINGS),
              )
            },
          onToggleTheme = { viewModel.toggleMidnightMode(context) },
          onToggleEdgeOverlay =
            launching { context.startActivity(AosShadeService.buildSettingsIntent()) },
          onRequestDefaultHome =
            launching {
              context.startActivity(
                SystemDeviceRepository.buildDefaultHomeIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
              )
            },
          onRequestMediaAccess =
            launching { context.startActivity(MediaMonitor.buildAccessSettingsIntent()) },
          onOpenNotification = { item ->
            viewModel.openNotification(context, item)
            onLaunchedSomething()
          },
          onTriggerAction = { item, action ->
            viewModel.triggerNotificationAction(context, item, action)
          },
          onDismissNotification = { key -> viewModel.dismissNotification(key) },
          onClearAll = { viewModel.clearAllNotifications() },
          topInsetOverride = topInset,
          bottomInsetOverride = bottomInset,
        )
      }
    }
  }
}

/**
 * Floating heads-up notification banner shown above any active app by [AosShadeService].
 */
@Composable
fun HeadsUpWindowContent(
  viewModel: LuminaViewModel,
  topInsetPx: Int,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsState()
  val density = LocalDensity.current
  val topInset = with(density) { topInsetPx.toDp() }
  val activeBanner =
    if (state.notificationShadeProgress > 0.1f || state.controlShadeProgress > 0.1f) {
      null
    } else {
      state.activeHeadsUp
    }

  LuminaTheme(isMidnight = state.isMidnightMode) {
    Box(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
      HeadsUpBannerHost(
        notification = activeBanner,
        showBackdrop = false,
        topInset = topInset,
        onOpen = { item -> viewModel.openNotification(context, item) },
        onAction = { item, action -> viewModel.triggerNotificationAction(context, item, action) },
        onDismiss = { viewModel.dismissHeadsUp() },
      )
    }
  }
}

/**
 * Global no-tint Liquid Glass Volume window drawn over any app by [AosShadeService].
 */
@Composable
fun HardwareOverlayWindowContent(
  viewModel: LuminaViewModel,
  backdrop: StateFlow<ImageBitmap?>,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsState()
  val shot by backdrop.collectAsState()
  val layer = rememberGraphicsLayer()

  LuminaTheme(isMidnight = state.isMidnightMode) {
    Box(modifier = Modifier.fillMaxSize()) {
      val bmp = shot
      if (bmp != null) {
        Box(modifier = Modifier.fillMaxSize().recordBackdropHidden(layer)) {
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      val glassBackdrop =
        remember(layer, bmp, state.glassBlurRadiusDp, state.isPlainSurfaceMode, state.isMidnightMode) {
          LuminaBackdropInfo(
            isMidnight = state.isMidnightMode,
            glassBlurRadiusDp = state.glassBlurRadiusDp,
            isPlainSurfaceMode = state.isPlainSurfaceMode,
            layer = if (bmp != null) layer else null,
          )
        }

      CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {
        HardwareButtonOverlay(
          state = state,
          showBackdrop = bmp != null,
          onDismiss = { viewModel.dismissHardwareOverlay() },
          onVolumeChange = { stream, value -> viewModel.setStreamVolumeFromOverlay(context, stream, value) },
          onToggleExpand = { viewModel.setHardwareOverlayExpanded(!state.hardwareOverlayExpanded) },
          onOpenSoundSettings = {
            SystemDeviceRepository.launchSystemAction(context, Intent(Settings.ACTION_SOUND_SETTINGS))
            viewModel.dismissHardwareOverlay()
          },
        )
      }
    }
  }
}

/**
 * Global no-tint Liquid Glass Back Gesture indicator drawn above any app by [AosShadeService].
 */
@Composable
fun BackGestureWindowContent(
  viewModel: LuminaViewModel,
  backdrop: StateFlow<ImageBitmap?>,
) {
  val state by viewModel.uiState.collectAsState()
  val shot by backdrop.collectAsState()
  val layer = rememberGraphicsLayer()

  LuminaTheme(isMidnight = state.isMidnightMode) {
    Box(modifier = Modifier.fillMaxSize()) {
      val bmp = shot
      if (bmp != null) {
        Box(modifier = Modifier.fillMaxSize().recordBackdropHidden(layer)) {
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      val glassBackdrop =
        remember(layer, bmp, state.glassBlurRadiusDp, state.isPlainSurfaceMode, state.isMidnightMode) {
          LuminaBackdropInfo(
            isMidnight = state.isMidnightMode,
            glassBlurRadiusDp = state.glassBlurRadiusDp,
            isPlainSurfaceMode = state.isPlainSurfaceMode,
            layer = if (bmp != null) layer else null,
          )
        }

      CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {
        BackGesturePillOverlay(
          state = state,
          showBackdrop = bmp != null,
        )
      }
    }
  }
}

/**
 * Experimental system-wide Liquid Glass overlay pieces drawn over detected non-aOS UI buttons by
 * [AosShadeService].
 */
@Composable
fun AosPiecesWindowContent(
  viewModel: LuminaViewModel,
  backdrop: StateFlow<ImageBitmap?>,
) {
  val state by viewModel.uiState.collectAsState()
  val shot by backdrop.collectAsState()
  val layer = rememberGraphicsLayer()

  LuminaTheme(isMidnight = state.isMidnightMode) {
    Box(modifier = Modifier.fillMaxSize()) {
      val bmp = shot
      if (bmp != null) {
        Box(modifier = Modifier.fillMaxSize().recordBackdropHidden(layer)) {
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      val glassBackdrop =
        remember(layer, bmp, state.glassBlurRadiusDp, state.isPlainSurfaceMode, state.isMidnightMode) {
          LuminaBackdropInfo(
            isMidnight = state.isMidnightMode,
            glassBlurRadiusDp = state.glassBlurRadiusDp,
            isPlainSurfaceMode = state.isPlainSurfaceMode,
            layer = if (bmp != null) layer else null,
          )
        }

      CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {
        AosPiecesOverlay(
          state = state,
          showBackdrop = bmp != null,
        )
      }
    }
  }
}
