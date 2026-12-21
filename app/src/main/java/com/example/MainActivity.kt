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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.animation.core.spring
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import com.example.ui.glass.recordBackdrop
import com.example.ui.theme.LuminaMotion
import androidx.compose.animation.core.animateFloatAsState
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
import com.example.media.MediaMonitor
import com.example.service.AosShadeService
import com.example.state.LuminaViewModel
import com.example.ui.components.LuminaStatusBar
import com.example.model.InstalledApp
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
import kotlin.math.max

class MainActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Status bar is drawn over the wallpaper; the navigation bar is left to the system (default
    // style: transparent for gesture navigation, system scrim for 3-button navigation).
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

    setContent {
      val luminaViewModel: LuminaViewModel = viewModel()
      LuminaOsRoot(viewModel = luminaViewModel)
    }
  }
}

@Composable
fun LuminaOsRoot(
  viewModel: LuminaViewModel,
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
        Lifecycle.Event.ON_RESUME -> {
          viewModel.reloadSharedSettings(context)
          viewModel.refreshDeviceControls(context)
          viewModel.onReturnedHome()
        }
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

  val pageWidthPx = rootSize.width.toFloat().coerceAtLeast(1f)

  val hubPageIndex = if (hasPageOne) 2 else 1
  // 0 on the home pages, 1 once the App Library is fully in view; follows the finger while swiping.
  // Read only inside draw/layer lambdas so scrolling never recomposes the whole root.
  val hubProgress: () -> Float = {
    (pagerState.currentPage + pagerState.currentPageOffsetFraction - (hubPageIndex - 1))
      .coerceIn(0f, 1f)
  }

  val backdropInfo =
    remember(
      state.wallpaperPreset,
      state.customWallpaperBitmap,
      state.isMidnightMode,
      rootSize,
    ) {
      LuminaBackdropInfo(
        preset = state.wallpaperPreset,
        customWallpaperBitmap = state.customWallpaperBitmap,
        isMidnight = state.isMidnightMode,
        rootSize = rootSize,
      )
    }
  val parallaxProvider: () -> Float = {
    (pagerState.currentPage + pagerState.currentPageOffsetFraction) * pageWidthPx
  }

  val shadeProgress = state.controlShadeProgress
  val hasForegroundOverlay =
    state.openFolderId != null ||
      state.openHubCategory != null ||
      state.contextMenuApp != null ||
      state.spotlightOpen ||
      state.isAppSwitcherOpen ||
      state.widgetDrawerOpen ||
      shadeProgress > 0.02f

  val overlayBlurDp =
    when {
      shadeProgress > 0.02f -> (28f * shadeProgress).dp
      state.openFolderId != null ||
        state.openHubCategory != null ||
        state.contextMenuApp != null ||
        state.spotlightOpen ||
        state.isAppSwitcherOpen -> 26.dp
      else -> 0.dp
    }

  val animatedOverlayBlurDp by animateDpAsState(
    targetValue = overlayBlurDp,
    animationSpec = LuminaMotion.fluid(),
    label = "overlayBlur",
  )
  // The wallpaper additionally blurs gradually as you swipe into the App Library.
  val wallpaperBlur =
    Modifier.graphicsLayer {
      val radiusDp = max(animatedOverlayBlurDp.value, 30f * hubProgress())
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
        state.isAppSwitcherOpen -> 0.90f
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

  // Live recordings of the scene so glass can show what is really behind it.
  val wallpaperLayer = rememberGraphicsLayer()
  val sceneLayer = rememberGraphicsLayer()
  val overlayProgressState = rememberUpdatedState(
    if (hasForegroundOverlay) 1f else 0f,
  )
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

  BackHandler(enabled = hasForegroundOverlay || state.isEditMode) {
    when {
      state.controlShadeProgress > 0f -> viewModel.setControlShadeProgress(0f)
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

  // Turning the system-wide Control Center on/off is an Accessibility setting.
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
        // Everything below the overlays is recorded so overlay glass can show what is behind it.
        Box(modifier = Modifier.fillMaxSize().recordBackdrop(sceneLayer)) {
        CompositionLocalProvider(LocalLuminaBackdrop provides homeBackdrop) {
        // Layer 0: Full-screen Wallpaper with parallax; blurs gradually into the App Library
        MeshWallpaperLayer(
          backdrop = backdropInfo,
          blurRadius = 0.dp,
          parallaxProvider = parallaxProvider,
          modifier = Modifier.recordBackdrop(wallpaperLayer).then(wallpaperBlur),
        )

        // Layer 1: Multi-Page Home Grid, Widgets, App Library & Dock
        LuminaHomeWorkspace(
          state = state,
          pagerState = pagerState,
          hasPageOne = hasPageOne,
          widgetHostManager = widgetHostManager,
          onLaunchApp = launchWithAnim,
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
          onMoveGridItem = { page, from, to -> viewModel.moveGridItem(page, from, to) },
          onPersistPageOrder = { page -> viewModel.persistPageOrder(context, page) },
          onMoveWidget = { ids, from, to -> viewModel.moveWidget(ids, from, to) },
          onPersistWidgetOrder = { viewModel.persistWidgetOrder(context) },
          onMoveHubApp = { cat, ids, from, to -> viewModel.moveHubApp(cat, ids, from, to) },
          onPersistHubOrder = { cat -> viewModel.persistHubOrder(context, cat) },
          onToggleWidget = { widget -> viewModel.toggleWidgetVisibility(widget) },
          onRemoveAndroidWidget = { wid -> viewModel.removeAndroidWidget(widgetHostManager, wid) },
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

        // Layer 2: Expanded Folder, Hub Category, Long-Press Context Menu & Customize Home Sheet
        FolderExpandedOverlay(
          folder = openFolderData,
          onDismiss = { viewModel.openFolder(null) },
          onRename = { id, title -> viewModel.renameFolder(id, title) },
          onLaunchApp = launchWithAnim,
          onRecordBounds = { key, rect -> viewModel.updateIconBounds(key, rect) },
        )

        HubCategoryExpandedOverlay(
          category = state.openHubCategory,
          installedApps = state.installedApps,
          savedOrder = state.openHubCategory?.let { state.hubAppOrder[it.name] }.orEmpty(),
          onMoveApp = { cat, ids, from, to -> viewModel.moveHubApp(cat, ids, from, to) },
          onPersistOrder = { cat -> viewModel.persistHubOrder(context, cat) },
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
          onDismiss = { viewModel.dismissAppContextMenu() },
          onOpenApp = launchWithAnim,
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
          onLaunchApp = launchWithAnim,
          onLaunchCalculator = { viewModel.launchCalculatorFromControlCenter(context) },
        )

        // Layer 4: in-launcher Control Center. This is the fallback used while the aOS
        // accessibility service is off; when it is on, the system-wide Control Center
        // (AosShadeService) handles the top-right pull-down over every app, including this one.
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
          onRequestMediaAccess = onRequestMediaAccessAction,
        )

        // Layer 5: top-right pull-down zone (only while the system-wide one is not enabled)
        if (!state.edgeOverlayEnabled) {
          LuminaStatusBar(
            onShadeDragStart = {
              viewModel.refreshDeviceControls(context)
              viewModel.setShadeDragging(true)
            },
            onControlShadeDrag = { viewModel.setControlShadeProgress(it) },
            onControlShadeRelease = { progress ->
              viewModel.setShadeDragging(false)
              viewModel.setControlShadeProgress(if (progress > 0.22f) 1f else 0f)
            },
            modifier = Modifier.align(Alignment.TopEnd),
          )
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
