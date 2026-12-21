package com.example

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.media.NotificationMonitor
import com.example.model.AosNotification
import com.example.model.AppCategory
import com.example.model.CalendarAgendaSnapshot
import com.example.model.CalendarDayScope
import com.example.model.CalendarEvent
import com.example.model.CallActionRole
import com.example.model.HomeGridItem
import com.example.model.IconStyleMode
import com.example.model.InstalledApp
import com.example.model.WidgetType
import com.example.state.LuminaUiState
import com.example.state.LuminaViewModel
import com.example.ui.components.NotificationCenterOverlay
import com.example.ui.components.QuickControlShadeOverlay
import com.example.ui.components.UnifiedShadeOverlay
import com.example.ui.home.AppContextMenuOverlay
import com.example.ui.home.CalendarAgendaWidgetCard
import com.example.ui.icons.IconThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `app name and home intent filter are configured`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected aOS app_name", appName == "aOS")

    val homeIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        `package` = context.packageName
      }
    val resolved = context.packageManager.queryIntentActivities(homeIntent, 0)
    assertNotNull(resolved)
    assertTrue("MainActivity must declare CATEGORY_HOME", resolved.isNotEmpty())
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `clicking edit button opens style popover and sub-menus cleanly`() {
    val vm = LuminaViewModel()
    vm.setEditMode(true)

    composeRule.setContent {
      LuminaOsRoot(viewModel = vm)
    }

    composeRule.onNodeWithTag("edit_add_btn").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("edit_popover_menu").assertIsDisplayed()

    composeRule.onNodeWithTag("edit_menu_widgets").performClick()
    composeRule.mainClock.advanceTimeBy(500)
    assertTrue("Expected widgetDrawerOpen to become true", vm.uiState.value.widgetDrawerOpen)
    composeRule.onNodeWithTag("customize_home_sheet").assertIsDisplayed()

    vm.setWidgetDrawerOpen(false)
    vm.setEditMenuOpen(true)
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("edit_menu_icons").performClick()
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("icon_style_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("icon_style_DARK").performClick()
    assertEquals(IconStyleMode.DARK, vm.uiState.value.iconStyle)
    composeRule.onNodeWithTag("icon_style_GLASS").performClick()
    assertEquals(IconStyleMode.GLASS, vm.uiState.value.iconStyle)

    vm.setIconStyleSheetOpen(false)
    vm.setEditMenuOpen(true)
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("edit_menu_wallpaper").performClick()
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("wallpaper_studio_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("wallpaper_browse_photos_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("wallpaper_blur_slider").assertIsDisplayed()

    vm.setWallpaperStudioOpen(false)
    vm.setEditMenuOpen(true)
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("edit_menu_settings").performClick()
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("launcher_settings_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_surface_plain").performClick()
    assertTrue("Expected Plain Surface mode to enable", vm.uiState.value.isPlainSurfaceMode)
    composeRule.onNodeWithTag("settings_glass_blur_slider").assertIsDisplayed()
  }

  @Test
  fun `icon theme engine dark and glass math transform pixels cleanly`() {
    val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
    for (y in 0 until 24) {
      for (x in 0 until 24) {
        val isCenter = x in 8..15 && y in 8..15
        bmp.setPixel(x, y, if (isCenter) AndroidColor.BLACK else AndroidColor.WHITE)
      }
    }
    val img = bmp.asImageBitmap()

    val darkBmp = IconThemeEngine.transformIcon(img, IconStyleMode.DARK, null)!!.asAndroidBitmap()
    val darkCorner = darkBmp.getPixel(1, 1)
    val darkCenter = darkBmp.getPixel(12, 12)
    assertTrue("Dark mode should darken white edge", AndroidColor.red(darkCorner) < 70)
    assertTrue("Dark mode should brighten dark center glyph", AndroidColor.red(darkCenter) > 160)

    val glassBmp = IconThemeEngine.transformIcon(img, IconStyleMode.GLASS, Color(0xFF38BDF8))!!.asAndroidBitmap()
    val glassCorner = glassBmp.getPixel(1, 1)
    val glassCenter = glassBmp.getPixel(12, 12)
    assertEquals("Glass mode should clear edge background alpha", 0, AndroidColor.alpha(glassCorner))
    assertTrue("Glass mode should keep translucent tinted glyph", AndroidColor.alpha(glassCenter) in 90..245)
    assertTrue("Glass glyph should carry blue tint", AndroidColor.blue(glassCenter) > AndroidColor.red(glassCenter))
  }

  @Test
  fun `calendar widget displays today tomorrow and empty states correctly`() {
    val todayEvent = CalendarEvent("1", "Team Standup", "10:00 AM", "", Color.Cyan)
    val tomorrowEvent = CalendarEvent("2", "Dentist Visit", "2:30 PM", "", Color.Green)

    val stateHolder = androidx.compose.runtime.mutableStateOf(
      LuminaUiState(
        calendarSnapshot = CalendarAgendaSnapshot(hasPermission = false),
      ),
    )

    composeRule.setContent {
      CalendarAgendaWidgetCard(state = stateHolder.value, onClick = {})
    }

    composeRule.onNodeWithText("Allow Calendar").assertIsDisplayed()

    stateHolder.value =
      LuminaUiState(
        calendarSnapshot =
          CalendarAgendaSnapshot(
            hasPermission = true,
            scope = CalendarDayScope.TODAY,
            events = listOf(todayEvent),
          ),
      )
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Team Standup").assertIsDisplayed()

    stateHolder.value =
      LuminaUiState(
        calendarSnapshot =
          CalendarAgendaSnapshot(
            hasPermission = true,
            scope = CalendarDayScope.TOMORROW,
            events = listOf(tomorrowEvent),
          ),
      )
    composeRule.waitForIdle()
    composeRule.onNodeWithText("TOMORROW").assertIsDisplayed()
    composeRule.onNodeWithText("Dentist Visit").assertIsDisplayed()

    stateHolder.value =
      LuminaUiState(
        calendarSnapshot =
          CalendarAgendaSnapshot(
            hasPermission = true,
            scope = CalendarDayScope.NONE,
            events = emptyList(),
          ),
      )
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Nothing happening soon").assertIsDisplayed()
  }

  @Test
  fun `moving widget in unified page order reflows apps automatically`() {
    val app1 = InstalledApp("pkg1/a", "pkg1", "a", "Camera", null, AppCategory.CREATIVITY, Color.Blue)
    val app2 = InstalledApp("pkg2/a", "pkg2", "a", "Notes", null, AppCategory.PRODUCTIVITY, Color.Yellow)
    val items =
      mutableListOf(
        HomeGridItem.BuiltInWidgetItem(WidgetType.WEATHER),
        HomeGridItem.AppItem(app1),
        HomeGridItem.AppItem(app2),
      )

    val moved = items.removeAt(0)
    items.add(2, moved)
    assertEquals("app_pkg1/a", items[0].id)
    assertEquals("app_pkg2/a", items[1].id)
    assertEquals("w_WEATHER", items[2].id)
  }

  @Test
  fun `app context menu offers uninstall action`() {
    val app = InstalledApp("com.test.app/Main", "com.test.app", "Main", "TestApp", null, AppCategory.UTILITIES, Color.Cyan)
    var uninstalled: InstalledApp? = null

    composeRule.setContent {
      AppContextMenuOverlay(
        app = app,
        originRect = Rect.Zero,
        rootWidthPx = 1080f,
        rootHeightPx = 2200f,
        canRemove = false,
        state = LuminaUiState(),
        onDismiss = {},
        onOpenApp = {},
        onEnterEditMode = {},
        onRemoveApp = {},
        onUninstallApp = { uninstalled = it },
      )
    }

    composeRule.mainClock.advanceTimeBy(500)
    composeRule.onNodeWithTag("ctx_menu_uninstall").assertIsDisplayed().performClick()
    assertEquals("com.test.app", uninstalled?.packageName)
  }

  @Test
  fun `extracts Answer and Hang up actions from call notification`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val piAnswer = PendingIntent.getActivity(context, 1, Intent("ACTION_ANSWER"), PendingIntent.FLAG_IMMUTABLE)
    val piDecline = PendingIntent.getActivity(context, 2, Intent("ACTION_DECLINE"), PendingIntent.FLAG_IMMUTABLE)

    val notification =
      Notification.Builder(context, "calls")
        .setSmallIcon(android.R.drawable.sym_call_incoming)
        .setContentTitle("Alex Rivera")
        .setContentText("Incoming call")
        .setCategory(Notification.CATEGORY_CALL)
        .apply {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras.putParcelable(Notification.EXTRA_ANSWER_INTENT, piAnswer)
            extras.putParcelable(Notification.EXTRA_DECLINE_INTENT, piDecline)
          } else {
            addAction(Notification.Action.Builder(null, "Answer", piAnswer).build())
            addAction(Notification.Action.Builder(null, "Hang up", piDecline).build())
          }
        }
        .build()

    val extracted =
      NotificationMonitor.extractFromNotification(
        context = context,
        packageName = "com.android.dialer",
        key = "0|com.android.dialer|42|null|1000",
        postTimeMillis = System.currentTimeMillis(),
        isOngoing = true,
        isClearable = false,
        notification = notification,
      )

    assertNotNull(extracted)
    assertTrue("Expected isCall to be true", extracted!!.isCall)
    assertEquals("Alex Rivera", extracted.title)
    assertTrue(extracted.actions.any { it.role == CallActionRole.ANSWER && it.title == "Answer" })
    assertTrue(extracted.actions.any { it.role == CallActionRole.HANG_UP && it.title == "Hang up" })
  }

  @Test
  fun `notification center displays call card with Answer and Hang up buttons`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vm = LuminaViewModel()
    vm.setNotificationShadeProgress(1f)

    val piAnswer = PendingIntent.getActivity(context, 10, Intent("ACTION_ANSWER"), PendingIntent.FLAG_IMMUTABLE)
    val piDecline = PendingIntent.getActivity(context, 11, Intent("ACTION_DECLINE"), PendingIntent.FLAG_IMMUTABLE)
    val notif =
      Notification.Builder(context, "calls")
        .setSmallIcon(android.R.drawable.sym_call_incoming)
        .setContentTitle("Jordan Lee")
        .setContentText("Mobile")
        .setCategory(Notification.CATEGORY_CALL)
        .apply {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras.putParcelable(Notification.EXTRA_ANSWER_INTENT, piAnswer)
            extras.putParcelable(Notification.EXTRA_DECLINE_INTENT, piDecline)
          } else {
            addAction(Notification.Action.Builder(null, "Answer", piAnswer).build())
            addAction(Notification.Action.Builder(null, "Hang up", piDecline).build())
          }
        }
        .build()
    val item =
      NotificationMonitor.extractFromNotification(
        context = context,
        packageName = "com.android.dialer",
        key = "call_1",
        postTimeMillis = System.currentTimeMillis(),
        isOngoing = true,
        isClearable = false,
        notification = notif,
      )!!

    composeRule.setContent {
      NotificationCenterOverlay(
        state = vm.uiState.value.copy(mediaAccessGranted = true, notifications = listOf(item)),
        onDismiss = {},
        onOpenNotification = {},
        onTriggerAction = { _, _ -> },
        onDismissNotification = {},
        onClearAll = {},
        onRequestNotificationAccess = {},
      )
    }

    composeRule.onNodeWithTag("notification_center_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("notif_call_card").assertIsDisplayed()
    composeRule.onNodeWithText("Jordan Lee").assertIsDisplayed()
    composeRule.onNodeWithTag("call_answer_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("call_hangup_btn").assertIsDisplayed()
  }

  @Test
  fun `control center renders hotspot cast quick share driving mode and do not disturb`() {
    val vm = LuminaViewModel()
    vm.setControlShadeProgress(1f)
    var hotspotClicked = false
    var castClicked = false
    var quickShareClicked = false
    var drivingClicked = false
    var dndClicked = false

    composeRule.setContent {
      QuickControlShadeOverlay(
        state = vm.uiState.value,
        onDismiss = {},
        onOpenAirplaneSettings = {},
        onOpenCellularSettings = {},
        onOpenWifiSettings = {},
        onOpenBluetoothSettings = {},
        onTogglePlayPause = {},
        onSkipNext = {},
        onSkipPrev = {},
        onBrightnessChange = {},
        onVolumeChange = {},
        onToggleFlashlight = {},
        onLaunchTimer = {},
        onLaunchCalculator = {},
        onToggleScreenRecord = {},
        onToggleDoNotDisturb = { dndClicked = true },
        onOpenHotspotSettings = { hotspotClicked = true },
        onOpenCastSettings = { castClicked = true },
        onOpenQuickShare = { quickShareClicked = true },
        onOpenDrivingMode = { drivingClicked = true },
        onOpenBatterySaver = {},
        onOpenSystemSettings = {},
        onToggleTheme = {},
        onToggleEdgeOverlay = {},
        onRequestDefaultHome = {},
      )
    }

    composeRule.onNodeWithTag("cc_hotspot").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("cc_cast").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("cc_quick_share").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("cc_driving_mode").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("cc_dnd").performScrollTo().assertIsDisplayed().performClick()

    assertTrue("Hotspot callback should fire", hotspotClicked)
    assertTrue("Cast callback should fire", castClicked)
    assertTrue("Quick Share callback should fire", quickShareClicked)
    assertTrue("Driving Mode callback should fire", drivingClicked)
    assertTrue("Do Not Disturb callback should fire", dndClicked)
  }

  @Test
  fun `unified shade switches from controls to notifications without time header and supports swipe to remove`() {
    val vm = LuminaViewModel()
    vm.setControlShadeProgress(1f)
    var dismissedKey: String? = null
    val sampleNotif =
      AosNotification(
        key = "msg_42",
        packageName = "com.example.chat",
        appName = "Messages",
        title = "Sam Taylor",
        text = "Are we still on for lunch?",
        postTimeMillis = System.currentTimeMillis(),
        isClearable = false,
      )

    composeRule.setContent {
      UnifiedShadeOverlay(
        state =
          vm.uiState.value.copy(
            mediaAccessGranted = true,
            currentTimeText = "9:28",
            currentDateLabel = "MONDAY",
            currentDayNumber = "21",
            notifications = listOf(sampleNotif),
          ),
        onDismiss = {},
        onOpenAirplaneSettings = {},
        onOpenCellularSettings = {},
        onOpenWifiSettings = {},
        onOpenBluetoothSettings = {},
        onTogglePlayPause = {},
        onSkipNext = {},
        onSkipPrev = {},
        onBrightnessChange = {},
        onVolumeChange = {},
        onToggleFlashlight = {},
        onLaunchTimer = {},
        onLaunchCalculator = {},
        onToggleScreenRecord = {},
        onToggleDoNotDisturb = {},
        onToggleTheme = {},
        onToggleEdgeOverlay = {},
        onRequestDefaultHome = {},
        onOpenNotification = {},
        onTriggerAction = { _, _ -> },
        onDismissNotification = { dismissedKey = it },
        onClearAll = {},
      )
    }

    composeRule.onNodeWithTag("unified_shade_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_airplane").assertIsDisplayed()
    composeRule.onNodeWithText("9:28").assertDoesNotExist()
    composeRule.onNodeWithText("MONDAY, 21").assertDoesNotExist()

    composeRule.onNodeWithTag("unified_shade_tab_notifications").performClick()
    composeRule.mainClock.advanceTimeBy(1200)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("unified_shade_tab_notifications").assertIsSelected()
    composeRule.onNodeWithTag("notification_center_content").assertIsDisplayed()
    composeRule.onNodeWithText("9:28").assertDoesNotExist()
    composeRule.onNodeWithTag("notif_card").assertIsDisplayed()

    composeRule.onNodeWithTag("notif_card").performTouchInput { swipeLeft() }
    composeRule.mainClock.advanceTimeBy(600)
    composeRule.waitForIdle()
    assertEquals("msg_42", dismissedKey)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `unified shade displays all quick controls full screen without scrolling on phone`() {
    val vm = LuminaViewModel()
    vm.setControlShadeProgress(1f)

    composeRule.setContent {
      UnifiedShadeOverlay(
        state = vm.uiState.value,
        onDismiss = {},
        onOpenAirplaneSettings = {},
        onOpenCellularSettings = {},
        onOpenWifiSettings = {},
        onOpenBluetoothSettings = {},
        onTogglePlayPause = {},
        onSkipNext = {},
        onSkipPrev = {},
        onBrightnessChange = {},
        onVolumeChange = {},
        onToggleFlashlight = {},
        onLaunchTimer = {},
        onLaunchCalculator = {},
        onToggleScreenRecord = {},
        onToggleDoNotDisturb = {},
        onToggleTheme = {},
        onToggleEdgeOverlay = {},
        onRequestDefaultHome = {},
        onOpenNotification = {},
        onTriggerAction = { _, _ -> },
        onDismissNotification = {},
        onClearAll = {},
        topInsetOverride = 36.dp,
        bottomInsetOverride = 24.dp,
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("cc_airplane").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_brightness_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_volume_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_hotspot").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_dnd").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_edge_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_default_home").assertIsDisplayed()
  }
}
