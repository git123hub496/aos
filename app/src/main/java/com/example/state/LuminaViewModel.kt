package com.example.state

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.view.KeyEvent
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.media.AudioManager
import com.example.data.SystemDeviceRepository
import com.example.media.MediaMonitor
import com.example.media.NotificationMonitor
import com.example.media.NowPlaying
import com.example.model.AddedAndroidWidget
import com.example.model.AosGlassPiece
import com.example.model.AosNotification
import com.example.model.AosNotificationAction
import com.example.model.AppCategory
import com.example.model.BluetoothStatusInfo
import com.example.model.CalendarAgendaSnapshot
import com.example.model.CalendarEvent
import com.example.model.CustomWallpaperEntry
import com.example.model.HardwareButtonEdge
import com.example.model.HardwareButtonKind
import com.example.model.HardwareButtonProfile
import com.example.model.HardwareOverlayMode
import com.example.model.HomeGridItem
import com.example.model.IconSizePreset
import com.example.model.IconStyleMode
import com.example.model.IconTintOption
import com.example.model.InstalledApp
import com.example.model.WeatherTelemetry
import com.example.model.WidgetProviderPreview
import com.example.model.WidgetSpan
import com.example.model.WidgetType
import com.example.model.WifiStatusInfo
import com.example.service.AosShadeService
import com.example.ui.glass.WallpaperPreset
import com.example.ui.icons.IconThemeEngine
import com.example.widgets.LauncherWidgetHostManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LuminaUiState(
  val isMidnightMode: Boolean = false,
  val wallpaperPreset: WallpaperPreset = WallpaperPreset.SPATIAL_GLASS,
  val customWallpaperBitmap: ImageBitmap? = null,
  val customWallpaperGallery: List<CustomWallpaperEntry> = emptyList(),
  val activeCustomWallpaperId: String? = null,
  val wallpaperBlurDp: Float = 0f,
  val wallpaperDimAmount: Float = 0f,
  val wallpaperParallaxEnabled: Boolean = true,
  val glassBlurRadiusDp: Float = 28f,
  val isPlainSurfaceMode: Boolean = false,
  val iconStyle: IconStyleMode = IconStyleMode.DEFAULT,
  val iconTint: IconTintOption = IconTintOption.ORIGINAL,
  val iconSize: IconSizePreset = IconSizePreset.STANDARD,
  val showHomeLabels: Boolean = true,
  val styledIcons: Map<String, ImageBitmap> = emptyMap(),
  val brightness: Float = 0.85f,
  val volume: Float = 0.65f,
  val airplaneMode: Boolean = false,
  val cellularEnabled: Boolean = true,
  val wifiEnabled: Boolean = true,
  val bluetoothEnabled: Boolean = false,
  val wifiInfo: WifiStatusInfo = WifiStatusInfo(),
  val bluetoothInfo: BluetoothStatusInfo = BluetoothStatusInfo(),
  val flashlightOn: Boolean = false,
  val screenRecording: Boolean = false,
  val hotspotEnabled: Boolean = false,
  val doNotDisturbEnabled: Boolean = false,
  val castActive: Boolean = false,
  val drivingModeActive: Boolean = false,
  val batterySaverEnabled: Boolean = false,
  val isDefaultHomeApp: Boolean = false,
  val canWriteSystemSettings: Boolean = false,
  val edgeOverlayEnabled: Boolean = false,
  val currentTimeText: String = "9:41",
  val currentDateLabel: String = "SUNDAY",
  val currentDayNumber: String = "20",
  val batteryPercent: Int = 100,
  val isBatteryCharging: Boolean = false,
  // Real device apps, widgets & weather/location
  val installedApps: List<InstalledApp> = emptyList(),
  val weather: WeatherTelemetry = WeatherTelemetry(),
  val locationPermissionRequested: Boolean = false,
  val addedAndroidWidgets: List<AddedAndroidWidget> = emptyList(),
  val widgetPreviews: List<WidgetProviderPreview> = emptyList(),
  val widgetsLoading: Boolean = false,
  // Real device media & timer controls in Control Center
  val isMusicPlaying: Boolean = false,
  val nowPlaying: NowPlaying? = null,
  val mediaAccessGranted: Boolean = false,
  val timerActive: Boolean = false,
  val timerPaused: Boolean = false,
  val timerTotalSeconds: Int = 300,
  val timerRemainingSeconds: Int = 300,
  // Home pages & widgets
  val page0Items: List<HomeGridItem> = emptyList(),
  val page1Items: List<HomeGridItem> = emptyList(),
  val dockApps: List<InstalledApp> = emptyList(),
  val visibleWidgets: Set<WidgetType> = setOf(WidgetType.WEATHER, WidgetType.CALENDAR),
  val isEditMode: Boolean = false,
  val selectedReorderItemId: String? = null,
  val editMenuOpen: Boolean = false,
  val widgetDrawerOpen: Boolean = false,
  val iconStyleSheetOpen: Boolean = false,
  val wallpaperStudioOpen: Boolean = false,
  val launcherSettingsOpen: Boolean = false,
  /** Saved order of home widgets: "w_WEATHER", "w_CALENDAR", "a_<appWidgetId>". */
  val widgetOrder: List<String> = emptyList(),
  /** Saved 2D grid spans ("w_WEATHER" -> WidgetSpan(cols, rows), "a_4" -> WidgetSpan(cols, rows)). */
  val widgetSizes: Map<String, WidgetSpan> = emptyMap(),
  /** Saved order of apps inside each App Library category (category name -> app ids). */
  val hubAppOrder: Map<String, List<String>> = emptyMap(),
  /** Id of the app currently being launched (drives the home-screen zoom-out animation). */
  val launchingAppId: String? = null,
  // Overlays & navigation
  val controlShadeProgress: Float = 0f,
  val notificationShadeProgress: Float = 0f,
  val shadeDragging: Boolean = false,
  /** Horizontal normalized touch origin (0f..1f) for anchoring the shade on foldables/tablets. */
  val shadeAnchorXFraction: Float = 0.5f,
  // Hardware Volume & Power Bezel-Push Overlay
  val hardwareOverlayMode: HardwareOverlayMode = HardwareOverlayMode.NONE,
  val hardwareButtonPressed: HardwareButtonKind = HardwareButtonKind.NONE,
  val hardwareOverlayExpanded: Boolean = false,
  val hardwareButtonProfile: HardwareButtonProfile = HardwareButtonProfile.POWER_ABOVE_VOLUME,
  val volumeButtonEdge: HardwareButtonEdge = HardwareButtonEdge.RIGHT,
  val powerButtonEdge: HardwareButtonEdge = HardwareButtonEdge.RIGHT,
  val volumeButtonYFraction: Float = 0.46f,
  val powerButtonYFraction: Float = 0.27f,
  val ringVolume: Float = 0.70f,
  val notificationVolume: Float = 0.65f,
  val alarmVolume: Float = 0.75f,
  val callVolume: Float = 0.70f,
  // Custom No-Tint Glass Back Gesture Indicator (only active when Gesture Navigation bar is on)
  val customBackGestureEnabled: Boolean = true,
  val isGestureNavActive: Boolean = true,
  val backGestureActive: Boolean = false,
  val backGestureIsLeftEdge: Boolean = true,
  val backGestureYFraction: Float = 0.55f,
  val backGestureProgress: Float = 0f,
  // Experimental aOS Pieces: floating liquid glass overlays on buttons outside aOS (off by default)
  val aosPiecesEnabled: Boolean = false,
  val aosPieces: List<AosGlassPiece> = emptyList(),
  val notifications: List<AosNotification> = emptyList(),
  val activeHeadsUp: AosNotification? = null,
  val spotlightOpen: Boolean = false,
  val spotlightQuery: String = "",
  val openFolderId: String? = null,
  val openHubCategory: AppCategory? = null,
  val contextMenuApp: InstalledApp? = null,
  val contextMenuPageIndex: Int = 0,
  val contextMenuItemId: String? = null,
  val contextMenuOriginRect: Rect = Rect.Zero,
  val iconBoundsMap: Map<String, Rect> = emptyMap(),
  // Real device calendar events
  val calendarSnapshot: CalendarAgendaSnapshot = CalendarAgendaSnapshot(),
  val calendarEvents: List<CalendarEvent> = emptyList(),
) {
  val effectiveCustomBackEnabled: Boolean
    get() = customBackGestureEnabled && isGestureNavActive
}

class LuminaViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(LuminaUiState())
  val uiState: StateFlow<LuminaUiState> = _uiState.asStateFlow()

  private var mediaJob: Job? = null
  private var iconStyleJob: Job? = null
  private var hardwareAutoHideJob: Job? = null
  private var hardwarePressReleaseJob: Job? = null
  private var hardwareHoldJob: Job? = null
  private var hardwareHoldIsUp: Boolean? = null

  init {
    refreshClock()
    startTickerLoop()
  }

  /** Starts (or re-checks) the media & notification monitors. Safe to call on every resume. */
  fun startMediaMonitor(context: Context) {
    MediaMonitor.start(context)
    NotificationMonitor.refreshFromServiceIfConnected()
    if (mediaJob?.isActive == true) return
    mediaJob =
      viewModelScope.launch {
        launch {
          MediaMonitor.nowPlaying.collect { np ->
            _uiState.update { it.copy(nowPlaying = np) }
          }
        }
        launch {
          MediaMonitor.hasAccess.collect { granted ->
            _uiState.update { it.copy(mediaAccessGranted = granted) }
          }
        }
        launch {
          NotificationMonitor.notifications.collect { list ->
            _uiState.update { it.copy(notifications = list) }
          }
        }
        launch {
          NotificationMonitor.activeHeadsUp.collect { headsUp ->
            _uiState.update { it.copy(activeHeadsUp = headsUp) }
          }
        }
      }
  }

  private fun refreshClock() {
    val now = Date()
    val timeFmt = SimpleDateFormat("h:mm", Locale.getDefault())
    val dayNameFmt = SimpleDateFormat("EEEE", Locale.getDefault())
    val dayNumFmt = SimpleDateFormat("d", Locale.getDefault())
    _uiState.update {
      it.copy(
        currentTimeText = timeFmt.format(now),
        currentDateLabel = dayNameFmt.format(now).uppercase(Locale.getDefault()),
        currentDayNumber = dayNumFmt.format(now),
      )
    }
  }

  private fun startTickerLoop() {
    viewModelScope.launch {
      var tickCount = 0
      while (true) {
        delay(1000L)
        tickCount++
        if (tickCount % 15 == 0) {
          refreshClock()
        }
        _uiState.update { state ->
          if (!state.timerActive || state.timerPaused) return@update state
          val nextRem = if (state.timerRemainingSeconds > 1) state.timerRemainingSeconds - 1 else 0
          state.copy(
            timerRemainingSeconds = nextRem,
            timerActive = nextRem > 0,
            timerPaused = false,
          )
        }
      }
    }
  }

  fun initializeDeviceData(context: Context, widgetHostManager: LauncherWidgetHostManager) {
    loadSavedAppearance(context)
    refreshDeviceControls(context)
    loadInstalledApps(context)
    refreshLocationAndWeather(context)
    refreshCalendarEvents(context)
    loadSavedAndAvailableWidgets(context, widgetHostManager)
  }

  private fun loadSavedAppearance(context: Context) {
    val savedPresetName = SystemDeviceRepository.readSavedWallpaperPreset(context)
    val savedPreset =
      savedPresetName?.let { name ->
        WallpaperPreset.entries.firstOrNull { it.name == name }
      } ?: WallpaperPreset.SPATIAL_GLASS
    val savedMidnight = SystemDeviceRepository.readSavedMidnightMode(context)
    val savedIconStyle = SystemDeviceRepository.readIconStyle(context)
    val savedIconTint = SystemDeviceRepository.readIconTint(context)
    val savedIconSize = SystemDeviceRepository.readIconSize(context)
    val savedGlassBlur = SystemDeviceRepository.readGlassBlurDp(context)
    val savedPlainSurface = SystemDeviceRepository.readPlainSurfaceMode(context)
    val savedWallpaperBlur = SystemDeviceRepository.readWallpaperBlurDp(context)
    val savedWallpaperDim = SystemDeviceRepository.readWallpaperDimAmount(context)
    val savedParallax = SystemDeviceRepository.readWallpaperParallax(context)
    val savedShowLabels = SystemDeviceRepository.readShowHomeLabels(context)
    val savedVisibleWidgets = SystemDeviceRepository.readVisibleWidgets(context)
    val savedActiveWallpaperId = SystemDeviceRepository.readActiveCustomWallpaperId(context)
    val savedWidgetSizes = SystemDeviceRepository.readWidgetSizes(context)
    val savedHwProfile = SystemDeviceRepository.readHardwareButtonProfile(context)
    val savedVolEdge = SystemDeviceRepository.readVolumeButtonEdge(context)
    val savedPowEdge = SystemDeviceRepository.readPowerButtonEdge(context)
    val savedVolY = SystemDeviceRepository.readVolumeButtonYFraction(context)
    val savedPowY = SystemDeviceRepository.readPowerButtonYFraction(context)
    val savedCustomBack = SystemDeviceRepository.readCustomBackGestureEnabled(context)
    val savedAosPieces = SystemDeviceRepository.readAosPiecesEnabled(context)
    val gestureNav = SystemDeviceRepository.isGestureNavigationActive(context)

    viewModelScope.launch {
      val customBmp = SystemDeviceRepository.loadSavedCustomWallpaper(context)
      val gallery = SystemDeviceRepository.loadCustomWallpaperGallery(context)
      val effectivePreset =
        if (savedPreset == WallpaperPreset.CUSTOM_PHOTO && customBmp == null) {
          WallpaperPreset.SPATIAL_GLASS
        } else {
          savedPreset
        }
      _uiState.update { state ->
        val updated =
          state.copy(
            wallpaperPreset = effectivePreset,
            customWallpaperBitmap = customBmp,
            customWallpaperGallery = gallery,
            activeCustomWallpaperId = savedActiveWallpaperId,
            isMidnightMode = savedMidnight,
            iconStyle = savedIconStyle,
            iconTint = savedIconTint,
            iconSize = savedIconSize,
            glassBlurRadiusDp = savedGlassBlur,
            isPlainSurfaceMode = savedPlainSurface,
            wallpaperBlurDp = savedWallpaperBlur,
            wallpaperDimAmount = savedWallpaperDim,
            wallpaperParallaxEnabled = savedParallax,
            showHomeLabels = savedShowLabels,
            visibleWidgets = savedVisibleWidgets,
            edgeOverlayEnabled = AosShadeService.isEnabled(context),
            widgetOrder = SystemDeviceRepository.readOrder(context, "widgets"),
            widgetSizes = savedWidgetSizes,
            hardwareButtonProfile = savedHwProfile,
            volumeButtonEdge = savedVolEdge,
            powerButtonEdge = savedPowEdge,
            volumeButtonYFraction = savedVolY,
            powerButtonYFraction = savedPowY,
            customBackGestureEnabled = savedCustomBack,
            isGestureNavActive = gestureNav,
            aosPiecesEnabled = savedAosPieces,
            aosPieces = if (savedAosPieces) state.aosPieces else emptyList(),
          )
        rebuildHomePages(context, updated)
      }
      recomputeStyledIcons()
      if (!SystemDeviceRepository.isDeviceWallpaperSynced(context)) {
        syncWallpaperToDevice(
          context,
          effectivePreset,
          customBmp,
          savedWallpaperBlur,
          savedWallpaperDim,
        )
      }
    }
  }

  /** Minimal init used by the system-wide Control Center window (no app list, no weather). */
  fun initializeShadeData(context: Context) {
    reloadSharedSettings(context)
    refreshDeviceControls(context)
  }

  /** Re-reads settings that another process-local instance (the Control Center / Hardware overlay) may have changed. */
  fun reloadSharedSettings(context: Context) {
    val midnight = SystemDeviceRepository.readSavedMidnightMode(context)
    val blurDp = SystemDeviceRepository.readGlassBlurDp(context)
    val plain = SystemDeviceRepository.readPlainSurfaceMode(context)
    val hwProfile = SystemDeviceRepository.readHardwareButtonProfile(context)
    val volEdge = SystemDeviceRepository.readVolumeButtonEdge(context)
    val powEdge = SystemDeviceRepository.readPowerButtonEdge(context)
    val volY = SystemDeviceRepository.readVolumeButtonYFraction(context)
    val powY = SystemDeviceRepository.readPowerButtonYFraction(context)
    val customBack = SystemDeviceRepository.readCustomBackGestureEnabled(context)
    val aosPieces = SystemDeviceRepository.readAosPiecesEnabled(context)
    val gestureNav = SystemDeviceRepository.isGestureNavigationActive(context)
    _uiState.update {
      it.copy(
        isMidnightMode = midnight,
        glassBlurRadiusDp = blurDp,
        isPlainSurfaceMode = plain,
        hardwareButtonProfile = hwProfile,
        volumeButtonEdge = volEdge,
        powerButtonEdge = powEdge,
        volumeButtonYFraction = volY,
        powerButtonYFraction = powY,
        customBackGestureEnabled = customBack,
        isGestureNavActive = gestureNav,
        backGestureActive = if (customBack && gestureNav) it.backGestureActive else false,
        backGestureProgress = if (customBack && gestureNav) it.backGestureProgress else 0f,
        aosPiecesEnabled = aosPieces,
        aosPieces = if (aosPieces) it.aosPieces else emptyList(),
      )
    }
  }

  fun refreshNavigationMode(context: Context) {
    val gestureNav = SystemDeviceRepository.isGestureNavigationActive(context)
    _uiState.update {
      if (it.isGestureNavActive == gestureNav) it
      else it.copy(
        isGestureNavActive = gestureNav,
        backGestureActive = if (gestureNav && it.customBackGestureEnabled) it.backGestureActive else false,
        backGestureProgress = if (gestureNav && it.customBackGestureEnabled) it.backGestureProgress else 0f,
      )
    }
  }

  private fun syncWallpaperToDevice(
    context: Context,
    preset: WallpaperPreset,
    custom: ImageBitmap?,
    blurDp: Float = _uiState.value.wallpaperBlurDp,
    dimAmount: Float = _uiState.value.wallpaperDimAmount,
  ) {
    val appCtx = context.applicationContext
    viewModelScope.launch {
      val ok = SystemDeviceRepository.applyWallpaperToDevice(appCtx, preset, custom, blurDp, dimAmount)
      if (ok) SystemDeviceRepository.markDeviceWallpaperSynced(appCtx)
    }
  }

  fun applyCurrentWallpaperToSystem(context: Context) {
    val st = _uiState.value
    syncWallpaperToDevice(context, st.wallpaperPreset, st.customWallpaperBitmap, st.wallpaperBlurDp, st.wallpaperDimAmount)
  }

  fun refreshDeviceControls(context: Context) {
    refreshClock()
    val volume = SystemDeviceRepository.getMediaVolumeNormalized(context)
    val ringVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_RING)
    val notifVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_NOTIFICATION)
    val alarmVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_ALARM)
    val callVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_VOICE_CALL)
    val brightness = SystemDeviceRepository.getSystemBrightnessNormalized(context)
    val wifiInfo = SystemDeviceRepository.getWifiStatusInfo(context)
    val bluetoothInfo = SystemDeviceRepository.getBluetoothStatusInfo(context)
    val wifi = wifiInfo.enabled
    val cellular = SystemDeviceRepository.isCellularActive(context)
    val bt = bluetoothInfo.enabled
    val airplane = SystemDeviceRepository.isAirplaneModeEnabled(context)
    val hotspot = SystemDeviceRepository.isHotspotEnabled(context)
    val dnd = SystemDeviceRepository.isDoNotDisturbEnabled(context)
    val cast = SystemDeviceRepository.isCastActive(context)
    val driving = SystemDeviceRepository.isDrivingModeActive(context)
    val batterySaver = SystemDeviceRepository.isBatterySaverEnabled(context)
    val battery = SystemDeviceRepository.getBatteryPercent(context)
    val charging = SystemDeviceRepository.isBatteryCharging(context)
    val musicActive = SystemDeviceRepository.isMusicActive(context)
    val isHome = SystemDeviceRepository.isDefaultHomeApp(context)
    val canWrite = SystemDeviceRepository.canWriteSystemSettings(context)
    val shadeServiceOn = AosShadeService.isEnabled(context)
    val gestureNav = SystemDeviceRepository.isGestureNavigationActive(context)

    startMediaMonitor(context)
    _uiState.update {
      it.copy(
        volume = volume,
        ringVolume = ringVol,
        notificationVolume = notifVol,
        alarmVolume = alarmVol,
        callVolume = callVol,
        brightness = brightness,
        wifiEnabled = wifi,
        bluetoothEnabled = bt,
        wifiInfo = wifiInfo,
        bluetoothInfo = bluetoothInfo,
        cellularEnabled = cellular,
        airplaneMode = airplane,
        hotspotEnabled = hotspot,
        doNotDisturbEnabled = dnd,
        castActive = cast,
        drivingModeActive = driving,
        batterySaverEnabled = batterySaver,
        batteryPercent = battery,
        isBatteryCharging = charging,
        isMusicPlaying = musicActive,
        isDefaultHomeApp = isHome,
        canWriteSystemSettings = canWrite,
        edgeOverlayEnabled = shadeServiceOn,
        isGestureNavActive = gestureNav,
      )
    }
  }

  fun loadInstalledApps(context: Context) {
    viewModelScope.launch {
      val apps = SystemDeviceRepository.loadInstalledApps(context)
      _uiState.update { state ->
        if (apps.isEmpty()) return@update state
        val hubOrder =
          AppCategory.entries.associate { c ->
            c.name to SystemDeviceRepository.readOrder(context, "hub_${c.name}")
          }
        val withApps = state.copy(installedApps = apps, hubAppOrder = hubOrder)
        rebuildHomePages(context, withApps)
      }
      recomputeStyledIcons()
    }
  }

  private fun rebuildHomePages(context: Context, state: LuminaUiState): LuminaUiState {
    val apps = state.installedApps
    val hasSavedLayout = SystemDeviceRepository.hasSavedOrder(context, "page0")
    if (apps.isEmpty()) {
      if (hasSavedLayout || (state.visibleWidgets.isEmpty() && state.addedAndroidWidgets.isEmpty())) {
        return state
      }
      val widgetsOnly =
        buildList<HomeGridItem> {
          WidgetType.entries.forEach { wt ->
            if (state.visibleWidgets.contains(wt)) add(HomeGridItem.BuiltInWidgetItem(wt))
          }
          state.addedAndroidWidgets.filter { it.pageIndex == 0 }.forEach {
            add(HomeGridItem.AndroidWidgetItem(it))
          }
        }
      return state.copy(page0Items = widgetsOnly)
    }

    val essentialPool = apps.filter { it.isEssential }.ifEmpty { apps.take(20) }
    val appById = apps.associateBy { it.id }
    val savedDockIds =
      if (SystemDeviceRepository.hasSavedOrder(context, "dock")) {
        SystemDeviceRepository.readOrder(context, "dock")
      } else {
        emptyList()
      }
    val dock =
      if (savedDockIds.isNotEmpty()) {
        savedDockIds.mapNotNull { appById[it] }.ifEmpty { essentialPool.take(4) }
      } else {
        essentialPool.take(4).also { initialDock ->
          SystemDeviceRepository.saveOrder(context, "dock", initialDock.map { it.id })
        }
      }

    val p0Widgets =
      buildList<HomeGridItem> {
        WidgetType.entries.forEach { wt ->
          if (state.visibleWidgets.contains(wt)) add(HomeGridItem.BuiltInWidgetItem(wt))
        }
        state.addedAndroidWidgets.filter { it.pageIndex == 0 }.forEach {
          add(HomeGridItem.AndroidWidgetItem(it))
        }
      }
    val p1Widgets =
      state.addedAndroidWidgets
        .filter { it.pageIndex == 1 }
        .map { HomeGridItem.AndroidWidgetItem(it) }

    val savedFolders = SystemDeviceRepository.loadSavedFolders(context, apps)
    val activeFolders0 =
      state.page0Items.filterIsInstance<HomeGridItem.FolderItem>().ifEmpty {
        savedFolders.map { HomeGridItem.FolderItem(it) }
      }
    val activeFolders1 = state.page1Items.filterIsInstance<HomeGridItem.FolderItem>()

    if (!hasSavedLayout) {
      val dockIds = dock.map { it.id }.toSet()
      val remainingEssential = essentialPool.filterNot { it.id in dockIds }
      val p0Apps = remainingEssential.take(16).map { HomeGridItem.AppItem(it) }
      val p1Apps = remainingEssential.drop(16).take(16).map { HomeGridItem.AppItem(it) }
      val combined0 = (p0Widgets + p0Apps + activeFolders0).distinctBy { it.id }
      val combined1 = (p1Widgets + p1Apps + activeFolders1).distinctBy { it.id }
      SystemDeviceRepository.saveOrder(context, "page0", combined0.map { it.id })
      SystemDeviceRepository.saveOrder(context, "page1", combined1.map { it.id })
      return state.copy(dockApps = dock, page0Items = combined0, page1Items = combined1)
    }

    val allCatalog = mutableMapOf<String, HomeGridItem>()
    apps.forEach { app -> allCatalog["app_${app.id}"] = HomeGridItem.AppItem(app) }
    p0Widgets.forEach { allCatalog[it.id] = it }
    p1Widgets.forEach { allCatalog[it.id] = it }
    activeFolders0.forEach { allCatalog[it.id] = it }
    activeFolders1.forEach { allCatalog[it.id] = it }

    val saved0Ids = SystemDeviceRepository.readOrder(context, "page0")
    val saved1Ids = SystemDeviceRepository.readOrder(context, "page1")
    val placedIds = (saved0Ids + saved1Ids).toSet()

    val resolved0 = saved0Ids.mapNotNull { allCatalog[it] }.toMutableList()
    val resolved1 = saved1Ids.mapNotNull { allCatalog[it] }.toMutableList()

    // Ensure any newly enabled/bound widgets not yet placed in saved0/saved1 show up.
    p0Widgets.forEach { w ->
      if (w.id !in placedIds && resolved0.none { it.id == w.id }) {
        resolved0.add(0, w)
      }
    }
    p1Widgets.forEach { w ->
      if (w.id !in placedIds && resolved1.none { it.id == w.id }) {
        resolved1.add(0, w)
      }
    }

    return state.copy(
      dockApps = dock,
      page0Items = resolved0.distinctBy { it.id },
      page1Items = resolved1.distinctBy { it.id },
    )
  }

  private fun applySavedOrder(items: List<HomeGridItem>, saved: List<String>): List<HomeGridItem> {
    if (saved.isEmpty()) return items
    val rank = saved.withIndex().associate { it.value to it.index }
    return items.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
  }

  fun loadSavedAndAvailableWidgets(widgetHostManager: LauncherWidgetHostManager) {
    val saved = widgetHostManager.loadSavedWidgets()
    _uiState.update { it.copy(addedAndroidWidgets = saved, widgetsLoading = true) }
    viewModelScope.launch {
      val previews = widgetHostManager.loadInstalledWidgetPreviews()
      _uiState.update { it.copy(widgetPreviews = previews, widgetsLoading = false) }
    }
  }

  fun loadSavedAndAvailableWidgets(context: Context, widgetHostManager: LauncherWidgetHostManager) {
    val saved = widgetHostManager.loadSavedWidgets()
    _uiState.update { state ->
      rebuildHomePages(context, state.copy(addedAndroidWidgets = saved, widgetsLoading = true))
    }
    viewModelScope.launch {
      val previews = widgetHostManager.loadInstalledWidgetPreviews()
      _uiState.update { it.copy(widgetPreviews = previews, widgetsLoading = false) }
    }
  }

  fun addBoundAndroidWidget(
    context: Context,
    widgetHostManager: LauncherWidgetHostManager,
    info: AppWidgetProviderInfo,
    appWidgetId: Int,
    pageIndex: Int = 0,
  ) {
    val cols =
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && info.targetCellWidth > 0) {
        info.targetCellWidth.coerceIn(2, 4)
      } else {
        2
      }
    val rows =
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && info.targetCellHeight > 0) {
        info.targetCellHeight.coerceIn(1, 2)
      } else {
        2
      }
    val newWidget =
      AddedAndroidWidget(
        appWidgetId = appWidgetId,
        providerPackage = info.provider.packageName,
        providerClass = info.provider.className,
        label = info.provider.shortClassName,
        spanCols = cols,
        spanRows = rows,
        pageIndex = pageIndex,
      )
    _uiState.update { state ->
      val updated = state.addedAndroidWidgets.filterNot { it.appWidgetId == appWidgetId } + newWidget
      widgetHostManager.saveAddedWidgets(updated)
      val nextState = state.copy(addedAndroidWidgets = updated, widgetDrawerOpen = false)
      val rebuilt = rebuildHomePages(context, nextState)
      if (pageIndex == 0) {
        val widgetItem = rebuilt.page0Items.firstOrNull { it.id == "a_$appWidgetId" }
        if (widgetItem != null) {
          rebuilt.copy(page0Items = listOf(widgetItem) + rebuilt.page0Items.filterNot { it.id == widgetItem.id })
        } else {
          rebuilt
        }
      } else {
        rebuilt
      }
    }
    persistPageOrder(context, pageIndex)
  }

  fun removeAndroidWidget(context: Context, widgetHostManager: LauncherWidgetHostManager, appWidgetId: Int) {
    widgetHostManager.deleteAppWidgetId(appWidgetId)
    _uiState.update { state ->
      val updated = state.addedAndroidWidgets.filterNot { it.appWidgetId == appWidgetId }
      widgetHostManager.saveAddedWidgets(updated)
      state.copy(
        addedAndroidWidgets = updated,
        page0Items = state.page0Items.filterNot { it.id == "a_$appWidgetId" },
        page1Items = state.page1Items.filterNot { it.id == "a_$appWidgetId" },
      )
    }
    persistPageOrder(context, 0)
    persistPageOrder(context, 1)
  }

  fun setWallpaperPreset(context: Context, preset: WallpaperPreset) {
    SystemDeviceRepository.savePrefs(context, wallpaperPreset = preset.name)
    _uiState.update { it.copy(wallpaperPreset = preset) }
    syncWallpaperToDevice(context, preset, _uiState.value.customWallpaperBitmap)
  }

  fun applyPickedWallpaper(context: Context, uri: Uri) {
    addPickedWallpapers(context, listOf(uri))
  }

  fun addPickedWallpapers(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      val added =
        uris.mapNotNull { uri ->
          SystemDeviceRepository.saveWallpaperEntryFromUri(context, uri)
        }
      val latest = added.lastOrNull() ?: return@launch
      val fullGallery = SystemDeviceRepository.loadCustomWallpaperGallery(context)
      SystemDeviceRepository.savePrefs(
        context,
        wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO.name,
        activeCustomWallpaperId = latest.id,
      )
      _uiState.update {
        it.copy(
          customWallpaperBitmap = latest.bitmap,
          customWallpaperGallery = fullGallery,
          activeCustomWallpaperId = latest.id,
          wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO,
        )
      }
      syncWallpaperToDevice(context, WallpaperPreset.CUSTOM_PHOTO, latest.bitmap)
    }
  }

  fun selectCustomWallpaperEntry(context: Context, entry: CustomWallpaperEntry) {
    viewModelScope.launch {
      val full = SystemDeviceRepository.loadWallpaperEntryFullBitmap(entry.filePath) ?: entry.bitmap
      SystemDeviceRepository.savePrefs(
        context,
        wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO.name,
        activeCustomWallpaperId = entry.id,
      )
      _uiState.update {
        it.copy(
          customWallpaperBitmap = full,
          activeCustomWallpaperId = entry.id,
          wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO,
        )
      }
      syncWallpaperToDevice(context, WallpaperPreset.CUSTOM_PHOTO, full)
    }
  }

  fun deleteCustomWallpaperEntry(context: Context, entry: CustomWallpaperEntry) {
    viewModelScope.launch {
      SystemDeviceRepository.deleteCustomWallpaperEntry(context, entry)
      val nextGallery = SystemDeviceRepository.loadCustomWallpaperGallery(context)
      _uiState.update { state ->
        val clearedActive = state.activeCustomWallpaperId == entry.id
        val nextPreset =
          if (clearedActive && state.wallpaperPreset == WallpaperPreset.CUSTOM_PHOTO) {
            WallpaperPreset.SPATIAL_GLASS
          } else {
            state.wallpaperPreset
          }
        if (clearedActive) {
          SystemDeviceRepository.savePrefs(context, wallpaperPreset = nextPreset.name)
        }
        state.copy(
          customWallpaperGallery = nextGallery,
          activeCustomWallpaperId = if (clearedActive) null else state.activeCustomWallpaperId,
          customWallpaperBitmap = if (clearedActive) null else state.customWallpaperBitmap,
          wallpaperPreset = nextPreset,
        )
      }
    }
  }

  fun setIconStyle(context: Context, style: IconStyleMode) {
    SystemDeviceRepository.savePrefs(context, iconStyle = style)
    _uiState.update { it.copy(iconStyle = style) }
    recomputeStyledIcons()
  }

  fun setIconTint(context: Context, tint: IconTintOption) {
    SystemDeviceRepository.savePrefs(context, iconTint = tint)
    _uiState.update { it.copy(iconTint = tint) }
    recomputeStyledIcons()
  }

  fun setIconSize(context: Context, preset: IconSizePreset) {
    SystemDeviceRepository.savePrefs(context, iconSize = preset)
    _uiState.update { it.copy(iconSize = preset) }
  }

  fun setShowHomeLabels(context: Context, show: Boolean) {
    SystemDeviceRepository.savePrefs(context, showHomeLabels = show)
    _uiState.update { it.copy(showHomeLabels = show) }
  }

  fun setGlassBlurRadiusDp(context: Context, radiusDp: Float) {
    val clamped = radiusDp.coerceIn(0f, 44f)
    SystemDeviceRepository.savePrefs(context, glassBlurDp = clamped)
    _uiState.update { it.copy(glassBlurRadiusDp = clamped) }
  }

  fun setPlainSurfaceMode(context: Context, isPlain: Boolean) {
    SystemDeviceRepository.savePrefs(context, plainSurfaceMode = isPlain)
    _uiState.update { it.copy(isPlainSurfaceMode = isPlain) }
  }

  fun setWallpaperBlurDp(context: Context, blurDp: Float) {
    val clamped = blurDp.coerceIn(0f, 40f)
    SystemDeviceRepository.savePrefs(context, wallpaperBlurDp = clamped)
    _uiState.update { it.copy(wallpaperBlurDp = clamped) }
  }

  fun setWallpaperDimAmount(context: Context, dim: Float) {
    val clamped = dim.coerceIn(0f, 0.70f)
    SystemDeviceRepository.savePrefs(context, wallpaperDimAmount = clamped)
    _uiState.update { it.copy(wallpaperDimAmount = clamped) }
  }

  fun setWallpaperParallaxEnabled(context: Context, enabled: Boolean) {
    SystemDeviceRepository.savePrefs(context, wallpaperParallax = enabled)
    _uiState.update { it.copy(wallpaperParallaxEnabled = enabled) }
  }

  private fun recomputeStyledIcons() {
    val snap = _uiState.value
    if (snap.iconStyle == IconStyleMode.DEFAULT && snap.iconTint == IconTintOption.ORIGINAL) {
      iconStyleJob?.cancel()
      _uiState.update { it.copy(styledIcons = emptyMap()) }
      return
    }
    iconStyleJob?.cancel()
    iconStyleJob =
      viewModelScope.launch {
        val transformed =
          withContext(Dispatchers.Default) {
            snap.installedApps.mapNotNull { app ->
              val bmp =
                IconThemeEngine.transformIcon(
                  source = app.icon,
                  mode = snap.iconStyle,
                  tintColor = snap.iconTint.color,
                )
              if (bmp != null) app.id to bmp else null
            }.toMap()
          }
        _uiState.update { it.copy(styledIcons = transformed) }
      }
  }

  fun toggleMidnightMode(context: Context) {
    _uiState.update { state ->
      val next = !state.isMidnightMode
      SystemDeviceRepository.savePrefs(context, isMidnight = next)
      state.copy(isMidnightMode = next)
    }
  }

  fun onLocationPermissionResult(context: Context, granted: Boolean) {
    _uiState.update {
      it.copy(
        locationPermissionRequested = true,
        weather = it.weather.copy(hasLocationPermission = granted),
      )
    }
    if (granted) {
      refreshLocationAndWeather(context)
    }
  }

  fun onCalendarPermissionResult(context: Context, granted: Boolean) {
    _uiState.update {
      it.copy(calendarSnapshot = it.calendarSnapshot.copy(hasPermission = granted))
    }
    refreshCalendarEvents(context)
  }

  fun refreshCalendarEvents(context: Context) {
    viewModelScope.launch {
      val snapshot = SystemDeviceRepository.loadUpcomingCalendarEvents(context)
      _uiState.update {
        it.copy(
          calendarSnapshot = snapshot,
          calendarEvents = snapshot.events,
        )
      }
    }
  }

  fun refreshLocationAndWeather(context: Context) {
    viewModelScope.launch {
      val hasPerm = SystemDeviceRepository.hasLocationPermission(context)
      _uiState.update {
        it.copy(
          weather = it.weather.copy(
            hasLocationPermission = hasPerm,
            isLoading = hasPerm,
          ),
        )
      }
      val telemetry = SystemDeviceRepository.fetchLocationAndWeather(context)
      _uiState.update { it.copy(weather = telemetry) }
    }
  }

  fun launchRealApp(
    context: Context,
    app: InstalledApp,
    sourceView: View? = null,
    sourceBounds: Rect? = null,
  ) {
    val launched = SystemDeviceRepository.launchApp(context, app, sourceView, sourceBounds)
    if (launched) {
      _uiState.update { state ->
        state.copy(
          launchingAppId = app.id,
          controlShadeProgress = 0f,
          notificationShadeProgress = 0f,
          spotlightOpen = false,
          openFolderId = null,
          openHubCategory = null,
          contextMenuApp = null,
          editMenuOpen = false,
          isEditMode = false,
        )
      }
    }
  }

  fun uninstallApp(context: Context, app: InstalledApp) {
    _uiState.update {
      it.copy(
        contextMenuApp = null,
        contextMenuItemId = null,
        isEditMode = false,
        editMenuOpen = false,
      )
    }
    SystemDeviceRepository.launchUninstall(context, app.packageName)
  }

  /** Called when the launcher comes back to the foreground. */
  fun onReturnedHome() {
    _uiState.update { if (it.launchingAppId == null) it else it.copy(launchingAppId = null) }
  }

  fun launchCalendarFromWidget(context: Context) {
    SystemDeviceRepository.openCalendarApp(context, _uiState.value.installedApps)
  }

  fun launchMapsFromWeather(context: Context) {
    val w = _uiState.value.weather
    SystemDeviceRepository.openMapsAtLocation(context, w.latitude, w.longitude, w.cityName)
  }

  fun launchClockFromWidget(context: Context) {
    val clockApp =
      _uiState.value.installedApps.firstOrNull {
        it.title.contains("clock", ignoreCase = true) ||
          it.packageName.contains("deskclock", ignoreCase = true)
      }
    if (clockApp != null) {
      launchRealApp(context, clockApp)
    } else {
      SystemDeviceRepository.launchSystemAction(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
    }
  }

  fun openBatterySettings(context: Context) {
    SystemDeviceRepository.launchSystemAction(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
  }

  fun launchCalculatorFromControlCenter(context: Context) {
    setControlShadeProgress(0f)
    val calc =
      _uiState.value.installedApps.firstOrNull {
        it.title.contains("calc", ignoreCase = true) ||
          it.packageName.contains("calculator", ignoreCase = true)
      }
    if (calc != null) {
      launchRealApp(context, calc)
    } else {
      SystemDeviceRepository.launchSystemAction(
        context,
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR),
      )
    }
  }

  fun launchTimerFromControlCenter(context: Context) {
    setControlShadeProgress(0f)
    startOrToggleTimer(300)
    SystemDeviceRepository.launchSystemAction(
      context,
      Intent(AlarmClock.ACTION_SHOW_TIMERS),
    )
  }

  fun setDeviceBrightness(context: Context, activity: Activity?, value: Float) {
    val clamped = value.coerceIn(0.10f, 1.0f)
    SystemDeviceRepository.setDeviceBrightnessNormalized(context, activity, clamped)
    _uiState.update { it.copy(brightness = clamped) }
  }

  fun setDeviceVolume(context: Context, value: Float) {
    val clamped = value.coerceIn(0f, 1f)
    SystemDeviceRepository.setMediaVolumeNormalized(context, clamped)
    _uiState.update { it.copy(volume = clamped) }
  }

  fun handleAirplaneControl(context: Context) {
    SystemDeviceRepository.openAirplaneModeSettings(context)
  }

  fun handleCellularControl(context: Context) {
    SystemDeviceRepository.openCellularPanelOrSettings(context)
  }

  fun handleWifiControl(context: Context) {
    SystemDeviceRepository.openWifiPanelOrSettings(context)
  }

  fun handleBluetoothControl(context: Context) {
    SystemDeviceRepository.openBluetoothSettingsOrEnable(context, _uiState.value.bluetoothEnabled)
  }

  fun toggleFlashlight(context: Context) {
    _uiState.update { state ->
      val next = !state.flashlightOn
      val ok = SystemDeviceRepository.setTorchEnabled(context, next)
      state.copy(flashlightOn = if (ok) next else state.flashlightOn)
    }
  }

  fun updateFlashlightState(enabled: Boolean) {
    _uiState.update { it.copy(flashlightOn = enabled) }
  }

  fun toggleScreenRecording() {
    _uiState.update { it.copy(screenRecording = !it.screenRecording) }
  }

  fun handleHotspotControl(context: Context) {
    SystemDeviceRepository.openHotspotSettings(context)
  }

  fun handleDoNotDisturbControl(context: Context) {
    val active = SystemDeviceRepository.toggleDoNotDisturb(context)
    _uiState.update { it.copy(doNotDisturbEnabled = active) }
  }

  fun handleCastControl(context: Context) {
    SystemDeviceRepository.openCastSettings(context)
  }

  fun handleDrivingModeControl(context: Context) {
    SystemDeviceRepository.openDrivingMode(context)
  }

  fun handleQuickShareControl(context: Context) {
    SystemDeviceRepository.openQuickShare(context)
  }

  fun handleBatterySaverControl(context: Context) {
    SystemDeviceRepository.openBatterySaverSettings(context)
  }

  fun toggleMusicPlayPause(context: Context) {
    MediaMonitor.playPause {
      SystemDeviceRepository.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }
  }

  fun skipNextTrack(context: Context) {
    MediaMonitor.next {
      SystemDeviceRepository.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
    }
  }

  fun skipPreviousTrack(context: Context) {
    MediaMonitor.previous {
      SystemDeviceRepository.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }
  }

  fun startOrToggleTimer(seconds: Int = 300) {
    _uiState.update {
      if (!it.timerActive) {
        it.copy(
          timerActive = true,
          timerPaused = false,
          timerTotalSeconds = seconds,
          timerRemainingSeconds = seconds,
        )
      } else {
        it.copy(timerPaused = !it.timerPaused)
      }
    }
  }

  fun setControlShadeProgress(progress: Float) {
    val clamped = progress.coerceIn(0f, 1f)
    _uiState.update {
      it.copy(
        controlShadeProgress = clamped,
        notificationShadeProgress = if (clamped > 0f) 0f else it.notificationShadeProgress,
        contextMenuApp = null,
      )
    }
  }

  fun setNotificationShadeProgress(progress: Float) {
    val clamped = progress.coerceIn(0f, 1f)
    _uiState.update {
      it.copy(
        notificationShadeProgress = clamped,
        controlShadeProgress = if (clamped > 0f) 0f else it.controlShadeProgress,
        contextMenuApp = null,
      )
    }
  }

  fun setShadeDragging(dragging: Boolean) {
    _uiState.update { if (it.shadeDragging == dragging) it else it.copy(shadeDragging = dragging) }
  }

  fun setShadeAnchorFraction(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    _uiState.update {
      if (it.shadeAnchorXFraction == clamped) it else it.copy(shadeAnchorXFraction = clamped)
    }
  }

  // ---- Hardware Volume Rocker & Power Menu Overlay ----

  fun isHardwareVolumeHoldActive(isUp: Boolean): Boolean =
    hardwareHoldJob?.isActive == true && hardwareHoldIsUp == isUp

  fun startHardwareVolumeHold(context: Context, isUp: Boolean, streamType: Int? = null) {
    if (hardwareHoldJob?.isActive == true && hardwareHoldIsUp == isUp) return
    hardwareHoldJob?.cancel()
    hardwarePressReleaseJob?.cancel()
    hardwareAutoHideJob?.cancel()
    hardwareHoldIsUp = isUp

    val resolvedStream = streamType ?: SystemDeviceRepository.getActiveVolumeStream(context)
    applyVolumeKeyStep(context, isUp = isUp, streamType = resolvedStream, autoReleaseButton = false)

    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val maxSteps = audio?.getStreamMaxVolume(resolvedStream)?.coerceAtLeast(1) ?: 15
    val repeatIntervalMs =
      when {
        maxSteps >= 30 -> 50L
        maxSteps >= 20 -> 75L
        else -> 95L
      }
    val maxRepeats = (maxSteps + 5).coerceIn(20, 120)

    hardwareHoldJob =
      viewModelScope.launch {
        delay(300L)
        repeat(maxRepeats) {
          applyVolumeKeyStep(
            context = context,
            isUp = isUp,
            streamType = resolvedStream,
            autoReleaseButton = false,
          )
          delay(repeatIntervalMs)
        }
        hardwareHoldIsUp = null
        releaseHardwareButtonPress()
        scheduleHardwareOverlayAutoHide()
      }
  }

  fun stopHardwareVolumeHold() {
    val wasActive = hardwareHoldJob?.isActive == true
    hardwareHoldJob?.cancel()
    hardwareHoldJob = null
    hardwareHoldIsUp = null
    releaseHardwareButtonPress()
    if (wasActive || _uiState.value.hardwareOverlayMode == HardwareOverlayMode.VOLUME) {
      scheduleHardwareOverlayAutoHide()
    }
  }

  fun onHardwareVolumeKey(context: Context, isUp: Boolean, streamType: Int? = null) {
    applyVolumeKeyStep(context, isUp, streamType, autoReleaseButton = true)
  }

  private fun applyVolumeKeyStep(
    context: Context,
    isUp: Boolean,
    streamType: Int?,
    autoReleaseButton: Boolean,
  ) {
    reloadSharedSettings(context)
    val targetStream = streamType ?: SystemDeviceRepository.getActiveVolumeStream(context)
    val nextLevel = SystemDeviceRepository.stepStreamVolume(context, targetStream, if (isUp) 1 else -1)
    val mediaVol =
      if (targetStream == AudioManager.STREAM_MUSIC) nextLevel
      else SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_MUSIC)
    val ringVol =
      if (targetStream == AudioManager.STREAM_RING) nextLevel
      else SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_RING)
    val notifVol =
      if (targetStream == AudioManager.STREAM_NOTIFICATION) nextLevel
      else SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_NOTIFICATION)
    val alarmVol =
      if (targetStream == AudioManager.STREAM_ALARM) nextLevel
      else SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_ALARM)
    val callVol =
      if (targetStream == AudioManager.STREAM_VOICE_CALL) nextLevel
      else SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_VOICE_CALL)

    _uiState.update {
      it.copy(
        volume = mediaVol,
        ringVolume = ringVol,
        notificationVolume = notifVol,
        alarmVolume = alarmVol,
        callVolume = callVol,
        hardwareOverlayMode = HardwareOverlayMode.VOLUME,
        hardwareButtonPressed = if (isUp) HardwareButtonKind.VOLUME_UP else HardwareButtonKind.VOLUME_DOWN,
        hardwareOverlayExpanded =
          if (it.hardwareOverlayMode == HardwareOverlayMode.VOLUME) it.hardwareOverlayExpanded else false,
      )
    }
    if (autoReleaseButton) {
      scheduleHardwareButtonRelease()
      scheduleHardwareOverlayAutoHide()
    } else {
      hardwareAutoHideJob?.cancel()
      hardwarePressReleaseJob?.cancel()
    }
  }

  fun onExternalVolumeChanged(context: Context, streamType: Int, newIndex: Int, prevIndex: Int) {
    if (SystemDeviceRepository.isRecentProgrammaticVolumeWrite()) return
    reloadSharedSettings(context)
    val mediaVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_MUSIC)
    val ringVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_RING)
    val notifVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_NOTIFICATION)
    val alarmVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_ALARM)
    val callVol = SystemDeviceRepository.getStreamVolumeNormalized(context, AudioManager.STREAM_VOICE_CALL)
    val isUp = newIndex >= prevIndex
    _uiState.update {
      it.copy(
        volume = mediaVol,
        ringVolume = ringVol,
        notificationVolume = notifVol,
        alarmVolume = alarmVol,
        callVolume = callVol,
        hardwareOverlayMode = HardwareOverlayMode.VOLUME,
        hardwareButtonPressed = if (isUp) HardwareButtonKind.VOLUME_UP else HardwareButtonKind.VOLUME_DOWN,
        hardwareOverlayExpanded =
          if (it.hardwareOverlayMode == HardwareOverlayMode.VOLUME) it.hardwareOverlayExpanded else false,
      )
    }
    scheduleHardwareButtonRelease()
    scheduleHardwareOverlayAutoHide()
  }

  fun showHardwareVolumeOverlay(context: Context, expanded: Boolean = false) {
    hardwareHoldJob?.cancel()
    hardwareHoldIsUp = null
    reloadSharedSettings(context)
    refreshDeviceControls(context)
    _uiState.update {
      it.copy(
        hardwareOverlayMode = HardwareOverlayMode.VOLUME,
        hardwareButtonPressed = HardwareButtonKind.VOLUME_UP,
        hardwareOverlayExpanded = expanded,
      )
    }
    scheduleHardwareButtonRelease()
    scheduleHardwareOverlayAutoHide()
  }

  fun showHardwarePowerOverlay(context: Context) {
    hardwareHoldJob?.cancel()
    hardwareHoldIsUp = null
    reloadSharedSettings(context)
    _uiState.update {
      it.copy(
        hardwareOverlayMode = HardwareOverlayMode.POWER,
        hardwareButtonPressed = HardwareButtonKind.POWER,
        hardwareOverlayExpanded = false,
      )
    }
    scheduleHardwareButtonRelease()
    scheduleHardwareOverlayAutoHide(timeoutMs = 5500L)
  }

  fun releaseHardwareButtonPress() {
    hardwareHoldJob?.cancel()
    hardwareHoldJob = null
    hardwareHoldIsUp = null
    hardwarePressReleaseJob?.cancel()
    _uiState.update {
      if (it.hardwareButtonPressed == HardwareButtonKind.NONE) it
      else it.copy(hardwareButtonPressed = HardwareButtonKind.NONE)
    }
  }

  fun setHardwareOverlayExpanded(expanded: Boolean) {
    _uiState.update { it.copy(hardwareOverlayExpanded = expanded) }
    scheduleHardwareOverlayAutoHide(timeoutMs = if (expanded) 6000L else 2800L)
  }

  fun setStreamVolumeFromOverlay(context: Context, streamType: Int, value: Float) {
    val clamped = value.coerceIn(0f, 1f)
    SystemDeviceRepository.setStreamVolumeNormalized(context, streamType, clamped)
    _uiState.update { state ->
      when (streamType) {
        AudioManager.STREAM_RING -> state.copy(ringVolume = clamped)
        AudioManager.STREAM_NOTIFICATION -> state.copy(notificationVolume = clamped)
        AudioManager.STREAM_ALARM -> state.copy(alarmVolume = clamped)
        AudioManager.STREAM_VOICE_CALL -> state.copy(callVolume = clamped)
        else -> state.copy(volume = clamped)
      }
    }
    scheduleHardwareOverlayAutoHide(
      timeoutMs = if (_uiState.value.hardwareOverlayExpanded) 6000L else 2800L,
    )
  }

  fun dismissHardwareOverlay() {
    hardwareHoldJob?.cancel()
    hardwareHoldJob = null
    hardwareHoldIsUp = null
    hardwareAutoHideJob?.cancel()
    hardwarePressReleaseJob?.cancel()
    _uiState.update {
      it.copy(
        hardwareOverlayMode = HardwareOverlayMode.NONE,
        hardwareButtonPressed = HardwareButtonKind.NONE,
        hardwareOverlayExpanded = false,
      )
    }
  }

  fun setHardwareButtonProfile(context: Context, profile: HardwareButtonProfile) {
    SystemDeviceRepository.saveHardwareButtonProfile(context, profile)
    _uiState.update {
      it.copy(
        hardwareButtonProfile = profile,
        volumeButtonEdge = profile.volumeEdge,
        powerButtonEdge = profile.powerEdge,
        volumeButtonYFraction = profile.volumeCenterFraction,
        powerButtonYFraction = profile.powerCenterFraction,
      )
    }
  }

  fun setHardwareButtonEdges(
    context: Context,
    volumeEdge: HardwareButtonEdge,
    powerEdge: HardwareButtonEdge,
  ) {
    SystemDeviceRepository.saveHardwareButtonEdges(context, volumeEdge, powerEdge)
    _uiState.update {
      it.copy(
        volumeButtonEdge = volumeEdge,
        powerButtonEdge = powerEdge,
      )
    }
  }

  fun setHardwareButtonYFractions(context: Context, volumeY: Float, powerY: Float) {
    val v = volumeY.coerceIn(0.10f, 0.88f)
    val p = powerY.coerceIn(0.10f, 0.88f)
    SystemDeviceRepository.saveHardwareButtonYFractions(context, v, p)
    _uiState.update {
      it.copy(volumeButtonYFraction = v, powerButtonYFraction = p)
    }
  }

  fun updateBackGesture(
    active: Boolean,
    isLeftEdge: Boolean,
    yFraction: Float,
    progress: Float,
  ) {
    _uiState.update {
      it.copy(
        backGestureActive = active,
        backGestureIsLeftEdge = isLeftEdge,
        backGestureYFraction = yFraction.coerceIn(0.14f, 0.86f),
        backGestureProgress = progress.coerceIn(0f, 1f),
      )
    }
  }

  fun clearBackGesture() {
    _uiState.update {
      if (!it.backGestureActive && it.backGestureProgress == 0f) it
      else it.copy(backGestureActive = false, backGestureProgress = 0f)
    }
  }

  fun setCustomBackGestureEnabled(context: Context, enabled: Boolean) {
    SystemDeviceRepository.saveCustomBackGestureEnabled(context, enabled)
    _uiState.update {
      it.copy(
        customBackGestureEnabled = enabled,
        backGestureActive = if (enabled) it.backGestureActive else false,
        backGestureProgress = if (enabled) it.backGestureProgress else 0f,
      )
    }
    AosShadeService.instance?.reloadCustomBackSettings()
  }

  fun setAosPiecesEnabled(context: Context, enabled: Boolean) {
    SystemDeviceRepository.saveAosPiecesEnabled(context, enabled)
    _uiState.update {
      it.copy(
        aosPiecesEnabled = enabled,
        aosPieces = if (enabled) it.aosPieces else emptyList(),
      )
    }
    AosShadeService.instance?.reloadAosPiecesSettings()
  }

  fun updateAosPieces(pieces: List<AosGlassPiece>) {
    _uiState.update { state ->
      val next = if (state.aosPiecesEnabled) pieces else emptyList()
      if (state.aosPieces == next) state else state.copy(aosPieces = next)
    }
  }

  private fun scheduleHardwareButtonRelease() {
    hardwarePressReleaseJob?.cancel()
    hardwarePressReleaseJob =
      viewModelScope.launch {
        delay(260L)
        _uiState.update {
          if (it.hardwareButtonPressed == HardwareButtonKind.NONE) it
          else it.copy(hardwareButtonPressed = HardwareButtonKind.NONE)
        }
      }
  }

  private fun scheduleHardwareOverlayAutoHide(timeoutMs: Long = 2800L) {
    hardwareAutoHideJob?.cancel()
    hardwareAutoHideJob =
      viewModelScope.launch {
        delay(timeoutMs)
        _uiState.update {
          if (it.hardwareOverlayMode == HardwareOverlayMode.NONE) it
          else it.copy(
            hardwareOverlayMode = HardwareOverlayMode.NONE,
            hardwareButtonPressed = HardwareButtonKind.NONE,
            hardwareOverlayExpanded = false,
          )
        }
      }
  }

  fun dismissNotification(key: String) {
    NotificationMonitor.dismissNotification(key)
  }

  fun clearAllNotifications() {
    NotificationMonitor.clearAll()
  }

  fun dismissHeadsUp() {
    NotificationMonitor.dismissHeadsUp()
  }

  fun openNotification(context: Context, item: AosNotification) {
    NotificationMonitor.openNotification(context, item)
    setNotificationShadeProgress(0f)
  }

  fun triggerNotificationAction(
    context: Context,
    item: AosNotification,
    action: AosNotificationAction,
  ) {
    NotificationMonitor.triggerAction(context, item, action)
  }

  fun openAppContextMenu(app: InstalledApp, pageIndex: Int, itemId: String?, boundsKey: String?) {
    _uiState.update { state ->
      val origin = boundsKey?.let { state.iconBoundsMap[it] } ?: Rect.Zero
      state.copy(
        contextMenuApp = app,
        contextMenuPageIndex = pageIndex,
        contextMenuItemId = itemId,
        contextMenuOriginRect = origin,
      )
    }
  }

  fun dismissAppContextMenu() {
    _uiState.update { it.copy(contextMenuApp = null, contextMenuItemId = null) }
  }

  fun setSpotlightOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        spotlightOpen = open,
        spotlightQuery = if (!open) "" else it.spotlightQuery,
      )
    }
  }

  fun updateSpotlightQuery(query: String) {
    _uiState.update { it.copy(spotlightQuery = query) }
  }

  fun openFolder(folderId: String?) {
    _uiState.update { it.copy(openFolderId = folderId) }
  }

  fun renameFolder(folderId: String, newTitle: String, context: Context? = null) {
    val clean = newTitle.take(18)
    _uiState.update { state ->
      val next0 = updateFolderTitleInList(state.page0Items, folderId, clean)
      val next1 = updateFolderTitleInList(state.page1Items, folderId, clean)
      context?.let { ctx ->
        val allFolders =
          (next0 + next1)
            .filterIsInstance<HomeGridItem.FolderItem>()
            .map { it.folder }
        SystemDeviceRepository.saveFolders(ctx, allFolders)
      }
      state.copy(page0Items = next0, page1Items = next1)
    }
  }

  private fun updateFolderTitleInList(
    items: List<HomeGridItem>,
    folderId: String,
    newTitle: String,
  ): List<HomeGridItem> =
    items.map { item ->
      if (item is HomeGridItem.FolderItem && item.folder.id == folderId) {
        item.copy(folder = item.folder.copy(title = newTitle))
      } else {
        item
      }
    }

  fun openHubCategory(category: AppCategory?) {
    _uiState.update { it.copy(openHubCategory = category) }
  }

  fun setEditMode(enabled: Boolean) {
    _uiState.update {
      it.copy(
        isEditMode = enabled,
        selectedReorderItemId = null,
        editMenuOpen = if (!enabled) false else it.editMenuOpen,
        widgetDrawerOpen = if (!enabled) false else it.widgetDrawerOpen,
        iconStyleSheetOpen = if (!enabled) false else it.iconStyleSheetOpen,
      )
    }
  }

  fun setEditMenuOpen(open: Boolean) {
    _uiState.update { it.copy(editMenuOpen = open) }
  }

  fun setWidgetDrawerOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        widgetDrawerOpen = open,
        editMenuOpen = if (open) false else it.editMenuOpen,
      )
    }
  }

  fun setIconStyleSheetOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        iconStyleSheetOpen = open,
        editMenuOpen = if (open) false else it.editMenuOpen,
      )
    }
  }

  fun setWallpaperStudioOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        wallpaperStudioOpen = open,
        editMenuOpen = if (open) false else it.editMenuOpen,
      )
    }
  }

  fun setLauncherSettingsOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        launcherSettingsOpen = open,
        editMenuOpen = if (open) false else it.editMenuOpen,
      )
    }
  }

  fun toggleWidgetVisibility(widget: WidgetType, context: Context? = null) {
    _uiState.update { state ->
      val next = state.visibleWidgets.toMutableSet()
      val adding = !next.contains(widget)
      if (adding) next.add(widget) else next.remove(widget)
      context?.let { SystemDeviceRepository.savePrefs(it, visibleWidgets = next) }
      val nextItems0 =
        if (adding) {
          val wItem = HomeGridItem.BuiltInWidgetItem(widget)
          if (state.page0Items.any { it.id == wItem.id }) state.page0Items
          else listOf(wItem) + state.page0Items
        } else {
          state.page0Items.filterNot { it.id == "w_${widget.name}" }
        }
      val nextItems1 =
        if (adding) state.page1Items
        else state.page1Items.filterNot { it.id == "w_${widget.name}" }
      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", nextItems0.map { i -> i.id })
        SystemDeviceRepository.saveOrder(it, "page1", nextItems1.map { i -> i.id })
      }
      state.copy(visibleWidgets = next, page0Items = nextItems0, page1Items = nextItems1)
    }
  }

  fun removeItemFromPage(pageIndex: Int, itemId: String, context: Context? = null) {
    if (itemId.startsWith("w_")) {
      val typeName = itemId.removePrefix("w_")
      val wt = WidgetType.entries.firstOrNull { it.name == typeName }
      if (wt != null) {
        _uiState.update { state ->
          val nextVisible = state.visibleWidgets - wt
          val next0 = state.page0Items.filterNot { it.id == itemId }
          val next1 = state.page1Items.filterNot { it.id == itemId }
          context?.let {
            SystemDeviceRepository.savePrefs(it, visibleWidgets = nextVisible)
            SystemDeviceRepository.saveOrder(it, "page0", next0.map { i -> i.id })
            SystemDeviceRepository.saveOrder(it, "page1", next1.map { i -> i.id })
          }
          state.copy(
            visibleWidgets = nextVisible,
            page0Items = next0,
            page1Items = next1,
          )
        }
        return
      }
    }
    _uiState.update { state ->
      val next0 = if (pageIndex == 0) state.page0Items.filterNot { it.id == itemId } else state.page0Items
      val next1 = if (pageIndex == 1) state.page1Items.filterNot { it.id == itemId } else state.page1Items
      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", next0.map { i -> i.id })
        SystemDeviceRepository.saveOrder(it, "page1", next1.map { i -> i.id })
      }
      state.copy(page0Items = next0, page1Items = next1)
    }
  }

  fun addAppToHome(app: InstalledApp, context: Context? = null) {
    _uiState.update { state ->
      val exists =
        state.page0Items.any { it.id == "app_${app.id}" } ||
          state.page1Items.any { it.id == "app_${app.id}" } ||
          state.dockApps.any { it.id == app.id }
      if (exists) return@update state
      val next0: List<HomeGridItem>
      val next1: List<HomeGridItem>
      if (state.page0Items.size < 16) {
        next0 = state.page0Items + HomeGridItem.AppItem(app)
        next1 = state.page1Items
      } else {
        next0 = state.page0Items
        next1 = state.page1Items + HomeGridItem.AppItem(app)
      }
      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", next0.map { i -> i.id })
        SystemDeviceRepository.saveOrder(it, "page1", next1.map { i -> i.id })
      }
      state.copy(page0Items = next0, page1Items = next1)
    }
  }

  fun handleEditReorderTap(pageIndex: Int, itemId: String, context: Context? = null) {
    _uiState.update { state ->
      val selected = state.selectedReorderItemId
      if (selected == null) {
        state.copy(selectedReorderItemId = itemId)
      } else if (selected == itemId) {
        state.copy(selectedReorderItemId = null)
      } else {
        val list = if (pageIndex == 0) state.page0Items else state.page1Items
        val idxA = list.indexOfFirst { it.id == selected }
        val idxB = list.indexOfFirst { it.id == itemId }
        if (idxA >= 0 && idxB >= 0) {
          val mutable = list.toMutableList()
          val tmp = mutable[idxA]
          mutable[idxA] = mutable[idxB]
          mutable[idxB] = tmp
          context?.let {
            SystemDeviceRepository.saveOrder(it, "page$pageIndex", mutable.map { item -> item.id })
          }
          if (pageIndex == 0) {
            state.copy(page0Items = mutable, selectedReorderItemId = null)
          } else {
            state.copy(page1Items = mutable, selectedReorderItemId = null)
          }
        } else {
          state.copy(selectedReorderItemId = itemId)
        }
      }
    }
  }

  fun moveGridItem(pageIndex: Int, fromIndex: Int, toIndex: Int) {
    _uiState.update { state ->
      val list = (if (pageIndex == 0) state.page0Items else state.page1Items).toMutableList()
      if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
        return@update state
      }
      val item = list.removeAt(fromIndex)
      list.add(toIndex, item)
      if (pageIndex == 0) state.copy(page0Items = list) else state.copy(page1Items = list)
    }
  }

  /** Persists the current widget/app/folder order of a home page. Call when a drag finishes. */
  fun persistPageOrder(context: Context, pageIndex: Int) {
    val items = if (pageIndex == 0) _uiState.value.page0Items else _uiState.value.page1Items
    SystemDeviceRepository.saveOrder(context, "page$pageIndex", items.map { it.id })
  }

  fun persistAllLayouts(context: Context) {
    val st = _uiState.value
    SystemDeviceRepository.saveOrder(context, "page0", st.page0Items.map { it.id })
    SystemDeviceRepository.saveOrder(context, "page1", st.page1Items.map { it.id })
    SystemDeviceRepository.saveOrder(context, "dock", st.dockApps.map { it.id })
  }

  /**
   * Moves an item (app, folder, built-in widget, or Android widget) cleanly between Page 0 and Page 1.
   */
  fun moveItemBetweenPages(
    itemId: String,
    fromPage: Int,
    toPage: Int,
    targetIndex: Int = -1,
    context: Context? = null,
    widgetHostManager: LauncherWidgetHostManager? = null,
  ) {
    if (fromPage == toPage) return
    if (fromPage !in 0..1 || toPage !in 0..1) return
    _uiState.update { state ->
      val sourceList = (if (fromPage == 0) state.page0Items else state.page1Items).toMutableList()
      val moving = sourceList.firstOrNull { it.id == itemId } ?: return@update state
      sourceList.removeAll { it.id == itemId }

      val destList = (if (toPage == 0) state.page0Items else state.page1Items).toMutableList()
      destList.removeAll { it.id == itemId }

      val updatedItem =
        if (moving is HomeGridItem.AndroidWidgetItem) {
          moving.copy(widget = moving.widget.copy(pageIndex = toPage))
        } else {
          moving
        }
      val insertAt =
        if (targetIndex < 0) destList.size else targetIndex.coerceIn(0, destList.size)
      destList.add(insertAt, updatedItem)

      val nextAddedWidgets =
        if (moving is HomeGridItem.AndroidWidgetItem) {
          state.addedAndroidWidgets.map { w ->
            if (w.appWidgetId == moving.widget.appWidgetId) w.copy(pageIndex = toPage) else w
          }.also { updated ->
            widgetHostManager?.saveAddedWidgets(updated)
          }
        } else {
          state.addedAndroidWidgets
        }

      val nextP0 = if (fromPage == 0) sourceList else destList
      val nextP1 = if (fromPage == 1) sourceList else destList
      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", nextP0.map { item -> item.id })
        SystemDeviceRepository.saveOrder(it, "page1", nextP1.map { item -> item.id })
      }
      state.copy(
        page0Items = nextP0,
        page1Items = nextP1,
        addedAndroidWidgets = nextAddedWidgets,
      )
    }
  }

  /**
   * Moves an [InstalledApp] from a home page ([fromPage]) or from another dock slot into the Dock.
   * If the Dock is already at [maxDockApps], swaps the displaced trailing dock app back onto [fromPage].
   */
  fun moveAppToDock(
    app: InstalledApp,
    fromPage: Int,
    dockIndex: Int = -1,
    maxDockApps: Int = 4,
    context: Context? = null,
  ) {
    _uiState.update { state ->
      val p0 = state.page0Items.toMutableList()
      val p1 = state.page1Items.toMutableList()
      val dock = state.dockApps.toMutableList()
      val itemId = "app_${app.id}"

      val sourceIdx =
        when (fromPage) {
          0 -> p0.indexOfFirst { it.id == itemId }
          1 -> p1.indexOfFirst { it.id == itemId }
          else -> -1
        }
      p0.removeAll { it.id == itemId }
      p1.removeAll { it.id == itemId }
      dock.removeAll { it.id == app.id }

      val clampedCap = maxDockApps.coerceAtLeast(1)
      if (dock.size >= clampedCap) {
        val displaced = dock.removeAt(dock.lastIndex)
        val displacedItem = HomeGridItem.AppItem(displaced)
        when (fromPage) {
          1 -> p1.add(sourceIdx.coerceIn(0, p1.size), displacedItem)
          else -> p0.add(sourceIdx.coerceIn(0, p0.size), displacedItem)
        }
      }

      val insertAt = if (dockIndex < 0) dock.size else dockIndex.coerceIn(0, dock.size)
      dock.add(insertAt, app)

      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", p0.map { item -> item.id })
        SystemDeviceRepository.saveOrder(it, "page1", p1.map { item -> item.id })
        SystemDeviceRepository.saveOrder(it, "dock", dock.map { d -> d.id })
      }
      state.copy(page0Items = p0, page1Items = p1, dockApps = dock)
    }
  }

  /**
   * Moves an app out of the Dock onto home page [toPage] (0 or 1).
   */
  fun moveAppFromDockToPage(
    app: InstalledApp,
    toPage: Int,
    targetIndex: Int = -1,
    context: Context? = null,
  ) {
    val safePage = toPage.coerceIn(0, 1)
    _uiState.update { state ->
      val dock = state.dockApps.toMutableList()
      dock.removeAll { it.id == app.id }
      val p0 = state.page0Items.toMutableList()
      val p1 = state.page1Items.toMutableList()
      val newItem = HomeGridItem.AppItem(app)
      p0.removeAll { it.id == newItem.id }
      p1.removeAll { it.id == newItem.id }

      if (safePage == 0) {
        val idx = if (targetIndex < 0) p0.size else targetIndex.coerceIn(0, p0.size)
        p0.add(idx, newItem)
      } else {
        val idx = if (targetIndex < 0) p1.size else targetIndex.coerceIn(0, p1.size)
        p1.add(idx, newItem)
      }

      context?.let {
        SystemDeviceRepository.saveOrder(it, "page0", p0.map { item -> item.id })
        SystemDeviceRepository.saveOrder(it, "page1", p1.map { item -> item.id })
        SystemDeviceRepository.saveOrder(it, "dock", dock.map { d -> d.id })
      }
      state.copy(page0Items = p0, page1Items = p1, dockApps = dock)
    }
  }

  fun moveDockApp(fromIndex: Int, toIndex: Int, context: Context? = null) {
    _uiState.update { state ->
      val dock = state.dockApps.toMutableList()
      if (fromIndex !in dock.indices || toIndex !in dock.indices || fromIndex == toIndex) {
        return@update state
      }
      val moved = dock.removeAt(fromIndex)
      dock.add(toIndex, moved)
      context?.let { SystemDeviceRepository.saveOrder(it, "dock", dock.map { d -> d.id }) }
      state.copy(dockApps = dock)
    }
  }

  /** Reorders home widgets by id ("w_WEATHER", "w_CALENDAR", "a_<id>"). */
  fun moveWidget(currentIds: List<String>, fromIndex: Int, toIndex: Int) {
    if (fromIndex !in currentIds.indices || toIndex !in currentIds.indices || fromIndex == toIndex) return
    val next = currentIds.toMutableList()
    val moved = next.removeAt(fromIndex)
    next.add(toIndex, moved)
    _uiState.update { it.copy(widgetOrder = next) }
  }

  fun persistWidgetOrder(context: Context) {
    SystemDeviceRepository.saveOrder(context, "widgets", _uiState.value.widgetOrder)
  }

  fun setWidgetSpan(
    context: Context?,
    widgetHostManager: LauncherWidgetHostManager?,
    itemId: String,
    cols: Int,
    rows: Int,
  ) {
    val safeCols = cols.coerceIn(1, 8)
    val safeRows = rows.coerceIn(1, 3)
    val nextSpan = WidgetSpan(safeCols, safeRows)
    _uiState.update { state ->
      val nextSizes = state.widgetSizes + (itemId to nextSpan)
      var nextAndroid = state.addedAndroidWidgets
      var nextP0 = state.page0Items
      var nextP1 = state.page1Items

      if (itemId.startsWith("a_")) {
        val appWidgetId = itemId.removePrefix("a_").toIntOrNull()
        if (appWidgetId != null) {
          nextAndroid =
            nextAndroid.map { w ->
              if (w.appWidgetId == appWidgetId) w.copy(spanCols = safeCols, spanRows = safeRows) else w
            }
          nextP0 =
            nextP0.map { item ->
              if (item is HomeGridItem.AndroidWidgetItem && item.id == itemId) {
                item.copy(widget = item.widget.copy(spanCols = safeCols, spanRows = safeRows))
              } else {
                item
              }
            }
          nextP1 =
            nextP1.map { item ->
              if (item is HomeGridItem.AndroidWidgetItem && item.id == itemId) {
                item.copy(widget = item.widget.copy(spanCols = safeCols, spanRows = safeRows))
              } else {
                item
              }
            }
          widgetHostManager?.saveAddedWidgets(nextAndroid)
        }
      }

      context?.let { SystemDeviceRepository.saveWidgetSizes(it, nextSizes) }
      state.copy(
        widgetSizes = nextSizes,
        addedAndroidWidgets = nextAndroid,
        page0Items = nextP0,
        page1Items = nextP1,
      )
    }
  }

  /** Reorders apps inside an App Library category. [currentIds] is the order currently shown. */
  fun moveHubApp(category: AppCategory, currentIds: List<String>, fromIndex: Int, toIndex: Int) {
    if (fromIndex !in currentIds.indices || toIndex !in currentIds.indices || fromIndex == toIndex) return
    val next = currentIds.toMutableList()
    val moved = next.removeAt(fromIndex)
    next.add(toIndex, moved)
    _uiState.update { it.copy(hubAppOrder = it.hubAppOrder + (category.name to next)) }
  }

  fun persistHubOrder(context: Context, category: AppCategory) {
    SystemDeviceRepository.saveOrder(
      context,
      "hub_${category.name}",
      _uiState.value.hubAppOrder[category.name].orEmpty(),
    )
  }

  fun updateIconBounds(key: String, rect: Rect) {
    _uiState.update { state ->
      if (state.iconBoundsMap[key] == rect) state
      else state.copy(iconBoundsMap = state.iconBoundsMap + (key to rect))
    }
  }

  fun closeOverlaysToHome() {
    _uiState.update {
      it.copy(
        contextMenuApp = null,
        openFolderId = null,
        openHubCategory = null,
        spotlightOpen = false,
        editMenuOpen = false,
        widgetDrawerOpen = false,
        iconStyleSheetOpen = false,
        wallpaperStudioOpen = false,
        launcherSettingsOpen = false,
        controlShadeProgress = 0f,
        notificationShadeProgress = 0f,
      )
    }
  }
}
