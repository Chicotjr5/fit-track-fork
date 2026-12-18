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

package de.tadris.fitness.ui.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.tadris.fitness.Instance
import de.tadris.fitness.data.Workout
import de.tadris.fitness.data.WorkoutDao
import de.tadris.fitness.data.preferences.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val thresholds: CalendarThresholds = CalendarThresholds(),
    val cells: List<CalendarDayCell> = emptyList(),
    val selectedDate: LocalDate? = null,
    val selectedDayWorkouts: List<Workout> = emptyList(),
    val workoutIdsWithRoute: Set<Long> = emptySet(),
    val monthlyWorkoutCount: Int = 0,
    val monthlyActiveDurationMs: Long = 0L,
)

class CalendarViewModel internal constructor(
    app: Application,
    private val workoutDao: WorkoutDao,
    private val prefs: UserPreferences,
) : AndroidViewModel(app) {

    constructor(app: Application) : this(
        app = app,
        workoutDao = Instance.getInstance(app).db.workoutDao(),
        prefs = Instance.getInstance(app).userPreferences,
    )

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    private val _selectedDate = MutableStateFlow<LocalDate?>(null)
    private val _thresholds = MutableStateFlow(readThresholds())
    private val _firstDayOfWeek = MutableStateFlow(readFirstDayOfWeek())

    val uiState: StateFlow<CalendarUiState> = combine(
        workoutDao.getWorkoutsFlow(),
        workoutDao.getWorkoutIdsWithRouteFlow(),
        _currentMonth,
        _selectedDate,
        combine(_thresholds, _firstDayOfWeek) { t, f -> t to f },
    ) { workouts, routeIds, month, selected, (thresholds, firstDay) ->
        val today = LocalDate.now()
        val cells = CalendarLogic.buildMonthCells(
            yearMonth = month,
            workouts = workouts,
            today = today,
            firstDayOfWeek = firstDay,
            thresholds = thresholds,
        )
        val monthWorkouts = cells.flatMap { it.workouts }
        val validSelected = selected?.takeIf { date ->
            cells.any { it.date == date && it.workouts.isNotEmpty() }
        }
        val selectedDayWorkouts = if (validSelected != null) {
            cells.firstOrNull { it.date == validSelected }?.workouts.orEmpty()
        } else {
            emptyList()
        }
        CalendarUiState(
            currentMonth = month,
            firstDayOfWeek = firstDay,
            thresholds = thresholds,
            cells = cells,
            selectedDate = validSelected,
            selectedDayWorkouts = selectedDayWorkouts,
            workoutIdsWithRoute = routeIds.toSet(),
            monthlyWorkoutCount = monthWorkouts.size,
            monthlyActiveDurationMs = monthWorkouts.sumOf { it.activeDuration },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CalendarUiState(
                currentMonth = _currentMonth.value,
                firstDayOfWeek = _firstDayOfWeek.value,
                thresholds = _thresholds.value,
            ),
        )

    fun refreshPreferences() {
        _thresholds.value = readThresholds()
        _firstDayOfWeek.value = readFirstDayOfWeek()
    }

    fun previousMonth() {
        _selectedDate.value = null
        _currentMonth.value = _currentMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedDate.value = null
        _currentMonth.value = _currentMonth.value.plusMonths(1)
    }

    fun jumpToToday() {
        _selectedDate.value = null
        _currentMonth.value = YearMonth.now()
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = if (_selectedDate.value == date) null else date
    }

    private fun readThresholds(): CalendarThresholds {
        val shortMax = prefs.calendarShortMaxMinutes.coerceIn(5, 120)
        val mediumMax = prefs.calendarMediumMaxMinutes.coerceIn(shortMax + 5, 300)
        return CalendarThresholds(shortMax, mediumMax)
    }

    private fun readFirstDayOfWeek(): DayOfWeek =
        CalendarLogic.calendarFirstDayToDayOfWeek(prefs.firstDayOfWeek)
}
