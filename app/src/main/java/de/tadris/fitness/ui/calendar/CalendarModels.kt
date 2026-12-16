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

import de.tadris.fitness.data.Workout
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Calendar

enum class DurationTier {
    NONE,
    SHORT,
    MEDIUM,
    LONG,
}

data class CalendarThresholds(
    val shortMaxMinutes: Int = 30,
    val mediumMaxMinutes: Int = 60,
)

data class CalendarDayCell(
    val date: LocalDate?,
    val isToday: Boolean = false,
    val workouts: List<Workout> = emptyList(),
    val totalDurationTier: DurationTier = DurationTier.NONE,
    val workoutTiers: List<DurationTier> = emptyList(),
)

object CalendarLogic {

    private const val MINUTE_MS = 60_000L

    fun classifyDuration(activeDurationMs: Long, thresholds: CalendarThresholds): DurationTier {
        if (activeDurationMs <= 0L) return DurationTier.NONE
        val shortMaxMs = thresholds.shortMaxMinutes * MINUTE_MS
        val mediumMaxMs = thresholds.mediumMaxMinutes * MINUTE_MS
        return when {
            activeDurationMs < shortMaxMs -> DurationTier.SHORT
            activeDurationMs <= mediumMaxMs -> DurationTier.MEDIUM
            else -> DurationTier.LONG
        }
    }

    fun calendarFirstDayToDayOfWeek(calendarDayOfWeek: Int): DayOfWeek = when (calendarDayOfWeek) {
        Calendar.SUNDAY -> DayOfWeek.SUNDAY
        Calendar.TUESDAY -> DayOfWeek.TUESDAY
        Calendar.WEDNESDAY -> DayOfWeek.WEDNESDAY
        Calendar.THURSDAY -> DayOfWeek.THURSDAY
        Calendar.FRIDAY -> DayOfWeek.FRIDAY
        Calendar.SATURDAY -> DayOfWeek.SATURDAY
        else -> DayOfWeek.MONDAY
    }

    fun orderedWeekdays(firstDayOfWeek: DayOfWeek): List<DayOfWeek> =
        List(7) { offset -> firstDayOfWeek.plus(offset.toLong()) }

    fun firstDayOffset(yearMonth: YearMonth, firstDayOfWeek: DayOfWeek): Int {
        val firstOfMonth = yearMonth.atDay(1).dayOfWeek
        return (firstOfMonth.value - firstDayOfWeek.value + 7) % 7
    }

    fun buildMonthCells(
        yearMonth: YearMonth,
        workouts: List<Workout>,
        today: LocalDate,
        firstDayOfWeek: DayOfWeek,
        thresholds: CalendarThresholds,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarDayCell> {
        val byDate = workouts
            .filter { it.end != -1L }
            .groupBy { workout ->
                Instant.ofEpochMilli(workout.start).atZone(zoneId).toLocalDate()
            }
            .filterKeys { it.year == yearMonth.year && it.month == yearMonth.month }

        val offset = firstDayOffset(yearMonth, firstDayOfWeek)
        val totalDays = yearMonth.lengthOfMonth()
        val cells = ArrayList<CalendarDayCell>(offset + totalDays)

        repeat(offset) {
            cells.add(CalendarDayCell(date = null))
        }

        for (day in 1..totalDays) {
            val date = yearMonth.atDay(day)
            val dayWorkouts = byDate[date].orEmpty().sortedBy { it.start }
            val totalDurationMs = dayWorkouts.sumOf { it.activeDuration }
            val totalTier = if (dayWorkouts.isEmpty()) {
                DurationTier.NONE
            } else {
                classifyDuration(totalDurationMs, thresholds).let {
                    if (it == DurationTier.NONE) DurationTier.SHORT else it
                }
            }
            val individualTiers = dayWorkouts.map { w ->
                classifyDuration(w.activeDuration, thresholds).let {
                    if (it == DurationTier.NONE) DurationTier.SHORT else it
                }
            }
            cells.add(
                CalendarDayCell(
                    date = date,
                    isToday = date == today,
                    workouts = dayWorkouts,
                    totalDurationTier = totalTier,
                    workoutTiers = individualTiers,
                )
            )
        }

        // Pad trailing empty cells so the last row always has 7 columns
        val remainder = cells.size % 7
        if (remainder != 0) {
            repeat(7 - remainder) {
                cells.add(CalendarDayCell(date = null))
            }
        }

        return cells
    }
}
