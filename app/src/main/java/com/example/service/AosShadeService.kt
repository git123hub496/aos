package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.FrameLayout
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.SystemDeviceRepository
import com.example.media.NotificationMonitor
import com.example.model.HardwareOverlayMode
import com.example.state.LuminaViewModel
import com.example.ui.components.AosPiecesWindowContent
import com.example.ui.components.BackGestureWindowContent
import com.example.ui.components.ControlCenterWindowContent
import com.example.ui.components.HardwareOverlayWindowContent
import com.example.ui.components.HeadsUpWindowContent
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * aOS system-wide unified shade (Quick Settings + swipeable Notifications) and floating heads-up
 * banner drawn above any app.
 *
 * Covers the full status-bar height across left, camera notch center, and right, and immediately
 * collapses any bypassed Android system shade.
 */
class AosShadeService : AccessibilityService() {

  private val main = Handler(Looper.getMainLooper())
  private val lifecycleOwner = OverlayLifecycleOwner()
  private lateinit var wm: WindowManager
  private lateinit var vm: LuminaViewModel

  private var topStrip: View? = null
  private var panelRoot: FrameLayout? = null
  private var panelParams: WindowManager.LayoutParams? = null
  private var headsUpRoot: FrameLayout? = null
  private var headsUpHideRunnable: Runnable? = null
  private var hardwareRoot: FrameLayout? = null
  private var hardwareHideRunnable: Runnable? = null
  private var leftBackStrip: View? = null
  private var rightBackStrip: View? = null
  private var backIndicatorRoot: FrameLayout? = null
  private var backHideRunnable: Runnable? = null
  private var piecesRoot: FrameLayout? = null
  private var piecesScanRunnable: Runnable? = null
  private var piecesCaptureRunnable: Runnable? = null
  private var lastPiecesCaptureMs: Long = 0L

  private val backdrop = MutableStateFlow<ImageBitmap?>(null)
  private val hardwareBackdrop = MutableStateFlow<ImageBitmap?>(null)
  private val backBackdrop = MutableStateFlow<ImageBitmap?>(null)
  private val piecesBackdrop = MutableStateFlow<ImageBitmap?>(null)
  private var panelOpen = false
  private var panelOpenedAtMs: Long = 0L
  private var panelBasePackage: String? = null
  private var hideRunnable: Runnable? = null
  private var dragReleaseRunnable: Runnable? = null
  private val dismissFollowupRunnables = mutableListOf<Runnable>()
  private var lastStripTouchMs: Long = 0L
  private var lastSystemDismissMs: Long = 0L

  private var wasKeyguardLocked: Boolean = false
  private var lastKeyguardLockedMs: Long = 0L
  private var lastUnlockMs: Long = 0L
  private var receiverRegistered: Boolean = false
  private var navObserverRegistered: Boolean = false

  private val navModeObserver =
    object : ContentObserver(main) {
      override fun onChange(selfChange: Boolean) {
        if (!::vm.isInitialized) return
        vm.refreshNavigationMode(this@AosShadeService)
        updateBackStripVisibility()
        updateBackIndicatorVisibility()
      }
    }

