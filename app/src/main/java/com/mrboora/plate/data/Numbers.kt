package com.mrboora.plate.data

import java.util.Locale

/**
 * Numbers on any phone. Plate's words are English, so numbers are shown the English way for the
 * phone's region (1,250 in Canada and India, 1.250 in Germany) with ordinary digits 0-9, never mixed
 * with Arabic or Devanagari digits on one screen. Typed numbers are read whatever the keyboard
 * sends: "1,5" or "1.5", "٢٥٠" (Arabic), "۲۵۰" (Persian), "२५०" (Hindi).
 */
object Numbers {
    /** English with the phone's region: Latin digits, the region's separators. */
    fun formatLocale(phone: Locale = Locale.getDefault()): Locale =
        Locale.Builder().setLanguage("en").setRegion(phone.country.takeIf { it.length == 2 } ?: "").build()

    /** Makes String.format use [formatLocale]. Run at start and whenever the phone's language changes. */
    fun apply() {
        val phone = Locale.getDefault(Locale.Category.DISPLAY)
        Locale.setDefault(Locale.Category.FORMAT, formatLocale(phone))
    }

    /** Any script's digits → 0-9; the Arabic decimal mark → "."; the Arabic thousands mark dropped. */
    fun ascii(text: String): String {
        if (text.all { it.code < 128 }) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val d = Character.digit(ch, 10)
            when {
                d >= 0 && ch.code >= 128 -> sb.append('0' + d)
                ch == '٫' -> sb.append('.')                    // ٫ Arabic decimal separator
                ch == '٬' || ch == ' ' || ch == ' ' -> Unit   // ٬ and spaces used for thousands
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** A typed amount: "1,5", "1.5", "٢٫٥", " 80 " → a number; anything else → null. */
    fun parse(text: String): Float? = ascii(text).trim().replace(" ", "").replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }
}
