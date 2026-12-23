package com.example.service

import android.graphics.Rect as AndroidRect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.model.AosGlassPiece
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure snapshot of a UI node scanned from external windows so detection rules can be unit-tested
 * independently of platform AccessibilityWindowInfo creation.
 */
data class PieceNodeCandidate(
  val id: String,
  val packageName: String,
  val className: String,
  val leftPx: Int,
  val topPx: Int,
  val rightPx: Int,
  val bottomPx: Int,
  val isClickable: Boolean,
  val isVisible: Boolean,
  val childCount: Int,
  val text: String? = null,
  val contentDescription: String? = null,
  val isScrollable: Boolean = false,
)

/**
 * Finds interactive buttons in non-aOS application windows and produces shaped [AosGlassPiece]
 * coordinates so [AosShadeService] can float translucent blurred liquid-glass lenses over them.
 */
object AosPiecesDetector {

  private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
  private const val MAX_TRAVERSED_NODES = 220
  private const val MAX_OUTPUT_PIECES = 18

  private val BUTTON_CLASS_KEYWORDS =
    listOf(
      "button",
      "imagebutton",
      "floatingactionbutton",
      "materialbutton",
      "appcompatbutton",
      "togglebutton",
      "compoundbutton",
      "switch",
      "chip",
      "actionmenuitemview",
    )

  private val EXCLUDED_CLASS_KEYWORDS =
    listOf(
      "edittext",
      "autocompletetextview",
      "searchview",
      "recyclerview",
      "listview",
      "scrollview",
      "nestedscrollview",
      "viewpager",
      "webview",
    )

  fun detectFromWindows(
    windows: List<AccessibilityWindowInfo>,
    aosPackageName: String,
    screenWidthPx: Int,
    screenHeightPx: Int,
    statusBarHeightPx: Int,
    navigationBarHeightPx: Int,
    density: Float,
  ): List<AosGlassPiece> {
    if (screenWidthPx <= 0 || screenHeightPx <= 0 || density <= 0f) return emptyList()
    val candidates = mutableListOf<PieceNodeCandidate>()

    for (win in windows) {
      if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
      val root = runCatching { win.root }.getOrNull() ?: continue
      val rootPkg = root.packageName?.toString().orEmpty()
      if (rootPkg.isEmpty() || rootPkg == aosPackageName || rootPkg == SYSTEM_UI_PACKAGE) continue
      collectCandidatesFromNode(
        root = root,
        fallbackPkg = rootPkg,
        out = candidates,
      )
    }

    return detectButtonPiecesFromCandidates(
      candidates = candidates,
      aosPackageName = aosPackageName,
      screenWidthPx = screenWidthPx,
      screenHeightPx = screenHeightPx,
      statusBarHeightPx = statusBarHeightPx,
      navigationBarHeightPx = navigationBarHeightPx,
      density = density,
    )
  }

