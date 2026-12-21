package com.example.ui.overlays

import com.example.ui.theme.LuminaMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.InstalledApp
import com.example.model.RecentAppCard
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.icons.LuminaSquircleIcon
import kotlin.math.roundToInt

@Composable
fun AppSwitcherOverlay(
  state: LuminaUiState,
  onSelectApp: (InstalledApp) -> Unit,
  onDismissCard: (InstalledApp) -> Unit,
  onCloseSwitcher: () -> Unit,
) {
  AnimatedVisibility(
    visible = state.isAppSwitcherOpen,
    enter = fadeIn(LuminaMotion.fluidFloat()) + scaleIn(initialScale = 0.92f, animationSpec = LuminaMotion.fluidFloat()),
    exit = fadeOut() + scaleOut(targetScale = 0.92f),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.34f))
          .testTag("app_switcher_overlay")
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onCloseSwitcher,
          )
          .padding(top = 80.dp, bottom = 52.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "Recent Applications",
          style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
        )
        Text(
          text = "Swipe card up to dismiss or tap to open",
          style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.72f)),
        )

        Spacer(modifier = Modifier.height(22.dp))

        if (state.recentApps.isEmpty()) {
          LiquidGlassSurface(
            modifier = Modifier.padding(horizontal = 32.dp).fillMaxWidth(),
            shape = LuminaSquircleShape,
            blurRadius = 24.dp,
          ) {
            Text(
              text = "No recently launched apps",
              style = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
              modifier = Modifier.padding(28.dp),
            )
          }
        } else {
          LazyRow(
            modifier = Modifier.fillMaxWidth().height(430.dp),
            contentPadding = PaddingValues(horizontal = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            items(state.recentApps, key = { it.app.id }) { card ->
              SwitcherAppGlassCard(
                card = card,
                state = state,
                onSelect = { onSelectApp(card.app) },
                onSwipeClose = { onDismissCard(card.app) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SwitcherAppGlassCard(
  card: RecentAppCard,
  state: LuminaUiState,
  onSelect: () -> Unit,
  onSwipeClose: () -> Unit,
) {
  var dragY by remember { mutableFloatStateOf(0f) }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      Modifier
        .offset { IntOffset(0, dragY.roundToInt()) }
        .alpha((1f - (-dragY / 360f)).coerceIn(0.25f, 1f))
        .pointerInput(card.app.id) {
          detectVerticalDragGestures(
            onVerticalDrag = { change, amount ->
              change.consume()
              dragY = (dragY + amount).coerceAtMost(24f)
            },
            onDragEnd = {
              if (dragY < -140f) {
                onSwipeClose()
              } else {
                dragY = 0f
              }
            },
          )
        },
  ) {
    Row(
      modifier = Modifier.width(248.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LuminaSquircleIcon(
          app = card.app,
          size = 30.dp,
          iconStyle = state.iconStyle,
          iconTintColor = state.iconTint.color,
          styledBitmap = state.styledIcons[card.app.id],
        )
        Text(
          text = card.app.title,
          style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(onClick = onSwipeClose) {
        Icon(Icons.Rounded.Close, contentDescription = "Close ${card.app.title}", tint = Color.White.copy(alpha = 0.8f))
      }
    }

    LiquidGlassSurface(
      modifier =
        Modifier
          .width(248.dp)
          .height(354.dp)
          .testTag("switcher_card_${card.app.packageName}")
          .clickable(onClick = onSelect),
      shape = LuminaSquircleShape,
      blurRadius = 26.dp,
      tintColor = card.app.dominantColor.copy(alpha = 0.38f),
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(modifier = Modifier.height(12.dp))
        LuminaSquircleIcon(
          app = card.app,
          size = 82.dp,
          iconStyle = state.iconStyle,
          iconTintColor = state.iconTint.color,
          styledBitmap = state.styledIcons[card.app.id],
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = card.app.title,
            style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = card.app.category.title,
            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.72f)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        LiquidGlassSurface(
          shape = RoundedCornerShape(50),
          blurRadius = 16.dp,
        ) {
          Text(
            text = "Tap to Open",
            style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }
    }
  }
}
