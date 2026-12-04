package com.mrboora.plate.data

import android.graphics.Bitmap
import android.media.FaceDetector
import kotlin.math.roundToInt

/**
 * Lines two selfies up for Compare: finds the eyes in each photo and shows the second one moved
 * and sized so its eyes land where the first one's are, at the same size. Only what's on screen
 * moves; the photos themselves are never changed.
 *
 * Uses Android's own face finder (no download, works offline). It gives the point between the
 * eyes and how far apart they are, which is enough to match position and size.
 */
object SelfieAlign {
    /** Where the eyes are, as fractions of the photo: centre x and y, and eye distance ÷ photo width. */
    data class Eyes(val x: Float, val y: Float, val apart: Float)

    enum class Kind(val label: String) { FACE("Face"), BODY("Body") }

    /**
     * A close-up has the eyes far apart relative to the photo (a selfie at arm's length: about a
     * fifth of the width); a mirror photo of the body has them close (a few percent).
     */
    const val FACE_APART = 0.12f

    /** Face photo or body photo. A photo with no face found counts as body. */
    fun kind(e: Eyes?): Kind = if (e != null && e.apart >= FACE_APART) Kind.FACE else Kind.BODY

    /** Finds the most confident face, or null. Works on a small copy, so it's quick. */
    fun eyes(photo: Bitmap): Eyes? = runCatching {
        val w = (minOf(photo.width, 480) / 2) * 2   // the face finder needs an even width
        if (w < 2) return null
        val h = (photo.height * w / photo.width).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(photo, w, h, true).copy(Bitmap.Config.RGB_565, false)
        val found = arrayOfNulls<FaceDetector.Face>(3)
        val n = FaceDetector(w, h, found.size).findFaces(small, found)
        val face = found.take(n).filterNotNull().maxByOrNull { it.confidence() } ?: return null
        val mid = android.graphics.PointF().also(face::getMidPoint)
        Eyes(mid.x / w, mid.y / h, face.eyesDistance() / w)
    }.getOrNull()

    /**
     * The user's own fine-tune of a photo on top of the automatic line-up, from Adjust: bigger or
     * smaller, moved, and turned (a tilted head). The move is in eye distances (or view widths when
     * there's no face), so it fits any screen and any photo it's lined up on.
     */
    data class Tweak(val scale: Float = 1f, val dx: Float = 0f, val dy: Float = 0f, val degrees: Float = 0f) {
        val isNone get() = kotlin.math.abs(scale - 1f) < 0.005f && kotlin.math.abs(dx) < 0.005f && kotlin.math.abs(dy) < 0.005f && kotlin.math.abs(degrees) < 0.2f
        fun text() = java.util.Locale.ROOT.let { l -> "%.4f,%.4f,%.4f,%.2f".format(l, scale, dx, dy, degrees) }
        companion object {
            fun parse(s: String): Tweak? = s.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 4 }
                ?.let { (a, b, c, d) -> Tweak(a.coerceIn(0.3f, 3f), b, c, d) }
        }
    }

    /**
     * How much closer one photo was taken than the other, in percent, judged by how far apart the
     * eyes are (null when it's under [GAP_SHOWN] or a face is missing). Lining up by the eyes hides
     * this, so both look the same size even when one was taken nearer.
     */
    fun distanceGap(before: Eyes?, after: Eyes?): Int? {
        if (before == null || after == null) return null
        // Eye distance as a share of the photo's width: the same camera gives the same share at the same distance.
        val a = before.apart; val b = after.apart
        if (a <= 0f || b <= 0f) return null
        val pct = ((maxOf(a, b) / minOf(a, b) - 1f) * 100f).roundToInt()
        return pct.takeIf { it >= GAP_SHOWN }
    }

    const val GAP_SHOWN = 20

    /** How to draw a photo in the view: scale it, then move it by (dx, dy), in view pixels. */
    data class Place(val scale: Float, val dx: Float, val dy: Float)

    /** Fills the view, cropping the overflow, centred (the plain way photos are shown). */
    fun fill(imgW: Int, imgH: Int, viewW: Float, viewH: Float): Place {
        val s = maxOf(viewW / imgW, viewH / imgH)
        return Place(s, (viewW - imgW * s) / 2f, (viewH - imgH * s) / 2f)
    }

    /**
     * Places the [after] photo so its eyes sit exactly on the [before] photo's eyes (as the before
     * photo is shown, filling the view), at the same distance apart. Null when either has no face.
     */
    fun match(
        before: Eyes?, beforeW: Int, beforeH: Int,
        after: Eyes?, afterW: Int, afterH: Int,
        viewW: Float, viewH: Float,
    ): Place? {
        if (before == null || after == null || after.apart <= 0f) return null
        val b = fill(beforeW, beforeH, viewW, viewH)
        val bx = b.dx + before.x * beforeW * b.scale
        val by = b.dy + before.y * beforeH * b.scale
        val bApart = before.apart * beforeW * b.scale
        val s = bApart / (after.apart * afterW)
        return Place(s, bx - after.x * afterW * s, by - after.y * afterH * s)
    }
}
