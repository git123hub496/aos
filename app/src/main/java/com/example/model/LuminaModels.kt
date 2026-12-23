package com.example.model

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

enum class AppCategory(val title: String, val accent: Color) {
  SOCIAL("Social", Color(0xFF34C759)),
  PRODUCTIVITY("Productivity", Color(0xFF0A84FF)),
  CREATIVITY("Creativity", Color(0xFFEC4899)),
  UTILITIES("Utilities", Color(0xFF38BDF8)),
  ENTERTAINMENT("Entertainment", Color(0xFF8B5CF6)),
}

@Immutable
data class InstalledApp(
  val id: String,
  val packageName: String,
  val activityName: String,
  val title: String,
  val icon: ImageBitmap?,
  val category: AppCategory,
  val dominantColor: Color,
  val iconBgColor: Color = Color.White,
  val isEssential: Boolean = false,
)

@Immutable
data class FolderData(
  val id: String,
  val title: String,
  val apps: List<InstalledApp>,
)

@Immutable
data class WidgetSpan(
  val cols: Int,
  val rows: Int,
)

sealed interface HomeGridItem {
  val id: String
  val spanCols: Int
  val spanRows: Int

  @Immutable
  data class AppItem(val app: InstalledApp) : HomeGridItem {
    override val id: String = "app_${app.id}"
    override val spanCols: Int = 1
    override val spanRows: Int = 1
  }

  @Immutable
  data class FolderItem(val folder: FolderData) : HomeGridItem {
    override val id: String = "folder_${folder.id}"
    override val spanCols: Int = 1
    override val spanRows: Int = 1
  }

  @Immutable
  data class BuiltInWidgetItem(val type: WidgetType) : HomeGridItem {
    override val id: String = "w_${type.name}"
    override val spanCols: Int = type.spanCols
    override val spanRows: Int = type.spanRows
  }

  @Immutable
  data class AndroidWidgetItem(val widget: AddedAndroidWidget) : HomeGridItem {
    override val id: String = "a_${widget.appWidgetId}"
    override val spanCols: Int = widget.spanCols.coerceIn(1, 8)
    override val spanRows: Int = widget.spanRows.coerceIn(1, 3)
  }
}

enum class WidgetType(val title: String, val spanCols: Int, val spanRows: Int) {
  WEATHER("Weather", 2, 2),
  CALENDAR("Calendar", 2, 2),
  CLOCK("Clock", 2, 2),
  BATTERY("Battery", 2, 2),
  MUSIC("Now Playing", 4, 1),
}

enum class HardwareOverlayMode {
  NONE,
  VOLUME,
  POWER,
}

enum class HardwareButtonKind {
  NONE,
  VOLUME_UP,
  VOLUME_DOWN,
  POWER,
}

enum class HardwareButtonEdge(val label: String) {
  TOP("Top"),
  RIGHT("Right"),
  BOTTOM("Bottom"),
  LEFT("Left"),
}

enum class HardwareButtonProfile(
  val title: String,
  val volumeCenterFraction: Float,
  val powerCenterFraction: Float,
  val volumeEdge: HardwareButtonEdge = HardwareButtonEdge.RIGHT,
  val powerEdge: HardwareButtonEdge = HardwareButtonEdge.RIGHT,
) {
  POWER_ABOVE_VOLUME(
    "Power above Volume",
    0.46f,
    0.27f,
    HardwareButtonEdge.RIGHT,
    HardwareButtonEdge.RIGHT,
  ),
  VOLUME_ABOVE_POWER(
    "Volume above Power",
    0.28f,
    0.48f,
    HardwareButtonEdge.RIGHT,
    HardwareButtonEdge.RIGHT,
  ),
  LEFT_VOLUME_RIGHT_POWER(
    "Volume Left / Power Right",
    0.34f,
    0.34f,
    HardwareButtonEdge.LEFT,
    HardwareButtonEdge.RIGHT,
  ),
  TOP_EDGE(
    "Top Edge (Tablet)",
    0.26f,
    0.13f,
    HardwareButtonEdge.TOP,
    HardwareButtonEdge.TOP,
  ),
  BOTTOM_EDGE(
    "Bottom Edge",
    0.72f,
    0.86f,
    HardwareButtonEdge.BOTTOM,
    HardwareButtonEdge.BOTTOM,
  ),
}

enum class IconStyleMode(val title: String) {
  DEFAULT("Default"),
  DARK("Dark"),
  GLASS("Glass"),
}

