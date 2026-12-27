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

package de.tadris.fitness.ui.globalmap

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.data.Workout
import de.tadris.fitness.ui.calendar.CalendarLogic
import de.tadris.fitness.ui.calendar.durationTierColor
import de.tadris.fitness.ui.calendar.isDarkThemeActive
import de.tadris.fitness.ui.map.MapManager
import de.tadris.fitness.ui.theme.multiRouteColors
import de.tadris.fitness.util.Icon as WorkoutIcon
import kotlinx.coroutines.launch
import org.mapsforge.core.model.MapPosition
import org.mapsforge.core.util.LatLongUtils
import org.mapsforge.map.android.view.MapView
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

private class GlobalMapHolder {
    var layer: MultiTrackMapLayer? = null
    var lastFitVersion: Int = -1
    var lastTracks: List<GlobalMapTrack>? = null
    var lastSelectedIds: List<Long>? = null
    var lastPrimaryColorArgb: Int = 0
    var lastColoringMode: GlobalMapColoringMode? = null
    var lastTrackStyle: String? = null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalMapScreen(
    pendingWorkoutId: Long?,
    onConsumePendingWorkoutId: () -> Unit,
    onWorkoutClick: (Long) -> Unit,
    onSettings: () -> Unit,
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
) {
    val vm: GlobalMapViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isDark = isDarkThemeActive()
    val coroutineScope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.refreshPreferences()
        }
    }

    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    LaunchedEffect(pendingWorkoutId, state.isLoading) {
        if (pendingWorkoutId != null && !state.isLoading) {
            vm.focusExternalWorkout(pendingWorkoutId)
            onConsumePendingWorkoutId()
            sheetState.partialExpand()
        }
    }

    var noticeDismissed by rememberSaveable(state.selectedMonth, state.selectedWorkoutTypeId) {
        mutableStateOf(false)
    }
    var showColoringMenu by rememberSaveable { mutableStateOf(false) }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 76.dp,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.globalMapTitle)) },
                actions = {
                    if (state.filteredWorkouts.isNotEmpty()) {
                        IconButton(onClick = { vm.requestFitVisible() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_center_focus),
                                contentDescription = stringResource(R.string.mapFitAll),
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showColoringMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.selectColoring),
                            )
                        }
                        DropdownMenu(
                            expanded = showColoringMenu,
                            onDismissRequest = { showColoringMenu = false },
                        ) {
                            GlobalMapColoringMenuItem(
                                label = stringResource(R.string.auto),
                                selected = state.coloringMode == GlobalMapColoringMode.AUTO,
                                onClick = {
                                    vm.setColoringMode(GlobalMapColoringMode.AUTO)
                                    showColoringMenu = false
                                },
                            )
                            GlobalMapColoringMenuItem(
                                label = stringResource(R.string.noColoring),
                                selected = state.coloringMode == GlobalMapColoringMode.NONE,
                                onClick = {
                                    vm.setColoringMode(GlobalMapColoringMode.NONE)
                                    showColoringMenu = false
                                },
                            )
                            GlobalMapColoringMenuItem(
                                label = stringResource(R.string.workoutSpeed),
                                selected = state.coloringMode == GlobalMapColoringMode.SPEED,
                                onClick = {
                                    vm.setColoringMode(GlobalMapColoringMode.SPEED)
                                    showColoringMenu = false
                                },
                            )
                            GlobalMapColoringMenuItem(
                                label = stringResource(R.string.height),
                                selected = state.coloringMode == GlobalMapColoringMode.HEIGHT,
                                onClick = {
                                    vm.setColoringMode(GlobalMapColoringMode.HEIGHT)
                                    showColoringMenu = false
                                },
                            )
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
        sheetContent = {
            RoutesSheetContent(
                state = state,
                isDark = isDark,
                onFocusSingle = { id ->
                    vm.focusSingleWorkout(id)
                    coroutineScope.launch { sheetState.partialExpand() }
                },
                onToggleSelect = { id -> vm.toggleWorkoutSelection(id) },
                onClearSelection = { vm.clearSelection() },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!state.isLoading && state.allGpsWorkouts.isEmpty()) {
                EmptyMapState(modifier = Modifier.align(Alignment.Center))
            } else {
                val filteredTracks = remember(state.filteredWorkouts, state.tracksByWorkoutId) {
                    state.filteredWorkouts.mapNotNull { state.tracksByWorkoutId[it.id] }
                }

                GlobalMapCanvas(
                    tracks = filteredTracks,
                    selectedIds = state.selectedWorkoutIds,
                    coloringMode = state.coloringMode,
                    trackStyle = state.trackStyle,
                    fitRequestVersion = state.fitRequestVersion,
                    onTrackTapped = { id -> vm.focusSingleWorkout(id) },
                    onEmptyTapped = { vm.clearSelection() },
                    modifier = Modifier.fillMaxSize(),
                )

                // Top floating filter chips + optional missing GPS notice
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(contentWindowInsets.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MapFilterStrip(
                        state = state,
                        onSelectMonth = { vm.setMonthFilter(it) },
                        onSelectSport = { vm.setSportFilter(it) },
                        onShowAll = { vm.clearSelection() },
                    )

                    if (!noticeDismissed && state.missingGpsCount > 0) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                            tonalElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.mapMissingGpsNotice, state.missingGpsCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { noticeDismissed = true },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Loading overlay
                if (state.isLoading) {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                        tonalElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(R.string.mapLoadingRoutes),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                // Floating selected workout(s) card
                AnimatedVisibility(
                    visible = state.selectedWorkouts.isNotEmpty(),
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    if (state.selectedWorkouts.size == 1) {
                        val selected = state.selectedWorkouts.first()
                        SingleSelectedRouteCard(
                            workout = selected,
                            maxSpeedMetersPerSec = state.tracksByWorkoutId[selected.id]?.maxSpeed?.toDouble(),
                            onViewDetails = { onWorkoutClick(selected.id) },
                            onClose = { vm.clearSelection() },
                        )
                    } else if (state.selectedWorkouts.size > 1) {
                        MultiSelectedRoutesCard(
                            workouts = state.selectedWorkouts,
                            onShowAll = { vm.clearSelection() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalMapColoringMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun GlobalMapCanvas(
    tracks: List<GlobalMapTrack>,
    selectedIds: List<Long>,
    coloringMode: GlobalMapColoringMode,
    trackStyle: String,
    fitRequestVersion: Int,
    onTrackTapped: (Long) -> Unit,
    onEmptyTapped: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalActivity.current ?: return
    val primaryColorArgb = MaterialTheme.colorScheme.primary.toArgb()
    val holder = remember { GlobalMapHolder() }

    AndroidView(
        factory = {
            val mapView = MapManager(activity).setupMap()
            val layer = MultiTrackMapLayer(
                onTrackTapped = { id -> activity.runOnUiThread { onTrackTapped(id) } },
                onEmptyTapped = { activity.runOnUiThread { onEmptyTapped() } },
            )
            holder.layer = layer
            mapView.addLayer(layer)
            mapView
        },
        update = { mapView ->
            val layer = holder.layer ?: return@AndroidView
            val stateChanged = holder.lastTracks !== tracks ||
                holder.lastSelectedIds !== selectedIds ||
                holder.lastPrimaryColorArgb != primaryColorArgb ||
                holder.lastColoringMode != coloringMode ||
                holder.lastTrackStyle != trackStyle
            if (stateChanged) {
                holder.lastTracks = tracks
                holder.lastSelectedIds = selectedIds
                holder.lastPrimaryColorArgb = primaryColorArgb
                holder.lastColoringMode = coloringMode
                holder.lastTrackStyle = trackStyle
                layer.updateState(
                    tracks = tracks,
                    selectedIds = selectedIds,
                    primaryColorArgb = primaryColorArgb,
                    coloringMode = coloringMode,
                    trackStyle = trackStyle,
                )
            }
            if (holder.lastFitVersion != fitRequestVersion && tracks.isNotEmpty()) {
                holder.lastFitVersion = fitRequestVersion
                fitMapToLayerBounds(mapView, layer)
            }
        },
        onRelease = { mapView ->
            mapView.destroyAll()
        },
        modifier = modifier.clipToBounds(),
    )
}

private fun fitMapToLayerBounds(mapView: MapView, layer: MultiTrackMapLayer) {
    val bounds = layer.computeVisibleBoundingBox() ?: return
    val applyFit = Runnable {
        val dim = mapView.dimension
        if (dim != null && dim.width > 0 && dim.height > 0) {
            val rawZoom = LatLongUtils.zoomForBounds(dim, bounds, mapView.model.displayModel.tileSize)
            val minZ = mapView.model.mapViewPosition.zoomLevelMin.toInt()
            val maxZ = mapView.model.mapViewPosition.zoomLevelMax.toInt().coerceAtMost(18)
            val clampedZoom = rawZoom.toInt().coerceIn(minZ, maxZ).toByte()
            mapView.model.mapViewPosition.mapPosition = MapPosition(bounds.centerPoint, clampedZoom)
        }
    }
    if (mapView.dimension != null && mapView.dimension.width > 0 && mapView.dimension.height > 0) {
        mapView.post(applyFit)
    } else {
        mapView.postDelayed(applyFit, 350L)
    }
}

@Composable
private fun MapFilterStrip(
    state: GlobalMapUiState,
    onSelectMonth: (YearMonth?) -> Unit,
    onSelectSport: (String?) -> Unit,
    onShowAll: () -> Unit,
) {
    var monthMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var sportMenuExpanded by rememberSaveable { mutableStateOf(false) }

    val monthLabel = state.selectedMonth?.let { formatYearMonth(it) }
        ?: stringResource(R.string.mapAllMonths)
    val sportLabel = state.selectedWorkoutTypeId?.let { id ->
        state.availableSportTypes.firstOrNull { it.id == id }?.title
    } ?: stringResource(R.string.mapAllSports)

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "month_filter") {
            Box {
                FilterChip(
                    selected = state.selectedMonth != null,
                    onClick = { monthMenuExpanded = true },
                    label = { Text(monthLabel, maxLines = 1) },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    colors = chipColors,
                )
                DropdownMenu(
                    expanded = monthMenuExpanded,
                    onDismissRequest = { monthMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mapAllMonths)) },
                        onClick = {
                            onSelectMonth(null)
                            monthMenuExpanded = false
                        },
                    )
                    state.availableMonths.forEach { ym ->
                        DropdownMenuItem(
                            text = { Text(formatYearMonth(ym)) },
                            onClick = {
                                onSelectMonth(ym)
                                monthMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }

        item(key = "sport_filter") {
            Box {
                FilterChip(
                    selected = state.selectedWorkoutTypeId != null,
                    onClick = { sportMenuExpanded = true },
                    label = { Text(sportLabel, maxLines = 1) },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    colors = chipColors,
                )
                DropdownMenu(
                    expanded = sportMenuExpanded,
                    onDismissRequest = { sportMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mapAllSports)) },
                        onClick = {
                            onSelectSport(null)
                            sportMenuExpanded = false
                        },
                    )
                    state.availableSportTypes.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.title) },
                            onClick = {
                                onSelectSport(type.id)
                                sportMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }

        if (state.selectedWorkoutIds.isNotEmpty()) {
            item(key = "show_all") {
                FilterChip(
                    selected = true,
                    onClick = onShowAll,
                    label = { Text(stringResource(R.string.mapShowAll)) },
                )
            }
        }
    }
}

@Composable
private fun SingleSelectedRouteCard(
    workout: Workout,
    maxSpeedMetersPerSec: Double?,
    onViewDetails: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }
    val workoutType = remember(workout.workoutTypeId) { workout.getWorkoutType(context) }

    val dateText = remember(workout.start) {
        instance.userDateTimeUtils.formatDateTime(Date(workout.start))
    }
    val distanceText = instance.distanceUnitUtils.getDistance(workout.distance.toInt())
    val durationText = instance.distanceUnitUtils.getHourMinuteTime(workout.activeDuration)
    val avgSpeedText = if (workout.distance > 0.0 && workout.activeDuration > 0L) {
        instance.distanceUnitUtils.getSpeed(workout.averageSpeedActive)
    } else "—"
    val maxSpeedOrEnergyLabel = if (maxSpeedMetersPerSec != null && maxSpeedMetersPerSec > 0.0) {
        stringResource(R.string.mapMaxSpeed)
    } else {
        stringResource(R.string.workoutBurnedEnergy)
    }
    val maxSpeedOrEnergyVal = if (maxSpeedMetersPerSec != null && maxSpeedMetersPerSec > 0.0) {
        instance.distanceUnitUtils.getSpeed(maxSpeedMetersPerSec)
    } else {
        instance.energyUnitUtils.getEnergy(workout.energy)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(26.dp),
                    shape = CircleShape,
                    color = Color(workoutType.color),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(WorkoutIcon.getIcon(workoutType.icon)),
                            contentDescription = workoutType.title,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workoutType.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = onViewDetails,
                    modifier = Modifier.height(28.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.mapViewDetails), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.mapCloseSelection),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapMetricItem(stringResource(R.string.workoutDistance), distanceText, Modifier.weight(1f))
                MapMetricItem(stringResource(R.string.workoutDuration), durationText, Modifier.weight(1f))
                MapMetricItem(stringResource(R.string.mapAvgSpeed), avgSpeedText, Modifier.weight(1f))
                MapMetricItem(maxSpeedOrEnergyLabel, maxSpeedOrEnergyVal, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MultiSelectedRoutesCard(
    workouts: List<Workout>,
    onShowAll: () -> Unit,
) {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }

    val totalDistance = workouts.sumOf { it.distance }
    val totalDuration = workouts.sumOf { it.activeDuration }
    val totalEnergy = workouts.sumOf { it.energy }
    val weightedAvgSpeed = if (totalDuration > 0L) totalDistance / (totalDuration / 1000.0) else 0.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mapRoutesSelected, workouts.size),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(
                    onClick = onShowAll,
                    modifier = Modifier.height(28.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.mapShowAll), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapMetricItem(
                    stringResource(R.string.workoutDistance),
                    instance.distanceUnitUtils.getDistance(totalDistance.toInt()),
                    Modifier.weight(1f),
                )
                MapMetricItem(
                    stringResource(R.string.workoutDuration),
                    instance.distanceUnitUtils.getHourMinuteTime(totalDuration),
                    Modifier.weight(1f),
                )
                MapMetricItem(
                    stringResource(R.string.mapAvgSpeed),
                    instance.distanceUnitUtils.getSpeed(weightedAvgSpeed),
                    Modifier.weight(1f),
                )
                MapMetricItem(
                    stringResource(R.string.workoutBurnedEnergy),
                    instance.energyUnitUtils.getEnergy(totalEnergy),
                    Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MapMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RoutesSheetContent(
    state: GlobalMapUiState,
    isDark: Boolean,
    onFocusSingle: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onClearSelection: () -> Unit,
) {
    val context = LocalContext.current
    val instance = remember { Instance.getInstance(context) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.mapRoutesHeader),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = state.filteredWorkouts.size.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (state.selectedWorkoutIds.isNotEmpty()) {
                TextButton(onClick = onClearSelection) {
                    Text(stringResource(R.string.mapShowAll))
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

        val selectedIndexMap = remember(state.selectedWorkoutIds) {
            state.selectedWorkoutIds.withIndex().associate { (i, id) -> id to i }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(
                items = state.filteredWorkouts,
                key = { it.id },
                contentType = { "route_item" },
            ) { workout ->
                val selectedIdx = selectedIndexMap[workout.id] ?: -1
                val isSelected = selectedIdx >= 0
                val dotColor = if (state.selectedWorkoutIds.size > 1 && isSelected) {
                    multiRouteColors[selectedIdx % multiRouteColors.size]
                } else {
                    val tier = CalendarLogic.classifyDuration(workout.activeDuration, state.thresholds)
                    durationTierColor(tier, isDark)
                }
                val workoutType = remember(workout.workoutTypeId) { workout.getWorkoutType(context) }
                val dateText = remember(workout.start) {
                    instance.userDateTimeUtils.formatDate(Date(workout.start))
                }
                val distText = instance.distanceUnitUtils.getDistance(workout.distance.toInt())
                val durText = instance.distanceUnitUtils.getHourMinuteTime(workout.activeDuration)

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFocusSingle(workout.id) }
                            .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelect(workout.id) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = dateText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = workoutType.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = distText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = durText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMapState(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_map),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = stringResource(R.string.mapNoGpsWorkoutsTitle),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.mapNoGpsWorkoutsDesc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatYearMonth(ym: YearMonth): String {
    val monthName = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        .replace(".", "")
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    return "$monthName ${ym.year}"
}
