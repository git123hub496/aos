package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.AosNotification
import com.example.model.AosNotificationAction
import com.example.model.CallActionRole
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LocalLuminaBackdrop
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.theme.LocalLuminaTokens
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.LuminaEmerald
import com.example.ui.theme.LuminaMotion
import com.example.ui.theme.tabular
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Unified 2-screen pull-down shade opened from anywhere along the top bar:
 * Page 0 (left screen) shows Quick Settings controls; swiping left reveals Page 1 (Notifications).
 */
@Composable
fun UnifiedShadeOverlay(
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onOpenAirplaneSettings: () -> Unit,
  onOpenCellularSettings: () -> Unit,
  onOpenWifiSettings: () -> Unit,
  onOpenBluetoothSettings: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrev: () -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onToggleFlashlight: () -> Unit,
  onLaunchTimer: () -> Unit,
  onLaunchCalculator: () -> Unit,
  onToggleScreenRecord: () -> Unit,
  onToggleDoNotDisturb: () -> Unit,
  onOpenHotspotSettings: () -> Unit = {},
  onOpenCastSettings: () -> Unit = {},
  onOpenQuickShare: () -> Unit = {},
  onOpenDrivingMode: () -> Unit = {},
  onOpenBatterySaver: () -> Unit = {},
  onOpenSystemSettings: () -> Unit = {},
  onToggleTheme: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onRequestMediaAccess: () -> Unit = {},
  onOpenNotification: (AosNotification) -> Unit,
  onTriggerAction: (AosNotification, AosNotificationAction) -> Unit,
  onDismissNotification: (String) -> Unit,
  onClearAll: () -> Unit,
  topInsetOverride: Dp? = null,
  bottomInsetOverride: Dp? = null,
  modifier: Modifier = Modifier,
) {
  val targetProgress = max(state.controlShadeProgress, state.notificationShadeProgress)
  val animated by animateFloatAsState(
    targetValue = targetProgress,
    animationSpec = LuminaMotion.glideFloat(),
    label = "unifiedShadeProgress",
  )
  val dragRef = rememberUpdatedState(state.shadeDragging to targetProgress)
  val progressFn: () -> Float = remember {
    { if (dragRef.value.first) dragRef.value.second else animated }
  }
  val visible by remember { derivedStateOf { progressFn() > 0.01f } }

  val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
  LaunchedEffect(visible) {
    if (!visible && pagerState.currentPage != 0) {
      pagerState.scrollToPage(0)
    }
  }
  if (!visible) return

  val tokens = LocalLuminaTokens.current
  val statusTop = topInsetOverride ?: WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = bottomInsetOverride ?: WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val baseBackdrop = LocalLuminaBackdrop.current
  val glassBackdrop = remember(baseBackdrop) { baseBackdrop.copy(blurScale = progressFn) }
  val scope = rememberCoroutineScope()

  CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {
    BoxWithConstraints(
      modifier =
        modifier
          .fillMaxSize()
          .testTag("unified_shade_overlay"),
    ) {
      val isWideLayout = maxWidth >= 560.dp

      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .drawBehind {
              drawRect(
                Color.Black.copy(
                  alpha = (if (tokens.isMidnight) 0.40f else 0.20f) * progressFn().coerceIn(0f, 1f),
                ),
              )
            }
            .pointerInput(Unit) {
              var dragUp = 0f
              detectVerticalDragGestures(
                onDragStart = { dragUp = 0f },
                onVerticalDrag = { change, dragAmount ->
                  change.consume()
                  dragUp += dragAmount
                },
                onDragEnd = {
                  if (dragUp < -60f) onDismiss()
                },
              )
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            ),
      )

      val shadeInnerContent: @Composable (Modifier) -> Unit = { colModifier ->
        Column(
          modifier = colModifier,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Compact Shade Status Bar: live Time on left, Battery percentage & charging state on right
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = state.currentTimeText,
              style = MaterialTheme.typography.titleSmall.tabular().copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              ),
              modifier = Modifier.testTag("shade_header_time"),
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.testTag("shade_header_battery"),
            ) {
              Icon(
                imageVector =
                  if (state.isBatteryCharging) Icons.Rounded.BatteryChargingFull
                  else Icons.Rounded.BatteryStd,
                contentDescription = "Battery",
                tint = if (state.isBatteryCharging) LuminaEmerald else Color.White,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "${state.batteryPercent}%",
                style = MaterialTheme.typography.labelMedium.tabular().copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
          }

          // Two-screen switcher pill: Controls (left screen) | Notifications (right screen)
          LiquidGlassSurface(
            modifier =
              Modifier
                .align(Alignment.CenterHorizontally)
                .testTag("unified_shade_tabs"),
            shape = RoundedCornerShape(50),
            blurRadius = 22.dp,
          ) {
            Row(
              modifier = Modifier.padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ShadePageTab(
                label = "Controls",
                badgeCount = 0,
                selected = pagerState.currentPage == 0,
                onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                modifier = Modifier.testTag("unified_shade_tab_controls"),
              )
              ShadePageTab(
                label = "Notifications",
                badgeCount = state.notifications.size,
                selected = pagerState.currentPage == 1,
                onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                modifier = Modifier.testTag("unified_shade_tab_notifications"),
              )
            }
          }

          HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.weight(1f).fillMaxWidth(),
          ) { page ->
            if (page == 0) {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
              ) {
                QuickControlContent(
                  state = state,
                  onOpenAirplaneSettings = onOpenAirplaneSettings,
                  onOpenCellularSettings = onOpenCellularSettings,
                  onOpenWifiSettings = onOpenWifiSettings,
                  onOpenBluetoothSettings = onOpenBluetoothSettings,
                  onTogglePlayPause = onTogglePlayPause,
                  onSkipNext = onSkipNext,
                  onSkipPrev = onSkipPrev,
                  onBrightnessChange = onBrightnessChange,
                  onVolumeChange = onVolumeChange,
                  onToggleFlashlight = onToggleFlashlight,
                  onLaunchTimer = onLaunchTimer,
                  onLaunchCalculator = onLaunchCalculator,
                  onToggleScreenRecord = onToggleScreenRecord,
                  onToggleDoNotDisturb = onToggleDoNotDisturb,
                  onOpenHotspotSettings = onOpenHotspotSettings,
                  onOpenCastSettings = onOpenCastSettings,
                  onOpenQuickShare = onOpenQuickShare,
                  onOpenDrivingMode = onOpenDrivingMode,
                  onOpenBatterySaver = onOpenBatterySaver,
                  onOpenSystemSettings = onOpenSystemSettings,
                  onToggleTheme = onToggleTheme,
                  onToggleEdgeOverlay = onToggleEdgeOverlay,
                  onRequestDefaultHome = onRequestDefaultHome,
                  onRequestMediaAccess = onRequestMediaAccess,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            } else {
              NotificationCenterContent(
                state = state,
                onOpenNotification = onOpenNotification,
                onTriggerAction = onTriggerAction,
                onDismissNotification = onDismissNotification,
                onClearAll = onClearAll,
                onRequestNotificationAccess = onRequestMediaAccess,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          // Bottom pull-up handle to close from anywhere inside either scrollable page
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("unified_shade_close_handle")
                .pointerInput(Unit) {
                  var dragUp = 0f
                  detectVerticalDragGestures(
                    onDragStart = { dragUp = 0f },
                    onVerticalDrag = { change, dragAmount ->
                      change.consume()
                      dragUp += dragAmount
                    },
                    onDragEnd = {
                      if (dragUp < -36f) onDismiss()
                    },
                  )
                }
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .width(52.dp)
                  .height(5.dp)
                  .clip(RoundedCornerShape(50))
                  .background(Color.White.copy(alpha = 0.62f)),
            )
          }
        }
      }

      if (isWideLayout) {
        val popoverWidth = (maxWidth - 32.dp).coerceAtMost(430.dp)
        val popoverHeight = (maxHeight - statusTop - navBottom - 20.dp).coerceIn(420.dp, 680.dp)
        val targetCenterX = maxWidth * state.shadeAnchorXFraction.coerceIn(0f, 1f)
        val maxStartPad = (maxWidth - popoverWidth - 16.dp).coerceAtLeast(16.dp)
        val startPad = (targetCenterX - popoverWidth / 2f).coerceIn(16.dp, maxStartPad)
        val anchorOriginX = state.shadeAnchorXFraction.coerceIn(0.10f, 0.90f)

        LiquidGlassSurface(
          modifier =
            Modifier
              .padding(top = statusTop + 8.dp, start = startPad, bottom = navBottom + 8.dp)
              .width(popoverWidth)
              .height(popoverHeight)
              .align(Alignment.TopStart)
              .testTag("unified_shade_popover")
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              )
              .graphicsLayer {
                val p = progressFn().coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * -72f
                scaleX = 0.88f + 0.12f * p
                scaleY = 0.88f + 0.12f * p
                transformOrigin = TransformOrigin(anchorOriginX, 0f)
              },
          shape = LuminaSquircleShape,
          blurRadius = 30.dp,
        ) {
          shadeInnerContent(Modifier.fillMaxSize().padding(14.dp))
        }
      } else {
        shadeInnerContent(
          Modifier
            .fillMaxSize()
            .widthIn(max = 580.dp)
            .align(Alignment.TopCenter)
            .padding(
              top = statusTop + 8.dp,
              start = 14.dp,
              end = 14.dp,
              bottom = navBottom + 8.dp,
            )
            .graphicsLayer {
              val p = progressFn().coerceIn(0f, 1f)
              alpha = p
              translationY = (1f - p) * -110f
              scaleX = 0.94f + 0.06f * p
              scaleY = 0.94f + 0.06f * p
            },
        )
      }
    }
  }
}

