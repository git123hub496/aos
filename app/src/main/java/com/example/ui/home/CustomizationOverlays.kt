package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CustomWallpaperEntry
import com.example.model.HardwareButtonEdge
import com.example.model.HardwareButtonProfile
import com.example.model.IconSizePreset
import com.example.model.IconStyleMode
import com.example.model.IconTintOption
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.glass.WallpaperArtCanvas
import com.example.ui.glass.WallpaperPreset
import com.example.ui.glass.compatBlur
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.LuminaEmerald
import com.example.ui.theme.LuminaMotion
import com.example.ui.theme.LuminaOrange
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun EditModePopoverMenu(
  visible: Boolean,
  onDismiss: () -> Unit,
  onOpenWidgets: () -> Unit,
  onOpenIconStyles: () -> Unit,
  onOpenWallpaperStudio: () -> Unit,
  onOpenLauncherSettings: () -> Unit,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 36.dp) statusTop else 36.dp

  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn(LuminaMotion.snappyFloat()) +
        scaleIn(
          initialScale = 0.85f,
          transformOrigin = TransformOrigin(0.1f, 0f),
          animationSpec = LuminaMotion.snappyFloat(),
        ),
    exit = fadeOut() + scaleOut(targetScale = 0.85f, transformOrigin = TransformOrigin(0.1f, 0f)),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(top = safeTop + 50.dp, start = 20.dp),
      contentAlignment = Alignment.TopStart,
    ) {
      LiquidGlassSurface(
        modifier =
          Modifier
            .width(244.dp)
            .testTag("edit_popover_menu")
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
        shape = LuminaSquircleShape,
        blurRadius = 40.dp,
        tintColor = null,
        uniformBlur = true,
      ) {
        Column(modifier = Modifier.fillMaxWidth().background(Color(0x660B1220))) {
          PopoverMenuRow(
            label = "Add Widgets",
            icon = Icons.Rounded.Widgets,
            testTag = "edit_menu_widgets",
            onClick = onOpenWidgets,
          )
          PopoverDivider()
          PopoverMenuRow(
            label = "Customize Icons",
            icon = Icons.Rounded.Palette,
            testTag = "edit_menu_icons",
            onClick = onOpenIconStyles,
          )
          PopoverDivider()
          PopoverMenuRow(
            label = "Change Wallpaper",
            icon = Icons.Rounded.Wallpaper,
            testTag = "edit_menu_wallpaper",
            onClick = onOpenWallpaperStudio,
          )
          PopoverDivider()
          PopoverMenuRow(
            label = "Settings",
            icon = Icons.Rounded.Settings,
            testTag = "edit_menu_settings",
            onClick = onOpenLauncherSettings,
          )
        }
      }
    }
  }
}

@Composable
private fun PopoverDivider() {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(Color.White.copy(alpha = 0.14f)),
  )
}

