package com.mrboora.plate.data

import android.content.Context

/**
 * The person's country, so restaurant and packaged-food results match where they live (Boora,
 * Dec 9: "country from phone settings"). Read from the phone's mobile network or SIM, then its
 * region setting. No location permission, and nothing leaves the phone. Kept as a setting that
 * can be changed on Profile.
 */
object Country {
    const val CA = "CA"
    const val US = "US"
    /** Countries Plate has menus for. Anything else keeps the order Plate always used. */
    val WITH_MENUS = listOf(CA, US)

    private const val PREFS = "plate_country"
    private const val KEY = "country"

    fun get(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString(KEY, null)?.let { return it }
        return detect(context).also { p.edit().putString(KEY, it).apply() }
    }

    fun set(context: Context, country: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, normalize(country)).apply()
    }

    /** The phone's own idea of its country: network, then SIM, then the region in Settings. */
    fun detect(context: Context): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        val fromPhone = runCatching { tm?.networkCountryIso?.takeIf { it.isNotBlank() } ?: tm?.simCountryIso }.getOrNull()
        return normalize(fromPhone?.takeIf { it.isNotBlank() } ?: java.util.Locale.getDefault().country)
    }

    fun normalize(code: String?): String = code.orEmpty().trim().uppercase().take(2)

    fun name(code: String): String = when (code) {
        CA -> "Canada"
        US -> "United States"
        "" -> "Not set"
        else -> java.util.Locale("", code).displayCountry.ifBlank { code }
    }

    /** "US version" on a row from another country's menu or shelves; null for the person's own country. */
    fun versionLabel(food: FoodItem, user: String): String? {
        if (food.countries.isEmpty() || user in food.countries) return null
        // Home dishes (dal, sabji) are the same everywhere.
        if (food.brand == RestaurantFoods.BOWL_DISHES) return null
        // Where Plate has no menus at all, say whose restaurant menu this is; other foods stay plain.
        if (user !in WITH_MENUS && (user.isEmpty() || food.origin !in setOf(Sources.MENU, Sources.PLATE))) return null
        return "${food.countries.sorted().first()} version"
    }

    /** Open Food Facts tags ("en:canada") to codes. */
    fun fromTags(tags: List<String>): Set<String> = tags.mapNotNull { TAGS[it.substringAfter(':').lowercase()] }.toSet()

    private val TAGS = mapOf("canada" to CA, "united-states" to US, "united-states-of-america" to US, "usa" to US)

    /** Online results: the person's country first, the rest after in the same order. Nothing is dropped. */
    fun firstFor(items: List<FoodItem>, user: String): List<FoodItem> =
        if (user !in WITH_MENUS) items else items.sortedBy { if (user in it.countries) 0 else 1 }
}
