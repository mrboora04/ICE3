package com.mrboora.plate.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.MealIdeas
import com.mrboora.plate.ui.theme.Plate
import kotlin.math.roundToInt

/** What the add screen needs for "Not sure what to make?" (premium). */
class IdeaHooks(
    val ideas: suspend (Meal) -> List<MealIdeas.Idea>,
    val onAdd: (Meal, MealIdeas.Idea, List<MealIdeas.Part>) -> Unit,
    /** A pot made for more than one sitting: one portion, portions made, eaten now. */
    val onCooked: (FoodItem, Int, Float) -> Unit,
    val onClearLeftover: (FoodItem) -> Unit = {},
    val favourites: suspend (Meal) -> List<MealIdeas.Idea> = { emptyList() },
    val lastNight: suspend () -> List<MealIdeas.Part> = { emptyList() },
)

val LocalIdeas = compositionLocalOf<IdeaHooks?> { null }

/**
 * "Not sure what to make?" under the search box (Design 1.2 mockup, approved Dec 15). Two or three
 * ideas from dishes the person already cooks, leftovers first. Hidden when there's nothing to show.
 */
@Composable
fun MealIdeasCard(meal: Meal, onDone: (name: String, since: Long) -> Unit) {
    val hooks = LocalIdeas.current ?: return
    if (!com.mrboora.plate.data.Premium.on.value) return
    val c = Plate.colors
    // Worked out once per visit, so the list holds still while the screen is open.
    val ranked = produceState<List<MealIdeas.Idea>?>(null, meal) { value = hooks.ideas(meal) }.value ?: return
    if (ranked.isEmpty()) return
    var page by rememberSaveable { mutableStateOf(0) }
    var open by remember { mutableStateOf<MealIdeas.Idea?>(null) }
    // Cleared leftovers go at once, without working the list out again.
    val cleared = remember { mutableStateListOf<String>() }
    val shown = ranked.filter { it.kind != MealIdeas.Kind.LEFTOVER || it.usual.first().food.key !in cleared }
    if (shown.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Not sure what to make?", style = MaterialTheme.typography.titleMedium)
            Text(
                if (ranked.first().kind == MealIdeas.Kind.START) "A few ideas to start with" else "Ideas from dishes you already cook",
                style = MaterialTheme.typography.bodySmall, color = c.muted,
            )
        }
        MealIdeas.page(shown, page).forEach { idea ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card)
                    .border(1.dp, c.muted.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clickable { open = idea }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.RiceBowl, null, tint = c.accent, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(idea.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${MealIdeas.line(idea.sized)} · ${idea.reason}", style = MaterialTheme.typography.bodyMedium, color = c.muted)
                    if (idea.fits) Text("Fits your day", style = MaterialTheme.typography.bodySmall, color = c.good)
                }
            }
        }
        if (shown.size > 3) TextButton({ page++ }) { Text("Show other ideas") }
        Text("Tap an idea to see the amount and add it. Only dishes Plate can count are shown.", style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
    open?.let { idea -> IdeaSheet(idea, onDismiss = { open = null },
        onClear = if (idea.kind == MealIdeas.Kind.LEFTOVER) ({ val f = idea.usual.first().food; hooks.onClearLeftover(f); cleared += f.key; open = null }) else null) { parts -> val since = System.currentTimeMillis(); hooks.onAdd(meal, idea, parts); open = null; onDone(idea.name, since) } }
}

