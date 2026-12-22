package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.unit.Dp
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
  onResizeWidget: (itemId: String, cols: Int, rows: Int) -> Unit,
  onRemoveAndroidWidget: (Int) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 36.dp) statusTop else 36.dp
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val hubPageIndex = if (hasPageOne) 2 else 1

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val rootWidthDp = maxWidth.value
    val columns = HomeGridLayoutEngine.columnsForWidthDp(rootWidthDp)
    val dockMaxWidth =
      when {
        rootWidthDp >= 840f -> 580.dp
        rootWidthDp >= 540f -> 490.dp
        else -> 460.dp
      }
    val dockMaxApps = HomeGridLayoutEngine.dockMaxAppsForWidthDp(rootWidthDp)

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
            UnifiedHomeGridPage(
              items = state.page0Items,
              columns = columns,
              state = state,
              widgetHostManager = widgetHostManager,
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

      // Floating Liquid Glass Dock (adaptive max width on tablets & foldables)
      LiquidGlassSurface(
        modifier =
          Modifier
            .widthIn(max = dockMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(88.dp)
            .testTag("glass_dock"),
        shape = LuminaSquircleShape,
        blurRadius = 28.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          state.dockApps.take(dockMaxApps).forEach { app ->
            val key = "dock_${app.id}"
            LuminaSquircleIcon(
              app = app,
              size = state.iconSize.iconDp.dp,
              iconStyle = state.iconStyle,
              iconTintColor = state.iconTint.color,
              styledBitmap = state.styledIcons[app.id],
              modifier =
                Modifier
                  .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
                  .testTag("dock_app_${app.packageName}")
                  .combinedClickable(
                    onClick = { onLaunchApp(app) },
                    onLongClick = { onOpenAppContextMenu(app, -1, null, key) },
                  ),
            )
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
