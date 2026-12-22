package com.example.ui.home

import androidx.compose.runtime.Immutable
import com.example.model.HomeGridItem
import com.example.model.WidgetSpan

@Immutable
data class PlacedGridItem(
  val item: HomeGridItem,
  val col: Int,
  val row: Int,
  val spanCols: Int,
  val spanRows: Int,
)

@Immutable
data class PackedHomeGrid(
  val columns: Int,
  val placements: List<PlacedGridItem>,
  val totalRows: Int,
)

/**
 * True 2D occupancy bin-packer for the home screen grid.
 *
 * A 2x2 widget placed on the left leaves 2 columns on BOTH its top row and its bottom row free
 * for 1x1 app/folder icons before continuing across subsequent rows. Similarly, placing two 1x1
 * apps first puts a 2x2 widget on the right and fills the bottom-left 2 cells before continuing.
 */
object HomeGridLayoutEngine {

  fun columnsForWidthDp(widthDp: Float): Int =
    when {
      widthDp >= 840f -> 8
      widthDp >= 540f -> 6
      else -> 4
    }

  fun dockMaxAppsForWidthDp(widthDp: Float): Int =
    when {
      widthDp >= 840f -> 6
      widthDp >= 540f -> 5
      else -> 4
    }

  fun pack(
    items: List<HomeGridItem>,
    columns: Int,
    widgetSpans: Map<String, WidgetSpan> = emptyMap(),
  ): PackedHomeGrid {
    val safeCols = columns.coerceAtLeast(1)
    if (items.isEmpty()) {
      return PackedHomeGrid(columns = safeCols, placements = emptyList(), totalRows = 0)
    }

    val occupied = mutableListOf<BooleanArray>()

    fun ensureRows(targetRows: Int) {
      while (occupied.size < targetRows) {
        occupied.add(BooleanArray(safeCols))
      }
    }

    fun fitsAt(col: Int, row: Int, w: Int, h: Int): Boolean {
      if (col < 0 || col + w > safeCols) return false
      ensureRows(row + h)
      for (r in row until row + h) {
        for (c in col until col + w) {
          if (occupied[r][c]) return false
        }
      }
      return true
    }

    fun markOccupied(col: Int, row: Int, w: Int, h: Int) {
      ensureRows(row + h)
      for (r in row until row + h) {
        for (c in col until col + w) {
          occupied[r][c] = true
        }
      }
    }

    val placements = ArrayList<PlacedGridItem>(items.size)
    var maxRowUsed = 0

    for (item in items) {
      val requested = widgetSpans[item.id]
      val w = (requested?.cols ?: item.spanCols).coerceIn(1, safeCols)
      val h = (requested?.rows ?: item.spanRows).coerceIn(1, 3)

      var placedRow = 0
      var placedCol = 0
      var found = false
      var r = 0
      while (!found) {
        for (c in 0..(safeCols - w)) {
          if (fitsAt(c, r, w, h)) {
            placedCol = c
            placedRow = r
            found = true
            break
          }
        }
        if (!found) r++
      }

      markOccupied(placedCol, placedRow, w, h)
      if (placedRow + h > maxRowUsed) {
        maxRowUsed = placedRow + h
      }
      placements.add(
        PlacedGridItem(
          item = item,
          col = placedCol,
          row = placedRow,
          spanCols = w,
          spanRows = h,
        ),
      )
    }

    return PackedHomeGrid(
      columns = safeCols,
      placements = placements,
      totalRows = maxRowUsed,
    )
  }

  /**
   * Cycles to the next crisp span preset when tapping the bottom-right resize handle.
   */
  fun nextSpanPreset(
    currentCols: Int,
    currentRows: Int,
    maxCols: Int,
    minCols: Int = 2,
  ): WidgetSpan {
    val safeMin = minCols.coerceIn(1, maxCols)
    val wide = 4.coerceIn(safeMin, maxCols)
    val candidates =
      listOf(
        WidgetSpan(safeMin, 2),
        WidgetSpan(wide, 2),
        WidgetSpan(wide, 1),
        WidgetSpan(safeMin, 1),
      ).distinct()
    val idx = candidates.indexOfFirst { it.cols == currentCols && it.rows == currentRows }
    return if (idx >= 0) candidates[(idx + 1) % candidates.size] else candidates.first()
  }
}
