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

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.tadris.fitness.Instance
import de.tadris.fitness.data.Workout
import de.tadris.fitness.data.WorkoutDao
import de.tadris.fitness.data.WorkoutType
import de.tadris.fitness.data.preferences.UserPreferences
import de.tadris.fitness.ui.calendar.CalendarThresholds
import de.tadris.fitness.util.TrackSimplifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

enum class GlobalMapColoringMode {
    AUTO,
    NONE,
    SPEED,
    HEIGHT,
}

data class GlobalMapTrack(
    val workoutId: Long,
    val latitudes: DoubleArray,
    val longitudes: DoubleArray,
    val speeds: FloatArray,
    val elevations: FloatArray,
    val minSpeed: Float,
    val maxSpeed: Float,
    val minElevation: Float,
    val maxElevation: Float,
    val hitTestPoints: List<LatLong>,
    val boundingBox: BoundingBox,
)

data class GlobalMapUiState(
    val isLoading: Boolean = true,
    val allGpsWorkouts: List<Workout> = emptyList(),
    val filteredWorkouts: List<Workout> = emptyList(),
    val missingGpsCount: Int = 0,
    val availableMonths: List<YearMonth> = emptyList(),
    val availableSportTypes: List<WorkoutType> = emptyList(),
    val selectedMonth: YearMonth? = null,
    val selectedWorkoutTypeId: String? = null,
    val selectedWorkoutIds: List<Long> = emptyList(),
    val selectedWorkouts: List<Workout> = emptyList(),
    val tracksByWorkoutId: Map<Long, GlobalMapTrack> = emptyMap(),
    val coloringMode: GlobalMapColoringMode = GlobalMapColoringMode.NONE,
    val trackStyle: String = "purple_rain",
    val thresholds: CalendarThresholds = CalendarThresholds(),
    val fitRequestVersion: Int = 0,
)

