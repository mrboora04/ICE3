package com.mrboora.plate.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mrboora.plate.ui.theme.Plate
import kotlinx.coroutines.launch

/**
 * The bottom bar (boards "One tab to the next" and "Tab icons", Boora's OK Dec 16).
 * One pink bubble slides sideways to the picked tab and stays raised; the old icon settles back
 * to its outline and the new one turns filled once the bubble is nearly there. Smooth slow-down,
 * no spring or overshoot. Each icon has its own small touch (steam, + badge, ring sweep) that plays
 * once on arrival. With animations off there is no bubble, rise, steam or sweep: the picked icon
 * just turns pink and filled.
 */
object TabBar {
    val LABELS = listOf("Today", "Add food", "Progress", "Profile")
    const val SLIDE_MS = 500
    const val TURN_DELAY_MS = 300
    const val TURN_MS = 250
    val EASE = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
}

/** True when the phone's animator scale is 0 (Settings ▸ Accessibility ▸ Remove animations). */
@Composable
fun reduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * @param selected the tab shown now (0 Today, 1 Add food, 2 Progress, 3 Profile).
 * @param from where the bubble was when the bar was last on screen, so coming back from Add food
 *   slides it home instead of jumping.
 */
@Composable
fun PlateTabBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    from: Int = selected,
    still: Boolean = reduceMotion(),
) {
    val c = Plate.colors
    val dark = c.ground.luminance() < 0.5f
    val idle = lerp(c.ink, c.muted, 0.5f)
    val onBubble = if (dark) c.onAccent else Color.White
    val labelOn = if (dark) c.accent else Color(0xFFA8305B)
    val pos = remember { Animatable(from.toFloat()) }
    // Per tab: rise (0 rest → 1 raised into the bubble), on (outline → filled), touch (its own motion).
    val rise = remember { List(4) { Animatable(if (it == from && !still) 1f else 0f) } }
    val on = remember { List(4) { Animatable(if (it == from) 1f else 0f) } }
    val touch = remember { List(4) { Animatable(if (it == from) 1f else 0f) } }
    LaunchedEffect(selected, still) {
        if (still) {
            pos.snapTo(selected.toFloat())
            for (i in 0..3) {
                rise[i].snapTo(0f); on[i].snapTo(if (i == selected) 1f else 0f); touch[i].snapTo(if (i == selected) 1f else 0f)
            }
            return@LaunchedEffect
        }
        launch { pos.animateTo(selected.toFloat(), tween(TabBar.SLIDE_MS, easing = TabBar.EASE)) }
        for (i in 0..3) {
            if (i == selected) {
                launch { rise[i].animateTo(1f, tween(TabBar.SLIDE_MS, easing = TabBar.EASE)) }
                if (on[i].value < 1f) {
                    touch[i].snapTo(0f)
                    launch { on[i].animateTo(1f, tween(TabBar.TURN_MS, delayMillis = TabBar.TURN_DELAY_MS)) }
                    launch { touch[i].animateTo(1f, tween(touchMs(i), easing = LinearEasing)) }
                }
            } else {
                launch { rise[i].animateTo(0f, tween(TabBar.SLIDE_MS, easing = TabBar.EASE)) }
                launch { on[i].animateTo(0f, tween(TabBar.TURN_MS)) }
            }
        }
    }
    Box(
        modifier.fillMaxWidth()
            .background(c.card, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .drawBehind {
                    if (still) return@drawBehind
                    val slot = size.width / 4f
                    val cx = slot * (pos.value + 0.5f)
                    // Icon area centre is 12 dp (top padding) + 16 dp; the bubble sits 20 dp above it.
                    val cy = (12f + 16f - 20f).dp.toPx()
                    val r = 28.dp.toPx()
                    drawCircle(c.accent.copy(alpha = 0.18f), r + 9.dp.toPx(), Offset(cx, cy + 6.dp.toPx()))
                    drawCircle(c.ground, r + 5.dp.toPx(), Offset(cx, cy))
                    drawCircle(c.accent, r, Offset(cx, cy))
                }
                .padding(top = 12.dp, bottom = 10.dp)
                .selectableGroup(),
        ) {
            TabBar.LABELS.forEachIndexed { i, label ->
                val isOn = i == selected
                Column(
                    Modifier.weight(1f).heightIn(min = 56.dp)
                        .selectable(selected = isOn, role = Role.Tab, onClick = { onSelect(i) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(width = 56.dp, height = 32.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(24.dp).offset(y = (-20f * rise[i].value).dp)) {
                            val f = on[i].value
                            val tint = if (still) lerp(idle, c.accent, f) else lerp(idle, onBubble, f)
                            // What shows through the plate's cut-outs: the bubble when it is under the icon.
                            val behind = if (still) c.card else lerp(c.card, c.accent, rise[i].value)
                            drawTab(i, f, if (still) 1f else touch[i].value, tint, behind, c.accent, onBubble, still)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOn) labelOn else c.muted,
                        fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private fun touchMs(i: Int) = when (i) { 0 -> 1540; 1 -> 430; 2 -> 800; else -> 300 }

// Icon paths, 24-unit grid, from the Tab icons board.
private val BOWL = PathParser().parsePathString("M3 11h18c0 5-4 8.5-9 8.5S3 16 3 11z").toPath()
private val BOWL_FOOT = PathParser().parsePathString("M9 21.5h6").toPath()
private val WISPS = listOf(
    "M8 8.5c-1-1.3 1-2.2 0-3.6", "M12 8.5c-1-1.5 1-2.6 0-4.2", "M16 8.5c-1-1.3 1-2.2 0-3.6",
).map { PathParser().parsePathString(it).toPath() }
private val SHOULDERS = PathParser().parsePathString("M4 21c0-4 4-6 8-6s8 2 8 6").toPath()
private val SHOULDERS_FILLED = PathParser().parsePathString("M4 21c0-4 4-6 8-6s8 2 8 6z").toPath()

/**
 * Draws tab [i] in a 24-unit box. [f] crossfades outline (0) to filled (1) with the board's 3 dp
 * lift; [t] runs that tab's own touch once (0 → 1).
 */
internal fun DrawScope.drawTab(i: Int, f: Float, t: Float, tint: Color, behind: Color, accent: Color, onBubble: Color, still: Boolean) {
    val u = size.width / 24f
    fun layer(alpha: Float, dy: Float, body: DrawScope.() -> Unit) {
        if (alpha <= 0.01f) return
        withTransform({ translate(0f, dy * u); scale(u, u, Offset.Zero) }) {
            // Paths are in grid units; strokes are scaled with the canvas.
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(-4f, -4f, 28f, 28f), androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha })
            body()
            drawContext.canvas.restore()
        }
    }
    fun s(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val out = 1f - f
    when (i) {
        0 -> {
            layer(out, -3f * f) { drawPath(BOWL, tint, style = s(2f)); drawPath(BOWL_FOOT, tint, style = s(2f)) }
            layer(f, 3f * out) {
                if (!still) WISPS.forEachIndexed { k, w -> drawWisp(w, ((t * 1540f - k * 220f) / 1100f).coerceIn(0f, 1f), tint) }
                drawPath(BOWL, tint); drawPath(BOWL, tint, style = s(2f)); drawPath(BOWL_FOOT, tint, style = s(2f))
            }
        }
        1 -> {
            layer(out, -3f * f) {
                drawCircle(tint, 8.5f, Offset(11f, 13f), style = s(2f))
                drawCircle(tint, 4.5f, Offset(11f, 13f), style = s(1.5f))
                drawCircle(behind, 3.6f, Offset(19.5f, 4.5f))
                drawCircle(tint, 3.6f, Offset(19.5f, 4.5f), style = s(1.6f))
                drawLine(tint, Offset(19.5f, 3f), Offset(19.5f, 6f), 1.6f, StrokeCap.Round)
                drawLine(tint, Offset(18f, 4.5f), Offset(21f, 4.5f), 1.6f, StrokeCap.Round)
            }
            layer(f, 3f * out) {
                drawCircle(tint, 8.5f, Offset(11f, 13f))
                drawCircle(behind, 4.5f, Offset(11f, 13f), style = s(1.5f))
                val b = if (still) 1f else ((t * 430f - 80f) / 350f).coerceIn(0f, 1f)
                val e = TabBar.EASE.transform(b)
                if (b > 0f) translate(-3f * (1f - e), 3f * (1f - e)) {
                    val badgeFill = if (still) Color.White else onBubble
                    val badgeInk = if (still) accent else behind
                    drawCircle(badgeFill.copy(alpha = b), 3.9f, Offset(19.5f, 4.5f))
                    drawCircle(badgeInk.copy(alpha = b), 3.9f, Offset(19.5f, 4.5f), style = s(1.6f))
                    drawLine(badgeInk.copy(alpha = b), Offset(19.5f, 2.8f), Offset(19.5f, 6.2f), 1.8f, StrokeCap.Round)
                    drawLine(badgeInk.copy(alpha = b), Offset(17.8f, 4.5f), Offset(21.2f, 4.5f), 1.8f, StrokeCap.Round)
                }
            }
        }
        2 -> {
            layer(out, -3f * f) {
                drawCircle(tint, 8.5f, Offset(12f, 12f), style = s(2f))
                drawCircle(tint, 2f, Offset(12f, 12f))
            }
            layer(f, 3f * out) {
                drawCircle(tint.copy(alpha = tint.alpha * 0.35f), 8.5f, Offset(12f, 12f), style = s(3f))
                val sweep = 270f * CubicBezierEasing(0.3f, 0.7f, 0.3f, 1f).transform(t)
                drawArc(tint, -90f, sweep, false, Offset(3.5f, 3.5f), Size(17f, 17f), style = s(3f))
                drawCircle(tint, 2.4f, Offset(12f, 12f))
            }
        }
        else -> {
            layer(out, -3f * f) {
                drawCircle(tint, 4f, Offset(12f, 8f), style = s(2f))
                drawPath(SHOULDERS, tint, style = s(2f))
            }
            layer(f, 3f * out) {
                drawCircle(tint, 4.5f, Offset(12f, 8f))
                drawPath(SHOULDERS_FILLED, tint)
            }
        }
    }
}

/** One wisp of steam at progress [p]: draws itself in, sways a little, then rests at 40%. */
private fun DrawScope.drawWisp(path: Path, p: Float, tint: Color) {
    if (p <= 0f) return
    val alpha = when {
        p < 0.35f -> 0.95f * p / 0.35f
        else -> 0.95f - (0.95f - 0.4f) * (p - 0.35f) / 0.65f
    }
    val sway = when {
        p < 0.6f -> 0.6f * p / 0.6f
        p < 0.8f -> 0.6f - 1.0f * (p - 0.6f) / 0.2f
        else -> -0.4f + 0.4f * (p - 0.8f) / 0.2f
    }
    val m = PathMeasure().apply { setPath(path, false) }
    val part = Path()
    m.getSegment(0f, m.length * p, part, true)
    translate(sway, 0f) { drawPath(part, tint.copy(alpha = tint.alpha * alpha), style = Stroke(1.5f, cap = StrokeCap.Round)) }
}
