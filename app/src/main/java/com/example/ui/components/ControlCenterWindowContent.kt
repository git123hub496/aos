package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.SystemDeviceRepository
import com.example.media.MediaMonitor
import com.example.service.AosShadeService
import com.example.state.LuminaViewModel
import com.example.ui.glass.LuminaBackdropInfo
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.glass.compatBlur
import com.example.ui.glass.recordBackdrop
import com.example.ui.theme.LuminaTheme
import kotlinx.coroutines.flow.StateFlow

/**
 * Content of the system-wide Control Center window (drawn over any app by [AosShadeService]).
 *
 * [backdrop] is a screenshot of whatever was on screen when the pull-down started. It is blurred
 * gradually as the shade opens and recorded into a layer that every glass tile samples, so the
 * tiles show (and variably blur) the real screen behind them.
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
  val density = androidx.compose.ui.platform.LocalDensity.current
  val topInset = with(density) { topInsetPx.toDp() }
  val bottomInset = with(density) { bottomInsetPx.toDp() }

  LuminaTheme(isMidnight = state.isMidnightMode) {
    val layer = rememberGraphicsLayer()
    val blurTarget = state.controlShadeProgress
    Box(modifier = Modifier.fillMaxSize()) {
      Box(modifier = Modifier.fillMaxSize().recordBackdrop(layer)) {
        val bmp = shot
        if (bmp != null) {
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize().compatBlur((26f * blurTarget).dp),
          )
        }
      }

      val info = remember(layer) { LuminaBackdropInfo(layer = layer) }
      CompositionLocalProvider(LocalLuminaBackdrop provides info) {
        val launching: (() -> Unit) -> () -> Unit = { action ->
          {
            action()
            onLaunchedSomething()
          }
        }
        QuickControlShadeOverlay(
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
          onToggleFocusMode = { viewModel.toggleFocusMode() },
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
          topInsetOverride = topInset,
          bottomInsetOverride = bottomInset,
        )
      }
    }
  }
}
