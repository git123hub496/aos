package com.example.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AddedAndroidWidget
import com.example.model.WidgetProviderPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

class LauncherWidgetHostManager(context: Context) {

  private val appContext = context.applicationContext
  private val widgetManager: AppWidgetManager? =
    runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull()
  private val widgetHost: AppWidgetHost? =
    runCatching { AppWidgetHost(appContext, HOST_ID) }.getOrNull()

  fun startListening() {
    runCatching { widgetHost?.startListening() }
  }

  fun stopListening() {
    runCatching { widgetHost?.stopListening() }
  }

  fun allocateAppWidgetId(): Int? =
    runCatching { widgetHost?.allocateAppWidgetId() }.getOrNull()

  fun deleteAppWidgetId(appWidgetId: Int) {
    runCatching { widgetHost?.deleteAppWidgetId(appWidgetId) }
  }

  fun bindIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
    val mgr = widgetManager ?: return false
    return runCatching { mgr.bindAppWidgetIdIfAllowed(appWidgetId, info.provider) }
      .getOrDefault(false)
  }

  fun buildBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent =
    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
      putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
      putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
      putExtra(
        AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,
        Bundle().apply {
          putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
          putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 340)
          putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
          putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 240)
        },
      )
    }

  fun requiresConfiguration(info: AppWidgetProviderInfo): Boolean {
    if (info.configure == null) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val optional =
        (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
      if (optional) return false
    }
    return true
  }

  fun buildConfigureIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent? {
    val configComponent = info.configure ?: return null
    return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
      component = configComponent
      putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
  }

  fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? =
    runCatching { widgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()

  fun createHostView(context: Context, appWidgetId: Int): AppWidgetHostView? {
    val host = widgetHost ?: return null
    val info = getAppWidgetInfo(appWidgetId) ?: return null
    return runCatching {
      host.createView(context, appWidgetId, info).apply {
        setAppWidget(appWidgetId, info)
      }
    }.getOrNull()
  }

  suspend fun loadInstalledWidgetPreviews(): List<WidgetProviderPreview> =
    withContext(Dispatchers.IO) {
      val mgr = widgetManager ?: return@withContext emptyList()
      val pm = appContext.packageManager
      val densityDpi = appContext.resources.displayMetrics.densityDpi
      val providers = runCatching { mgr.installedProviders }.getOrDefault(emptyList())

      providers
        .filter { it.provider != null }
        .map { info ->
          val label = runCatching { info.loadLabel(pm) }.getOrNull()?.trim().orEmpty().ifEmpty { "Widget" }
          val appLabel =
            runCatching {
              val ai = pm.getApplicationInfo(info.provider.packageName, 0)
              pm.getApplicationLabel(ai).toString()
            }.getOrDefault(info.provider.packageName)

          val (cols, rows) = computeCellSpan(info)
          val previewBitmap = loadPreviewBitmap(info, densityDpi)
          val iconBitmap = loadIconBitmap(info, densityDpi)

          WidgetProviderPreview(
            id = "${info.provider.packageName}/${info.provider.className}",
            info = info,
            label = label,
            appName = appLabel,
            spanCols = cols,
            spanRows = rows,
            previewBitmap = previewBitmap,
            iconBitmap = iconBitmap,
          )
        }
        .sortedWith(compareBy<WidgetProviderPreview> { it.appName.lowercase() }.thenBy { it.label.lowercase() })
    }

  private fun computeCellSpan(info: AppWidgetProviderInfo): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val cw = info.targetCellWidth
      val ch = info.targetCellHeight
      if (cw > 0 && ch > 0) {
        return cw.coerceIn(2, 4) to ch.coerceIn(1, 2)
      }
    }
    val cols = ceil((info.minWidth + 30) / 70.0).toInt().coerceIn(2, 4)
    val rows = ceil((info.minHeight + 30) / 70.0).toInt().coerceIn(1, 2)
    return cols to rows
  }

  private fun loadPreviewBitmap(info: AppWidgetProviderInfo, densityDpi: Int): ImageBitmap? {
    val drawable = runCatching { info.loadPreviewImage(appContext, densityDpi) }.getOrNull() ?: return null
    return runCatching {
      val w = drawable.intrinsicWidth.coerceIn(120, 480)
      val h = drawable.intrinsicHeight.coerceIn(90, 320)
      val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      drawable.setBounds(0, 0, w, h)
      drawable.draw(canvas)
      bmp.asImageBitmap()
    }.getOrNull()
  }

  private fun loadIconBitmap(info: AppWidgetProviderInfo, densityDpi: Int): ImageBitmap? {
    val drawable = runCatching { info.loadIcon(appContext, densityDpi) }.getOrNull() ?: return null
    return runCatching {
      val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      drawable.setBounds(0, 0, 96, 96)
      drawable.draw(canvas)
      bmp.asImageBitmap()
    }.getOrNull()
  }

  fun saveAddedWidgets(widgets: List<AddedAndroidWidget>) {
    val arr = JSONArray()
    widgets.forEach { w ->
      arr.put(
        JSONObject().apply {
          put("id", w.appWidgetId)
          put("pkg", w.providerPackage)
          put("cls", w.providerClass)
          put("label", w.label)
          put("cols", w.spanCols)
          put("rows", w.spanRows)
          put("page", w.pageIndex)
        },
      )
    }
    appContext
      .getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_WIDGET_LIST, arr.toString())
      .apply()
  }

  fun loadSavedWidgets(): List<AddedAndroidWidget> {
    val raw =
      appContext
        .getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_WIDGET_LIST, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val id = obj.getInt("id")
          if (getAppWidgetInfo(id) != null) {
            add(
              AddedAndroidWidget(
                appWidgetId = id,
                providerPackage = obj.getString("pkg"),
                providerClass = obj.getString("cls"),
                label = obj.getString("label"),
                spanCols = obj.optInt("cols", 2),
                spanRows = obj.optInt("rows", 2),
                pageIndex = obj.optInt("page", 0),
              ),
            )
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  companion object {
    private const val HOST_ID = 1024
    private const val PREFS_WIDGETS = "aos_widget_host_prefs"
    private const val KEY_WIDGET_LIST = "added_widgets_json"
  }
}