  private val screenStateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            wasKeyguardLocked = true
            lastKeyguardLockedMs = SystemClock.uptimeMillis()
            lastStripTouchMs = 0L
            closePanelImmediate()
            clearAosPieces()
            if (::vm.isInitialized) vm.dismissHardwareOverlay()
          }
          Intent.ACTION_USER_PRESENT -> {
            lastUnlockMs = SystemClock.uptimeMillis()
            wasKeyguardLocked = false
            lastStripTouchMs = 0L
            closePanelImmediate()
          }
        }
      }
    }

  private var volumeReceiverRegistered: Boolean = false

  private val volumeChangedReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != ACTION_VOLUME_CHANGED || !::vm.isInitialized) return
        if (!isScreenInteractive()) return
        val stream = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
        val nextVal = intent.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, 0)
        val prevVal = intent.getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, nextVal)
        main.post {
          ensureHardwareWindow()
          if (hardwareRoot?.visibility != View.VISIBLE) {
            if (isKeyguardLocked()) hardwareBackdrop.value = null
            captureBackdropInto(hardwareBackdrop)
          }
          vm.onExternalVolumeChanged(this@AosShadeService, stream, nextVal, prevVal)
          updateHardwareWindowVisibility()
        }
      }
    }

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    runCatching {
      val info = serviceInfo ?: AccessibilityServiceInfo()
      info.eventTypes =
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
      info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
      info.flags =
        info.flags or
          AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
          AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
      info.notificationTimeout = 20
      serviceInfo = info
    }
    wm = getSystemService(WINDOW_SERVICE) as WindowManager
    lifecycleOwner.create()
    vm = ViewModelProvider(lifecycleOwner.viewModelStore, ViewModelProvider.NewInstanceFactory())[
      LuminaViewModel::class.java]
    lifecycleOwner.resume()
    vm.startMediaMonitor(this)
    vm.initializeShadeData(this)
    vm.loadInstalledApps(this)
    registerScreenReceiver()
    registerNavModeObserver()
    ensurePiecesWindow()
    attachTopStrip()
    ensureHeadsUpWindow()
    ensureHardwareWindow()
    ensureBackIndicatorWindow()
    attachBackStrips()
    observeHeadsUpVisibility()
    observeHardwareOverlayVisibility()
    observeBackGestureVisibility()
    observeAosPiecesVisibility()
    syncServiceEventMask()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (!::wm.isInitialized) return
    forceClosePanel()
    clearAosPieces()
    reattachPiecesWindow()
    attachTopStrip()
    reattachHeadsUpWindow()
    reattachHardwareWindow()
    reattachBackIndicatorWindow()
    attachBackStrips()
  }

  override fun onInterrupt() = Unit

  override fun onUnbind(intent: Intent?): Boolean {
    teardown()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    teardown()
    super.onDestroy()
  }

  private fun registerScreenReceiver() {
    if (receiverRegistered) return
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_USER_PRESENT)
      }
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        registerReceiver(screenStateReceiver, filter, RECEIVER_NOT_EXPORTED)
      } else {
        @Suppress("DEPRECATION")
        registerReceiver(screenStateReceiver, filter)
      }
      receiverRegistered = true
    }
    if (!volumeReceiverRegistered) {
      val volFilter = IntentFilter(ACTION_VOLUME_CHANGED)
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          registerReceiver(volumeChangedReceiver, volFilter, RECEIVER_EXPORTED)
        } else {
          @Suppress("DEPRECATION")
          registerReceiver(volumeChangedReceiver, volFilter)
        }
        volumeReceiverRegistered = true
      }
    }
  }

  private fun teardown() {
    if (instance === this) instance = null
    if (receiverRegistered) {
      runCatching { unregisterReceiver(screenStateReceiver) }
      receiverRegistered = false
    }
    if (volumeReceiverRegistered) {
      runCatching { unregisterReceiver(volumeChangedReceiver) }
      volumeReceiverRegistered = false
    }
    if (navObserverRegistered) {
      runCatching { contentResolver.unregisterContentObserver(navModeObserver) }
      navObserverRegistered = false
    }
    hideRunnable?.let { main.removeCallbacks(it) }
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    clearDismissFollowups()
    headsUpHideRunnable?.let { main.removeCallbacks(it) }
    hardwareHideRunnable?.let { main.removeCallbacks(it) }
    backHideRunnable?.let { main.removeCallbacks(it) }
    piecesScanRunnable?.let { main.removeCallbacks(it) }
    piecesCaptureRunnable?.let { main.removeCallbacks(it) }
    if (::wm.isInitialized) {
      topStrip?.let { runCatching { wm.removeViewImmediate(it) } }
      leftBackStrip?.let { runCatching { wm.removeViewImmediate(it) } }
      rightBackStrip?.let { runCatching { wm.removeViewImmediate(it) } }
      panelRoot?.let { runCatching { wm.removeViewImmediate(it) } }
      headsUpRoot?.let { runCatching { wm.removeViewImmediate(it) } }
      hardwareRoot?.let { runCatching { wm.removeViewImmediate(it) } }
      backIndicatorRoot?.let { runCatching { wm.removeViewImmediate(it) } }
      piecesRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    }
    topStrip = null
    leftBackStrip = null
    rightBackStrip = null
    panelRoot = null
    panelParams = null
    headsUpRoot = null
    hardwareRoot = null
    backIndicatorRoot = null
    piecesRoot = null
    backdrop.value = null
    hardwareBackdrop.value = null
    backBackdrop.value = null
    piecesBackdrop.value = null
    lifecycleOwner.destroy()
  }

  private fun registerNavModeObserver() {
    if (navObserverRegistered) return
    runCatching {
      Settings.Secure.getUriFor("navigation_mode")?.let { uri ->
        contentResolver.registerContentObserver(uri, false, navModeObserver)
      }
      navObserverRegistered = true
    }
  }

  fun reloadCustomBackSettings() {
    if (!::vm.isInitialized) return
    main.post {
      vm.reloadSharedSettings(this)
      updateBackStripVisibility()
      updateBackIndicatorVisibility()
    }
  }

  fun reloadAosPiecesSettings() {
    if (!::vm.isInitialized) return
    main.post {
      vm.reloadSharedSettings(this)
      syncServiceEventMask()
      if (!vm.uiState.value.aosPiecesEnabled) {
        clearAosPieces()
      } else {
        ensurePiecesWindow()
        schedulePiecesScan(isScroll = false, delayMs = 60L, forceCapture = true)
      }
    }
  }

  private fun syncServiceEventMask() {
    if (!::vm.isInitialized) return
    runCatching {
      val info = serviceInfo ?: AccessibilityServiceInfo()
      val baseTypes =
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
      info.eventTypes =
        if (vm.uiState.value.aosPiecesEnabled) {
          baseTypes or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_VIEW_SCROLLED
        } else {
          baseTypes
        }
      info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
      info.flags =
        info.flags or
          AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
          AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
      info.notificationTimeout = if (vm.uiState.value.aosPiecesEnabled) 40 else 20
      serviceInfo = info
    }
  }

  // ------------------------------------------------------------------------------------------
  // Events
  // ------------------------------------------------------------------------------------------

  override fun onKeyEvent(event: KeyEvent?): Boolean {
    if (event == null || !::vm.isInitialized) return super.onKeyEvent(event)
    val keyCode = event.keyCode
    if (
      keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
      keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
      keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
    ) {
      return super.onKeyEvent(event)
    }
    if (!isScreenInteractive()) {
      return super.onKeyEvent(event)
    }
    if (event.action == KeyEvent.ACTION_DOWN) {
      if (keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
        main.post {
          ensureHardwareWindow()
          if (hardwareRoot?.visibility != View.VISIBLE) {
            if (isKeyguardLocked()) hardwareBackdrop.value = null
            captureBackdropInto(hardwareBackdrop)
          }
          vm.showHardwareVolumeOverlay(this@AosShadeService)
          updateHardwareWindowVisibility()
        }
      } else {
        val isUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (event.repeatCount == 0 || !vm.isHardwareVolumeHoldActive(isUp)) {
          main.post {
            ensureHardwareWindow()
            if (hardwareRoot?.visibility != View.VISIBLE) {
              if (isKeyguardLocked()) hardwareBackdrop.value = null
              captureBackdropInto(hardwareBackdrop)
            }
            vm.startHardwareVolumeHold(this@AosShadeService, isUp = isUp)
            updateHardwareWindowVisibility()
          }
        }
      }
      return true
    }
    if (event.action == KeyEvent.ACTION_UP) {
      main.post { vm.stopHardwareVolumeHold() }
      return true
    }
    return true
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null || !::wm.isInitialized) return
    val type = event.eventType
    val piecesEnabled = ::vm.isInitialized && vm.uiState.value.aosPiecesEnabled
    val isPiecesOnlyEvent =
      type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
        type == AccessibilityEvent.TYPE_VIEW_SCROLLED

    if (
      type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
      type != AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
      (!piecesEnabled || !isPiecesOnlyEvent)
    ) {
      return
    }

    val now = SystemClock.uptimeMillis()
    if (!isScreenInteractive()) {
      wasKeyguardLocked = true
      lastKeyguardLockedMs = now
      if (panelOpen) closePanelImmediate()
      clearAosPieces()
      return
    }

    if (isKeyguardLocked()) {
      wasKeyguardLocked = true
      lastKeyguardLockedMs = now
      if (panelOpen) closePanelImmediate()
      clearAosPieces()
      if (!isPiecesOnlyEvent && detectSystemVolumeDialog(event)) {
        performGlobalAction(GLOBAL_ACTION_BACK)
        ensureHardwareWindow()
        if (hardwareRoot?.visibility != View.VISIBLE) {
          hardwareBackdrop.value = null
          captureBackdropInto(hardwareBackdrop)
        }
        vm.showHardwareVolumeOverlay(this)
        updateHardwareWindowVisibility()
      }
      return
    }

    // Just transitioned out of lockscreen: record unlock cooldown and never auto-open the shade.
    if (wasKeyguardLocked) {
      wasKeyguardLocked = false
      lastUnlockMs = now
      if (panelOpen) closePanelImmediate()
      return
    }

    if (piecesEnabled) {
      if (panelOpen || vm.uiState.value.hardwareOverlayMode != HardwareOverlayMode.NONE || vm.uiState.value.backGestureActive) {
        clearAosPieces()
      } else {
        when (type) {
          AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
            piecesBackdrop.value = null
            schedulePiecesScan(isScroll = true, delayMs = 35L, forceCapture = false)
          }
          AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
          AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
            schedulePiecesScan(isScroll = false, delayMs = 70L, forceCapture = true)
          }
          AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
            schedulePiecesScan(isScroll = false, delayMs = 120L, forceCapture = false)
          }
        }
      }
    } else {
      clearAosPieces()
    }

    if (isPiecesOnlyEvent) return

    val inUnlockCooldown =
      (now - lastUnlockMs) < UNLOCK_COOLDOWN_MS ||
        (now - lastKeyguardLockedMs) < UNLOCK_COOLDOWN_MS

    if (!inUnlockCooldown && detectSystemVolumeDialog(event)) {
      performGlobalAction(GLOBAL_ACTION_BACK)
      ensureHardwareWindow()
      if (hardwareRoot?.visibility != View.VISIBLE) {
        captureBackdropInto(hardwareBackdrop)
      }
      vm.showHardwareVolumeOverlay(this)
      updateHardwareWindowVisibility()
      return
    }

    if (!inUnlockCooldown && isSystemUiShadeOpened(event, now)) {
      dismissSystemShadeThrottled()
      if (!panelOpen) {
        coverSystemShadeImmediately()
      }
      return
    }

    if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val pkg = event.packageName?.toString()
    if (pkg == null || pkg == SYSTEM_UI || (pkg == packageName && panelOpen)) return
    if (panelOpen) {
      val sinceOpen = now - panelOpenedAtMs
      if (sinceOpen < 650L && panelBasePackage == null) {
        panelBasePackage = pkg
      } else if (sinceOpen >= 650L && panelBasePackage != null && pkg != panelBasePackage) {
        closePanel()
      }
    }
  }

  private fun detectSystemVolumeDialog(event: AccessibilityEvent): Boolean {
    if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      val pkg = event.packageName?.toString()
      if (pkg == SYSTEM_UI || pkg == "android") {
        val combined =
          buildString {
            append(event.text.joinToString(" "))
            append(' ')
            append(event.contentDescription ?: "")
            append(' ')
            append(event.className ?: "")
          }.lowercase()
        if (VOLUME_DIALOG_MARKERS.any { combined.contains(it) }) return true
      }
    }
    val windowList = runCatching { windows }.getOrNull().orEmpty()
    for (win in windowList) {
      val root = runCatching { win.root }.getOrNull()
      val rootPkg = root?.packageName?.toString()
      if (rootPkg == packageName) continue
      if (win.type != AccessibilityWindowInfo.TYPE_SYSTEM && rootPkg != SYSTEM_UI && rootPkg != "android") {
        continue
      }
      val title = win.title?.toString()?.lowercase().orEmpty()
      if (VOLUME_DIALOG_MARKERS.any { title.contains(it) }) return true
      if (inspectSystemVolumeWindowHierarchy(root)) return true
    }
    return false
  }

  private fun inspectSystemVolumeWindowHierarchy(root: AccessibilityNodeInfo?): Boolean {
    if (root == null) return false
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty() && visited < 48) {
      val node = queue.removeFirst()
      visited++
      val id = node.viewIdResourceName?.lowercase().orEmpty()
      val text = node.text?.toString()?.lowercase().orEmpty()
      val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
      val combined = "$id $text $desc"
      if (id.contains("qs_") || id.contains("notification_")) {
        return false
      }
      if (VOLUME_DIALOG_MARKERS.any { combined.contains(it) }) {
        return true
      }
      val count = node.childCount.coerceAtMost(10)
      for (i in 0 until count) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return false
  }

  private fun isScreenInteractive(): Boolean {
    val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return runCatching { pm.isInteractive }.getOrDefault(true)
  }

  private fun isKeyguardLocked(): Boolean {
    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
    return runCatching { km.isKeyguardLocked }.getOrDefault(false)
  }

  private fun isSystemUiShadeOpened(event: AccessibilityEvent, now: Long): Boolean {
    if (
      event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
      event.packageName?.toString() == SYSTEM_UI
    ) {
      val combined =
        buildString {
          append(event.text.joinToString(" "))
          append(' ')
          append(event.contentDescription ?: "")
          append(' ')
          append(event.className ?: "")
        }.lowercase()

      if (IGNORED_SYSTEM_MARKERS.any { combined.contains(it) }) return false

      if (QS_MARKERS.any { combined.contains(it) } || NOTIF_MARKERS.any { combined.contains(it) }) {
        return true
      }
    }

    val recentUserStripDrag = (now - lastStripTouchMs) < 1500L
    val windowList = runCatching { windows }.getOrNull().orEmpty()
    if (windowList.isEmpty()) return false
    val dm = resources.displayMetrics
    val minGenericShadeHeight = (dm.heightPixels * 0.42f).toInt()
    val minKnownShadeHeight = dp(72)
    val minShadeWidth = (dm.widthPixels * 0.72f).toInt()
    val rect = AndroidRect()

    for (win in windowList) {
      if (win.type != AccessibilityWindowInfo.TYPE_SYSTEM) continue
      val winTitle = win.title?.toString()?.lowercase().orEmpty()
      if (IGNORED_SYSTEM_MARKERS.any { winTitle.contains(it) }) continue

      win.getBoundsInScreen(rect)
      if (rect.width() < minShadeWidth) continue

      val titleMatched =
        QS_MARKERS.any { winTitle.contains(it) } ||
          NOTIF_MARKERS.any { winTitle.contains(it) }
      if (titleMatched && rect.height() >= minKnownShadeHeight) return true

      val root = runCatching { win.root }.getOrNull()
      val rootPkg = root?.packageName?.toString()
      if (rootPkg != SYSTEM_UI && !titleMatched) continue

      val hierarchyState = inspectSystemUiHierarchy(root)
      if (hierarchyState == HIERARCHY_IGNORE) continue
      if (hierarchyState == HIERARCHY_SHADE && rect.height() >= minKnownShadeHeight) return true
      if (recentUserStripDrag && rootPkg == SYSTEM_UI && rect.height() >= minKnownShadeHeight) return true
      if (rect.height() >= minGenericShadeHeight && hierarchyState != HIERARCHY_UNKNOWN) return true
    }
    return false
  }

  private fun inspectSystemUiHierarchy(root: AccessibilityNodeInfo?): Int {
    if (root == null) return HIERARCHY_UNKNOWN
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    var sawShade = false
    while (queue.isNotEmpty() && visited < 64) {
      val node = queue.removeFirst()
      visited++
      val id = node.viewIdResourceName?.lowercase().orEmpty()
      val cls = node.className?.toString()?.lowercase().orEmpty()
      val combined = "$id $cls"
      if (IGNORED_SYSTEM_MARKERS.any { combined.contains(it) }) {
        return HIERARCHY_IGNORE
      }
      if (
        id.contains("qs_") ||
          id.contains("quick_settings") ||
          id.contains("quick_qs") ||
          id.contains("qs_container") ||
          id.contains("brightness_slider") ||
          id.contains("brightness_mirror") ||
          id.contains("notification_stack_scroller") ||
          id.contains("notification_panel") ||
          id.contains("notification_shade") ||
          id.contains("shade_header") ||
          id.contains("shade_layout") ||
          id.contains("split_shade_status_bar") ||
          id.contains("scrim_behind") ||
          id.contains("scrim_in_front")
      ) {
        sawShade = true
      }
      val count = node.childCount.coerceAtMost(12)
      for (i in 0 until count) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return if (sawShade) HIERARCHY_SHADE else HIERARCHY_UNKNOWN
  }

  // ------------------------------------------------------------------------------------------
  // Unified top pull-down strip (full status bar height across left, notch center, and right)
  // ------------------------------------------------------------------------------------------

  private fun attachTopStrip() {
    topStrip?.let { runCatching { wm.removeViewImmediate(it) } }
    val barH = (statusBarHeightPx() + dp(6)).coerceAtLeast(dp(44))
    topStrip = createAndAddTopStrip(barH)
  }

  private fun createAndAddTopStrip(height: Int): View {
    val view = View(this)
    val startSlop = ViewConfiguration.get(this).scaledTouchSlop.coerceAtMost(dp(6))
    val dragDistance = dp(DRAG_DISTANCE_DP).toFloat()
    var downY = 0f
    var dragging = false
    var velocity: VelocityTracker? = null

    view.setOnTouchListener { _, e ->
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downY = e.rawY
          dragging = false
          val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(1)
          vm.setShadeAnchorFraction((e.rawX / screenW.toFloat()).coerceIn(0f, 1f))
          lastStripTouchMs = SystemClock.uptimeMillis()
          lastUnlockMs = 0L
          lastKeyguardLockedMs = 0L
          velocity?.recycle()
          velocity = VelocityTracker.obtain().also { it.addMovement(e) }
          if (!panelOpen) captureBackdrop()
          true
        }
        MotionEvent.ACTION_MOVE -> {
          velocity?.addMovement(e)
          val dy = e.rawY - downY
          if (!dragging && dy > startSlop) {
            dragging = true
            beginDrag()
            dismissSystemShadeThrottled()
          }
          if (dragging) {
            val progress = (dy / dragDistance).coerceIn(0f, 1f)
            vm.setControlShadeProgress(progress)
          }
          true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          velocity?.addMovement(e)
          velocity?.computeCurrentVelocity(1000)
          val vy = velocity?.yVelocity ?: 0f
          velocity?.recycle()
          velocity = null
          if (dragging) {
            val p = vm.uiState.value.controlShadeProgress
            val open = e.actionMasked == MotionEvent.ACTION_UP && (p > 0.20f || vy > 850f)
            endDrag(open)
          } else if (!panelOpen) {
            backdrop.value = null
          }
          dragging = false
          true
        }
        else -> false
      }
    }

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }
    runCatching { wm.addView(view, params) }
    return view
  }

  // ------------------------------------------------------------------------------------------
  // Panel window (Unified 2-screen Quick Settings + Notifications)
  // ------------------------------------------------------------------------------------------

  private fun ensurePanel() {
    if (panelRoot != null) return

    val root =
      object : FrameLayout(this) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
          if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) closePanel()
            return true
          }
          return super.dispatchKeyEvent(event)
        }
      }
    root.setViewTreeLifecycleOwner(lifecycleOwner)
    root.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
    root.setViewTreeViewModelStoreOwner(lifecycleOwner)

    val compose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
          ControlCenterWindowContent(
            viewModel = vm,
            backdrop = backdrop,
            topInsetPx = statusBarHeightPx(),
            bottomInsetPx = navigationBarHeightPx(),
            onClose = { closePanel() },
            onLaunchedSomething = { closePanel() },
          )
        }
      }
    root.addView(
      compose,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT,
      ),
    )
    root.visibility = View.INVISIBLE

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        PANEL_FLAGS_PASSIVE,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }
    panelRoot = root
    panelParams = params
    runCatching { wm.addView(root, params) }
  }

  private fun setPanelInteractive(interactive: Boolean) {
    val root = panelRoot ?: return
    val params = panelParams ?: return
    val blurFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0
    params.flags =
      if (interactive) {
        PANEL_FLAGS_ACTIVE or blurFlag
      } else {
        PANEL_FLAGS_PASSIVE
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      params.blurBehindRadius = if (interactive) dp(36) else 0
    }
    runCatching { wm.updateViewLayout(root, params) }
  }

  private fun resolveActiveAppPackage(): String? {
    val list = runCatching { windows }.getOrNull().orEmpty()
    val focusedApp =
      list.firstOrNull {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isFocused || it.isActive)
      } ?: list.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
    val pkg = runCatching { focusedApp?.root?.packageName?.toString() }.getOrNull()
    return pkg?.takeIf { it != SYSTEM_UI && it != packageName }
  }

  private fun beginDrag() {
    hideRunnable?.let { main.removeCallbacks(it) }
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    ensurePanel()
    panelBasePackage = resolveActiveAppPackage()
    vm.initializeShadeData(this)
    vm.setNotificationShadeProgress(0f)
    vm.setShadeDragging(true)
    panelRoot?.visibility = View.VISIBLE
    setPanelInteractive(false)
  }

  private fun endDrag(open: Boolean) {
    vm.setShadeDragging(false)
    if (open) {
      panelOpen = true
      panelOpenedAtMs = SystemClock.uptimeMillis()
      vm.setControlShadeProgress(1f)
      vm.setNotificationShadeProgress(0f)
      dismissSystemShadeThrottled()
      setPanelInteractive(true)
      updateHeadsUpVisibility()
    } else {
      closePanel()
    }
  }

  private fun coverSystemShadeImmediately() {
    hideRunnable?.let { main.removeCallbacks(it) }
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    ensurePanel()
    panelBasePackage = resolveActiveAppPackage()
    if (SystemClock.uptimeMillis() - lastStripTouchMs > 1500L) {
      backdrop.value = null
    }
    vm.initializeShadeData(this)
    vm.setShadeDragging(true)
    vm.setControlShadeProgress(1f)
    vm.setNotificationShadeProgress(0f)
    panelRoot?.visibility = View.VISIBLE
    panelOpen = true
    panelOpenedAtMs = SystemClock.uptimeMillis()
    setPanelInteractive(true)
    updateHeadsUpVisibility()
    val releaseDrag = Runnable {
      vm.setShadeDragging(false)
    }
    dragReleaseRunnable = releaseDrag
    main.postDelayed(releaseDrag, 220L)
  }

  fun closePanel() {
    panelOpen = false
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    clearDismissFollowups()
    vm.setShadeDragging(false)
    vm.setControlShadeProgress(0f)
    vm.setNotificationShadeProgress(0f)
    setPanelInteractive(false)
    updateHeadsUpVisibility()
    val r = Runnable {
      if (!panelOpen) {
        panelRoot?.visibility = View.INVISIBLE
        backdrop.value = null
      }
    }
    hideRunnable?.let { main.removeCallbacks(it) }
    hideRunnable = r
    main.postDelayed(r, HIDE_DELAY_MS)
  }

  private fun closePanelImmediate() {
    panelOpen = false
    hideRunnable?.let { main.removeCallbacks(it) }
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    clearDismissFollowups()
    if (::vm.isInitialized) {
      vm.setShadeDragging(false)
      vm.setControlShadeProgress(0f)
      vm.setNotificationShadeProgress(0f)
    }
    setPanelInteractive(false)
    panelRoot?.visibility = View.INVISIBLE
    backdrop.value = null
    updateHeadsUpVisibility()
  }

  private fun clearDismissFollowups() {
    dismissFollowupRunnables.forEach { main.removeCallbacks(it) }
    dismissFollowupRunnables.clear()
  }

  private fun dismissSystemShadeThrottled() {
    val now = SystemClock.uptimeMillis()
    if (now - lastSystemDismissMs < 60L) return
    lastSystemDismissMs = now
    dismissSystemShade()
    clearDismissFollowups()
    for (delayMs in longArrayOf(65L, 150L, 280L, 440L)) {
      val followup = Runnable {
        if (panelOpen || vm.uiState.value.shadeDragging) dismissSystemShade()
      }
      dismissFollowupRunnables.add(followup)
      main.postDelayed(followup, delayMs)
    }
  }

  private fun forceClosePanel() {
    panelOpen = false
    clearDismissFollowups()
    panelRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    panelRoot = null
    panelParams = null
    backdrop.value = null
  }

  // ------------------------------------------------------------------------------------------
  // Floating Heads-Up Banner window (drawn over any app)
  // ------------------------------------------------------------------------------------------

  private fun ensureHeadsUpWindow() {
    if (headsUpRoot != null) return

    val root = FrameLayout(this).apply {
      setViewTreeLifecycleOwner(lifecycleOwner)
      setViewTreeSavedStateRegistryOwner(lifecycleOwner)
      setViewTreeViewModelStoreOwner(lifecycleOwner)
      visibility = View.GONE
    }

    val compose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
          HeadsUpWindowContent(
            viewModel = vm,
            topInsetPx = statusBarHeightPx(),
          )
        }
      }
    root.addView(
      compose,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.WRAP_CONTENT,
      ),
    )

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
          WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        x = 0
        y = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }

    headsUpRoot = root
    runCatching { wm.addView(root, params) }
  }

  private fun reattachHeadsUpWindow() {
    headsUpRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    headsUpRoot = null
    ensureHeadsUpWindow()
    updateHeadsUpVisibility()
  }

  private fun observeHeadsUpVisibility() {
    lifecycleOwner.lifecycleScope.launch {
      NotificationMonitor.activeHeadsUp.collect {
        updateHeadsUpVisibility()
      }
    }
  }

  private fun updateHeadsUpVisibility() {
    val root = headsUpRoot ?: return
    headsUpHideRunnable?.let { main.removeCallbacks(it) }
    val show = NotificationMonitor.activeHeadsUp.value != null && !panelOpen
    if (show) {
      root.visibility = View.VISIBLE
    } else {
      val r = Runnable {
        if (NotificationMonitor.activeHeadsUp.value == null || panelOpen) {
          headsUpRoot?.visibility = View.GONE
        }
      }
      headsUpHideRunnable = r
      main.postDelayed(r, HEADS_UP_HIDE_DELAY_MS)
    }
  }

  // ------------------------------------------------------------------------------------------
  // No-Tint Liquid Glass Volume Card window (over any app)
  // ------------------------------------------------------------------------------------------

  private fun ensureHardwareWindow() {
    if (hardwareRoot != null) return

    val root =
      object : FrameLayout(this) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
          if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) vm.dismissHardwareOverlay()
            return true
          }
          return super.dispatchKeyEvent(event)
        }
      }.apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(lifecycleOwner)
        visibility = View.GONE
      }

    val compose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
          HardwareOverlayWindowContent(
            viewModel = vm,
            backdrop = hardwareBackdrop,
          )
        }
      }
    root.addView(
      compose,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT,
      ),
    )

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
          WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }

    hardwareRoot = root
    runCatching { wm.addView(root, params) }
  }

  private fun reattachHardwareWindow() {
    hardwareRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    hardwareRoot = null
    ensureHardwareWindow()
    updateHardwareWindowVisibility()
  }

  private fun observeHardwareOverlayVisibility() {
    lifecycleOwner.lifecycleScope.launch {
      vm.uiState.collect { st ->
        val show = st.hardwareOverlayMode != HardwareOverlayMode.NONE
        val root = hardwareRoot
        if (root != null) {
          if (show && root.visibility != View.VISIBLE) {
            hardwareHideRunnable?.let { main.removeCallbacks(it) }
            root.visibility = View.VISIBLE
          } else if (!show && root.visibility == View.VISIBLE) {
            updateHardwareWindowVisibility()
          }
        }
      }
    }
  }

  private fun updateHardwareWindowVisibility() {
    val root = hardwareRoot ?: return
    hardwareHideRunnable?.let { main.removeCallbacks(it) }
    val show = vm.uiState.value.hardwareOverlayMode != HardwareOverlayMode.NONE
    if (show) {
      root.visibility = View.VISIBLE
    } else {
      val r = Runnable {
        if (vm.uiState.value.hardwareOverlayMode == HardwareOverlayMode.NONE) {
          hardwareRoot?.visibility = View.GONE
          hardwareBackdrop.value = null
        }
      }
      hardwareHideRunnable = r
      main.postDelayed(r, 340L)
    }
  }

  // ------------------------------------------------------------------------------------------
  // Custom No-Tint Glass Back Gesture Strips & Indicator Window (system-wide)
  // ------------------------------------------------------------------------------------------

  private fun ensureBackIndicatorWindow() {
    if (backIndicatorRoot != null) return

    val root =
      FrameLayout(this).apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(lifecycleOwner)
        visibility = View.GONE
      }

    val compose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
          BackGestureWindowContent(
            viewModel = vm,
            backdrop = backBackdrop,
          )
        }
      }
    root.addView(
      compose,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT,
      ),
    )

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
          WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }

    backIndicatorRoot = root
    runCatching { wm.addView(root, params) }
  }

  private fun reattachBackIndicatorWindow() {
    backIndicatorRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    backIndicatorRoot = null
    ensureBackIndicatorWindow()
    updateBackIndicatorVisibility()
  }

  private fun observeBackGestureVisibility() {
    lifecycleOwner.lifecycleScope.launch {
      vm.uiState.collect {
        updateBackIndicatorVisibility()
        updateBackStripVisibility()
      }
    }
  }

  private fun updateBackIndicatorVisibility() {
    val root = backIndicatorRoot ?: return
    val st = vm.uiState.value
    val active = st.effectiveCustomBackEnabled && st.backGestureActive
    if (active) {
      backHideRunnable?.let { main.removeCallbacks(it) }
      if (root.visibility != View.VISIBLE) {
        root.visibility = View.VISIBLE
      }
    } else if (root.visibility == View.VISIBLE) {
      backHideRunnable?.let { main.removeCallbacks(it) }
      val r = Runnable {
        val cur = vm.uiState.value
        if (!cur.effectiveCustomBackEnabled || !cur.backGestureActive) {
          backIndicatorRoot?.visibility = View.GONE
          backBackdrop.value = null
        }
      }
      backHideRunnable = r
      main.postDelayed(r, 260L)
    }
  }

  private fun attachBackStrips() {
    leftBackStrip?.let { runCatching { wm.removeViewImmediate(it) } }
    rightBackStrip?.let { runCatching { wm.removeViewImmediate(it) } }
    leftBackStrip = createBackEdgeStrip(isLeft = true)
    rightBackStrip = createBackEdgeStrip(isLeft = false)
    updateBackStripVisibility()
  }

  private fun updateBackStripVisibility() {
    val enabled = ::vm.isInitialized && vm.uiState.value.effectiveCustomBackEnabled
    val vis = if (enabled) View.VISIBLE else View.GONE
    leftBackStrip?.visibility = vis
    rightBackStrip?.visibility = vis
  }

  private fun createBackEdgeStrip(isLeft: Boolean): View {
    val view = View(this)
    val startSlop = ViewConfiguration.get(this).scaledTouchSlop.coerceAtMost(dp(8))
    val dragDistance = dp(64).toFloat()
    var downX = 0f
    var downY = 0f
    var dragging = false
    var triggeredReady = false

    view.setOnTouchListener { v, e ->
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downX = e.rawX
          downY = e.rawY
          dragging = false
          triggeredReady = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = if (isLeft) e.rawX - downX else downX - e.rawX
          val dy = abs(e.rawY - downY)
          if (!dragging && dx > startSlop && dx > dy * 1.15f) {
            dragging = true
            ensureBackIndicatorWindow()
            backHideRunnable?.let { main.removeCallbacks(it) }
            if (backIndicatorRoot?.visibility != View.VISIBLE) {
              captureBackdropInto(backBackdrop)
            }
            backIndicatorRoot?.visibility = View.VISIBLE
          }
          if (dragging) {
            val progress = (dx / dragDistance).coerceIn(0f, 1f)
            val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1).toFloat()
            val yFrac = (e.rawY / screenH).coerceIn(0.14f, 0.86f)
            vm.updateBackGesture(active = true, isLeftEdge = isLeft, yFraction = yFrac, progress = progress)
            if (progress >= 0.55f && !triggeredReady) {
              triggeredReady = true
              runCatching { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            } else if (progress < 0.45f) {
              triggeredReady = false
            }
          }
          true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          if (dragging && e.actionMasked == MotionEvent.ACTION_UP && vm.uiState.value.backGestureProgress >= 0.55f) {
            when {
              panelOpen -> closePanel()
              vm.uiState.value.hardwareOverlayMode != HardwareOverlayMode.NONE -> vm.dismissHardwareOverlay()
              else -> runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
            }
          }
          dragging = false
          triggeredReady = false
          vm.clearBackGesture()
          true
        }
        else -> false
      }
    }

    // Keep height strictly <= 200dp per edge so Android honors the full exclusion rect
    // and suppresses the native system edge back arrow when Gesture Navigation is active.
    val stripHeight = dp(196)
    val stripWidth = dp(24)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        if (v.width > 0 && v.height > 0) {
          v.systemGestureExclusionRects =
            listOf(AndroidRect(0, 0, v.width, v.height.coerceAtMost(dp(198))))
        }
      }
    }

    val params =
      WindowManager.LayoutParams(
        stripWidth,
        stripHeight,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.BOTTOM or (if (isLeft) Gravity.START else Gravity.END)
        x = 0
        y = navigationBarHeightPx() + dp(40)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }

    runCatching { wm.addView(view, params) }
    return view
  }

  // ------------------------------------------------------------------------------------------
  // Experimental aOS Pieces (Liquid Glass lenses over external app buttons)
  // ------------------------------------------------------------------------------------------

  private fun ensurePiecesWindow() {
    if (piecesRoot != null) return

    val root =
      FrameLayout(this).apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(lifecycleOwner)
        visibility = View.GONE
      }

    val compose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
          AosPiecesWindowContent(
            viewModel = vm,
            backdrop = piecesBackdrop,
          )
        }
      }
    root.addView(
      compose,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT,
      ),
    )

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
          WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }

    piecesRoot = root
    runCatching { wm.addView(root, params) }
  }

  private fun reattachPiecesWindow() {
    piecesRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    piecesRoot = null
    ensurePiecesWindow()
    updatePiecesWindowVisibility()
  }

  private fun observeAosPiecesVisibility() {
    lifecycleOwner.lifecycleScope.launch {
      vm.uiState.collect {
        updatePiecesWindowVisibility()
      }
    }
  }

  private fun updatePiecesWindowVisibility() {
    val root = piecesRoot ?: return
    val st = vm.uiState.value
    val active =
      st.aosPiecesEnabled &&
        st.aosPieces.isNotEmpty() &&
        st.controlShadeProgress <= 0.05f &&
        st.notificationShadeProgress <= 0.05f &&
        st.hardwareOverlayMode == HardwareOverlayMode.NONE &&
        !st.backGestureActive &&
        !panelOpen &&
        !isKeyguardLocked() &&
        isScreenInteractive()
    root.visibility = if (active) View.VISIBLE else View.GONE
  }

  private fun clearAosPieces() {
    piecesScanRunnable?.let { main.removeCallbacks(it) }
    piecesCaptureRunnable?.let { main.removeCallbacks(it) }
    piecesBackdrop.value = null
    if (::vm.isInitialized) vm.updateAosPieces(emptyList())
    piecesRoot?.visibility = View.GONE
  }

  private fun schedulePiecesScan(isScroll: Boolean, delayMs: Long, forceCapture: Boolean) {
    piecesScanRunnable?.let { main.removeCallbacks(it) }
    val r = Runnable {
      if (!::vm.isInitialized || !vm.uiState.value.aosPiecesEnabled) {
        clearAosPieces()
        return@Runnable
      }
      if (!isScreenInteractive() || isKeyguardLocked() || panelOpen ||
        vm.uiState.value.hardwareOverlayMode != HardwareOverlayMode.NONE
      ) {
        clearAosPieces()
        return@Runnable
      }

      val windowList = runCatching { windows }.getOrNull().orEmpty()
      val activeFocusPkg =
        windowList
          .firstOrNull {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isFocused || it.isActive)
          }
          ?.let { runCatching { it.root?.packageName?.toString() }.getOrNull() }
      if (activeFocusPkg == packageName) {
        clearAosPieces()
        return@Runnable
      }

      val dm = resources.displayMetrics
      val prev = vm.uiState.value.aosPieces
      val detected =
        AosPiecesDetector.detectFromWindows(
          windows = windowList,
          aosPackageName = packageName,
          screenWidthPx = dm.widthPixels,
          screenHeightPx = dm.heightPixels,
          statusBarHeightPx = statusBarHeightPx(),
          navigationBarHeightPx = navigationBarHeightPx(),
          density = dm.density,
        )

      vm.updateAosPieces(detected)
      updatePiecesWindowVisibility()

      if (detected.isEmpty()) {
        piecesBackdrop.value = null
      } else if (isScroll) {
        schedulePiecesCapture(delayMs = 190L, minIntervalMs = 260L)
      } else if (forceCapture || detected != prev || piecesBackdrop.value == null) {
        schedulePiecesCapture(delayMs = 45L, minIntervalMs = 450L)
      }
    }
    piecesScanRunnable = r
    main.postDelayed(r, delayMs)
  }

  private fun schedulePiecesCapture(delayMs: Long, minIntervalMs: Long) {
    piecesCaptureRunnable?.let { main.removeCallbacks(it) }
    val r = Runnable {
      if (!::vm.isInitialized || !vm.uiState.value.aosPiecesEnabled || vm.uiState.value.aosPieces.isEmpty()) {
        return@Runnable
      }
      val now = SystemClock.uptimeMillis()
      if (now - lastPiecesCaptureMs < minIntervalMs) return@Runnable
      lastPiecesCaptureMs = now
      captureBackdropForPieces()
    }
    piecesCaptureRunnable = r
    main.postDelayed(r, delayMs)
  }

  private fun captureBackdropForPieces() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      piecesBackdrop.value = null
      return
    }
    val root = piecesRoot
    val wasVisible = root?.visibility == View.VISIBLE
    if (wasVisible) {
      // Briefly hide only the pieces window so the screenshot captures the clean external app.
      root.visibility = View.INVISIBLE
    }
    runCatching {
      takeScreenshot(
        Display.DEFAULT_DISPLAY,
        mainExecutor,
        object : TakeScreenshotCallback {
          override fun onSuccess(screenshot: ScreenshotResult) {
            val buffer = screenshot.hardwareBuffer
            val colorSpace = screenshot.colorSpace
            val safeBmp =
              runCatching {
                Bitmap.wrapHardwareBuffer(buffer, colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
              }.getOrNull()
            runCatching { buffer.close() }
            piecesBackdrop.value = safeBmp?.asImageBitmap()
            updatePiecesWindowVisibility()
          }

          override fun onFailure(errorCode: Int) {
            piecesBackdrop.value = null
            updatePiecesWindowVisibility()
          }
        },
      )
    }.onFailure {
      piecesBackdrop.value = null
      updatePiecesWindowVisibility()
    }
  }

  // ------------------------------------------------------------------------------------------
  // Backdrop & system shade helpers
  // ------------------------------------------------------------------------------------------

  private fun captureBackdrop() = captureBackdropInto(backdrop)

  private fun captureBackdropInto(target: MutableStateFlow<ImageBitmap?>) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      target.value = null
      return
    }
    runCatching {
      takeScreenshot(
        Display.DEFAULT_DISPLAY,
        mainExecutor,
        object : TakeScreenshotCallback {
          override fun onSuccess(screenshot: ScreenshotResult) {
            val buffer = screenshot.hardwareBuffer
            val colorSpace = screenshot.colorSpace
            val safeBmp =
              runCatching {
                Bitmap.wrapHardwareBuffer(buffer, colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
              }.getOrNull()
            runCatching { buffer.close() }
            target.value = safeBmp?.asImageBitmap()
          }

          override fun onFailure(errorCode: Int) {
            target.value = null
          }
        },
      )
    }.onFailure { target.value = null }
  }

  private fun dismissSystemShade() {
    val handled =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) }.getOrDefault(false)
      } else {
        false
      }
    if (!handled) {
      runCatching {
        val sbm = getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("collapsePanels").invoke(sbm)
      }
    }
  }

  private fun statusBarHeightPx(): Int {
    val id = resources.getIdentifier("status_bar_height", "dimen", "android")
    val dimenH = if (id > 0) resources.getDimensionPixelSize(id) else 0
    val metricsTop =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ::wm.isInitialized) {
        runCatching {
          wm.maximumWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(
              android.view.WindowInsets.Type.statusBars() or
                android.view.WindowInsets.Type.displayCutout(),
            )
            .top
        }.getOrDefault(0)
      } else {
        0
      }
    val h = maxOf(dimenH, metricsTop)
    return if (h > 0) h else dp(32)
  }

  private fun navigationBarHeightPx(): Int {
    val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
    return if (id > 0) resources.getDimensionPixelSize(id) else 0
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

  companion object {
    private const val SYSTEM_UI = "com.android.systemui"
    private val QS_MARKERS =
      listOf(
        "quick settings",
        "quicksettings",
        "quick panel",
        "quickpanel",
        "quick setting",
        "qspanel",
        "qs_frame",
        "statusbarexpanded",
      )
    private val NOTIF_MARKERS =
      listOf(
        "notification shade",
        "notificationshade",
        "notification panel",
        "notificationpanel",
      )
    private val IGNORED_SYSTEM_MARKERS =
      listOf(
        "volume",
        "power",
        "globalactions",
        "keyguard",
        "biometric",
        "bouncer",
        "screenshot",
        "clipboard",
        "camera",
        "lock",
        "aod",
        "doze",
      )
    private val VOLUME_DIALOG_MARKERS =
      listOf(
        "volumedialog",
        "volume_dialog",
        "volumepanel",
        "volume_panel",
        "volume_row",
        "volume_slider",
        "volume controls",
        "odi_captions",
      )
    private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
    private const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"
    private const val HIERARCHY_UNKNOWN = 0
    private const val HIERARCHY_SHADE = 1
    private const val HIERARCHY_IGNORE = 2
    private const val DRAG_DISTANCE_DP = 210
    private const val HIDE_DELAY_MS = 420L
    private const val HEADS_UP_HIDE_DELAY_MS = 320L
    private const val UNLOCK_COOLDOWN_MS = 3500L

    private const val BASE_PANEL_FLAGS =
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
    private const val PANEL_FLAGS_PASSIVE =
      BASE_PANEL_FLAGS or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    private const val PANEL_FLAGS_ACTIVE = BASE_PANEL_FLAGS

    @Volatile var instance: AosShadeService? = null
      private set

    fun isEnabled(context: Context): Boolean {
      val enabled =
        runCatching {
          Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
        }.getOrDefault(false)
      if (!enabled) return false
      val list =
        Settings.Secure.getString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
      val me = ComponentName(context, AosShadeService::class.java)
      return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun buildSettingsIntent(): Intent =
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
}
