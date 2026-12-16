package de.tadris.fitness

import de.tadris.fitness.data.Workout
import de.tadris.fitness.ui.calendar.CalendarLogic
import de.tadris.fitness.ui.calendar.CalendarThresholds
import de.tadris.fitness.ui.calendar.DurationTier
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarLogicTest {

    private fun workoutOn(date: LocalDate, durationMinutes: Long, id: Long = 1L, zone: ZoneId = ZoneId.of("UTC")): Workout {
        val start = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val durationMs = durationMinutes * 60_000L
        return Workout(
            id = id,
            uuid = "uuid-$id",
            start = start,
            end = start + durationMs,
            activeDuration = durationMs,
            comment = null,
            distance = 5000.0,
            repetitions = 0,
            energy = 500_000.0,
            workoutTypeId = "cycling",
            intervalSetUsedId = -1L,
        )
    }

    @Test
    fun classifyDuration_defaultThresholdsBoundaries() {
        val defaults = CalendarThresholds(shortMaxMinutes = 30, mediumMaxMinutes = 60)

        assertEquals(DurationTier.NONE, CalendarLogic.classifyDuration(0L, defaults))
        assertEquals(DurationTier.SHORT, CalendarLogic.classifyDuration(29 * 60_000L + 59_000L, defaults))
        assertEquals(DurationTier.MEDIUM, CalendarLogic.classifyDuration(30 * 60_000L, defaults))
        assertEquals(DurationTier.MEDIUM, CalendarLogic.classifyDuration(60 * 60_000L, defaults))
        assertEquals(DurationTier.LONG, CalendarLogic.classifyDuration(60 * 60_000L + 1_000L, defaults))
    }

    @Test
    fun classifyDuration_customThresholds() {
        val custom = CalendarThresholds(shortMaxMinutes = 45, mediumMaxMinutes = 90)

        assertEquals(DurationTier.SHORT, CalendarLogic.classifyDuration(40 * 60_000L, custom))
        assertEquals(DurationTier.MEDIUM, CalendarLogic.classifyDuration(75 * 60_000L, custom))
        assertEquals(DurationTier.LONG, CalendarLogic.classifyDuration(95 * 60_000L, custom))
    }

    @Test
    fun buildMonthCells_groupsMultipleWorkoutsAndComputesTotalVsIndividualTiers() {
        val zone = ZoneId.of("UTC")
        val ym = YearMonth.of(2026, 12) // Dec 1, 2026 is Tuesday
        val day5 = LocalDate.of(2026, 12, 5)
        // Two 25-min sessions: each is SHORT (<30m), combined 50 min is MEDIUM (30–60m)
        val w1 = workoutOn(day5, 25, id = 1L, zone = zone)
        val w2 = workoutOn(day5, 25, id = 2L, zone = zone)

        val cellsMon = CalendarLogic.buildMonthCells(
            yearMonth = ym,
            workouts = listOf(w1, w2),
            today = day5,
            firstDayOfWeek = DayOfWeek.MONDAY,
            thresholds = CalendarThresholds(30, 60),
            zoneId = zone,
        )

        // Dec 1 is Tuesday -> 1 leading blank cell when week starts Monday
        assertEquals(1, CalendarLogic.firstDayOffset(ym, DayOfWeek.MONDAY))
        assertEquals(0, cellsMon.size % 7)

        val day5Cell = cellsMon.first { it.date == day5 }
        assertEquals(true, day5Cell.isToday)
        assertEquals(2, day5Cell.workouts.size)
        assertEquals(DurationTier.MEDIUM, day5Cell.totalDurationTier)
        assertEquals(listOf(DurationTier.SHORT, DurationTier.SHORT), day5Cell.workoutTiers)

        // Sunday start -> Tuesday has 2 leading blank cells (Sun, Mon)
        assertEquals(2, CalendarLogic.firstDayOffset(ym, DayOfWeek.SUNDAY))
    }
}
