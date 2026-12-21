package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AddedAndroidWidget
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
import kotlin.math.roundToInt

@Composable
fun LuminaHomeWorkspace(
  state: LuminaUiState,
  pagerState: PagerState,
  hasPageOne: Boolean,
  widgetHostManager: LauncherWidgetHostManager,
  onLaunchApp: (InstalledApp) -> Unit,
  onWeatherWidgetClick: () -> Unit,
  onCalendarWidgetClick: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenCategory: (AppCategory) -> Unit,
  onOpenSpotlight: () -> Unit,
  onOpenAppContextMenu: (InstalledApp, Int, String?, String?) -> Unit,
  onEnterEditMode: () -> Unit,
  onExitEditMode: () -> Unit,
  onOpenWidgetDrawer: () -> Unit,
  onRemoveItem: (Int, String) -> Unit,
  onMoveGridItem: (Int, Int, Int) -> Unit,
  onPersistPageOrder: (Int) -> Unit,
  onMoveWidget: (List<String>, Int, Int) -> Unit,
  onPersistWidgetOrder: () -> Unit,
  onMoveHubApp: (AppCategory, List<String>, Int, Int) -> Unit,
  onPersistHubOrder: (AppCategory) -> Unit,
  onToggleWidget: (WidgetType) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 36.dp) statusTop else 36.dp
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val hubPageIndex = if (hasPageOne) 2 else 1

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .padding(top = safeTop + 6.dp, bottom = navBottom + 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Top Edit Mode Controls (+ Edit / Done)
    AnimatedVisibility(
      visible = state.isEditMode,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .height(36.dp)
              .testTag("edit_add_btn")
              .clickable(onClick = onOpenWidgetDrawer),
          shape = RoundedCornerShape(50),
          blurRadius = 24.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Edit home", tint = Color.White, modifier = Modifier.size(18.dp))
            Text("Edit", style = MaterialTheme.typography.labelMedium.copy(color = Color.White))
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

    // Dynamic Horizontal Pager: 2 pages (Home, App Library) unless Page 2 has items/widgets
    HorizontalPager(
      state = pagerState,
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
                if (dragY > 56f) change.consume()
              },
              onDragEnd = {
                if (dragY > 68f) onOpenSpotlight()
              },
            )
          },
    ) { page ->
      when {
        page == 0 ->
          HomePageZero(
            state = state,
            widgetHostManager = widgetHostManager,
            onLaunchApp = onLaunchApp,
            onWeatherClick = onWeatherWidgetClick,
            onCalendarClick = onCalendarWidgetClick,
            onOpenFolder = onOpenFolder,
            onOpenAppContextMenu = { app, itemId, key -> onOpenAppContextMenu(app, 0, itemId, key) },
            onRemoveItem = { id -> onRemoveItem(0, id) },
            onMoveItem = { from, to -> onMoveGridItem(0, from, to) },
            onPersistOrder = { onPersistPageOrder(0) },
            onMoveWidget = onMoveWidget,
            onPersistWidgetOrder = onPersistWidgetOrder,
            onToggleWidget = onToggleWidget,
            onRemoveAndroidWidget = onRemoveAndroidWidget,
            onRecordBounds = onRecordBounds,
          )
        hasPageOne && page == 1 ->
          HomePageOne(
            state = state,
            widgetHostManager = widgetHostManager,
            onLaunchApp = onLaunchApp,
            onOpenFolder = onOpenFolder,
            onOpenAppContextMenu = { app, itemId, key -> onOpenAppContextMenu(app, 1, itemId, key) },
            onRemoveItem = { id -> onRemoveItem(1, id) },
            onMoveItem = { from, to -> onMoveGridItem(1, from, to) },
            onPersistOrder = { onPersistPageOrder(1) },
            onMoveWidget = onMoveWidget,
            onPersistWidgetOrder = onPersistWidgetOrder,
            onRemoveAndroidWidget = onRemoveAndroidWidget,
            onRecordBounds = onRecordBounds,
          )
        else ->
          AppHubPage(
            state = state,
            onLaunchApp = onLaunchApp,
            onOpenCategory = onOpenCategory,
            onOpenSpotlight = onOpenSpotlight,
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

    // Floating Liquid Glass Dock (4 real installed apps at 60dp matching 4x4 grid size)
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
          .height(88.dp)
          .testTag("glass_dock"),
      shape = LuminaSquircleShape,
      blurRadius = 28.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        state.dockApps.forEach { app ->
          val key = "dock_${app.id}"
          LuminaSquircleIcon(
            app = app,
            size = 62.dp,
            modifier =
              Modifier
                .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
                .testTag("dock_app_${app.packageName}")
                .clickable { onLaunchApp(app) },
          )
        }
      }
    }
  }
}

