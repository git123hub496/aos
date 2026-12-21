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
 * Transparent pull-down zone over the top-right 45% of the screen (in-launcher fallback for the
 * Control Center). The left side is deliberately left to Android's own notification shade.
 */
@Composable
fun LuminaStatusBar(
  onShadeDragStart: () -> Unit,
  onControlShadeDrag: (Float) -> Unit,
  onControlShadeRelease: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val captureHeight = (statusTop + 18.dp).coerceAtLeast(48.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth(0.45f)
        .defaultMinSize(minHeight = captureHeight)
        .height(captureHeight)
        .testTag("top_edge_gesture_zone")
        .pointerInput(Unit) {
          var accumulatedDrag = 0f
          detectVerticalDragGestures(
            onDragStart = {
              accumulatedDrag = 0f
              onShadeDragStart()
            },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              accumulatedDrag = (accumulatedDrag + dragAmount).coerceAtLeast(0f)
              onControlShadeDrag((accumulatedDrag / 240f).coerceIn(0f, 1f))
            },
            onDragEnd = { onControlShadeRelease((accumulatedDrag / 240f).coerceIn(0f, 1f)) },
            onDragCancel = { onControlShadeRelease(0f) },
          )
        },
  )
}
