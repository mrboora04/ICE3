package com.mrboora.plate.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser

/**
 * The tab icons as the design boards draw them (24-unit grid), and their small touches: steam on
 * the bowl and chai, the + badge on Add food, the ring sweep, bars growing, the trend line drawing
 * in, the thali bowls, the sun's rays, the leaf growing and the gear turning. Data comes from
 * [TabIconData], generated from the boards.
 */
internal object TabArt {
    /** Paint roles: none, the icon ink, the colour behind the icon (bubble or bar), bar card, white. */
    enum class F { N, I, C, B, W }

    sealed interface G
    class P(val d: String) : G { val path: Path by lazy { PathParser().parsePathString(d).toPath() } }
    class C(val cx: Float, val cy: Float, val r: Float, val arc: Boolean = false) : G
    class R(val x: Float, val y: Float, val w: Float, val h: Float, val rx: Float) : G
    class T(val x: Float, val y: Float, val size: Float) : G

    class E(val g: G, val fill: F, val stroke: F, val width: Float, val cls: String, val opacity: Float)
    /** Centres an icon optically in its circle at one visual size (board: translate(12 12) scale(s) translate(-cx -cy)). */
    class Fit(val s: Float, val cx: Float, val cy: Float)
    class Icon(val name: String, val outline: List<E>, val outlineFit: Fit, val filled: List<E>, val filledFit: Fit)

    /** The longest touch (the bowl's three wisps); every touch fits inside it. */
    const val TOUCH_MS = 1540f
    private val EASE = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    private val SWEEP = CubicBezierEasing(0.3f, 0.7f, 0.3f, 1f)

    class Colors(val ink: Color, val behind: Color, val card: Color, val white: Color, val accent: Color, val still: Boolean)

    private fun local(ms: Float, delay: Float, dur: Float) = ((ms - delay) / dur).coerceIn(0f, 1f)

    /**
     * Draws [icon] in a 24-unit box: outline at 1 − [f], filled at [f] (with the board's 3 dp lift),
     * times [alpha]. [ms] is how far its touch has played, in ms; [letter] fills "Your first letter".
     */
    fun DrawScope.drawIcon(icon: Icon, f: Float, ms: Float, alpha: Float, k: Colors, letter: Char?) {
        val u = size.width / 24f
        withTransform({ scale(u, u, Offset.Zero) }) {
            fit(icon.outlineFit) { layer(icon.outline, (1f - f) * alpha, -3f * f, Float.MAX_VALUE, k, letter) }
            fit(icon.filledFit) { layer(icon.filled, f * alpha, 3f * (1f - f), if (k.still) Float.MAX_VALUE else ms, k, letter) }
        }
    }

    private fun DrawScope.fit(f: Fit, body: DrawScope.() -> Unit) {
        withTransform({ translate(12f, 12f); scale(f.s, f.s, Offset.Zero); translate(-f.cx, -f.cy) }, body)
    }

    private fun DrawScope.layer(els: List<E>, a: Float, dy: Float, ms: Float, k: Colors, letter: Char?) {
        if (a <= 0.01f) return
        translate(0f, dy) {
            var bars = 0; var pops = 0; var wisps = 0
            for (e in els) {
                when (e.cls) {
                    "steam" -> { if (!k.still) drawWisp(e, local(ms, 220f * wisps, 1100f), a, k); wisps++ }
                    "bars" -> { val p = EASE.transform(local(ms, 70f * bars, 500f)); bars++; grow(e, a, k, sy = 0.3f + 0.7f * p) }
                    "badge" -> { val p = local(ms, 80f, 350f); val m = EASE.transform(p); translate(-3f * (1f - m), 3f * (1f - m)) { el(e, a * p, k, badge = true, letter = letter) } }
                    "dot" -> el(e, a * local(ms, 250f, 300f), k, letter = letter)
                    "draw" -> drawIn(e, EASE.transform(local(ms, 0f, 700f)), a, k)
                    "pop3" -> { el(e, a * local(ms, 100f * pops, 300f), k, letter = letter); pops++ }
                    "rays" -> { val p = local(ms, 100f, 350f); translate(0f, 2f * (1f - EASE.transform(local(ms, 100f, 500f)))) { el(e, a * p, k, letter = letter) } }
                    "grow" -> grow(e, a, k, s = 0.6f + 0.4f * EASE.transform(local(ms, 0f, 550f)))
                    "turn" -> { val c = center(e.g); rotate(-30f * (1f - EASE.transform(local(ms, 0f, 700f))), c) { el(e, a, k, letter = letter) } }
                    "arc" -> el(e, a, k, sweep = 270f * SWEEP.transform(local(ms, 0f, 800f)), letter = letter)
                    else -> el(e, a, k, letter = letter)
                }
            }
        }
    }

