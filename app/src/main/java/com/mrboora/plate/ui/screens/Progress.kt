package com.mrboora.plate.ui.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.Visibility
import com.mrboora.plate.ui.components.StatusColors
import com.mrboora.plate.ui.components.LocalUnits
import com.mrboora.plate.data.weightValue
import com.mrboora.plate.data.kgFrom
import com.mrboora.plate.data.weight
import com.mrboora.plate.data.volume
import com.mrboora.plate.data.num1
import com.mrboora.plate.ui.components.MenuLine
import androidx.compose.ui.unit.sp
import com.mrboora.plate.ui.theme.PosterType
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mrboora.plate.data.DayStatus
import com.mrboora.plate.data.DaySummary
import com.mrboora.plate.data.History
import com.mrboora.plate.data.Profile
import com.mrboora.plate.data.Targets
import com.mrboora.plate.data.WeightEntry
import com.mrboora.plate.ui.components.Eyebrow
import com.mrboora.plate.ui.components.PlateCard
import com.mrboora.plate.ui.components.TABULAR
import com.mrboora.plate.ui.theme.Plate
import com.mrboora.plate.ui.theme.PlateColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val tab = TextStyle(fontFeatureSettings = TABULAR)

@Composable
fun ProgressScreen(
    profile: Profile,
    targets: Targets,
    weights: List<WeightEntry>,
    history: List<DaySummary>,
    contentPadding: PaddingValues,
    onLog: (Float) -> Unit,
    onDelete: (WeightEntry) -> Unit,
    onOpenDay: (Long) -> Unit = {},
    /** Selfie compare card; empty to leave it out. */
    selfies: @Composable () -> Unit = {},
    /** Opened from the "Log weight" shortcut: show the weight dialog straight away. */
    startLogging: Boolean = false,
    /** Days with a selfie: their cards show it, blurred until tapped. */
    selfieDays: Set<Long> = emptySet(),
    selfieVersion: Int = 0,
    /** Selfies may be shown (the screen lock was passed, if it's on). */
    selfiesUnlocked: Boolean = false,
    onUnlockSelfies: () -> Unit = {},
    /** Cards whose selfie starts out shown (screenshots). */
    selfiesOpen: Set<Long> = emptySet(),
    /** "Your log vs your scale" card, given what opens the weight dialog; empty to leave it out. */
    logScale: @Composable (onAddWeight: () -> Unit) -> Unit = {},
) {
    val c = Plate.colors
    var logging by remember { mutableStateOf(startLogging) }
    var weightOpen by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf(14) }
    val byDay = remember(history) { history.associateBy { it.day } }
    val streak = remember(history) { History.streak(history) }
    val current = weights.lastOrNull()?.kg ?: profile.weightKg
    val start = com.mrboora.plate.data.StartWeight.get(androidx.compose.ui.platform.LocalContext.current) ?: weights.firstOrNull()?.kg ?: profile.weightKg
    // Day cards whose selfie was tapped open. They blur again when Plate leaves the screen.
    val openSelfies = remember { androidx.compose.runtime.mutableStateListOf<Long>().apply { addAll(selfiesOpen) } }
    com.mrboora.plate.ui.components.SecureWhile(selfiesUnlocked && openSelfies.isNotEmpty())

    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Eyebrow("Progress")
                if (streak > 0) {
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                        Text("$streak", style = PosterType.hero.copy(fontSize = 96.sp, lineHeight = 84.sp), color = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (streak == 1) "DAY ON\nTARGET" else "DAYS ON\nTARGET",
                            style = PosterType.section, modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                } else {
                    Text("EVERY DAY COUNTS", style = PosterType.title)
                }
                Text(
                    if (streak > 0) "Your current run. Days you didn’t log don’t break it."
                    else "Log a day within your target to start a streak.",
                    style = MaterialTheme.typography.bodyMedium, color = c.muted,
                )
            }
        }
        item { MonthCalendar(byDay, onOpenDay, Modifier.padding(horizontal = 16.dp)) }
        item { logScale { logging = true } }
        item { selfies() }
        item {
            WeightCard(
                current, start, profile.goalWeightKg, weights, weightOpen,
                onToggle = { weightOpen = !weightOpen }, onLog = { logging = true }, onDelete = onDelete,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (history.isEmpty()) {
            item {
                Text(
                    "Your days will show up here as you log food: what you ate, and whether you hit your target.",
                    style = MaterialTheme.typography.bodyMedium, color = c.muted, modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        } else {
            item { WeekCard(history, targets.kcal, weights, Modifier.padding(horizontal = 16.dp)) }
            item { Eyebrow("Your days", Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
            items(history.take(shown), key = { it.day }) { d ->
                val hasSelfie = d.day in selfieDays
                DayCard(
                    d, targets.kcal, { onOpenDay(d.day) }, Modifier.padding(horizontal = 16.dp),
                    selfie = if (!hasSelfie) null else SelfieThumb(
                        version = selfieVersion,
                        shown = selfiesUnlocked && d.day in openSelfies,
                        onTap = {
                            // One tap shows it (asking for the screen lock first if it's on); the next blurs it.
                            if (d.day in openSelfies && selfiesUnlocked) openSelfies.remove(d.day)
                            else { if (d.day !in openSelfies) openSelfies.add(d.day); if (!selfiesUnlocked) onUnlockSelfies() }
                        },
                    ),
                )
            }
            if (history.size > shown) {
                item {
                    TextButton({ shown += 14 }, Modifier.padding(horizontal = 12.dp)) { Text("Show earlier days") }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (logging) {
        val u = LocalUnits.current
        var text by remember { mutableStateOf(u.weightValue(current).clean()) }
        val kg = text.toNumber()?.let(u::kgFrom)?.takeIf { it in 30f..350f }
        AlertDialog(
            onDismissRequest = { logging = false },
            title = { Text("Today's weight") },
            text = {
                OutlinedTextField(
                    text, { text = it }, label = { Text("Weight (${u.weight.label})") }, singleLine = true, isError = kg == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = { TextButton({ kg?.let(onLog); logging = false }, enabled = kg != null) { Text("Save") } },
            dismissButton = { TextButton({ logging = false }) { Text("Cancel") } },
        )
    }
}

/** This month as dots: green on target, orange over, blue under, grey not logged. */
@Composable
private fun MonthCalendar(byDay: Map<Long, DaySummary>, onOpenDay: (Long) -> Unit, modifier: Modifier) {
    val c = Plate.colors
    val today = LocalDate.now()
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val ym = YearMonth.parse(month)
    val first = ym.atDay(1)
    val lead = first.dayOfWeek.value % 7 // Sunday first
    val days = ym.lengthOfMonth()
    val inMonth = (1..days).mapNotNull { byDay[ym.atDay(it).toEpochDay()] }
    val onTarget = inMonth.count { it.status == DayStatus.ON_TARGET }

    PlateCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                com.mrboora.plate.ui.components.WholeWordsText(ym.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge)
                Text(
                    if (inMonth.isEmpty()) "Nothing logged yet" else "$onTarget of ${inMonth.size} logged days on target",
                    style = MaterialTheme.typography.bodySmall.merge(tab), color = c.muted,
                )
            }
            IconButton({ month = ym.minusMonths(1).toString() }) { Icon(Icons.Rounded.ChevronLeft, "Previous month") }
            IconButton({ month = ym.plusMonths(1).toString() }, enabled = ym < YearMonth.from(today)) {
                Icon(Icons.Rounded.ChevronRight, "Next month")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
        }
        val cells = lead + days
        for (row in 0 until (cells + 6) / 7) {
            Row(Modifier.padding(top = 6.dp)) {
                for (col in 0 until 7) {
                    val n = row * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val date = ym.atDay(n)
                            val sum = byDay[date.toEpochDay()]
                            val status = sum?.status ?: DayStatus.NOT_LOGGED
                            val future = date.isAfter(today)
                            // An estimated day: a dashed ring, never a status colour (mockup, Dec 8).
                            val estimate = sum?.estimated == true
                            val label = if (estimate) "estimated" else when (status) {
                                DayStatus.ON_TARGET -> "on target"; DayStatus.OVER -> "over"
                                DayStatus.UNDER -> "under"; DayStatus.NOT_LOGGED -> "not logged"
                            }
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(if (future || sum == null || estimate) Color.Transparent else StatusColors.soft(status, c))
                                    .let { if (estimate) it.dashedBorder(c.muted, 17.dp) else it }
                                    .let { if (date == today) it.border(2.dp, c.ink, CircleShape) else it }
                                    .let { if (!future) it.clickable { onOpenDay(date.toEpochDay()) } else it }
                                    .semantics { contentDescription = "${date.format(DateTimeFormatter.ofPattern("MMMM d"))}, $label" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$n", style = MaterialTheme.typography.labelMedium.merge(tab),
                                    color = when {
                                        future -> c.muted.copy(alpha = 0.5f)
                                        sum == null || estimate -> c.muted
                                        else -> StatusColors.strong(status, c)
                                    },
                                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(DayStatus.ON_TARGET to "Fits your day", DayStatus.OVER to "Bigger or lighter day").forEach { (s, l) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(StatusColors.strong(s, c)))
                    Text(" $l", style = MaterialTheme.typography.labelSmall, color = c.muted)
                }
            }
        }
    }
}

/** Weight now and the change, with the trend line and weigh-ins one tap away. */
@Composable
private fun WeightCard(
    current: Float, start: Float, goal: Float, weights: List<WeightEntry>, open: Boolean,
    onToggle: () -> Unit, onLog: () -> Unit, onDelete: (WeightEntry) -> Unit, modifier: Modifier,
) {
    val c = Plate.colors
    val u = LocalUnits.current
    val change = current - start
    PlateCard(modifier.animateContentSize()) {
        Row(Modifier.clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow("Weight")
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(num1(u.weightValue(current)), style = PosterType.number.copy(fontSize = 34.sp, lineHeight = 32.sp))
                    Text(" ${u.weight.label.uppercase()}", style = PosterType.index, color = c.muted, modifier = Modifier.padding(bottom = 3.dp))
                }
                val sign = if (change > 0) "+" else if (change < 0) "−" else "±"
                Text("$sign${u.weight(abs(change))} since you started · goal ${u.weight(goal)}", style = MaterialTheme.typography.bodySmall.merge(tab), color = c.muted)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                if (open) "Hide weight trend" else "Show weight trend",
                tint = c.muted,
                modifier = Modifier.padding(start = 8.dp).let { if (open) it.then(Modifier) else it },
            )
        }
        Spacer(Modifier.height(10.dp))
        // Under two weights it's a sentence, not a chart: let it grow with the text size instead of clipping.
        WeightChart(weights, goal, Modifier.fillMaxWidth().let { if (weights.size < 2) it.heightIn(min = 56.dp) else it.height(if (open) 150.dp else 56.dp) })
        Spacer(Modifier.height(10.dp))
        Button(onLog, Modifier.fillMaxWidth()) { Text("Log today’s weight") }
        if (open && weights.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            weights.reversed().take(30).forEach { w ->
                HorizontalDivider(color = c.line)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(LocalDate.ofEpochDay(w.day).format(DateTimeFormatter.ofPattern("EEE, MMM d")), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(u.weight(w.kg), style = MaterialTheme.typography.titleSmall.merge(tab))
                    IconButton({ onDelete(w) }) { Icon(Icons.Rounded.Close, "Delete weigh-in", tint = c.muted) }
                }
            }
        }
    }
}

/** A day's selfie on its card: shown sharp or blurred, and what a tap does. */
internal class SelfieThumb(val version: Int, val shown: Boolean, val onTap: () -> Unit)

/** One day: eaten vs target, hit or missed, what was eaten, and the rest of the day's numbers. */
@Composable
private fun DayCard(day: DaySummary, target: Int, onOpen: () -> Unit, modifier: Modifier, selfie: SelfieThumb? = null) {
    // A broken number (not a number, or infinite) must never close the app: show it as 0.
    fun ok(v: Float) = if (v.isNaN() || v.isInfinite()) 0f else v
    val d = day.copy(kcal = ok(day.kcal), protein = ok(day.protein), carbs = ok(day.carbs), fat = ok(day.fat), foods = day.foods.map { it.first to ok(it.second) })
    val c = Plate.colors
    val u = LocalUnits.current
    val strong = StatusColors.strong(d.status, c)
    val diff = (d.kcal - target).roundToInt()
    val badge = when (d.status) {
        // Calm words (ProgressCalm board): no arrows, no "over" or "under".
        DayStatus.ON_TARGET -> "✓ Fits your day"
        DayStatus.OVER -> "A bigger day"
        DayStatus.UNDER -> "A lighter day"
        DayStatus.NOT_LOGGED -> "Not logged · Add it"
    }
    val date = LocalDate.ofEpochDay(d.day)
    val title = when (d.day) {
        LocalDate.now().toEpochDay() -> "Today"
        LocalDate.now().toEpochDay() - 1 -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }
    // The whole card takes the day's colour, lightly; the badge and bar carry it strong.
    PlateCard(modifier.clickable(onClick = onOpen), padding = 16.dp, color = StatusColors.soft(d.status, c)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text(
                badge, style = MaterialTheme.typography.labelLarge, color = strong,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (d.status == DayStatus.NOT_LOGGED) c.track else c.card)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        val numbers: @Composable () -> Unit = {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("%,d".format(d.kcal.roundToInt()), style = PosterType.number.copy(fontSize = 34.sp, lineHeight = 32.sp))
                Text(" / %,d KCAL".format(target), style = PosterType.index, color = c.muted, modifier = Modifier.padding(bottom = 3.dp))
                Spacer(Modifier.weight(1f))
                if (d.status == DayStatus.ON_TARGET && diff < 0) {
                    Text("%,d left".format(-diff), style = MaterialTheme.typography.bodySmall.merge(tab), color = c.muted, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            // Bar: filled to eaten / target, capped at 125% with the target marked.
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(c.card.copy(alpha = 0.7f))) {
                Box(Modifier.fillMaxWidth((d.kcal / (target * 1.25f)).coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(strong))
                Box(Modifier.fillMaxWidth(0.8f).height(10.dp)) {
                    Box(Modifier.align(Alignment.CenterEnd).width(2.dp).height(10.dp).background(c.ink.copy(alpha = 0.6f)))
                }
            }
            Spacer(Modifier.height(10.dp))
            val bits = buildList {
                add("P ${d.protein.roundToInt()} g · C ${d.carbs.roundToInt()} g · F ${d.fat.roundToInt()} g")
                if (d.waterMl > 0) add("💧 ${u.volume(d.waterMl)}")
                d.weightKg?.let { add("⚖ ${u.weight(it)}") }
            }
            Text(bits.joinToString("   "), style = MaterialTheme.typography.bodySmall.merge(tab), color = c.muted)
        }
        if (selfie == null) numbers()
        else Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // That day's selfie, on the left: blurred until tapped, tap again to blur it.
            Box(
                Modifier.width(76.dp).aspectRatio(4f / 5f).clip(RoundedCornerShape(14.dp)).clickable(
                    onClickLabel = if (selfie.shown) "Hide selfie" else "Show selfie", onClick = selfie.onTap,
                ),
                contentAlignment = Alignment.Center,
            ) {
                com.mrboora.plate.ui.components.SelfiePicture(
                    d.day, selfie.version, revealed = selfie.shown, locked = false, onReveal = selfie.onTap,
                    modifier = Modifier.fillMaxSize(), badge = false,
                )
                if (!selfie.shown) Icon(Icons.Rounded.Visibility, null, tint = c.card, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(bottom = 2.dp)) { numbers() }
        }
        if (d.foods.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            val names = d.foods.take(4).joinToString(" · ") { it.first }
            val more = d.foods.size - 4
            Text(
                if (more > 0) "$names  +$more more" else names,
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (false) {
                val (name, kcal) = d.foods.first()
                Text(
                    // The name goes next to the number, never inside the pattern: "Milk 2%" would break it.
                    "Biggest: $name (" + "%,d kcal)".format(kcal.roundToInt()),
                    style = MaterialTheme.typography.bodySmall.merge(tab), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * "This week, about 1,940 a day · your aim 2,100" with a smoothed weight line and the weigh-in
 * dots (ProgressCalm board, Dec 15). A week's average, not a verdict on any one day.
 */
@Composable
private fun WeekCard(history: List<DaySummary>, target: Int, weights: List<WeightEntry>, modifier: Modifier) {
    val c = Plate.colors
    val u = LocalUnits.current
    val today = LocalDate.now().toEpochDay()
    val week = history.filter { it.day > today - 7 && it.status != DayStatus.NOT_LOGGED && it.kcal > 0f }
    if (week.isEmpty()) return
    val avg = week.sumOf { it.kcal.toDouble() } / week.size
    val recent = weights.filter { it.day > today - 35 }.sortedBy { it.day }
    val smooth = com.mrboora.plate.data.WeightTrend.smooth(recent)
    PlateCard(modifier, padding = 16.dp) {
        Text("This week, about", style = MaterialTheme.typography.bodyMedium, color = c.muted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("%,d".format(avg.roundToInt()), style = PosterType.number.copy(fontSize = 34.sp, lineHeight = 32.sp))
            Text("  a day · your aim %,d".format(target), style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.padding(bottom = 4.dp))
        }
        if (smooth.size >= 2) {
            val lo = (recent.minOf { it.kg }).coerceAtMost(smooth.minOf { it.second }) - 0.3f
            val hi = (recent.maxOf { it.kg }).coerceAtLeast(smooth.maxOf { it.second }) + 0.3f
            val d0 = recent.first().day
            val span = (recent.last().day - d0).coerceAtLeast(1)
            val line = c.accent
            val dot = c.muted
            Canvas(Modifier.fillMaxWidth().height(70.dp).padding(top = 10.dp)) {
                fun pt(day: Long, kg: Float) = Offset((day - d0).toFloat() / span * size.width, size.height - (kg - lo) / (hi - lo) * size.height)
                recent.forEach { drawCircle(dot, 3.dp.toPx(), pt(it.day, it.kg)) }
                val path = androidx.compose.ui.graphics.Path()
                smooth.forEachIndexed { i, (day, kg) -> val p = pt(day, kg); if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
                drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            val change = com.mrboora.plate.data.WeightTrend.weekChange(smooth)
            Row(Modifier.fillMaxWidth()) {
                Text("Weight, smoothed", style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.weight(1f))
                change?.let { Text("${if (it > 0) "+" else if (it < 0) "−" else ""}${u.weight(kotlin.math.abs(it))} this week", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/** A thin line that draws itself in, like the ledger chart on the fintech plate. */
@Composable
private fun WeightChart(weights: List<WeightEntry>, goal: Float, modifier: Modifier) {
    val c = Plate.colors
    val draw = remember { Animatable(0f) }
    LaunchedEffect(weights.size) { draw.snapTo(0f); draw.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }
    if (weights.size < 2) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("Log your weight on two or more days to see a trend.", style = MaterialTheme.typography.bodyMedium, color = c.muted, textAlign = TextAlign.Center)
        }
        return
    }
    Canvas(modifier) {
        val values = weights.map { it.kg } + goal
        val lo = values.min() - 0.5f
        val hi = values.max() + 0.5f
        val d0 = weights.first().day
        val span = (weights.last().day - d0).coerceAtLeast(1)
        fun pt(w: WeightEntry) = Offset(
            (w.day - d0).toFloat() / span * size.width,
            size.height - (w.kg - lo) / (hi - lo) * size.height,
        )
        val gy = size.height - (goal - lo) / (hi - lo) * size.height
        drawLine(c.muted.copy(alpha = 0.5f), Offset(0f, gy), Offset(size.width, gy), 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        val path = Path().apply { weights.forEachIndexed { i, w -> pt(w).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * draw.value, partial, true)
        drawPath(partial, c.good, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        if (draw.value >= 1f) drawCircle(c.good, 5.dp.toPx(), pt(weights.last()))
    }
}
