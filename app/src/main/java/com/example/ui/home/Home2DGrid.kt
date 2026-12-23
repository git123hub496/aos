package com.example.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.HomeGridItem
import com.example.model.WidgetSpan
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.LuminaMotion
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * True 2D home grid with smooth spring reflow around widgets (placing apps on both top and bottom
 * rows beside a 2x2 widget, and adapting columns automatically on foldables & tablets).
 */
@Composable
fun Home2DReorderableGrid(
  items: List<HomeGridItem>,
  widgetSpans: Map<String, WidgetSpan>,
  columns: Int,
  rowUnitHeight: Dp,
  horizontalSpacing: Dp,
  verticalSpacing: Dp,
  onItemLongPress: (HomeGridItem) -> Unit,
  onDragBegin: () -> Unit,
  onMove: (from: Int, to: Int) -> Unit,
  onDragEnd: () -> Unit,
  modifier: Modifier = Modifier,
  isGloballyDraggedId: (String) -> Boolean = { false },
  activeDragItemId: String? = null,
  activeDragPointerInRoot: Offset? = null,
  onCrossWindowDragStart: ((item: HomeGridItem, pointerInRoot: Offset, grabOffset: Offset, slotWidthPx: Float, slotHeightPx: Float) -> Unit)? = null,
  onCrossWindowDragMove: ((item: HomeGridItem, pointerInRoot: Offset) -> Unit)? = null,
  onCrossWindowDragEnd: (() -> Unit)? = null,
  itemContent: @Composable (item: HomeGridItem, spanCols: Int, spanRows: Int, cardHeight: Dp, cellStepPxX: Float, cellStepPxY: Float, dragging: Boolean) -> Unit,
) {
  val packed =
    remember(items, columns, widgetSpans) {
      HomeGridLayoutEngine.pack(items, columns, widgetSpans)
    }

  var pressedId by remember { mutableStateOf<String?>(null) }
  var pressedItem by remember { mutableStateOf<HomeGridItem?>(null) }
  var draggedId by remember { mutableStateOf<String?>(null) }
  var draggedItem by remember { mutableStateOf<HomeGridItem?>(null) }
  var startPointer by remember { mutableStateOf(Offset.Zero) }
  var pointer by remember { mutableStateOf(Offset.Zero) }
  var grabOffset by remember { mutableStateOf(Offset.Zero) }
  var lastSwapTimeMs by remember { mutableStateOf(0L) }
  var gridOriginInRoot by remember { mutableStateOf(Offset.Zero) }
  var pressedSlotSize by remember { mutableStateOf(Size.Zero) }

  val currentItems by rememberUpdatedState(items)
  val currentPacked by rememberUpdatedState(packed)
  val currentOnLongPress by rememberUpdatedState(onItemLongPress)
  val currentOnDragBegin by rememberUpdatedState(onDragBegin)
  val currentOnMove by rememberUpdatedState(onMove)
  val currentOnDragEnd by rememberUpdatedState(onDragEnd)
  val currentOnCrossStart by rememberUpdatedState(onCrossWindowDragStart)
  val currentOnCrossMove by rememberUpdatedState(onCrossWindowDragMove)
  val currentOnCrossEnd by rememberUpdatedState(onCrossWindowDragEnd)
  val currentGridOrigin by rememberUpdatedState(gridOriginInRoot)

  val density = LocalDensity.current
  val dragThresholdPx = with(density) { 14.dp.toPx() }
  val scrollState = rememberScrollState()

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().verticalScroll(scrollState),
  ) {
    val totalW = maxWidth
    val cellWidth = ((totalW - horizontalSpacing * (columns - 1)) / columns).coerceAtLeast(48.dp)
    val cellStepX = cellWidth + horizontalSpacing
    val cellStepY = rowUnitHeight + verticalSpacing
    val stepPxX = with(density) { cellStepX.toPx() }.coerceAtLeast(1f)
    val stepPxY = with(density) { cellStepY.toPx() }.coerceAtLeast(1f)
    val hGapPx = with(density) { horizontalSpacing.toPx() }
    val vGapPx = with(density) { verticalSpacing.toPx() }
    val cellWidthPx = with(density) { cellWidth.toPx() }
    val rowUnitPx = with(density) { rowUnitHeight.toPx() }

    // Live grid reflow when an item is dragged onto this page from another page or the dock
    androidx.compose.runtime.LaunchedEffect(activeDragItemId, activeDragPointerInRoot, draggedId) {
      val dk = activeDragItemId ?: return@LaunchedEffect
      val rootPtr = activeDragPointerInRoot ?: return@LaunchedEffect
      if (draggedId != null) return@LaunchedEffect
      val now = System.currentTimeMillis()
      if (now - lastSwapTimeMs < 95L) return@LaunchedEffect
      val list = currentItems
      val fromIdx = list.indexOfFirst { it.id == dk }
      if (fromIdx < 0) return@LaunchedEffect
      val localPtr = rootPtr - currentGridOrigin
      val targetPlacement =
        currentPacked.placements.firstOrNull { pl ->
          if (pl.item.id == dk) return@firstOrNull false
          val left = pl.col * stepPxX
          val top = pl.row * stepPxY
          val right = left + pl.spanCols * cellWidthPx + (pl.spanCols - 1) * hGapPx
          val bottom = top + pl.spanRows * rowUnitPx + (pl.spanRows - 1) * vGapPx
          localPtr.x in left..right && localPtr.y in top..bottom
        } ?: return@LaunchedEffect
      val toIdx = list.indexOfFirst { it.id == targetPlacement.item.id }
      if (toIdx >= 0 && toIdx != fromIdx) {
        lastSwapTimeMs = now
        currentOnMove(fromIdx, toIdx)
      }
    }

    val totalHeight =
      if (packed.totalRows == 0) 0.dp
      else rowUnitHeight * packed.totalRows + verticalSpacing * (packed.totalRows - 1).coerceAtLeast(0) + 12.dp

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(totalHeight.coerceAtLeast(160.dp))
          .onGloballyPositioned { gridOriginInRoot = it.positionInRoot() }
          .pointerInput(columns, stepPxX, stepPxY) {
            detectDragGesturesAfterLongPress(
              onDragStart = { start ->
                val p = currentPacked
                val hit =
                  p.placements.firstOrNull { pl ->
                    val left = pl.col * stepPxX
                    val top = pl.row * stepPxY
                    val right = left + pl.spanCols * cellWidthPx + (pl.spanCols - 1) * hGapPx
                    val bottom = top + pl.spanRows * rowUnitPx + (pl.spanRows - 1) * vGapPx
                    start.x in left..right && start.y in top..bottom
                  }
                if (hit != null) {
                  val slotW = hit.spanCols * cellWidthPx + (hit.spanCols - 1) * hGapPx
                  val slotH = hit.spanRows * rowUnitPx + (hit.spanRows - 1) * vGapPx
                  pressedId = hit.item.id
                  pressedItem = hit.item
                  pressedSlotSize = Size(slotW, slotH)
                  startPointer = start
                  pointer = start
                  grabOffset = Offset(start.x - hit.col * stepPxX, start.y - hit.row * stepPxY)
                  currentOnLongPress(hit.item)
                }
              },
              onDrag = { change, _ ->
                val pk = pressedId ?: return@detectDragGesturesAfterLongPress
                val pItem = pressedItem ?: return@detectDragGesturesAfterLongPress
                change.consume()
                pointer = change.position
                val rootPointer = currentGridOrigin + change.position
                if (draggedId == null) {
                  val dist = hypot(pointer.x - startPointer.x, pointer.y - startPointer.y)
                  if (dist >= dragThresholdPx) {
                    draggedId = pk
                    draggedItem = pItem
                    currentOnDragBegin()
                    currentOnCrossStart?.invoke(
                      pItem,
                      rootPointer,
                      grabOffset,
                      pressedSlotSize.width,
                      pressedSlotSize.height,
                    )
                  } else {
                    return@detectDragGesturesAfterLongPress
                  }
                }
                val dk = draggedId ?: return@detectDragGesturesAfterLongPress
                val dItem = draggedItem ?: pItem
                currentOnCrossMove?.invoke(dItem, rootPointer)

                val now = System.currentTimeMillis()
                if (now - lastSwapTimeMs < 95L) return@detectDragGesturesAfterLongPress

                val localPtr = rootPointer - currentGridOrigin
                val list = currentItems
                val fromIdx = list.indexOfFirst { it.id == dk }
                if (fromIdx < 0) return@detectDragGesturesAfterLongPress

                val targetPlacement =
                  currentPacked.placements.firstOrNull { pl ->
                    if (pl.item.id == dk) return@firstOrNull false
                    val left = pl.col * stepPxX
                    val top = pl.row * stepPxY
                    val right = left + pl.spanCols * cellWidthPx + (pl.spanCols - 1) * hGapPx
                    val bottom = top + pl.spanRows * rowUnitPx + (pl.spanRows - 1) * vGapPx
                    localPtr.x in left..right && localPtr.y in top..bottom
                  } ?: return@detectDragGesturesAfterLongPress

                val toIdx = list.indexOfFirst { it.id == targetPlacement.item.id }
                if (toIdx >= 0 && toIdx != fromIdx) {
                  lastSwapTimeMs = now
                  currentOnMove(fromIdx, toIdx)
                }
              },
              onDragEnd = {
                val wasDragging = draggedId != null
                pressedId = null
                pressedItem = null
                draggedId = null
                draggedItem = null
                if (wasDragging) {
                  currentOnCrossEnd?.invoke()
                  currentOnDragEnd()
                }
              },
              onDragCancel = {
                val wasDragging = draggedId != null
                pressedId = null
                pressedItem = null
                draggedId = null
                draggedItem = null
                if (wasDragging) {
                  currentOnCrossEnd?.invoke()
                  currentOnDragEnd()
                }
              },
            )
          },
    ) {
      packed.placements.forEach { pl ->
        androidx.compose.runtime.key(pl.item.id) {
          val localDragging = draggedId == pl.item.id
          val globalDragging = isGloballyDraggedId(pl.item.id)
          val isDragging = localDragging || globalDragging
          val targetX = cellStepX * pl.col
          val targetY = cellStepY * pl.row
          val targetW = cellWidth * pl.spanCols + horizontalSpacing * (pl.spanCols - 1)
          val totalSlotH = rowUnitHeight * pl.spanRows + verticalSpacing * (pl.spanRows - 1)
          val labelReserved = if (pl.item is HomeGridItem.BuiltInWidgetItem || pl.item is HomeGridItem.AndroidWidgetItem) 20.dp else 0.dp
          val cardH = (totalSlotH - labelReserved).coerceAtLeast(68.dp)

          val animX by animateDpAsState(targetValue = targetX, animationSpec = LuminaMotion.snappy(), label = "cellX")
          val animY by animateDpAsState(targetValue = targetY, animationSpec = LuminaMotion.snappy(), label = "cellY")
          val animW by animateDpAsState(targetValue = targetW, animationSpec = LuminaMotion.snappy(), label = "cellW")
          val animH by animateDpAsState(targetValue = totalSlotH, animationSpec = LuminaMotion.snappy(), label = "cellH")
          val lift by animateFloatAsState(
            targetValue = if (isDragging) 1.06f else 1f,
            animationSpec = LuminaMotion.snappyFloat(),
            label = "dragLift",
          )

          Box(
            modifier =
              Modifier
                .zIndex(if (isDragging) 10f else 0f)
                .offset {
                  if (localDragging && currentOnCrossMove == null) {
                    IntOffset(
                      (pointer.x - grabOffset.x).roundToInt(),
                      (pointer.y - grabOffset.y).roundToInt(),
                    )
                  } else {
                    IntOffset(animX.roundToPx(), animY.roundToPx())
                  }
                }
                .width(animW)
                .height(animH)
                .graphicsLayer {
                  alpha = if (globalDragging && currentOnCrossMove != null) 0f else 1f
                  scaleX = lift
                  scaleY = lift
                },
            contentAlignment = Alignment.TopCenter,
          ) {
            itemContent(
              pl.item,
              pl.spanCols,
              pl.spanRows,
              cardH,
              stepPxX,
              stepPxY,
              isDragging,
            )
          }
        }
      }
    }
  }
}

