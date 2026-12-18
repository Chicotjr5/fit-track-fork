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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.stats.aggregation.AggregationSpan
import de.tadris.fitness.util.Icon as WorkoutIcon
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val DAY_MS = 24 * 60 * 60 * 1000L

@Composable
fun StatsOverviewScreen() {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }
    val vm: StatsOverviewViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OverviewPeriodChipRow(
            selected = state.selectedSpan,
            onSelect = { vm.setSpan(it) },
        )

        if (state.selectedSpan != AggregationSpan.ALL) {
            OverviewTimeNavigationRow(
                span = state.selectedSpan,
                periodStartMillis = state.periodStartMillis,
                canShiftForward = state.canShiftForward,
                onShift = { vm.shiftPeriod(it) },
                onSetDate = { vm.setReferenceDate(it) },
            )
        }

        if (state.workoutCount == 0) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.statsNoWorkoutsInPeriod),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                )
            }
        } else {
            OverviewSummaryCard(
                distanceText = instance.distanceUnitUtils.getDistance(state.totalDistanceMeters.toInt()),
                durationText = instance.distanceUnitUtils.getHourMinuteTime(state.totalActiveDurationMs),
                workoutCount = state.workoutCount,
                energyText = instance.energyUnitUtils.getEnergy(state.totalEnergyJoules),
            )

            if (state.distanceBreakdown.isNotEmpty()) {
                SportBreakdownCard(
                    title = stringResource(R.string.workoutDistance),
                    items = state.distanceBreakdown,
                )
            }

            if (state.durationBreakdown.isNotEmpty()) {
                SportBreakdownCard(
                    title = stringResource(R.string.workoutDuration),
                    items = state.durationBreakdown,
                )
            }

            if (state.countBreakdown.isNotEmpty()) {
                SportBreakdownCard(
                    title = stringResource(R.string.workoutCount),
                    items = state.countBreakdown,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OverviewPeriodChipRow(
    selected: AggregationSpan,
    onSelect: (AggregationSpan) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatsOverviewViewModel.OVERVIEW_SPANS.forEach { span ->
            val label = if (span == AggregationSpan.ALL) {
                stringResource(R.string.statsAllPeriod)
            } else {
                stringResource(span.title)
            }
            FilterChip(
                selected = selected == span,
                onClick = { onSelect(span) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun OverviewTimeNavigationRow(
    span: AggregationSpan,
    periodStartMillis: Long,
    canShiftForward: Boolean,
    onShift: (Int) -> Unit,
    onSetDate: (Long) -> Unit,
) {
    val context = LocalContext.current
    val dateTimeUtils = remember { Instance.getInstance(context).userDateTimeUtils }
    val todayStr = stringResource(R.string.today)
    val yesterdayStr = stringResource(R.string.yesterday)
    val weekLabelTemplate = stringResource(R.string.weekNumberLabel)
    val todayMidnight = remember { StatsOverviewViewModel.todayMidnight() }

    val label = remember(span, periodStartMillis) {
        when (span) {
            AggregationSpan.DAY -> when (periodStartMillis) {
                todayMidnight -> todayStr
                todayMidnight - DAY_MS -> yesterdayStr
                else -> dateTimeUtils.formatDate(Date(periodStartMillis))
            }
            AggregationSpan.WEEK -> {
                val cal = Calendar.getInstance().apply { timeInMillis = periodStartMillis + 3 * DAY_MS }
                String.format(weekLabelTemplate, cal.get(Calendar.WEEK_OF_YEAR))
            }
            AggregationSpan.MONTH -> {
                val cal = Calendar.getInstance().apply { timeInMillis = periodStartMillis }
                val month = cal.get(Calendar.MONTH)
                val year = cal.get(Calendar.YEAR)
                val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                val symbols = DateFormatSymbols.getInstance(Locale.getDefault())
                val raw = if (year == currentYear) symbols.months[month] else "${symbols.shortMonths[month]} $year"
                raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
            AggregationSpan.YEAR -> {
                Calendar.getInstance().apply { timeInMillis = periodStartMillis }.get(Calendar.YEAR).toString()
            }
            else -> ""
        }
    }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showYearPicker by rememberSaveable { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onShift(-1) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        }
        Text(
            text = label,
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.small)
                .clickable {
                    if (span == AggregationSpan.YEAR) showYearPicker = true
                    else showDatePicker = true
                }
                .padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(onClick = { onShift(+1) }, enabled = canShiftForward) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }

    if (showDatePicker) {
        val todayUtcMillis = remember {
            LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val initialUtcMillis = remember(periodStartMillis) {
            Instant.ofEpochMilli(periodStartMillis)
                .atZone(ZoneId.systemDefault()).toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= todayUtcMillis
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        val localMidnight = Instant.ofEpochMilli(utcMillis)
                            .atZone(ZoneOffset.UTC).toLocalDate()
                            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        onSetDate(localMidnight)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showYearPicker) {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val selectedYear = remember(periodStartMillis) {
            Calendar.getInstance().apply { timeInMillis = periodStartMillis }.get(Calendar.YEAR)
        }
        OverviewYearPickerDialog(
            selectedYear = selectedYear,
            yearRange = (currentYear - 15)..currentYear,
            onYearSelected = { year ->
                val c = Calendar.getInstance()
                c.set(year, Calendar.JANUARY, 1, 0, 0, 0)
                c.set(Calendar.MILLISECOND, 0)
                onSetDate(c.timeInMillis)
                showYearPicker = false
            },
            onDismiss = { showYearPicker = false },
        )
    }
}

@Composable
private fun OverviewYearPickerDialog(
    selectedYear: Int,
    yearRange: IntRange,
    onYearSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val years = remember(yearRange) { yearRange.toList().reversed() }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedYear) {
        val index = years.indexOf(selectedYear)
        if (index >= 0) listState.scrollToItem(index)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.selectYear)) },
        text = {
            LazyColumn(state = listState) {
                items(years, key = { it }, contentType = { "year_item" }) { year ->
                    Text(
                        text = year.toString(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onYearSelected(year) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (year == selectedYear) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun OverviewSummaryCard(
    distanceText: String,
    durationText: String,
    workoutCount: Int,
    energyText: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.statsSummaryTitle).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryKpiItem(
                    label = stringResource(R.string.workoutDistance),
                    value = distanceText,
                    modifier = Modifier.weight(1f),
                )
                SummaryKpiItem(
                    label = stringResource(R.string.workoutDuration),
                    value = durationText,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryKpiItem(
                    label = stringResource(R.string.workoutCount),
                    value = workoutCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryKpiItem(
                    label = stringResource(R.string.workoutBurnedEnergy),
                    value = energyText,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryKpiItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SportBreakdownCard(
    title: String,
    items: List<SportMetricItem>,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            items.forEach { item ->
                SportBreakdownRow(item = item)
            }
        }
    }
}

@Composable
private fun SportBreakdownRow(item: SportMetricItem) {
    val animatedFractionState = animateFloatAsState(
        targetValue = item.fraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "breakdownBar",
    )
    val sportColor = Color(item.workoutType.color)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = sportColor,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(WorkoutIcon.getIcon(item.workoutType.icon)),
                    contentDescription = item.workoutType.title,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.workoutType.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.formattedValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .drawBehind {
                        val fraction = animatedFractionState.value.coerceIn(0f, 1f)
                        if (fraction > 0f) {
                            val corner = 4.dp.toPx()
                            drawRoundRect(
                                color = sportColor,
                                size = size.copy(width = size.width * fraction),
                                cornerRadius = CornerRadius(corner, corner),
                            )
                        }
                    },
            )
        }
    }
}