/** "Idea amount: sized to your day": each part with − and +, Fits your day or Your usual, one Add. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdeaSheet(idea: MealIdeas.Idea, onDismiss: () -> Unit, onClear: (() -> Unit)? = null, onAdd: (List<MealIdeas.Part>) -> Unit) {
    val c = Plate.colors
    val amounts = remember(idea) { mutableStateListOf(*idea.sized.map { it.amount }.toTypedArray()) }
    val parts = idea.usual.mapIndexed { i, p -> p.copy(amount = amounts[i]) }
    val onFits = idea.fits && parts.map { it.amount } == idea.sized.map { it.amount }
    val onUsual = parts.map { it.amount } == idea.usual.map { it.amount }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.card) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RiceBowl, null, tint = c.accent, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(idea.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        when (idea.kind) {
                            MealIdeas.Kind.LEFTOVER -> "Your recipe, left from your pot"
                            MealIdeas.Kind.USUAL -> "What you usually have"
                            MealIdeas.Kind.DISH, MealIdeas.Kind.START -> "Plate's estimate · from a home recipe"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = c.muted,
                    )
                }
            }
            if (onFits) {
                Column(
                    Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.dayOn)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("✓ Fits your day", color = c.onDay, fontWeight = FontWeight.SemiBold)
                    Text("Picked for what's left today and the meals still to come", style = MaterialTheme.typography.bodySmall, color = c.onDay)
                }
            }
            Spacer(Modifier.height(8.dp))
            parts.forEachIndexed { i, p ->
                val step = MealIdeas.step(p.food, idea.usual[i].amount)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(MealIdeas.shortName(p.food.name).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                        Text(MealIdeas.amount(p), style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                    FilledTonalIconButton({ amounts[i] = (amounts[i] - step).coerceAtLeast(step) }, Modifier.size(48.dp)) { Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "Less" }) }
                    Text(MealIdeas.amount(p).substringBefore(" · "), Modifier.width(84.dp), style = MaterialTheme.typography.titleMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
                    FilledTonalIconButton({ amounts[i] = amounts[i] + step }, Modifier.size(48.dp)) { Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "More" }) }
                }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (idea.fits) FilterChip(onFits, { idea.sized.forEachIndexed { i, s -> amounts[i] = s.amount } }, { Text("Fits your day") })
                FilterChip(onUsual, { idea.usual.forEachIndexed { i, u -> amounts[i] = u.amount } }, { Text("Your usual") })
            }
            Button({ onAdd(parts) }, Modifier.fillMaxWidth().padding(top = 20.dp).height(56.dp)) {
                Text("Add ${idea.name.replaceFirstChar { it.lowercase() }}")
            }
            Text(
                "≈ %,d kcal".format(idea.kcal(parts).roundToInt()), Modifier.fillMaxWidth().padding(top = 10.dp),
                style = MaterialTheme.typography.bodySmall, color = c.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (onClear != null) TextButton(onClear, Modifier.align(Alignment.CenterHorizontally)) { Text("None left, clear it") }
        }
    }
}

/**
 * "Your favourites" and "Leftovers from last night?" (Repeat board, premium): your usual plates
 * as one-tap circles at your usual size, and last night's dinner again. Adding stays on the
 * screen with Undo.
 */
@Composable
fun RepeatSection(meal: Meal, onMore: () -> Unit, onDone: (name: String, since: Long) -> Unit) {
    val hooks = LocalIdeas.current ?: return
    if (!com.mrboora.plate.data.Premium.on.value) return
    val c = Plate.colors
    val favs = produceState<List<MealIdeas.Idea>>(emptyList(), meal) { value = hooks.favourites(meal) }.value
    val night = produceState<List<MealIdeas.Part>>(emptyList()) { value = hooks.lastNight() }.value
    var some by remember { mutableStateOf<MealIdeas.Idea?>(null) }
    fun add(idea: MealIdeas.Idea, parts: List<MealIdeas.Part>) {
        val since = System.currentTimeMillis()
        hooks.onAdd(meal, idea, parts)
        onDone(idea.name, since)
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (favs.isNotEmpty()) Column {
            Text("Your favourites", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                favs.forEach { f ->
                    Fav(MealIdeas.line(f.usual).replaceFirstChar { it.uppercase() }) { add(f, f.usual) }
                }
                Fav("More", plus = true, onClick = onMore)
            }
            Text("One tap, your usual size.", style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.padding(top = 8.dp))
        }
        if (night.isNotEmpty() && meal != Meal.BREAKFAST) {
            val idea = MealIdeas.Idea(MealIdeas.nameOf(night), MealIdeas.Kind.USUAL, night, night, false, "last night")
            val homemade = night.any { it.food.brand == "Homemade" }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card)
                    .border(1.dp, c.muted.copy(alpha = 0.25f), RoundedCornerShape(24.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RiceBowl, null, tint = c.accent, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(if (homemade) "Leftovers from last night?" else "Last night's dinner", style = MaterialTheme.typography.titleMedium)
                        Text(idea.name, style = MaterialTheme.typography.bodyMedium, color = c.muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button({ add(idea, night) }, Modifier.weight(1f).height(48.dp)) { Text("Add it all") }
                    androidx.compose.material3.OutlinedButton({ some = idea }, Modifier.height(48.dp)) { Text("Just some") }
                }
            }
        }
    }
    some?.let { idea -> IdeaSheet(idea, onDismiss = { some = null }) { parts -> some = null; add(idea, parts) } }
}

