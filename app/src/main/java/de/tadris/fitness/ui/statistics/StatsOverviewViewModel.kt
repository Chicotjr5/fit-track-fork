/*
 * Copyright (c) 2026 Jannis Scheibe <jannis@tadris.de>
 *
 * This file is part of FitoTrack
 *
 * FitoTrack is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     FitoTrack is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package de.tadris.fitness.ui.statistics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.tadris.fitness.Instance
import de.tadris.fitness.data.Workout
import de.tadris.fitness.data.WorkoutDao
import de.tadris.fitness.data.WorkoutType
import de.tadris.fitness.data.preferences.UserPreferences
import de.tadris.fitness.stats.aggregation.AggregationSpan
import de.tadris.fitness.util.unit.DistanceUnitUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import java.util.GregorianCalendar

data class SportMetricItem(
    val workoutType: WorkoutType,
    val value: Double,
    val formattedValue: String,
    val fraction: Float,
)

data class StatsOverviewUiState(
    val selectedSpan: AggregationSpan = AggregationSpan.MONTH,
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val referenceTimestamp: Long = 0L,
    val canShiftForward: Boolean = false,
    val workoutCount: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val totalActiveDurationMs: Long = 0L,
    val totalEnergyJoules: Double = 0.0,
    val distanceBreakdown: List<SportMetricItem> = emptyList(),
    val durationBreakdown: List<SportMetricItem> = emptyList(),
    val countBreakdown: List<SportMetricItem> = emptyList(),
)

class StatsOverviewViewModel internal constructor(
    app: Application,
    private val workoutDao: WorkoutDao,
    private val prefs: UserPreferences,
    private val distanceUnitUtilsProvider: () -> DistanceUnitUtils,
) : AndroidViewModel(app) {

    constructor(app: Application) : this(
        app = app,
        workoutDao = Instance.getInstance(app).db.workoutDao(),
        prefs = Instance.getInstance(app).userPreferences,
        distanceUnitUtilsProvider = { Instance.getInstance(app).distanceUnitUtils },
    )

    private val _selectedSpan = MutableStateFlow(
        (prefs.statisticsAggregationSpan ?: AggregationSpan.MONTH).let {
            if (it == AggregationSpan.SINGLE) AggregationSpan.MONTH else it
        }
    )

    private val _referenceTimestamp = MutableStateFlow(todayMidnight())

    val uiState: StateFlow<StatsOverviewUiState> = combine(
        workoutDao.getWorkoutsFlow(),
        _selectedSpan,
        _referenceTimestamp,
    ) { workouts, span, refMillis ->
        buildState(workouts, span, refMillis)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            StatsOverviewUiState(
                selectedSpan = _selectedSpan.value,
                referenceTimestamp = _referenceTimestamp.value,
            ),
        )

    fun setSpan(span: AggregationSpan) {
        if (span == AggregationSpan.SINGLE) return
        _selectedSpan.value = span
        prefs.statisticsAggregationSpan = span
    }

    fun shiftPeriod(delta: Int) {
        val span = _selectedSpan.value
        if (span == AggregationSpan.ALL) return
        val cal = GregorianCalendar().apply {
            timeInMillis = _referenceTimestamp.value
            firstDayOfWeek = prefs.firstDayOfWeek
        }
        when (span) {
            AggregationSpan.DAY -> cal.add(Calendar.DAY_OF_YEAR, delta)
            AggregationSpan.WEEK -> cal.add(Calendar.WEEK_OF_YEAR, delta)
            AggregationSpan.MONTH -> cal.add(Calendar.MONTH, delta)
            AggregationSpan.YEAR -> cal.add(Calendar.YEAR, delta)
            else -> return
        }
        val today = todayMidnight()
        _referenceTimestamp.value = cal.timeInMillis.coerceAtMost(today)
    }

    fun setReferenceDate(millis: Long) {
        val cal = GregorianCalendar().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        _referenceTimestamp.value = cal.timeInMillis.coerceAtMost(todayMidnight())
    }

    private fun buildState(
        workouts: List<Workout>,
        span: AggregationSpan,
        refMillis: Long,
    ): StatsOverviewUiState {
        val app = getApplication<Application>()
        val firstDayOfWeek = prefs.firstDayOfWeek
        val periodStart = normalizeStart(span, refMillis, firstDayOfWeek)
        val periodEnd = if (span == AggregationSpan.ALL) Long.MAX_VALUE else span.getAggregationEnd(periodStart)

        val currentPeriodStart = normalizeStart(span, todayMidnight(), firstDayOfWeek)
        val canShiftForward = span != AggregationSpan.ALL && periodStart < currentPeriodStart

        val inPeriod = workouts.filter { it.end != -1L && it.start >= periodStart && it.start < periodEnd }
        val byType = inPeriod.groupBy { it.workoutTypeId }
        val resolvedTypes = byType.keys.associateWith { id ->
            inPeriod.first { it.workoutTypeId == id }.getWorkoutType(app)
        }

        val distanceUtils = distanceUnitUtilsProvider()

        val distanceEntries = byType.mapNotNull { (typeId, list) ->
            val sum = list.sumOf { it.distance }
            if (sum <= 0.0) null else (resolvedTypes[typeId]!! to sum)
        }.sortedByDescending { it.second }
        val maxDist = distanceEntries.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
        val distanceBreakdown = distanceEntries.map { (type, dist) ->
            SportMetricItem(
                workoutType = type,
                value = dist,
                formattedValue = distanceUtils.getDistance(dist.toInt()),
                fraction = (dist / maxDist).toFloat().coerceIn(0.03f, 1f),
            )
        }

        val durationEntries = byType.mapNotNull { (typeId, list) ->
            val sum = list.sumOf { it.activeDuration }
            if (sum <= 0L) null else (resolvedTypes[typeId]!! to sum)
        }.sortedByDescending { it.second }
        val maxDur = durationEntries.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
        val durationBreakdown = durationEntries.map { (type, dur) ->
            SportMetricItem(
                workoutType = type,
                value = dur.toDouble(),
                formattedValue = distanceUtils.getHourMinuteTime(dur),
                fraction = (dur.toFloat() / maxDur.toFloat()).coerceIn(0.03f, 1f),
            )
        }

        val countEntries = byType.map { (typeId, list) ->
            resolvedTypes[typeId]!! to list.size
        }.sortedByDescending { it.second }
        val maxCount = countEntries.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        val countBreakdown = countEntries.map { (type, count) ->
            SportMetricItem(
                workoutType = type,
                value = count.toDouble(),
                formattedValue = count.toString(),
                fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.03f, 1f),
            )
        }

        return StatsOverviewUiState(
            selectedSpan = span,
            periodStartMillis = periodStart,
            periodEndMillis = periodEnd,
            referenceTimestamp = refMillis,
            canShiftForward = canShiftForward,
            workoutCount = inPeriod.size,
            totalDistanceMeters = inPeriod.sumOf { it.distance },
            totalActiveDurationMs = inPeriod.sumOf { it.activeDuration },
            totalEnergyJoules = inPeriod.sumOf { it.energy },
            distanceBreakdown = distanceBreakdown,
            durationBreakdown = durationBreakdown,
            countBreakdown = countBreakdown,
        )
    }

    companion object {
        val OVERVIEW_SPANS = listOf(
            AggregationSpan.DAY,
            AggregationSpan.WEEK,
            AggregationSpan.MONTH,
            AggregationSpan.YEAR,
            AggregationSpan.ALL,
        )

        fun todayMidnight(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun normalizeStart(span: AggregationSpan, timeMillis: Long, firstDayOfWeek: Int): Long {
            if (span == AggregationSpan.ALL) return 0L
            val cal = GregorianCalendar().apply {
                this.timeInMillis = timeMillis
                this.firstDayOfWeek = firstDayOfWeek
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            when (span) {
                AggregationSpan.DAY -> {}
                AggregationSpan.WEEK -> cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                AggregationSpan.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
                AggregationSpan.YEAR -> cal.set(Calendar.DAY_OF_YEAR, 1)
                else -> {}
            }
            return cal.timeInMillis
        }
    }
}
