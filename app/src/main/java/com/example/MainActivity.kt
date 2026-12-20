package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SystemDeviceRepository
import com.example.model.HomeGridItem
import com.example.service.GlobalEdgeOverlayService
import com.example.state.LuminaViewModel
import com.example.ui.components.LuminaStatusBar
import com.example.ui.components.NotificationLockCoverOverlay
import com.example.ui.components.QuickControlShadeOverlay
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.glass.LuminaBackdropInfo
import com.example.ui.glass.MeshWallpaperLayer
import com.example.ui.glass.compatBlur
import com.example.ui.home.AppContextMenuOverlay
import com.example.ui.home.EditModeWidgetWallpaperSheet
import com.example.ui.home.FolderExpandedOverlay
import com.example.ui.home.HubCategoryExpandedOverlay
import com.example.ui.home.LuminaHomeWorkspace
import com.example.ui.overlays.SpotlightSearchOverlay
import com.example.ui.theme.LuminaTheme
import com.example.widgets.LauncherWidgetHostManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.max

class MainActivity : ComponentActivity() {

  private val externalOverlayRequest = MutableStateFlow<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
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
    handleOverlayIntent(intent)

    setContent {
      val luminaViewModel: LuminaViewModel = viewModel()
      val incomingOverlay by externalOverlayRequest.collectAsStateWithLifecycle()
      LuminaOsRoot(
        viewModel = luminaViewModel,
        externalOverlayTrigger = incomingOverlay,
        onConsumeExternalOverlay = { externalOverlayRequest.value = null },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleOverlayIntent(intent)
  }

  private fun handleOverlayIntent(intent: Intent?) {
    val mode = intent?.getStringExtra(GlobalEdgeOverlayService.EXTRA_OPEN_OVERLAY) ?: return
    externalOverlayRequest.value = mode
  }
}

@Composable
fun LuminaOsRoot(
  viewModel: LuminaViewModel,
  externalOverlayTrigger: String? = null,
  onConsumeExternalOverlay: () -> Unit = {},
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val view = androidx.compose.ui.platform.LocalView.current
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

  val hasPageOne =
    remember(state.page1Items, state.addedAndroidWidgets) {
      state.page1Items.isNotEmpty() || state.addedAndroidWidgets.any { it.pageIndex == 1 }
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

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
      val granted =
        permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      viewModel.onLocationPermissionResult(context, granted)
      promptDefaultHomeIfNeeded()
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri != null) {
        viewModel.applyPickedWallpaper(context, uri)
      }
    }