    private fun color(r: F, k: Colors, badge: Boolean): Color = when (r) {
        F.N -> Color.Transparent
        F.I -> k.ink
        // Holes and the plus show the colour behind the icon (the bubble when picked).
        F.C -> k.behind
        F.B -> k.behind
        // The + badge's disc: plum on the light-pink bubble, the icon's own colour elsewhere.
        F.W -> k.ink
    }

    private fun bounds(g: G): androidx.compose.ui.geometry.Rect = when (g) {
        is P -> g.path.getBounds()
        is C -> androidx.compose.ui.geometry.Rect(g.cx - g.r, g.cy - g.r, g.cx + g.r, g.cy + g.r)
        is R -> androidx.compose.ui.geometry.Rect(g.x, g.y, g.x + g.w, g.y + g.h)
        is T -> androidx.compose.ui.geometry.Rect(g.x - g.size / 2, g.y - g.size, g.x + g.size / 2, g.y)
    }

    private fun center(g: G) = bounds(g).center

    private fun DrawScope.grow(e: E, a: Float, k: Colors, s: Float = 1f, sy: Float = s) {
        val b = bounds(e.g)
        scale(if (sy == s) s else 1f, sy, Offset(b.center.x, b.bottom)) { el(e, a, k) }
    }

    private fun stroke(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

    private fun DrawScope.el(e: E, a: Float, k: Colors, badge: Boolean = e.cls == "badge", sweep: Float? = null, letter: Char? = null) {
        if (a <= 0.01f) return
        val alpha = a * e.opacity
        val fill = color(e.fill, k, badge)
        val line = color(e.stroke, k, badge)
        when (val g = e.g) {
            is P -> {
                if (e.fill != F.N) drawPath(g.path, fill, alpha * fill.alpha, Fill)
                if (e.stroke != F.N) drawPath(g.path, line, alpha * line.alpha, stroke(e.width))
            }
            is C -> {
                if (sweep != null) {
                    drawArc(line, -90f, sweep, false, Offset(g.cx - g.r, g.cy - g.r), Size(2 * g.r, 2 * g.r), alpha * line.alpha, stroke(e.width))
                } else {
                    if (e.fill != F.N) drawCircle(fill, g.r, Offset(g.cx, g.cy), alpha * fill.alpha)
                    if (e.stroke != F.N) drawCircle(line, g.r, Offset(g.cx, g.cy), alpha * line.alpha, stroke(e.width))
                }
            }
            is R -> {
                val cr = androidx.compose.ui.geometry.CornerRadius(g.rx, g.rx)
                if (e.fill != F.N) drawRoundRect(fill, Offset(g.x, g.y), Size(g.w, g.h), cr, alpha = alpha * fill.alpha)
                if (e.stroke != F.N) drawRoundRect(line, Offset(g.x, g.y), Size(g.w, g.h), cr, stroke(e.width), alpha * line.alpha)
            }
            is T -> {
                val ch = letter ?: return
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = fill.copy(alpha = alpha * fill.alpha).toArgb()
                    textSize = g.size
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                }
                drawContext.canvas.nativeCanvas.drawText(ch.uppercaseChar().toString(), g.x, g.y, paint)
            }
        }
    }

    /** A path that draws itself in (the weight trend line). */
    private fun DrawScope.drawIn(e: E, p: Float, a: Float, k: Colors) {
        val g = e.g as? P ?: return el(e, a, k)
        if (p <= 0f) return
        val m = PathMeasure().apply { setPath(g.path, false) }
        val part = Path()
        m.getSegment(0f, m.length * p, part, true)
        val line = color(e.stroke, k, false)
        drawPath(part, line, a * e.opacity * line.alpha, stroke(e.width))
    }

    /** One wisp of steam at progress [p]: draws itself in, sways a little, then rests at 40%. */
    private fun DrawScope.drawWisp(e: E, p: Float, a: Float, k: Colors) {
        val g = e.g as? P ?: return
        if (p <= 0f) return
        val o = if (p < 0.35f) 0.95f * p / 0.35f else 0.95f - 0.55f * (p - 0.35f) / 0.65f
        val sway = when {
            p < 0.6f -> 0.6f * p / 0.6f
            p < 0.8f -> 0.6f - (p - 0.6f) / 0.2f
            else -> -0.4f + 0.4f * (p - 0.8f) / 0.2f
        }
        val m = PathMeasure().apply { setPath(g.path, false) }
        val part = Path()
        m.getSegment(0f, m.length * p, part, true)
        translate(sway, 0f) { drawPath(part, k.ink, a * o * k.ink.alpha, stroke(e.width)) }
    }
}