/** One reorderable widget on a home page. */
private sealed interface WidgetEntry {
  val id: String
  val span: Int

  data class BuiltIn(val type: WidgetType) : WidgetEntry {
    override val id = "w_${type.name}"
    override val span = 1
  }

  data class Android(val widget: AddedAndroidWidget) : WidgetEntry {
    override val id = "a_${widget.appWidgetId}"
    override val span = 2
  }
}

@Composable
private fun HomeWidgetsGrid(
  entries: List<WidgetEntry>,
  state: LuminaUiState,
  widgetHostManager: LauncherWidgetHostManager,
  onWeatherClick: () -> Unit,
  onCalendarClick: () -> Unit,
  onToggleWidget: (WidgetType) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onMoveWidget: (List<String>, Int, Int) -> Unit,
  onPersistWidgetOrder: () -> Unit,
) {
  if (entries.isEmpty()) return
  val ids = entries.map { it.id }
  ReorderableGrid(
    items = entries,
    key = { it.id },
    columns = 2,
    dragEnabled = state.isEditMode,
    onMove = { from, to -> onMoveWidget(ids, from, to) },
    onDragEnd = onPersistWidgetOrder,
    horizontalSpacing = 18.dp,
    verticalSpacing = 12.dp,
    spanOf = { it.span },
  ) { entry, _ ->
    Box(modifier = Modifier.fillMaxWidth()) {
      when (entry) {
        is WidgetEntry.BuiltIn ->
          when (entry.type) {
            WidgetType.WEATHER -> {
              WeatherWidgetCard(state = state, onClick = { if (!state.isEditMode) onWeatherClick() })
              if (state.isEditMode) MinusRemoveBadge(onClick = { onToggleWidget(WidgetType.WEATHER) })
            }
            WidgetType.CALENDAR -> {
              CalendarAgendaWidgetCard(state = state, onClick = { if (!state.isEditMode) onCalendarClick() })
              if (state.isEditMode) MinusRemoveBadge(onClick = { onToggleWidget(WidgetType.CALENDAR) })
            }
          }
        is WidgetEntry.Android -> {
          AndroidWidgetHostCard(
            widget = entry.widget,
            hostManager = widgetHostManager,
            modifier = Modifier.fillMaxWidth(),
          )
          if (state.isEditMode) {
            MinusRemoveBadge(onClick = { onRemoveAndroidWidget(entry.widget.appWidgetId) })
          }
        }
      }
    }
  }
}

private fun orderedWidgets(
  entries: List<WidgetEntry>,
  saved: List<String>,
): List<WidgetEntry> {
  if (saved.isEmpty()) return entries
  val rank = saved.withIndex().associate { it.value to it.index }
  return entries.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
}

@Composable
private fun HomePageZero(
  state: LuminaUiState,
  widgetHostManager: LauncherWidgetHostManager,
  onLaunchApp: (InstalledApp) -> Unit,
  onWeatherClick: () -> Unit,
  onCalendarClick: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onPersistOrder: () -> Unit,
  onMoveWidget: (List<String>, Int, Int) -> Unit,
  onPersistWidgetOrder: () -> Unit,
  onToggleWidget: (WidgetType) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val page0AndroidWidgets = remember(state.addedAndroidWidgets) {
    state.addedAndroidWidgets.filter { it.pageIndex == 0 }
  }
  val maxGridSlots = if (page0AndroidWidgets.isNotEmpty()) 8 else 16

  val widgetEntries =
    remember(state.visibleWidgets, page0AndroidWidgets, state.widgetOrder) {
      val all =
        buildList<WidgetEntry> {
          if (state.visibleWidgets.contains(WidgetType.WEATHER)) add(WidgetEntry.BuiltIn(WidgetType.WEATHER))
          if (state.visibleWidgets.contains(WidgetType.CALENDAR)) add(WidgetEntry.BuiltIn(WidgetType.CALENDAR))
          page0AndroidWidgets.take(1).forEach { add(WidgetEntry.Android(it)) }
        }
      orderedWidgets(all, state.widgetOrder)
    }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    HomeWidgetsGrid(
      entries = widgetEntries,
      state = state,
      widgetHostManager = widgetHostManager,
      onWeatherClick = onWeatherClick,
      onCalendarClick = onCalendarClick,
      onToggleWidget = onToggleWidget,
      onRemoveAndroidWidget = onRemoveAndroidWidget,
      onMoveWidget = onMoveWidget,
      onPersistWidgetOrder = onPersistWidgetOrder,
    )

    HomeGridRows(
      items = state.page0Items.take(maxGridSlots),
      isEditMode = state.isEditMode,
      onLaunchApp = onLaunchApp,
      onOpenFolder = onOpenFolder,
      onOpenAppContextMenu = onOpenAppContextMenu,
      onRemoveItem = onRemoveItem,
      onMoveItem = onMoveItem,
      onPersistOrder = onPersistOrder,
      onRecordBounds = onRecordBounds,
    )
  }
}