@Composable
private fun ShadePageTab(
  label: String,
  badgeCount: Int,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .semantics { this.selected = selected }
        .clip(RoundedCornerShape(50))
        .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          color = if (selected) Color.White else Color.White.copy(alpha = 0.70f),
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        ),
      )
      if (badgeCount > 0) {
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) LuminaBlue else Color.White.copy(alpha = 0.22f))
              .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
          Text(
            text = badgeCount.toString(),
            style = MaterialTheme.typography.labelSmall.tabular().copy(
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }
      }
    }
  }
}

@Composable
fun NotificationCenterOverlay(
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onOpenNotification: (AosNotification) -> Unit,
  onTriggerAction: (AosNotification, AosNotificationAction) -> Unit,
  onDismissNotification: (String) -> Unit,
  onClearAll: () -> Unit,
  onRequestNotificationAccess: () -> Unit,
  topInsetOverride: Dp? = null,
  bottomInsetOverride: Dp? = null,
  modifier: Modifier = Modifier,
) {
  val animated by animateFloatAsState(
    targetValue = state.notificationShadeProgress,
    animationSpec = LuminaMotion.glideFloat(),
    label = "notifShadeProgress",
  )
  val dragRef = rememberUpdatedState(state.shadeDragging to state.notificationShadeProgress)
  val progressFn: () -> Float = remember {
    { if (dragRef.value.first) dragRef.value.second else animated }
  }
  val visible by remember { derivedStateOf { progressFn() > 0.01f } }
  if (!visible) return

  val tokens = LocalLuminaTokens.current
  val statusTop = topInsetOverride ?: WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = bottomInsetOverride ?: WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val baseBackdrop = LocalLuminaBackdrop.current
  val glassBackdrop = remember(baseBackdrop) { baseBackdrop.copy(blurScale = progressFn) }

  CompositionLocalProvider(LocalLuminaBackdrop provides glassBackdrop) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .testTag("notification_center_overlay")
          .drawBehind {
            drawRect(
              Color.Black.copy(
                alpha = (if (tokens.isMidnight) 0.42f else 0.22f) * progressFn().coerceIn(0f, 1f),
              ),
            )
          }
          .pointerInput(Unit) {
            var dragUp = 0f
            detectVerticalDragGestures(
              onDragStart = { dragUp = 0f },
              onVerticalDrag = { change, dragAmount ->
                change.consume()
                dragUp += dragAmount
              },
              onDragEnd = {
                if (dragUp < -60f) onDismiss()
              },
            )
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(
            top = statusTop + 18.dp,
            start = 18.dp,
            end = 18.dp,
            bottom = navBottom + 20.dp,
          ),
    ) {
      NotificationCenterContent(
        state = state,
        onOpenNotification = onOpenNotification,
        onTriggerAction = onTriggerAction,
        onDismissNotification = onDismissNotification,
        onClearAll = onClearAll,
        onRequestNotificationAccess = onRequestNotificationAccess,
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .align(Alignment.TopCenter)
            .graphicsLayer {
              val p = progressFn().coerceIn(0f, 1f)
              alpha = p
              translationY = (1f - p) * -120f
              scaleX = 0.95f + 0.05f * p
              scaleY = 0.95f + 0.05f * p
            },
      )
    }
  }
}