class GlobalMapViewModel internal constructor(
    app: Application,
    private val workoutDao: WorkoutDao,
    private val prefs: UserPreferences,
) : AndroidViewModel(app) {

    constructor(app: Application) : this(
        app = app,
        workoutDao = Instance.getInstance(app).db.workoutDao(),
        prefs = Instance.getInstance(app).userPreferences,
    )

    private val _tracksCache = MutableStateFlow<Map<Long, GlobalMapTrack>?>(null)
    private val _selectedMonth = MutableStateFlow<YearMonth?>(null)
    private val _selectedSportId = MutableStateFlow<String?>(null)
    private val _selectedIds = MutableStateFlow<List<Long>>(emptyList())
    private val _coloringMode = MutableStateFlow(
        if (prefs.trackStyleMode == UserPreferences.STYLE_USAGE_ALWAYS) {
            GlobalMapColoringMode.AUTO
        } else {
            GlobalMapColoringMode.NONE
        },
    )
    private val _trackStyle = MutableStateFlow(prefs.trackStyle)
    private val _fitRequestVersion = MutableStateFlow(0)
    private val _thresholds = MutableStateFlow(readThresholds())

    private var lastLoadedWorkoutSignature: String? = null

    init {
        viewModelScope.launch {
            workoutDao.getWorkoutsFlow().collect { workouts ->
                val signature = workouts.joinToString(",") { "${it.id}:${it.end}" }
                if (signature != lastLoadedWorkoutSignature) {
                    lastLoadedWorkoutSignature = signature
                    loadTracks()
                }
            }
        }
    }

    val uiState: StateFlow<GlobalMapUiState> = combine(
        workoutDao.getWorkoutsFlow(),
        _tracksCache,
        combine(_selectedMonth, _selectedSportId) { m, s -> m to s },
        combine(_selectedIds, _coloringMode, _trackStyle) { ids, mode, style -> Triple(ids, mode, style) },
        combine(_fitRequestVersion, _thresholds) { fit, t -> fit to t },
    ) { allWorkouts, tracksMap, (monthFilter, sportFilter), (selectedIds, coloringMode, trackStyle), (fitVer, thresholds) ->
        if (tracksMap == null) {
            return@combine GlobalMapUiState(
                isLoading = true,
                coloringMode = coloringMode,
                trackStyle = trackStyle,
                thresholds = thresholds,
            )
        }
        val appContext = getApplication<Application>()
        val zone = ZoneId.systemDefault()
        val finished = allWorkouts.filter { it.end != -1L }
        val gpsWorkouts = finished.filter { tracksMap.containsKey(it.id) }

        val availableMonths = gpsWorkouts
            .map { YearMonth.from(Instant.ofEpochMilli(it.start).atZone(zone)) }
            .distinct()
            .sortedDescending()

        val availableSports = gpsWorkouts
            .map { it.workoutTypeId }
            .distinct()
            .map { id -> gpsWorkouts.first { it.workoutTypeId == id }.getWorkoutType(appContext) }
            .sortedBy { it.title }

        val filtered = gpsWorkouts.filter { workout ->
            val matchesMonth = monthFilter == null ||
                YearMonth.from(Instant.ofEpochMilli(workout.start).atZone(zone)) == monthFilter
            val matchesSport = sportFilter == null || workout.workoutTypeId == sportFilter
            matchesMonth && matchesSport
        }

        val matchingWithoutGps = finished.count { workout ->
            !tracksMap.containsKey(workout.id) &&
                (monthFilter == null || YearMonth.from(Instant.ofEpochMilli(workout.start).atZone(zone)) == monthFilter) &&
                (sportFilter == null || workout.workoutTypeId == sportFilter)
        }

        val filteredIdSet = filtered.mapTo(HashSet()) { it.id }
        val validSelectedIds = selectedIds.filter { it in filteredIdSet }
        val byId = filtered.associateBy { it.id }
        val selectedWorkouts = validSelectedIds.mapNotNull { byId[it] }

        GlobalMapUiState(
            isLoading = false,
            allGpsWorkouts = gpsWorkouts,
            filteredWorkouts = filtered,
            missingGpsCount = matchingWithoutGps,
            availableMonths = availableMonths,
            availableSportTypes = availableSports,
            selectedMonth = monthFilter,
            selectedWorkoutTypeId = sportFilter,
            selectedWorkoutIds = validSelectedIds,
            selectedWorkouts = selectedWorkouts,
            tracksByWorkoutId = tracksMap,
            coloringMode = coloringMode,
            trackStyle = trackStyle,
            thresholds = thresholds,
            fitRequestVersion = fitVer,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            GlobalMapUiState(isLoading = true),
        )

    private fun loadTracks() {
        viewModelScope.launch {
            val map = withContext(Dispatchers.IO) {
                val points = workoutDao.getAllRoutePoints()
                val grouped = points.groupBy { it.workoutId }
                val result = HashMap<Long, GlobalMapTrack>(grouped.size)
                for ((workoutId, rawPoints) in grouped) {
                    if (rawPoints.size < 2) continue
                    val dedupedLatLongs = ArrayList<LatLong>(rawPoints.size)
                    val speedsList = ArrayList<Float>(rawPoints.size)
                    val elevationsList = ArrayList<Float>(rawPoints.size)
                    var prevLat = Double.NaN
                    var prevLon = Double.NaN
                    var minSpd = Float.POSITIVE_INFINITY
                    var maxSpd = Float.NEGATIVE_INFINITY
                    var minElev = Float.POSITIVE_INFINITY
                    var maxElev = Float.NEGATIVE_INFINITY
                    for (pt in rawPoints) {
                        val spd = pt.speed.toFloat()
                        val elev = pt.elevationMSL.toFloat()
                        if (spd < minSpd) minSpd = spd
                        if (spd > maxSpd) maxSpd = spd
                        if (elev < minElev) minElev = elev
                        if (elev > maxElev) maxElev = elev
                        if (pt.latitude != prevLat || pt.longitude != prevLon) {
                            dedupedLatLongs.add(LatLong(pt.latitude, pt.longitude))
                            speedsList.add(spd)
                            elevationsList.add(elev)
                            prevLat = pt.latitude
                            prevLon = pt.longitude
                        }
                    }
                    if (dedupedLatLongs.size < 2) continue
                    val count = dedupedLatLongs.size
                    val lats = DoubleArray(count) { dedupedLatLongs[it].latitude }
                    val lons = DoubleArray(count) { dedupedLatLongs[it].longitude }
                    val speeds = FloatArray(count) { speedsList[it] }
                    val elevations = FloatArray(count) { elevationsList[it] }
                    val box = TrackSimplifier.computeBoundingBox(dedupedLatLongs) ?: continue
                    val hitTest = TrackSimplifier.simplifyTrack(dedupedLatLongs, maxPoints = 120)
                    result[workoutId] = GlobalMapTrack(
                        workoutId = workoutId,
                        latitudes = lats,
                        longitudes = lons,
                        speeds = speeds,
                        elevations = elevations,
                        minSpeed = if (minSpd.isFinite()) minSpd else 0f,
                        maxSpeed = if (maxSpd.isFinite()) maxSpd else 0f,
                        minElevation = if (minElev.isFinite()) minElev else 0f,
                        maxElevation = if (maxElev.isFinite()) maxElev else 0f,
                        hitTestPoints = hitTest,
                        boundingBox = box,
                    )
                }
                result
            }
            val wasNull = _tracksCache.value == null
            _tracksCache.value = map
            if (wasNull && map.isNotEmpty()) {
                _fitRequestVersion.value += 1
            }
        }
    }

    fun refreshPreferences() {
        _thresholds.value = readThresholds()
        _trackStyle.value = prefs.trackStyle
    }

    fun setColoringMode(mode: GlobalMapColoringMode) {
        _coloringMode.value = mode
    }

    fun setMonthFilter(month: YearMonth?) {
        _selectedMonth.value = month
        _fitRequestVersion.value += 1
    }

    fun setSportFilter(workoutTypeId: String?) {
        _selectedSportId.value = workoutTypeId
        _fitRequestVersion.value += 1
    }

    fun focusSingleWorkout(workoutId: Long) {
        _selectedIds.value = listOf(workoutId)
        _fitRequestVersion.value += 1
    }

    fun toggleWorkoutSelection(workoutId: Long) {
        val current = _selectedIds.value.toMutableList()
        if (workoutId in current) {
            current.remove(workoutId)
        } else {
            current.add(workoutId)
        }
        _selectedIds.value = current
        _fitRequestVersion.value += 1
    }

    fun clearSelection() {
        if (_selectedIds.value.isNotEmpty()) {
            _selectedIds.value = emptyList()
            _fitRequestVersion.value += 1
        }
    }

    fun requestFitVisible() {
        _fitRequestVersion.value += 1
    }

    fun focusExternalWorkout(workoutId: Long) {
        val state = uiState.value
        val target = state.allGpsWorkouts.firstOrNull { it.id == workoutId } ?: return
        val zone = ZoneId.systemDefault()
        val targetMonth = YearMonth.from(Instant.ofEpochMilli(target.start).atZone(zone))
        if (_selectedMonth.value != null && _selectedMonth.value != targetMonth) {
            _selectedMonth.value = null
        }
        if (_selectedSportId.value != null && _selectedSportId.value != target.workoutTypeId) {
            _selectedSportId.value = null
        }
        focusSingleWorkout(workoutId)
    }

    private fun readThresholds(): CalendarThresholds {
        val shortMax = prefs.calendarShortMaxMinutes.coerceIn(5, 120)
        val mediumMax = prefs.calendarMediumMaxMinutes.coerceIn(shortMax + 5, 300)
        return CalendarThresholds(shortMax, mediumMax)
    }
}
