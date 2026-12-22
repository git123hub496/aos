package com.example.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Full-width transparent pull-down zone along the top status bar (in-launcher fallback when
 * [com.example.service.AosShadeService] is off): left, notch center, and right all open the same
 * unified 2-screen Quick Settings + Notifications shade, anchored horizontally to where the
 * gesture started on foldables and tablets.
 */
@Composable
fun LuminaStatusBar(
  onShadeDragStart: (anchorXFraction: Float) -> Unit,
  onShadeDrag: (Float) -> Unit,
  onShadeRelease: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val captureHeight = statusTop.coerceAtLeast(40.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = captureHeight)
        .height(captureHeight)
        .testTag("top_edge_gesture_zone")
        .pointerInput(Unit) {
          var accumulatedDrag = 0f
          detectVerticalDragGestures(
            onDragStart = { offset ->
              accumulatedDrag = 0f
              val frac =
                if (size.width > 0) (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                else 0.5f
              onShadeDragStart(frac)
            },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              accumulatedDrag = (accumulatedDrag + dragAmount).coerceAtLeast(0f)
              onShadeDrag((accumulatedDrag / 240f).coerceIn(0f, 1f))
            },
            onDragEnd = { onShadeRelease((accumulatedDrag / 240f).coerceIn(0f, 1f)) },
            onDragCancel = { onShadeRelease(0f) },
          )
        },
  )
}