  private fun collectCandidatesFromNode(
    root: AccessibilityNodeInfo,
    fallbackPkg: String,
    out: MutableList<PieceNodeCandidate>,
  ) {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    val rect = AndroidRect()
    var visited = 0

    while (queue.isNotEmpty() && visited < MAX_TRAVERSED_NODES) {
      val node = queue.removeFirst()
      visited++
      val visible = runCatching { node.isVisibleToUser }.getOrDefault(false)
      if (!visible) continue

      node.getBoundsInScreen(rect)
      val pkg = node.packageName?.toString().orEmpty().ifEmpty { fallbackPkg }
      val cls = node.className?.toString().orEmpty()
      val text = node.text?.toString()?.take(48)
      val desc = node.contentDescription?.toString()?.take(48)

      out.add(
        PieceNodeCandidate(
          id = "n_${visited}_${rect.left}_${rect.top}_${rect.width()}x${rect.height()}",
          packageName = pkg,
          className = cls,
          leftPx = rect.left,
          topPx = rect.top,
          rightPx = rect.right,
          bottomPx = rect.bottom,
          isClickable = runCatching { node.isClickable }.getOrDefault(false),
          isVisible = true,
          childCount = node.childCount,
          text = text,
          contentDescription = desc,
          isScrollable = runCatching { node.isScrollable }.getOrDefault(false),
        ),
      )

      val count = node.childCount.coerceAtMost(24)
      for (i in 0 until count) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
  }

  fun detectButtonPiecesFromCandidates(
    candidates: List<PieceNodeCandidate>,
    aosPackageName: String,
    screenWidthPx: Int,
    screenHeightPx: Int,
    statusBarHeightPx: Int,
    navigationBarHeightPx: Int,
    density: Float,
  ): List<AosGlassPiece> {
    if (candidates.isEmpty() || screenWidthPx <= 0 || screenHeightPx <= 0 || density <= 0f) {
      return emptyList()
    }

    val minW = (28f * density).toInt()
    val minH = (24f * density).toInt()
    val maxW = (screenWidthPx * 0.90f).toInt()
    val maxH = (84f * density).toInt()
    val compactMaxW = (228f * density).toInt()
    val compactMaxH = (66f * density).toInt()

    val safeTop = statusBarHeightPx.coerceAtLeast(0)
    val safeBottom = (screenHeightPx - navigationBarHeightPx.coerceAtLeast(0)).coerceAtLeast(safeTop + minH)

    val matched = mutableListOf<AosGlassPiece>()

    for (node in candidates) {
      if (!node.isVisible) continue
      if (node.packageName.isEmpty() || node.packageName == aosPackageName || node.packageName == SYSTEM_UI_PACKAGE) {
        continue
      }
      if (node.isScrollable) continue

      val lowerClass = node.className.lowercase()
      if (EXCLUDED_CLASS_KEYWORDS.any { lowerClass.contains(it) }) continue

      val left = node.leftPx.coerceIn(0, screenWidthPx)
      val top = node.topPx.coerceIn(0, screenHeightPx)
      val right = node.rightPx.coerceIn(0, screenWidthPx)
      val bottom = node.bottomPx.coerceIn(0, screenHeightPx)
      val w = right - left
      val h = bottom - top

      if (w < minW || h < minH || w > maxW || h > maxH) continue
      if (bottom <= safeTop || top >= safeBottom) continue
      if (top < safeTop - (4f * density).toInt()) continue

      val isExplicitButtonClass = BUTTON_CLASS_KEYWORDS.any { lowerClass.contains(it) }
      val trimmedText = node.text?.trim().orEmpty()
      val trimmedDesc = node.contentDescription?.trim().orEmpty()
      val isCompactClickableControl =
        node.isClickable &&
          node.childCount <= 3 &&
          w <= compactMaxW &&
          h <= compactMaxH &&
          ((trimmedText.isNotEmpty() && trimmedText.length <= 28) || trimmedDesc.isNotEmpty())

      if (!isExplicitButtonClass && !isCompactClickableControl) continue
      if (!node.isClickable && !isExplicitButtonClass) continue

      val wDp = w / density
      val hDp = h / density
      val cornerDp =
        when {
          max(wDp, hDp) <= 68f && abs(wDp - hDp) <= 10f -> min(wDp, hDp) / 2f
          hDp <= 54f && wDp >= hDp * 1.45f -> hDp / 2f
          else -> min(18f, min(wDp, hDp) * 0.30f)
        }

      val piece =
        AosGlassPiece(
          id = "${left}_${top}_${w}x${h}",
          leftPx = left,
          topPx = top,
          widthPx = w,
          heightPx = h,
          cornerRadiusDp = cornerDp,
        )

      addDeduplicated(matched, piece)
    }

    return matched
      .sortedWith(compareBy<AosGlassPiece> { it.topPx }.thenBy { it.leftPx })
      .take(MAX_OUTPUT_PIECES)
  }

  private fun addDeduplicated(
    list: MutableList<AosGlassPiece>,
    candidate: AosGlassPiece,
  ) {
    val candArea = candidate.widthPx.toLong() * candidate.heightPx.toLong()
    val overlappingIdx =
      list.indexOfFirst { existing ->
        val overlapW =
          min(existing.leftPx + existing.widthPx, candidate.leftPx + candidate.widthPx) -
            max(existing.leftPx, candidate.leftPx)
        val overlapH =
          min(existing.topPx + existing.heightPx, candidate.topPx + candidate.heightPx) -
            max(existing.topPx, candidate.topPx)
        if (overlapW <= 0 || overlapH <= 0) {
          false
        } else {
          val overlapArea = overlapW.toLong() * overlapH.toLong()
          val existingArea = existing.widthPx.toLong() * existing.heightPx.toLong()
          val minArea = min(existingArea, candArea).coerceAtLeast(1L)
          overlapArea.toFloat() / minArea.toFloat() >= 0.65f
        }
      }

    if (overlappingIdx < 0) {
      list.add(candidate)
    } else {
      val existingArea = list[overlappingIdx].widthPx.toLong() * list[overlappingIdx].heightPx.toLong()
      // Prefer the tighter inner button rect over an enclosing wrapper rect.
      if (candArea < existingArea) {
        list[overlappingIdx] = candidate
      }
    }
  }
}