@Composable
private fun Fav(label: String, plus: Boolean = false, onClick: () -> Unit) {
    val c = Plate.colors
    Column(
        Modifier.width(84.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.card)
                .border(1.dp, c.muted.copy(alpha = 0.25f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (plus) Text("+", style = MaterialTheme.typography.headlineSmall, color = c.muted)
            else Icon(Icons.Rounded.RiceBowl, null, tint = c.accent, modifier = Modifier.size(30.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
            modifier = Modifier.padding(top = 6.dp), overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/**
 * A beer's amount (Sheet board, Dec 15): two sizes as cans to tap, "Other size" for the rest,
 * How many, and the kcal small under the button. The picked can gives a small shake, unless the
 * phone asks for less motion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeerSheet(food: FoodItem, onDismiss: () -> Unit, onAdd: (Float) -> Unit) {
    val c = Plate.colors
    val (two, rest) = com.mrboora.plate.data.BeerList.choices(food) ?: (listOf(food.servingG.roundToInt()) to emptyList())
    var ml by rememberSaveable { mutableStateOf(two.last()) }
    var count by rememberSaveable { mutableStateOf(1) }
    var other by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val calm = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val abv = com.mrboora.plate.data.BeerList.abvOf(food)
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.card) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Text(food.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            abv?.let { Text("${com.mrboora.plate.data.BeerList.abvText(it)} beer", style = MaterialTheme.typography.bodyMedium, color = c.muted) }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                two.forEach { size ->
                    val picked = ml == size
                    val tilt = remember { androidx.compose.animation.core.Animatable(0f) }
                    androidx.compose.runtime.LaunchedEffect(picked) {
                        if (picked && !calm) {
                            for (a in listOf(-7f, 6f, -3f, 0f)) tilt.animateTo(a, androidx.compose.animation.core.tween(110))
                        }
                    }
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "${com.mrboora.plate.data.BeerList.sizeName(size)}, $size ml") { ml = size }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // A plain can, taller for more ml; the one not picked is faded.
                        val h = (60 + (size - 300) / 4).coerceIn(56, 150).dp
                        androidx.compose.foundation.layout.Box(
                            Modifier.width(52.dp).height(h).graphicsLayerRotate(tilt.value)
                                .clip(RoundedCornerShape(10.dp)).background(if (picked) c.accent else c.muted.copy(alpha = 0.35f)),
                        )
                        Text(com.mrboora.plate.data.BeerList.sizeName(size).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleSmall, color = if (picked) c.ink else c.muted, modifier = Modifier.padding(top = 8.dp))
                        Text("$size ml", style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                }
            }
            if (rest.isNotEmpty()) {
                TextButton({ other = !other }, Modifier.align(Alignment.CenterHorizontally)) { Text("Other size") }
                if (other) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    rest.forEach { s -> FilterChip(ml == s, { ml = s }, { Text("$s ml") }) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("How many?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilledTonalIconButton({ if (count > 1) count-- }, Modifier.size(48.dp)) { Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "Less" }) }
                Text("$count", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 18.dp))
                FilledTonalIconButton({ count++ }, Modifier.size(48.dp)) { Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "More" }) }
            }
            val word = com.mrboora.plate.data.BeerList.sizeName(ml)
            Button({ onAdd((ml * count).toFloat()) }, Modifier.fillMaxWidth().padding(top = 20.dp).height(56.dp)) {
                Text("Add $count $word${if (count > 1) (if (word.endsWith("s")) "es" else "s") else ""}")
            }
            Text("%,d kcal".format(food.kcalFor(com.mrboora.plate.data.Portions.weight(food, (ml * count).toFloat())).roundToInt()),
                Modifier.fillMaxWidth().padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = c.muted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

private fun Modifier.graphicsLayerRotate(deg: Float) = this.then(Modifier.graphicsLayer {
    rotationZ = deg
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
})
