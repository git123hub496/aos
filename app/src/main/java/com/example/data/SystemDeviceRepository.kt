package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.UiModeManager
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.CalendarContract
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect as ComposeRect
import com.example.ui.glass.WallpaperPreset
import androidx.core.content.ContextCompat
import com.example.model.AppCategory
import com.example.model.BluetoothStatusInfo
import com.example.model.CalendarAgendaSnapshot
import com.example.model.CalendarDayScope
import com.example.model.CalendarEvent
import com.example.model.CustomWallpaperEntry
import com.example.model.FolderData
import com.example.model.HardwareButtonEdge
import com.example.model.HardwareButtonProfile
import com.example.model.IconSizePreset
import com.example.model.IconStyleMode
import com.example.model.IconTintOption
import com.example.model.InstalledApp
import com.example.model.WeatherTelemetry
import com.example.model.WidgetSpan
import com.example.model.WidgetType
import com.example.model.WifiStatusInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

object SystemDeviceRepository {

  private const val PREFS_NAME = "aos_launcher_prefs"
  private const val KEY_WALLPAPER_PRESET = "wallpaper_preset"
  private const val KEY_MIDNIGHT_MODE = "midnight_mode"
  private const val KEY_EDGE_OVERLAY = "edge_overlay_enabled"
  private const val KEY_ICON_STYLE = "icon_style_mode"
  private const val KEY_ICON_TINT = "icon_tint_option"
  private const val KEY_ICON_SIZE = "icon_size_preset"
  private const val KEY_GLASS_BLUR_DP = "glass_blur_dp"
  private const val KEY_PLAIN_SURFACE = "plain_surface_mode"
  private const val KEY_WALLPAPER_BLUR_DP = "wallpaper_blur_dp"
  private const val KEY_WALLPAPER_DIM = "wallpaper_dim_amount"
  private const val KEY_WALLPAPER_PARALLAX = "wallpaper_parallax"
  private const val KEY_SHOW_HOME_LABELS = "show_home_labels"
  private const val KEY_VISIBLE_WIDGETS = "visible_widgets"
  private const val KEY_ACTIVE_CUSTOM_WALLPAPER_ID = "active_custom_wallpaper_id"
  private const val CUSTOM_WALLPAPER_FILE = "custom_wallpaper.jpg"
  private const val WALLPAPER_GALLERY_DIR = "wallpapers"
  private const val KEY_DEVICE_WALLPAPER_SYNCED = "device_wallpaper_synced"
  private const val KEY_ORDER_PREFIX = "order_"
  private const val KEY_SAVED_FOLDERS = "saved_folders_json"
  private const val KEY_WIDGET_SPANS = "widget_spans"
  private const val KEY_HW_BUTTON_PROFILE = "hw_button_profile"
  private const val KEY_HW_CUSTOM_VOLUME_Y = "hw_custom_volume_y"
  private const val KEY_HW_CUSTOM_POWER_Y = "hw_custom_power_y"
  private const val KEY_HW_VOLUME_EDGE = "hw_volume_edge"
  private const val KEY_HW_POWER_EDGE = "hw_power_edge"
  private const val KEY_CUSTOM_BACK_GESTURE = "custom_back_gesture_enabled"
  private const val KEY_AOS_PIECES_ENABLED = "aos_pieces_enabled"

  @Volatile private var lastProgrammaticVolumeWriteMs: Long = 0L

  private val essentialKeywords =
    listOf(
      "phone", "dialer",
      "chrome", "browser",
      "message", "messaging", "sms",
      "music", "youtube music", "spotify",
      "camera", "photos", "gallery", "calendar",
      "gmail", "mail", "maps", "clock",
      "notes", "keep", "files", "settings",
      "calculator", "contacts", "play store", "weather", "wallet",
    )

  fun hasLocationPermission(context: Context): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasCalendarPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
      PackageManager.PERMISSION_GRANTED

  fun canWriteSystemSettings(context: Context): Boolean =
    Settings.System.canWrite(context)

  fun canDrawOverlays(context: Context): Boolean =
    Settings.canDrawOverlays(context)