/**
 * Curved frosted-glass "macaroni" crescent handle shown on the bottom-right corner of widgets in
 * Edit Mode. Tapping cycles through clean widget spans; dragging scales across columns & rows.
 */
@Composable
fun BoxScope.WidgetMacaroniResizeHandle(
  itemId: String,
  currentCols: Int,
  currentRows: Int,
  maxCols: Int,
  minCols: Int = 2,
  cellStepPxX: Float,
  cellStepPxY: Float,
  onResize: (newCols: Int, newRows: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var dragX by remember(itemId) { mutableFloatStateOf(0f) }
  var dragY by remember(itemId) { mutableFloatStateOf(0f) }
  var dragActive by remember(itemId) { mutableStateOf(false) }
  val curCols by rememberUpdatedState(currentCols)
  val curRows by rememberUpdatedState(currentRows)
  val curOnResize by rememberUpdatedState(onResize)

  val handleAlpha by animateFloatAsState(
    targetValue = if (dragActive) 1f else 0.90f,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "macaroniAlpha",
  )

  Box(
    modifier =
      modifier
        .align(Alignment.BottomEnd)
        .padding(bottom = 14.dp)
        .size(48.dp)
        .testTag("widget_resize_handle_$itemId")
        .semantics { contentDescription = "Resize widget" }
        .pointerInput(itemId, maxCols, minCols) {
          detectTapGestures(
            onTap = {
              val next = HomeGridLayoutEngine.nextSpanPreset(curCols, curRows, maxCols, minCols)
              curOnResize(next.cols, next.rows)
            },
          )
        }
        .pointerInput(itemId, cellStepPxX, cellStepPxY, maxCols, minCols) {
          detectDragGestures(
            onDragStart = {
              dragActive = true
              dragX = 0f
              dragY = 0f
            },
            onDrag = { change, dragAmount ->
              change.consume()
              dragX += dragAmount.x
              dragY += dragAmount.y
              val dCols = (dragX / cellStepPxX).roundToInt()
              val dRows = (dragY / cellStepPxY).roundToInt()
              val rawCols = (curCols + dCols).coerceIn(minCols, maxCols)
              val nextCols =
                if (minCols >= 2 && rawCols == 3 && maxCols >= 4) {
                  if (dragAmount.x >= 0f) 4 else 2
                } else {
                  rawCols
                }
              val nextRows = (curRows + dRows).coerceIn(1, 3)
              if (nextCols != curCols || nextRows != curRows) {
                dragX = 0f
                dragY = 0f
                curOnResize(nextCols, nextRows)
              }
            },
            onDragEnd = {
              dragActive = false
              dragX = 0f
              dragY = 0f
            },
            onDragCancel = {
              dragActive = false
              dragX = 0f
              dragY = 0f
            },
          )
        },
    contentAlignment = Alignment.BottomEnd,
  ) {
    Canvas(modifier = Modifier.size(28.dp).padding(3.dp)) {
      val strokePx = if (dragActive) 6.5.dp.toPx() else 5.5.dp.toPx()
      val pad = strokePx * 0.5f
      val arcSize = Size(size.width * 1.45f, size.height * 1.45f)
      val arcTopLeft = Offset(size.width - arcSize.width - pad, size.height - arcSize.height - pad)

      // Subtle dark shadow behind the macaroni arc for contrast on light wallpapers
      drawArc(
        color = Color.Black.copy(alpha = 0.28f),
        startAngle = 8f,
        sweepAngle = 74f,
        useCenter = false,
        topLeft = arcTopLeft + Offset(1.dp.toPx(), 1.5.dp.toPx()),
        size = arcSize,
        style = Stroke(width = strokePx + 1.5.dp.toPx(), cap = StrokeCap.Round),
      )

      // Frosted Liquid Glass macaroni arc body
      drawArc(
        brush = Brush.linearGradient(
          colors = listOf(
            Color.White.copy(alpha = 0.92f * handleAlpha),
            (if (dragActive) LuminaCyan else Color.White).copy(alpha = 0.72f * handleAlpha),
          ),
        ),
        startAngle = 8f,
        sweepAngle = 74f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )

      // Specular inner rim highlight
      drawArc(
        color = Color.White.copy(alpha = 0.95f),
        startAngle = 14f,
        sweepAngle = 62f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
      )
    }
  }
}
