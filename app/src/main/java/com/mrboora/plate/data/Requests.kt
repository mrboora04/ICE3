package com.mrboora.plate.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A food or restaurant someone asked to have added. Kept on the phone until it shows up in the data. */
data class FoodRequest(
    val id: Long,
    val restaurant: String,
    val item: String,
    val createdAt: Long,
    val done: Boolean,
    /** Anything specific they wrote ("the large one, with oat milk"); goes in the email. */
    val details: String = "",
    /** The menu row it turned into ("Ingredients\tBanana Skin"), once added; blank for homemade dishes. */
    val addedAs: String = "",
    /** Logged from its pop-up on Profile. */
    val logged: Boolean = false,
) {
    val label: String get() = listOf(Requests.clean(restaurant), Requests.clean(item)).filter { it.isNotBlank() }.joinToString(" – ").ifBlank { Requests.clean(details).take(40) }

    /** The restaurant's words: all of them must match the row's chain (two-letter typos forgiven in longer words). */
    val placeTerms: List<String> get() = Spelling.words(Requests.clean(restaurant))

    /**
     * The restaurant field split where people name a brand and the store they bought it at
     * ("verka - Walmart", "Verka from Walmart"): the row's chain only has to match one part.
     */
    val placeParts: List<List<String>> get() = Requests.clean(restaurant)
        .split(Regex("""\s+[-–—/@]\s+|\s*[,;|]\s*|\s+(?:at|from)\s+""", RegexOption.IGNORE_CASE))
        .map { Spelling.words(it) }.filter { it.isNotEmpty() }

    /** The item's words: with 3 or more, one may be missing ("chocolate honey cruller" finds "Chocolate Cruller"). */
    val itemTerms: List<String> get() = Spelling.words(Requests.clean(item))

    /** Every word of the request, restaurant and item. */
    val terms: List<String> get() = placeTerms + itemTerms

    /**
     * Whether the phone can tell by itself when it's been added: it names a restaurant (and maybe
     * an item). A request with only details is read by a person and can't be matched automatically.
     */
    val trackable: Boolean get() = terms.isNotEmpty() || homemade

    /** Something Plate's builders make (a shake, a sabji): it's ready as soon as the app has the builder. */
    val homemade: Boolean get() = restaurant.isBlank() && Requests.clean("$item $details").let { text ->
        (Mix.isShake(text) && !Requests.notAShake(text)) || Templates.forText(text)?.homemade == true
    }
}

object Requests {
    /** Where requests are emailed. */
    const val EMAIL = "booraparth@muse.ai"

    private const val KEY = "requests"
    private fun prefs(c: Context) = c.getSharedPreferences("plate_requests", Context.MODE_PRIVATE)

    fun all(c: Context): List<FoodRequest> {
        val arr = runCatching { JSONArray(prefs(c).getString(KEY, "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let {
                FoodRequest(
                    it.optLong("id"), it.optString("restaurant"), it.optString("item"), it.optLong("at"), it.optBoolean("done"),
                    it.optString("details"), it.optString("added"), it.optBoolean("logged"),
                )
            }
        }
    }

    private fun save(c: Context, list: List<FoodRequest>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("restaurant", it.restaurant).put("item", it.item).put("at", it.createdAt).put("done", it.done).put("details", it.details).put("added", it.addedAs).put("logged", it.logged))
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    /**
     * What's missing before a request can be sent, or null when it's fine. Any one of them is
     * enough: a food on its own (banana skin), a restaurant's item, a restaurant's whole menu, or a
     * description. Plain foods matter most: anyone can eat them, a restaurant item only its customers.
     */
    fun problem(restaurant: String, item: String, details: String): String? =
        if (item.isBlank() && restaurant.isBlank() && details.isBlank()) "Name the food, or describe it below." else null

    /**
     * Notes that aren't part of the food's name ("Harvey's angus burger info not found"): left out
     * of the name, so they don't have to be in the menu row too (Tester, Dec 6).
     */
    private val NOTES = Regex(
        """[(\[]?\s*\b(?:(?:nutrition(?:al)?|calorie|kcal)\s+)?(?:info(?:rmation)?|data|details|facts)\s+(?:not\s+(?:found|available|listed)|missing|unavailable)\b\s*[)\]]?|[(\[]?\s*\bnot\s+(?:found|in\s+plate|listed)\b\s*[)\]]?|[(\[]?\s*\bno\s+(?:nutrition(?:al)?\s+)?info(?:rmation)?\b\s*[)\]]?""",
        RegexOption.IGNORE_CASE,
    )

    fun clean(text: String): String = NOTES.replace(text, " ").replace(Regex("""\s+"""), " ").trim().trim('-', '–', ',', ':').trim()

    /**
     * A smoothie *bowl* is eaten with a spoon, not made in the shake builder; and a request with a
     * made-up word ("dragon fruit smoothie bowl xyz") is for a person to read (Tester, Dec 6: it
     * showed Added ✓ straight away).
     */
    fun notAShake(text: String): Boolean {
        val t = text.lowercase()
        if (Regex("""\bbowls?\b""").containsMatchIn(t)) return true
        return Regex("""[a-z]+""").findAll(t).map { it.value }.any { w -> w.length >= 3 && w.none { it in "aeiou" } && w !in VOWELLESS_WORDS }
    }

    /** Real words with no a, e, i, o or u. */
    private val VOWELLESS_WORDS = setOf("dry", "fry", "shy", "spry", "rhythm", "tsp", "tbsp", "pcs", "ml", "lbs", "kcal", "bbq", "ltr", "hrs")

    /** Requests still waiting that the phone can check for by itself. */
    fun pending(c: Context): List<FoodRequest> = all(c).filter { !it.done && it.trackable }

    fun add(c: Context, restaurant: String, item: String, details: String = ""): FoodRequest {
        // Notes like "info not found" stay in the details for the email, not in the name.
        val note = NOTES.findAll("$restaurant $item").map { it.value.trim() }.filter { it.isNotEmpty() }.joinToString("; ")
        val allDetails = listOf(details.trim(), note).filter { it.isNotBlank() }.joinToString(" · ")
        val r = FoodRequest(System.currentTimeMillis(), clean(restaurant), clean(item), System.currentTimeMillis(), false, allDetails)
        save(c, all(c) + r)
        return r
    }

    fun markDone(c: Context, ids: Set<Long>) = markAdded(c, ids.associateWith { "" })

    /** Marks requests as added, remembering the menu row each became (brand + tab + name). */
    fun markAdded(c: Context, rows: Map<Long, String>) {
        if (rows.isEmpty()) return
        save(c, all(c).map { r -> rows[r.id]?.let { r.copy(done = true, addedAs = it.ifBlank { r.addedAs }) } ?: r })
    }

    /** Back to waiting (it was marked added by mistake). */
    fun reopen(c: Context, ids: Set<Long>) = save(c, all(c).map { if (it.id in ids) it.copy(done = false, addedAs = "") else it })

    fun markLogged(c: Context, id: Long) = save(c, all(c).map { if (it.id == id) it.copy(logged = true) else it })

    /** Removes a request from the phone (an email already sent stays sent). */
    fun delete(c: Context, id: Long) = save(c, all(c).filter { it.id != id })
}
