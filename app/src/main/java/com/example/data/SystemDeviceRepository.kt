package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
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
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect as ComposeRect
import com.example.ui.glass.WallpaperPreset
import androidx.core.content.ContextCompat
import com.example.model.AppCategory
import com.example.model.InstalledApp
import com.example.model.WeatherTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
  private const val CUSTOM_WALLPAPER_FILE = "custom_wallpaper.jpg"
  private const val KEY_DEVICE_WALLPAPER_SYNCED = "device_wallpaper_synced"
  private const val KEY_ORDER_PREFIX = "order_"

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

  fun canWriteSystemSettings(context: Context): Boolean =
    Settings.System.canWrite(context)

  fun canDrawOverlays(context: Context): Boolean =
    Settings.canDrawOverlays(context)

  fun savePrefs(
    context: Context,
    wallpaperPreset: String? = null,
    isMidnight: Boolean? = null,
    edgeOverlayEnabled: Boolean? = null,
  ) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().apply {
      wallpaperPreset?.let { putString(KEY_WALLPAPER_PRESET, it) }
      isMidnight?.let { putBoolean(KEY_MIDNIGHT_MODE, it) }
      edgeOverlayEnabled?.let { putBoolean(KEY_EDGE_OVERLAY, it) }
      apply()
    }
  }

  // ---- Persisted ordering (home pages, widgets, App Library categories) ----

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
        val bmp = renderWallpaperBitmap(context, preset, custom, w, h)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        } else {
          @Suppress("DEPRECATION")
          wm.setBitmap(bmp)
        }
        true
      }.getOrDefault(false)
    }

  /** Renders a preset (or the picked photo) to exactly [w] x [h], centre-cropped. */
  private fun renderWallpaperBitmap(
    context: Context,
    preset: WallpaperPreset,
    custom: ImageBitmap?,
    w: Int,
    h: Int,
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
    return out
  }

  fun readSavedWallpaperPreset(context: Context): String? =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_WALLPAPER_PRESET, null)

  fun readSavedMidnightMode(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_MIDNIGHT_MODE, false)

  fun readSavedEdgeOverlayEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_EDGE_OVERLAY, false)

  suspend fun savePickedWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? =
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
          val outFile = File(context.filesDir, CUSTOM_WALLPAPER_FILE)
          FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
          }
          scaled.asImageBitmap()
        }
      }.getOrNull()
    }

  suspend fun loadSavedCustomWallpaper(context: Context): ImageBitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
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
}
