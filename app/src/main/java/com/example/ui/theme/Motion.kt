package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Central motion language for aOS.
 *
 * Everything that moves uses one of these springs so the whole launcher feels like one liquid
 * surface: quick to respond (high stiffness), settles smoothly (damping just under critical so
 * there is a hint of life but no wobble).
 */
object LuminaMotion {
  /** Default for scale / alpha / blur / progress changes. Fast and smooth. */
  fun <T> fluid(): SpringSpec<T> =
    spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium)

  /** Slightly livelier, used for things that should "pop" (press, icon open). */
  fun <T> snappy(): SpringSpec<T> =
    spring(dampingRatio = 0.78f, stiffness = 520f)

  /** Used for large surfaces (sheets, shades) that travel a long distance. */
  fun <T> glide(): SpringSpec<T> =
    spring(dampingRatio = 0.92f, stiffness = 380f)

  fun fluidFloat(): SpringSpec<Float> = fluid()
  fun snappyFloat(): SpringSpec<Float> = snappy()
  fun glideFloat(): SpringSpec<Float> = glide()
  fun fluidIntOffset(): SpringSpec<IntOffset> = fluid()
  fun fluidIntSize(): SpringSpec<IntSize> = fluid()

  /** Milliseconds for the launcher-side icon-expand animation when opening an app. */
  const val APP_OPEN_MS = 280
}
