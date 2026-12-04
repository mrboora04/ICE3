package com.mrboora.plate.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/** Food search using the open Open Food Facts database (data under the ODbL). */
object OpenFoodFacts {
    private const val WORLD = "https://world.openfoodfacts.org"
    private const val SEARCH = "https://search.openfoodfacts.org"
    private const val FIELDS = "code,product_name,brands,nutriments,serving_quantity,serving_size,nutrition_data_per,quantity,categories_tags"

    /**
     * Uses the newer search service first; the classic search.pl endpoint is often
     * overloaded (HTTP 503), so it is only a fallback.
     */
    suspend fun search(query: String): List<FoodItem> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val raw = searchRaw(q)
        dedupe(relevant(raw, query))
    }

    private val STOP = setOf("the", "and", "with", "of", "from", "at", "in", "a", "an")

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9 ]"), "")

    /**
     * The search services match loosely ("papa burger" returns root beer and "Papas" chips).
     * Keep only products whose name or brand contains every word the user typed.
     */
    fun relevant(items: List<FoodItem>, query: String): List<FoodItem> {
        val terms = norm(query.replace('&', ' ')).split(' ').filter { it.length > 1 && it !in STOP }
        if (terms.isEmpty()) return items
        return items.filter { item ->
            val words = norm("${item.name} ${item.brand}".replace('&', ' ')).split(' ').toSet()
            val compact = norm("${item.name} ${item.brand}").replace(" ", "")
            terms.all { t -> words.any { it.startsWith(t) } || (t.length >= 4 && compact.contains(t)) }
        }
    }

    private suspend fun searchRaw(q: String): List<FoodItem> {
        val primary = runCatching {
            val json = get("$SEARCH/search?q=$q&page_size=30&fields=$FIELDS")
            parseList(json.optJSONArray("hits"))
        }
        return primary.getOrNull()?.takeIf { it.isNotEmpty() } ?: run {
            val fallback = runCatching {
                val json = get("$WORLD/cgi/search.pl?search_terms=$q&search_simple=1&action=process&json=1&page_size=25&fields=$FIELDS")
                parseList(json.optJSONArray("products"))
            }
            // Report an error only if both services failed.
            fallback.getOrNull() ?: primary.getOrNull() ?: throw (fallback.exceptionOrNull() ?: IOException("search failed"))
        }
    }

    suspend fun barcode(code: String): FoodItem? = withContext(Dispatchers.IO) {
        val clean = code.filter { it.isDigit() }
        if (clean.isEmpty()) return@withContext null
        val json = try {
            get("$WORLD/api/v2/product/$clean.json?fields=$FIELDS")
        } catch (e: HttpException) {
            if (e.code == 404) return@withContext null else throw e
        }
        if (json.optInt("status") != 1) null else json.optJSONObject("product")?.let(::parse)
    }

    private fun parseList(arr: JSONArray?): List<FoodItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parse) }.distinctBy { it.key }
    }

    internal fun parse(p: JSONObject): FoodItem? {
        val name = p.optString("product_name").trim()
        if (name.isEmpty()) return null
        val n = p.optJSONObject("nutriments") ?: return null
        val kcal = when {
            n.has("energy-kcal_100g") -> n.optDouble("energy-kcal_100g")
            n.has("energy_100g") -> n.optDouble("energy_100g") / 4.184
            else -> return null
        }
        // Impossible numbers (nothing has more than pure fat's 900 kcal per 100 g) mean a broken entry.
        if (kcal.isNaN() || kcal < 0 || kcal > 950) return null
        val serving = p.optDouble("serving_quantity", 100.0).let { if (it.isNaN() || it <= 0) 100.0 else it }
        // The new search service returns brands as an array, the classic API as a comma-separated string.
        val brand = when (val b = p.opt("brands")) {
            is JSONArray -> b.optString(0)
            is String -> b.split(",").first()
            else -> ""
        }.trim().let(::brandName)
        // A drink when its label says so: nutrition per 100 ml, a drink category, or a pack in ml.
        val cats = p.optJSONArray("categories_tags")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val packMl = ML.find(p.optString("quantity").lowercase())?.let { m -> m.groupValues[1].replace(',', '.').toDoubleOrNull()?.times(UNIT_ML.getValue(m.groupValues[2])) }
        val drink = p.optString("nutrition_data_per") == "100ml" || cats.any { it in DRINK_CATEGORIES } || packMl != null
        val servingLabel = p.optString("serving_size").ifBlank { if (drink && packMl != null) "1 (${packMl.toInt()} ml)" else "" }
        val servingAmount = if (drink && !p.has("serving_quantity") && packMl != null) packMl else serving
        val item = FoodItem(
            name = cleanName(name, brand),
            brand = brand,
            kcal100 = kcal.toFloat(),
            protein100 = n.optDouble("proteins_100g", 0.0).orZero(),
            carbs100 = n.optDouble("carbohydrates_100g", 0.0).orZero(),
            fat100 = n.optDouble("fat_100g", 0.0).orZero(),
            servingG = servingAmount.toFloat(),
            servingLabel = servingLabel,
            source = FoodItem.Source.ONLINE,
            drink = drink,
        )
        // A drink is measured in ml, so its values are kept per 100 ml. A label that gives them per
        // 100 g (some milks and juices) is turned into per 100 ml with the drink's weight per ml.
        if (!drink || p.optString("nutrition_data_per") == "100ml") return item
        val d = Portions.density(item.copy(drink = false)).first
        return item.copy(kcal100 = item.kcal100 * d, protein100 = item.protein100 * d, carbs100 = item.carbs100 * d, fat100 = item.fat100 * d)
    }

    private val ML = Regex("""(\d+(?:[.,]\d+)?)\s*(ml|cl|dl|l)\b""")
    private val UNIT_ML = mapOf("ml" to 1.0, "cl" to 10.0, "dl" to 100.0, "l" to 1000.0)
    /** Open Food Facts categories that are drinks. */
    private val DRINK_CATEGORIES = setOf(
        "en:beverages", "en:alcoholic-beverages", "en:beers", "en:wines", "en:sodas", "en:juices", "en:fruit-juices",
        "en:waters", "en:milks", "en:plant-milks", "en:coffee-drinks", "en:tea-based-beverages", "en:energy-drinks", "en:spirits",
    )

    /** Some entries give a tag instead of a name ("yard-house"): show it as "Yard House". */
    internal fun brandName(raw: String): String {
        // The search service sometimes gives brand tags with a language prefix ("xx:coca-cola").
        val b = raw.replace(Regex("""^[a-z]{2}:"""), "").trim()
        return if (Regex("""^[a-z0-9]+(-[a-z0-9]+)*$""").matches(b)) b.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) } else b
    }

    /**
     * Some names repeat themselves or the brand: "Coca-Cola Zero - Coca Cola - Coca Cola - Coca Cola".
     * Keep each " - " part once, and drop parts that are only the brand (it shows on its own line).
     */
    internal fun cleanName(name: String, brand: String): String {
        val key = { s: String -> norm(s).replace(" ", "") }
        val seen = mutableSetOf<String>()
        val parts = name.split(" - ").map { it.trim() }.filter { it.isNotEmpty() && seen.add(key(it)) }
        val kept = parts.filterIndexed { i, p -> i == 0 || key(p) != key(brand) }
        return kept.joinToString(" - ").ifBlank { name.trim() }
    }

    /**
     * The same product is often listed many times ("Coca Cola" ×7). Keep one row per name, brand and
     * calories (to 5 kcal per 100), the first one, which the service ranked highest.
     */
    internal fun dedupe(items: List<FoodItem>): List<FoodItem> =
        items.distinctBy { Triple(norm(it.name).replace(" ", ""), norm(it.brand).replace(" ", ""), (it.kcal100 / 5f).roundToInt()) }

    private fun Double.orZero() = if (isNaN()) 0f else toFloat()

    class HttpException(val code: Int) : IOException("HTTP $code")

    /** GET with two retries on server errors and timeouts. */
    private suspend fun get(url: String): JSONObject {
        var last: IOException? = null
        repeat(3) { attempt ->
            try {
                return getOnce(url)
            } catch (e: HttpException) {
                if (e.code < 500 && e.code != 429) throw e
                last = e
            } catch (e: IOException) {
                last = e
            }
            delay(600L * (attempt + 1))
        }
        throw last ?: IOException("request failed")
    }

    private fun getOnce(url: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "PlateAndroid/1.1")
        conn.setRequestProperty("Accept", "application/json")
        return try {
            if (conn.responseCode !in 200..299) throw HttpException(conn.responseCode)
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }
}
