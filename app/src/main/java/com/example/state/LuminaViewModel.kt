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
import com.example.data.SystemDeviceRepository
import com.example.media.MediaMonitor
import com.example.media.NotificationMonitor
import com.example.media.NowPlaying
import com.example.model.AddedAndroidWidget
import com.example.model.AosNotification
import com.example.model.AosNotificationAction
import com.example.model.AppCategory
import com.example.model.CalendarAgendaSnapshot
import com.example.model.CalendarEvent
import com.example.model.CustomWallpaperEntry
import com.example.model.HomeGridItem
import com.example.model.IconSizePreset
import com.example.model.IconStyleMode
import com.example.model.IconTintOption
import com.example.model.InstalledApp
import com.example.model.RecentAppCard
import com.example.model.WeatherTelemetry
import com.example.model.WidgetProviderPreview
import com.example.model.WidgetType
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
  /** Saved order of apps inside each App Library category (category name -> app ids). */
  val hubAppOrder: Map<String, List<String>> = emptyMap(),
  /** Id of the app currently being launched (drives the home-screen zoom-out animation). */
  val launchingAppId: String? = null,
  // Overlays & navigation
  val controlShadeProgress: Float = 0f,
  val notificationShadeProgress: Float = 0f,
  val shadeDragging: Boolean = false,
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
  val isAppSwitcherOpen: Boolean = false,
  val recentApps: List<RecentAppCard> = emptyList(),
  val iconBoundsMap: Map<String, Rect> = emptyMap(),
  // Real device calendar events
  val calendarSnapshot: CalendarAgendaSnapshot = CalendarAgendaSnapshot(),
  val calendarEvents: List<CalendarEvent> = emptyList(),
)

class LuminaViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(LuminaUiState())
  val uiState: StateFlow<LuminaUiState> = _uiState.asStateFlow()

  private var mediaJob: Job? = null
  private var iconStyleJob: Job? = null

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

  /** Re-reads settings that another process-local instance (the Control Center) may have changed. */
  fun reloadSharedSettings(context: Context) {
    val midnight = SystemDeviceRepository.readSavedMidnightMode(context)
    val blurDp = SystemDeviceRepository.readGlassBlurDp(context)
    val plain = SystemDeviceRepository.readPlainSurfaceMode(context)
    _uiState.update {
      if (it.isMidnightMode == midnight && it.glassBlurRadiusDp == blurDp && it.isPlainSurfaceMode == plain) {
        it
      } else {
        it.copy(
          isMidnightMode = midnight,
          glassBlurRadiusDp = blurDp,
          isPlainSurfaceMode = plain,
        )
      }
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
    val volume = SystemDeviceRepository.getMediaVolumeNormalized(context)
    val brightness = SystemDeviceRepository.getSystemBrightnessNormalized(context)
    val wifi = SystemDeviceRepository.isWifiConnectedOrEnabled(context)
    val cellular = SystemDeviceRepository.isCellularActive(context)
    val bt = SystemDeviceRepository.isBluetoothEnabled(context)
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

    startMediaMonitor(context)
    _uiState.update {
      it.copy(
        volume = volume,
        brightness = brightness,
        wifiEnabled = wifi,
        cellularEnabled = cellular,
        bluetoothEnabled = bt,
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
    if (apps.isEmpty() && state.visibleWidgets.isEmpty() && state.addedAndroidWidgets.isEmpty()) {
      return state
    }
    val essentialPool = apps.filter { it.isEssential }.ifEmpty { apps.take(20) }
    val dock = essentialPool.take(4)
    val remainingEssential = essentialPool.drop(4)

    val p0Apps = remainingEssential.take(16).map { HomeGridItem.AppItem(it) }
    val p1Apps = remainingEssential.drop(16).take(16).map { HomeGridItem.AppItem(it) }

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

    // Preserve any user-customized folder renames or extra apps added to pages
    val existingFolders0 = state.page0Items.filterIsInstance<HomeGridItem.FolderItem>()
    val existingFolders1 = state.page1Items.filterIsInstance<HomeGridItem.FolderItem>()

    val combined0 = (p0Widgets + p0Apps + existingFolders0).distinctBy { it.id }
    val combined1 = (p1Widgets + p1Apps + existingFolders1).distinctBy { it.id }

    return state.copy(
      dockApps = dock,
      page0Items = applySavedOrder(combined0, SystemDeviceRepository.readOrder(context, "page0")),
      page1Items = applySavedOrder(combined1, SystemDeviceRepository.readOrder(context, "page1")),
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
        val updatedRecents =
          listOf(RecentAppCard(app, System.currentTimeMillis())) +
            state.recentApps.filterNot { it.app.id == app.id }
        state.copy(
          recentApps = updatedRecents.take(8),
          launchingAppId = app.id,
          isAppSwitcherOpen = false,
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
    dismissAppContextMenu()
    SystemDeviceRepository.launchSystemAction(
      context,
      SystemDeviceRepository.buildUninstallIntent(app.packageName),
    )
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

  fun renameFolder(folderId: String, newTitle: String) {
    val clean = newTitle.take(18)
    _uiState.update { state ->
      state.copy(
        page0Items = updateFolderTitleInList(state.page0Items, folderId, clean),
        page1Items = updateFolderTitleInList(state.page1Items, folderId, clean),
      )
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
      context?.let { SystemDeviceRepository.saveOrder(it, "page0", nextItems0.map { i -> i.id }) }
      state.copy(visibleWidgets = next, page0Items = nextItems0)
    }
  }

  fun removeItemFromPage(pageIndex: Int, itemId: String, context: Context? = null) {
    if (itemId.startsWith("w_")) {
      val typeName = itemId.removePrefix("w_")
      val wt = WidgetType.entries.firstOrNull { it.name == typeName }
      if (wt != null) {
        _uiState.update { state ->
          val nextVisible = state.visibleWidgets - wt
          context?.let { SystemDeviceRepository.savePrefs(it, visibleWidgets = nextVisible) }
          state.copy(
            visibleWidgets = nextVisible,
            page0Items = state.page0Items.filterNot { it.id == itemId },
            page1Items = state.page1Items.filterNot { it.id == itemId },
          )
        }
        return
      }
    }
    _uiState.update { state ->
      when (pageIndex) {
        0 -> state.copy(page0Items = state.page0Items.filterNot { it.id == itemId })
        1 -> state.copy(page1Items = state.page1Items.filterNot { it.id == itemId })
        else -> state
      }
    }
  }

  fun addAppToHome(app: InstalledApp) {
    _uiState.update { state ->
      val exists =
        state.page0Items.any { it.id == "app_${app.id}" } ||
          state.page1Items.any { it.id == "app_${app.id}" } ||
          state.dockApps.any { it.id == app.id }
      if (exists) return@update state
      if (state.page0Items.size < 16) {
        state.copy(page0Items = state.page0Items + HomeGridItem.AppItem(app))
      } else {
        state.copy(page1Items = state.page1Items + HomeGridItem.AppItem(app))
      }
    }
  }

  fun handleEditReorderTap(pageIndex: Int, itemId: String) {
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
        isAppSwitcherOpen = false,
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

  fun openAppSwitcher() {
    _uiState.update {
      it.copy(
        isAppSwitcherOpen = true,
        controlShadeProgress = 0f,
        notificationShadeProgress = 0f,
        spotlightOpen = false,
        openFolderId = null,
        openHubCategory = null,
        contextMenuApp = null,
        editMenuOpen = false,
      )
    }
  }

  fun dismissRecentApp(app: InstalledApp) {
    _uiState.update { state ->
      val next = state.recentApps.filterNot { it.app.id == app.id }
      state.copy(
        recentApps = next,
        isAppSwitcherOpen = if (next.isEmpty()) false else state.isAppSwitcherOpen,
      )
    }
  }
}
