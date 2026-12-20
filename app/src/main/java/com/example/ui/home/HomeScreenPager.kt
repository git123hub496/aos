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
import androidx.compose.foundation.pager.HorizontalPager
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
  onReorderTap: (Int, String) -> Unit,
  onMoveGridItem: (Int, Int, Int) -> Unit,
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
            onReorderTap = { id -> onReorderTap(0, id) },
            onMoveItem = { from, to -> onMoveGridItem(0, from, to) },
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
            onReorderTap = { id -> onReorderTap(1, id) },
            onMoveItem = { from, to -> onMoveGridItem(1, from, to) },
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
  onReorderTap: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onToggleWidget: (WidgetType) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val page0AndroidWidgets = remember(state.addedAndroidWidgets) {
    state.addedAndroidWidgets.filter { it.pageIndex == 0 }
  }
  val maxGridSlots = if (page0AndroidWidgets.isNotEmpty()) 8 else 16

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    val showWeather = state.visibleWidgets.contains(WidgetType.WEATHER)
    val showCalendar = state.visibleWidgets.contains(WidgetType.CALENDAR)

    if (showWeather || showCalendar) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        if (showWeather) {
          Box(modifier = Modifier.weight(1f)) {
            WeatherWidgetCard(
              state = state,
              onClick = { if (!state.isEditMode) onWeatherClick() },
            )
            if (state.isEditMode) {
              MinusRemoveBadge(onClick = { onToggleWidget(WidgetType.WEATHER) })
            }
          }
        }
        if (showCalendar) {
          Box(modifier = Modifier.weight(1f)) {
            CalendarAgendaWidgetCard(
              state = state,
              onClick = { if (!state.isEditMode) onCalendarClick() },
            )
            if (state.isEditMode) {
              MinusRemoveBadge(onClick = { onToggleWidget(WidgetType.CALENDAR) })
            }
          }
        }
      }
    }

    page0AndroidWidgets.take(1).forEach { widget ->
      Box(modifier = Modifier.fillMaxWidth()) {
        AndroidWidgetHostCard(
          widget = widget,
          hostManager = widgetHostManager,
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.isEditMode) {
          MinusRemoveBadge(onClick = { onRemoveAndroidWidget(widget.appWidgetId) })
        }
      }
    }

    HomeGridRows(
      items = state.page0Items.take(maxGridSlots),
      isEditMode = state.isEditMode,
      selectedReorderId = state.selectedReorderItemId,
      onLaunchApp = onLaunchApp,
      onOpenFolder = onOpenFolder,
      onOpenAppContextMenu = onOpenAppContextMenu,
      onRemoveItem = onRemoveItem,
      onReorderTap = onReorderTap,
      onMoveItem = onMoveItem,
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
  onReorderTap: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val page1AndroidWidgets = remember(state.addedAndroidWidgets) {
    state.addedAndroidWidgets.filter { it.pageIndex == 1 }
  }
  val maxGridSlots = if (page1AndroidWidgets.isNotEmpty()) 12 else 20

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    page1AndroidWidgets.take(2).forEach { widget ->
      Box(modifier = Modifier.fillMaxWidth()) {
        AndroidWidgetHostCard(
          widget = widget,
          hostManager = widgetHostManager,
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.isEditMode) {
          MinusRemoveBadge(onClick = { onRemoveAndroidWidget(widget.appWidgetId) })
        }
      }
    }

    HomeGridRows(
      items = state.page1Items.take(maxGridSlots),
      isEditMode = state.isEditMode,
      selectedReorderId = state.selectedReorderItemId,
      onLaunchApp = onLaunchApp,
      onOpenFolder = onOpenFolder,
      onOpenAppContextMenu = onOpenAppContextMenu,
      onRemoveItem = onRemoveItem,
      onReorderTap = onReorderTap,
      onMoveItem = onMoveItem,
      onRecordBounds = onRecordBounds,
    )
  }
}

@Composable
private fun HomeGridRows(
  items: List<HomeGridItem>,
  isEditMode: Boolean,
  selectedReorderId: String?,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: (String) -> Unit,
  onReorderTap: (String) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val rows = items.chunked(4)
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    rows.forEachIndexed { rowIndex, rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        rowItems.forEachIndexed { colIndex, item ->
          val flatIndex = rowIndex * 4 + colIndex
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            HomeGridSlot(
              item = item,
              index = flatIndex,
              totalCount = items.size,
              isEditMode = isEditMode,
              isSelected = selectedReorderId == item.id,
              onLaunchApp = onLaunchApp,
              onOpenFolder = onOpenFolder,
              onOpenAppContextMenu = onOpenAppContextMenu,
              onRemoveItem = { onRemoveItem(item.id) },
              onReorderTap = { onReorderTap(item.id) },
              onMoveByDelta = { delta ->
                val target = (flatIndex + delta).coerceIn(0, items.lastIndex)
                onMoveItem(flatIndex, target)
              },
              onRecordBounds = onRecordBounds,
            )
          }
        }
        repeat(4 - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun HomeGridSlot(
  item: HomeGridItem,
  index: Int,
  totalCount: Int,
  isEditMode: Boolean,
  isSelected: Boolean,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenAppContextMenu: (InstalledApp, String, String) -> Unit,
  onRemoveItem: () -> Unit,
  onReorderTap: () -> Unit,
  onMoveByDelta: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val tilt = jiggleAngle(isEditMode = isEditMode, seed = index)
  var dragOffsetX by remember { mutableFloatStateOf(0f) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  Box(
    modifier =
      Modifier
        .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
        .graphicsLayer {
          rotationZ = tilt
          if (isSelected) {
            scaleX = 1.08f
            scaleY = 1.08f
          }
        }
        .pointerInput(isEditMode, index, totalCount) {
          if (isEditMode) {
            detectDragGesturesAfterLongPress(
              onDrag = { change, dragAmount ->
                change.consume()
                dragOffsetX += dragAmount.x
                dragOffsetY += dragAmount.y
              },
              onDragEnd = {
                val colShift = (dragOffsetX / 170f).roundToInt()
                val rowShift = (dragOffsetY / 190f).roundToInt() * 4
                val delta = colShift + rowShift
                if (delta != 0) onMoveByDelta(delta)
                dragOffsetX = 0f
                dragOffsetY = 0f
              },
              onDragCancel = {
                dragOffsetX = 0f
                dragOffsetY = 0f
              },
            )
          }
        },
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
                    if (isEditMode) onReorderTap() else onLaunchApp(item.app)
                  },
                )
              },
        ) {
          Box(
            modifier =
              if (isSelected) Modifier.border(2.dp, LuminaCyan, LuminaSquircleShape)
              else Modifier,
          ) {
            LuminaSquircleIcon(app = item.app, size = 62.dp)
          }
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
          isSelected = isSelected,
          onTap = { if (isEditMode) onReorderTap() else onOpenFolder(item.folder.id) },
        )
      }
    }

    if (isEditMode) {
      MinusRemoveBadge(
        onClick = onRemoveItem,
        modifier = Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp),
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
