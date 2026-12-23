package com.example.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalLuminaTokens
import com.example.ui.theme.LuminaMotion
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Corner language: every surface (icons, widgets, dock, folders, tiles, sheets) uses the same
 * absolute corner as an app icon. Small things (mini icons in folders) scale down proportionally
 * so they never look more rounded than the icon they sit in.
 */
const val LUMINA_CORNER_FRACTION = 0.22f

/** Reference app-icon size the corner radius is derived from. */
private const val APP_ICON_REFERENCE_DP = 62f
private const val SQUIRCLE_SMOOTHING = 1.48f

/** The smoothed corner (dp) of a 62dp app icon. Larger surfaces are capped to this. */
val LUMINA_APP_CORNER_DP: Dp =
  (APP_ICON_REFERENCE_DP * LUMINA_CORNER_FRACTION * SQUIRCLE_SMOOTHING).dp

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
  val glassBlurRadiusDp: Float = 28f,
  val isPlainSurfaceMode: Boolean = false,
  val wallpaperBlurDp: Float = 0f,
  val wallpaperDimAmount: Float = 0f,
  /**
   * Recording of everything that sits *behind* the glass that reads this info (in root
   * coordinates). Glass samples this layer, so it shows what is really behind it. Null when no
   * capture is available (for example in a system overlay window, where the compositor blur
   * behind the window plays that role).
   */
  val layer: GraphicsLayer? = null,
  /**
   * 0..1 multiplier on every glass blur. Tied to gesture / transition progress so blur grows
   * gradually when the user moves slowly. Read in the draw phase only.
   */
  val blurScale: () -> Float = { 1f },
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

class SquircleShape(
  private val cornerFraction: Float = LUMINA_CORNER_FRACTION,
  private val maxCorner: Dp = LUMINA_APP_CORNER_DP,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val minSide = min(size.width, size.height).coerceAtLeast(2f)
    val r = (minSide * cornerFraction).coerceAtLeast(1f)
    val maxPx = with(density) { maxCorner.toPx() }
    val smooth = (r * SQUIRCLE_SMOOTHING).coerceAtMost(minSide * 0.48f).coerceAtMost(maxPx)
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

/**
 * Records this node (including children) into [layer] and then draws the recording. Glass drawn
 * *after* this node (siblings that come later in z-order) can sample [layer] to show what is
 * behind them.
 */
fun Modifier.recordBackdrop(layer: GraphicsLayer): Modifier =
  drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
  }

/**
 * Records this node into [layer] without drawing it to the window canvas, so floating system
 * overlays (volume card, back pill) can blur the background image while leaving the rest of the
 * screen completely transparent to underlying apps.
 */
fun Modifier.recordBackdropHidden(layer: GraphicsLayer): Modifier =
  drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
  }

@Composable
fun WallpaperArtCanvas(
  preset: WallpaperPreset,
  customBitmap: ImageBitmap?,
  isMidnight: Boolean,
  parallaxOffsetPx: Float = 0f,
  dimAmount: Float = 0f,
  modifier: Modifier = Modifier,
  parallaxProvider: () -> Float = { parallaxOffsetPx },
) {
  Box(modifier = modifier.fillMaxSize()) {
    val parallaxModifier =
      Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleX = 1.08f
          scaleY = 1.08f
          translationX = -(parallaxProvider() * 0.04f)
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

    val totalDim =
      ((if (isMidnight) 0.32f else 0f) + dimAmount.coerceIn(0f, 0.70f)).coerceIn(0f, 0.78f)
    if (totalDim > 0.01f) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color(0xFF090C14).copy(alpha = totalDim)),
      )
    }
  }
}

@Composable
fun MeshWallpaperLayer(
  backdrop: LuminaBackdropInfo,
  blurRadius: Dp = 0.dp,
  modifier: Modifier = Modifier,
  parallaxProvider: () -> Float = { backdrop.parallaxOffsetPx },
) {
  val totalBlur = (backdrop.wallpaperBlurDp + blurRadius.value).dp
  WallpaperArtCanvas(
    preset = backdrop.preset,
    customBitmap = backdrop.customWallpaperBitmap,
    isMidnight = backdrop.isMidnight,
    dimAmount = backdrop.wallpaperDimAmount,
    parallaxProvider = parallaxProvider,
    modifier = modifier.fillMaxSize().compatBlur(totalBlur),
  )
}

/** Per-surface cache so we only rebuild RenderEffects when their inputs actually change. */
private class GlassCache {
  var outerBlur = -1f
  var innerBlur = -1f
  var width = -1
  var height = -1
  var corner = -1f
  var refraction = -1f
}

