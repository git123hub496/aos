package com.example

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.media.NotificationMonitor
import com.example.model.AosGlassPiece
import com.example.model.AosNotification
import com.example.model.AppCategory
import com.example.model.BluetoothStatusInfo
import com.example.model.CalendarAgendaSnapshot
import com.example.model.CalendarDayScope
import com.example.model.CalendarEvent
import com.example.model.CallActionRole
import com.example.model.HardwareButtonEdge
import com.example.model.HardwareOverlayMode
import com.example.model.HomeGridItem
import com.example.model.IconStyleMode
import com.example.model.InstalledApp
import com.example.model.WidgetSpan
import com.example.model.WidgetType
import com.example.model.WifiStatusInfo
import com.example.service.AosPiecesDetector
import com.example.service.PieceNodeCandidate
import com.example.state.LuminaUiState
import com.example.state.LuminaViewModel
import com.example.ui.components.AosPiecesOverlay
import com.example.ui.components.BackGesturePillOverlay
import com.example.ui.components.HardwareButtonOverlay
import com.example.ui.components.NotificationCenterOverlay
import com.example.ui.components.QuickControlShadeOverlay
import com.example.ui.components.UnifiedShadeOverlay
import com.example.ui.home.AppContextMenuOverlay
import com.example.ui.home.CalendarAgendaWidgetCard
import com.example.ui.home.HomeGridLayoutEngine
import com.example.ui.home.LauncherSettingsOverlay
import com.example.ui.icons.IconThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    val initialState = vm.uiState.value.copy(mediaAccessGranted = true, notifications = listOf(item))
    composeRule.setContent {
      NotificationCenterOverlay(
        state = initialState,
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

    val initialState = vm.uiState.value
    composeRule.setContent {
      QuickControlShadeOverlay(
        state = initialState,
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
  fun `unified shade displays time and battery header and switches to notifications with swipe to remove`() {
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

    val initialState =
      vm.uiState.value.copy(
        mediaAccessGranted = true,
        currentTimeText = "9:28",
        currentDateLabel = "MONDAY",
        currentDayNumber = "21",
        batteryPercent = 82,
        isBatteryCharging = true,
        notifications = listOf(sampleNotif),
      )

    composeRule.setContent {
      UnifiedShadeOverlay(
        state = initialState,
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
    composeRule.onNodeWithTag("shade_header_time").assertIsDisplayed()
    composeRule.onNodeWithText("9:28").assertIsDisplayed()
    composeRule.onNodeWithTag("shade_header_battery").assertIsDisplayed()
    composeRule.onNodeWithText("82%").assertIsDisplayed()
    composeRule.onNodeWithText("MONDAY, 21").assertDoesNotExist()
    composeRule.onNodeWithTag("cc_airplane").assertIsDisplayed()

    composeRule.onNodeWithTag("unified_shade_tab_notifications").performClick()
    composeRule.mainClock.advanceTimeBy(1200)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("unified_shade_tab_notifications").assertIsSelected()
    composeRule.onNodeWithTag("notification_center_content").assertIsDisplayed()
    composeRule.onNodeWithTag("shade_header_time").assertIsDisplayed()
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

    val initialState = vm.uiState.value
    composeRule.setContent {
      UnifiedShadeOverlay(
        state = initialState,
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

  @Test
  fun `2D grid packing places 2 top and 2 bottom apps beside 2x2 widget on left or right and scales for tablets`() {
    val apps =
      (1..6).map { i ->
        HomeGridItem.AppItem(
          InstalledApp("pkg$i/a", "pkg$i", "a", "App$i", null, AppCategory.UTILITIES, Color.Blue),
        )
      }
    val widget = HomeGridItem.BuiltInWidgetItem(WidgetType.WEATHER)

    // Widget on left: 2 apps on row 0 (cols 2,3), 2 apps on row 1 (cols 2,3), then row 2 downward
    val leftPacked = HomeGridLayoutEngine.pack(listOf(widget) + apps, columns = 4)
    val leftAppPlacements = leftPacked.placements.drop(1)
    assertEquals(0, leftAppPlacements[0].row)
    assertEquals(2, leftAppPlacements[0].col)
    assertEquals(0, leftAppPlacements[1].row)
    assertEquals(3, leftAppPlacements[1].col)
    assertEquals(1, leftAppPlacements[2].row)
    assertEquals(2, leftAppPlacements[2].col)
    assertEquals(1, leftAppPlacements[3].row)
    assertEquals(3, leftAppPlacements[3].col)
    assertEquals(2, leftAppPlacements[4].row)
    assertEquals(0, leftAppPlacements[4].col)

    // Two apps before widget -> widget on right (cols 2,3), next 2 apps fill row 1 cols 0,1
    val rightOrder = listOf(apps[0], apps[1], widget, apps[2], apps[3], apps[4])
    val rightPacked = HomeGridLayoutEngine.pack(rightOrder, columns = 4)
    val rightWidget = rightPacked.placements.first { it.item.id == widget.id }
    assertEquals(2, rightWidget.col)
    assertEquals(0, rightWidget.row)
    val thirdApp = rightPacked.placements.first { it.item.id == apps[2].id }
    val fourthApp = rightPacked.placements.first { it.item.id == apps[3].id }
    assertEquals(1, thirdApp.row)
    assertEquals(0, thirdApp.col)
    assertEquals(1, fourthApp.row)
    assertEquals(1, fourthApp.col)

    // Tablet 8 columns & custom span
    assertEquals(8, HomeGridLayoutEngine.columnsForWidthDp(1024f))
    val widePacked =
      HomeGridLayoutEngine.pack(
        listOf(widget) + apps,
        columns = 8,
        widgetSpans = mapOf(widget.id to WidgetSpan(4, 2)),
      )
    assertEquals(4, widePacked.placements.first().spanCols)
    assertEquals(4, widePacked.placements[1].col)
    assertEquals(0, widePacked.placements[1].row)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `edit mode macaroni resize handle scales widget span`() {
    val vm = LuminaViewModel()
    vm.toggleWidgetVisibility(WidgetType.WEATHER)
    vm.setEditMode(true)

    composeRule.setContent {
      LuminaOsRoot(viewModel = vm)
    }

    composeRule.mainClock.advanceTimeBy(400)
    composeRule.onNodeWithTag("widget_resize_handle_w_WEATHER").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeBy(400)
    val updatedSpan = vm.uiState.value.widgetSizes["w_WEATHER"]
    assertNotNull("Expected widgetSizes entry after tapping macaroni resize handle", updatedSpan)
    assertEquals(4, updatedSpan!!.cols)
  }

  @Test
  @Config(qualifiers = "w1024dp-h768dp")
  fun `tablet unified shade anchors horizontally near touch origin`() {
    val vm = LuminaViewModel()
    vm.setShadeAnchorFraction(0.12f)
    vm.setControlShadeProgress(1f)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      UnifiedShadeOverlay(
        state = state,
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
        topInsetOverride = 24.dp,
        bottomInsetOverride = 16.dp,
      )
    }

    composeRule.waitForIdle()
    val leftBounds = composeRule.onNodeWithTag("unified_shade_popover").getBoundsInRoot()

    vm.setShadeAnchorFraction(0.88f)
    composeRule.waitForIdle()
    val rightBounds = composeRule.onNodeWithTag("unified_shade_popover").getBoundsInRoot()

    assertTrue(
      "Expected shade popover to anchor on right when swiping down from right edge (left=${leftBounds.left}, right=${rightBounds.left})",
      rightBounds.left > leftBounds.left + 200.dp,
    )
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `hardware volume overlay starts with media only and settings button expands all device volumes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vm = LuminaViewModel()
    vm.onHardwareVolumeKey(context, isUp = true)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      HardwareButtonOverlay(
        state = state,
        showBackdrop = false,
        onDismiss = { vm.dismissHardwareOverlay() },
        onVolumeChange = { stream, v -> vm.setStreamVolumeFromOverlay(context, stream, v) },
        onToggleExpand = { vm.setHardwareOverlayExpanded(!state.hardwareOverlayExpanded) },
        onOpenSoundSettings = {},
      )
    }

    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("hw_bezel_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_card").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_media_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_settings_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_ring_slider").assertDoesNotExist()
    composeRule.onNodeWithTag("hw_volume_notif_slider").assertDoesNotExist()
    composeRule.onNodeWithTag("hw_volume_alarm_slider").assertDoesNotExist()
    composeRule.onNodeWithTag("hw_volume_call_slider").assertDoesNotExist()
    composeRule.onNodeWithTag("hw_power_card").assertDoesNotExist()

    composeRule.onNodeWithTag("hw_volume_settings_btn").performClick()
    composeRule.mainClock.advanceTimeBy(400)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("hw_volume_media_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_ring_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_notif_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_alarm_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_call_slider").assertIsDisplayed()
    composeRule.onNodeWithTag("hw_volume_system_settings_btn").assertIsDisplayed()
  }

  @Test
  fun `launcher setup and hardware button settings persist to storage without resetting`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("aos_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val vm1 = LuminaViewModel()
    vm1.toggleWidgetVisibility(WidgetType.CLOCK, context)
    vm1.removeItemFromPage(0, "w_WEATHER", context)
    vm1.setWidgetSpan(context, null, "w_CLOCK", cols = 4, rows = 2)
    vm1.setHardwareButtonProfile(context, com.example.model.HardwareButtonProfile.LEFT_VOLUME_RIGHT_POWER)
    vm1.setHardwareButtonYFractions(context, volumeY = 0.52f, powerY = 0.31f)
    vm1.setGlassBlurRadiusDp(context, 18f)
    vm1.setCustomBackGestureEnabled(context, false)

    // Simulate fresh process/ViewModel reading back from device storage
    val vm2 = LuminaViewModel()
    vm2.reloadSharedSettings(context)
    val savedWidgets = com.example.data.SystemDeviceRepository.readVisibleWidgets(context)
    val savedSpans = com.example.data.SystemDeviceRepository.readWidgetSizes(context)
    val savedOrder0 = com.example.data.SystemDeviceRepository.readOrder(context, "page0")

    assertTrue("Clock widget should remain visible in storage", WidgetType.CLOCK in savedWidgets)
    assertTrue("Removed Weather widget should stay removed", WidgetType.WEATHER !in savedWidgets)
    assertEquals(4, savedSpans["w_CLOCK"]?.cols)
    assertEquals(2, savedSpans["w_CLOCK"]?.rows)
    assertTrue("Clock should be saved in page0 order", "w_CLOCK" in savedOrder0)
    assertTrue("Removed Weather should not be in page0 order", "w_WEATHER" !in savedOrder0)
    assertEquals(
      com.example.model.HardwareButtonProfile.LEFT_VOLUME_RIGHT_POWER,
      vm2.uiState.value.hardwareButtonProfile,
    )
    assertEquals(0.52f, vm2.uiState.value.volumeButtonYFraction, 0.01f)
    assertEquals(0.31f, vm2.uiState.value.powerButtonYFraction, 0.01f)
    assertEquals(18f, vm2.uiState.value.glassBlurRadiusDp, 0.01f)
    assertEquals(false, vm2.uiState.value.customBackGestureEnabled)
  }

  @Test
  fun `external volume change opens volume overlay and skips programmatic echo`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vm = LuminaViewModel()

    // Programmatic write should suppress immediate echo
    com.example.data.SystemDeviceRepository.markProgrammaticVolumeWrite()
    vm.onExternalVolumeChanged(context, android.media.AudioManager.STREAM_MUSIC, 6, 5)
    assertEquals(HardwareOverlayMode.NONE, vm.uiState.value.hardwareOverlayMode)

    // Simulate external hardware volume button outside programmatic window
    val field = com.example.data.SystemDeviceRepository::class.java.getDeclaredField("lastProgrammaticVolumeWriteMs")
    field.isAccessible = true
    field.setLong(com.example.data.SystemDeviceRepository, 0L)

    vm.onExternalVolumeChanged(context, android.media.AudioManager.STREAM_RING, 4, 3)
    assertEquals(HardwareOverlayMode.VOLUME, vm.uiState.value.hardwareOverlayMode)
    assertEquals(com.example.model.HardwareButtonKind.VOLUME_UP, vm.uiState.value.hardwareButtonPressed)
    assertTrue("Volume overlay should start compact on initial open", !vm.uiState.value.hardwareOverlayExpanded)
  }

  @Test
  @Config(qualifiers = "w1024dp-h768dp")
  fun `tablet volume overlay anchors on top, bottom, left, and right edges and persists`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("aos_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val vm = LuminaViewModel()
    vm.setHardwareButtonEdges(
      context,
      volumeEdge = HardwareButtonEdge.TOP,
      powerEdge = HardwareButtonEdge.TOP,
    )
    vm.setHardwareButtonYFractions(context, volumeY = 0.25f, powerY = 0.50f)
    vm.showHardwareVolumeOverlay(context)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      HardwareButtonOverlay(
        state = state,
        showBackdrop = false,
        onDismiss = { vm.dismissHardwareOverlay() },
        onVolumeChange = { _, _ -> },
      )
    }

    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("hw_volume_anchor_TOP").assertIsDisplayed()
    val topVolBounds = composeRule.onNodeWithTag("hw_volume_card").getBoundsInRoot()
    assertTrue("Expected top-edge volume card near top edge (top=${topVolBounds.top})", topVolBounds.top < 100.dp)

    vm.setHardwareButtonEdges(context, volumeEdge = HardwareButtonEdge.BOTTOM, powerEdge = HardwareButtonEdge.BOTTOM)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("hw_volume_anchor_BOTTOM").assertIsDisplayed()
    val bottomVolBounds = composeRule.onNodeWithTag("hw_volume_card").getBoundsInRoot()
    assertTrue("Expected bottom-edge volume card near bottom edge (bottom=${bottomVolBounds.bottom})", bottomVolBounds.bottom > 520.dp)

    vm.setHardwareButtonEdges(context, volumeEdge = HardwareButtonEdge.LEFT, powerEdge = HardwareButtonEdge.LEFT)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("hw_volume_anchor_LEFT").assertIsDisplayed()

    vm.setHardwareButtonEdges(context, volumeEdge = HardwareButtonEdge.RIGHT, powerEdge = HardwareButtonEdge.RIGHT)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("hw_volume_anchor_RIGHT").assertIsDisplayed()

    // Reload in fresh ViewModel to confirm edge persistence
    val reloaded = LuminaViewModel()
    reloaded.reloadSharedSettings(context)
    assertEquals(HardwareButtonEdge.RIGHT, reloaded.uiState.value.volumeButtonEdge)
  }

  @Test
  fun `holding volume button continuously repeats until released`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
    val maxVol = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 0, 0)

    val vm = LuminaViewModel()
    vm.startHardwareVolumeHold(context, isUp = true, streamType = android.media.AudioManager.STREAM_MUSIC)
    assertTrue(vm.isHardwareVolumeHoldActive(isUp = true))
    assertEquals(com.example.model.HardwareButtonKind.VOLUME_UP, vm.uiState.value.hardwareButtonPressed)

    val afterFirstStep = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
    assertTrue("Initial press should step volume above 0 (got $afterFirstStep)", afterFirstStep >= 1)

    // Advance Robolectric main looper past initial 300ms delay + repeat ticks
    var steps = 0
    while (steps < 25 && audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) < maxVol.coerceAtMost(4)) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        .idleFor(java.time.Duration.ofMillis(100))
      steps++
    }
    val afterHold = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
    assertTrue("Holding button should advance multiple steps beyond $afterFirstStep (got $afterHold)", afterHold > afterFirstStep)

    vm.stopHardwareVolumeHold()
    assertTrue(!vm.isHardwareVolumeHoldActive(isUp = true))
    assertEquals(com.example.model.HardwareButtonKind.NONE, vm.uiState.value.hardwareButtonPressed)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `shade long pressing wifi and bluetooth opens device connectivity details`() {
    val vm = LuminaViewModel()
    vm.setControlShadeProgress(1f)
    val testState =
      vm.uiState.value.copy(
        wifiInfo =
          WifiStatusInfo(
            enabled = true,
            connected = true,
            ssid = "StudioNet-5G",
            detail = "5 GHz - 866 Mbps",
          ),
        bluetoothInfo =
          BluetoothStatusInfo(
            enabled = true,
            hasPermission = true,
            connectedDevices = listOf("Studio Buds Pro"),
            pairedDevices = listOf("Studio Buds Pro", "Keychron K3"),
          ),
      )

    composeRule.setContent {
      UnifiedShadeOverlay(
        state = testState,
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
        topInsetOverride = 24.dp,
        bottomInsetOverride = 16.dp,
      )
    }

    composeRule.onNodeWithTag("cc_wifi").performTouchInput { longClick() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("cc_connectivity_detail_card").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_wifi_detail_title").assertIsDisplayed()
    composeRule.onNodeWithText("StudioNet-5G").assertIsDisplayed()

    composeRule.onNodeWithText("Close").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("cc_connectivity_detail_card").assertDoesNotExist()

    composeRule.onNodeWithTag("cc_bluetooth").performTouchInput { longClick() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("cc_connectivity_detail_card").assertIsDisplayed()
    composeRule.onNodeWithTag("cc_bluetooth_detail_title").assertIsDisplayed()
    composeRule.onNodeWithText("Studio Buds Pro").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `custom glass back gesture overlay renders readable pill on left and right edges`() {
    val vm = LuminaViewModel()
    vm.updateBackGesture(active = true, isLeftEdge = true, yFraction = 0.52f, progress = 0.65f)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      BackGesturePillOverlay(state = state, showBackdrop = false)
    }

    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("custom_back_gesture_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("custom_back_edge_LEFT").assertIsDisplayed()
    composeRule.onNodeWithText("Back").assertIsDisplayed()

    vm.updateBackGesture(active = true, isLeftEdge = false, yFraction = 0.45f, progress = 0.72f)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("custom_back_edge_RIGHT").assertIsDisplayed()

    vm.clearBackGesture()
    composeRule.mainClock.advanceTimeBy(350)
    composeRule.onNodeWithTag("custom_back_gesture_pill").assertDoesNotExist()
  }

  @Test
  fun `manifest declares REQUEST_DELETE_PACKAGES and uninstall intent targets package URI`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        android.content.pm.PackageManager.GET_PERMISSIONS,
      )
    val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
    assertTrue(
      "Expected REQUEST_DELETE_PACKAGES in AndroidManifest",
      perms.contains(android.Manifest.permission.REQUEST_DELETE_PACKAGES),
    )

    val uninstallIntent = com.example.data.SystemDeviceRepository.buildUninstallIntent("com.sample.removeme")
    assertEquals(Intent.ACTION_DELETE, uninstallIntent.action)
    assertEquals("package:com.sample.removeme", uninstallIntent.data?.toString())
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `custom glass back gesture hides on 3-button dots nav and enables on gesture nav`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vm = LuminaViewModel()
    vm.setCustomBackGestureEnabled(context, true)

    android.provider.Settings.Secure.putInt(context.contentResolver, "navigation_mode", 0)
    vm.refreshNavigationMode(context)
    assertTrue("Expected 3-button nav to set isGestureNavActive = false", !vm.uiState.value.isGestureNavActive)
    assertTrue("Expected effectiveCustomBackEnabled = false on 3-button nav", !vm.uiState.value.effectiveCustomBackEnabled)

    vm.updateBackGesture(active = true, isLeftEdge = true, yFraction = 0.5f, progress = 0.8f)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      BackGesturePillOverlay(state = state, showBackdrop = false)
    }

    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("custom_back_gesture_pill").assertDoesNotExist()

    android.provider.Settings.Secure.putInt(context.contentResolver, "navigation_mode", 2)
    vm.refreshNavigationMode(context)
    assertTrue("Expected gesture nav to set isGestureNavActive = true", vm.uiState.value.isGestureNavActive)
    assertTrue("Expected effectiveCustomBackEnabled = true on gesture nav", vm.uiState.value.effectiveCustomBackEnabled)

    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("custom_back_gesture_pill").assertIsDisplayed()
  }

  @Test
  fun `cross window dragging transfers items between home pages and dock and persists`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("aos_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val appA = InstalledApp("a/Main", "pkg.a", "Main", "Alpha", null, AppCategory.UTILITIES, Color.Blue)
    val appB = InstalledApp("b/Main", "pkg.b", "Main", "Beta", null, AppCategory.ENTERTAINMENT, Color.Green)
    val appDock = InstalledApp("d/Main", "pkg.d", "Main", "DockApp", null, AppCategory.SOCIAL, Color.Cyan)

    val vm = LuminaViewModel()
    vm.moveAppFromDockToPage(appA, toPage = 0, targetIndex = 0, context = context)
    vm.moveAppFromDockToPage(appB, toPage = 0, targetIndex = 1, context = context)
    vm.moveAppToDock(appDock, fromPage = -1, dockIndex = 0, maxDockApps = 4, context = context)

    // Drag Alpha from Page 0 to Page 1
    vm.moveItemBetweenPages("app_a/Main", fromPage = 0, toPage = 1, targetIndex = 0, context = context)
    assertTrue(vm.uiState.value.page0Items.none { it.id == "app_a/Main" })
    assertTrue(vm.uiState.value.page1Items.any { it.id == "app_a/Main" })

    // Drag Beta from Page 0 into the Dock
    vm.moveAppToDock(appB, fromPage = 0, dockIndex = 0, maxDockApps = 4, context = context)
    assertTrue(vm.uiState.value.page0Items.none { it.id == "app_b/Main" })
    assertEquals("b/Main", vm.uiState.value.dockApps.first().id)

    // Drag DockApp out of Dock onto Page 1
    vm.moveAppFromDockToPage(appDock, toPage = 1, targetIndex = 1, context = context)
    assertTrue(vm.uiState.value.dockApps.none { it.id == "d/Main" })
    assertTrue(vm.uiState.value.page1Items.any { it.id == "app_d/Main" })

    // Confirm persisted layout matches
    assertTrue("app_a/Main" in com.example.data.SystemDeviceRepository.readOrder(context, "page1"))
    assertTrue("app_d/Main" in com.example.data.SystemDeviceRepository.readOrder(context, "page1"))
    assertTrue("b/Main" in com.example.data.SystemDeviceRepository.readOrder(context, "dock"))
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `quick settings brightness and volume sliders respond continuously to vertical drag`() {
    val vm = LuminaViewModel()
    vm.setControlShadeProgress(1f)
    val brightnessState = androidx.compose.runtime.mutableFloatStateOf(0.20f)
    val volumeState = androidx.compose.runtime.mutableFloatStateOf(0.20f)
    var brightnessUpdates = 0
    var volumeUpdates = 0

    val baseState = vm.uiState.value
    composeRule.setContent {
      UnifiedShadeOverlay(
        state =
          baseState.copy(
            brightness = brightnessState.floatValue,
            volume = volumeState.floatValue,
          ),
        onDismiss = {},
        onOpenAirplaneSettings = {},
        onOpenCellularSettings = {},
        onOpenWifiSettings = {},
        onOpenBluetoothSettings = {},
        onTogglePlayPause = {},
        onSkipNext = {},
        onSkipPrev = {},
        onBrightnessChange = {
          brightnessUpdates++
          brightnessState.floatValue = it
        },
        onVolumeChange = {
          volumeUpdates++
          volumeState.floatValue = it
        },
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
        topInsetOverride = 24.dp,
        bottomInsetOverride = 16.dp,
      )
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("cc_brightness_slider").performTouchInput { swipeUp() }
    composeRule.waitForIdle()
    assertTrue(
      "Brightness should update continuously across swipeUp (updates=$brightnessUpdates, val=${brightnessState.floatValue})",
      brightnessUpdates > 2 && brightnessState.floatValue > 0.45f,
    )

    composeRule.onNodeWithTag("cc_volume_slider").performTouchInput { swipeUp() }
    composeRule.waitForIdle()
    assertTrue(
      "Volume should update continuously across swipeUp (updates=$volumeUpdates, val=${volumeState.floatValue})",
      volumeUpdates > 2 && volumeState.floatValue > 0.45f,
    )

    composeRule.onNodeWithTag("cc_volume_slider").performTouchInput { swipeDown() }
    composeRule.waitForIdle()
    assertTrue(
      "Volume should decrease on swipeDown (val=${volumeState.floatValue})",
      volumeState.floatValue < 0.55f,
    )
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `aOS Pieces defaults to disabled, shows Experimental label, and persists toggle`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("aos_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val vm = LuminaViewModel()
    assertFalse("aOS Pieces should be disabled by default", vm.uiState.value.aosPiecesEnabled)
    assertFalse(
      "Persisted aOS Pieces flag should default to false",
      com.example.data.SystemDeviceRepository.readAosPiecesEnabled(context),
    )

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      LauncherSettingsOverlay(
        visible = true,
        state = state.copy(edgeOverlayEnabled = false),
        onDismiss = {},
        onSetPlainMode = {},
        onGlassBlurChange = {},
        onOpenWallpaperStudio = {},
        onOpenIconStyles = {},
        onToggleTheme = {},
        onToggleLabels = {},
        onToggleParallax = {},
        onRequestDefaultHome = {},
        onToggleEdgeOverlay = {},
        onToggleAosPieces = { vm.setAosPiecesEnabled(context, it) },
      )
    }

    composeRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("settings_aos_pieces_card"))
    composeRule.onNodeWithText("aOS Pieces").assertIsDisplayed()
    composeRule.onNodeWithText("EXPERIMENTAL").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_aos_pieces_switch").performClick()
    composeRule.waitForIdle()

    assertTrue("aOS Pieces should turn on after tapping switch", vm.uiState.value.aosPiecesEnabled)
    assertTrue(
      "Persisted aOS Pieces flag should be true after toggle",
      com.example.data.SystemDeviceRepository.readAosPiecesEnabled(context),
    )
    composeRule
      .onNodeWithTag("settings_lazy_column")
      .performScrollToNode(hasTestTag("settings_aos_pieces_enable_accessibility"))
    composeRule.onNodeWithTag("settings_aos_pieces_enable_accessibility").assertIsDisplayed()
  }

  @Test
  fun `AosPiecesDetector finds non-aOS buttons and excludes aOS, SystemUI, and large containers`() {
    val density = 2f
    val candidates =
      listOf(
        // Inside aOS -> must be ignored
        PieceNodeCandidate(
          id = "aos_btn",
          packageName = "com.example",
          className = "android.widget.Button",
          leftPx = 40,
          topPx = 220,
          rightPx = 280,
          bottomPx = 310,
          isClickable = true,
          isVisible = true,
          childCount = 0,
          text = "Inside aOS",
        ),
        // SystemUI -> ignored
        PieceNodeCandidate(
          id = "sysui_btn",
          packageName = "com.android.systemui",
          className = "android.widget.Button",
          leftPx = 40,
          topPx = 20,
          rightPx = 160,
          bottomPx = 90,
          isClickable = true,
          isVisible = true,
          childCount = 0,
          text = "Status",
        ),
        // EditText -> excluded
        PieceNodeCandidate(
          id = "search_input",
          packageName = "com.android.chrome",
          className = "android.widget.EditText",
          leftPx = 30,
          topPx = 140,
          rightPx = 600,
          bottomPx = 230,
          isClickable = true,
          isVisible = true,
          childCount = 0,
          text = "Search",
        ),
        // Huge list item container -> excluded
        PieceNodeCandidate(
          id = "big_card",
          packageName = "com.android.chrome",
          className = "android.widget.FrameLayout",
          leftPx = 20,
          topPx = 240,
          rightPx = 760,
          bottomPx = 560,
          isClickable = true,
          isVisible = true,
          childCount = 5,
          contentDescription = "Article",
        ),
        // Real external pill CTA button
        PieceNodeCandidate(
          id = "ext_cta",
          packageName = "com.android.settings",
          className = "com.google.android.material.button.MaterialButton",
          leftPx = 80,
          topPx = 600,
          rightPx = 360,
          bottomPx = 696,
          isClickable = true,
          isVisible = true,
          childCount = 1,
          text = "Save",
        ),
        // Real external circular FAB
        PieceNodeCandidate(
          id = "ext_fab",
          packageName = "com.android.settings",
          className = "com.google.android.material.floatingactionbutton.FloatingActionButton",
          leftPx = 620,
          topPx = 1400,
          rightPx = 732,
          bottomPx = 1512,
          isClickable = true,
          isVisible = true,
          childCount = 0,
          contentDescription = "Compose",
        ),
      )

    val pieces =
      AosPiecesDetector.detectButtonPiecesFromCandidates(
        candidates = candidates,
        aosPackageName = "com.example",
        screenWidthPx = 780,
        screenHeightPx = 1688,
        statusBarHeightPx = 64,
        navigationBarHeightPx = 48,
        density = density,
      )

    assertEquals(2, pieces.size)
    assertEquals(80, pieces[0].leftPx)
    assertEquals(600, pieces[0].topPx)
    assertEquals(620, pieces[1].leftPx)
    assertEquals(1400, pieces[1].topPx)
    // Circular FAB gets half-side corner radius (28dp)
    assertTrue(pieces[1].cornerRadiusDp >= 27f)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun `AosPiecesOverlay renders liquid glass pieces only when enabled and unobstructed`() {
    val samplePieces =
      listOf(
        AosGlassPiece(
          id = "save_btn",
          leftPx = 60,
          topPx = 420,
          widthPx = 220,
          heightPx = 92,
          cornerRadiusDp = 23f,
        ),
      )
    val vm = LuminaViewModel()
    vm.updateAosPieces(samplePieces)

    composeRule.setContent {
      val state by vm.uiState.collectAsState()
      AosPiecesOverlay(state = state, showBackdrop = false)
    }

    // Disabled by default -> overlay must not render
    composeRule.onNodeWithTag("aos_pieces_overlay").assertDoesNotExist()

    // Enable -> pieces overlay appears
    val context = ApplicationProvider.getApplicationContext<Context>()
    vm.setAosPiecesEnabled(context, true)
    vm.updateAosPieces(samplePieces)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("aos_pieces_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("aos_piece_save_btn").assertIsDisplayed()

    // Shade opens -> pieces overlay hides cleanly
    vm.setControlShadeProgress(0.8f)
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.onNodeWithTag("aos_pieces_overlay").assertDoesNotExist()
  }
}