  val overlayPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) {
      val granted = SystemDeviceRepository.canDrawOverlays(context)
      viewModel.setEdgeOverlayEnabled(context, granted)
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
          viewModel.addBoundAndroidWidget(widgetHostManager, info, wid, pageIndex = 0)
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
        viewModel.addBoundAndroidWidget(widgetHostManager, info, wid, pageIndex = 0)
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
        Lifecycle.Event.ON_RESUME -> viewModel.refreshDeviceControls(context)
        Lifecycle.Event.ON_STOP -> widgetHostManager.stopListening()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      SystemDeviceRepository.unregisterTorchCallback(context, torchCb)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.initializeDeviceData(context, widgetHostManager)
    if (!SystemDeviceRepository.hasLocationPermission(context)) {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        ),
      )
    } else {
      promptDefaultHomeIfNeeded()
    }
  }

  LaunchedEffect(externalOverlayTrigger) {
    when (externalOverlayTrigger) {
      GlobalEdgeOverlayService.OVERLAY_CONTROL -> {
        viewModel.refreshDeviceControls(context)
        viewModel.setControlShadeProgress(1f)
        onConsumeExternalOverlay()
      }
      GlobalEdgeOverlayService.OVERLAY_LOCK -> {
        viewModel.setNotificationShadeProgress(1f)
        onConsumeExternalOverlay()
      }
    }
  }

  val pageWidthPx = rootSize.width.toFloat().coerceAtLeast(1f)
  val liveParallaxPx = (pagerState.currentPage + pagerState.currentPageOffsetFraction) * pageWidthPx

  val backdropInfo =
    remember(
      state.wallpaperPreset,
      state.customWallpaperBitmap,
      state.isMidnightMode,
      liveParallaxPx,
      rootSize,
    ) {
      LuminaBackdropInfo(
        preset = state.wallpaperPreset,
        customWallpaperBitmap = state.customWallpaperBitmap,
        isMidnight = state.isMidnightMode,
        parallaxOffsetPx = liveParallaxPx,
        rootSize = rootSize,
      )
    }

  val shadeProgress = max(state.controlShadeProgress, state.notificationShadeProgress)
  val hasForegroundOverlay =
    state.openFolderId != null ||
      state.openHubCategory != null ||
      state.contextMenuApp != null ||
      state.spotlightOpen ||
      state.isAppSwitcherOpen ||
      state.widgetDrawerOpen ||
      shadeProgress > 0.02f

  val targetBlurDp =
    when {
      shadeProgress > 0.02f -> (28f * shadeProgress).dp
      state.openFolderId != null ||
        state.openHubCategory != null ||
        state.contextMenuApp != null ||
        state.spotlightOpen ||
        state.isAppSwitcherOpen -> 26.dp
      else -> 0.dp
    }

  val animatedBlurDp by animateDpAsState(
    targetValue = targetBlurDp,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioLowBouncy,
      stiffness = Spring.StiffnessMediumLow,
    ),
    label = "backdropBlur",
  )

  val homeScale by animateFloatAsState(
    targetValue =
      when {
        state.isAppSwitcherOpen -> 0.90f
        shadeProgress > 0.02f -> 1f - 0.04f * shadeProgress
        state.openFolderId != null || state.spotlightOpen || state.contextMenuApp != null -> 0.94f
        else -> 1f
      },
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioLowBouncy,
      stiffness = Spring.StiffnessMediumLow,
    ),
    label = "homeScale",
  )

  BackHandler(enabled = hasForegroundOverlay || state.isEditMode) {
    when {
      state.controlShadeProgress > 0f -> viewModel.setControlShadeProgress(0f)
      state.notificationShadeProgress > 0f -> viewModel.setNotificationShadeProgress(0f)
      state.contextMenuApp != null -> viewModel.dismissAppContextMenu()
      state.spotlightOpen -> viewModel.setSpotlightOpen(false)
      state.openFolderId != null -> viewModel.openFolder(null)
      state.openHubCategory != null -> viewModel.openHubCategory(null)
      state.widgetDrawerOpen -> viewModel.setWidgetDrawerOpen(false)
      state.isAppSwitcherOpen -> viewModel.closeOverlaysToHome()
      state.isEditMode -> viewModel.setEditMode(false)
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
    if (!SystemDeviceRepository.canDrawOverlays(context)) {
      val permIntent =
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:${context.packageName}"),
        )
      runCatching { overlayPermissionLauncher.launch(permIntent) }
    } else {
      viewModel.setEdgeOverlayEnabled(context, !state.edgeOverlayEnabled)
    }
  }

  val onRequestDefaultHomeAction: () -> Unit = {
    val homeIntent = SystemDeviceRepository.buildDefaultHomeIntent(context)
    runCatching { defaultHomeLauncher.launch(homeIntent) }
  }

  LuminaTheme(isMidnight = state.isMidnightMode) {
    CompositionLocalProvider(LocalLuminaBackdrop provides backdropInfo) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { rootSize = it }
            .imePadding(),
      ) {
        // Layer 0: Full-screen Wallpaper with real-time parallax & optical blur
        MeshWallpaperLayer(
          backdrop = backdropInfo,
          blurRadius = animatedBlurDp,
        )

        // Layer 1: Multi-Page Home Grid, Widgets, App Library & Dock
        LuminaHomeWorkspace(
          state = state,
          pagerState = pagerState,
          hasPageOne = hasPageOne,
          widgetHostManager = widgetHostManager,
          onLaunchApp = { app -> viewModel.launchRealApp(context, app) },
          onWeatherWidgetClick = {
            if (!state.weather.hasLocationPermission) {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
              )
            } else {
              viewModel.launchMapsFromWeather(context)
            }
          },
          onCalendarWidgetClick = { viewModel.launchCalendarFromWidget(context) },
          onOpenFolder = { id -> viewModel.openFolder(id) },
          onOpenCategory = { cat -> viewModel.openHubCategory(cat) },
          onOpenSpotlight = { viewModel.setSpotlightOpen(true) },
          onOpenAppContextMenu = { app, pageIdx, itemId, key ->
            viewModel.openAppContextMenu(app, pageIdx, itemId, key)
          },
          onEnterEditMode = { viewModel.setEditMode(true) },
          onExitEditMode = { viewModel.setEditMode(false) },
          onOpenWidgetDrawer = { viewModel.setWidgetDrawerOpen(true) },
          onRemoveItem = { page, id -> viewModel.removeItemFromPage(page, id) },
          onReorderTap = { page, id -> viewModel.handleEditReorderTap(page, id) },
          onMoveGridItem = { page, from, to -> viewModel.moveGridItem(page, from, to) },
          onToggleWidget = { widget -> viewModel.toggleWidgetVisibility(widget) },
          onRemoveAndroidWidget = { wid -> viewModel.removeAndroidWidget(widgetHostManager, wid) },
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
          modifier =
            Modifier
              .graphicsLayer {
                scaleX = homeScale
                scaleY = homeScale
              }
              .compatBlur(animatedBlurDp),
        )

        // Layer 2: Expanded Folder, Hub Category, Long-Press Context Menu & Customize Home Sheet
        FolderExpandedOverlay(
          folder = openFolderData,
          onDismiss = { viewModel.openFolder(null) },
          onRename = { id, title -> viewModel.renameFolder(id, title) },
          onLaunchApp = { app -> viewModel.launchRealApp(context, app) },
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
        )

        HubCategoryExpandedOverlay(
          category = state.openHubCategory,
          installedApps = state.installedApps,
          onDismiss = { viewModel.openHubCategory(null) },
          onLaunchApp = { app -> viewModel.launchRealApp(context, app) },
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
        )

        AppContextMenuOverlay(
          app = state.contextMenuApp,
          originRect = state.contextMenuOriginRect,
          rootWidthPx = rootSize.width.toFloat(),
          rootHeightPx = rootSize.height.toFloat(),
          canRemove = state.contextMenuItemId != null,
          onDismiss = { viewModel.dismissAppContextMenu() },
          onOpenApp = { app -> viewModel.launchRealApp(context, app) },
          onEnterEditMode = {
            viewModel.dismissAppContextMenu()
            viewModel.setEditMode(true)
          },
          onRemoveApp = {
            val itemId = state.contextMenuItemId
            if (itemId != null) {
              viewModel.removeItemFromPage(state.contextMenuPageIndex, itemId)
            }
            viewModel.dismissAppContextMenu()
          },
        )

        EditModeWidgetWallpaperSheet(
          visible = state.widgetDrawerOpen,
          state = state,
          onDismiss = { viewModel.setWidgetDrawerOpen(false) },
          onToggleWidget = { viewModel.toggleWidgetVisibility(it) },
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
                  viewModel.addBoundAndroidWidget(widgetHostManager, info, wid, pageIndex = 0)
                }
              } else {
                viewModel.addBoundAndroidWidget(widgetHostManager, info, wid, pageIndex = 0)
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
          onSelectWallpaper = { preset -> viewModel.setWallpaperPreset(context, preset) },
          onPickCustomPhoto = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
          },
          onToggleTheme = { viewModel.toggleMidnightMode(context) },
          onToggleEdgeOverlay = onToggleEdgeOverlayAction,
          onRequestDefaultHome = onRequestDefaultHomeAction,
          onRestoreApp = { app -> viewModel.addAppToHome(app) },
        )

        // Layer 3: Spotlight Quick Search
        SpotlightSearchOverlay(
          state = state,
          originRect = state.iconBoundsMap["home_search_pill"] ?: Rect.Zero,
          rootWidthPx = rootSize.width.toFloat(),
          rootHeightPx = rootSize.height.toFloat(),
          onQueryChange = { viewModel.updateSpotlightQuery(it) },
          onDismiss = { viewModel.setSpotlightOpen(false) },
          onLaunchApp = { app -> viewModel.launchRealApp(context, app) },
          onLaunchCalculator = { viewModel.launchCalculatorFromControlCenter(context) },
        )

        // Layer 4: Control Shade (Top-Right 45%) & Notification/Lock Cover (Top-Left 55%)
        QuickControlShadeOverlay(
          state = state,
          onDismiss = { viewModel.setControlShadeProgress(0f) },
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
          onToggleFocusMode = { viewModel.toggleFocusMode() },
          onToggleTheme = { viewModel.toggleMidnightMode(context) },
          onToggleEdgeOverlay = onToggleEdgeOverlayAction,
          onRequestDefaultHome = onRequestDefaultHomeAction,
        )

        NotificationLockCoverOverlay(
          state = state,
          onDismiss = { viewModel.setNotificationShadeProgress(0f) },
          onDismissNotification = { viewModel.dismissNotification(it) },
          onClearAll = { viewModel.clearAllNotifications() },
          onOpenNotification = {
            viewModel.setNotificationShadeProgress(0f)
            if (!state.weather.hasLocationPermission) {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
              )
            } else {
              viewModel.launchMapsFromWeather(context)
            }
          },
          onToggleFlashlight = { viewModel.toggleFlashlight(context) },
          onLaunchCamera = { viewModel.launchCameraFromLockCover(context) },
        )

        // Layer 5: Top-Edge Gesture Capture Strip (under Android's real top status bar)
        LuminaStatusBar(
          onShadeDragStart = { viewModel.refreshDeviceControls(context) },
          onControlShadeDrag = { viewModel.setControlShadeProgress(it) },
          onNotificationShadeDrag = { viewModel.setNotificationShadeProgress(it) },
          onControlShadeRelease = { progress ->
            viewModel.setControlShadeProgress(if (progress > 0.22f) 1f else 0f)
          },
          onNotificationShadeRelease = { progress ->
            viewModel.setNotificationShadeProgress(if (progress > 0.22f) 1f else 0f)
          },
          modifier = Modifier.align(Alignment.TopCenter),
        )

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
