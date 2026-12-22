package com.example.ui.components

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.HardwareButtonEdge
import com.example.model.HardwareOverlayMode
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.theme.LuminaMotion
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

/**
 * Pure no-tint Liquid Glass volume panel anchored along whichever device edge holds the physical
 * volume buttons (Top / Right / Bottom / Left).
 *
 * Shows ONLY the Media volume slider and a compact settings button at first; pressing the settings
 * button expands the frosted glass card to show all other device volume streams (Ring,
 * Notification, Alarm, Call) plus a direct shortcut to system Sound settings.
 */
@Composable
fun HardwareButtonOverlay(
  state: LuminaUiState,
  showBackdrop: Boolean,
  onDismiss: () -> Unit,
  onVolumeChange: (streamType: Int, value: Float) -> Unit,
  onToggleExpand: () -> Unit = {},
  onOpenSoundSettings: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val isVisible = state.hardwareOverlayMode == HardwareOverlayMode.VOLUME
  val reveal by animateFloatAsState(
    targetValue = if (isVisible) 1f else 0f,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "hwVolumeReveal",
  )

  if (!isVisible && reveal <= 0.01f) return

  val expanded = state.hardwareOverlayExpanded
  val activeEdge = state.volumeButtonEdge
  val isHorizontalEdge =
    activeEdge == HardwareButtonEdge.TOP || activeEdge == HardwareButtonEdge.BOTTOM
  val isLeftEdge = activeEdge == HardwareButtonEdge.LEFT
  val anchorFraction = state.volumeButtonYFraction.coerceIn(0.10f, 0.88f)
  val density = LocalDensity.current

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().testTag("hw_bezel_overlay"),
  ) {
    // Transparent scrim behind the volume card to dismiss on tap outside (keeps child semantics intact)
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
    )

    val sliderHeight = if (maxHeight < 460.dp) 136.dp else 176.dp
    val maxCardFit = (maxWidth - 28.dp).coerceAtLeast(180.dp)
    val targetCardWidth = if (expanded) 316.dp.coerceAtMost(maxCardFit) else 80.dp
    val cardWidth by animateDpAsState(
      targetValue = targetCardWidth,
      animationSpec = LuminaMotion.snappy(),
      label = "hwVolumeCardWidth",
    )
    val cardEstHeight =
      (if (maxHeight < 460.dp) 186.dp else 232.dp) + if (expanded) 34.dp else 38.dp

    val startOffsetPx =
      with(density) {
        val rawStart = (maxWidth * anchorFraction) - (cardWidth / 2f)
        val minStart = 14.dp
        val maxStart = (maxWidth - cardWidth - 14.dp).coerceAtLeast(minStart)
        rawStart.coerceIn(minStart, maxStart).roundToPx()
      }
    val topOffsetPx =
      with(density) {
        val rawTop = (maxHeight * anchorFraction) - (cardEstHeight / 2f)
        val minTop = 48.dp
        val maxTop = (maxHeight - cardEstHeight - 28.dp).coerceAtLeast(minTop)
        rawTop.coerceIn(minTop, maxTop).roundToPx()
      }
    val slideOffsetXPx =
      if (isHorizontalEdge) 0
      else with(density) {
        ((if (isLeftEdge) -1f else 1f) * 28.dp.toPx() * (1f - reveal)).roundToInt()
      }
    val slideOffsetYPx =
      if (!isHorizontalEdge) 0
      else with(density) {
        ((if (activeEdge == HardwareButtonEdge.TOP) -1f else 1f) * 28.dp.toPx() * (1f - reveal)).roundToInt()
      }

    val cardAlign =
      when (activeEdge) {
        HardwareButtonEdge.TOP -> Alignment.TopStart
        HardwareButtonEdge.BOTTOM -> Alignment.BottomStart
        HardwareButtonEdge.LEFT -> Alignment.TopStart
        HardwareButtonEdge.RIGHT -> Alignment.TopEnd
      }
    val cardEdgePadding =
      when (activeEdge) {
        HardwareButtonEdge.TOP -> Modifier.padding(top = 14.dp)
        HardwareButtonEdge.BOTTOM -> Modifier.padding(bottom = 18.dp)
        HardwareButtonEdge.LEFT -> Modifier.padding(start = 14.dp)
        HardwareButtonEdge.RIGHT -> Modifier.padding(end = 14.dp)
      }
    val cardTransformOrigin =
      when (activeEdge) {
        HardwareButtonEdge.TOP -> TransformOrigin(0.5f, 0f)
        HardwareButtonEdge.BOTTOM -> TransformOrigin(0.5f, 1f)
        HardwareButtonEdge.LEFT -> TransformOrigin(0f, 0.5f)
        HardwareButtonEdge.RIGHT -> TransformOrigin(1f, 0.5f)
      }

    Box(
      modifier =
        Modifier
          .align(cardAlign)
          .then(cardEdgePadding)
          .testTag("hw_volume_anchor_${activeEdge.name}")
          .offset {
            IntOffset(
              x = if (isHorizontalEdge) startOffsetPx else slideOffsetXPx,
              y = if (isHorizontalEdge) slideOffsetYPx else topOffsetPx,
            )
          }
          .graphicsLayer {
            alpha = reveal
            val s = 0.90f + 0.10f * reveal
            scaleX = s
            scaleY = s
            transformOrigin = cardTransformOrigin
          }
          .pointerInput(Unit) { detectTapGestures {} },
    ) {
      VolumeRockerGlassCard(
        state = state,
        cardWidth = cardWidth,
        showBackdrop = showBackdrop,
        sliderHeight = sliderHeight,
        onVolumeChange = onVolumeChange,
        onToggleExpand = onToggleExpand,
        onOpenSoundSettings = onOpenSoundSettings,
      )
    }
  }
}