  fun savePrefs(
    context: Context,
    wallpaperPreset: String? = null,
    isMidnight: Boolean? = null,
    edgeOverlayEnabled: Boolean? = null,
    iconStyle: IconStyleMode? = null,
    iconTint: IconTintOption? = null,
    iconSize: IconSizePreset? = null,
    glassBlurDp: Float? = null,
    plainSurfaceMode: Boolean? = null,
    wallpaperBlurDp: Float? = null,
    wallpaperDimAmount: Float? = null,
    wallpaperParallax: Boolean? = null,
    showHomeLabels: Boolean? = null,
    visibleWidgets: Set<WidgetType>? = null,
    activeCustomWallpaperId: String? = null,
  ) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().apply {
      wallpaperPreset?.let { putString(KEY_WALLPAPER_PRESET, it) }
      isMidnight?.let { putBoolean(KEY_MIDNIGHT_MODE, it) }
      edgeOverlayEnabled?.let { putBoolean(KEY_EDGE_OVERLAY, it) }
      iconStyle?.let { putString(KEY_ICON_STYLE, it.name) }
      iconTint?.let { putString(KEY_ICON_TINT, it.name) }
      iconSize?.let { putString(KEY_ICON_SIZE, it.name) }
      glassBlurDp?.let { putFloat(KEY_GLASS_BLUR_DP, it) }
      plainSurfaceMode?.let { putBoolean(KEY_PLAIN_SURFACE, it) }
      wallpaperBlurDp?.let { putFloat(KEY_WALLPAPER_BLUR_DP, it) }
      wallpaperDimAmount?.let { putFloat(KEY_WALLPAPER_DIM, it) }
      wallpaperParallax?.let { putBoolean(KEY_WALLPAPER_PARALLAX, it) }
      showHomeLabels?.let { putBoolean(KEY_SHOW_HOME_LABELS, it) }
      visibleWidgets?.let { set -> putString(KEY_VISIBLE_WIDGETS, set.joinToString(",") { it.name }) }
      activeCustomWallpaperId?.let { putString(KEY_ACTIVE_CUSTOM_WALLPAPER_ID, it) }
      apply()
    }
  }

  fun readIconStyle(context: Context): IconStyleMode {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ICON_STYLE, null)
    return IconStyleMode.entries.firstOrNull { it.name == raw } ?: IconStyleMode.DEFAULT
  }

  fun readIconTint(context: Context): IconTintOption {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ICON_TINT, null)
    return IconTintOption.entries.firstOrNull { it.name == raw } ?: IconTintOption.ORIGINAL
  }

  fun readIconSize(context: Context): IconSizePreset {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ICON_SIZE, null)
    return IconSizePreset.entries.firstOrNull { it.name == raw } ?: IconSizePreset.STANDARD
  }

  fun readGlassBlurDp(context: Context): Float =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getFloat(KEY_GLASS_BLUR_DP, 28f)

  fun readPlainSurfaceMode(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_PLAIN_SURFACE, false)

  fun readWallpaperBlurDp(context: Context): Float =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getFloat(KEY_WALLPAPER_BLUR_DP, 0f)

  fun readWallpaperDimAmount(context: Context): Float =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getFloat(KEY_WALLPAPER_DIM, 0f)

  fun readWallpaperParallax(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_WALLPAPER_PARALLAX, true)

  fun readShowHomeLabels(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_HOME_LABELS, true)

  fun readVisibleWidgets(context: Context): Set<WidgetType> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_VISIBLE_WIDGETS, null)
      ?: return setOf(WidgetType.WEATHER, WidgetType.CALENDAR)
    return raw.split(',').mapNotNull { name -> WidgetType.entries.firstOrNull { it.name == name } }.toSet()
  }

  fun readActiveCustomWallpaperId(context: Context): String? =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_ACTIVE_CUSTOM_WALLPAPER_ID, null)

  // ---- Persisted ordering (home pages, widgets, App Library categories) ----

  fun hasSavedOrder(context: Context, name: String): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .contains(KEY_ORDER_PREFIX + name)

  fun saveOrder(context: Context, name: String, ids: List<String>) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_ORDER_PREFIX + name, ids.joinToString("\u001F"))
      .apply()
  }

  fun readOrder(context: Context, name: String): List<String> =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_ORDER_PREFIX + name, null)
      ?.split("\u001F")
      ?.filter { it.isNotEmpty() }
      .orEmpty()

  fun saveFolders(context: Context, folders: List<FolderData>) {
    val arr = JSONArray()
    folders.forEach { folder ->
      val appArr = JSONArray()
      folder.apps.forEach { appArr.put(it.id) }
      arr.put(
        JSONObject().apply {
          put("id", folder.id)
          put("title", folder.title)
          put("apps", appArr)
        },
      )
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_SAVED_FOLDERS, arr.toString())
      .apply()
  }

  fun loadSavedFolders(context: Context, installedApps: List<InstalledApp>): List<FolderData> {
    val raw =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_SAVED_FOLDERS, null) ?: return emptyList()
    val byId = installedApps.associateBy { it.id }
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val id = obj.optString("id", "").ifEmpty { continue }
          val title = obj.optString("title", "Folder")
          val appsJson = obj.optJSONArray("apps") ?: JSONArray()
          val folderApps =
            buildList {
              for (j in 0 until appsJson.length()) {
                byId[appsJson.optString(j)]?.let { add(it) }
              }
            }
          add(FolderData(id = id, title = title, apps = folderApps))
        }
      }
    }.getOrDefault(emptyList())
  }

  // ---- Widget size (span) overrides ----

  fun saveWidgetSpans(context: Context, spans: Map<String, Int>) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_WIDGET_SPANS, spans.entries.joinToString(",") { "${it.key}:${it.value}" })
      .apply()
  }

  fun readWidgetSpans(context: Context): Map<String, Int> {
    val raw =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_WIDGET_SPANS, null) ?: return emptyMap()
    return raw.split(',').mapNotNull { entry ->
      val parts = entry.split(':')
      if (parts.size == 2) parts[1].toIntOrNull()?.let { span -> parts[0] to span } else null
    }.toMap()
  }

  fun saveWidgetSizes(context: Context, sizes: Map<String, WidgetSpan>) {
    val encoded =
      sizes.mapValues { (_, s) ->
        (s.cols.coerceIn(1, 8) * 100) + s.rows.coerceIn(1, 3)
      }
    saveWidgetSpans(context, encoded)
  }

  fun readWidgetSizes(context: Context): Map<String, WidgetSpan> =
    readWidgetSpans(context).mapValues { (key, packed) ->
      if (packed >= 100) {
        WidgetSpan(
          cols = (packed / 100).coerceIn(1, 8),
          rows = (packed % 100).coerceIn(1, 3),
        )
      } else {
        val defaultRows =
          if (key == "w_MUSIC") 1 else 2
        WidgetSpan(cols = packed.coerceIn(1, 8), rows = defaultRows)
      }
    }

  // ---- Hardware button placement & multi-stream volume helpers ----

  fun detectDefaultHardwareButtonProfile(): HardwareButtonProfile {
    val mfg = (Build.MANUFACTURER ?: "").lowercase(Locale.US)
    val brand = (Build.BRAND ?: "").lowercase(Locale.US)
    val model = (Build.MODEL ?: "").lowercase(Locale.US)
    val combined = "$mfg $brand $model"
    return when {
      combined.contains("google") || combined.contains("pixel") -> HardwareButtonProfile.POWER_ABOVE_VOLUME
      combined.contains("oneplus") ||
        combined.contains("oppo") ||
        combined.contains("realme") ||
        combined.contains("nothing") -> HardwareButtonProfile.LEFT_VOLUME_RIGHT_POWER
      else -> HardwareButtonProfile.VOLUME_ABOVE_POWER
    }
  }

  fun readHardwareButtonProfile(context: Context): HardwareButtonProfile {
    val raw =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_HW_BUTTON_PROFILE, null)
    return HardwareButtonProfile.entries.firstOrNull { it.name == raw }
      ?: detectDefaultHardwareButtonProfile()
  }

  fun saveHardwareButtonProfile(context: Context, profile: HardwareButtonProfile) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_HW_BUTTON_PROFILE, profile.name)
      .putString(KEY_HW_VOLUME_EDGE, profile.volumeEdge.name)
      .putString(KEY_HW_POWER_EDGE, profile.powerEdge.name)
      .putFloat(KEY_HW_CUSTOM_VOLUME_Y, profile.volumeCenterFraction)
      .putFloat(KEY_HW_CUSTOM_POWER_Y, profile.powerCenterFraction)
      .apply()
  }

  fun readVolumeButtonEdge(context: Context): HardwareButtonEdge {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_HW_VOLUME_EDGE, null)
    return HardwareButtonEdge.entries.firstOrNull { it.name == raw }
      ?: readHardwareButtonProfile(context).volumeEdge
  }

  fun readPowerButtonEdge(context: Context): HardwareButtonEdge {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_HW_POWER_EDGE, null)
    return HardwareButtonEdge.entries.firstOrNull { it.name == raw }
      ?: readHardwareButtonProfile(context).powerEdge
  }

  fun saveHardwareButtonEdges(
    context: Context,
    volumeEdge: HardwareButtonEdge,
    powerEdge: HardwareButtonEdge,
  ) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_HW_VOLUME_EDGE, volumeEdge.name)
      .putString(KEY_HW_POWER_EDGE, powerEdge.name)
      .apply()
  }

  fun readVolumeButtonYFraction(context: Context): Float {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val profile = readHardwareButtonProfile(context)
    return prefs.getFloat(KEY_HW_CUSTOM_VOLUME_Y, profile.volumeCenterFraction).coerceIn(0.10f, 0.88f)
  }

  fun readPowerButtonYFraction(context: Context): Float {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val profile = readHardwareButtonProfile(context)
    return prefs.getFloat(KEY_HW_CUSTOM_POWER_Y, profile.powerCenterFraction).coerceIn(0.10f, 0.88f)
  }

  fun saveHardwareButtonYFractions(context: Context, volumeY: Float, powerY: Float) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putFloat(KEY_HW_CUSTOM_VOLUME_Y, volumeY.coerceIn(0.10f, 0.88f))
      .putFloat(KEY_HW_CUSTOM_POWER_Y, powerY.coerceIn(0.10f, 0.88f))
      .apply()
  }

  fun readCustomBackGestureEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_CUSTOM_BACK_GESTURE, true)

  fun saveCustomBackGestureEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_CUSTOM_BACK_GESTURE, enabled)
      .apply()
  }

  fun readAosPiecesEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_AOS_PIECES_ENABLED, false)

  fun saveAosPiecesEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_AOS_PIECES_ENABLED, enabled)
      .apply()
  }

  /**
   * Returns true only when Android is using Gesture Navigation (mode == 2, pill bar visible),
   * and false when using 3-button ("3 dots") or 2-button navigation (mode == 0 or 1).
   */
  fun isGestureNavigationActive(context: Context): Boolean {
    val secureMode =
      runCatching {
        Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1)
      }.getOrDefault(-1)
    if (secureMode >= 0) {
      return secureMode == 2
    }
    val resId = context.resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
    val resMode =
      if (resId > 0) runCatching { context.resources.getInteger(resId) }.getOrDefault(0) else 0
    return resMode == 2
  }

  fun hasPhysicalVolumeHardwareKeys(): Boolean {
    return runCatching {
      android.view.KeyCharacterMap.deviceHasKey(KeyEvent.KEYCODE_VOLUME_UP) ||
        android.view.KeyCharacterMap.deviceHasKey(KeyEvent.KEYCODE_VOLUME_DOWN)
    }.getOrDefault(true)
  }

  fun markProgrammaticVolumeWrite() {
    lastProgrammaticVolumeWriteMs = System.currentTimeMillis()
  }

  fun isRecentProgrammaticVolumeWrite(windowMs: Long = 450L): Boolean =
    (System.currentTimeMillis() - lastProgrammaticVolumeWriteMs) in 0L until windowMs

  fun getActiveVolumeStream(context: Context): Int {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return AudioManager.STREAM_MUSIC
    return when (audio.mode) {
      AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
      AudioManager.MODE_RINGTONE -> AudioManager.STREAM_RING
      else -> AudioManager.STREAM_MUSIC
    }
  }

  fun getStreamVolumeNormalized(context: Context, streamType: Int): Float {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.7f
    val max = audio.getStreamMaxVolume(streamType).coerceAtLeast(1)
    val cur = audio.getStreamVolume(streamType)
    return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
  }

  fun setStreamVolumeNormalized(context: Context, streamType: Int, normalized: Float) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = audio.getStreamMaxVolume(streamType).coerceAtLeast(1)
    val target = (normalized.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
    markProgrammaticVolumeWrite()
    runCatching { audio.setStreamVolume(streamType, target, 0) }
  }

  fun stepStreamVolume(context: Context, streamType: Int, delta: Int): Float {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.65f
    val max = audio.getStreamMaxVolume(streamType).coerceAtLeast(1)
    val cur = audio.getStreamVolume(streamType)
    val target = (cur + delta).coerceIn(0, max)
    val direction =
      when {
        delta > 0 -> AudioManager.ADJUST_RAISE
        delta < 0 -> AudioManager.ADJUST_LOWER
        else -> AudioManager.ADJUST_SAME
      }
    markProgrammaticVolumeWrite()
    runCatching { audio.adjustStreamVolume(streamType, direction, 0) }
    if (audio.getStreamVolume(streamType) == cur && target != cur) {
      runCatching { audio.setStreamVolume(streamType, target, 0) }
    }
    return getStreamVolumeNormalized(context, streamType)
  }

  fun openEmergencyDialer(context: Context): Boolean {
    val candidates =
      listOf(
        Intent("com.android.phone.EmergencyDialer.DIAL"),
        Intent(Intent.ACTION_DIAL),
      )
    return launchFirstResolvable(context, candidates)
  }

  // ---- Device wallpaper ----

  fun isDeviceWallpaperSynced(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_DEVICE_WALLPAPER_SYNCED, false)

  fun markDeviceWallpaperSynced(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit().putBoolean(KEY_DEVICE_WALLPAPER_SYNCED, true).apply()
  }

  /**
   * Pushes the chosen aOS wallpaper to the device (home + lock screen) so it is a real system
   * wallpaper and not just something painted inside the launcher.
   */
  suspend fun applyWallpaperToDevice(
    context: Context,
    preset: WallpaperPreset,
    custom: ImageBitmap?,
    blurDp: Float = 0f,
    dimAmount: Float = 0f,
  ): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        val wm = WallpaperManager.getInstance(context)
        if (!wm.isWallpaperSupported) return@runCatching false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !wm.isSetWallpaperAllowed) {
          return@runCatching false
        }
        val dm = context.resources.displayMetrics
        val longSide = max(dm.widthPixels, dm.heightPixels).toFloat()
        val cap = if (longSide > 2400f) 2400f / longSide else 1f
        val w = (dm.widthPixels * cap).roundToInt().coerceAtLeast(2)
        val h = (dm.heightPixels * cap).roundToInt().coerceAtLeast(2)
        val bmp = renderWallpaperBitmap(context, preset, custom, w, h, blurDp, dimAmount)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        } else {
          @Suppress("DEPRECATION")
          wm.setBitmap(bmp)
        }
        true
      }.getOrDefault(false)
    }

  /** Renders a preset (or the picked photo) to exactly [w] x [h], centre-cropped with optional blur & dim. */
  private fun renderWallpaperBitmap(
    context: Context,
    preset: WallpaperPreset,
    custom: ImageBitmap?,
    w: Int,
    h: Int,
    blurDp: Float,
    dimAmount: Float,
  ): Bitmap {
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)

    fun drawCentreCropped(src: Bitmap) {
      val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
      val sw = (w / scale).roundToInt().coerceAtMost(src.width)
      val sh = (h / scale).roundToInt().coerceAtMost(src.height)
      val sx = ((src.width - sw) / 2).coerceAtLeast(0)
      val sy = ((src.height - sh) / 2).coerceAtLeast(0)
      canvas.drawBitmap(
        src,
        android.graphics.Rect(sx, sy, sx + sw, sy + sh),
        android.graphics.Rect(0, 0, w, h),
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
      )
    }

    when {
      preset == WallpaperPreset.CUSTOM_PHOTO && custom != null ->
        drawCentreCropped(custom.asAndroidBitmap())
      preset == WallpaperPreset.SPATIAL_GLASS -> {
        val src =
          BitmapFactory.decodeResource(context.resources, com.example.R.drawable.aos_wallpaper)
        if (src != null) drawCentreCropped(src)
      }
      else -> {
        val colors = preset.gradientColors.map { it.toArgb() }.toIntArray()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors, null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        val c0 = preset.gradientColors.first().copy(alpha = 0.72f).toArgb()
        val c1 = preset.gradientColors[1].copy(alpha = 0.68f).toArgb()
        paint.shader = RadialGradient(w * 0.22f, h * 0.25f, w * 0.85f, c0, AndroidColor.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = RadialGradient(w * 0.82f, h * 0.74f, w * 0.90f, c1, AndroidColor.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
      }
    }

    val blurred =
      if (blurDp > 1f) {
        val factor = (1f + blurDp * 0.45f).coerceIn(2f, 20f)
        val tinyW = (w / factor).roundToInt().coerceAtLeast(16)
        val tinyH = (h / factor).roundToInt().coerceAtLeast(16)
        val down = Bitmap.createScaledBitmap(out, tinyW, tinyH, true)
        Bitmap.createScaledBitmap(down, w, h, true)
      } else {
        out
      }

    if (dimAmount > 0.01f) {
      val c = Canvas(blurred)
      val alpha = (dimAmount.coerceIn(0f, 0.75f) * 255f).roundToInt()
      c.drawColor(AndroidColor.argb(alpha, 9, 12, 20))
    }
    return blurred
  }

  fun readSavedWallpaperPreset(context: Context): String? =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_WALLPAPER_PRESET, null)

  fun readSavedMidnightMode(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_MIDNIGHT_MODE, false)

  fun readSavedEdgeOverlayEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_EDGE_OVERLAY, false)

  suspend fun savePickedWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? =
    saveWallpaperEntryFromUri(context, uri)?.bitmap

  suspend fun saveWallpaperEntryFromUri(context: Context, uri: Uri): CustomWallpaperEntry? =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
          val raw = BitmapFactory.decodeStream(input) ?: return@withContext null
          val maxDim = 2160
          val scale =
            if (raw.width > maxDim || raw.height > maxDim) {
              maxDim.toFloat() / max(raw.width, raw.height).toFloat()
            } else {
              1f
            }
          val scaled =
            if (scale < 1f) {
              Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).roundToInt().coerceAtLeast(1),
                (raw.height * scale).roundToInt().coerceAtLeast(1),
                true,
              )
            } else {
              raw
            }
          val galleryDir = File(context.filesDir, WALLPAPER_GALLERY_DIR).apply { mkdirs() }
          val ts = System.currentTimeMillis()
          val entryId = "wp_$ts"
          val galleryFile = File(galleryDir, "$entryId.jpg")
          FileOutputStream(galleryFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
          }
          val legacyFile = File(context.filesDir, CUSTOM_WALLPAPER_FILE)
          FileOutputStream(legacyFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
          }
          CustomWallpaperEntry(
            id = entryId,
            filePath = galleryFile.absolutePath,
            bitmap = scaled.asImageBitmap(),
            addedAtMillis = ts,
          )
        }
      }.getOrNull()
    }

  suspend fun loadCustomWallpaperGallery(context: Context): List<CustomWallpaperEntry> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.filesDir, WALLPAPER_GALLERY_DIR)
        if (!dir.exists()) return@runCatching emptyList()
        dir.listFiles { f -> f.isFile && (f.name.endsWith(".jpg") || f.name.endsWith(".png")) }
          .orEmpty()
          .sortedByDescending { it.lastModified() }
          .mapNotNull { file ->
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@mapNotNull null
            CustomWallpaperEntry(
              id = file.nameWithoutExtension,
              filePath = file.absolutePath,
              bitmap = bmp.asImageBitmap(),
              addedAtMillis = file.lastModified(),
            )
          }
      }.getOrDefault(emptyList())
    }

  suspend fun loadWallpaperEntryFullBitmap(filePath: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
      runCatching { BitmapFactory.decodeFile(filePath)?.asImageBitmap() }.getOrNull()
    }

  suspend fun deleteCustomWallpaperEntry(context: Context, entry: CustomWallpaperEntry) {
    withContext(Dispatchers.IO) {
      runCatching { File(entry.filePath).delete() }
    }
  }

  suspend fun loadSavedCustomWallpaper(context: Context): ImageBitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
        val activeId = readActiveCustomWallpaperId(context)
        if (activeId != null) {
          val activeFile = File(File(context.filesDir, WALLPAPER_GALLERY_DIR), "$activeId.jpg")
          if (activeFile.exists()) {
            return@runCatching BitmapFactory.decodeFile(activeFile.absolutePath)?.asImageBitmap()
          }
        }
        val file = File(context.filesDir, CUSTOM_WALLPAPER_FILE)
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
      }.getOrNull()
    }

  suspend fun loadInstalledApps(context: Context): List<InstalledApp> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val mainIntent =
        Intent(Intent.ACTION_MAIN, null).apply {
          addCategory(Intent.CATEGORY_LAUNCHER)
        }
      val resolved: List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(mainIntent, 0)
        }

      val selfPkg = context.packageName
      val discovered =
        resolved
          .filter { it.activityInfo != null && it.activityInfo.packageName != selfPkg }
          .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
          .map { info ->
            val pkg = info.activityInfo.packageName
            val act = info.activityInfo.name
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val drawable = runCatching { info.loadIcon(pm) }.getOrNull()
            val (bmp, backingColor, dominant) =
              if (drawable != null) renderFullBleedIcon(drawable, 160)
              else Triple(null, Color.White, Color(0xFF38BDF8))
            val category = inferCategory(info.activityInfo.applicationInfo, pkg, label)
            val lower = "$label $pkg".lowercase(Locale.US)
            val essential = essentialKeywords.any { lower.contains(it) }
            InstalledApp(
              id = "$pkg/$act",
              packageName = pkg,
              activityName = act,
              title = label,
              icon = bmp?.asImageBitmap(),
              category = category,
              dominantColor = dominant,
              iconBgColor = backingColor,
              isEssential = essential,
            )
          }

      sortAppsForHome(discovered)
    }

  private fun sortAppsForHome(apps: List<InstalledApp>): List<InstalledApp> =
    apps.sortedWith(
      compareBy<InstalledApp> { app ->
        val lower = "${app.title} ${app.packageName}".lowercase(Locale.US)
        val idx = essentialKeywords.indexOfFirst { lower.contains(it) }
        if (idx >= 0) idx else essentialKeywords.size + 1
      }.thenBy { it.title.lowercase(Locale.US) },
    )

  /**
   * Renders adaptive icons full-bleed (bypassing OEM circle masks) and fills transparent
   * icon edges with pure white (or the surrounding icon color) so icons never show clear patches.
   */
  private fun renderFullBleedIcon(
    drawable: Drawable,
    targetSize: Int,
  ): Triple<Bitmap?, Color, Color> {
    val rawBmp = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val rawCanvas = Canvas(rawBmp)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
      val bleed = (targetSize * 0.20f).roundToInt()
      drawable.background?.let { bg ->
        bg.setBounds(-bleed, -bleed, targetSize + bleed, targetSize + bleed)
        bg.draw(rawCanvas)
      }
      drawable.foreground?.let { fg ->
        fg.setBounds(-bleed, -bleed, targetSize + bleed, targetSize + bleed)
        fg.draw(rawCanvas)
      }
    } else {
      drawable.setBounds(0, 0, targetSize, targetSize)
      drawable.draw(rawCanvas)
    }

    val perimeterColorInt = sampleOpaquePerimeterColor(rawBmp)
    val dominant = sampleDominantColor(rawBmp)
    val backingColorInt =
      if (perimeterColorInt != null) {
        perimeterColorInt
      } else if (isMostlyBrightWhite(rawBmp)) {
        android.graphics.Color.rgb(
          (dominant.red * 255f).roundToInt().coerceIn(30, 210),
          (dominant.green * 255f).roundToInt().coerceIn(30, 210),
          (dominant.blue * 255f).roundToInt().coerceIn(30, 210),
        )
      } else {
        android.graphics.Color.WHITE
      }

    val finalBmp = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val finalCanvas = Canvas(finalBmp)
    finalCanvas.drawColor(backingColorInt)
    finalCanvas.drawBitmap(rawBmp, 0f, 0f, null)

    return Triple(finalBmp, Color(backingColorInt), dominant)
  }

  private fun sampleOpaquePerimeterColor(bitmap: Bitmap): Int? {
    val w = bitmap.width
    val h = bitmap.height
    val sampleCoords =
      listOf(
        w / 2 to 4,
        w / 2 to h - 5,
        4 to h / 2,
        w - 5 to h / 2,
        8 to 8,
        w - 9 to 8,
        8 to h - 9,
        w - 9 to h - 9,
      )
    val opaquePixels =
      sampleCoords
        .map { (x, y) -> bitmap.getPixel(x, y) }
        .filter { android.graphics.Color.alpha(it) >= 225 }

    if (opaquePixels.size < 4) return null
    var r = 0
    var g = 0
    var b = 0
    opaquePixels.forEach { px ->
      r += android.graphics.Color.red(px)
      g += android.graphics.Color.green(px)
      b += android.graphics.Color.blue(px)
    }
    return android.graphics.Color.rgb(
      r / opaquePixels.size,
      g / opaquePixels.size,
      b / opaquePixels.size,
    )
  }

  private fun isMostlyBrightWhite(bitmap: Bitmap): Boolean {
    var whiteCount = 0
    var opaqueCount = 0
    val step = max(1, bitmap.width / 12)
    for (x in 0 until bitmap.width step step) {
      for (y in 0 until bitmap.height step step) {
        val px = bitmap.getPixel(x, y)
        if (android.graphics.Color.alpha(px) > 180) {
          opaqueCount++
          val r = android.graphics.Color.red(px)
          val g = android.graphics.Color.green(px)
          val b = android.graphics.Color.blue(px)
          if (r > 230 && g > 230 && b > 230) whiteCount++
        }
      }
    }
    return opaqueCount > 0 && whiteCount.toFloat() / opaqueCount.toFloat() > 0.78f
  }

  private fun sampleDominantColor(bitmap: Bitmap): Color {
    val center = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    val top = bitmap.getPixel(bitmap.width / 2, bitmap.height / 4)
    val px = if (android.graphics.Color.alpha(center) > 128) center else top
    return Color(
      red = android.graphics.Color.red(px) / 255f,
      green = android.graphics.Color.green(px) / 255f,
      blue = android.graphics.Color.blue(px) / 255f,
      alpha = 1f,
    )
  }

  private fun inferCategory(appInfo: ApplicationInfo?, pkg: String, title: String): AppCategory {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
      when (appInfo.category) {
        ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_IMAGE,
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_AUDIO,
        ApplicationInfo.CATEGORY_GAME -> return AppCategory.ENTERTAINMENT
        ApplicationInfo.CATEGORY_MAPS -> return AppCategory.UTILITIES
      }
    }
    val text = "$pkg $title".lowercase(Locale.US)
    return when {
      listOf("phone", "dialer", "message", "sms", "mail", "gmail", "chat", "meet", "contacts", "chrome", "browser")
        .any { text.contains(it) } -> AppCategory.SOCIAL
      listOf("calendar", "docs", "sheets", "drive", "files", "notes", "keep", "calc", "clock")
        .any { text.contains(it) } -> AppCategory.PRODUCTIVITY
      listOf("camera", "photo", "gallery", "edit", "studio", "health", "fit")
        .any { text.contains(it) } -> AppCategory.CREATIVITY
      listOf("music", "youtube", "spotify", "tv", "video", "podcast", "play", "game")
        .any { text.contains(it) } -> AppCategory.ENTERTAINMENT
      else -> AppCategory.UTILITIES
    }
  }

  // ---- Real Device Controls ----

  fun getMediaVolumeNormalized(context: Context): Float {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.7f
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
  }

  fun setMediaVolumeNormalized(context: Context, normalized: Float) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (normalized.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
    markProgrammaticVolumeWrite()
    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
  }

  fun getSystemBrightnessNormalized(context: Context): Float {
    val raw =
      runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
      }.getOrDefault(200)
    return (raw / 255f).coerceIn(0.10f, 1.0f)
  }

  fun setDeviceBrightnessNormalized(context: Context, activity: Activity?, normalized: Float) {
    val clamped = normalized.coerceIn(0.10f, 1.0f)
    activity?.window?.let { win ->
      val lp = win.attributes
      lp.screenBrightness = clamped
      win.attributes = lp
    }
    if (canWriteSystemSettings(context)) {
      runCatching {
        Settings.System.putInt(
          context.contentResolver,
          Settings.System.SCREEN_BRIGHTNESS_MODE,
          Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        Settings.System.putInt(
          context.contentResolver,
          Settings.System.SCREEN_BRIGHTNESS,
          (clamped * 255f).roundToInt().coerceIn(10, 255),
        )
      }
    }
  }

  fun setTorchEnabled(context: Context, enabled: Boolean): Boolean {
    return runCatching {
      val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
      val camId =
        cm.cameraIdList.firstOrNull { id ->
          val chars = cm.getCameraCharacteristics(id)
          chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
      cm.setTorchMode(camId, enabled)
      true
    }.getOrDefault(false)
  }

  @SuppressLint("MissingPermission")
  fun isWifiConnectedOrEnabled(context: Context): Boolean {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val enabled = runCatching { wm?.isWifiEnabled }.getOrNull()
    if (enabled != null) return enabled
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
  }

  @SuppressLint("MissingPermission")
  fun isCellularActive(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
  }

  @SuppressLint("MissingPermission")
  fun isBluetoothEnabled(context: Context): Boolean {
    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
    val adapter = bm.adapter ?: return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return false
    }
    return runCatching { adapter.isEnabled }.getOrDefault(false)
  }

  @SuppressLint("MissingPermission", "Deprecation")
  fun getWifiStatusInfo(context: Context): WifiStatusInfo {
    val enabled = isWifiConnectedOrEnabled(context)
    if (!enabled) {
      return WifiStatusInfo(
        enabled = false,
        connected = false,
        ssid = null,
        detail = "Wi-Fi is turned off",
      )
    }
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNet = cm?.activeNetwork
    val activeCaps = activeNet?.let { cm.getNetworkCapabilities(it) }
    val isWifiConnected = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    var rawSsid: String? = null
    var freqMhz = 0
    var linkMbps = 0
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val info = activeCaps?.transportInfo as? android.net.wifi.WifiInfo
      if (info != null) {
        rawSsid = info.ssid
        freqMhz = info.frequency
        linkMbps = info.linkSpeed
      }
    }
    if (rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>") {
      val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val legacyInfo = runCatching { wm?.connectionInfo }.getOrNull()
      if (legacyInfo != null) {
        rawSsid = legacyInfo.ssid
        if (freqMhz <= 0) freqMhz = legacyInfo.frequency
        if (linkMbps <= 0) linkMbps = legacyInfo.linkSpeed
      }
    }
    val cleanedSsid =
      rawSsid
        ?.trim()
        ?.removeSurrounding("\"")
        ?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" && !it.equals("0x", ignoreCase = true) }

    val bandText =
      when {
        freqMhz >= 5925 -> "6 GHz"
        freqMhz >= 4900 -> "5 GHz"
        freqMhz >= 2400 -> "2.4 GHz"
        else -> null
      }
    val detailParts =
      buildList {
        if (isWifiConnected || cleanedSsid != null) {
          add("Connected")
          if (bandText != null) add(bandText)
          if (linkMbps > 0) add("$linkMbps Mbps")
          if (cleanedSsid == null && !hasLocationPermission(context)) {
            add("Allow Location for name")
          }
        } else {
          add("Not connected to a network")
        }
      }
    return WifiStatusInfo(
      enabled = true,
      connected = isWifiConnected || cleanedSsid != null,
      ssid = cleanedSsid,
      detail = detailParts.joinToString(" • "),
    )
  }

  @SuppressLint("MissingPermission")
  fun getBluetoothStatusInfo(context: Context): BluetoothStatusInfo {
    val hasPermission =
      Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
          PackageManager.PERMISSION_GRANTED
    if (!hasPermission) {
      return BluetoothStatusInfo(
        enabled = false,
        hasPermission = false,
      )
    }
    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter = bm?.adapter
    val enabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
    if (!enabled) {
      return BluetoothStatusInfo(
        enabled = false,
        hasPermission = true,
      )
    }
    val connected = mutableListOf<String>()
    val paired = mutableListOf<String>()
    runCatching {
      bm?.getConnectedDevices(android.bluetooth.BluetoothProfile.GATT)?.forEach { dev ->
        val n = dev.name?.trim()
        if (!n.isNullOrEmpty() && n !in connected) connected.add(n)
      }
    }
    runCatching {
      adapter?.bondedDevices?.forEach { dev ->
        val name = dev.name?.trim().orEmpty()
        if (name.isEmpty()) return@forEach
        val isDevConnected =
          runCatching {
            dev.javaClass.getMethod("isConnected").invoke(dev) as? Boolean == true
          }.getOrDefault(false)
        if (isDevConnected) {
          if (name !in connected) connected.add(name)
        } else if (name !in paired) {
          paired.add(name)
        }
      }
    }
    return BluetoothStatusInfo(
      enabled = true,
      hasPermission = true,
      connectedDevices = connected,
      pairedDevices = paired.take(4),
    )
  }

  fun openWifiPanelOrSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val panelIntent = Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (runCatching { context.startActivity(panelIntent) }.isSuccess) return
    }
    launchSystemAction(context, Intent(Settings.ACTION_WIFI_SETTINGS))
  }

  fun openCellularPanelOrSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val panelIntent =
        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (runCatching { context.startActivity(panelIntent) }.isSuccess) return
    }
    if (!launchSystemAction(context, Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS))) {
      launchSystemAction(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
  }

  fun openBluetoothSettingsOrEnable(context: Context, currentlyEnabled: Boolean) {
    if (!currentlyEnabled) {
      val hasConnectPerm =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
      if (hasConnectPerm) {
        val enableIntent =
          Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(enableIntent) }.isSuccess) return
      }
    }
    launchSystemAction(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
  }

  fun openAirplaneModeSettings(context: Context) {
    launchSystemAction(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
  }

  fun isAirplaneModeEnabled(context: Context): Boolean =
    runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    }.getOrDefault(false)

  fun getBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 100
    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return if (pct in 1..100) pct else 100
  }

  fun isHotspotEnabled(context: Context): Boolean {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val apOn = runCatching {
      val method = wm?.javaClass?.getMethod("isWifiApEnabled")
      (method?.invoke(wm) as? Boolean) == true
    }.getOrDefault(false)
    if (apOn) return true

    return runCatching {
      val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching false
      ifaces.toList().any { iface ->
        iface.isUp &&
          !iface.isLoopback &&
          (iface.name.startsWith("ap") ||
            iface.name.startsWith("softap") ||
            iface.name.startsWith("swlan") ||
            iface.name == "wlan1")
      }
    }.getOrDefault(false)
  }

  fun openHotspotSettings(context: Context) {
    val candidates =
      listOf(
        Intent("android.settings.TETHER_SETTINGS"),
        Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TetherSettings")),
        Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.AllInOneTetherSettings")),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
      )
    launchFirstResolvable(context, candidates)
  }

  fun isDoNotDisturbEnabled(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
    return runCatching {
      nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }.getOrDefault(false)
  }

  fun toggleDoNotDisturb(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
    if (!nm.isNotificationPolicyAccessGranted) {
      val intents =
        listOf(
          Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
          Intent("android.settings.ZEN_MODE_SETTINGS"),
        )
      launchFirstResolvable(context, intents)
      return isDoNotDisturbEnabled(context)
    }
    val nextFilter =
      if (isDoNotDisturbEnabled(context)) {
        NotificationManager.INTERRUPTION_FILTER_ALL
      } else {
        NotificationManager.INTERRUPTION_FILTER_PRIORITY
      }
    runCatching { nm.setInterruptionFilter(nextFilter) }
    return isDoNotDisturbEnabled(context)
  }

  fun openDoNotDisturbSettings(context: Context) {
    launchFirstResolvable(
      context,
      listOf(
        Intent("android.settings.ZEN_MODE_SETTINGS"),
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
        Intent(Settings.ACTION_SOUND_SETTINGS),
      ),
    )
  }

  fun isCastActive(context: Context): Boolean {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val hasPresentation = runCatching {
      dm?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.isNotEmpty() == true
    }.getOrDefault(false)
    if (hasPresentation) return true

    return runCatching {
      val mr = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? android.media.MediaRouter
      val selected = mr?.getSelectedRoute(android.media.MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
      selected != null && selected != mr.defaultRoute
    }.getOrDefault(false)
  }

  fun openCastSettings(context: Context) {
    launchFirstResolvable(
      context,
      listOf(
        Intent(Settings.ACTION_CAST_SETTINGS),
        Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
        Intent(Settings.ACTION_SETTINGS),
      ),
    )
  }

  fun isDrivingModeActive(context: Context): Boolean {
    val ui = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return runCatching { ui?.currentModeType == Configuration.UI_MODE_TYPE_CAR }.getOrDefault(false)
  }

  fun openDrivingMode(context: Context) {
    val pm = context.packageManager
    val candidates =
      mutableListOf(
        Intent("com.google.android.gms.carsetup.DRIVING_MODE_SETTINGS"),
        Intent("com.google.android.location.settings.DRIVING_MODE_SETTINGS"),
        Intent("android.settings.DRIVING_MODE_SETTINGS"),
        Intent().setComponent(
          ComponentName(
            "com.google.android.gms",
            "com.google.android.gms.carsetup.drivingmode.settings.DrivingModeSettingsActivity",
          ),
        ),
        Intent().setComponent(
          ComponentName(
            "com.android.settings",
            "com.android.settings.connecteddevice.PreviouslyConnectedDeviceDashboardFragment",
          ),
        ),
      )
    pm.getLaunchIntentForPackage("com.google.android.projection.gearhead")?.let { candidates.add(it) }
    candidates.add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    launchFirstResolvable(context, candidates)
  }

  fun openQuickShare(context: Context) {
    val candidates =
      listOf(
        Intent("com.google.android.gms.nearby.sharing.SETTINGS"),
        Intent("com.google.android.gms.SHARE_NEARBY"),
        Intent().setComponent(
          ComponentName(
            "com.google.android.gms",
            "com.google.android.gms.nearby.sharing.ReceiveSurfaceActivity",
          ),
        ),
        Intent().setComponent(
          ComponentName(
            "com.google.android.gms",
            "com.google.android.gms.nearby.sharing.SettingsActivity",
          ),
        ),
        Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
      )
    launchFirstResolvable(context, candidates)
  }

  fun isBatterySaverEnabled(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return runCatching { pm.isPowerSaveMode }.getOrDefault(false)
  }

  fun openBatterySaverSettings(context: Context) {
    launchFirstResolvable(
      context,
      listOf(
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
        Intent(Settings.ACTION_SETTINGS),
      ),
    )
  }

  private fun launchFirstResolvable(context: Context, intents: List<Intent>): Boolean {
    val pm = context.packageManager
    for (intent in intents) {
      val copy = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (copy.resolveActivity(pm) != null) {
        if (runCatching { context.startActivity(copy) }.isSuccess) return true
      }
    }
    return false
  }

  fun isMusicActive(context: Context): Boolean {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    return runCatching { audio.isMusicActive }.getOrDefault(false)
  }

  fun dispatchMediaKey(context: Context, keyCode: Int) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching {
      audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
      audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
  }

  fun registerTorchCallback(
    context: Context,
    onTorchChanged: (Boolean) -> Unit,
  ): CameraManager.TorchCallback? {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
    val backId =
      runCatching {
        cm.cameraIdList.firstOrNull { id ->
          cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
      }.getOrNull() ?: return null

    val callback =
      object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
          if (cameraId == backId) {
            onTorchChanged(enabled)
          }
        }
      }
    return runCatching {
      cm.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
      callback
    }.getOrNull()
  }

  fun unregisterTorchCallback(context: Context, callback: CameraManager.TorchCallback?) {
    if (callback == null) return
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
    runCatching { cm.unregisterTorchCallback(callback) }
  }

  fun isDefaultHomeApp(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val rm = context.getSystemService(RoleManager::class.java)
      if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
        return rm.isRoleHeld(RoleManager.ROLE_HOME)
      }
    }
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val info = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return info?.activityInfo?.packageName == context.packageName
  }

  fun buildDefaultHomeIntent(context: Context): Intent {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val rm = context.getSystemService(RoleManager::class.java)
      if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
        return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
      }
    }
    return Intent(Settings.ACTION_HOME_SETTINGS)
  }

  // ---- App Launching & Location Weather ----

  /**
   * Starts [app]. If [sourceView] and [sourceBounds] (in the view's own coordinates) are given the
   * app window scales up out of the tapped icon instead of using the stock transition.
   */
  fun launchApp(
    context: Context,
    app: InstalledApp,
    sourceView: View? = null,
    sourceBounds: ComposeRect? = null,
  ): Boolean {
    val options: Bundle? =
      if (sourceView != null && sourceBounds != null && !sourceBounds.isEmpty) {
        runCatching {
          ActivityOptions.makeScaleUpAnimation(
            sourceView,
            sourceBounds.left.roundToInt(),
            sourceBounds.top.roundToInt(),
            sourceBounds.width.roundToInt().coerceAtLeast(1),
            sourceBounds.height.roundToInt().coerceAtLeast(1),
          ).toBundle()
        }.getOrNull()
      } else {
        null
      }
    return runCatching {
      val componentIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_LAUNCHER)
          component = ComponentName(app.packageName, app.activityName)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
      if (componentIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(componentIntent, options)
        return true
      }
      val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
      if (fallback != null) {
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(fallback, options)
        return true
      }
      false
    }.getOrDefault(false)
  }

  fun launchSystemAction(context: Context, actionIntent: Intent): Boolean {
    return runCatching {
      actionIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(actionIntent)
      true
    }.getOrDefault(false)
  }

  fun openMapsAtLocation(context: Context, lat: Double?, lon: Double?, label: String) {
    val uri =
      if (lat != null && lon != null) Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
      else Uri.parse("geo:0,0?q=${Uri.encode(label)}")
    val geoIntent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (geoIntent.resolveActivity(context.packageManager) != null) {
      context.startActivity(geoIntent)
    } else {
      val webIntent =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${lat ?: 0.0},${lon ?: 0.0}"))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching { context.startActivity(webIntent) }
    }
  }

  fun openCalendarApp(context: Context, apps: List<InstalledApp>) {
    val calApp =
      apps.firstOrNull {
        it.title.contains("calendar", ignoreCase = true) ||
          it.packageName.contains("calendar", ignoreCase = true)
      }
    if (calApp != null && launchApp(context, calApp)) return
    val intent =
      Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_APP_CALENDAR)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
  }

  fun openCameraApp(context: Context, apps: List<InstalledApp>) {
    val cam =
      apps.firstOrNull {
        it.title.contains("camera", ignoreCase = true) ||
          it.packageName.contains("camera", ignoreCase = true)
      }
    if (cam != null && launchApp(context, cam)) return
    val intent = Intent("android.media.action.STILL_IMAGE_CAMERA").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchLocationAndWeather(context: Context): WeatherTelemetry {
    if (!hasLocationPermission(context)) {
      return WeatherTelemetry(
        cityName = "Location Off",
        conditionLabel = "Tap to grant permission",
        hasLocationPermission = false,
      )
    }

    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
      ?: return WeatherTelemetry(
        cityName = "Unavailable",
        conditionLabel = "Location service off",
        hasLocationPermission = true,
      )

    val location = resolveCurrentOrLastLocation(context, locationManager)
      ?: return WeatherTelemetry(
        cityName = "Locating",
        conditionLabel = "Signal unavailable",
        hasLocationPermission = true,
      )

    val city = resolveCityName(context, location.latitude, location.longitude)
    return fetchOpenMeteoWeather(location.latitude, location.longitude, city)
  }

  @SuppressLint("MissingPermission")
  private suspend fun resolveCurrentOrLastLocation(
    context: Context,
    locationManager: LocationManager,
  ): Location? {
    val providers =
      listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
      ).filter { runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false) }

    val bestLastKnown =
      providers
        .mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }

    val activeProvider = providers.firstOrNull() ?: return bestLastKnown

    val fresh =
      withTimeoutOrNull(4500L) {
        suspendCancellableCoroutine<Location?> { cont ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            locationManager.getCurrentLocation(
              activeProvider,
              null,
              context.mainExecutor,
            ) { loc ->
              if (cont.isActive) cont.resume(loc)
            }
          } else {
            @Suppress("DEPRECATION")
            locationManager.requestSingleUpdate(
              activeProvider,
              object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                  if (cont.isActive) cont.resume(loc)
                }

                @Deprecated("Deprecated in API 29")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
              },
              Looper.getMainLooper(),
            )
          }
        }
      }

    return fresh ?: bestLastKnown
  }

  private suspend fun resolveCityName(
    context: Context,
    lat: Double,
    lon: Double,
  ): String =
    withContext(Dispatchers.IO) {
      runCatching {
        val geocoder = Geocoder(context, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(lat, lon, 1) { list ->
              val addr = list.firstOrNull()
              val name =
                addr?.locality
                  ?: addr?.subAdminArea
                  ?: addr?.adminArea
                  ?: String.format(Locale.US, "%.2f, %.2f", lat, lon)
              if (cont.isActive) cont.resume(name)
            }
          }
        } else {
          @Suppress("DEPRECATION")
          val list = geocoder.getFromLocation(lat, lon, 1)
          val addr = list?.firstOrNull()
          addr?.locality
            ?: addr?.subAdminArea
            ?: addr?.adminArea
            ?: String.format(Locale.US, "%.2f, %.2f", lat, lon)
        }
      }.getOrElse {
        String.format(Locale.US, "%.2f, %.2f", lat, lon)
      }
    }

  private suspend fun fetchOpenMeteoWeather(
    lat: Double,
    lon: Double,
    cityName: String,
  ): WeatherTelemetry =
    withContext(Dispatchers.IO) {
      runCatching {
        val url =
          URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
              "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
              "&temperature_unit=fahrenheit&timezone=auto",
          )
        val conn = (url.openConnection() as HttpURLConnection).apply {
          connectTimeout = 5000
          readTimeout = 5000
          requestMethod = "GET"
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val current = json.getJSONObject("current")
        val temp = current.getDouble("temperature_2m").toInt()
        val code = current.getInt("weather_code")
        val daily = json.getJSONObject("daily")
        val hi = daily.getJSONArray("temperature_2m_max").getDouble(0).toInt()
        val lo = daily.getJSONArray("temperature_2m_min").getDouble(0).toInt()

        WeatherTelemetry(
          cityName = cityName,
          tempF = temp,
          highF = hi,
          lowF = lo,
          conditionLabel = wmoConditionLabel(code),
          weatherCode = code,
          hasLocationPermission = true,
          isLoading = false,
          latitude = lat,
          longitude = lon,
        )
      }.getOrElse {
        WeatherTelemetry(
          cityName = cityName,
          tempF = null,
          conditionLabel = "Current Location",
          hasLocationPermission = true,
          isLoading = false,
          latitude = lat,
          longitude = lon,
        )
      }
    }

  private fun wmoConditionLabel(code: Int): String =
    when (code) {
      0 -> "Clear"
      1, 2 -> "Partly Cloudy"
      3 -> "Overcast"
      45, 48 -> "Fog"
      51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain"
      71, 73, 75, 77, 85, 86 -> "Snow"
      95, 96, 99 -> "Thunderstorm"
      else -> "Clear"
    }

  fun isBatteryCharging(context: Context): Boolean {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return false
    return runCatching { bm.isCharging }.getOrDefault(false)
  }

  fun buildUninstallIntent(packageName: String): Intent =
    Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null))

  fun isNonUpdatableSystemApp(context: Context, packageName: String): Boolean {
    val info =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          context.packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          context.packageManager.getApplicationInfo(packageName, 0)
        }
      }.getOrNull() ?: return false
    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    return isSystem && !isUpdatedSystem
  }

  /**
   * Launches the native Android uninstall confirmation dialog (or App Info / Disable settings if
   * the package is a preinstalled factory system app that Android refuses to uninstall directly).
   */
  fun launchUninstall(context: Context, packageName: String): Boolean {
    val needsNewTask = context !is Activity
    if (!isNonUpdatableSystemApp(context, packageName)) {
      val deleteIntent =
        buildUninstallIntent(packageName).apply {
          if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      if (runCatching { context.startActivity(deleteIntent) }.isSuccess) {
        return true
      }
      @Suppress("DEPRECATION")
      val uninstallIntent =
        Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.fromParts("package", packageName, null)).apply {
          putExtra(Intent.EXTRA_RETURN_RESULT, true)
          if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      if (runCatching { context.startActivity(uninstallIntent) }.isSuccess) {
        return true
      }
    }
    return openAppSettings(context, packageName)
  }

  fun openAppSettings(context: Context, packageName: String): Boolean {
    val needsNewTask = context !is Activity
    val detailsIntent =
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
      ).apply {
        if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(detailsIntent)
      true
    }.getOrDefault(false)
  }

  suspend fun loadUpcomingCalendarEvents(context: Context): CalendarAgendaSnapshot =
    withContext(Dispatchers.IO) {
      if (!hasCalendarPermission(context)) {
        return@withContext CalendarAgendaSnapshot(hasPermission = false, scope = CalendarDayScope.NONE)
      }
      val now = System.currentTimeMillis()
      val todayCal = Calendar.getInstance().apply { timeInMillis = now }
      val todayStart =
        (todayCal.clone() as Calendar).apply {
          set(Calendar.HOUR_OF_DAY, 0)
          set(Calendar.MINUTE, 0)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }.timeInMillis
      val todayEnd =
        (todayCal.clone() as Calendar).apply {
          set(Calendar.HOUR_OF_DAY, 23)
          set(Calendar.MINUTE, 59)
          set(Calendar.SECOND, 59)
          set(Calendar.MILLISECOND, 999)
        }.timeInMillis

      val todayEvents = queryCalendarRange(context, todayStart, todayEnd, filterExpiredBefore = now)
      if (todayEvents.isNotEmpty()) {
        return@withContext CalendarAgendaSnapshot(
          hasPermission = true,
          scope = CalendarDayScope.TODAY,
          events = todayEvents,
        )
      }

      val tomorrowStart = todayEnd + 1L
      val tomorrowEnd = tomorrowStart + 24L * 60L * 60L * 1000L - 1L
      val tomorrowEvents = queryCalendarRange(context, tomorrowStart, tomorrowEnd, filterExpiredBefore = null)
      if (tomorrowEvents.isNotEmpty()) {
        return@withContext CalendarAgendaSnapshot(
          hasPermission = true,
          scope = CalendarDayScope.TOMORROW,
          events = tomorrowEvents,
        )
      }

      CalendarAgendaSnapshot(
        hasPermission = true,
        scope = CalendarDayScope.NONE,
        events = emptyList(),
      )
    }

  private fun queryCalendarRange(
    context: Context,
    startMs: Long,
    endMs: Long,
    filterExpiredBefore: Long?,
  ): List<CalendarEvent> {
    val projection =
      arrayOf(
        CalendarContract.Instances.EVENT_ID,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.EVENT_LOCATION,
        CalendarContract.Instances.DISPLAY_COLOR,
        CalendarContract.Instances.SELF_ATTENDEE_STATUS,
      )
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    val palette = listOf(Color(0xFF38BDF8), Color(0xFF34C759), Color(0xFFFF9F0A), Color(0xFFA855F7))
    val results = mutableListOf<CalendarEvent>()
    runCatching {
      CalendarContract.Instances.query(
        context.contentResolver,
        projection,
        startMs,
        endMs,
      )?.use { cursor ->
        val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
        val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
        val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
        val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
        val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
        val idxLoc = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
        val idxColor = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)
        val idxStatus = cursor.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
        while (cursor.moveToNext()) {
          val status = if (idxStatus >= 0) cursor.getInt(idxStatus) else 0
          if (status == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
          val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else startMs
          val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin
          val allDay = idxAllDay >= 0 && cursor.getInt(idxAllDay) == 1
          if (filterExpiredBefore != null && !allDay && end <= filterExpiredBefore) continue
          val title = (if (idxTitle >= 0) cursor.getString(idxTitle) else null)?.trim().orEmpty()
          if (title.isEmpty()) continue
          val loc = (if (idxLoc >= 0) cursor.getString(idxLoc) else null).orEmpty()
          val rawColor = if (idxColor >= 0) cursor.getInt(idxColor) else 0
          val accent =
            if (rawColor != 0) Color(rawColor)
            else palette[results.size % palette.size]
          val rangeText =
            if (allDay) "All day"
            else timeFmt.format(Date(begin))
          val evId = if (idxId >= 0) cursor.getLong(idxId).toString() else "${begin}_${results.size}"
          results.add(
            CalendarEvent(
              id = "${evId}_$begin",
              title = title,
              timeRange = rangeText,
              location = loc,
              accentColor = accent,
            ),
          )
        }
      }
    }
    return results.distinctBy { "${it.title}_${it.timeRange}" }
  }
}