/**
 * Liquid glass.
 *
 *  - Shows what is really behind it: samples [LuminaBackdropInfo.layer] (a live recording of the
 *    scene underneath) instead of re-drawing a wallpaper copy.
 *  - Variable blur: heavy at the rim, light in the middle, so the centre stays legible and
 *    "clear" while the outside melts away.
 *  - No default tint. [tintColor] is only for explicit state colour (e.g. an active toggle).
 *  - Sunlight: a warm specular glint and rim light from the top-left plus a faint bounce
 *    from the bottom-right.
 */
fun Modifier.liquidGlass(
  shape: Shape = LuminaSquircleShape,
  blurRadius: Dp = 28.dp,
  tintColor: Color? = null,
  elevationShadow: Dp = 12.dp,
  borderWidth: Dp = 1.25.dp,
  refractionStrength: Float = 14f,
  interactivePress: Boolean = true,
  showBackdrop: Boolean = true,
  uniformBlur: Boolean = false,
): Modifier = composed {
  val tokens = LocalLuminaTokens.current
  val density = LocalDensity.current
  val backdrop = LocalLuminaBackdrop.current

  var isPressed by remember { mutableStateOf(false) }
  var touchOrigin by remember { mutableStateOf(Offset.Zero) }
  var originInRoot by remember { mutableStateOf(Offset.Zero) }

  val pressScale by animateFloatAsState(
    targetValue = if (isPressed && interactivePress) 0.955f else 1f,
    animationSpec = LuminaMotion.snappyFloat(),
    label = "liquidGlassPressScale",
  )
  val bloomAlpha by animateFloatAsState(
    targetValue = if (isPressed && interactivePress) 0.30f else 0f,
    animationSpec = LuminaMotion.fluidFloat(),
    label = "liquidGlassBloom",
  )

  val heavyLayer = rememberGraphicsLayer()
  val lightLayer = rememberGraphicsLayer()
  val cache = remember { GlassCache() }
  val lensShader = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(LIQUID_GLASS_LENS_AGSL) else null
  }

  val causticShadowColor = tintColor?.copy(alpha = 0.22f) ?: Color.Black.copy(alpha = 0.16f)
  val outerBorderBrush =
    Brush.linearGradient(
      0.0f to tokens.rimTopLeft,
      0.5f to tokens.rimCenter,
      1.0f to tokens.rimBottomRight,
    )
  val blurRatio = (backdrop.glassBlurRadiusDp / 28f).coerceIn(0f, 1.6f)
  val scaledBlurDp = (blurRadius.value * blurRatio).dp
  val baseBlurPx = with(density) { scaledBlurDp.toPx().coerceAtLeast(0.01f) }
  val appCornerPx = with(density) { LUMINA_APP_CORNER_DP.toPx() }
  val isPlain = backdrop.isPlainSurfaceMode

  this
    .onGloballyPositioned { originInRoot = it.positionInRoot() }
    .graphicsLayer {
      scaleX = pressScale
      scaleY = pressScale
    }
    .shadow(
      elevation = elevationShadow,
      shape = shape,
      ambientColor = causticShadowColor,
      spotColor = Color.Black.copy(alpha = 0.16f),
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
      val w = size.width
      val h = size.height
      val source = backdrop.layer

      if (isPlain) {
        val baseSurface =
          if (tokens.isMidnight) Color(0xD9161B26) else Color(0xCC1E293B)
        drawRect(color = baseSurface)
        if (tintColor != null) {
          drawRect(color = tintColor.copy(alpha = 0.34f))
        }
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, density)
        drawOutline(
          outline = outline,
          color = Color.White.copy(alpha = 0.16f),
          style = Stroke(width = 1.dp.toPx()),
        )
        return@drawWithContent
      }

      // ---- 1. What is behind the glass (variable blur) ----
      if (
        showBackdrop &&
          source != null &&
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          w > 2f &&
          h > 2f &&
          baseBlurPx > 0.5f
      ) {
        val blurK = backdrop.blurScale().coerceIn(0f, 1f)
        val outerPx = (baseBlurPx * blurK).coerceAtLeast(0.01f)
        val innerPx = (baseBlurPx * (if (uniformBlur) 0.72f else 0.22f) * blurK).coerceAtLeast(0.01f)
        val isz = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1))
        val corner = min(min(w, h) * 0.24f, appCornerPx)

        // Heavy layer: whole surface, strongest blur + edge refraction (the outside ring).
        heavyLayer.record(size = isz) {
          translate(-originInRoot.x, -originInRoot.y) { drawLayer(source) }
        }
        // Light layer: same pixels, softly blurred in center unless uniformBlur is requested.
        lightLayer.compositingStrategy = CompositingStrategy.Offscreen
        lightLayer.record(size = isz) {
          translate(-originInRoot.x, -originInRoot.y) { drawLayer(source) }
          val m = max(w, 1f)
          scale(scaleX = 1f, scaleY = h / m, pivot = Offset(w / 2f, h / 2f)) {
            drawRect(
              brush =
                Brush.radialGradient(
                  0.00f to Color.Black,
                  0.42f to Color.Black,
                  0.98f to Color.Transparent,
                  center = Offset(w / 2f, h / 2f),
                  radius = m / 2f,
                ),
              topLeft = Offset(0f, h / 2f - m / 2f),
              size = Size(m, m),
              blendMode = BlendMode.DstIn,
            )
          }
        }

        val changed =
          cache.outerBlur != outerPx || cache.innerBlur != innerPx ||
            cache.width != isz.width || cache.height != isz.height ||
            cache.corner != corner || cache.refraction != refractionStrength
        if (changed) {
          cache.outerBlur = outerPx
          cache.innerBlur = innerPx
          cache.width = isz.width
          cache.height = isz.height
          cache.corner = corner
          cache.refraction = refractionStrength

          val outerBlur = AndroidRenderEffect.createBlurEffect(outerPx, outerPx, Shader.TileMode.CLAMP)
          heavyLayer.renderEffect =
            if (
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                lensShader != null &&
                refractionStrength > 0f
            ) {
              lensShader.setFloatUniform("size", isz.width.toFloat(), isz.height.toFloat())
              lensShader.setFloatUniform("cornerRadius", corner)
              lensShader.setFloatUniform("refractionStrength", refractionStrength * blurK.coerceAtLeast(0.35f))
              AndroidRenderEffect
                .createChainEffect(
                  AndroidRenderEffect.createRuntimeShaderEffect(lensShader, "composable"),
                  outerBlur,
                ).asComposeRenderEffect()
            } else {
              outerBlur.asComposeRenderEffect()
            }
          lightLayer.renderEffect =
            AndroidRenderEffect
              .createBlurEffect(innerPx, innerPx, Shader.TileMode.CLAMP)
              .asComposeRenderEffect()
        }

        drawLayer(heavyLayer)
        drawLayer(lightLayer)
      } else if (baseBlurPx > 0.5f) {
        val frostBase =
          if (tokens.isMidnight) Color(0x9C111827) else Color(0x88182232)
        drawRect(color = frostBase)
      }

      // ---- 2. Explicit state colour only (no default tint) ----
      if (tintColor != null) {
        drawRect(color = tintColor.copy(alpha = if (tokens.isMidnight) 0.20f else 0.16f))
      }

      // ---- 3. Sunlight sheen across the surface ----
      drawRect(
        brush =
          Brush.linearGradient(
            0.00f to Color.White.copy(alpha = 0.20f),
            0.30f to Color.White.copy(alpha = 0.05f),
            1.00f to Color.Transparent,
            start = Offset.Zero,
            end = Offset(w * 0.85f, h * 0.95f),
          ),
      )
      // Specular glint where the sun catches the top-left shoulder.
      val glintR = (min(w, h) * 0.62f).coerceAtLeast(16f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
            center = Offset(w * 0.16f, h * 0.10f),
            radius = glintR,
          ),
        radius = glintR,
        center = Offset(w * 0.16f, h * 0.10f),
      )
      // Soft light bouncing back up at the bottom-right.
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
            center = Offset(w * 0.92f, h * 0.98f),
            radius = glintR * 0.9f,
          ),
        radius = glintR * 0.9f,
        center = Offset(w * 0.92f, h * 0.98f),
      )

      drawContent()

      if (bloomAlpha > 0.005f) {
        val bloomRadius = (min(w, h) * 0.95f).coerceAtLeast(48f)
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

      // ---- 4. Rim light ----
      val outerStrokePx = borderWidth.toPx()
      val innerStrokePx = 1.dp.toPx()

      val outline = shape.createOutline(size, layoutDirection, density)
      drawOutline(
        outline = outline,
        brush = outerBorderBrush,
        style = Stroke(width = outerStrokePx),
      )

      val inset = outerStrokePx + innerStrokePx * 0.5f
      val innerSize = Size(
        width = (w - inset * 2f).coerceAtLeast(1f),
        height = (h - inset * 2f).coerceAtLeast(1f),
      )
      val innerRect = Rect(inset, inset, w - inset, h - inset)
      val innerOutline = shape.createOutline(innerSize, layoutDirection, density)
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
          val corner = min(min(innerSize.width, innerSize.height) * LUMINA_CORNER_FRACTION, appCornerPx)
            .coerceAtLeast(2f)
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
  showBackdrop: Boolean = true,
  uniformBlur: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier =
      modifier.liquidGlass(
        shape = shape,
        blurRadius = blurRadius,
        tintColor = tintColor?.copy(alpha = (tintColor.alpha * glassAlphaScale).coerceIn(0f, 1f)),
        elevationShadow = elevationShadow,
        borderWidth = borderWidth,
        refractionStrength = refractionStrength,
        interactivePress = interactivePress,
        showBackdrop = showBackdrop,
        uniformBlur = uniformBlur,
      ),
    contentAlignment = contentAlignment,
    content = content,
  )
}
