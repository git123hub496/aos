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

sealed interface HomeGridItem {
  val id: String

  @Immutable
  data class AppItem(val app: InstalledApp) : HomeGridItem {
    override val id: String = "app_${app.id}"
  }

  @Immutable
  data class FolderItem(val folder: FolderData) : HomeGridItem {
    override val id: String = "folder_${folder.id}"
  }
}

enum class WidgetType(val title: String, val spanCols: Int, val spanRows: Int) {
  WEATHER("Weather", 2, 2),
  CALENDAR("Calendar", 2, 2),
}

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

@Immutable
data class NotificationItem(
  val id: String,
  val title: String,
  val body: String,
  val timeAgo: String,
  val targetPackage: String? = null,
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
data class RecentAppCard(
  val app: InstalledApp,
  val openedAtMillis: Long,
)

@Immutable
data class IconBoundsSnapshot(
  val rect: Rect = Rect.Zero,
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