@Composable
private fun PopoverMenuRow(
  label: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag(testTag)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall.copy(
        color = Color.White,
        fontWeight = FontWeight.Medium,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = Color.White.copy(alpha = 0.90f),
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun IconStyleCustomizerOverlay(
  visible: Boolean,
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onSelectStyle: (IconStyleMode) -> Unit,
  onSelectTint: (IconTintOption) -> Unit,
  onSelectSize: (IconSizePreset) -> Unit,
  onToggleLabels: (Boolean) -> Unit,
) {
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(LuminaMotion.fluidFloat()) + slideInVertically { it / 2 },
    exit = fadeOut() + slideOutVertically { it / 2 },
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(horizontal = 14.dp, vertical = navBottom + 14.dp),
      contentAlignment = Alignment.BottomCenter,
    ) {
      LiquidGlassSurface(
        modifier =
          Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .testTag("icon_style_overlay")
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
        shape = LuminaSquircleShape,
        blurRadius = 30.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.Palette, contentDescription = null, tint = LuminaCyan)
              Text(
                text = "Customize Icons",
                style = MaterialTheme.typography.titleMedium.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
          }

          // 3 Icon Style Modes: Default (Light), Dark, Glass
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            IconStyleMode.entries.forEach { mode ->
              val selected = state.iconStyle == mode
              LiquidGlassSurface(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("icon_style_${mode.name}")
                    .clickable { onSelectStyle(mode) }
                    .then(
                      if (selected) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
                      else Modifier,
                    ),
                shape = LuminaSquircleShape,
                blurRadius = 20.dp,
                tintColor = if (selected) LuminaBlue else null,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector =
                      when (mode) {
                        IconStyleMode.DEFAULT -> Icons.Rounded.LightMode
                        IconStyleMode.DARK -> Icons.Rounded.DarkMode
                        IconStyleMode.GLASS -> Icons.Rounded.AutoAwesome
                      },
                    contentDescription = mode.title,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = mode.title,
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = Color.White,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                  )
                }
              }
            }
          }

          // Math-based Color Tint Swatches
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Icon Color Tint",
              style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.82f)),
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(IconTintOption.entries, key = { it.name }) { opt ->
                val selected = state.iconTint == opt
                Box(
                  modifier =
                    Modifier
                      .size(48.dp)
                      .testTag("icon_tint_${opt.name}")
                      .clip(CircleShape)
                      .clickable { onSelectTint(opt) },
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(opt.color ?: Color(0xFF94A3B8))
                        .border(
                          width = if (selected) 2.5.dp else 1.dp,
                          color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                          shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = opt.title,
                        tint = if (opt == IconTintOption.FROST) Color(0xFF0F172A) else Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // Icon Size & App Labels
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconSizePreset.entries.forEach { preset ->
              val selected = state.iconSize == preset
              LiquidGlassSurface(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("icon_size_${preset.name}")
                    .clickable { onSelectSize(preset) }
                    .then(
                      if (selected) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
                      else Modifier,
                    ),
                shape = LuminaSquircleShape,
                blurRadius = 18.dp,
                tintColor = if (selected) LuminaBlue else null,
              ) {
                Text(
                  text = preset.title,
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Show App Labels",
              style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
            )
            Switch(
              checked = state.showHomeLabels,
              onCheckedChange = onToggleLabels,
              modifier = Modifier.testTag("icon_labels_switch"),
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = LuminaCyan,
              ),
            )
          }
        }
      }
    }
  }
}

