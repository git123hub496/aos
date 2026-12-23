package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.AosGlassPiece
import com.example.model.HardwareOverlayMode
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.theme.LuminaMotion

/**
 * Floating experimental Liquid Glass pieces rendered over detected non-aOS UI buttons.
 * Drawn in a FLAG_NOT_TOUCHABLE overlay window so all user taps pass directly through to the
 * underlying app buttons.
 */
@Composable
fun AosPiecesOverlay(
  state: LuminaUiState,
  showBackdrop: Boolean,
  modifier: Modifier = Modifier,
) {
  val blockedByShadeOrSystem =
    state.controlShadeProgress > 0.05f ||
      state.notificationShadeProgress > 0.05f ||
      state.hardwareOverlayMode != HardwareOverlayMode.NONE ||
      state.backGestureActive

  val active = state.aosPiecesEnabled && !blockedByShadeOrSystem && state.aosPieces.isNotEmpty()
  val reveal by animateFloatAsState(
    targetValue = if (active) 1f else 0f,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "aosPiecesReveal",
  )

  if (!active && reveal <= 0.01f) return

  val density = LocalDensity.current

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("aos_pieces_overlay")
        .graphicsLayer { alpha = reveal },
  ) {
    state.aosPieces.forEach { piece ->
      val widthDp = with(density) { piece.widthPx.toDp() }
      val heightDp = with(density) { piece.heightPx.toDp() }
      val shape = RoundedCornerShape(piece.cornerRadiusDp.dp)

      if (showBackdrop && !state.isPlainSurfaceMode) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .offset { IntOffset(x = piece.leftPx, y = piece.topPx) }
              .size(width = widthDp, height = heightDp)
              .testTag("aos_piece_${piece.id}"),
          shape = shape,
          blurRadius = 15.dp,
          tintColor = null,
          elevationShadow = 0.dp,
          borderWidth = 1.15.dp,
          refractionStrength = 16f,
          interactivePress = false,
          showBackdrop = true,
          uniformBlur = false,
        ) {
          // Leave center clear; LiquidGlassSurface samples + blurs/refracts the underlying button.
          Box(modifier = Modifier.fillMaxSize())
        }
      } else {
        CrystalSheenGlassPiece(
          piece = piece,
          shape = shape,
          widthDp = widthDp,
          heightDp = heightDp,
        )
      }
    }
  }
}

@Composable
private fun CrystalSheenGlassPiece(
  piece: AosGlassPiece,
  shape: RoundedCornerShape,
  widthDp: androidx.compose.ui.unit.Dp,
  heightDp: androidx.compose.ui.unit.Dp,
) {
  val rimBrush =
    Brush.linearGradient(
      0.0f to Color.White.copy(alpha = 0.68f),
      0.5f to Color.White.copy(alpha = 0.22f),
      1.0f to Color.White.copy(alpha = 0.44f),
    )

  Box(
    modifier =
      Modifier
        .offset { IntOffset(x = piece.leftPx, y = piece.topPx) }
        .size(width = widthDp, height = heightDp)
        .testTag("aos_piece_${piece.id}")
        .clip(shape)
        .border(width = 1.1.dp, brush = rimBrush, shape = shape),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush =
          Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.16f),
            0.40f to Color.White.copy(alpha = 0.05f),
            1.0f to Color.Transparent,
            start = Offset.Zero,
            end = Offset(size.width * 0.9f, size.height * 0.9f),
          ),
      )
    }
  }
}
