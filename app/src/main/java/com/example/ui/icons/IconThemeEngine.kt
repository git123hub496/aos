package com.example.ui.icons

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.IconStyleMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure deterministic pixel-math engine for transforming app icons between Light (Default),
 * Dark, and Liquid Glass styles with optional color tinting.
 */
object IconThemeEngine {

  fun transformIcon(
    source: ImageBitmap?,
    mode: IconStyleMode,
    tintColor: Color?,
  ): ImageBitmap? {
    if (source == null) return null
    if (mode == IconStyleMode.DEFAULT && tintColor == null) return source

    val srcBmp = source.asAndroidBitmap()
    val w = srcBmp.width
    val h = srcBmp.height
    if (w <= 0 || h <= 0) return source

    val pixels = IntArray(w * h)
    srcBmp.getPixels(pixels, 0, w, 0, 0, w, h)

    val out =
      when (mode) {
        IconStyleMode.DEFAULT -> applyTintOnly(pixels, tintColor)
        IconStyleMode.DARK -> applyDarkThemeMath(pixels, w, h, tintColor)
        IconStyleMode.GLASS -> applyGlassThemeMath(pixels, w, h, tintColor)
      }

    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
  }

  private fun applyTintOnly(pixels: IntArray, tintColor: Color?): IntArray {
    if (tintColor == null) return pixels
    val tintHsl = FloatArray(3)
    rgbToHsl(tintColor.toArgb(), tintHsl)
    val hsl = FloatArray(3)
    val out = IntArray(pixels.size)
    for (i in pixels.indices) {
      val px = pixels[i]
      val a = AndroidColor.alpha(px)
      if (a == 0) {
        out[i] = 0
        continue
      }
      rgbToHsl(px, hsl)
      if (hsl[1] > 0.14f) {
        hsl[0] = lerpHue(hsl[0], tintHsl[0], 0.55f)
        hsl[1] = (hsl[1] * 0.65f + tintHsl[1] * 0.35f).coerceIn(0f, 1f)
      }
      out[i] = hslToRgb(hsl, a)
    }
    return out
  }

