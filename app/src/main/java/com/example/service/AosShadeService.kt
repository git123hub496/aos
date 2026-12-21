package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import android.widget.FrameLayout
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.state.LuminaViewModel
import com.example.ui.components.ControlCenterWindowContent
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * aOS system-wide Control Center.
 *
 * Why an accessibility service: it is the one kind of app that may put a window *above the system
 * status bar*. That lets aOS
 *   1. cover the right half of the status bar with its own touch strip, so a pull-down there opens
 *      the aOS Control Center instead of Android's quick settings, in any app;
 *   2. draw the Control Center over whatever app is running, with the screen contents behind it
 *      (via [takeScreenshot]) so the liquid glass can really show what is behind it;
 *   3. dismiss Android's own quick-settings panel if it opens anyway.
 *
 * The left half of the status bar is left alone: Android's notification shade works as usual.
 */
class AosShadeService : AccessibilityService() {

  private val main = Handler(Looper.getMainLooper())
  private val lifecycleOwner = OverlayLifecycleOwner()
  private lateinit var wm: WindowManager
  private lateinit var vm: LuminaViewModel

  private var strip: View? = null
  private var panelRoot: FrameLayout? = null
  private var panelParams: WindowManager.LayoutParams? = null

  private val backdrop = MutableStateFlow<ImageBitmap?>(null)
  private var panelOpen = false
  private var panelBasePackage: String? = null
  private var lastForegroundPackage: String? = null
  private var hideRunnable: Runnable? = null

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    wm = getSystemService(WINDOW_SERVICE) as WindowManager
    lifecycleOwner.create()
    vm = ViewModelProvider(lifecycleOwner.viewModelStore, ViewModelProvider.NewInstanceFactory())[
      LuminaViewModel::class.java]
    lifecycleOwner.resume()
    attachStrip()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (!::wm.isInitialized) return
    forceClosePanel()
    attachStrip()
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

  private fun teardown() {
    if (instance === this) instance = null
    hideRunnable?.let { main.removeCallbacks(it) }
    if (::wm.isInitialized) {
      strip?.let { runCatching { wm.removeViewImmediate(it) } }
      panelRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    }
    strip = null
    panelRoot = null
    backdrop.value = null
    lifecycleOwner.destroy()
  }

  // ------------------------------------------------------------------------------------------
  // Events
  // ------------------------------------------------------------------------------------------

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val pkg = event.packageName?.toString() ?: return

    if (pkg == SYSTEM_UI) {
      // If Android's own quick settings opened, replace it with aOS's.
      val label = event.text.joinToString(" ").lowercase()
      if (QS_MARKERS.any { label.contains(it) } && ::wm.isInitialized) {
        dismissSystemShade()
        if (!panelOpen) openPanelAnimated()
      }
      return
    }
    if (pkg == packageName && panelOpen) return

    lastForegroundPackage = pkg
    // The user moved to a different app (home, recents, notification tap...): get out of the way.
    if (panelOpen && pkg != panelBasePackage) closePanel()
  }

  // ------------------------------------------------------------------------------------------
  // Top-right edge strip (sits above the status bar)
  // ------------------------------------------------------------------------------------------

  private fun attachStrip() {
    strip?.let { runCatching { wm.removeViewImmediate(it) } }
    val dm = resources.displayMetrics
    val barH = statusBarHeightPx() + dp(6)
    val width = (dm.widthPixels * STRIP_WIDTH_FRACTION).toInt()

    val view = View(this)
    val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
    val dragDistance = dp(DRAG_DISTANCE_DP).toFloat()
    var downY = 0f
    var dragging = false
    var velocity: VelocityTracker? = null

    view.setOnTouchListener { _, e ->
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downY = e.rawY
          dragging = false
          velocity?.recycle()
          velocity = VelocityTracker.obtain().also { it.addMovement(e) }
          // Start the screenshot now so it is ready by the time the finger has travelled.
          if (!panelOpen) captureBackdrop()
          true
        }
        MotionEvent.ACTION_MOVE -> {
          velocity?.addMovement(e)
          val dy = e.rawY - downY
          if (!dragging && dy > touchSlop) {
            dragging = true
            beginDrag()
          }
          if (dragging) vm.setControlShadeProgress((dy / dragDistance).coerceIn(0f, 1f))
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
            val open = e.actionMasked == MotionEvent.ACTION_UP && (p > 0.22f || vy > 900f)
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
        width,
        barH,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = 0
        y = 0
      }
    strip = view
    runCatching { wm.addView(view, params) }
  }

  // ------------------------------------------------------------------------------------------
  // Panel window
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
    params.flags = if (interactive) PANEL_FLAGS_ACTIVE else PANEL_FLAGS_PASSIVE
    runCatching { wm.updateViewLayout(root, params) }
  }

  private fun beginDrag() {
    hideRunnable?.let { main.removeCallbacks(it) }
    ensurePanel()
    panelBasePackage = lastForegroundPackage
    vm.initializeShadeData(this)
    vm.setShadeDragging(true)
    panelRoot?.visibility = View.VISIBLE
    // The finger that started the drag stays with the strip window; the panel is passive until
    // the user lets go.
    setPanelInteractive(false)
  }

  private fun endDrag(open: Boolean) {
    vm.setShadeDragging(false)
    if (open) {
      panelOpen = true
      vm.setControlShadeProgress(1f)
      dismissSystemShade()
      setPanelInteractive(true)
    } else {
      closePanel()
    }
  }

  private fun openPanelAnimated() {
    if (panelOpen) return
    ensurePanel()
    panelBasePackage = lastForegroundPackage
    captureBackdrop()
    vm.initializeShadeData(this)
    vm.setShadeDragging(false)
    vm.setControlShadeProgress(0.001f)
    panelRoot?.visibility = View.VISIBLE
    panelOpen = true
    main.post {
      vm.setControlShadeProgress(1f)
      setPanelInteractive(true)
    }
  }

  fun closePanel() {
    panelOpen = false
    vm.setShadeDragging(false)
    vm.setControlShadeProgress(0f)
    setPanelInteractive(false)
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

  private fun forceClosePanel() {
    panelOpen = false
    panelRoot?.let { runCatching { wm.removeViewImmediate(it) } }
    panelRoot = null
    panelParams = null
    backdrop.value = null
  }

  // ------------------------------------------------------------------------------------------
  // Backdrop + system shade helpers
  // ------------------------------------------------------------------------------------------

  /** Grabs what is on screen right now so the glass can show (and blur) what is behind it. */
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

  /** Collapses Android's own notification / quick-settings shade if it is showing. */
  private fun dismissSystemShade() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
    } else {
      runCatching {
        val sbm = getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("collapsePanels").invoke(sbm)
      }
    }
  }

  private fun statusBarHeightPx(): Int {
    val id = resources.getIdentifier("status_bar_height", "dimen", "android")
    val h = if (id > 0) resources.getDimensionPixelSize(id) else 0
    return if (h > 0) h else dp(28)
  }

  private fun navigationBarHeightPx(): Int {
    val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
    return if (id > 0) resources.getDimensionPixelSize(id) else 0
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

  companion object {
    private const val SYSTEM_UI = "com.android.systemui"
    private val QS_MARKERS = listOf("quick settings", "quick panel", "quick setting")
    private const val STRIP_WIDTH_FRACTION = 0.45f
    private const val DRAG_DISTANCE_DP = 220
    private const val HIDE_DELAY_MS = 420L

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