@Composable
private fun HomePageOne(
  state: LuminaUiState,
  widgetHostManager: LauncherWidgetHostManager,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onPersistOrder: () -> Unit,
  onMoveWidget: (List<String>, Int, Int) -> Unit,
  onPersistWidgetOrder: () -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val page1AndroidWidgets = remember(state.addedAndroidWidgets) {
    state.addedAndroidWidgets.filter { it.pageIndex == 1 }
  }
  val maxGridSlots = if (page1AndroidWidgets.isNotEmpty()) 12 else 20
  val widgetEntries =
    remember(page1AndroidWidgets, state.widgetOrder) {
      orderedWidgets(
        page1AndroidWidgets.take(2).map { WidgetEntry.Android(it) },
        state.widgetOrder,
      )
    }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    HomeWidgetsGrid(
      entries = widgetEntries,
      state = state,
      widgetHostManager = widgetHostManager,
      onWeatherClick = {},
      onCalendarClick = {},
      onToggleWidget = {},
      onRemoveAndroidWidget = onRemoveAndroidWidget,
      onMoveWidget = onMoveWidget,
      onPersistWidgetOrder = onPersistWidgetOrder,
    )

    HomeGridRows(
      items = state.page1Items.take(maxGridSlots),
      isEditMode = state.isEditMode,
      onLaunchApp = onLaunchApp,
      onOpenFolder = onOpenFolder,
      onOpenAppContextMenu = onOpenAppContextMenu,
      onRemoveItem = onRemoveItem,
      onMoveItem = onMoveItem,
      onPersistOrder = onPersistOrder,
      onRecordBounds = onRecordBounds,
    )
  }
}

@Composable
private fun HomeGridRows(
  items: List<HomeGridItem>,
  isEditMode: Boolean,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onPersistOrder: () -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  ReorderableGrid(
    items = items,
    key = { it.id },
    columns = 4,
    dragEnabled = isEditMode,
    onMove = onMoveItem,
    onDragEnd = onPersistOrder,
    horizontalSpacing = 16.dp,
    verticalSpacing = 12.dp,
  ) { item, dragging ->
    HomeGridSlot(
      item = item,
      index = items.indexOfFirst { it.id == item.id },
      isEditMode = isEditMode,
      dragging = dragging,
      onLaunchApp = onLaunchApp,
      onOpenFolder = onOpenFolder,
      onOpenAppContextMenu = onOpenAppContextMenu,
      onRemoveItem = { onRemoveItem(item.id) },
      onRecordBounds = onRecordBounds,
    )
  }
}

@Composable
private fun HomeGridSlot(
  item: HomeGridItem,
  index: Int,
  isEditMode: Boolean,
  dragging: Boolean,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: () -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val tilt = if (dragging) 0f else jiggleAngle(isEditMode = isEditMode, seed = index.coerceAtLeast(0))

  Box(
    modifier = Modifier.fillMaxWidth().graphicsLayer { rotationZ = tilt },
    contentAlignment = Alignment.TopCenter,
  ) {
    when (item) {
      is HomeGridItem.AppItem -> {
        val key = "app_${item.app.id}"
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(5.dp),
          modifier =
            Modifier
              .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
              .testTag("home_app_${item.app.packageName}")
              .pointerInput(isEditMode, item.id) {
                detectTapGestures(
                  onLongPress = {
                    if (!isEditMode) onOpenAppContextMenu(item.app, item.id, key)
                  },
                  onTap = {
                    if (!isEditMode) onLaunchApp(item.app)
                  },
                )
              },
        ) {
          LuminaSquircleIcon(app = item.app, size = 62.dp)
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

      is HomeGridItem.FolderItem -> {
        FolderMiniIcon(
          folder = item.folder,
          isSelected = false,
          onTap = { if (!isEditMode) onOpenFolder(item.folder.id) },
        )
      }
    }

    if (isEditMode) {
      MinusRemoveBadge(
        onClick = onRemoveItem,
        modifier = Modifier.align(Alignment.TopStart).offset(x = 4.dp, y = (-4).dp),
      )
    }
  }
}

@Composable
private fun FolderMiniIcon(
  folder: FolderData,
  isSelected: Boolean,
  onTap: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
    modifier = Modifier.testTag("folder_${folder.id}").clickable(onClick = onTap),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .size(62.dp)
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
          folder.apps.take(2).forEach { app -> LuminaSquircleIcon(app = app, size = 21.dp) }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          folder.apps.drop(2).take(2).forEach { app -> LuminaSquircleIcon(app = app, size = 21.dp) }
        }
      }
    }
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