  private fun applyDarkThemeMath(
    pixels: IntArray,
    w: Int,
    h: Int,
    tintColor: Color?,
  ): IntArray {
    val perimeter = sampleEdgeColor(pixels, w, h)
    val pHsl = FloatArray(3)
    rgbToHsl(perimeter, pHsl)
    val perimeterIsLightNeutral = pHsl[2] > 0.62f && pHsl[1] < 0.28f

    val tintHsl = FloatArray(3)
    val hasTint = tintColor != null
    if (tintColor != null) rgbToHsl(tintColor.toArgb(), tintHsl)

    val out = IntArray(pixels.size)
    val hsl = FloatArray(3)

    if (perimeterIsLightNeutral) {
      // Flood-fill edge-connected bright background so interior white glyphs stay bright.
      val bgMask = findEdgeConnectedMask(pixels, w, h, perimeter, maxColorDist = 52)
      for (i in pixels.indices) {
        val px = pixels[i]
        val a = AndroidColor.alpha(px)
        if (a == 0) {
          out[i] = 0
          continue
        }
        val y = i / w
        val yNorm = y.toFloat() / max(1, h - 1).toFloat()
        if (bgMask[i]) {
          val baseL = 0.115f - yNorm * 0.035f
          if (hasTint) {
            hsl[0] = tintHsl[0]
            hsl[1] = (tintHsl[1] * 0.28f).coerceIn(0f, 0.35f)
            hsl[2] = baseL
          } else {
            hsl[0] = 222f
            hsl[1] = 0.22f
            hsl[2] = baseL
          }
          out[i] = hslToRgb(hsl, a)
        } else {
          rgbToHsl(px, hsl)
          when {
            // Very dark foreground symbols on what used to be a white card -> glow bright off-white
            hsl[1] < 0.22f && hsl[2] < 0.28f -> {
              hsl[0] = if (hasTint) tintHsl[0] else hsl[0]
              hsl[1] = if (hasTint) tintHsl[1] * 0.40f else 0.08f
              hsl[2] = (1f - hsl[2] * 0.85f).coerceIn(0.76f, 0.96f)
            }
            // Mid/light neutral accents -> keep crisp contrast
            hsl[1] < 0.18f -> {
              if (hasTint) {
                hsl[0] = tintHsl[0]
                hsl[1] = tintHsl[1] * 0.45f
              }
              hsl[2] = hsl[2].coerceIn(0.55f, 0.94f)
            }
            // Saturated icon artwork -> keep vibrant on the dark card
            else -> {
              if (hasTint) {
                hsl[0] = lerpHue(hsl[0], tintHsl[0], 0.65f)
              }
              hsl[1] = (hsl[1] * 1.12f).coerceIn(0.24f, 1f)
              hsl[2] = (hsl[2] * 0.96f).coerceIn(0.36f, 0.78f)
            }
          }
          out[i] = hslToRgb(hsl, a)
        }
      }
    } else {
      // Icon already has a colored/dark background (e.g. Phone green, Messages, App Store).
      // Deepen the background luminance while preserving bright foreground symbols.
      val bgMask = findEdgeConnectedMask(pixels, w, h, perimeter, maxColorDist = 48)
      for (i in pixels.indices) {
        val px = pixels[i]
        val a = AndroidColor.alpha(px)
        if (a == 0) {
          out[i] = 0
          continue
        }
        rgbToHsl(px, hsl)
        if (bgMask[i]) {
          if (hasTint) {
            hsl[0] = lerpHue(hsl[0], tintHsl[0], 0.65f)
            hsl[1] = max(hsl[1], tintHsl[1] * 0.55f).coerceIn(0f, 0.85f)
          }
          hsl[2] = (hsl[2] * 0.34f).coerceIn(0.08f, 0.24f)
        } else {
          if (hasTint && hsl[1] > 0.16f) {
            hsl[0] = lerpHue(hsl[0], tintHsl[0], 0.60f)
          }
          // Bright glyphs stay luminous; dark inner details lift slightly
          if (hsl[2] < 0.20f && hsl[1] < 0.18f) {
            hsl[2] = 0.86f
          } else {
            hsl[2] = hsl[2].coerceIn(0.45f, 0.96f)
          }
        }
        out[i] = hslToRgb(hsl, a)
      }
    }
    return out
  }

  private fun applyGlassThemeMath(
    pixels: IntArray,
    w: Int,
    h: Int,
    tintColor: Color?,
  ): IntArray {
    val perimeter = sampleEdgeColor(pixels, w, h)
    val bgMask = findEdgeConnectedMask(pixels, w, h, perimeter, maxColorDist = 44)
    val pR = AndroidColor.red(perimeter)
    val pG = AndroidColor.green(perimeter)
    val pB = AndroidColor.blue(perimeter)

    val tint = tintColor ?: Color(0xFFF8FAFC)
    val tR = (tint.red * 255f).roundToInt().coerceIn(0, 255)
    val tG = (tint.green * 255f).roundToInt().coerceIn(0, 255)
    val tB = (tint.blue * 255f).roundToInt().coerceIn(0, 255)

    val out = IntArray(pixels.size)
    for (i in pixels.indices) {
      val px = pixels[i]
      val a = AndroidColor.alpha(px)
      if (a == 0 || bgMask[i]) {
        // Transparent background lets the Liquid Glass refraction backdrop show right through.
        out[i] = 0
        continue
      }
      val r = AndroidColor.red(px)
      val g = AndroidColor.green(px)
      val b = AndroidColor.blue(px)
      val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
      val dist = (abs(r - pR) + abs(g - pG) + abs(b - pB)) / 765f
      val contrastBoost = (dist * 1.65f + 0.48f).coerceIn(0.50f, 1.0f)

      // Frosted translucent crystalline glyph shaded by original luminance + optional tint
      val shade = (0.70f + lum * 0.30f).coerceIn(0.65f, 1.0f)
      val outR = (tR * shade).roundToInt().coerceIn(0, 255)
      val outG = (tG * shade).roundToInt().coerceIn(0, 255)
      val outB = (tB * shade).roundToInt().coerceIn(0, 255)
      val outA = ((a / 255f) * contrastBoost * 238f).roundToInt().coerceIn(95, 244)
      out[i] = AndroidColor.argb(outA, outR, outG, outB)
    }
    return out
  }

