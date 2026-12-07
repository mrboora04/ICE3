package com.mrboora.plate.data

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "Your body vs your logged calories": how many calories this person really burns, measured from
 * their own log and scale instead of the formula Plate uses for everyone.
 *
 * Bodies differ: digestion (whole nuts and fibre give fewer calories than their labels),
 * metabolism, everyday movement, and logging habits (portions, oil, forgotten snacks). We can't
 * measure those one by one, but together they show up in one place: the scale moves differently
 * from what the log predicts. Over a few weeks:
 *
 *   real burn per day = average logged kcal − (weight change × 7,700 kcal per kg ÷ days)
 *
 * Compared with the formula's everyday burn (resting × 1.2, logged workouts taken off) that gives a personal factor:
 * 0.92 means "your body runs about 8% under what Plate assumed", so targets and the forecast can
 * use the person's real number. The same approach is used by adaptive calorie apps (known as
 * "adaptive TDEE"); here it is offline, from data Plate already has.
 *
 * Guards against wrong answers:
 * - needs [MIN_LOGGED_DAYS] fully logged days and [MIN_WEIGH_INS] weigh-ins over [MIN_SPAN_DAYS] days;
 *   half-logged days (under half of resting energy) are left out, as in the forecast;
 * - most days in the span must be logged ([MIN_COVERAGE]), or the average misses unlogged days;
 * - weight comes from a straight-line fit through every weigh-in, not first vs last, so one
 *   salty dinner or a water swing doesn't move it much;
 * - a factor outside [MIN_FACTOR]..[MAX_FACTOR] isn't believable from biology: it nearly always
 *   means food is missing from the log, so it is reported as [Outcome.LOG_GAP], never used.
 */
object BodyCheck {
    const val WINDOW_DAYS = 28
    const val MIN_SPAN_DAYS = 14
    const val MIN_LOGGED_DAYS = 14
    const val MIN_WEIGH_INS = 4
    const val MIN_COVERAGE = 0.7f
    const val MIN_FACTOR = 0.8f
    const val MAX_FACTOR = 1.2f
    /** Within ±3% the formula is right for this person: no change worth showing. */
    const val SAME_BAND = 0.03f

    enum class Outcome {
        /** Not enough data yet; [Result.needs] says what's missing. */
        NOT_YET,
        /** The formula fits this person (within ±3%). */
        MATCHES,
        /** The person's real burn differs; [Result.factor] can be used. */
        DIFFERS,
        /** Log and scale disagree beyond what bodies do: some food is probably not logged. */
        LOG_GAP,
    }

    data class Result(
        val outcome: Outcome,
        /** Real burn per day, kcal (null when [Outcome.NOT_YET]). */
        val realBurn: Float? = null,
        /** What the formula says for the same days: resting × 1.2 + average logged workouts. */
        val formulaBurn: Float? = null,
        /** Real everyday burn ÷ formula everyday burn (workouts left out of both); 1 when not usable. */
        val factor: Float = 1f,
        val loggedDays: Int = 0,
        val weighIns: Int = 0,
        /** Average logged kcal on the days used. */
        val intake: Float? = null,
        /** Scale trend, kg per week. */
        val kgPerWeek: Float? = null,
        /** For [Outcome.NOT_YET]: what is still needed, e.g. "5 more logged days", "2 more weigh-ins". */
        val needs: List<String> = emptyList(),
    ) {
        /** "8% under" / "5% over" the formula, for [Outcome.DIFFERS]. */
        val percent: Int get() = ((factor - 1f) * 100f).roundToInt()
        /** The factor to apply to burn: the measured one when believable and different, else 1. */
        val usable: Float get() = if (outcome == Outcome.DIFFERS) factor else 1f
    }

    fun check(
        p: Profile,
        history: List<DaySummary>,
        weights: List<WeightEntry>,
        workoutsByDay: Map<Long, Int>,
        today: Long,
        window: Int = WINDOW_DAYS,
    ): Result {
        val from = today - window
        val recentWeights = weights.filter { it.day in from until today + 1 }.sortedBy { it.day }
        val avgKg = recentWeights.map { it.kg }.average().toFloat().takeIf { !it.isNaN() } ?: p.weightKg
        val minKcal = Forecast.halfLoggedBelow(p, avgKg)
        // Finished days only (today isn't over), and not half-logged ones.
        val logged = history.filter { it.day in from until today && it.kcal >= minKcal }
        val span = if (recentWeights.size >= 2) (recentWeights.last().day - recentWeights.first().day).toInt() else 0

        val needs = buildList {
            if (logged.size < MIN_LOGGED_DAYS) add("${MIN_LOGGED_DAYS - logged.size} more fully logged days")
            if (recentWeights.size < MIN_WEIGH_INS) add("${MIN_WEIGH_INS - recentWeights.size} more weigh-ins")
            else if (span < MIN_SPAN_DAYS) add("weigh-ins spread over ${MIN_SPAN_DAYS} days (now $span)")
        }
        if (needs.isNotEmpty()) return Result(Outcome.NOT_YET, loggedDays = logged.size, weighIns = recentWeights.size, needs = needs)

        // Most days between the first and last weigh-in must be logged, or unlogged eating hides.
        val inSpan = logged.count { it.day in recentWeights.first().day..recentWeights.last().day }
        if (inSpan < MIN_COVERAGE * span) {
            val more = (MIN_COVERAGE * span).toInt() + 1 - inSpan
            return Result(
                Outcome.NOT_YET, loggedDays = logged.size, weighIns = recentWeights.size,
                needs = listOf("$more more logged days between weigh-ins"),
            )
        }

        val trend = Forecast.scaleTrend(recentWeights, today, window + 1) ?: return Result(
            Outcome.NOT_YET, loggedDays = logged.size, weighIns = recentWeights.size, needs = listOf("weigh-ins at least a week apart"),
        )
        val intake = logged.map { it.kcal }.average().toFloat()
        val workouts = logged.sumOf { workoutsByDay[it.day] ?: 0 }.toFloat() / logged.size
        val realBurn = intake - trend * Forecast.KCAL_PER_KG / 7f
        val formulaBurn = Forecast.dailyLife(p, avgKg) + workouts
        // Workouts are logged separately, so the factor applies to everyday burn only.
        val factor = (realBurn - workouts) / Forecast.dailyLife(p, avgKg)
        val base = Result(
            Outcome.MATCHES, realBurn = realBurn, formulaBurn = formulaBurn, factor = factor,
            loggedDays = logged.size, weighIns = recentWeights.size, intake = intake, kgPerWeek = trend,
        )
        return when {
            factor < MIN_FACTOR || factor > MAX_FACTOR -> base.copy(outcome = Outcome.LOG_GAP)
            abs(factor - 1f) <= SAME_BAND -> base
            else -> base.copy(outcome = Outcome.DIFFERS)
        }
    }

    /** Daily burn with the person's factor applied (resting × 1.2 × factor + workouts). */
    fun dailyLife(p: Profile, kg: Float, result: Result): Float = Forecast.dailyLife(p, kg) * result.usable
}
