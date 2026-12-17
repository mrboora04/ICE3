package com.mrboora.plate.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.Period

/**
 * Steps from Health Connect, read only, and only after the person said yes (Profile switch
 * "Steps from your phone"). Plate asks for one permission: read steps. Nothing is written to
 * Health Connect, nothing leaves the phone, and steps are not saved by Plate: they're read again
 * when needed. They only pick the activity level for each kind of day ([WeekBurn]).
 */
object HealthSteps {
    val PERMISSIONS = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    data class Read(val averages: WeekBurn.StepAverages, val today: Long?)

    /** Health Connect is on this phone (built in from Android 14, an app before that). */
    fun available(c: Context): Boolean =
        HealthConnectClient.getSdkStatus(c) == HealthConnectClient.SDK_AVAILABLE

    suspend fun granted(c: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
    }.getOrDefault(false)

    /** The last 28 days plus today, per day. Null when there's no permission or no Health Connect. */
    suspend fun read(c: Context, today: LocalDate, s: WeekBurn.Setup): Read? = runCatching {
        if (!available(c) || !granted(c)) return null
        val client = HealthConnectClient.getOrCreate(c)
        val start = today.minusDays(WeekBurn.STEP_DAYS.toLong()).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        val buckets = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        val byDay = buckets.associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
        Read(WeekBurn.averages(byDay, today, s), byDay[today])
    }.getOrNull()
}