  private fun sampleEdgeColor(pixels: IntArray, w: Int, h: Int): Int {
    val coords =
      listOf(
        2 to 2,
        w - 3 to 2,
        2 to h - 3,
        w - 3 to h - 3,
        w / 2 to 2,
        w / 2 to h - 3,
        2 to h / 2,
        w - 3 to h / 2,
      )
    var r = 0
    var g = 0
    var b = 0
    var count = 0
    for ((cx, cy) in coords) {
      val x = cx.coerceIn(0, w - 1)
      val y = cy.coerceIn(0, h - 1)
      val px = pixels[y * w + x]
      if (AndroidColor.alpha(px) > 128) {
        r += AndroidColor.red(px)
        g += AndroidColor.green(px)
        b += AndroidColor.blue(px)
        count++
      }
    }
    if (count == 0) return AndroidColor.WHITE
    return AndroidColor.rgb(r / count, g / count, b / count)
  }

  private fun findEdgeConnectedMask(
    pixels: IntArray,
    w: Int,
    h: Int,
    refColor: Int,
    maxColorDist: Int,
  ): BooleanArray {
    val mask = BooleanArray(pixels.size)
    val queue = IntArray(pixels.size)
    var head = 0
    var tail = 0

    val refR = AndroidColor.red(refColor)
    val refG = AndroidColor.green(refColor)
    val refB = AndroidColor.blue(refColor)

    fun matches(idx: Int): Boolean {
      val px = pixels[idx]
      if (AndroidColor.alpha(px) < 120) return true
      val dr = abs(AndroidColor.red(px) - refR)
      val dg = abs(AndroidColor.green(px) - refG)
      val db = abs(AndroidColor.blue(px) - refB)
      return (dr + dg + db) <= maxColorDist * 3
    }

    fun trySeed(idx: Int) {
      if (!mask[idx] && matches(idx)) {
        mask[idx] = true
        queue[tail++] = idx
      }
    }

    for (x in 0 until w) {
      trySeed(x)
      trySeed((h - 1) * w + x)
    }
    for (y in 0 until h) {
      trySeed(y * w)
      trySeed(y * w + (w - 1))
    }

    while (head < tail) {
      val idx = queue[head++]
      val x = idx % w
      val y = idx / w
      if (x > 0) trySeed(idx - 1)
      if (x < w - 1) trySeed(idx + 1)
      if (y > 0) trySeed(idx - w)
      if (y < h - 1) trySeed(idx + w)
    }
    return mask
  }

  private fun rgbToHsl(color: Int, outHsl: FloatArray) {
    val r = AndroidColor.red(color) / 255f
    val g = AndroidColor.green(color) / 255f
    val b = AndroidColor.blue(color) / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val delta = mx - mn
    val l = (mx + mn) * 0.5f

    val s: Float
    val h: Float
    if (delta < 1e-4f) {
      h = 0f
      s = 0f
    } else {
      s = delta / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-4f)
      h =
        60f * when (mx) {
          r -> ((g - b) / delta) % 6f
          g -> ((b - r) / delta) + 2f
          else -> ((r - g) / delta) + 4f
        }
    }
    outHsl[0] = ((h % 360f) + 360f) % 360f
    outHsl[1] = s.coerceIn(0f, 1f)
    outHsl[2] = l.coerceIn(0f, 1f)
  }

  private fun hslToRgb(hsl: FloatArray, alpha: Int): Int {
    val h = ((hsl[0] % 360f) + 360f) % 360f
    val s = hsl[1].coerceIn(0f, 1f)
    val l = hsl[2].coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c * 0.5f
    val (r1, g1, b1) =
      when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
      }
    return AndroidColor.argb(
      alpha,
      ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
      ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
      ((b1 + m) * 255f).roundToInt().coerceIn(0, 255),
    )
  }

  private fun lerpHue(from: Float, to: Float, fraction: Float): Float {
    var diff = ((to - from + 540f) % 360f) - 180f
    return ((from + diff * fraction) % 360f + 360f) % 360f
  }
}