@Composable
fun NotificationCenterContent(
  state: LuminaUiState,
  onOpenNotification: (AosNotification) -> Unit,
  onTriggerAction: (AosNotification, AosNotificationAction) -> Unit,
  onDismissNotification: (String) -> Unit,
  onClearAll: () -> Unit,
  onRequestNotificationAccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasClearable = remember(state.notifications) {
    state.notifications.any { !it.isCall }
  }

  Column(
    modifier = modifier.testTag("notification_center_content"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Section bar: title + count + Clear All pill (clock/date omitted per user preference)
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Notifications",
          style = MaterialTheme.typography.titleMedium.copy(
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        if (state.notifications.isNotEmpty()) {
          Box(
            modifier =
              Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
          ) {
            Text(
              text = state.notifications.size.toString(),
              style = MaterialTheme.typography.labelSmall.tabular().copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              ),
            )
          }
        }
      }

      if (hasClearable) {
        LiquidGlassSurface(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .testTag("notif_clear_all")
              .clickable(onClick = onClearAll),
          shape = RoundedCornerShape(50),
          blurRadius = 20.dp,
        ) {
          Text(
            text = "Clear All",
            style = MaterialTheme.typography.labelMedium.copy(
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
        }
      }
    }

    if (!state.mediaAccessGranted) {
      LiquidGlassSurface(
        modifier =
          Modifier
            .fillMaxWidth()
            .testTag("notif_enable_access")
            .clickable(onClick = onRequestNotificationAccess),
        shape = LuminaSquircleShape,
        blurRadius = 24.dp,
        tintColor = LuminaBlue,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(LuminaBlue),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.NotificationsActive,
              contentDescription = "Notification Access",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Allow Notification Access",
              style = MaterialTheme.typography.titleSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              ),
            )
            Text(
              text = "Tap to show live alerts and calls in aOS",
              style = MaterialTheme.typography.bodySmall.copy(
                color = Color.White.copy(alpha = 0.76f),
              ),
            )
          }
        }
      }
    }

    if (state.notifications.isEmpty()) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        LiquidGlassSurface(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          shape = LuminaSquircleShape,
          blurRadius = 22.dp,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.NotificationsNone,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.72f),
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = if (state.mediaAccessGranted) "No notifications right now" else "Enable Notification Access to view alerts",
              style = MaterialTheme.typography.bodyMedium.copy(
                color = Color.White.copy(alpha = 0.80f),
              ),
            )
          }
        }
      }
    } else {
      LazyColumn(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("notif_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        items(state.notifications, key = { it.key }) { item ->
          SwipeableNotificationCard(
            item = item,
            onOpen = { onOpenNotification(item) },
            onAction = { action -> onTriggerAction(item, action) },
            onDismiss = { onDismissNotification(item.key) },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNotificationCard(
  item: AosNotification,
  onOpen: () -> Unit,
  onAction: (AosNotificationAction) -> Unit,
  onDismiss: () -> Unit,
) {
  if (item.isCall) {
    NotificationCardBody(
      item = item,
      showBackdrop = true,
      onOpen = onOpen,
      onAction = onAction,
      onCloseClick = null,
    )
    return
  }

  val dismissState = rememberSwipeToDismissBoxState()
  val currentOnDismiss by rememberUpdatedState(onDismiss)
  LaunchedEffect(dismissState.currentValue) {
    if (
      dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd ||
      dismissState.currentValue == SwipeToDismissBoxValue.EndToStart
    ) {
      currentOnDismiss()
    }
  }

  SwipeToDismissBox(
    state = dismissState,
    backgroundContent = {},
    modifier = Modifier.fillMaxWidth().testTag("notif_swipe_box"),
  ) {
    NotificationCardBody(
      item = item,
      showBackdrop = true,
      onOpen = onOpen,
      onAction = onAction,
      onCloseClick = onDismiss,
    )
  }
}

@Composable
fun HeadsUpBannerHost(
  notification: AosNotification?,
  showBackdrop: Boolean,
  topInset: Dp,
  onOpen: (AosNotification) -> Unit,
  onAction: (AosNotification, AosNotificationAction) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = notification != null,
    enter = fadeIn(LuminaMotion.snappyFloat()) + slideInVertically(LuminaMotion.snappy()) { -it },
    exit = fadeOut(LuminaMotion.fluidFloat()) + slideOutVertically(LuminaMotion.fluidIntOffset()) { -it },
    modifier = modifier,
  ) {
    if (notification == null) return@AnimatedVisibility
    var dragX by remember(notification.key) { mutableFloatStateOf(0f) }
    var dragY by remember(notification.key) { mutableFloatStateOf(0f) }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(top = topInset + 8.dp, start = 14.dp, end = 14.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      Box(
        modifier =
          Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .offset { IntOffset(dragX.roundToInt(), dragY.coerceAtMost(24f).roundToInt()) }
            .pointerInput(notification.key) {
              detectDragGestures(
                onDragEnd = {
                  if (dragY < -56f || abs(dragX) > 160f) {
                    onDismiss()
                  }
                  dragX = 0f
                  dragY = 0f
                },
                onDragCancel = {
                  dragX = 0f
                  dragY = 0f
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  dragX += dragAmount.x
                  dragY += dragAmount.y
                },
              )
            },
      ) {
        NotificationCardBody(
          item = notification,
          showBackdrop = showBackdrop,
          onOpen = { onOpen(notification) },
          onAction = { action -> onAction(notification, action) },
          onCloseClick = onDismiss,
        )
      }
    }
  }
}

@Composable
private fun NotificationCardBody(
  item: AosNotification,
  showBackdrop: Boolean,
  onOpen: () -> Unit,
  onAction: (AosNotificationAction) -> Unit,
  onCloseClick: (() -> Unit)?,
) {
  val tokens = LocalLuminaTokens.current
  val answerAction = item.actions.firstOrNull { it.role == CallActionRole.ANSWER }
  val hangUpAction = item.actions.firstOrNull { it.role == CallActionRole.HANG_UP }
  val otherActions = item.actions.filter { it.role == CallActionRole.OTHER }

  LiquidGlassSurface(
    modifier =
      Modifier
        .fillMaxWidth()
        .testTag(if (item.isCall) "notif_call_card" else "notif_card")
        .clickable(onClick = onOpen),
    shape = LuminaSquircleShape,
    blurRadius = 26.dp,
    showBackdrop = showBackdrop,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .then(
            if (!showBackdrop) {
              Modifier.background(
                if (tokens.isMidnight) Color(0xC20D1322) else Color(0xB3161E2E),
              )
            } else {
              Modifier
            },
          )
          .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(36.dp)
                .clip(LuminaSquircleShape)
                .background(if (item.isCall) LuminaEmerald.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            val iconBmp = item.appIcon
            if (iconBmp != null && !item.isCall) {
              Image(
                bitmap = iconBmp,
                contentDescription = item.appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(
                imageVector = if (item.isCall) Icons.Rounded.Call else Icons.Rounded.Notifications,
                contentDescription = item.appName,
                tint = if (item.isCall) LuminaEmerald else Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (item.isCall) "${item.appName} Call" else item.appName,
                style = MaterialTheme.typography.labelSmall.copy(
                  color = if (item.isCall) LuminaEmerald else Color.White.copy(alpha = 0.72f),
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              Text(
                text = formatRelativePostTime(item.postTimeMillis),
                style = MaterialTheme.typography.labelSmall.tabular().copy(
                  color = Color.White.copy(alpha = 0.62f),
                ),
              )
            }

            Text(
              text = item.title,
              style = MaterialTheme.typography.titleSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )

            if (item.text.isNotEmpty()) {
              Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall.copy(
                  color = Color.White.copy(alpha = 0.84f),
                ),
                maxLines = if (item.isCall) 2 else 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (onCloseClick != null) {
            IconButton(
              onClick = onCloseClick,
              modifier = Modifier.testTag("notif_dismiss_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss notification",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        if (item.isCall || answerAction != null || hangUpAction != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (hangUpAction != null) {
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LuminaCoral)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .testTag("call_hangup_btn")
                    .clickable { onAction(hangUpAction) },
                contentAlignment = Alignment.Center,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = "Hang up",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Hang up",
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  )
                }
              }
            }

            if (answerAction != null) {
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LuminaEmerald)
                    .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(50))
                    .testTag("call_answer_btn")
                    .clickable { onAction(answerAction) },
                contentAlignment = Alignment.Center,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Answer",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Answer",
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  )
                }
              }
            }
          }
        } else if (otherActions.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            otherActions.forEach { act ->
              Box(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                    .clickable { onAction(act) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = act.title,
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun formatRelativePostTime(postTimeMillis: Long): String {
  if (postTimeMillis <= 0L) return "Now"
  val now = System.currentTimeMillis()
  val diff = (now - postTimeMillis).coerceAtLeast(0L)
  return if (diff < 60_000L) {
    "Now"
  } else {
    DateUtils.getRelativeTimeSpanString(
      postTimeMillis,
      now,
      DateUtils.MINUTE_IN_MILLIS,
      DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
  }
}