enum class IconTintOption(val title: String, val color: Color?) {
  ORIGINAL("Auto", null),
  FROST("Frost", Color(0xFFF8FAFC)),
  CYAN("Cyan", Color(0xFF38BDF8)),
  BLUE("Blue", Color(0xFF0A84FF)),
  VIOLET("Violet", Color(0xFF8B5CF6)),
  CORAL("Coral", Color(0xFFFF6961)),
  EMERALD("Emerald", Color(0xFF34C759)),
  AMBER("Amber", Color(0xFFFF9F0A)),
}

enum class IconSizePreset(val title: String, val iconDp: Float) {
  COMPACT("Compact", 56f),
  STANDARD("Standard", 62f),
  LARGE("Large", 68f),
}

@Immutable
data class CustomWallpaperEntry(
  val id: String,
  val filePath: String,
  val bitmap: ImageBitmap,
  val addedAtMillis: Long,
)

@Immutable
data class AddedAndroidWidget(
  val appWidgetId: Int,
  val providerPackage: String,
  val providerClass: String,
  val label: String,
  val spanCols: Int,
  val spanRows: Int,
  val pageIndex: Int = 0,
)

@Immutable
data class WidgetProviderPreview(
  val id: String,
  val info: AppWidgetProviderInfo,
  val label: String,
  val appName: String,
  val spanCols: Int,
  val spanRows: Int,
  val previewBitmap: ImageBitmap?,
  val iconBitmap: ImageBitmap?,
)

@Immutable
data class WeatherTelemetry(
  val cityName: String = "Locating",
  val tempF: Int? = null,
  val highF: Int? = null,
  val lowF: Int? = null,
  val conditionLabel: String = "Waiting for location",
  val weatherCode: Int = 0,
  val hasLocationPermission: Boolean = false,
  val isLoading: Boolean = false,
  val latitude: Double? = null,
  val longitude: Double? = null,
)

@Immutable
data class MusicTrack(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationSeconds: Int,
  val primaryColor: Color,
  val secondaryColor: Color,
)

enum class CallActionRole {
  ANSWER,
  HANG_UP,
  OTHER,
}

@Immutable
data class AosNotificationAction(
  val title: String,
  val actionIntent: android.app.PendingIntent? = null,
  val role: CallActionRole = CallActionRole.OTHER,
)

@Immutable
data class AosNotification(
  val key: String,
  val packageName: String,
  val appName: String,
  val appIcon: ImageBitmap? = null,
  val title: String,
  val text: String,
  val postTimeMillis: Long,
  val isOngoing: Boolean = false,
  val isClearable: Boolean = true,
  val isCall: Boolean = false,
  val contentIntent: android.app.PendingIntent? = null,
  val actions: List<AosNotificationAction> = emptyList(),
)

enum class CalendarDayScope {
  TODAY,
  TOMORROW,
  NONE,
}

@Immutable
data class CalendarAgendaSnapshot(
  val hasPermission: Boolean = false,
  val scope: CalendarDayScope = CalendarDayScope.NONE,
  val events: List<CalendarEvent> = emptyList(),
)

@Immutable
data class CalendarEvent(
  val id: String,
  val title: String,
  val timeRange: String,
  val location: String,
  val accentColor: Color,
)

@Immutable
data class WifiStatusInfo(
  val enabled: Boolean = false,
  val connected: Boolean = false,
  val ssid: String? = null,
  val detail: String = "Wi-Fi is turned off",
)

@Immutable
data class BluetoothStatusInfo(
  val enabled: Boolean = false,
  val hasPermission: Boolean = false,
  val connectedDevices: List<String> = emptyList(),
  val pairedDevices: List<String> = emptyList(),
)

@Immutable
data class IconBoundsSnapshot(
  val rect: Rect = Rect.Zero,
)

@Immutable
data class AosGlassPiece(
  val id: String,
  val leftPx: Int,
  val topPx: Int,
  val widthPx: Int,
  val heightPx: Int,
  val cornerRadiusDp: Float = 16f,
)

fun formatCountdown(seconds: Int): String {
  val s = seconds.coerceAtLeast(0)
  val mins = s / 60
  val secs = s % 60
  return "%d:%02d".format(mins, secs)
}

fun formatShortCountdown(seconds: Int): String {
  val s = seconds.coerceAtLeast(0)
  return if (s >= 60) "${s / 60}m" else "${s}s"
}
