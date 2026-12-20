package com.example.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalLuminaTokens
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Unified corner curvature used across all icons, widgets, dock, folders, tiles, and sheets.
 */
const val LUMINA_CORNER_FRACTION = 0.22f
val LuminaSquircleShape: Shape = SquircleShape(LUMINA_CORNER_FRACTION)

enum class WallpaperPreset(
  val title: String,
  val subtitle: String,
  val isLight: Boolean,
  val gradientColors: List<Color>,
) {
  SPATIAL_GLASS(
    title = "Pink Glass",
    subtitle = "Layered rose & indigo glass",
    isLight = true,
    gradientColors = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFFD4D4D8)),
  ),
  CRYSTAL_OCEAN(
    title = "Crystal Ocean",
    subtitle = "Deep cyan & azure refraction",
    isLight = false,
    gradientColors = listOf(Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFF1E1B4B)),
  ),
  EMERALD_AURORA(
    title = "Emerald Mist",
    subtitle = "Mint & deep teal gradients",
    isLight = false,
    gradientColors = listOf(Color(0xFF047857), Color(0xFF10B981), Color(0xFF0F172A)),
  ),
  SOLAR_PEACH(
    title = "Solar Glow",
    subtitle = "Warm coral & amber glass",
    isLight = true,
    gradientColors = listOf(Color(0xFFFB7185), Color(0xFFF59E0B), Color(0xFFFDE68A)),
  ),
  OBSIDIAN_DUSK(
    title = "Obsidian Dusk",
    subtitle = "Deep graphite & violet rim",
    isLight = false,
    gradientColors = listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF090D16)),
  ),
  CUSTOM_PHOTO(
    title = "My Photo",
    subtitle = "Custom image from gallery",
    isLight = false,
    gradientColors = listOf(Color(0xFF0F172A), Color(0xFF334155)),
  ),
}

@Immutable
data class LuminaBackdropInfo(
  val preset: WallpaperPreset = WallpaperPreset.SPATIAL_GLASS,
  val customWallpaperBitmap: ImageBitmap? = null,
  val isMidnight: Boolean = false,
  val parallaxOffsetPx: Float = 0f,
  val rootSize: IntSize = IntSize.Zero,
)

val LocalLuminaBackdrop = compositionLocalOf { LuminaBackdropInfo() }

