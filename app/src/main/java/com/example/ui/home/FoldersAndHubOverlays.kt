package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import com.example.ui.theme.LuminaMotion
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppCategory
import com.example.model.FolderData
import com.example.model.HomeGridItem
import com.example.model.InstalledApp
import com.example.model.WidgetProviderPreview
import com.example.model.WidgetType
import com.example.state.LuminaUiState
import com.example.ui.glass.LiquidGlassSurface
import com.example.ui.glass.LuminaSquircleShape
import com.example.ui.glass.WallpaperArtCanvas
import com.example.ui.glass.WallpaperPreset
import com.example.ui.glass.compatBlur
import com.example.ui.icons.LuminaSquircleIcon
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.LuminaEmerald

@Composable
fun AppHubPage(
  state: LuminaUiState,
  onLaunchApp: (InstalledApp) -> Unit,
  onOpenCategory: (AppCategory) -> Unit,
  onOpenSpotlight: () -> Unit,
  onRecordIconBounds: (String, Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val groupedApps =
    remember(state.installedApps) {
      AppCategory.entries
        .map { category -> category to state.installedApps.filter { it.category == category } }
        .filter { it.second.isNotEmpty() }
    }

  Column(
    modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    LiquidGlassSurface(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("hub_search_bar")
          .clickable(onClick = onOpenSpotlight),
      shape = RoundedCornerShape(50),
      blurRadius = 24.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = "Search App Library",
          tint = Color.White.copy(alpha = 0.85f),
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Search installed apps...",
          style = MaterialTheme.typography.bodyLarge.copy(
            color = Color.White.copy(alpha = 0.72f),
          ),
        )
      }
    }

    if (groupedApps.isEmpty()) {
      LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = LuminaSquircleShape,
        blurRadius = 24.dp,
      ) {
        Text(
          text = "Loading installed applications...",
          style = MaterialTheme.typography.bodyLarge.copy(color = Color.White.copy(alpha = 0.82f)),
          modifier = Modifier.padding(24.dp),
        )
      }
    } else {
      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        items(groupedApps, key = { it.first.name }) { (category, apps) ->
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            LiquidGlassSurface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(166.dp)
                  .testTag("hub_category_${category.name}")
                  .clickable { onOpenCategory(category) },
              shape = LuminaSquircleShape,
              blurRadius = 24.dp,
            ) {
              Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  apps.getOrNull(0)?.let { app ->
                    HubTileAppIcon(app = app, onLaunch = onLaunchApp, onRecordBounds = onRecordIconBounds)
                  } ?: Spacer(modifier = Modifier.size(62.dp))
                  apps.getOrNull(1)?.let { app ->
                    HubTileAppIcon(app = app, onLaunch = onLaunchApp, onRecordBounds = onRecordIconBounds)
                  } ?: Spacer(modifier = Modifier.size(62.dp))
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  apps.getOrNull(2)?.let { app ->
                    HubTileAppIcon(app = app, onLaunch = onLaunchApp, onRecordBounds = onRecordIconBounds)
                  } ?: Spacer(modifier = Modifier.size(62.dp))

                  if (apps.size > 3) {
                    val clusterApps = apps.drop(3).take(4)
                    LiquidGlassSurface(
                      modifier =
                        Modifier
                          .size(62.dp)
                          .testTag("hub_expand_${category.name}")
                          .clickable { onOpenCategory(category) },
                      shape = LuminaSquircleShape,
                      blurRadius = 16.dp,
                      glassAlphaScale = 0.72f,
                    ) {
                      Column(
                        modifier = Modifier.fillMaxSize().padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          clusterApps.take(2).forEach { mini ->
                            LuminaSquircleIcon(app = mini, size = 21.dp)
                          }
                        }
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          clusterApps.drop(2).take(2).forEach { mini ->
                            LuminaSquircleIcon(app = mini, size = 21.dp)
                          }
                        }
                      }
                    }
                  } else {
                    Spacer(modifier = Modifier.size(62.dp))
                  }
                }
              }
            }
            Text(
              text = category.title,
              style = MaterialTheme.typography.labelMedium.copy(
                color = Color.White.copy(alpha = 0.94f),
                fontWeight = FontWeight.Medium,
              ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HubTileAppIcon(
  app: InstalledApp,
  onLaunch: (InstalledApp) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val key = "hub_${app.id}"
  LuminaSquircleIcon(
    app = app,
    size = 62.dp,
    modifier =
      Modifier
        .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
        .testTag("hub_app_${app.packageName}")
        .clickable { onLaunch(app) },
  )
}

@Composable
fun FolderExpandedOverlay(
  folder: FolderData?,
  onDismiss: () -> Unit,
  onRename: (String, String) -> Unit,
  onLaunchApp: (InstalledApp) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val springSpec = LuminaMotion.snappyFloat()
  AnimatedVisibility(
    visible = folder != null,
    enter = fadeIn(springSpec) + scaleIn(initialScale = 0.78f, animationSpec = springSpec),
    exit = fadeOut() + scaleOut(targetScale = 0.84f),
  ) {
    if (folder == null) return@AnimatedVisibility
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.34f))
          .clickable(
            interactionSource = rememberMutableInteraction(),
            indication = null,
            onClick = onDismiss,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier =
          Modifier
            .padding(horizontal = 28.dp)
            .clickable(
              interactionSource = rememberMutableInteraction(),
              indication = null,
              onClick = {},
            ),
      ) {
        BasicTextField(
          value = folder.title,
          onValueChange = { onRename(folder.id, it) },
          singleLine = true,
          cursorBrush = SolidColor(LuminaCyan),
          textStyle =
            TextStyle(
              color = Color.White,
              fontSize = 26.sp,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
            ),
          modifier = Modifier.fillMaxWidth().testTag("folder_title_input"),
        )

        LiquidGlassSurface(
          modifier = Modifier.fillMaxWidth().height(318.dp),
          shape = LuminaSquircleShape,
          blurRadius = 28.dp,
        ) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            items(folder.apps, key = { it.id }) { app ->
              val key = "folder_app_${app.id}"
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                  Modifier
                    .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
                    .clickable { onLaunchApp(app) },
              ) {
                LuminaSquircleIcon(app = app, size = 60.dp)
                Text(
                  text = app.title,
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

@Composable
fun HubCategoryExpandedOverlay(
  category: AppCategory?,
  installedApps: List<InstalledApp>,
  savedOrder: List<String>,
  onMoveApp: (AppCategory, List<String>, Int, Int) -> Unit,
  onPersistOrder: (AppCategory) -> Unit,
  onDismiss: () -> Unit,
  onLaunchApp: (InstalledApp) -> Unit,
  onRecordBounds: (String, Rect) -> Unit,
) {
  val springSpec = LuminaMotion.snappyFloat()
  AnimatedVisibility(
    visible = category != null,
    enter = fadeIn(springSpec) + scaleIn(initialScale = 0.80f, animationSpec = springSpec),
    exit = fadeOut() + scaleOut(targetScale = 0.84f),
  ) {
    if (category == null) return@AnimatedVisibility
    val apps = remember(category, installedApps, savedOrder) {
      val inCategory = installedApps.filter { it.category == category }
      if (savedOrder.isEmpty()) {
        inCategory
      } else {
        val rank = savedOrder.withIndex().associate { it.value to it.index }
        inCategory.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
      }
    }
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.34f))
          .clickable(
            interactionSource = rememberMutableInteraction(),
            indication = null,
            onClick = onDismiss,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
          Modifier
            .padding(horizontal = 28.dp)
            .clickable(
              interactionSource = rememberMutableInteraction(),
              indication = null,
              onClick = {},
            ),
      ) {
        Text(
          text = category.title,
          style = MaterialTheme.typography.headlineMedium.copy(color = Color.White),
        )
        LiquidGlassSurface(
          modifier = Modifier.fillMaxWidth().height(320.dp),
          shape = LuminaSquircleShape,
          blurRadius = 28.dp,
        ) {
          val ids = apps.map { it.id }
          // Long-press an app and drag to reorder; the others slide aside as you go.
          ReorderableGrid(
            items = apps,
            key = { it.id },
            columns = 3,
            dragEnabled = true,
            userScrollEnabled = true,
            onMove = { from, to -> onMoveApp(category, ids, from, to) },
            onDragEnd = { onPersistOrder(category) },
            horizontalSpacing = 16.dp,
            verticalSpacing = 20.dp,
            modifier = Modifier.fillMaxSize().padding(22.dp),
          ) { app, _ ->
            val key = "cat_app_${app.id}"
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .onGloballyPositioned { onRecordBounds(key, it.boundsInRoot()) }
                  .clickable { onLaunchApp(app) },
            ) {
              LuminaSquircleIcon(app = app, size = 60.dp)
              Text(
                text = app.title,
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

@Composable
fun EditModeWidgetWallpaperSheet(
  visible: Boolean,
  state: LuminaUiState,
  onDismiss: () -> Unit,
  onToggleWidget: (WidgetType) -> Unit,
  onSelectAndroidWidget: (WidgetProviderPreview) -> Unit,
  onSelectWallpaper: (WallpaperPreset) -> Unit,
  onPickCustomPhoto: () -> Unit,
  onToggleTheme: () -> Unit,
  onToggleEdgeOverlay: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onRestoreApp: (InstalledApp) -> Unit,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(LuminaMotion.fluidFloat()) + scaleIn(initialScale = 0.94f, animationSpec = LuminaMotion.fluidFloat()),
    exit = fadeOut() + scaleOut(targetScale = 0.94f),
  ) {
    val homeAppIds =
      remember(state.page0Items, state.page1Items, state.dockApps) {
        (state.page0Items + state.page1Items)
          .filterIsInstance<HomeGridItem.AppItem>()
          .map { it.app.id }
          .toSet() + state.dockApps.map { it.id }.toSet()
      }
    val hiddenApps = remember(state.installedApps, homeAppIds) {
      state.installedApps.filterNot { homeAppIds.contains(it.id) }
    }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.44f))
          .clickable(
            interactionSource = rememberMutableInteraction(),
            indication = null,
            onClick = onDismiss,
          )
          .padding(horizontal = 18.dp, vertical = 48.dp),
      contentAlignment = Alignment.Center,
    ) {
      LiquidGlassSurface(
        modifier =
          Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.84f)
            .testTag("customize_home_sheet")
            .clickable(
              interactionSource = rememberMutableInteraction(),
              indication = null,
              onClick = {},
            ),
        shape = LuminaSquircleShape,
        blurRadius = 28.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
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
              Icon(Icons.Rounded.Widgets, contentDescription = null, tint = LuminaCyan)
              Text(
                text = "Customize Home",
                style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
          }

          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Built-in Liquid Glass Widgets with Live Previews
            item {
              Text(
                text = "aOS Glass Widgets",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.9f)),
              )
            }

            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                WidgetType.entries.forEach { widget ->
                  val enabled = state.visibleWidgets.contains(widget)
                  BuiltInWidgetPreviewCard(
                    widget = widget,
                    enabled = enabled,
                    state = state,
                    onClick = { onToggleWidget(widget) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }

            // Real Android Device Widgets with Real Previews
            item {
              Text(
                text = "Android Widgets",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.9f)),
              )
            }

            if (state.widgetPreviews.isEmpty()) {
              item {
                LiquidGlassSurface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = LuminaSquircleShape,
                  blurRadius = 18.dp,
                ) {
                  Text(
                    text = if (state.widgetsLoading) "Loading device widget previews..." else "No Android widgets found on device",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.75f)),
                    modifier = Modifier.padding(16.dp),
                  )
                }
              }
            } else {
              item {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  items(state.widgetPreviews, key = { it.id }) { preview ->
                    AndroidWidgetPreviewTile(
                      preview = preview,
                      onClick = { onSelectAndroidWidget(preview) },
                    )
                  }
                }
              }
            }

            // Wallpaper & Background Picker
            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Wallpaper & Glass",
                  style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.9f)),
                )
                LiquidGlassSurface(
                  modifier = Modifier.clickable(onClick = onToggleTheme),
                  shape = RoundedCornerShape(50),
                  blurRadius = 16.dp,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = if (state.isMidnightMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                      contentDescription = "Theme",
                      tint = Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = if (state.isMidnightMode) "Midnight" else "Daylight",
                      style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                    )
                  }
                }
              }
            }

            item {
              val presets = remember {
                WallpaperPreset.entries.filter { it != WallpaperPreset.CUSTOM_PHOTO }
              }
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                item(key = "pick_photo") {
                  val selected = state.wallpaperPreset == WallpaperPreset.CUSTOM_PHOTO
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(88.dp).clickable(onClick = onPickCustomPhoto),
                  ) {
                    LiquidGlassSurface(
                      modifier =
                        Modifier
                          .width(88.dp)
                          .height(124.dp)
                          .then(
                            if (selected) Modifier.border(2.dp, LuminaCyan, LuminaSquircleShape)
                            else Modifier,
                          ),
                      shape = LuminaSquircleShape,
                      blurRadius = 16.dp,
                    ) {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(8.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.PhotoLibrary,
                          contentDescription = "Choose Photo",
                          tint = Color.White,
                          modifier = Modifier.size(28.dp),
                        )
                        Text(
                          text = "Photo",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                        )
                      }
                    }
                    Text(
                      text = "My Photo",
                      style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                      maxLines = 1,
                    )
                  }
                }

                items(presets, key = { it.name }) { preset ->
                  val selected = state.wallpaperPreset == preset
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(88.dp).clickable { onSelectWallpaper(preset) },
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .width(88.dp)
                          .height(124.dp)
                          .clip(LuminaSquircleShape)
                          .then(
                            if (selected) Modifier.border(2.5.dp, LuminaCyan, LuminaSquircleShape)
                            else Modifier.border(1.dp, Color.White.copy(alpha = 0.3f), LuminaSquircleShape),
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

            // System Launcher & Global Top-Edge Shade
            item {
              Text(
                text = "Launcher & System Bar",
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.9f)),
              )
            }

            item {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassSurface(
                  modifier = Modifier.fillMaxWidth().clickable(onClick = onRequestDefaultHome),
                  shape = LuminaSquircleShape,
                  blurRadius = 18.dp,
                  tintColor = if (state.isDefaultHomeApp) LuminaEmerald else null,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White)
                      Column {
                        Text(
                          text = "Default Home Launcher",
                          style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                        )
                        Text(
                          text = if (state.isDefaultHomeApp) "aOS is active as Home app" else "Tap to set aOS as your Home app",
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
                  modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleEdgeOverlay),
                  shape = LuminaSquircleShape,
                  blurRadius = 18.dp,
                  tintColor = if (state.edgeOverlayEnabled) LuminaBlue else null,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color.White)
                      Column {
                        Text(
                          text = "System Control Center",
                          style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                        )
                        Text(
                          text =
                            if (state.edgeOverlayEnabled) "On: pull down top-right over any app"
                            else "Enable in Accessibility settings",
                          style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                      }
                    }
                    Icon(
                      imageVector = if (state.edgeOverlayEnabled) Icons.Rounded.Check else Icons.Rounded.Add,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  }
                }
              }
            }

            if (hiddenApps.isNotEmpty()) {
              item {
                Text(
                  text = "Add Apps to Home",
                  style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.9f)),
                )
              }
              items(hiddenApps, key = { it.id }) { app ->
                LiquidGlassSurface(
                  modifier = Modifier.fillMaxWidth().clickable { onRestoreApp(app) },
                  shape = LuminaSquircleShape,
                  blurRadius = 18.dp,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      LuminaSquircleIcon(app = app, size = 34.dp)
                      Text(
                        text = app.title,
                        style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Icon(Icons.Rounded.Add, contentDescription = "Add to home", tint = Color.White)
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

@Composable
private fun BuiltInWidgetPreviewCard(
  widget: WidgetType,
  enabled: Boolean,
  state: LuminaUiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(
    modifier =
      modifier
        .height(104.dp)
        .clickable(onClick = onClick)
        .then(
          if (enabled) Modifier.border(1.5.dp, LuminaCyan, LuminaSquircleShape)
          else Modifier,
        ),
    shape = LuminaSquircleShape,
    blurRadius = 20.dp,
    tintColor = if (widget == WidgetType.WEATHER) LuminaBlue else null,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = widget.title,
          style = MaterialTheme.typography.labelLarge.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
        )
        Icon(
          imageVector = if (enabled) Icons.Rounded.Check else Icons.Rounded.Add,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
      if (widget == WidgetType.WEATHER) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
          Text(
            text = state.weather.tempF?.let { "${it}° ${state.weather.cityName}" } ?: state.weather.cityName,
            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      } else {
        Column {
          Text(
            text = state.currentDateLabel,
            style = MaterialTheme.typography.labelSmall.copy(color = LuminaCoral, fontWeight = FontWeight.Bold),
          )
          Text(
            text = state.currentDayNumber,
            style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
          )
        }
      }
    }
  }
}

@Composable
private fun AndroidWidgetPreviewTile(
  preview: WidgetProviderPreview,
  onClick: () -> Unit,
) {
  LiquidGlassSurface(
    modifier =
      Modifier
        .width(146.dp)
        .height(148.dp)
        .clickable(onClick = onClick),
    shape = LuminaSquircleShape,
    blurRadius = 20.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(LuminaSquircleShape)
            .background(Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        val img = preview.previewBitmap ?: preview.iconBitmap
        if (img != null) {
          Image(
            bitmap = img,
            contentDescription = preview.label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(8.dp),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Widgets,
            contentDescription = preview.label,
            tint = Color.White,
            modifier = Modifier.size(34.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = preview.label,
        style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Medium),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${preview.appName}  ${preview.spanCols}x${preview.spanRows}",
        style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.68f)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun AppContextMenuOverlay(
  app: InstalledApp?,
  originRect: Rect,
  rootWidthPx: Float,
  rootHeightPx: Float,
  canRemove: Boolean,
  onDismiss: () -> Unit,
  onOpenApp: (InstalledApp) -> Unit,
  onEnterEditMode: () -> Unit,
  onRemoveApp: () -> Unit,
) {
  val morphProgress by animateFloatAsState(
    targetValue = if (app != null) 1f else 0f,
    animationSpec = LuminaMotion.fluid(),
    label = "contextMenuMorph",
  )

  val morphBlur by animateDpAsState(
    targetValue = if (app != null) 0.dp else 14.dp,
    animationSpec = LuminaMotion.fluid(),
    label = "contextMenuBlur",
  )

  if (morphProgress <= 0.01f || app == null) return

  val pivotX =
    if (!originRect.isEmpty && rootWidthPx > 0f) (originRect.center.x / rootWidthPx).coerceIn(0.15f, 0.85f)
    else 0.5f
  val pivotY =
    if (!originRect.isEmpty && rootHeightPx > 0f) (originRect.center.y / rootHeightPx).coerceIn(0.15f, 0.85f)
    else 0.5f
  val scale = (0.42f + 0.58f * morphProgress).coerceAtLeast(0.05f)

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.24f * morphProgress.coerceIn(0f, 1f)))
        .clickable(
          interactionSource = rememberMutableInteraction(),
          indication = null,
          onClick = onDismiss,
        )
        .padding(horizontal = 32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier
          .width(268.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = morphProgress.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(pivotX, pivotY)
          }
          .compatBlur(morphBlur)
          .clickable(
            interactionSource = rememberMutableInteraction(),
            indication = null,
            onClick = {},
          ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LuminaSquircleIcon(app = app, size = 62.dp)
        Column {
          Text(
            text = app.title,
            style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = app.category.title,
            style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.78f)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth().testTag("app_context_menu"),
        shape = LuminaSquircleShape,
        blurRadius = 30.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          ContextMenuActionRow(
            label = "Open ${app.title}",
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            tint = Color.White,
            onClick = { onOpenApp(app) },
          )
          Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
          ContextMenuActionRow(
            label = "Edit Home Screen",
            icon = Icons.Rounded.Edit,
            tint = Color.White,
            onClick = onEnterEditMode,
          )
          if (canRemove) {
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
            ContextMenuActionRow(
              label = "Remove App",
              icon = Icons.Rounded.DeleteOutline,
              tint = Color(0xFFFF6961),
              onClick = onRemoveApp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ContextMenuActionRow(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: Color,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleMedium.copy(color = tint, fontWeight = FontWeight.Medium),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun jiggleAngle(isEditMode: Boolean, seed: Int): Float {
  if (!isEditMode) return 0f
  val transition = rememberInfiniteTransition(label = "jiggle")
  val angle by transition.animateFloat(
    initialValue = -1.8f,
    targetValue = 1.8f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 150 + (seed % 4) * 20, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "jiggleRot",
  )
  return if (seed % 2 == 0) angle else -angle
}

@Composable
private fun rememberMutableInteraction() = remember { MutableInteractionSource() }
