package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.Surface
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SystemDeviceRepository
import com.example.media.MediaMonitor
import com.example.model.HardwareOverlayMode
import com.example.model.HomeGridItem
import com.example.model.InstalledApp
import com.example.service.AosShadeService
import com.example.state.LuminaViewModel
import com.example.ui.components.BackGesturePillOverlay
import com.example.ui.components.HardwareButtonOverlay
import com.example.ui.components.HeadsUpBannerHost
import com.example.ui.components.LuminaStatusBar
import com.example.ui.components.UnifiedShadeOverlay
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.glass.LuminaBackdropInfo
import com.example.ui.glass.MeshWallpaperLayer
import com.example.ui.glass.compatBlur
import com.example.ui.glass.recordBackdrop
import com.example.ui.home.AppContextMenuOverlay
import com.example.ui.home.EditModePopoverMenu
import com.example.ui.home.EditModeWidgetWallpaperSheet
import com.example.ui.home.FolderExpandedOverlay
import com.example.ui.home.HubCategoryExpandedOverlay
import com.example.ui.home.IconStyleCustomizerOverlay
import com.example.ui.home.LauncherSettingsOverlay
import com.example.ui.home.LuminaHomeWorkspace
import com.example.ui.home.WallpaperStudioOverlay
import com.example.ui.overlays.SpotlightSearchOverlay
import com.example.ui.theme.LuminaMotion
import com.example.ui.theme.LuminaTheme
import com.example.widgets.LauncherWidgetHostManager
import kotlin.math.max
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {

  private var attachedViewModel: LuminaViewModel? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes =
        window.attributes.apply {
          layoutInDisplayCutoutMode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    enableHighRefreshRate()

    setContent {
      val luminaViewModel: LuminaViewModel = viewModel()
      attachedViewModel = luminaViewModel
      LuminaOsRoot(viewModel = luminaViewModel)
    }
  }

  override fun onResume() {
    super.onResume()
    enableHighRefreshRate()
  }

  private fun enableHighRefreshRate() {
    val activeDisplay =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
      } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
      }

    activeDisplay?.let { d ->
      val currentMode = d.mode
      val bestMode =
        d.supportedModes
          .filter {
            it.physicalWidth == currentMode.physicalWidth &&
              it.physicalHeight == currentMode.physicalHeight
          }
          .maxByOrNull { it.refreshRate }
          ?: d.supportedModes.maxByOrNull { it.refreshRate }

      if (bestMode != null && bestMode.refreshRate >= 120f) {
        window.attributes =
          window.attributes.apply {
            preferredDisplayModeId = bestMode.modeId
            preferredRefreshRate = bestMode.refreshRate
          }
      }
    }
  }

  override fun onKeyDown(
    keyCode: Int,
    event: KeyEvent?,
  ): Boolean {
    val vm = attachedViewModel
    if (vm != null) {
      if (
        keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
        keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
        keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
      ) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
          vm.showHardwareVolumeOverlay(this)
        } else {
          vm.startHardwareVolumeHold(this, isUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP)
        }
        return true
      }
    }
    return super.onKeyDown(keyCode, event)
  }

  override fun onKeyUp(
    keyCode: Int,
    event: KeyEvent?,
  ): Boolean {
    val vm = attachedViewModel
    if (vm != null) {
      if (
        keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
        keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
        keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
      ) {
        vm.stopHardwareVolumeHold()
        return true
      }
    }
    return super.onKeyUp(keyCode, event)
  }
}

