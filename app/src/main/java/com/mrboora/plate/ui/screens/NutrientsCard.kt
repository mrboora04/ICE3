package com.mrboora.plate.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mrboora.plate.data.FoodEntry
import com.mrboora.plate.data.Micro
import com.mrboora.plate.data.NutrientsDay
import com.mrboora.plate.ui.theme.Plate
import com.mrboora.plate.ui.theme.PosterType

/** What the Nutrients card needs from the app. */
class NutrientHooks(
    val range: suspend (Int) -> NutrientsDay.Range,
    val tip: suspend (Micro, NutrientsDay.Today, Float) -> NutrientsDay.Tip?,
    val onAddTip: (NutrientsDay.Tip) -> Unit,
)

/**
 * Nutrients, lighter (board NutriLite, Boora's OK Dec 16; premium). Under the meals so logging
 * stays first. Closed: the one with least so far, one tip from the person's own food, salt, sugar
 * or saturated fat only when near a day's worth, and which foods had no info. "See all nutrients"
 * opens in place with Today / 7 days / 30 days.
 */
@Composable
fun NutrientsCard(entries: List<FoodEntry>, isToday: Boolean, kcalLeft: Float, hooks: NutrientHooks, modifier: Modifier = Modifier) {
    val c = Plate.colors
    val t = remember(entries) { NutrientsDay.today(entries) }
    if (t.foods == 0) return
    val least = NutrientsDay.least(t)
    var open by rememberSaveable { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(0) }
    var added by rememberSaveable { mutableStateOf<String?>(null) }
    val tip = produceState<NutrientsDay.Tip?>(null, least, isToday, t.totals[least?.key]) {
        value = if (isToday && least != null) hooks.tip(least, t, kcalLeft) else null
    }.value
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card)
            .border(1.dp, c.muted.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NUTRIENTS", style = PosterType.section)
            Spacer(Modifier.width(8.dp))
            Text(
                "Premium", style = MaterialTheme.typography.labelSmall, color = c.ink,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.peach).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Text("From your food ${if (isToday) "today" else "this day"}", style = MaterialTheme.typography.bodyMedium, color = c.muted)
        least?.let { m ->
            Column(Modifier.padding(top = 10.dp)) {
                Text(NutrientsDay.name(m), style = MaterialTheme.typography.titleMedium)
                val p = NutrientsDay.pct(m, t.totals[m.key] ?: 0f)
                Text(NutrientsDay.worth(p) + if (isToday) " so far" else "", style = MaterialTheme.typography.bodyMedium, color = c.muted)
            }
        }
        tip?.let { tp ->
            val done = added == tp.food.key
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.ground)
                    .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Try ${tp.label}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (done) "added to your day" else "adds about ${tp.adds}% · fits your day",
                        style = MaterialTheme.typography.bodyMedium, color = c.muted,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    { if (!done) { added = tp.food.key; hooks.onAddTip(tp) } },
                    Modifier.heightIn(min = 48.dp).semantics { if (done) stateDescription = "Added" },
                    enabled = !done,
                ) { Text(if (done) "Added" else "Add") }
            }
        }
        NutrientsDay.nearLimits(t).forEach { (m, p) ->
            Column(Modifier.padding(top = 10.dp)) {
                Text(NutrientsDay.name(m), style = MaterialTheme.typography.titleMedium)
                Text(NutrientsDay.worth(p) + if (isToday) " so far" else "", style = MaterialTheme.typography.bodyMedium, color = c.muted)
            }
        }
        NutrientsDay.coverage(t)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.padding(top = 10.dp))
        }
        if (open) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Today", "7 days", "30 days").forEachIndexed { i, label ->
                    FilterChip(range == i, { range = i }, { Text(label) }, Modifier.heightIn(min = 48.dp))
                }
            }
            val days = listOf(0, 7, 30)[range]
            val r = produceState<NutrientsDay.Range?>(null, range, entries.size) { value = if (days == 0) null else hooks.range(days) }.value
            Text(
                listOf("From your food today", "From your food this week", "From your food this month")[range],
                style = MaterialTheme.typography.bodyMedium, color = c.muted, modifier = Modifier.padding(top = 4.dp),
            )
            Section("Getting enough")
            NutrientsDay.NEEDS.forEach { m ->
                Line(NutrientsDay.name(m), if (days == 0) NutrientsDay.value(m, t)
                    else r?.let { if (it.daysFor(m) == 0) NutrientsDay.NO_INFO else "Enough on ${NutrientsDay.ofDays(it.enough[m] ?: 0, it.daysFor(m))}" } ?: "")
            }
            Section("Keep under")
            NutrientsDay.LIMITS.forEach { m ->
                Line(NutrientsDay.name(m), if (days == 0) NutrientsDay.value(m, t)
                    else r?.let { if (it.daysFor(m) == 0) NutrientsDay.NO_INFO else "More than a day's worth on ${NutrientsDay.ofDays(it.over[m] ?: 0, it.daysFor(m))}" } ?: "")
            }
            Text(
                NutrientsDay.footer(if (days == 0) 0 else r?.estimated ?: 0),
                style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.padding(top = 8.dp),
            )
        }
        TextButton({ open = !open }, Modifier.heightIn(min = 48.dp)) { Text(if (open) "Show less" else "See all nutrients") }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = Plate.colors.muted, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Line(name: String, words: String) {
    val c = Plate.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(words, style = MaterialTheme.typography.bodyMedium, color = c.ink)
    }
}
