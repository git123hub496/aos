package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.theme.LuminaMotion
import kotlin.math.roundToInt

/**
 * Custom no-tint frosted Liquid Glass Back Gesture pill.
 * Uses pure monochrome frosted contrast with a crisp white arrow and label
 * so it stays legible over any light or dark screen content.
 */
@Composable
fun BackGesturePillOverlay(
  state: LuminaUiState,
  showBackdrop: Boolean,
  modifier: Modifier = Modifier,
) {
  val isActive = state.effectiveCustomBackEnabled && state.backGestureActive
  val targetProgress = if (isActive) state.backGestureProgress.coerceIn(0f, 1f) else 0f
  val reveal by animateFloatAsState(
    targetValue = if (isActive) 1f else 0f,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "backPillReveal",
  )
  val smoothProgress by animateFloatAsState(
    targetValue = targetProgress,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "backPillProgress",
  )

  if (!isActive && reveal <= 0.01f) return

  val isLeft = state.backGestureIsLeftEdge
  val ready = smoothProgress >= 0.55f
  val density = LocalDensity.current

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
  ) {
    val pillHeight = 46.dp
    val centerTopPx =
      with(density) {
        val rawTop = (maxHeight * state.backGestureYFraction) - (pillHeight / 2f)
        val minTop = 84.dp
        val maxTop = (maxHeight - pillHeight - 84.dp).coerceAtLeast(minTop)
        rawTop.coerceIn(minTop, maxTop).roundToPx()
      }
    val pullDistancePx =
      with(density) {
        val maxTravel = 24.dp.toPx()
        val dir = if (isLeft) 1f else -1f
        (dir * (10.dp.toPx() + maxTravel * smoothProgress) - dir * (28.dp.toPx() * (1f - reveal))).roundToInt()
      }

    LiquidGlassSurface(
      modifier =
        Modifier
          .align(if (isLeft) Alignment.TopStart else Alignment.TopEnd)
          .offset { IntOffset(x = pullDistancePx, y = centerTopPx) }
          .height(pillHeight)
          .testTag("custom_back_gesture_pill")
          .graphicsLayer {
            alpha = reveal
            val s = if (ready) 1.04f else (0.90f + 0.10f * smoothProgress)
            scaleX = s
            scaleY = s
          },
      shape = RoundedCornerShape(50),
      blurRadius = 30.dp,
      tintColor = null,
      showBackdrop = showBackdrop,
      uniformBlur = true,
    ) {
      Row(
        modifier =
          Modifier
            .height(pillHeight)
            .background(if (!showBackdrop) Color(0x52000000) else Color(0x34000000))
            .border(
              width = if (ready) 1.4.dp else 1.dp,
              color = Color.White.copy(alpha = if (ready) 0.78f else 0.42f),
              shape = RoundedCornerShape(50),
            )
            .testTag("custom_back_edge_${if (isLeft) "LEFT" else "RIGHT"}")
            .padding(horizontal = if (smoothProgress >= 0.35f) 14.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
        if (smoothProgress >= 0.35f) {
          Text(
            text = "Back",
            style = MaterialTheme.typography.labelLarge.copy(
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }
      }
    }
  }
}