@Composable
private fun VolumeRockerGlassCard(
  state: LuminaUiState,
  cardWidth: Dp,
  showBackdrop: Boolean,
  sliderHeight: Dp,
  onVolumeChange: (streamType: Int, value: Float) -> Unit,
  onToggleExpand: () -> Unit,
  onOpenSoundSettings: () -> Unit,
) {
  val expanded = state.hardwareOverlayExpanded

  LiquidGlassSurface(
    modifier = Modifier.width(cardWidth).testTag("hw_volume_card"),
    shape = LuminaSquircleShape,
    blurRadius = 32.dp,
    tintColor = null,
    showBackdrop = showBackdrop,
    uniformBlur = true,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(if (!showBackdrop) Color(0x36000000) else Color(0x1E000000))
          .padding(horizontal = 9.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (expanded) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Device Volumes",
            style = MaterialTheme.typography.labelLarge.copy(
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(50))
                  .background(Color.White.copy(alpha = 0.16f))
                  .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                  .clickable(onClick = onOpenSoundSettings)
                  .testTag("hw_volume_system_settings_btn")
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = "Sound settings",
                  tint = Color.White,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Sound",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
              }
            }
            IconButton(
              onClick = onToggleExpand,
              modifier = Modifier.testTag("hw_volume_settings_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Collapse volume panel",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HardwareStreamSlider(
          label = "Media",
          value = state.volume,
          icon =
            if (state.volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff
            else Icons.AutoMirrored.Rounded.VolumeUp,
          onValueChange = { onVolumeChange(AudioManager.STREAM_MUSIC, it) },
          onIconClick = {
            onVolumeChange(
              AudioManager.STREAM_MUSIC,
              if (state.volume <= 0.01f) 0.50f else 0f,
            )
          },
          modifier =
            Modifier
              .weight(1f)
              .height(sliderHeight)
              .testTag("hw_volume_media_slider"),
        )

        AnimatedVisibility(
          visible = expanded,
          enter = fadeIn(LuminaMotion.snappyFloat()) + expandHorizontally(),
          exit = fadeOut(LuminaMotion.snappyFloat()) + shrinkHorizontally(),
          modifier = Modifier.weight(4f, fill = false),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            HardwareStreamSlider(
              label = "Ring",
              value = state.ringVolume,
              icon = Icons.Rounded.Notifications,
              onValueChange = { onVolumeChange(AudioManager.STREAM_RING, it) },
              onIconClick = {
                onVolumeChange(
                  AudioManager.STREAM_RING,
                  if (state.ringVolume <= 0.01f) 0.65f else 0f,
                )
              },
              modifier =
                Modifier
                  .weight(1f)
                  .height(sliderHeight)
                  .testTag("hw_volume_ring_slider"),
            )

            HardwareStreamSlider(
              label = "Notif",
              value = state.notificationVolume,
              icon = Icons.Rounded.NotificationsActive,
              onValueChange = { onVolumeChange(AudioManager.STREAM_NOTIFICATION, it) },
              onIconClick = {
                onVolumeChange(
                  AudioManager.STREAM_NOTIFICATION,
                  if (state.notificationVolume <= 0.01f) 0.65f else 0f,
                )
              },
              modifier =
                Modifier
                  .weight(1f)
                  .height(sliderHeight)
                  .testTag("hw_volume_notif_slider"),
            )

            HardwareStreamSlider(
              label = "Alarm",
              value = state.alarmVolume,
              icon = Icons.Rounded.AccessAlarm,
              onValueChange = { onVolumeChange(AudioManager.STREAM_ALARM, it) },
              onIconClick = {
                onVolumeChange(
                  AudioManager.STREAM_ALARM,
                  if (state.alarmVolume <= 0.01f) 0.70f else 0f,
                )
              },
              modifier =
                Modifier
                  .weight(1f)
                  .height(sliderHeight)
                  .testTag("hw_volume_alarm_slider"),
            )

            HardwareStreamSlider(
              label = "Call",
              value = state.callVolume,
              icon = Icons.Rounded.Call,
              onValueChange = { onVolumeChange(AudioManager.STREAM_VOICE_CALL, it) },
              onIconClick = {
                onVolumeChange(
                  AudioManager.STREAM_VOICE_CALL,
                  if (state.callVolume <= 0.01f) 0.70f else 0.20f,
                )
              },
              modifier =
                Modifier
                  .weight(1f)
                  .height(sliderHeight)
                  .testTag("hw_volume_call_slider"),
            )
          }
        }
      }

      if (!expanded) {
        IconButton(
          onClick = onToggleExpand,
          modifier = Modifier.testTag("hw_volume_settings_btn"),
        ) {
          Box(
            modifier =
              Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "All volume settings",
              tint = Color.White,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HardwareStreamSlider(
  label: String,
  value: Float,
  icon: ImageVector,
  onValueChange: (Float) -> Unit,
  onIconClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clamped = value.coerceIn(0f, 1f)
  val animatedFraction by animateFloatAsState(
    targetValue = clamped,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "hwStreamFill",
  )
  val currentVal by rememberUpdatedState(clamped)
  val currentOnChange by rememberUpdatedState(onValueChange)
  var dragAccumulator by remember { mutableFloatStateOf(clamped) }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .background(Color.White.copy(alpha = 0.14f))
          .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
          .pointerInput(Unit) {
            detectVerticalDragGestures(
              onDragStart = { dragAccumulator = currentVal },
              onVerticalDrag = { change, dragAmount ->
                change.consume()
                val h = size.height.toFloat().coerceAtLeast(1f)
                dragAccumulator = (dragAccumulator - dragAmount / h).coerceIn(0f, 1f)
                currentOnChange(dragAccumulator)
              },
            )
          },
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .fillMaxHeight(animatedFraction)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.White.copy(alpha = 0.94f),
                  Color.White.copy(alpha = 0.72f),
                ),
              ),
            ),
      )

      Text(
        text = "${(clamped * 100f).roundToInt()}%",
        style = MaterialTheme.typography.labelSmall.tabular().copy(
          color = if (animatedFraction > 0.72f) Color(0xFF0F172A) else Color.White,
          fontWeight = FontWeight.SemiBold,
        ),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
      )

      IconButton(
        onClick = onIconClick,
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = if (animatedFraction > 0.26f) Color(0xFF0F172A) else Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = Color.White.copy(alpha = 0.92f),
        fontWeight = FontWeight.Medium,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
