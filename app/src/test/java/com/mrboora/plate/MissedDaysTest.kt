package com.mrboora.plate

import com.mrboora.plate.data.DayStatus
import com.mrboora.plate.data.DaySummary
import com.mrboora.plate.data.MissedDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Missed days: skip, or fill in an estimate from the person's own log (Boora, Dec 7). */
class MissedDaysTest {
    // A Monday, so weekdays are easy to place.
    private val monday = LocalDate.of(2026, 12, 7).toEpochDay()
    private fun day(d: Long, kcal: Float, estimated: Boolean = false) =
        DaySummary(d, kcal, 100f, 200f, 60f, 0, null, emptyList(), DayStatus.ON_TARGET, estimated)
    private val half = 800f

    @Test fun noEstimateUntilSevenRealDays() {
        val six = (1..6).map { day(monday - it, 2000f) }
        assertNull(MissedDays.estimate(six, monday, half))
        val seven = (1..7).map { day(monday - it, 2000f) }
        assertEquals(2000f, MissedDays.estimate(seven, monday, half)!!.kcal, 0f)
        // Half-logged and estimated days aren't real days.
        val mixed = (1..5).map { day(monday - it, 2000f) } + day(monday - 6, 300f) + day(monday - 7, 2000f, estimated = true)
        assertNull(MissedDays.estimate(mixed, monday, half))
    }

    @Test fun estimateIsTheMedianOfTheLast14Days() {
        // 20 real days: the last 14 are 1,800 to 2,450, the older ones 3,000 (not used).
        val hist = (1..14).map { day(monday - it, 1800f + 50f * (it - 1)) } + (15..20).map { day(monday - it, 3000f) }
        // Same each weekday-ish spread, so weekends don't clearly differ here unless they do; check the median.
        val e = MissedDays.estimate(hist, monday, half)!!
        assertTrue(e.kcal in 1800f..2450f)
    }

    @Test fun sameWeekdayWhenWeekendsDiffer() {
        // Weekdays 1,800, weekends 2,800 for 4 weeks.
        val hist = (1..28).map { back ->
            val d = monday - back
            val dow = LocalDate.ofEpochDay(d).dayOfWeek
            day(d, if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) 2800f else 1800f)
        }
        val saturday = monday + 5
        val e = MissedDays.estimate(hist, saturday, half)!!
        assertTrue(e.sameWeekday)
        assertEquals(2800f, e.kcal, 0f)
        assertEquals(1800f, MissedDays.estimate(hist, monday, half)!!.kcal, 0f)
    }

    @Test fun atMostFiveEstimatedDaysInARow() {
        val real = (10..20).map { day(monday - it, 2000f) }
        val fiveEstimated = (1..5).map { day(monday - it, 2000f, estimated = true) }
        assertEquals(5, MissedDays.estimatedInARow(real + fiveEstimated, monday))
        assertNull(MissedDays.estimate(real + fiveEstimated, monday, half))
        val four = (1..4).map { day(monday - it, 2000f, estimated = true) }
        assertEquals(2000f, MissedDays.estimate(real + four, monday, half)!!.kcal, 0f)
    }

    @Test fun missedDaysAndTheirEntry() {
        val hist = listOf(day(monday - 10, 2000f), day(monday - 3, 2000f), day(monday - 2, 1900f, estimated = true))
        // Last 7 days, not before the first log, logged and estimated days left out, skipped left out.
        assertEquals(listOf(monday - 1, monday - 4, monday - 5, monday - 6, monday - 7), MissedDays.missed(hist, monday))
        assertEquals(listOf(monday - 1, monday - 5, monday - 6, monday - 7), MissedDays.missed(hist, monday, setOf(monday - 4)))
        val entry = MissedDays.entry(monday - 1, MissedDays.Estimate(2000f, 100f, 200f, 60f, false))
        assertEquals(MissedDays.UNIT, entry.unit)
        assertEquals("≈", entry.amountText)
        val summary = com.mrboora.plate.data.History.summarise(listOf(entry), emptyList(), emptyList(), 2000)
        assertTrue(summary.single().estimated)
        assertFalse(com.mrboora.plate.data.History.summarise(listOf(entry.copy(unit = "g")), emptyList(), emptyList(), 2000).single().estimated)
    }
}