@Composable
fun WallpaperStudioOverlay(
  visible: Boolean,
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onBrowseDevicePhotos: () -> Unit,
  onSelectCustomEntry: (CustomWallpaperEntry) -> Unit,
  onDeleteCustomEntry: (CustomWallpaperEntry) -> Unit,
  onSelectPreset: (WallpaperPreset) -> Unit,
  onWallpaperBlurChange: (Float) -> Unit,
  onWallpaperDimChange: (Float) -> Unit,
  onToggleParallax: (Boolean) -> Unit,
  onApplyToDevice: () -> Unit,
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 28.dp) statusTop else 28.dp
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(LuminaMotion.fluidFloat()) + scaleIn(initialScale = 0.94f, animationSpec = LuminaMotion.fluidFloat()),
    exit = fadeOut() + scaleOut(targetScale = 0.94f),
  ) {
    val presets = remember {
      WallpaperPreset.entries.filter { it != WallpaperPreset.CUSTOM_PHOTO }
    }
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.48f))
          .testTag("wallpaper_studio_overlay")
          .padding(
            top = safeTop + 8.dp,
            bottom = navBottom + 12.dp,
            start = 16.dp,
            end = 16.dp,
          ),
      contentAlignment = Alignment.Center,
    ) {
      LiquidGlassSurface(
        modifier = Modifier.widthIn(max = 620.dp).fillMaxSize(),
        shape = LuminaSquircleShape,
        blurRadius = 30.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = LuminaCyan)
              Text(
                text = "Wallpaper Studio",
                style = MaterialTheme.typography.titleLarge.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Wallpaper Studio", tint = Color.White)
            }
          }

          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
          ) {
            // Live Blurred Wallpaper Preview
            item {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(LuminaSquircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), LuminaSquircleShape),
              ) {
                WallpaperArtCanvas(
                  preset = state.wallpaperPreset,
                  customBitmap = state.customWallpaperBitmap,
                  isMidnight = state.isMidnightMode,
                  dimAmount = state.wallpaperDimAmount,
                  modifier = Modifier.fillMaxSize().compatBlur(state.wallpaperBlurDp.dp),
                )
                LiquidGlassSurface(
                  modifier =
                    Modifier
                      .align(Alignment.BottomEnd)
                      .padding(10.dp)
                      .height(48.dp)
                      .testTag("wallpaper_apply_device_btn")
                      .clickable(onClick = onApplyToDevice),
                  shape = RoundedCornerShape(50),
                  blurRadius = 20.dp,
                  tintColor = LuminaBlue,
                ) {
                  Text(
                    text = "Set Lock & Home",
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp),
                  )
                }
              }
            }

            // Photos, Screenshots & Downloads Picker (Zero-permission Android Photo Picker)
            item {
              LiquidGlassSurface(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("wallpaper_browse_photos_btn")
                    .clickable(onClick = onBrowseDevicePhotos),
                shape = LuminaSquircleShape,
                blurRadius = 22.dp,
                tintColor = LuminaBlue,
              ) {
                Row(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                    Column {
                      Text(
                        text = "Photos, Screenshots & Downloads",
                        style = MaterialTheme.typography.titleSmall.copy(
                          color = Color.White,
                          fontWeight = FontWeight.SemiBold,
                        ),
                      )
                      Text(
                        text = "Pick from camera roll, screenshots or downloads",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.74f)),
                      )
                    }
                  }
                  Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                }
              }
            }

            // User's Added Photos & Downloads Gallery
            if (state.customWallpaperGallery.isNotEmpty()) {
              item {
                Text(
                  text = "Saved Photos & Downloads",
                  style = MaterialTheme.typography.titleSmall.copy(color = Color.White.copy(alpha = 0.9f)),
                )
              }
              item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  items(state.customWallpaperGallery, key = { it.id }) { entry ->
                    val selected =
                      state.wallpaperPreset == WallpaperPreset.CUSTOM_PHOTO &&
                        state.activeCustomWallpaperId == entry.id
                    Box(
                      modifier =
                        Modifier
                          .width(96.dp)
                          .height(136.dp)
                          .clip(LuminaSquircleShape)
                          .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) LuminaCyan else Color.White.copy(alpha = 0.25f),
                            shape = LuminaSquircleShape,
                          )
                          .clickable { onSelectCustomEntry(entry) },
                    ) {
                      Image(
                        bitmap = entry.bitmap,
                        contentDescription = "Saved wallpaper",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                      IconButton(
                        onClick = { onDeleteCustomEntry(entry) },
                        modifier = Modifier.align(Alignment.TopEnd),
                      ) {
                        Box(
                          modifier =
                            Modifier
                              .size(24.dp)
                              .clip(CircleShape)
                              .background(Color.Black.copy(alpha = 0.56f)),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete photo",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                          )
                        }
                      }
                      if (selected) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Active",
                          tint = Color.White,
                          modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(18.dp),
                        )
                      }
                    }
                  }
                }
              }
            }

            // Natural Wallpaper Blur & Dimming Controls
            item {
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = LuminaSquircleShape,
                blurRadius = 20.dp,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = LuminaCyan, modifier = Modifier.size(20.dp))
                      Text(
                        text = "Natural Wallpaper Blur",
                        style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                      )
                    }
                    Text(
                      text = "${state.wallpaperBlurDp.roundToInt()} dp",
                      style = MaterialTheme.typography.labelLarge.tabular().copy(color = LuminaCyan),
                    )
                  }
                  Slider(
                    value = state.wallpaperBlurDp,
                    onValueChange = onWallpaperBlurChange,
                    valueRange = 0f..40f,
                    modifier = Modifier.fillMaxWidth().testTag("wallpaper_blur_slider"),
                    colors = SliderDefaults.colors(
                      thumbColor = Color.White,
                      activeTrackColor = LuminaCyan,
                      inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Background Dim",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Text(
                      text = "${(state.wallpaperDimAmount * 100f).roundToInt()}%",
                      style = MaterialTheme.typography.labelLarge.tabular().copy(color = Color.White.copy(alpha = 0.85f)),
                    )
                  }
                  Slider(
                    value = state.wallpaperDimAmount,
                    onValueChange = onWallpaperDimChange,
                    valueRange = 0f..0.70f,
                    modifier = Modifier.fillMaxWidth().testTag("wallpaper_dim_slider"),
                    colors = SliderDefaults.colors(
                      thumbColor = Color.White,
                      activeTrackColor = LuminaBlue,
                      inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Wallpaper Parallax Motion",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Switch(
                      checked = state.wallpaperParallaxEnabled,
                      onCheckedChange = onToggleParallax,
                      modifier = Modifier.testTag("wallpaper_parallax_switch"),
                      colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = LuminaCyan,
                      ),
                    )
                  }
                }
              }
            }

            // Built-in aOS Presets
            item {
              Text(
                text = "aOS Glass Wallpapers",
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White.copy(alpha = 0.9f)),
              )
            }
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(presets, key = { it.name }) { preset ->
                  val selected = state.wallpaperPreset == preset
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(88.dp).clickable { onSelectPreset(preset) },
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .width(88.dp)
                          .height(124.dp)
                          .clip(LuminaSquircleShape)
                          .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) LuminaCyan else Color.White.copy(alpha = 0.3f),
                            shape = LuminaSquircleShape,
                          ),
                    ) {
                      WallpaperArtCanvas(
                        preset = preset,
                        customBitmap = null,
                        isMidnight = state.isMidnightMode,
                      )
                      if (selected) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Selected",
                          tint = Color.White,
                          modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(18.dp),
                        )
                      }
                    }
                    Text(
                      text = preset.title,
                      style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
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
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherSettingsOverlay(
  visible: Boolean,
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onSetPlainMode: (Boolean) -> Unit,
  onGlassBlurChange: (Float) -> Unit,
  onOpenWallpaperStudio: () -> Unit,
  onOpenIconStyles: () -> Unit,
  onToggleTheme: () -> Unit,
  onToggleLabels: (Boolean) -> Unit,
  onToggleParallax: (Boolean) -> Unit,
  onRequestDefaultHome: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onSelectButtonProfile: (HardwareButtonProfile) -> Unit = {},
  onSelectButtonEdges: (volumeEdge: HardwareButtonEdge, powerEdge: HardwareButtonEdge) -> Unit = { _, _ -> },
  onButtonPositionsChange: (volumeY: Float, powerY: Float) -> Unit = { _, _ -> },
  onPreviewVolumeOverlay: () -> Unit = {},
  onPreviewPowerOverlay: () -> Unit = {},
  onToggleCustomBackGesture: (Boolean) -> Unit = {},
  onToggleAosPieces: (Boolean) -> Unit = {},
) {
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val safeTop = if (statusTop > 28.dp) statusTop else 28.dp
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(LuminaMotion.fluidFloat()) + scaleIn(initialScale = 0.95f, animationSpec = LuminaMotion.fluidFloat()),
    exit = fadeOut() + scaleOut(targetScale = 0.95f),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.44f))
          .testTag("launcher_settings_overlay")
          .padding(
            top = safeTop + 6.dp,
            bottom = navBottom + 10.dp,
            start = 14.dp,
            end = 14.dp,
          ),
      contentAlignment = Alignment.Center,
    ) {
      LiquidGlassSurface(
        modifier = Modifier.widthIn(max = 620.dp).fillMaxSize(),
        shape = LuminaSquircleShape,
        blurRadius = 30.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.Settings, contentDescription = null, tint = LuminaCyan)
              Text(
                text = "Launcher Settings",
                style = MaterialTheme.typography.titleLarge.copy(
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Settings", tint = Color.White)
            }
          }

          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("settings_lazy_column"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
          ) {
            // Surface Style: Liquid Glass vs Plain + Blur Strength Slider
            item {
              Text(
                text = "Glass & Surface Material",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.80f)),
              )
            }
            item {
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = LuminaSquircleShape,
                blurRadius = 22.dp,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    val glassSelected = !state.isPlainSurfaceMode
                    LiquidGlassSurface(
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(50.dp)
                          .testTag("settings_surface_glass")
                          .clickable { onSetPlainMode(false) }
                          .then(
                            if (glassSelected) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
                            else Modifier,
                          ),
                      shape = LuminaSquircleShape,
                      blurRadius = 18.dp,
                      tintColor = if (glassSelected) LuminaBlue else null,
                    ) {
                      Text(
                        text = "Liquid Glass",
                        style = MaterialTheme.typography.labelLarge.copy(
                          color = Color.White,
                          fontWeight = if (glassSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                      )
                    }

                    val plainSelected = state.isPlainSurfaceMode
                    LiquidGlassSurface(
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(50.dp)
                          .testTag("settings_surface_plain")
                          .clickable { onSetPlainMode(true) }
                          .then(
                            if (plainSelected) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
                            else Modifier,
                          ),
                      shape = LuminaSquircleShape,
                      blurRadius = 18.dp,
                      tintColor = if (plainSelected) LuminaBlue else null,
                    ) {
                      Text(
                        text = "Plain Surface",
                        style = MaterialTheme.typography.labelLarge.copy(
                          color = Color.White,
                          fontWeight = if (plainSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                      )
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Glass Blur Strength",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Text(
                      text = if (state.isPlainSurfaceMode) "Off" else "${state.glassBlurRadiusDp.roundToInt()} dp",
                      style = MaterialTheme.typography.labelLarge.tabular().copy(color = LuminaCyan),
                    )
                  }
                  Slider(
                    value = state.glassBlurRadiusDp,
                    onValueChange = onGlassBlurChange,
                    valueRange = 0f..44f,
                    enabled = !state.isPlainSurfaceMode,
                    modifier = Modifier.fillMaxWidth().testTag("settings_glass_blur_slider"),
                    colors = SliderDefaults.colors(
                      thumbColor = Color.White,
                      activeTrackColor = LuminaCyan,
                      inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                  )
                }
              }
            }

            // Wallpaper & Icons Navigation
            item {
              Text(
                text = "Personalization",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.80f)),
              )
            }
            item {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassSurface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(60.dp)
                      .testTag("settings_open_wallpaper")
                      .clickable(onClick = onOpenWallpaperStudio),
                  shape = LuminaSquircleShape,
                  blurRadius = 20.dp,
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = LuminaCyan)
                      Column {
                        Text(
                          text = "Wallpaper & Natural Blur",
                          style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                        )
                        Text(
                          text = "Photos, screenshots, downloads & ${state.wallpaperBlurDp.roundToInt()} dp blur",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                      }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                  }
                }

                LiquidGlassSurface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(60.dp)
                      .testTag("settings_open_icons")
                      .clickable(onClick = onOpenIconStyles),
                  shape = LuminaSquircleShape,
                  blurRadius = 20.dp,
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(Icons.Rounded.Palette, contentDescription = null, tint = LuminaCyan)
                      Column {
                        Text(
                          text = "Icon Theme & Tint",
                          style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                        )
                        Text(
                          text = "${state.iconStyle.title} • ${state.iconTint.title} • ${state.iconSize.title}",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                      }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                  }
                }
              }
            }

            // Home Display Toggles
            item {
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = LuminaSquircleShape,
                blurRadius = 20.dp,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_theme_row")
                        .clickable(onClick = onToggleTheme),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Midnight Appearance",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Switch(
                      checked = state.isMidnightMode,
                      onCheckedChange = { onToggleTheme() },
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LuminaCyan),
                    )
                  }
                  PopoverDivider()
                  Row(
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Show App Labels on Home",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Switch(
                      checked = state.showHomeLabels,
                      onCheckedChange = onToggleLabels,
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LuminaCyan),
                    )
                  }
                  PopoverDivider()
                  Row(
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Wallpaper Parallax",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                    Switch(
                      checked = state.wallpaperParallaxEnabled,
                      onCheckedChange = onToggleParallax,
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LuminaCyan),
                    )
                  }
                }
              }
            }

            // System Integration
            item {
              Text(
                text = "System Integration",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.80f)),
              )
            }
            item {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassSurface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(60.dp)
                      .testTag("settings_default_home")
                      .clickable(onClick = onRequestDefaultHome),
                  shape = LuminaSquircleShape,
                  blurRadius = 20.dp,
                  tintColor = if (state.isDefaultHomeApp) LuminaEmerald else null,
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White)
                      Column {
                        Text("Default Home Launcher", style = MaterialTheme.typography.titleSmall.copy(color = Color.White))
                        Text(
                          text = if (state.isDefaultHomeApp) "aOS is active as Home app" else "Tap to set aOS as Home app",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                      }
                    }
                    Icon(
                      imageVector = if (state.isDefaultHomeApp) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.OpenInNew,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  }
                }

                LiquidGlassSurface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(60.dp)
                      .testTag("settings_edge_overlay")
                      .clickable(onClick = onToggleEdgeOverlay),
                  shape = LuminaSquircleShape,
                  blurRadius = 20.dp,
                  tintColor = if (state.edgeOverlayEnabled) LuminaBlue else null,
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color.White)
                      Column {
                        Text("System Shades & Alerts", style = MaterialTheme.typography.titleSmall.copy(color = Color.White))
                        Text(
                          text = if (state.edgeOverlayEnabled) "Active over all apps" else "Enable in Accessibility settings",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                      }
                    }
                    Icon(
                      imageVector = if (state.edgeOverlayEnabled) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.OpenInNew,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  }
                }
              }
            }

            // Volume Overlay & Navigation Gestures
            item {
              Text(
                text = "Volume Overlay & Back Gesture",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.80f)),
              )
            }
            item {
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().testTag("settings_hw_buttons_card"),
                shape = LuminaSquircleShape,
                blurRadius = 20.dp,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(LuminaSquircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onToggleEdgeOverlay() }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "System-Wide Volume & Gesture Override",
                        style = MaterialTheme.typography.labelMedium.copy(
                          color = Color.White,
                          fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text =
                          if (state.edgeOverlayEnabled) "Active across all apps"
                          else "Tap to enable Accessibility override",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Icon(
                      imageVector = if (state.edgeOverlayEnabled) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.OpenInNew,
                      contentDescription = "System-Wide Override Status",
                      tint = if (state.edgeOverlayEnabled) LuminaCyan else Color.White,
                      modifier = Modifier.size(18.dp),
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                      Text(
                        text = "Custom Glass Back Gesture",
                        style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                      )
                      Text(
                        text =
                          if (!state.isGestureNavActive) "3-Button navigation active (paused)"
                          else if (state.customBackGestureEnabled) "Active when navigation bar is on"
                          else "Off (using system edge indicator)",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Switch(
                      checked = state.customBackGestureEnabled,
                      onCheckedChange = onToggleCustomBackGesture,
                      modifier = Modifier.testTag("settings_back_gesture_switch"),
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LuminaCyan),
                    )
                  }

                  PopoverDivider()

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = LuminaCyan, modifier = Modifier.size(18.dp))
                    Text(
                      text = "Volume Rocker Edge",
                      style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    HardwareButtonEdge.entries.forEach { edge ->
                      val selected = state.volumeButtonEdge == edge
                      LiquidGlassSurface(
                        modifier =
                          Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_hw_vol_edge_${edge.name}")
                            .clickable { onSelectButtonEdges(edge, state.powerButtonEdge) }
                            .then(
                              if (selected) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
                              else Modifier,
                            ),
                        shape = LuminaSquircleShape,
                        blurRadius = 18.dp,
                        tintColor = if (selected) LuminaBlue else null,
                      ) {
                        Text(
                          text = edge.label,
                          style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                          ),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Volume Position",
                      style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                    )
                    Text(
                      text = "${(state.volumeButtonYFraction * 100f).roundToInt()}%",
                      style = MaterialTheme.typography.labelMedium.tabular().copy(color = LuminaCyan),
                    )
                  }
                  Slider(
                    value = state.volumeButtonYFraction.coerceIn(0.10f, 0.88f),
                    onValueChange = { onButtonPositionsChange(it, state.powerButtonYFraction) },
                    valueRange = 0.10f..0.88f,
                    modifier = Modifier.fillMaxWidth().testTag("settings_hw_volume_y_slider"),
                    colors = SliderDefaults.colors(
                      thumbColor = Color.White,
                      activeTrackColor = LuminaCyan,
                      inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                  )

                  LiquidGlassSurface(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_preview_volume_btn")
                        .clickable(onClick = onPreviewVolumeOverlay),
                    shape = LuminaSquircleShape,
                    blurRadius = 18.dp,
                  ) {
                    Text(
                      text = "Preview Volume Card",
                      style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                      ),
                    )
                  }
                }
              }
            }

            // Experimental Features
            item {
              Text(
                text = "Experimental",
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.80f)),
              )
            }
            item {
              LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().testTag("settings_aos_pieces_card"),
                shape = LuminaSquircleShape,
                blurRadius = 20.dp,
                tintColor = if (state.aosPiecesEnabled) LuminaBlue else null,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAosPieces(!state.aosPiecesEnabled) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      modifier = Modifier.weight(1f).padding(end = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (state.aosPiecesEnabled) LuminaCyan else LuminaOrange,
                      )
                      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                          Text(
                            text = "aOS Pieces",
                            style = MaterialTheme.typography.titleSmall.copy(
                              color = Color.White,
                              fontWeight = FontWeight.SemiBold,
                            ),
                          )
                          Box(
                            modifier =
                              Modifier
                                .clip(RoundedCornerShape(50))
                                .background(LuminaOrange.copy(alpha = 0.22f))
                                .border(0.8.dp, LuminaOrange.copy(alpha = 0.72f), RoundedCornerShape(50))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                          ) {
                            Text(
                              text = "EXPERIMENTAL",
                              style = MaterialTheme.typography.labelSmall.copy(
                                color = LuminaOrange,
                                fontWeight = FontWeight.Bold,
                              ),
                            )
                          }
                        }
                        Text(
                          text =
                            if (state.aosPiecesEnabled) {
                              "Floating blurred liquid glass pieces over buttons in other apps"
                            } else {
                              "Finds buttons outside aOS and places a blurred liquid glass piece on top"
                            },
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.74f)),
                        )
                      }
                    }
                    Switch(
                      checked = state.aosPiecesEnabled,
                      onCheckedChange = onToggleAosPieces,
                      modifier = Modifier.testTag("settings_aos_pieces_switch"),
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LuminaCyan),
                    )
                  }

                  if (state.aosPiecesEnabled && !state.edgeOverlayEnabled) {
                    Row(
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .height(48.dp)
                          .clip(LuminaSquircleShape)
                          .background(LuminaOrange.copy(alpha = 0.16f))
                          .border(1.dp, LuminaOrange.copy(alpha = 0.45f), LuminaSquircleShape)
                          .testTag("settings_aos_pieces_enable_accessibility")
                          .clickable { onToggleEdgeOverlay() }
                          .padding(horizontal = 12.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = "Enable System Shades & Alerts to overlay other apps",
                        style = MaterialTheme.typography.labelSmall.copy(
                          color = Color.White,
                          fontWeight = FontWeight.Medium,
                        ),
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open Accessibility Settings",
                        tint = LuminaOrange,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
