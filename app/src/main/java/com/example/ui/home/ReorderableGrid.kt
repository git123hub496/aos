package com.example.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.LuminaMotion
import kotlin.math.hypot

/**
 * A grid whose items can be picked up with a long press and dragged to a new position. Other
 * items glide and reflow automatically around widgets and apps while dragging.
 *
 * When [onItemLongPress] is supplied, holding an item without dragging triggers [onItemLongPress]
 * (e.g. to open the context menu), and sliding past 14.dp invokes [onDragBegin] and begins live
 * drag-and-drop reordering.
 */
@Composable
fun <T : Any> ReorderableGrid(
  items: List<T>,
  key: (T) -> String,
  columns: Int,
  dragEnabled: Boolean,
  onMove: (from: Int, to: Int) -> Unit,
  onDragEnd: () -> Unit,
  modifier: Modifier = Modifier,
  horizontalSpacing: Dp = 16.dp,
  verticalSpacing: Dp = 12.dp,
  userScrollEnabled: Boolean = false,
  spanOf: (T) -> Int = { 1 },
  onItemLongPress: ((T, Int) -> Unit)? = null,
  onDragBegin: (() -> Unit)? = null,
  state: LazyGridState = rememberLazyGridState(),
  itemContent: @Composable (item: T, dragging: Boolean) -> Unit,
) {
  var pressedKey by remember { mutableStateOf<String?>(null) }
  var draggedKey by remember { mutableStateOf<String?>(null) }
  var startPointer by remember { mutableStateOf(Offset.Zero) }
  var pointer by remember { mutableStateOf(Offset.Zero) }
  var grabOffset by remember { mutableStateOf(Offset.Zero) }
  var moveLock by remember { mutableStateOf(false) }

  val currentItems by rememberUpdatedState(items)
  val currentOnMove by rememberUpdatedState(onMove)
  val currentOnEnd by rememberUpdatedState(onDragEnd)
  val currentOnLongPress by rememberUpdatedState(onItemLongPress)
  val currentOnDragBegin by rememberUpdatedState(onDragBegin)
  val dragThresholdPx = with(LocalDensity.current) { 14.dp.toPx() }

  // The list changed (our own move landed): allow the next swap.
  LaunchedEffect(items) { moveLock = false }

  LazyVerticalGrid(
    columns = GridCells.Fixed(columns),
    state = state,
    userScrollEnabled = userScrollEnabled && draggedKey == null,
    horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
    verticalArrangement = Arrangement.spacedBy(verticalSpacing),
    modifier =
      modifier.pointerInput(dragEnabled) {
        if (!dragEnabled) return@pointerInput
        detectDragGesturesAfterLongPress(
          onDragStart = { start ->
            val hit =
              state.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                start.x >= info.offset.x && start.x <= info.offset.x + info.size.width &&
                  start.y >= info.offset.y && start.y <= info.offset.y + info.size.height
              }
            if (hit != null) {
              val hitKey = hit.key as? String
              pressedKey = hitKey
              startPointer = start
              pointer = start
              grabOffset = Offset(start.x - hit.offset.x, start.y - hit.offset.y)
              val item = currentItems.getOrNull(hit.index)
              if (currentOnLongPress != null && item != null) {
                currentOnLongPress?.invoke(item, hit.index)
              } else {
                draggedKey = hitKey
                currentOnDragBegin?.invoke()
              }
            }
          },
          onDrag = { change, amount ->
            val pk = pressedKey ?: return@detectDragGesturesAfterLongPress
            change.consume()
            pointer += amount
            if (draggedKey == null) {
              val movedDist = hypot(pointer.x - startPointer.x, pointer.y - startPointer.y)
              if (movedDist >= dragThresholdPx) {
                draggedKey = pk
                currentOnDragBegin?.invoke()
              } else {
                return@detectDragGesturesAfterLongPress
              }
            }
            val dk = draggedKey ?: return@detectDragGesturesAfterLongPress
            if (moveLock) return@detectDragGesturesAfterLongPress
            val infos = state.layoutInfo.visibleItemsInfo
            val dragged = infos.firstOrNull { it.key == dk } ?: return@detectDragGesturesAfterLongPress
            val cx = pointer.x
            val cy = pointer.y
            val target =
              infos.firstOrNull { info ->
                info.key != dk &&
                  cx >= info.offset.x && cx <= info.offset.x + info.size.width &&
                  cy >= info.offset.y && cy <= info.offset.y + info.size.height
              }
            if (target != null && target.index != dragged.index &&
              dragged.index in currentItems.indices && target.index in currentItems.indices
            ) {
              moveLock = true
              currentOnMove(dragged.index, target.index)
            }
          },
          onDragEnd = {
            val wasDragging = draggedKey != null
            pressedKey = null
            draggedKey = null
            if (wasDragging) currentOnEnd()
          },
          onDragCancel = {
            val wasDragging = draggedKey != null
            pressedKey = null
            draggedKey = null
            if (wasDragging) currentOnEnd()
          },
        )
      },
  ) {
    items(
      items = items,
      key = { key(it) },
      span = { GridItemSpan(spanOf(it).coerceIn(1, columns)) },
    ) { item ->
      val k = key(item)
      val dragging = draggedKey == k
      val lift by animateFloatAsState(
        targetValue = if (dragging) 1.06f else 1f,
        animationSpec = LuminaMotion.snappyFloat(),
        label = "reorderLift",
      )
      Box(
        modifier =
          (if (dragging) Modifier else Modifier.animateItem())
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
              scaleX = lift
              scaleY = lift
              if (dragging) {
                val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k }
                if (info != null) {
                  translationX = pointer.x - grabOffset.x - info.offset.x
                  translationY = pointer.y - grabOffset.y - info.offset.y
                }
              }
            },
      ) {
        itemContent(item, dragging)
      }
    }
  }
}
