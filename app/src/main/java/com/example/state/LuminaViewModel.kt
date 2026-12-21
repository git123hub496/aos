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
import com.example.model.AddedAndroidWidget
import com.example.model.AppCategory
import com.example.model.CalendarEvent
import com.example.model.HomeGridItem
import com.example.model.InstalledApp
import com.example.model.RecentAppCard
import com.example.model.WeatherTelemetry
import com.example.model.WidgetProviderPreview
import com.example.model.WidgetType
import com.example.media.MediaMonitor
import com.example.media.NowPlaying
import com.example.service.AosShadeService
import com.example.ui.glass.WallpaperPreset
import com.example.widgets.LauncherWidgetHostManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LuminaUiState(
  val isMidnightMode: Boolean = false,
  val wallpaperPreset: WallpaperPreset = WallpaperPreset.SPATIAL_GLASS,
  val customWallpaperBitmap: ImageBitmap? = null,
  val brightness: Float = 0.85f,
  val volume: Float = 0.65f,
  val airplaneMode: Boolean = false,
  val cellularEnabled: Boolean = true,
  val wifiEnabled: Boolean = true,
  val bluetoothEnabled: Boolean = false,
  val flashlightOn: Boolean = false,
  val screenRecording: Boolean = false,
  val focusMode: Boolean = false,
  val isDefaultHomeApp: Boolean = false,
  val canWriteSystemSettings: Boolean = false,
  /** True when the aOS accessibility service (system-wide Control Center) is enabled. */
  val edgeOverlayEnabled: Boolean = false,
  val currentTimeText: String = "9:41",
  val currentDateLabel: String = "SUNDAY",
  val currentDayNumber: String = "20",
  val batteryPercent: Int = 100,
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
  val widgetDrawerOpen: Boolean = false,
  /** Saved order of home widgets: "w_WEATHER", "w_CALENDAR", "a_<appWidgetId>". */
  val widgetOrder: List<String> = emptyList(),
  /** Saved order of apps inside each App Library category (category name -> app ids). */
  val hubAppOrder: Map<String, List<String>> = emptyMap(),
  /** Id of the app currently being launched (drives the home-screen zoom-out animation). */
  val launchingAppId: String? = null,
  // Overlays & navigation
  val controlShadeProgress: Float = 0f,
  val shadeDragging: Boolean = false,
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
  // Calendar data
  val calendarEvents: List<CalendarEvent> = emptyList(),
)

class LuminaViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(LuminaUiState())
  val uiState: StateFlow<LuminaUiState> = _uiState.asStateFlow()

  private var mediaJob: Job? = null

  init {
    refreshClock()
    startTickerLoop()
  }

  /** Starts (or re-checks) the now-playing monitor. Safe to call on every resume. */
  fun startMediaMonitor(context: Context) {
    MediaMonitor.start(context)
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
    loadSavedAndAvailableWidgets(widgetHostManager)
  }

  private fun loadSavedAppearance(context: Context) {
    val savedPresetName = SystemDeviceRepository.readSavedWallpaperPreset(context)
    val savedPreset =
      savedPresetName?.let { name ->
        WallpaperPreset.entries.firstOrNull { it.name == name }
      } ?: WallpaperPreset.SPATIAL_GLASS
    val savedMidnight = SystemDeviceRepository.readSavedMidnightMode(context)

    viewModelScope.launch {
      val customBmp = SystemDeviceRepository.loadSavedCustomWallpaper(context)
      val effectivePreset =
        if (savedPreset == WallpaperPreset.CUSTOM_PHOTO && customBmp == null) {
          WallpaperPreset.SPATIAL_GLASS
        } else {
          savedPreset
        }
      _uiState.update {
        it.copy(
          wallpaperPreset = effectivePreset,
          customWallpaperBitmap = customBmp,
          isMidnightMode = savedMidnight,
          edgeOverlayEnabled = AosShadeService.isEnabled(context),
          widgetOrder = SystemDeviceRepository.readOrder(context, "widgets"),
        )
      }
      // The wallpaper is a device-wide setting: make the very first launch push aOS's wallpaper
      // to the system (home + lock) so it is not only painted inside the launcher.
      if (!SystemDeviceRepository.isDeviceWallpaperSynced(context)) {
        syncWallpaperToDevice(context, effectivePreset, customBmp)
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
    _uiState.update { if (it.isMidnightMode == midnight) it else it.copy(isMidnightMode = midnight) }
  }

  private fun syncWallpaperToDevice(
    context: Context,
    preset: WallpaperPreset,
    custom: ImageBitmap?,
  ) {
    val appCtx = context.applicationContext
    viewModelScope.launch {
      val ok = SystemDeviceRepository.applyWallpaperToDevice(appCtx, preset, custom)
      if (ok) SystemDeviceRepository.markDeviceWallpaperSynced(appCtx)
    }
  }

  fun refreshDeviceControls(context: Context) {
    val volume = SystemDeviceRepository.getMediaVolumeNormalized(context)
    val brightness = SystemDeviceRepository.getSystemBrightnessNormalized(context)
    val wifi = SystemDeviceRepository.isWifiConnectedOrEnabled(context)
    val cellular = SystemDeviceRepository.isCellularActive(context)
    val bt = SystemDeviceRepository.isBluetoothEnabled(context)
    val airplane = SystemDeviceRepository.isAirplaneModeEnabled(context)
    val battery = SystemDeviceRepository.getBatteryPercent(context)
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
        batteryPercent = battery,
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
        val essentialPool = apps.filter { it.isEssential }.ifEmpty { apps.take(20) }
        val dock = essentialPool.take(4)
        val remainingEssential = essentialPool.drop(4)
        val page0 = remainingEssential.take(16).map { HomeGridItem.AppItem(it) }
        val page1 = remainingEssential.drop(16).take(16).map { HomeGridItem.AppItem(it) }
        val hubOrder =
          AppCategory.entries.associate { c ->
            c.name to SystemDeviceRepository.readOrder(context, "hub_${c.name}")
          }
        state.copy(
          installedApps = apps,
          dockApps = dock,
          page0Items = applySavedOrder(page0, SystemDeviceRepository.readOrder(context, "page0")),
          page1Items = applySavedOrder(page1, SystemDeviceRepository.readOrder(context, "page1")),
          hubAppOrder = hubOrder,
        )
      }
    }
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

  fun addBoundAndroidWidget(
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
      state.copy(addedAndroidWidgets = updated, widgetDrawerOpen = false)
    }
  }

  fun removeAndroidWidget(widgetHostManager: LauncherWidgetHostManager, appWidgetId: Int) {
    widgetHostManager.deleteAppWidgetId(appWidgetId)
    _uiState.update { state ->
      val updated = state.addedAndroidWidgets.filterNot { it.appWidgetId == appWidgetId }
      widgetHostManager.saveAddedWidgets(updated)
      state.copy(addedAndroidWidgets = updated)
    }
  }

  fun setWallpaperPreset(context: Context, preset: WallpaperPreset) {
    SystemDeviceRepository.savePrefs(context, wallpaperPreset = preset.name)
    _uiState.update { it.copy(wallpaperPreset = preset) }
    syncWallpaperToDevice(context, preset, _uiState.value.customWallpaperBitmap)
  }

  fun applyPickedWallpaper(context: Context, uri: Uri) {
    viewModelScope.launch {
      val bmp = SystemDeviceRepository.savePickedWallpaperFromUri(context, uri)
      if (bmp != null) {
        SystemDeviceRepository.savePrefs(context, wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO.name)
        _uiState.update {
          it.copy(
            customWallpaperBitmap = bmp,
            wallpaperPreset = WallpaperPreset.CUSTOM_PHOTO,
          )
        }
        syncWallpaperToDevice(context, WallpaperPreset.CUSTOM_PHOTO, bmp)
      }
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

  /**
   * Launches [app]. When [sourceView]/[sourceBounds] are known the system animates the app window
   * growing out of the tapped icon, and the home screen zooms away behind it.
   */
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
          spotlightOpen = false,
          openFolderId = null,
          openHubCategory = null,
          contextMenuApp = null,
          isEditMode = false,
        )
      }
    }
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

  fun toggleFocusMode() {
    _uiState.update { it.copy(focusMode = !it.focusMode) }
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
    _uiState.update {
      it.copy(
        controlShadeProgress = progress.coerceIn(0f, 1f),
        contextMenuApp = null,
      )
    }
  }

  fun setShadeDragging(dragging: Boolean) {
    _uiState.update { if (it.shadeDragging == dragging) it else it.copy(shadeDragging = dragging) }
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
        widgetDrawerOpen = if (!enabled) false else it.widgetDrawerOpen,
      )
    }
  }

  fun setWidgetDrawerOpen(open: Boolean) {
    _uiState.update { it.copy(widgetDrawerOpen = open) }
  }

  fun toggleWidgetVisibility(widget: WidgetType) {
    _uiState.update { state ->
      val next = state.visibleWidgets.toMutableSet()
      if (next.contains(widget)) next.remove(widget) else next.add(widget)
      state.copy(visibleWidgets = next)
    }
  }

  fun removeItemFromPage(pageIndex: Int, itemId: String) {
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

  /** Persists the current app/folder order of a home page. Call when a drag finishes. */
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
        controlShadeProgress = 0f,
      )
    }
  }

  fun openAppSwitcher() {
    _uiState.update {
      it.copy(
        isAppSwitcherOpen = true,
        controlShadeProgress = 0f,
        spotlightOpen = false,
        openFolderId = null,
        openHubCategory = null,
        contextMenuApp = null,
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
