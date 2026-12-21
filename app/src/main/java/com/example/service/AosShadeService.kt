package com.example.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.Gravity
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
import com.example.media.NotificationMonitor
import com.example.state.LuminaViewModel
import com.example.ui.components.ControlCenterWindowContent
import com.example.ui.components.HeadsUpWindowContent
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

  private val backdrop = MutableStateFlow<ImageBitmap?>(null)
  private var panelOpen = false
  private var panelOpenedAtMs: Long = 0L
  private var panelBasePackage: String? = null
  private var lastForegroundPackage: String? = null
  private var hideRunnable: Runnable? = null
  private var dragReleaseRunnable: Runnable? = null
  private val dismissFollowupRunnables = mutableListOf<Runnable>()
  private var lastStripTouchMs: Long = 0L
  private var lastSystemDismissMs: Long = 0L

  private var wasKeyguardLocked: Boolean = false
  private var lastKeyguardLockedMs: Long = 0L
  private var lastUnlockMs: Long = 0L
  private var receiverRegistered: Boolean = false

  private val screenStateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            wasKeyguardLocked = true
            lastKeyguardLockedMs = SystemClock.uptimeMillis()
            lastStripTouchMs = 0L
            closePanelImmediate()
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

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    wm = getSystemService(WINDOW_SERVICE) as WindowManager
    lifecycleOwner.create()
    vm = ViewModelProvider(lifecycleOwner.viewModelStore, ViewModelProvider.NewInstanceFactory())[
      LuminaViewModel::class.java]
    lifecycleOwner.resume()
    vm.startMediaMonitor(this)
    registerScreenReceiver()
    attachTopStrip()
    ensureHeadsUpWindow()
    observeHeadsUpVisibility()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (!::wm.isInitialized) return
    forceClosePanel()
    attachTopStrip()
    reattachHeadsUpWindow()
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
  }

  private fun teardown() {
    if (instance === this) instance = null
    if (receiverRegistered) {
      runCatching { unregisterReceiver(screenStateReceiver) }
      receiverRegistered = false
    }
    hideRunnable?.let { main.removeCallbacks(it) }
    dragReleaseRunnable?.let { main.removeCallbacks(it) }
    clearDismissFollowups()
    headsUpHideRunnable?.let { main.removeCallbacks(it) }
    if (::wm.isInitialized) {
      topStrip?.let { runCatching { wm.removeViewImmediate(it) } }
      panelRoot?.let { runCatching { wm.removeViewImmediate(it) } }
      headsUpRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    }
    topStrip = null
    panelRoot = null
    panelParams = null
    headsUpRoot = null
    backdrop.value = null
    lifecycleOwner.destroy()
  }

  // ------------------------------------------------------------------------------------------
  // Events
  // ------------------------------------------------------------------------------------------

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null || !::wm.isInitialized) return
    val type = event.eventType
    if (
      type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
      type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      return
    }

    val now = SystemClock.uptimeMillis()
    if (!isScreenInteractive()) {
      wasKeyguardLocked = true
      lastKeyguardLockedMs = now
      if (panelOpen) closePanelImmediate()
      return
    }

    if (isKeyguardLocked()) {
      wasKeyguardLocked = true
      lastKeyguardLockedMs = now
      if (panelOpen) closePanelImmediate()
      return
    }

    // Just transitioned out of lockscreen: record unlock cooldown and never auto-open the shade.
    if (wasKeyguardLocked) {
      wasKeyguardLocked = false
      lastUnlockMs = now
      if (panelOpen) closePanelImmediate()
      return
    }

    val inUnlockCooldown =
      (now - lastUnlockMs) < UNLOCK_COOLDOWN_MS ||
        (now - lastKeyguardLockedMs) < UNLOCK_COOLDOWN_MS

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
    lastForegroundPackage = pkg
    if (panelOpen) {
      val sinceOpen = now - panelOpenedAtMs
      if (sinceOpen < 650L && panelBasePackage == null) {
        panelBasePackage = pkg
      } else if (sinceOpen >= 650L && panelBasePackage != null && pkg != panelBasePackage) {
        closePanel()
      }
    }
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
    return pkg?.takeIf { it != SYSTEM_UI && it != packageName } ?: lastForegroundPackage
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
  // Backdrop + system shade helpers
  // ------------------------------------------------------------------------------------------

  private fun captureBackdrop() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      backdrop.value = null
      return
    }
    runCatching {
      takeScreenshot(
        Display.DEFAULT_DISPLAY,
        mainExecutor,
        object : TakeScreenshotCallback {
          override fun onSuccess(screenshot: ScreenshotResult) {
            val buffer = screenshot.hardwareBuffer
            val bmp = runCatching { Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace) }.getOrNull()
            runCatching { buffer.close() }
            backdrop.value = bmp?.asImageBitmap()
          }

          override fun onFailure(errorCode: Int) {
            backdrop.value = null
          }
        },
      )
    }.onFailure { backdrop.value = null }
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