private const val LIQUID_GLASS_LENS_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float cornerRadius;
uniform float refractionStrength;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 center = size * 0.5;
    float2 p = fragCoord - center;
    float2 halfSize = max(center, float2(1.0));
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float dist = sdRoundedBox(p, halfSize, r);

    float bandWidth = max(r * 0.78, 22.0);
    float edgeBand = clamp(1.0 - abs(dist) / bandWidth, 0.0, 1.0);
    float lensCurve = edgeBand * edgeBand;

    float2 dir = length(p) > 0.001 ? normalize(p) : float2(0.0);
    float2 maxCoord = max(size - float2(1.0), float2(0.0));

    float2 sampleBase = clamp(fragCoord - dir * (lensCurve * refractionStrength), float2(0.0), maxCoord);
    float2 sampleR = clamp(fragCoord - dir * (lensCurve * refractionStrength * 1.24), float2(0.0), maxCoord);
    float2 sampleB = clamp(fragCoord - dir * (lensCurve * refractionStrength * 0.76), float2(0.0), maxCoord);

    half4 baseCol = composable.eval(sampleBase);
    half4 redCol = composable.eval(sampleR);
    half4 blueCol = composable.eval(sampleB);

    return half4(redCol.r, baseCol.g, blueCol.b, baseCol.a);
}
"""

class SquircleShape(private val cornerFraction: Float = LUMINA_CORNER_FRACTION) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val minSide = min(size.width, size.height).coerceAtLeast(2f)
    val r = (minSide * cornerFraction).coerceAtLeast(1f)
    val smooth = (r * 1.48f).coerceAtMost(minSide * 0.48f)
    val w = size.width.coerceAtLeast(2f)
    val h = size.height.coerceAtLeast(2f)

    val path = Path().apply {
      moveTo(smooth, 0f)
      lineTo(w - smooth, 0f)
      cubicTo(w - smooth * 0.42f, 0f, w, smooth * 0.42f, w, smooth)
      lineTo(w, h - smooth)
      cubicTo(w, h - smooth * 0.42f, w - smooth * 0.42f, h, w - smooth, h)
      lineTo(smooth, h)
      cubicTo(smooth * 0.42f, h, 0f, h - smooth * 0.42f, 0f, h - smooth)
      lineTo(0f, smooth)
      cubicTo(0f, smooth * 0.42f, smooth * 0.42f, 0f, smooth, 0f)
      close()
    }
    return Outline.Generic(path)
  }
}

fun Modifier.opticalRenderBlur(
  blurRadius: Dp,
  sizePx: Size = Size.Zero,
  cornerRadiusPx: Float = 48f,
  refractionStrength: Float = 14f,
): Modifier = composed {
  if (blurRadius <= 0.dp || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
    return@composed this
  }
  val blurPx = with(LocalDensity.current) { blurRadius.toPx().coerceAtLeast(1f) }
  val lensShader = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      RuntimeShader(LIQUID_GLASS_LENS_AGSL)
    } else {
      null
    }
  }

  this.graphicsLayer {
    val blurEffect = AndroidRenderEffect.createBlurEffect(
      blurPx,
      blurPx,
      Shader.TileMode.CLAMP,
    )
    renderEffect =
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          lensShader != null &&
          sizePx.width > 4f &&
          sizePx.height > 4f &&
          refractionStrength > 0f
      ) {
        lensShader.setFloatUniform("size", sizePx.width, sizePx.height)
        lensShader.setFloatUniform("cornerRadius", cornerRadiusPx)
        lensShader.setFloatUniform("refractionStrength", refractionStrength)
        val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(lensShader, "composable")
        AndroidRenderEffect.createChainEffect(lensEffect, blurEffect).asComposeRenderEffect()
      } else {
        blurEffect.asComposeRenderEffect()
      }
  }
}

fun Modifier.compatBlur(radius: Dp): Modifier =
  opticalRenderBlur(blurRadius = radius, refractionStrength = 0f)

@Composable
fun WallpaperArtCanvas(
  preset: WallpaperPreset,
  customBitmap: ImageBitmap?,
  isMidnight: Boolean,
  parallaxOffsetPx: Float = 0f,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    val parallaxModifier =
      Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleX = 1.08f
          scaleY = 1.08f
          translationX = -(parallaxOffsetPx * 0.04f)
        }

    if (preset == WallpaperPreset.CUSTOM_PHOTO && customBitmap != null) {
      Image(
        bitmap = customBitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = parallaxModifier,
      )
    } else if (preset == WallpaperPreset.SPATIAL_GLASS) {
      Image(
        painter = painterResource(id = R.drawable.aos_wallpaper),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = parallaxModifier,
      )
    } else {
      val colors = preset.gradientColors
      Canvas(modifier = parallaxModifier) {
        drawRect(
          brush = Brush.linearGradient(
            colors = colors,
            start = Offset.Zero,
            end = Offset(size.width, size.height),
          ),
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(colors.first().copy(alpha = 0.72f), Color.Transparent),
            center = Offset(size.width * 0.22f, size.height * 0.25f),
            radius = size.width * 0.85f,
          ),
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(colors[1].copy(alpha = 0.68f), Color.Transparent),
            center = Offset(size.width * 0.82f, size.height * 0.74f),
            radius = size.width * 0.90f,
          ),
        )
      }
    }

    if (isMidnight) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color(0x52090C14)),
      )
    }
  }
}

@Composable
fun MeshWallpaperLayer(
  backdrop: LuminaBackdropInfo,
  blurRadius: Dp = 0.dp,
  modifier: Modifier = Modifier,
) {
  WallpaperArtCanvas(
    preset = backdrop.preset,
    customBitmap = backdrop.customWallpaperBitmap,
    isMidnight = backdrop.isMidnight,
    parallaxOffsetPx = backdrop.parallaxOffsetPx,
    modifier = modifier.fillMaxSize().compatBlur(blurRadius),
  )
}

fun Modifier.liquidGlass(
  shape: Shape = LuminaSquircleShape,
  blurRadius: Dp = 28.dp,
  tintColor: Color? = null,
  elevationShadow: Dp = 12.dp,
  borderWidth: Dp = 1.25.dp,
  refractionStrength: Float = 14f,
  interactivePress: Boolean = true,
): Modifier = composed {
  val tokens = LocalLuminaTokens.current
  val density = LocalDensity.current

  var isPressed by remember { mutableStateOf(false) }
  var touchOrigin by remember { mutableStateOf(Offset.Zero) }

  val pressScale by animateFloatAsState(
    targetValue = if (isPressed && interactivePress) 0.96f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioLowBouncy,
      stiffness = Spring.StiffnessMediumLow,
    ),
    label = "liquidGlassPressScale",
  )

  val bloomAlpha by animateFloatAsState(
    targetValue = if (isPressed && interactivePress) 0.28f else 0f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioLowBouncy,
      stiffness = Spring.StiffnessMediumLow,
    ),
    label = "liquidGlassBloom",
  )

  val causticShadowColor =
    tintColor?.copy(alpha = 0.22f) ?: Color.Black.copy(alpha = 0.18f)

  val outerBorderBrush =
    Brush.linearGradient(
      0.0f to tokens.rimTopLeft,
      0.5f to tokens.rimCenter,
      1.0f to tokens.rimBottomRight,
    )

  val luminanceBrush =
    Brush.verticalGradient(
      0.0f to tokens.luminanceTop,
      0.30f to tokens.luminanceMid,
      1.0f to tokens.luminanceBottom,
    )

  this
    .graphicsLayer {
      scaleX = pressScale
      scaleY = pressScale
    }
    .shadow(
      elevation = elevationShadow,
      shape = shape,
      ambientColor = causticShadowColor,
      spotColor = Color.Black.copy(alpha = 0.18f),
    )
    .clip(shape)
    .pointerInput(interactivePress) {
      if (!interactivePress) return@pointerInput
      awaitPointerEventScope {
        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          val change = event.changes.firstOrNull() ?: continue
          if (change.pressed) {
            if (!isPressed) {
              touchOrigin = change.position
              isPressed = true
            }
          } else if (isPressed) {
            isPressed = false
          }
        }
      }
    }
    .drawWithContent {
      drawRect(color = tokens.adaptiveTint)
      if (tintColor != null) {
        drawRect(color = tintColor.copy(alpha = if (tokens.isMidnight) 0.20f else 0.16f))
      }
      drawRect(brush = luminanceBrush)

      drawContent()

      if (bloomAlpha > 0.005f) {
        val bloomRadius = (min(size.width, size.height) * 0.95f).coerceAtLeast(48f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = bloomAlpha), Color.Transparent),
              center = touchOrigin,
              radius = bloomRadius,
            ),
          radius = bloomRadius,
          center = touchOrigin,
        )
      }

      val outerStrokePx = borderWidth.toPx()
      val innerStrokePx = with(density) { 1.dp.toPx() }

      val outline = shape.createOutline(size, layoutDirection, density)
      drawOutline(
        outline = outline,
        brush = outerBorderBrush,
        style = Stroke(width = outerStrokePx),
      )

      val inset = outerStrokePx + innerStrokePx * 0.5f
      val innerSize = Size(
        width = (size.width - inset * 2f).coerceAtLeast(1f),
        height = (size.height - inset * 2f).coerceAtLeast(1f),
      )
      val innerOutline = shape.createOutline(innerSize, layoutDirection, density)
      val innerRect = Rect(inset, inset, size.width - inset, size.height - inset)
      when (innerOutline) {
        is Outline.Rounded -> {
          drawRoundRect(
            color = tokens.innerBevelGlow,
            topLeft = innerRect.topLeft,
            size = innerSize,
            cornerRadius = innerOutline.roundRect.topLeftCornerRadius,
            style = Stroke(width = innerStrokePx),
          )
        }
        else -> {
          val corner = (min(innerSize.width, innerSize.height) * LUMINA_CORNER_FRACTION).coerceAtLeast(2f)
          drawRoundRect(
            color = tokens.innerBevelGlow,
            topLeft = innerRect.topLeft,
            size = innerSize,
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = innerStrokePx),
          )
        }
      }
    }
}

@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  shape: Shape = LuminaSquircleShape,
  blurRadius: Dp = 28.dp,
  tintColor: Color? = null,
  glassAlphaScale: Float = 1f,
  elevationShadow: Dp = 12.dp,
  borderWidth: Dp = 1.25.dp,
  refractionStrength: Float = 14f,
  interactivePress: Boolean = true,
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable BoxScope.() -> Unit,
) {
  val backdrop = LocalLuminaBackdrop.current
  val density = LocalDensity.current
  var boundsInRoot by remember { mutableStateOf(Rect.Zero) }
  var surfaceSizePx by remember { mutableStateOf(Size.Zero) }

  val cornerRadiusPx = remember(surfaceSizePx, shape) {
    val minSide = min(surfaceSizePx.width, surfaceSizePx.height)
    (minSide * 0.24f).coerceAtLeast(24f)
  }

  Box(
    modifier =
      modifier
        .onGloballyPositioned { coords ->
          val b = coords.boundsInRoot()
          if (b.left.isFinite() && b.top.isFinite() && b.right.isFinite() && b.bottom.isFinite()) {
            boundsInRoot = b
          }
          surfaceSizePx = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
        }
        .liquidGlass(
          shape = shape,
          blurRadius = blurRadius,
          tintColor = tintColor?.copy(alpha = (tintColor.alpha * glassAlphaScale).coerceIn(0f, 1f)),
          elevationShadow = elevationShadow,
          borderWidth = borderWidth,
          refractionStrength = refractionStrength,
          interactivePress = interactivePress,
        ),
    contentAlignment = contentAlignment,
  ) {
    if (backdrop.rootSize.width > 0 && backdrop.rootSize.height > 0 && !boundsInRoot.isEmpty) {
      val rootWidthDp = with(density) { backdrop.rootSize.width.toDp() }
      val rootHeightDp = with(density) { backdrop.rootSize.height.toDp() }
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .opticalRenderBlur(
              blurRadius = blurRadius,
              sizePx = surfaceSizePx,
              cornerRadiusPx = cornerRadiusPx,
              refractionStrength = refractionStrength,
            ),
      ) {
        Box(
          modifier =
            Modifier
              .requiredSize(rootWidthDp, rootHeightDp)
              .offset {
                IntOffset(
                  x = if (boundsInRoot.left.isFinite()) -boundsInRoot.left.roundToInt() else 0,
                  y = if (boundsInRoot.top.isFinite()) -boundsInRoot.top.roundToInt() else 0,
                )
              },
        ) {
          WallpaperArtCanvas(
            preset = backdrop.preset,
            customBitmap = backdrop.customWallpaperBitmap,
            isMidnight = backdrop.isMidnight,
            parallaxOffsetPx = backdrop.parallaxOffsetPx,
          )
        }
      }
    }

    content()
  }
}
