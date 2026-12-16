package com.mrboora.plate.data

/**
 * The person's own changes to "Your favourites" (board FavMore, Boora's OK Dec 16): a name, their
 * usual size per part, "Keep in your top 3" and "Hide from favourites". Favourites themselves are
 * worked out from the log ([MealIdeas.usualPlates]); these edits sit on top, in prefs only, and
 * never change the log.
 */
object Favourites {
    data class Edit(
        val name: String = "",
        /** Part key → amount in diary units (grams, ml or pieces). */
        val amounts: Map<String, Float> = emptyMap(),
        val pinned: Boolean = false,
        val hidden: Boolean = false,
    )

    /** What the "More" sheet shows: favourites in order, and the ones the person hid. */
    data class Listing(
        val shown: List<MealIdeas.Idea>,
        val hidden: List<MealIdeas.Idea>,
        val pinned: Set<String>,
        /** Each favourite as the log has it, before edits, by [keyOf]. */
        val original: Map<String, MealIdeas.Idea> = emptyMap(),
    )

    fun partKey(food: FoodItem) = food.name.lowercase().trim() + "|" + food.brand.lowercase().trim()

    /** One favourite per meal and main food, so an edit to dinner's rajma doesn't touch lunch's. */
    fun keyOf(meal: Meal, idea: MealIdeas.Idea) = meal.name + ":" + partKey(idea.usual.first().food)

    /** [ideas] (most usual first) with the person's edits: pinned first, hidden left out. */
    fun apply(meal: Meal, ideas: List<MealIdeas.Idea>, edits: Map<String, Edit>): Listing {
        val edited = ideas.map { idea ->
            val e = edits[keyOf(meal, idea)] ?: return@map idea
            val usual = idea.usual.map { p -> e.amounts[partKey(p.food)]?.let { p.copy(amount = it) } ?: p }
            idea.copy(name = e.name.ifBlank { idea.name }, usual = usual, sized = usual)
        }
        fun edit(i: MealIdeas.Idea) = edits[keyOf(meal, i)]
        val (hidden, shown) = edited.partition { edit(it)?.hidden == true }
        val ordered = shown.filter { edit(it)?.pinned == true } + shown.filter { edit(it)?.pinned != true }
        return Listing(ordered, hidden, shown.filter { edit(it)?.pinned == true }.map { keyOf(meal, it) }.toSet(), ideas.associateBy { keyOf(meal, it) })
    }

    /** The edit that saving [edited] over [original] makes (amounts kept only where they changed). */
    fun editFor(original: MealIdeas.Idea, name: String, amounts: List<Float>, pinned: Boolean, hidden: Boolean = false): Edit {
        val changed = original.usual.mapIndexedNotNull { i, p ->
            val a = amounts.getOrNull(i) ?: return@mapIndexedNotNull null
            if (a != p.amount) partKey(p.food) to a else null
        }.toMap()
        val n = name.trim().takeIf { it.isNotEmpty() && it != original.name }.orEmpty()
        return Edit(clean(n), changed, pinned, hidden)
    }

    // ---- Stored as plain lines: key \t name \t pinned \t hidden \t part=amount;part=amount --------

    private fun clean(s: String) = s.replace(Regex("[\\t\\n\\r;=]"), " ").trim()

    fun encode(edits: Map<String, Edit>): String = edits.entries
        .filter { (_, e) -> e.name.isNotEmpty() || e.amounts.isNotEmpty() || e.pinned || e.hidden }
        .joinToString("\n") { (k, e) ->
            listOf(clean(k), clean(e.name), if (e.pinned) "1" else "0", if (e.hidden) "1" else "0",
                e.amounts.entries.joinToString(";") { (p, a) -> clean(p) + "=" + a }).joinToString("\t")
        }

    fun decode(text: String): Map<String, Edit> = text.lineSequence().mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 5 || f[0].isBlank()) return@mapNotNull null
        val amounts = f[4].split(';').mapNotNull { kv ->
            val i = kv.lastIndexOf('=')
            if (i <= 0) null else kv.substring(i + 1).toFloatOrNull()?.takeIf { it > 0f }?.let { kv.substring(0, i) to it }
        }.toMap()
        f[0] to Edit(f[1], amounts, f[2] == "1", f[3] == "1")
    }.toMap()

    private const val PREFS = "plate_favourites"
    private const val KEY = "edits"

    fun load(context: android.content.Context): Map<String, Edit> =
        decode(context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString(KEY, "").orEmpty())

    fun save(context: android.content.Context, edits: Map<String, Edit>) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putString(KEY, encode(edits)).apply()
    }
}
