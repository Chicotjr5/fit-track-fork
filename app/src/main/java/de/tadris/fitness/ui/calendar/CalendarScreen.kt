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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.data.Workout
import de.tadris.fitness.ui.theme.calendarLongDark
import de.tadris.fitness.ui.theme.calendarLongLight
import de.tadris.fitness.ui.theme.calendarMediumDark
import de.tadris.fitness.ui.theme.calendarMediumLight
import de.tadris.fitness.ui.theme.calendarShortDark
import de.tadris.fitness.ui.theme.calendarShortLight
import de.tadris.fitness.util.Icon as WorkoutIcon
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    onWorkoutClick: (Workout) -> Unit,
    onViewOnMap: (Long) -> Unit,
    onSettings: () -> Unit,
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
) {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }
    val vm: CalendarViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.refreshPreferences()
        }
    }

    val isDark = isDarkThemeActive()
    val todayMonth = remember { YearMonth.now() }

    Scaffold(
        contentWindowInsets = contentWindowInsets,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calendarTitle)) },
                actions = {
                    if (state.currentMonth != todayMonth) {
                        TextButton(onClick = { vm.jumpToToday() }) {
                            Text(stringResource(R.string.calendarToday))
                        }
                    }
                    IconButton(onClick = onSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CalendarMonthHeader(
                        yearMonth = state.currentMonth,
                        workoutCount = state.monthlyWorkoutCount,
                        totalDurationText = instance.distanceUnitUtils.getHourMinuteTime(state.monthlyActiveDurationMs),
                        onPrevious = { vm.previousMonth() },
                        onNext = { vm.nextMonth() },
                    )

                    val weekdays = remember(state.firstDayOfWeek) {
                        CalendarLogic.orderedWeekdays(state.firstDayOfWeek)
                    }
                    val currentLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekdays.forEach { dayOfWeek ->
                            Text(
                                text = dayOfWeek.getDisplayName(TextStyle.SHORT, currentLocale)
                                    .replace(".", "")
                                    .uppercase(currentLocale),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val rows = remember(state.cells) { state.cells.chunked(7) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                week.forEach { cell ->
                                    CalendarDayTile(
                                        cell = cell,
                                        isSelected = cell.date != null && cell.date == state.selectedDate,
                                        isDark = isDark,
                                        onClick = { cell.date?.let { vm.selectDate(it) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

                    CalendarLegend(
                        thresholds = state.thresholds,
                        isDark = isDark,
                    )
                }
            }

            AnimatedVisibility(
                visible = state.selectedDate != null && state.selectedDayWorkouts.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val date = state.selectedDate
                if (date != null && state.selectedDayWorkouts.isNotEmpty()) {
                    SelectedDayDetailsCard(
                        date = date,
                        workouts = state.selectedDayWorkouts,
                        workoutIdsWithRoute = state.workoutIdsWithRoute,
                        onWorkoutClick = onWorkoutClick,
                        onViewOnMap = onViewOnMap,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CalendarMonthHeader(
    yearMonth: YearMonth,
    workoutCount: Int,
    totalDurationText: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val monthTitle = remember(yearMonth) {
        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        "$monthName ${yearMonth.year}"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (workoutCount > 0) {
                    stringResource(R.string.calendarMonthlySummary, workoutCount, totalDurationText)
                } else {
                    stringResource(R.string.calendarNoWorkoutsMonth)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun CalendarDayTile(
    cell: CalendarDayCell,
    isSelected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cell.date == null) {
        Spacer(modifier = modifier.aspectRatio(1f))
        return
    }

    val hasWorkouts = cell.workouts.isNotEmpty()
    val tierColor = durationTierColor(cell.totalDurationTier, isDark)
    val shape = RoundedCornerShape(8.dp)

    val bgColor = if (hasWorkouts) {
        tierColor.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
    }

    val borderStroke = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        cell.isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface)
        hasWorkouts -> BorderStroke(1.dp, tierColor.copy(alpha = 0.42f))
        else -> null
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(bgColor)
            .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
            .then(if (hasWorkouts) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (cell.isToday || hasWorkouts) FontWeight.Bold else FontWeight.Normal,
                color = if (hasWorkouts || cell.isToday) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!hasWorkouts) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                } else {
                    cell.workoutTiers.take(4).forEach { tier ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(durationTierColor(tier, isDark)),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegend(
    thresholds: CalendarThresholds,
    isDark: Boolean,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LegendChip(
            color = MaterialTheme.colorScheme.outlineVariant,
            label = stringResource(R.string.calendarNoSession),
        )
        LegendChip(
            color = durationTierColor(DurationTier.SHORT, isDark),
            label = stringResource(R.string.calendarShort, thresholds.shortMaxMinutes),
        )
        LegendChip(
            color = durationTierColor(DurationTier.MEDIUM, isDark),
            label = stringResource(R.string.calendarMedium, thresholds.shortMaxMinutes, thresholds.mediumMaxMinutes),
        )
        LegendChip(
            color = durationTierColor(DurationTier.LONG, isDark),
            label = stringResource(R.string.calendarLong, thresholds.mediumMaxMinutes),
        )
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SelectedDayDetailsCard(
    date: LocalDate,
    workouts: List<Workout>,
    workoutIdsWithRoute: Set<Long>,
    onWorkoutClick: (Workout) -> Unit,
    onViewOnMap: (Long) -> Unit,
) {
    val dateHeader = remember(date) {
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dateHeader,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (workouts.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.calendarSessionsCount, workouts.size),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            workouts.forEachIndexed { index, workout ->
                if (index > 0) {
                    HorizontalDivider()
                }
                CalendarWorkoutItem(
                    workout = workout,
                    hasRoute = workout.id in workoutIdsWithRoute,
                    onClick = { onWorkoutClick(workout) },
                    onViewOnMap = { onViewOnMap(workout.id) },
                )
            }
        }
    }
}

@Composable
private fun CalendarWorkoutItem(
    workout: Workout,
    hasRoute: Boolean,
    onClick: () -> Unit,
    onViewOnMap: () -> Unit,
) {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }
    val workoutType = remember(workout.workoutTypeId) { workout.getWorkoutType(context) }
    val resources = LocalResources.current

    val timeText = remember(workout.start) {
        instance.userDateTimeUtils.formatTime(Date(workout.start))
    }
    val durationText = instance.distanceUnitUtils.getHourMinuteTime(workout.activeDuration)
    val distanceOrRepsLabel = if (workout.distance == 0.0 && workout.repetitions > 0) {
        stringResource(R.string.workoutRepetitions)
    } else {
        stringResource(R.string.workoutDistance)
    }
    val distanceOrRepsValue = if (workout.distance == 0.0 && workout.repetitions > 0) {
        "${workout.repetitions} ${resources.getQuantityString(workoutType.repeatingExerciseNameOrDefault, workout.repetitions)}"
    } else {
        instance.distanceUnitUtils.getDistance(workout.distance.toInt())
    }
    val speedText = if (workout.distance > 0.0 && workout.activeDuration > 0L) {
        instance.distanceUnitUtils.getSpeed(workout.averageSpeedActive)
    } else {
        "—"
    }
    val energyText = instance.energyUnitUtils.getEnergy(workout.energy)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardDefaults.shape)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = Color(workoutType.color),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(WorkoutIcon.getIcon(workoutType.icon)),
                        contentDescription = workoutType.title,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workoutType.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasRoute) {
                FilledTonalButton(
                    onClick = onViewOnMap,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_map),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.calendarViewOnMap),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DetailMetricCell(
                label = stringResource(R.string.workoutDuration),
                value = durationText,
                modifier = Modifier.weight(1f),
            )
            DetailMetricCell(
                label = distanceOrRepsLabel,
                value = distanceOrRepsValue,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DetailMetricCell(
                label = stringResource(R.string.mapAvgSpeed),
                value = speedText,
                modifier = Modifier.weight(1f),
            )
            DetailMetricCell(
                label = stringResource(R.string.workoutBurnedEnergy),
                value = energyText,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DetailMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun isDarkThemeActive(): Boolean {
    val context = LocalContext.current
    val themeSetting = remember { Instance.getInstance(context).userPreferences.themeSetting }
    return when (themeSetting) {
        "1" -> true
        "2" -> false
        else -> isSystemInDarkTheme()
    }
}

internal fun durationTierColor(tier: DurationTier, isDark: Boolean): Color = when (tier) {
    DurationTier.SHORT -> if (isDark) calendarShortDark else calendarShortLight
    DurationTier.MEDIUM -> if (isDark) calendarMediumDark else calendarMediumLight
    DurationTier.LONG -> if (isDark) calendarLongDark else calendarLongLight
    DurationTier.NONE -> Color.Transparent
}
