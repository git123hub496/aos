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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Transparent top-edge swipe capture strip overlaid beneath/across the real Android status bar.
 * Left 55% pulls down the Lock/Notification Cover; right 45% pulls down Control Center.
 * Does NOT draw a fake status bar clock/battery—Android's real system status bar stays visible.
 */
@Composable
fun LuminaStatusBar(
  onShadeDragStart: () -> Unit,
  onControlShadeDrag: (Float) -> Unit,
  onNotificationShadeDrag: (Float) -> Unit,
  onControlShadeRelease: (Float) -> Unit,
  onNotificationShadeRelease: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val captureHeight = (statusTop + 18.dp).coerceAtLeast(48.dp)
  var totalWidthPx by remember { mutableFloatStateOf(1f) }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = captureHeight)
        .height(captureHeight)
        .testTag("top_edge_gesture_zone")
        .pointerInput(Unit) {
          totalWidthPx = size.width.toFloat().coerceAtLeast(1f)
          var isRightSide = false
          var accumulatedDrag = 0f
          detectVerticalDragGestures(
            onDragStart = { offset ->
              isRightSide = offset.x >= totalWidthPx * 0.55f
              accumulatedDrag = 0f
              onShadeDragStart()
            },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              accumulatedDrag = (accumulatedDrag + dragAmount).coerceAtLeast(0f)
              val progress = (accumulatedDrag / 240f).coerceIn(0f, 1f)
              if (isRightSide) {
                onControlShadeDrag(progress)
              } else {
                onNotificationShadeDrag(progress)
              }
            },
            onDragEnd = {
              val progress = (accumulatedDrag / 240f).coerceIn(0f, 1f)
              if (isRightSide) {
                onControlShadeRelease(progress)
              } else {
                onNotificationShadeRelease(progress)
              }
            },
            onDragCancel = {
              onControlShadeRelease(0f)
              onNotificationShadeRelease(0f)
            },
          )
        },
  )
}