@Composable
fun LuminaOsRoot(
  viewModel: LuminaViewModel,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  androidx.compose.runtime.SideEffect {
    val win = activity?.window
    if (win != null) {
      val useDarkIcons = !state.isMidnightMode && state.wallpaperPreset.isLight
      androidx.core.view.WindowCompat.getInsetsController(win, view).isAppearanceLightStatusBars = useDarkIcons
    }
  }
  val widgetHostManager = remember(context) { LauncherWidgetHostManager(context) }

  var dragReservePageOne by remember { mutableStateOf(false) }
  val hasPageOne =
    remember(state.page1Items, state.addedAndroidWidgets, dragReservePageOne) {
      state.page1Items.isNotEmpty() ||
        state.addedAndroidWidgets.any { it.pageIndex == 1 } ||
        dragReservePageOne
    }
  val pageCount = if (hasPageOne) 3 else 2
  val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
  var rootSize by remember { mutableStateOf(IntSize.Zero) }
  var hasPromptedDefaultHome by rememberSaveable { mutableStateOf(false) }

  var pendingWidgetInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
  var pendingWidgetId by remember { mutableStateOf<Int?>(null) }

  val defaultHomeLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) {
      viewModel.refreshDeviceControls(context)
    }

  val promptDefaultHomeIfNeeded: () -> Unit = {
    if (!hasPromptedDefaultHome && activity != null && !SystemDeviceRepository.isDefaultHomeApp(context)) {
      hasPromptedDefaultHome = true
      runCatching { defaultHomeLauncher.launch(SystemDeviceRepository.buildDefaultHomeIntent(context)) }
    }
  }

  val startupPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
      val locationGranted =
        permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (permissions.containsKey(Manifest.permission.ACCESS_FINE_LOCATION) ||
        permissions.containsKey(Manifest.permission.ACCESS_COARSE_LOCATION)
      ) {
        viewModel.onLocationPermissionResult(context, locationGranted)
      }
      if (permissions.containsKey(Manifest.permission.READ_CALENDAR)) {
        viewModel.onCalendarPermissionResult(context, permissions[Manifest.permission.READ_CALENDAR] == true)
      }
      promptDefaultHomeIfNeeded()
    }

  val calendarPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
      viewModel.onCalendarPermissionResult(context, granted)
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(20),
    ) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.addPickedWallpapers(context, uris)
      }
    }

  val widgetConfigLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      val wid = pendingWidgetId
      val info = pendingWidgetInfo
      pendingWidgetId = null
      pendingWidgetInfo = null
      if (wid != null && info != null) {
        if (result.resultCode == Activity.RESULT_OK) {
          viewModel.addBoundAndroidWidget(context, widgetHostManager, info, wid, pageIndex = 0)
        } else {
          widgetHostManager.deleteAppWidgetId(wid)
        }
      }
    }

  val widgetBindLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      val wid = pendingWidgetId
      val info = pendingWidgetInfo
      if (wid != null && info != null && result.resultCode == Activity.RESULT_OK) {
        if (widgetHostManager.requiresConfiguration(info)) {
          val cfgIntent = widgetHostManager.buildConfigureIntent(wid, info)
          if (cfgIntent != null) {
            widgetConfigLauncher.launch(cfgIntent)
            return@rememberLauncherForActivityResult
          }
        }
        pendingWidgetId = null
        pendingWidgetInfo = null
        viewModel.addBoundAndroidWidget(context, widgetHostManager, info, wid, pageIndex = 0)
      } else {
        if (wid != null) widgetHostManager.deleteAppWidgetId(wid)
        pendingWidgetId = null
        pendingWidgetInfo = null
      }
    }

  DisposableEffect(lifecycleOwner, widgetHostManager) {
    val torchCb = SystemDeviceRepository.registerTorchCallback(context) { enabled ->
      viewModel.updateFlashlightState(enabled)
    }
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> widgetHostManager.startListening()
        Lifecycle.Event.ON_RESUME -> {
          viewModel.reloadSharedSettings(context)
          viewModel.refreshDeviceControls(context)
          viewModel.refreshCalendarEvents(context)
          viewModel.loadInstalledApps(context)
          viewModel.onReturnedHome()
        }
        Lifecycle.Event.ON_PAUSE -> viewModel.stopHardwareVolumeHold()
        Lifecycle.Event.ON_STOP -> widgetHostManager.stopListening()
        else -> Unit
      }
    }
    val volumeReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent?.action != "android.media.VOLUME_CHANGED_ACTION") return
          if (AosShadeService.instance != null) return
          val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", AudioManager.STREAM_MUSIC)
          val nextVal = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 0)
          val prevVal = intent.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", nextVal)
          viewModel.onExternalVolumeChanged(context, stream, nextVal, prevVal)
        }
      }
    val packageReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          val action = intent?.action ?: return
          if (
            action == Intent.ACTION_PACKAGE_ADDED ||
            action == Intent.ACTION_PACKAGE_REMOVED ||
            action == Intent.ACTION_PACKAGE_CHANGED
          ) {
            viewModel.loadInstalledApps(context)
          }
        }
      }
    runCatching {
      val volFilter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
      val pkgFilter =
        IntentFilter().apply {
          addAction(Intent.ACTION_PACKAGE_ADDED)
          addAction(Intent.ACTION_PACKAGE_REMOVED)
          addAction(Intent.ACTION_PACKAGE_CHANGED)
          addDataScheme("package")
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(volumeReceiver, volFilter, Context.RECEIVER_EXPORTED)
        context.registerReceiver(packageReceiver, pkgFilter, Context.RECEIVER_EXPORTED)
      } else {
        @Suppress("DEPRECATION")
        context.registerReceiver(volumeReceiver, volFilter)
        @Suppress("DEPRECATION")
        context.registerReceiver(packageReceiver, pkgFilter)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      runCatching { context.unregisterReceiver(volumeReceiver) }
      runCatching { context.unregisterReceiver(packageReceiver) }
      SystemDeviceRepository.unregisterTorchCallback(context, torchCb)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.initializeDeviceData(context, widgetHostManager)
    val needed =
      buildList {
        if (!SystemDeviceRepository.hasLocationPermission(context)) {
          add(Manifest.permission.ACCESS_FINE_LOCATION)
          add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (!SystemDeviceRepository.hasCalendarPermission(context)) {
          add(Manifest.permission.READ_CALENDAR)
        }
      }
    if (needed.isNotEmpty()) {
      startupPermissionLauncher.launch(needed.toTypedArray())
    } else {
      promptDefaultHomeIfNeeded()
    }
  }

  val pageWidthPx = rootSize.width.toFloat().coerceAtLeast(1f)
  val hubPageIndex = if (hasPageOne) 2 else 1
  val hubProgress: () -> Float = {
    (pagerState.currentPage + pagerState.currentPageOffsetFraction - (hubPageIndex - 1))
      .coerceIn(0f, 1f)
  }

  val backdropInfo =
    remember(
      state.wallpaperPreset,
      state.customWallpaperBitmap,
      state.isMidnightMode,
      state.glassBlurRadiusDp,
      state.isPlainSurfaceMode,
      state.wallpaperBlurDp,
      state.wallpaperDimAmount,
      rootSize,
    ) {
      LuminaBackdropInfo(
        preset = state.wallpaperPreset,
        customWallpaperBitmap = state.customWallpaperBitmap,
        isMidnight = state.isMidnightMode,
        rootSize = rootSize,
        glassBlurRadiusDp = state.glassBlurRadiusDp,
        isPlainSurfaceMode = state.isPlainSurfaceMode,
        wallpaperBlurDp = state.wallpaperBlurDp,
        wallpaperDimAmount = state.wallpaperDimAmount,
      )
    }
  val parallaxProvider: () -> Float = {
    if (state.wallpaperParallaxEnabled) {
      (pagerState.currentPage + pagerState.currentPageOffsetFraction) * pageWidthPx
    } else {
      0f
    }
  }

  val shadeProgress = max(state.controlShadeProgress, state.notificationShadeProgress)
  val hasForegroundOverlay =
    state.openFolderId != null ||
      state.openHubCategory != null ||
      state.contextMenuApp != null ||
      state.editMenuOpen ||
      state.spotlightOpen ||
      state.widgetDrawerOpen ||
      state.wallpaperStudioOpen ||
      state.launcherSettingsOpen ||
      state.hardwareOverlayMode != HardwareOverlayMode.NONE ||
      shadeProgress > 0.02f

  val overlayBlurDp =
    when {
      shadeProgress > 0.02f -> (28f * shadeProgress).dp
      state.openFolderId != null ||
        state.openHubCategory != null ||
        state.contextMenuApp != null ||
        state.spotlightOpen ||
        state.wallpaperStudioOpen ||
        state.launcherSettingsOpen -> 26.dp
      state.editMenuOpen -> 22.dp
      else -> 0.dp
    }

  val animatedOverlayBlurDp by animateDpAsState(
    targetValue = overlayBlurDp,
    animationSpec = LuminaMotion.fluid(),
    label = "overlayBlur",
  )
  val wallpaperBlur =
    Modifier.graphicsLayer {
      val radiusDp = max(animatedOverlayBlurDp.value, 34f * hubProgress())
      val px = radiusDp * density
      renderEffect =
        if (px > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          androidx.compose.ui.graphics.BlurEffect(px, px, androidx.compose.ui.graphics.TileMode.Clamp)
        } else {
          null
        }
    }

  val launching = state.launchingAppId != null
  val homeScale by animateFloatAsState(
    targetValue =
      when {
        launching -> 1.10f
        shadeProgress > 0.02f -> 1f - 0.04f * shadeProgress
        state.openFolderId != null || state.spotlightOpen || state.contextMenuApp != null -> 0.94f
        else -> 1f
      },
    animationSpec = LuminaMotion.fluid(),
    label = "homeScale",
  )
  val homeAlpha by animateFloatAsState(
    targetValue = if (launching) 0f else 1f,
    animationSpec = LuminaMotion.fluid(),
    label = "homeAlpha",
  )

  val wallpaperLayer = rememberGraphicsLayer()
  val sceneLayer = rememberGraphicsLayer()
  val overlayProgressState =
    rememberUpdatedState(if (hasForegroundOverlay || state.backGestureActive) 1f else 0f)
  val overlayBlurScale by animateFloatAsState(
    targetValue = overlayProgressState.value,
    animationSpec = LuminaMotion.fluid(),
    label = "glassBlurScale",
  )
  val overlayBlurScaleState = rememberUpdatedState(overlayBlurScale)
  val homeBackdrop =
    remember(backdropInfo, wallpaperLayer) { backdropInfo.copy(layer = wallpaperLayer) }
  val overlayBackdrop =
    remember(backdropInfo, sceneLayer, overlayBlurScaleState) {
      backdropInfo.copy(layer = sceneLayer, blurScale = { overlayBlurScaleState.value })
    }

  val rootView = LocalView.current
  val launchWithAnim: (InstalledApp) -> Unit = { app ->
    val b = state.iconBoundsMap
    val rect =
      b["app_${app.id}"] ?: b["dock_${app.id}"] ?: b["hub_${app.id}"]
        ?: b["cat_app_${app.id}"] ?: b["folder_app_${app.id}"]
    viewModel.launchRealApp(context, app, rootView, rect)
  }

  val canHandleLauncherBack =
    hasForegroundOverlay ||
      state.isEditMode ||
      state.editMenuOpen ||
      state.iconStyleSheetOpen ||
      state.hardwareOverlayMode != HardwareOverlayMode.NONE

  val performLauncherBackAction: () -> Unit = {
    when {
      state.hardwareOverlayMode != HardwareOverlayMode.NONE -> viewModel.dismissHardwareOverlay()
      state.controlShadeProgress > 0f -> viewModel.setControlShadeProgress(0f)
      state.notificationShadeProgress > 0f -> viewModel.setNotificationShadeProgress(0f)
      state.contextMenuApp != null -> viewModel.dismissAppContextMenu()
      state.launcherSettingsOpen -> viewModel.setLauncherSettingsOpen(false)
      state.wallpaperStudioOpen -> viewModel.setWallpaperStudioOpen(false)
      state.iconStyleSheetOpen -> viewModel.setIconStyleSheetOpen(false)
      state.widgetDrawerOpen -> viewModel.setWidgetDrawerOpen(false)
      state.editMenuOpen -> viewModel.setEditMenuOpen(false)
      state.spotlightOpen -> viewModel.setSpotlightOpen(false)
      state.openFolderId != null -> viewModel.openFolder(null)
      state.openHubCategory != null -> viewModel.openHubCategory(null)
      state.isEditMode -> viewModel.setEditMode(false)
    }
  }

  val customBackActive = state.effectiveCustomBackEnabled

  BackHandler(enabled = canHandleLauncherBack && !customBackActive) {
    performLauncherBackAction()
  }

  PredictiveBackHandler(enabled = canHandleLauncherBack && customBackActive) { progress ->
    val maxH = rootSize.height.toFloat().coerceAtLeast(1f)
    try {
      progress.collect { backEvent ->
        viewModel.updateBackGesture(
          active = true,
          isLeftEdge = backEvent.swipeEdge == BackEventCompat.EDGE_LEFT,
          yFraction = (backEvent.touchY / maxH).coerceIn(0.14f, 0.86f),
          progress = backEvent.progress,
        )
      }
      performLauncherBackAction()
      viewModel.clearBackGesture()
    } catch (_: CancellationException) {
      viewModel.clearBackGesture()
    }
  }

  val openFolderData =
    remember(state.openFolderId, state.page0Items, state.page1Items) {
      val all = state.page0Items + state.page1Items
      all
        .filterIsInstance<HomeGridItem.FolderItem>()
        .firstOrNull { it.folder.id == state.openFolderId }
        ?.folder
    }

  val onToggleEdgeOverlayAction: () -> Unit = {
    runCatching { context.startActivity(AosShadeService.buildSettingsIntent()) }
  }

  val onRequestMediaAccessAction: () -> Unit = {
    runCatching { context.startActivity(MediaMonitor.buildAccessSettingsIntent()) }
  }

  val onRequestDefaultHomeAction: () -> Unit = {
    val homeIntent = SystemDeviceRepository.buildDefaultHomeIntent(context)
    runCatching { defaultHomeLauncher.launch(homeIntent) }
  }

  LuminaTheme(isMidnight = state.isMidnightMode) {
    CompositionLocalProvider(LocalLuminaBackdrop provides overlayBackdrop) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { rootSize = it }
            .imePadding(),
      ) {
        Box(modifier = Modifier.fillMaxSize().recordBackdrop(sceneLayer)) {
          CompositionLocalProvider(LocalLuminaBackdrop provides homeBackdrop) {
            MeshWallpaperLayer(
              backdrop = backdropInfo,
              blurRadius = 0.dp,
              parallaxProvider = parallaxProvider,
              modifier = Modifier.recordBackdrop(wallpaperLayer).then(wallpaperBlur),
            )

            LuminaHomeWorkspace(
              state = state,
              pagerState = pagerState,
              hasPageOne = hasPageOne,
              widgetHostManager = widgetHostManager,
              onLaunchApp = launchWithAnim,
              onWeatherWidgetClick = {
                if (!state.weather.hasLocationPermission) {
                  startupPermissionLauncher.launch(
                    arrayOf(
                      Manifest.permission.ACCESS_FINE_LOCATION,
                      Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                  )
                } else {
                  viewModel.launchMapsFromWeather(context)
                }
              },
              onCalendarWidgetClick = {
                if (!state.calendarSnapshot.hasPermission) {
                  calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                } else {
                  viewModel.launchCalendarFromWidget(context)
                }
              },
              onClockWidgetClick = { viewModel.launchClockFromWidget(context) },
              onBatteryWidgetClick = { viewModel.openBatterySettings(context) },
              onTogglePlayPause = { viewModel.toggleMusicPlayPause(context) },
              onSkipNext = { viewModel.skipNextTrack(context) },
              onSkipPrev = { viewModel.skipPreviousTrack(context) },
              onOpenMusicPlayer = {
                val musicApp =
                  state.installedApps.firstOrNull {
                    it.title.contains("music", ignoreCase = true) ||
                      it.packageName.contains("music", ignoreCase = true) ||
                      it.packageName.contains("spotify", ignoreCase = true)
                  }
                if (musicApp != null) launchWithAnim(musicApp)
              },
              onOpenFolder = { id -> viewModel.openFolder(id) },
              onOpenCategory = { cat -> viewModel.openHubCategory(cat) },
              onOpenSpotlight = { viewModel.setSpotlightOpen(true) },
              onOpenAppContextMenu = { app, pageIdx, itemId, key ->
                viewModel.openAppContextMenu(app, pageIdx, itemId, key)
              },
              onDismissAppContextMenu = { viewModel.dismissAppContextMenu() },
              onEnterEditMode = { viewModel.setEditMode(true) },
              onExitEditMode = { viewModel.setEditMode(false) },
              onToggleEditMenu = { viewModel.setEditMenuOpen(!state.editMenuOpen) },
              onRemoveItem = { page, id -> viewModel.removeItemFromPage(page, id, context) },
              onMoveGridItem = { page, from, to -> viewModel.moveGridItem(page, from, to) },
              onPersistPageOrder = { page -> viewModel.persistPageOrder(context, page) },
              onForceShowPageOne = { dragReservePageOne = it },
              onMoveItemBetweenPages = { itemId, fromPage, toPage, targetIdx ->
                viewModel.moveItemBetweenPages(
                  itemId = itemId,
                  fromPage = fromPage,
                  toPage = toPage,
                  targetIndex = targetIdx,
                  context = context,
                  widgetHostManager = widgetHostManager,
                )
              },
              onMoveAppToDock = { app, fromPage, dockIdx, maxDock ->
                viewModel.moveAppToDock(app, fromPage, dockIdx, maxDock, context)
              },
              onMoveAppFromDockToPage = { app, toPage, targetIdx ->
                viewModel.moveAppFromDockToPage(app, toPage, targetIdx, context)
              },
              onMoveDockApp = { fromIdx, toIdx ->
                viewModel.moveDockApp(fromIdx, toIdx, context)
              },
              onPersistAllLayouts = { viewModel.persistAllLayouts(context) },
              onResizeWidget = { itemId, cols, rows ->
                viewModel.setWidgetSpan(context, widgetHostManager, itemId, cols, rows)
              },
              onRemoveAndroidWidget = { wid ->
                viewModel.removeAndroidWidget(context, widgetHostManager, wid)
              },
              onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
              modifier =
                Modifier
                  .graphicsLayer {
                    scaleX = homeScale
                    scaleY = homeScale
                    alpha = homeAlpha
                  }
                  .compatBlur(animatedOverlayBlurDp),
            )
          }
        }

        // Layer 2: Expanded Folder, Hub Category, Edit Popover & Customization Overlays
        FolderExpandedOverlay(
          folder = openFolderData,
          state = state,
          onDismiss = { viewModel.openFolder(null) },
          onRename = { id, title -> viewModel.renameFolder(id, title, context) },
          onLaunchApp = launchWithAnim,
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
        )

        HubCategoryExpandedOverlay(
          category = state.openHubCategory,
          installedApps = state.installedApps,
          savedOrder = state.openHubCategory?.let { state.hubAppOrder[it.name] }.orEmpty(),
          iconStyle = state.iconStyle,
          iconTintColor = state.iconTint.color,
          styledIcons = state.styledIcons,
          onMoveApp = { cat, ids, from, to -> viewModel.moveHubApp(cat, ids, from, to) },
          onPersistOrder = { cat -> viewModel.persistHubOrder(context, cat) },
          onOpenAppContextMenu = { app, key ->
            viewModel.openAppContextMenu(app, -1, null, key)
          },
          onDismissAppContextMenu = { viewModel.dismissAppContextMenu() },
          onDismiss = { viewModel.openHubCategory(null) },
          onLaunchApp = launchWithAnim,
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
        )

        AppContextMenuOverlay(
          app = state.contextMenuApp,
          originRect = state.contextMenuOriginRect,
          rootWidthPx = rootSize.width.toFloat(),
          rootHeightPx = rootSize.height.toFloat(),
          canRemove = state.contextMenuItemId != null,
          state = state,
          onDismiss = { viewModel.dismissAppContextMenu() },
          onOpenApp = launchWithAnim,
          onEnterEditMode = {
            viewModel.dismissAppContextMenu()
            viewModel.setEditMode(true)
          },
          onRemoveApp = {
            val itemId = state.contextMenuItemId
            if (itemId != null) {
              viewModel.removeItemFromPage(state.contextMenuPageIndex, itemId, context)
            }
            viewModel.dismissAppContextMenu()
          },
          onUninstallApp = { app -> viewModel.uninstallApp(context, app) },
        )

        EditModePopoverMenu(
          visible =
            state.isEditMode &&
              state.editMenuOpen &&
              !state.widgetDrawerOpen &&
              !state.iconStyleSheetOpen &&
              !state.wallpaperStudioOpen &&
              !state.launcherSettingsOpen,
          onDismiss = { viewModel.setEditMenuOpen(false) },
          onOpenWidgets = { viewModel.setWidgetDrawerOpen(true) },
          onOpenIconStyles = { viewModel.setIconStyleSheetOpen(true) },
          onOpenWallpaperStudio = { viewModel.setWallpaperStudioOpen(true) },
          onOpenLauncherSettings = { viewModel.setLauncherSettingsOpen(true) },
        )

        EditModeWidgetWallpaperSheet(
          visible = state.widgetDrawerOpen,
          state = state,
          onDismiss = { viewModel.setWidgetDrawerOpen(false) },
          onToggleWidget = { viewModel.toggleWidgetVisibility(it, context) },
          onSelectAndroidWidget = { preview ->
            val wid = widgetHostManager.allocateAppWidgetId() ?: return@EditModeWidgetWallpaperSheet
            val info = preview.info
            if (widgetHostManager.bindIfAllowed(wid, info)) {
              if (widgetHostManager.requiresConfiguration(info)) {
                val cfgIntent = widgetHostManager.buildConfigureIntent(wid, info)
                if (cfgIntent != null) {
                  pendingWidgetId = wid
                  pendingWidgetInfo = info
                  widgetConfigLauncher.launch(cfgIntent)
                } else {
                  viewModel.addBoundAndroidWidget(context, widgetHostManager, info, wid, pageIndex = 0)
                }
              } else {
                viewModel.addBoundAndroidWidget(context, widgetHostManager, info, wid, pageIndex = 0)
              }
            } else {
              pendingWidgetId = wid
              pendingWidgetInfo = info
              runCatching {
                widgetBindLauncher.launch(widgetHostManager.buildBindIntent(wid, info))
              }.onFailure {
                widgetHostManager.deleteAppWidgetId(wid)
                pendingWidgetId = null
                pendingWidgetInfo = null
              }
            }
          },
          onRestoreApp = { app -> viewModel.addAppToHome(app, context) },
        )

        IconStyleCustomizerOverlay(
          visible = state.iconStyleSheetOpen,
          state = state,
          onDismiss = { viewModel.setIconStyleSheetOpen(false) },
          onSelectStyle = { viewModel.setIconStyle(context, it) },
          onSelectTint = { viewModel.setIconTint(context, it) },
          onSelectSize = { viewModel.setIconSize(context, it) },
          onToggleLabels = { viewModel.setShowHomeLabels(context, it) },
        )

        WallpaperStudioOverlay(
          visible = state.wallpaperStudioOpen,
          state = state,
          onDismiss = { viewModel.setWallpaperStudioOpen(false) },
          onBrowseDevicePhotos = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
          },
          onSelectCustomEntry = { viewModel.selectCustomWallpaperEntry(context, it) },
          onDeleteCustomEntry = { viewModel.deleteCustomWallpaperEntry(context, it) },
          onSelectPreset = { viewModel.setWallpaperPreset(context, it) },
          onWallpaperBlurChange = { viewModel.setWallpaperBlurDp(context, it) },
          onWallpaperDimChange = { viewModel.setWallpaperDimAmount(context, it) },
          onToggleParallax = { viewModel.setWallpaperParallaxEnabled(context, it) },
          onApplyToDevice = { viewModel.applyCurrentWallpaperToSystem(context) },
        )

        LauncherSettingsOverlay(
          visible = state.launcherSettingsOpen,
          state = state,
          onDismiss = { viewModel.setLauncherSettingsOpen(false) },
          onSetPlainMode = { viewModel.setPlainSurfaceMode(context, it) },
          onGlassBlurChange = { viewModel.setGlassBlurRadiusDp(context, it) },
          onOpenWallpaperStudio = {
            viewModel.setLauncherSettingsOpen(false)
            viewModel.setWallpaperStudioOpen(true)
          },
          onOpenIconStyles = {
            viewModel.setLauncherSettingsOpen(false)
            viewModel.setIconStyleSheetOpen(true)
          },
          onToggleTheme = { viewModel.toggleMidnightMode(context) },
          onToggleLabels = { viewModel.setShowHomeLabels(context, it) },
          onToggleParallax = { viewModel.setWallpaperParallaxEnabled(context, it) },
          onRequestDefaultHome = onRequestDefaultHomeAction,
          onToggleEdgeOverlay = onToggleEdgeOverlayAction,
          onSelectButtonProfile = { viewModel.setHardwareButtonProfile(context, it) },
          onSelectButtonEdges = { volEdge, pwrEdge ->
            viewModel.setHardwareButtonEdges(context, volEdge, pwrEdge)
          },
          onButtonPositionsChange = { volY, pwrY ->
            viewModel.setHardwareButtonYFractions(context, volY, pwrY)
          },
          onPreviewVolumeOverlay = {
            viewModel.setLauncherSettingsOpen(false)
            viewModel.showHardwareVolumeOverlay(context)
          },
          onToggleCustomBackGesture = { viewModel.setCustomBackGestureEnabled(context, it) },
          onToggleAosPieces = { viewModel.setAosPiecesEnabled(context, it) },
        )

        // Layer 3: Spotlight Quick Search
        SpotlightSearchOverlay(
          state = state,
          originRect = state.iconBoundsMap["home_search_pill"] ?: Rect.Zero,
          rootWidthPx = rootSize.width.toFloat(),
          rootHeightPx = rootSize.height.toFloat(),
          onQueryChange = { viewModel.updateSpotlightQuery(it) },
          onDismiss = { viewModel.setSpotlightOpen(false) },
          onLaunchApp = launchWithAnim,
          onLaunchCalculator = { viewModel.launchCalculatorFromControlCenter(context) },
        )

        // Layer 4: in-launcher unified Quick Settings + Notifications shade
        UnifiedShadeOverlay(
          state = state,
          onDismiss = {
            viewModel.setControlShadeProgress(0f)
            viewModel.setNotificationShadeProgress(0f)
          },
          onOpenAirplaneSettings = { viewModel.handleAirplaneControl(context) },
          onOpenCellularSettings = { viewModel.handleCellularControl(context) },
          onOpenWifiSettings = { viewModel.handleWifiControl(context) },
          onOpenBluetoothSettings = { viewModel.handleBluetoothControl(context) },
          onTogglePlayPause = { viewModel.toggleMusicPlayPause(context) },
          onSkipNext = { viewModel.skipNextTrack(context) },
          onSkipPrev = { viewModel.skipPreviousTrack(context) },
          onBrightnessChange = { viewModel.setDeviceBrightness(context, activity, it) },
          onVolumeChange = { viewModel.setDeviceVolume(context, it) },
          onToggleFlashlight = { viewModel.toggleFlashlight(context) },
          onLaunchTimer = { viewModel.launchTimerFromControlCenter(context) },
          onLaunchCalculator = { viewModel.launchCalculatorFromControlCenter(context) },
          onToggleScreenRecord = { viewModel.toggleScreenRecording() },
          onToggleDoNotDisturb = { viewModel.handleDoNotDisturbControl(context) },
          onOpenHotspotSettings = { viewModel.handleHotspotControl(context) },
          onOpenCastSettings = { viewModel.handleCastControl(context) },
          onOpenQuickShare = { viewModel.handleQuickShareControl(context) },
          onOpenDrivingMode = { viewModel.handleDrivingModeControl(context) },
          onOpenBatterySaver = { viewModel.handleBatterySaverControl(context) },
          onOpenSystemSettings = {
            SystemDeviceRepository.launchSystemAction(context, Intent(Settings.ACTION_SETTINGS))
          },
          onToggleTheme = { viewModel.toggleMidnightMode(context) },
          onToggleEdgeOverlay = onToggleEdgeOverlayAction,
          onRequestDefaultHome = onRequestDefaultHomeAction,
          onRequestMediaAccess = onRequestMediaAccessAction,
          onOpenNotification = { item -> viewModel.openNotification(context, item) },
          onTriggerAction = { item, action -> viewModel.triggerNotificationAction(context, item, action) },
          onDismissNotification = { key -> viewModel.dismissNotification(key) },
          onClearAll = { viewModel.clearAllNotifications() },
        )

        // Layer 5: in-launcher floating heads-up banner & top-edge pull-down zone
        if (!state.edgeOverlayEnabled) {
          val fallbackHeadsUp = if (shadeProgress > 0.1f) null else state.activeHeadsUp
          HeadsUpBannerHost(
            notification = fallbackHeadsUp,
            showBackdrop = true,
            topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            onOpen = { item -> viewModel.openNotification(context, item) },
            onAction = { item, action -> viewModel.triggerNotificationAction(context, item, action) },
            onDismiss = { viewModel.dismissHeadsUp() },
            modifier = Modifier.align(Alignment.TopCenter),
          )

          LuminaStatusBar(
            onShadeDragStart = { anchorXFraction ->
              viewModel.setShadeAnchorFraction(anchorXFraction)
              viewModel.refreshDeviceControls(context)
              viewModel.setShadeDragging(true)
            },
            onShadeDrag = { viewModel.setControlShadeProgress(it) },
            onShadeRelease = { progress ->
              viewModel.setShadeDragging(false)
              viewModel.setControlShadeProgress(if (progress > 0.22f) 1f else 0f)
            },
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
          )
        }

        // Layer 6: No-tint Liquid Glass Volume Card (in-launcher fallback)
        if (!state.edgeOverlayEnabled || AosShadeService.instance == null) {
          HardwareButtonOverlay(
            state = state,
            showBackdrop = true,
            onDismiss = { viewModel.dismissHardwareOverlay() },
            onVolumeChange = { stream, value ->
              viewModel.setStreamVolumeFromOverlay(context, stream, value)
            },
            onToggleExpand = {
              viewModel.setHardwareOverlayExpanded(!state.hardwareOverlayExpanded)
            },
            onOpenSoundSettings = {
              SystemDeviceRepository.launchSystemAction(
                context,
                Intent(Settings.ACTION_SOUND_SETTINGS),
              )
              viewModel.dismissHardwareOverlay()
            },
          )
        }

        // Layer 7: Custom no-tint Glass Back Gesture edge strips & native arrow suppression (only when Gesture Nav is active)
        if (customBackActive) {
          val haptics = LocalHapticFeedback.current
          val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
          val useInLauncherStrips =
            canHandleLauncherBack && (!state.edgeOverlayEnabled || AosShadeService.instance == null)
          listOf(true, false).forEach { isLeft ->
            Box(
              modifier =
                Modifier
                  .align(if (isLeft) Alignment.BottomStart else Alignment.BottomEnd)
                  .padding(bottom = navBottom + 24.dp)
                  .width(24.dp)
                  .height(196.dp)
                  .systemGestureExclusion()
                  .then(
                    if (useInLauncherStrips) {
                      Modifier.pointerInput(isLeft, canHandleLauncherBack) {
                        var totalDx = 0f
                        var lastY = size.height / 2f
                        var didHaptic = false
                        detectHorizontalDragGestures(
                          onDragStart = { offset ->
                            totalDx = 0f
                            lastY = offset.y
                            didHaptic = false
                          },
                          onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDx += if (isLeft) dragAmount else -dragAmount
                            lastY = change.position.y
                            val maxH = size.height.toFloat().coerceAtLeast(1f)
                            val progress = (totalDx / 160f).coerceIn(0f, 1f)
                            val yFrac = (0.24f + 0.62f * (lastY / maxH)).coerceIn(0.14f, 0.86f)
                            if (progress > 0.04f) {
                              viewModel.updateBackGesture(
                                active = true,
                                isLeftEdge = isLeft,
                                yFraction = yFrac,
                                progress = progress,
                              )
                            }
                            if (progress >= 0.55f && !didHaptic) {
                              didHaptic = true
                              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                          },
                          onDragEnd = {
                            if (viewModel.uiState.value.backGestureProgress >= 0.55f) {
                              performLauncherBackAction()
                            }
                            viewModel.clearBackGesture()
                          },
                          onDragCancel = { viewModel.clearBackGesture() },
                        )
                      }
                    } else {
                      Modifier
                    },
                  ),
            )
          }

          if (!state.edgeOverlayEnabled || AosShadeService.instance == null) {
            BackGesturePillOverlay(
              state = state,
              showBackdrop = true,
            )
          }
        }

        if (state.flashlightOn) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .border(
                  width = 3.dp,
                  brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.22f))),
                  shape = RectangleShape,
                ),
          )
        }
      }
    }
  }
}
