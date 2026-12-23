package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.AppCategory
import com.example.model.FolderData
import com.example.model.HomeGridItem
import com.example.model.InstalledApp
import com.example.model.WidgetType
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.icons.LuminaSquircleIcon
import com.example.ui.theme.LuminaCyan
import com.example.widgets.LauncherWidgetHostManager
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private data class CrossDragOverlayState(
  val item: HomeGridItem,
  val currentPage: Int, // 0, 1, or -1 (Dock)
  val pointerInRoot: Offset,
  val grabOffset: Offset,
  val slotWidthPx: Float,
  val slotHeightPx: Float,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LuminaHomeWorkspace(
  state: LuminaUiState,
  pagerState: PagerState,
  hasPageOne: Boolean,
  widgetHostManager: LauncherWidgetHostManager,
  onLaunchApp: (InstalledApp) -> Unit,
  onWeatherWidgetClick: () -> Unit,
  onCalendarWidgetClick: () -> Unit,
  onClockWidgetClick: () -> Unit,
  onBatteryWidgetClick: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrev: () -> Unit,
  onOpenMusicPlayer: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenCategory: (AppCategory) -> Unit,
  onOpenSpotlight: () -> Unit,
  onOpenAppContextMenu: (InstalledApp, Int, String?, String?) -> Unit,
  onDismissAppContextMenu: () -> Unit,
  onEnterEditMode: () -> Unit,
  onExitEditMode: () -> Unit,
  onToggleEditMenu: () -> Unit,
  onRemoveItem: (Int, String) -> Unit,
  onMoveGridItem: (Int, Int, Int) -> Unit,
  onPersistPageOrder: (Int) -> Unit,
  onForceShowPageOne: (Boolean) -> Unit = {},
  onMoveItemBetweenPages: (itemId: String, fromPage: Int, toPage: Int, targetIndex: Int) -> Unit = { _, _, _, _ -> },
  onMoveAppToDock: (app: InstalledApp, fromPage: Int, dockIndex: Int, maxDockApps: Int) -> Unit = { _, _, _, _ -> },
  onMoveAppFromDockToPage: (app: InstalledApp, toPage: Int, targetIndex: Int) -> Unit = { _, _, _ -> },
  onMoveDockApp: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
  onPersistAllLayouts: () -> Unit = {},
  onResizeWidget: (itemId: String, cols: Int, rows: Int) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 36.dp) statusTop else 36.dp
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val hubPageIndex = if (hasPageOne) 2 else 1
  val density = LocalDensity.current

  var activeDrag by remember { mutableStateOf<CrossDragOverlayState?>(null) }
  var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
  var dockBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
  var lastDockSwapMs by remember { mutableStateOf(0L) }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { rootOriginInRoot = it.positionInRoot() },
  ) {
    val rootWidthDp = maxWidth.value
    val rootWidthPx = with(density) { maxWidth.toPx() }
    val columns = HomeGridLayoutEngine.columnsForWidthDp(rootWidthDp)
    val dockMaxWidth =
      when {
        rootWidthDp >= 840f -> 580.dp
        rootWidthDp >= 540f -> 490.dp
        else -> 460.dp
      }
    val dockMaxApps = HomeGridLayoutEngine.dockMaxAppsForWidthDp(rootWidthDp)

    val edgeFlipZonePx = with(density) { 40.dp.toPx() }
    val dockSlopPx = with(density) { 18.dp.toPx() }
    val currentState by rememberUpdatedState(state)

    fun handleCrossDragMove(newPointerInRoot: Offset) {
      val cur = activeDrag ?: return
      var updatedDrag = cur.copy(pointerInRoot = newPointerInRoot)
      val appItem = cur.item as? HomeGridItem.AppItem

      if (appItem != null && !dockBoundsInRoot.isEmpty) {
        val inDockY = newPointerInRoot.y >= dockBoundsInRoot.top - dockSlopPx
        val inDockX = newPointerInRoot.x in (dockBoundsInRoot.left - dockSlopPx)..(dockBoundsInRoot.right + dockSlopPx)
        val dockApps = currentState.dockApps
        if (inDockY && inDockX) {
          val slotCount = dockApps.size.coerceAtMost(dockMaxApps).coerceAtLeast(1)
          val frac =
            ((newPointerInRoot.x - dockBoundsInRoot.left) / dockBoundsInRoot.width.coerceAtLeast(1f))
              .coerceIn(0f, 0.999f)
          val targetIdx = (frac * slotCount).toInt().coerceIn(0, (dockApps.size - 1).coerceAtLeast(0))

          if (cur.currentPage != -1) {
            onMoveAppToDock(appItem.app, cur.currentPage, targetIdx, dockMaxApps)
            updatedDrag = updatedDrag.copy(currentPage = -1)
          } else {
            val now = System.currentTimeMillis()
            if (now - lastDockSwapMs >= 95L) {
              val fromIdx = dockApps.indexOfFirst { it.id == appItem.app.id }
              if (fromIdx >= 0 && targetIdx in dockApps.indices && targetIdx != fromIdx) {
                lastDockSwapMs = now
                onMoveDockApp(fromIdx, targetIdx)
              }
            }
          }
        } else if (cur.currentPage == -1 && newPointerInRoot.y < dockBoundsInRoot.top - dockSlopPx * 1.4f) {
          val targetPage = pagerState.currentPage.coerceIn(0, 1)
          val destSize = if (targetPage == 0) currentState.page0Items.size else currentState.page1Items.size
          onMoveAppFromDockToPage(appItem.app, targetPage, destSize)
          updatedDrag = updatedDrag.copy(currentPage = targetPage)
        }
      }
      activeDrag = updatedDrag
    }

    fun finishCrossDrag() {
      if (activeDrag != null) {
        activeDrag = null
        onForceShowPageOne(false)
        onPersistAllLayouts()
      }
    }

    // Automatic edge dwell paging during cross-window drag (Page 0 <-> Page 1)
    LaunchedEffect(activeDrag != null) {
      if (activeDrag == null) return@LaunchedEffect
      var pendingZone = 0
      var enteredZoneAt = 0L
      var lastFlipAt = 0L
      while (activeDrag != null) {
        val drag = activeDrag ?: break
        val now = System.currentTimeMillis()
        if (drag.currentPage in 0..1 && !pagerState.isScrollInProgress && now - lastFlipAt >= 750L) {
          val zone =
            when {
              pagerState.currentPage == 0 &&
                drag.pointerInRoot.x >= rootOriginInRoot.x + rootWidthPx - edgeFlipZonePx -> 1
              pagerState.currentPage == 1 &&
                drag.pointerInRoot.x <= rootOriginInRoot.x + edgeFlipZonePx -> -1
              else -> 0
            }
          if (zone != pendingZone) {
            pendingZone = zone
            enteredZoneAt = now
          } else if (zone != 0 && now - enteredZoneAt >= 360L) {
            lastFlipAt = now
            pendingZone = 0
            if (zone == 1) {
              onForceShowPageOne(true)
              if (drag.currentPage == 0) {
                onMoveItemBetweenPages(drag.item.id, 0, 1, -1)
                activeDrag = drag.copy(currentPage = 1)
              }
              pagerState.animateScrollToPage(1)
            } else {
              if (drag.currentPage == 1) {
                onMoveItemBetweenPages(drag.item.id, 1, 0, -1)
                activeDrag = drag.copy(currentPage = 0)
              }
              pagerState.animateScrollToPage(0)
            }
          }
        } else {
          pendingZone = 0
        }
        delay(50L)
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(top = safeTop + 6.dp, bottom = navBottom + 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Edit Mode Controls (Edit -> Style Menu / Done)
      AnimatedVisibility(
        visible = state.isEditMode,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 840.dp)
              .padding(horizontal = 20.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassSurface(
            modifier =
              Modifier
                .height(36.dp)
                .testTag("edit_add_btn")
                .clickable(onClick = onToggleEditMenu),
            shape = RoundedCornerShape(50),
            blurRadius = 24.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = "Edit home", tint = Color.White, modifier = Modifier.size(16.dp))
              Text("Edit", style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold))
            }
          }

          LiquidGlassSurface(
            modifier =
              Modifier
                .height(36.dp)
                .testTag("edit_done_btn")
                .clickable(onClick = onExitEditMode),
            shape = RoundedCornerShape(50),
            blurRadius = 24.dp,
          ) {
            Text(
              text = "Done",
              style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
              modifier = Modifier.padding(horizontal = 18.dp),
            )
          }
        }
      }

      // Dynamic Horizontal Pager: Home Page(s) + App Library
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 2,
        userScrollEnabled = activeDrag == null,
        flingBehavior =
          PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
          ),
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .pointerInput(state.isEditMode) {
              detectTapGestures(
                onLongPress = { onEnterEditMode() },
                onTap = { if (state.isEditMode) onExitEditMode() },
              )
            }
            .pointerInput(Unit) {
              var dragY = 0f
              detectVerticalDragGestures(
                onDragStart = { dragY = 0f },
                onVerticalDrag = { change, dragAmount ->
                  dragY += dragAmount
                  if (abs(dragY) > 56f) change.consume()
                },
                onDragEnd = {
                  if (dragY > 68f) {
                    onOpenSpotlight()
                  }
                },
              )
            },
      ) { page ->
        when {
          page == 0 ->
            UnifiedHomeGridPage(
              items = state.page0Items,
              columns = columns,
              state = state,
              widgetHostManager = widgetHostManager,
              activeDragItemId = activeDrag?.item?.id,
              activeDragPointerInRoot = activeDrag?.pointerInRoot,
              onCrossWindowDragStart = { item, ptr, grab, slotW, slotH ->
                activeDrag = CrossDragOverlayState(item, 0, ptr, grab, slotW, slotH)
              },
              onCrossWindowDragMove = { _, ptr -> handleCrossDragMove(ptr) },
              onCrossWindowDragEnd = { finishCrossDrag() },
              onLaunchApp = onLaunchApp,
              onWeatherClick = onWeatherWidgetClick,
              onCalendarClick = onCalendarWidgetClick,
              onClockClick = onClockWidgetClick,
              onBatteryClick = onBatteryWidgetClick,
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = onSkipNext,
              onSkipPrev = onSkipPrev,
              onOpenMusicPlayer = onOpenMusicPlayer,
              onOpenFolder = onOpenFolder,
              onOpenAppContextMenu = { app, itemId, key -> onOpenAppContextMenu(app, 0, itemId, key) },
              onDismissAppContextMenu = onDismissAppContextMenu,
              onEnterEditMode = onEnterEditMode,
              onRemoveItem = { id -> onRemoveItem(0, id) },
              onMoveItem = { from, to -> onMoveGridItem(0, from, to) },
              onPersistOrder = { onPersistPageOrder(0) },
              onResizeWidget = onResizeWidget,
              onRemoveAndroidWidget = onRemoveAndroidWidget,
              onRecordBounds = onRecordBounds,
            )
          hasPageOne && page == 1 ->
            UnifiedHomeGridPage(
              items = state.page1Items,
              columns = columns,
              state = state,
              widgetHostManager = widgetHostManager,
              activeDragItemId = activeDrag?.item?.id,
              activeDragPointerInRoot = activeDrag?.pointerInRoot,
              onCrossWindowDragStart = { item, ptr, grab, slotW, slotH ->
                activeDrag = CrossDragOverlayState(item, 1, ptr, grab, slotW, slotH)
              },
              onCrossWindowDragMove = { _, ptr -> handleCrossDragMove(ptr) },
              onCrossWindowDragEnd = { finishCrossDrag() },
              onLaunchApp = onLaunchApp,
              onWeatherClick = onWeatherWidgetClick,
              onCalendarClick = onCalendarWidgetClick,
              onClockClick = onClockWidgetClick,
              onBatteryClick = onBatteryWidgetClick,
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = onSkipNext,
              onSkipPrev = onSkipPrev,
              onOpenMusicPlayer = onOpenMusicPlayer,
              onOpenFolder = onOpenFolder,
              onOpenAppContextMenu = { app, itemId, key -> onOpenAppContextMenu(app, 1, itemId, key) },
              onDismissAppContextMenu = onDismissAppContextMenu,
              onEnterEditMode = onEnterEditMode,
              onRemoveItem = { id -> onRemoveItem(1, id) },
              onMoveItem = { from, to -> onMoveGridItem(1, from, to) },
              onPersistOrder = { onPersistPageOrder(1) },
              onResizeWidget = onResizeWidget,
              onRemoveAndroidWidget = onRemoveAndroidWidget,
              onRecordBounds = onRecordBounds,
            )
          else ->
            AppHubPage(
              state = state,
              onLaunchApp = onLaunchApp,
              onOpenCategory = onOpenCategory,
              onOpenSpotlight = onOpenSpotlight,
              onOpenAppContextMenu = { app, key -> onOpenAppContextMenu(app, -1, null, key) },
              onRecordIconBounds = onRecordBounds,
            )
        }
      }

      // Floating Liquid Glass Search Pill directly above Dock (hidden on App Library page)
      if (pagerState.currentPage < hubPageIndex) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .height(34.dp)
              .onGloballyPositioned { onRecordBounds("home_search_pill", it.boundsInRoot()) }
              .testTag("home_search_pill")
              .clickable(onClick = onOpenSpotlight),
          shape = RoundedCornerShape(50),
          blurRadius = 28.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search",
              tint = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Search",
              style = MaterialTheme.typography.labelMedium.copy(
                color = Color.White.copy(alpha = 0.92f),
              ),
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }

      // Floating Liquid Glass Dock (supports long-press context menu AND cross-window dragging out/in/reorder)
      LiquidGlassSurface(
        modifier =
          Modifier
            .widthIn(max = dockMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(88.dp)
            .onGloballyPositioned { dockBoundsInRoot = it.boundsInRoot() }
            .testTag("glass_dock"),
        shape = LuminaSquircleShape,
        blurRadius = 28.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val dockDragThresholdPx = with(density) { 14.dp.toPx() }
          val iconPx = with(density) { state.iconSize.iconDp.dp.toPx() }
          state.dockApps.take(dockMaxApps).forEach { app ->
            androidx.compose.runtime.key(app.id) {
              val key = "dock_${app.id}"
              val isDraggedFromDock =
                activeDrag?.item?.id == "app_${app.id}" && activeDrag?.currentPage == -1
              var itemOriginInRoot by remember { mutableStateOf(Offset.Zero) }
              val currentOrigin by rememberUpdatedState(itemOriginInRoot)
              val currentEditMode by rememberUpdatedState(state.isEditMode)
              Box(
                modifier =
                  Modifier
                    .onGloballyPositioned {
                      itemOriginInRoot = it.positionInRoot()
                      onRecordBounds(key, it.boundsInRoot())
                    }
                    .testTag("dock_app_${app.packageName}")
                    .graphicsLayer { alpha = if (isDraggedFromDock) 0f else 1f }
                    .clickable(enabled = !state.isEditMode) { onLaunchApp(app) }
                    .pointerInput(app.id, dockMaxApps) {
                      var startLocal = Offset.Zero
                      var dragging = false
                      var grabOffset = Offset.Zero
                      detectDragGesturesAfterLongPress(
                        onDragStart = { start ->
                          startLocal = start
                          grabOffset = start
                          dragging = false
                          if (!currentEditMode) {
                            onOpenAppContextMenu(app, -1, null, key)
                          }
                        },
                        onDrag = { change, _ ->
                          change.consume()
                          val rootPtr = currentOrigin + change.position
                          if (!dragging) {
                            val dist = hypot(change.position.x - startLocal.x, change.position.y - startLocal.y)
                            if (dist >= dockDragThresholdPx) {
                              dragging = true
                              onDismissAppContextMenu()
                              activeDrag =
                                CrossDragOverlayState(
                                  item = HomeGridItem.AppItem(app),
                                  currentPage = -1,
                                  pointerInRoot = rootPtr,
                                  grabOffset = grabOffset,
                                  slotWidthPx = iconPx,
                                  slotHeightPx = iconPx,
                                )
                            } else {
                              return@detectDragGesturesAfterLongPress
                            }
                          }
                          handleCrossDragMove(rootPtr)
                        },
                        onDragEnd = { if (dragging) finishCrossDrag() },
                        onDragCancel = { if (dragging) finishCrossDrag() },
                      )
                    },
              ) {
                LuminaSquircleIcon(
                  app = app,
                  size = state.iconSize.iconDp.dp,
                  iconStyle = state.iconStyle,
                  iconTintColor = state.iconTint.color,
                  styledBitmap = state.styledIcons[app.id],
                )
              }
            }
          }
        }
      }
    }

    // Floating cross-window drag overlay (renders cleanly across pages and dock without clipping)
    activeDrag?.let { drag ->
      val relX = (drag.pointerInRoot.x - rootOriginInRoot.x - drag.grabOffset.x).roundToInt()
      val relY = (drag.pointerInRoot.y - rootOriginInRoot.y - drag.grabOffset.y).roundToInt()
      val slotWidthDp = with(density) { drag.slotWidthPx.toDp().coerceAtLeast(state.iconSize.iconDp.dp) }
      val slotHeightDp = with(density) { drag.slotHeightPx.toDp().coerceAtLeast(state.iconSize.iconDp.dp) }
      Box(
        modifier =
          Modifier
            .zIndex(50f)
            .offset { IntOffset(relX, relY) }
            .width(slotWidthDp)
            .graphicsLayer {
              scaleX = 1.08f
              scaleY = 1.08f
            },
        contentAlignment = Alignment.TopCenter,
      ) {
        when (val item = drag.item) {
          is HomeGridItem.AppItem -> {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              LuminaSquircleIcon(
                app = item.app,
                size = state.iconSize.iconDp.dp,
                iconStyle = state.iconStyle,
                iconTintColor = state.iconTint.color,
                styledBitmap = state.styledIcons[item.app.id],
              )
              if (state.showHomeLabels && drag.currentPage >= 0) {
                Text(
                  text = item.app.title,
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontSize = 11.5.sp,
                      color = Color.White,
                      shadow = Shadow(color = Color.Black.copy(alpha = 0.50f), blurRadius = 6f),
                    ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          is HomeGridItem.FolderItem -> {
            FolderMiniIcon(
              folder = item.folder,
              state = state,
              iconSize = state.iconSize.iconDp.dp,
              isSelected = true,
              onTap = {},
            )
          }
          is HomeGridItem.BuiltInWidgetItem -> {
            val span = state.widgetSizes[item.id] ?: com.example.model.WidgetSpan(2, 2)
            val cardH = (slotHeightDp - 20.dp).coerceAtLeast(68.dp)
            when (item.type) {
              WidgetType.WEATHER -> WeatherWidgetCard(state, {}, cardHeight = cardH, spanCols = span.cols, spanRows = span.rows, modifier = Modifier.fillMaxWidth())
              WidgetType.CALENDAR -> CalendarAgendaWidgetCard(state, {}, cardHeight = cardH, spanCols = span.cols, spanRows = span.rows, modifier = Modifier.fillMaxWidth())
              WidgetType.CLOCK -> ClockWidgetCard(state, {}, cardHeight = cardH, spanCols = span.cols, spanRows = span.rows, modifier = Modifier.fillMaxWidth())
              WidgetType.BATTERY -> BatteryWidgetCard(state, {}, cardHeight = cardH, spanCols = span.cols, spanRows = span.rows, modifier = Modifier.fillMaxWidth())
              WidgetType.MUSIC -> MusicNowPlayingWidgetCard(state, {}, {}, {}, {}, cardHeight = cardH, spanCols = span.cols, spanRows = span.rows, modifier = Modifier.fillMaxWidth())
            }
          }
          is HomeGridItem.AndroidWidgetItem -> {
            LiquidGlassSurface(
              modifier = Modifier.fillMaxWidth().height((slotHeightDp - 20.dp).coerceAtLeast(68.dp)),
              shape = LuminaSquircleShape,
              blurRadius = 24.dp,
            ) {
              Text(
                text = item.widget.label,
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UnifiedHomeGridPage(
  items: List<HomeGridItem>,
  columns: Int,
  state: LuminaUiState,
  widgetHostManager: LauncherWidgetHostManager,
  activeDragItemId: String?,
  activeDragPointerInRoot: Offset?,
  onCrossWindowDragStart: (item: HomeGridItem, pointerInRoot: Offset, grabOffset: Offset, slotWidthPx: Float, slotHeightPx: Float) -> Unit,
  onCrossWindowDragMove: (item: HomeGridItem, pointerInRoot: Offset) -> Unit,
  onCrossWindowDragEnd: () -> Unit,
  onLaunchApp: (InstalledApp) -> Unit,
  onWeatherClick: () -> Unit,
  onCalendarClick: () -> Unit,
  onClockClick: () -> Unit,
  onBatteryClick: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrev: () -> Unit,
  onOpenMusicPlayer: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onDismissAppContextMenu: () -> Unit,
  onEnterEditMode: () -> Unit,
  onRemoveItem: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onPersistOrder: () -> Unit,
  onResizeWidget: (itemId: String, cols: Int, rows: Int) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val rowUnitHeight = state.iconSize.iconDp.dp + if (state.showHomeLabels) 26.dp else 10.dp
  val horizontalPad = if (columns >= 6) 28.dp else 20.dp
  val horizontalSpacing = if (columns >= 6) 16.dp else 14.dp
  val verticalSpacing = if (columns >= 6) 14.dp else 12.dp

  Home2DReorderableGrid(
    items = items,
    widgetSpans = state.widgetSizes,
    columns = columns,
    rowUnitHeight = rowUnitHeight,
    horizontalSpacing = horizontalSpacing,
    verticalSpacing = verticalSpacing,
    onItemLongPress = { item ->
      if (!state.isEditMode) {
        when (item) {
          is HomeGridItem.AppItem -> {
            onOpenAppContextMenu(item.app, item.id, "app_${item.app.id}")
          }
          else -> {
            onEnterEditMode()
          }
        }
      }
    },
    onDragBegin = { onDismissAppContextMenu() },
    onMove = onMoveItem,
    onDragEnd = onPersistOrder,
    isGloballyDraggedId = { id -> id == activeDragItemId },
    activeDragItemId = activeDragItemId,
    activeDragPointerInRoot = activeDragPointerInRoot,
    onCrossWindowDragStart = onCrossWindowDragStart,
    onCrossWindowDragMove = onCrossWindowDragMove,
    onCrossWindowDragEnd = onCrossWindowDragEnd,
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = horizontalPad, vertical = 4.dp),
  ) { item, spanCols, spanRows, cardHeight, stepPxX, stepPxY, dragging ->
    val index = items.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    val tilt = if (dragging) 0f else jiggleAngle(isEditMode = state.isEditMode, seed = index)
    Box(
      modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = tilt },
      contentAlignment = Alignment.TopCenter,
    ) {
      when (item) {
        is HomeGridItem.BuiltInWidgetItem -> {
          when (item.type) {
            WidgetType.WEATHER -> {
              WeatherWidgetCard(
                state = state,
                onClick = { if (!state.isEditMode) onWeatherClick() },
                cardHeight = cardHeight,
                spanCols = spanCols,
                spanRows = spanRows,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            WidgetType.CALENDAR -> {
              CalendarAgendaWidgetCard(
                state = state,
                onClick = { if (!state.isEditMode) onCalendarClick() },
                cardHeight = cardHeight,
                spanCols = spanCols,
                spanRows = spanRows,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            WidgetType.CLOCK -> {
              ClockWidgetCard(
                state = state,
                onClick = { if (!state.isEditMode) onClockClick() },
                cardHeight = cardHeight,
                spanCols = spanCols,
                spanRows = spanRows,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            WidgetType.BATTERY -> {
              BatteryWidgetCard(
                state = state,
                onClick = { if (!state.isEditMode) onBatteryClick() },
                cardHeight = cardHeight,
                spanCols = spanCols,
                spanRows = spanRows,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            WidgetType.MUSIC -> {
              MusicNowPlayingWidgetCard(
                state = state,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrev = onSkipPrev,
                onOpenPlayer = { if (!state.isEditMode) onOpenMusicPlayer() },
                cardHeight = cardHeight,
                spanCols = spanCols,
                spanRows = spanRows,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
          if (state.isEditMode) {
            MinusRemoveBadge(
              onClick = { onRemoveItem(item.id) },
              modifier = Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-4).dp),
            )
            WidgetMacaroniResizeHandle(
              itemId = item.id,
              currentCols = spanCols,
              currentRows = spanRows,
              maxCols = columns,
              minCols = 2,
              cellStepPxX = stepPxX,
              cellStepPxY = stepPxY,
              onResize = { nextCols, nextRows -> onResizeWidget(item.id, nextCols, nextRows) },
            )
          }
        }

        is HomeGridItem.AndroidWidgetItem -> {
          AndroidWidgetHostCard(
            widget = item.widget,
            hostManager = widgetHostManager,
            cardHeight = cardHeight,
            showLabel = state.showHomeLabels,
            modifier = Modifier.fillMaxWidth(),
          )
          if (state.isEditMode) {
            MinusRemoveBadge(
              onClick = { onRemoveAndroidWidget(item.widget.appWidgetId) },
              modifier = Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-4).dp),
            )
            WidgetMacaroniResizeHandle(
              itemId = item.id,
              currentCols = spanCols,
              currentRows = spanRows,
              maxCols = columns,
              minCols = 2,
              cellStepPxX = stepPxX,
              cellStepPxY = stepPxY,
              onResize = { nextCols, nextRows -> onResizeWidget(item.id, nextCols, nextRows) },
            )
          }
        }

        is HomeGridItem.AppItem -> {
          val key = "app_${item.app.id}"
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier =
              Modifier
                .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
                .testTag("home_app_${item.app.packageName}")
                .clickable(enabled = !state.isEditMode) { onLaunchApp(item.app) },
          ) {
            LuminaSquircleIcon(
              app = item.app,
              size = state.iconSize.iconDp.dp,
              iconStyle = state.iconStyle,
              iconTintColor = state.iconTint.color,
              styledBitmap = state.styledIcons[item.app.id],
            )
            if (state.showHomeLabels) {
              Text(
                text = item.app.title,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    color = Color.White,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.50f), blurRadius = 6f),
                  ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (state.isEditMode) {
            MinusRemoveBadge(
              onClick = { onRemoveItem(item.id) },
              modifier = Modifier.align(Alignment.TopStart).offset(x = 4.dp, y = (-4).dp),
            )
          }
        }

        is HomeGridItem.FolderItem -> {
          FolderMiniIcon(
            folder = item.folder,
            state = state,
            iconSize = state.iconSize.iconDp.dp,
            isSelected = false,
            onTap = { if (!state.isEditMode) onOpenFolder(item.folder.id) },
          )
          if (state.isEditMode) {
            MinusRemoveBadge(
              onClick = { onRemoveItem(item.id) },
              modifier = Modifier.align(Alignment.TopStart).offset(x = 4.dp, y = (-4).dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FolderMiniIcon(
  folder: FolderData,
  state: LuminaUiState,
  iconSize: Dp,
  isSelected: Boolean,
  onTap: () -> Unit,
) {
  val miniSize = iconSize * 0.34f
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
    modifier = Modifier.testTag("folder_${folder.id}").clickable(onClick = onTap),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .size(iconSize)
          .then(
            if (isSelected) Modifier.border(2.dp, LuminaCyan, LuminaSquircleShape)
            else Modifier,
          ),
      shape = LuminaSquircleShape,
      blurRadius = 24.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          folder.apps.take(2).forEach { app ->
            LuminaSquircleIcon(
              app = app,
              size = miniSize,
              iconStyle = state.iconStyle,
              iconTintColor = state.iconTint.color,
              styledBitmap = state.styledIcons[app.id],
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          folder.apps.drop(2).take(2).forEach { app ->
            LuminaSquircleIcon(
              app = app,
              size = miniSize,
              iconStyle = state.iconStyle,
              iconTintColor = state.iconTint.color,
              styledBitmap = state.styledIcons[app.id],
            )
          }
        }
      }
    }
    if (state.showHomeLabels) {
      Text(
        text = folder.title,
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            color = Color.White,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.50f), blurRadius = 6f),
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MinusRemoveBadge(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(22.dp)
        .shadow(4.dp, CircleShape)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.88f))
        .border(0.5.dp, Color.White, CircleShape)
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.Remove,
      contentDescription = "Remove",
      tint = Color(0xFF0F172A),
      modifier = Modifier.size(14.dp),
    )
  }
}
