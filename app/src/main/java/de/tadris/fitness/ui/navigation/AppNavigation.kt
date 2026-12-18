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

package de.tadris.fitness.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.data.WorkoutType
import de.tadris.fitness.ui.ImportHandler
import de.tadris.fitness.ui.ImportViewModel
import de.tadris.fitness.ui.calendar.CalendarScreen
import de.tadris.fitness.ui.dashboard.DashboardScreen
import de.tadris.fitness.ui.globalmap.GlobalMapScreen
import de.tadris.fitness.ui.settings.AboutScreen
import de.tadris.fitness.ui.settings.BackupSettingsScreen
import de.tadris.fitness.ui.settings.ConfigureExportTargetsScreen
import de.tadris.fitness.ui.settings.InterfaceSettingsScreen
import de.tadris.fitness.ui.settings.ProfileSettingsScreen
import de.tadris.fitness.ui.record.RecordingRoute
import de.tadris.fitness.ui.settings.RecordingSettingsScreen
import de.tadris.fitness.ui.settings.SettingsScreen
import de.tadris.fitness.ui.settings.VoiceAnnouncementsSettingsScreen
import de.tadris.fitness.ui.settings.debug.DebugSettingsScreen
import de.tadris.fitness.ui.settings.interval.EditIntervalSetScreen
import de.tadris.fitness.ui.settings.interval.ManageIntervalSetsScreen
import de.tadris.fitness.ui.settings.workout_type.EditWorkoutTypeScreen
import de.tadris.fitness.ui.settings.workout_type.ManageWorkoutTypesScreen
import de.tadris.fitness.ui.statistics.StatisticsScreen
import de.tadris.fitness.ui.steps.ActiveMinuteStatsScreen
import de.tadris.fitness.ui.steps.StepsSettingsScreen
import de.tadris.fitness.ui.workout.ShareWorkoutScreen
import de.tadris.fitness.ui.workout.enter.EnterWorkoutScreen
import de.tadris.fitness.ui.workout.show.DiagramType
import de.tadris.fitness.ui.workout.show.EditWorkoutStartEndScreen
import de.tadris.fitness.ui.workout.show.ShowWorkoutFullscreenMapScreen
import de.tadris.fitness.ui.workout.show.ShowWorkoutMapDiagramScreen
import de.tadris.fitness.ui.workout.show.ShowWorkoutScreen
import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable
    data object Dashboard : Route

    @Serializable
    data class ShowWorkout(val id: Long) : Route

    @Serializable
    data class ShowWorkoutFullscreenMap(val id: Long) : Route

    @Serializable
    data class ShowWorkoutMapDiagram(val id: Long, val diagramType: DiagramType) : Route

    @Serializable
    data class EditWorkoutStartEnd(val id: Long) : Route

    /** id == 0L means create new workout, non-zero means edit existing */
    @Serializable
    data class EnterWorkout(val id: Long = 0L) : Route

    @Serializable
    data class ShareWorkout(val id: Long) : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object ProfileSettings : Route

    @Serializable
    data object InterfaceSettings : Route

    @Serializable
    data object RecordingSettings : Route

    @Serializable
    data object VoiceAnnouncementsSettings : Route

    @Serializable
    data object BackupSettings : Route

    @Serializable
    data class ConfigureExportTargets(val sourceId: String) : Route

    @Serializable
    data object About : Route

    @Serializable
    data object ManageIntervalSets : Route

    @Serializable
    data class EditIntervalSet(val setId: Long) : Route

    @Serializable
    data object DebugSettings : Route

    @Serializable
    data object ManageWorkoutTypes : Route

    /** typeId == "" means create new workout type */
    @Serializable
    data class EditWorkoutType(val typeId: String = "") : Route

    /**
     * Recording screen. The UI variant is chosen by the workout type.
     */
    @Serializable
    data class Recording(val workoutTypeId: String? = null, val isLaunchAction: Boolean = false) : Route

    @Serializable
    data object ActiveMinuteStats : Route

    @Serializable
    data object StepsOverview : Route

    @Serializable
    data object WorkoutStatistics : Route

    @Serializable
    data object GlobalMap : Route

    @Serializable
    data object Calendar : Route
}

private enum class MainTab(
    val route: Route,
    val labelRes: Int,
    val iconRes: Int,
    val weight: Float,
) {
    WORKOUTS(Route.Dashboard, R.string.navWorkouts, R.drawable.ic_run, 1.24f),
    STATISTICS(Route.WorkoutStatistics, R.string.navStatistics, R.drawable.ic_bar_chart, 1.08f),
    MAP(Route.GlobalMap, R.string.navMap, R.drawable.ic_map, 0.78f),
    CALENDAR(Route.Calendar, R.string.navCalendar, R.drawable.ic_calendar, 0.96f),
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    onRecord: () -> Unit,
    onRecordLast: (WorkoutType) -> Unit,
) {
    val context = LocalContext.current
    val importVm: ImportViewModel = viewModel()
    var pendingMapWorkoutId by rememberSaveable { mutableStateOf<Long?>(null) }

    ImportHandler(vm = importVm)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute<Route.Dashboard>() ||
            dest.hasRoute<Route.GlobalMap>() ||
            dest.hasRoute<Route.Calendar>() ||
            dest.hasRoute<Route.WorkoutStatistics>()
    } ?: true

    val navigateToTab: (Route) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val topLevelInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isTopLevel) {
                FitoBottomNavigationBar(
                    isSelected = { tab ->
                        when (tab) {
                            MainTab.WORKOUTS -> currentDestination?.hasRoute<Route.Dashboard>() == true
                            MainTab.STATISTICS -> currentDestination?.hasRoute<Route.WorkoutStatistics>() == true
                            MainTab.MAP -> currentDestination?.hasRoute<Route.GlobalMap>() == true
                            MainTab.CALENDAR -> currentDestination?.hasRoute<Route.Calendar>() == true
                        }
                    },
                    onSelect = { tab -> navigateToTab(tab.route) },
                )
            }
        },
    ) { rootPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.Dashboard,
            modifier = Modifier.padding(bottom = rootPadding.calculateBottomPadding()),
            enterTransition = { slideInHorizontally { it } },
            exitTransition = { slideOutHorizontally { -it } },
            popEnterTransition = { slideInHorizontally { -it } },
            popExitTransition = { slideOutHorizontally { it } },
        ) {
            composable<Route.Dashboard>(
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() },
            ) {
                DashboardScreen(
                    onWorkoutClick = { workout ->
                        navController.navigate(Route.ShowWorkout(workout.id))
                    },
                    onDeleteWorkout = { workout ->
                        Thread {
                            Instance.getInstance(context).db.workoutDao().deleteWorkout(workout)
                        }.start()
                    },
                    onRecord = onRecord,
                    onRecordLast = onRecordLast,
                    onEnterWorkout = { navController.navigate(Route.EnterWorkout()) },
                    onImport = { importVm.requestImport() },
                    onSettings = { navController.navigate(Route.Settings) },
                    onStatistics = { navigateToTab(Route.WorkoutStatistics) },
                    onStepDetails = { navController.navigate(Route.StepsOverview) },
                    onActiveMinuteStats = { navController.navigate(Route.ActiveMinuteStats) },
                    contentWindowInsets = topLevelInsets,
                )
            }
            composable<Route.GlobalMap>(
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() },
            ) {
                GlobalMapScreen(
                    pendingWorkoutId = pendingMapWorkoutId,
                    onConsumePendingWorkoutId = { pendingMapWorkoutId = null },
                    onWorkoutClick = { workoutId ->
                        navController.navigate(Route.ShowWorkout(workoutId))
                    },
                    onSettings = { navController.navigate(Route.Settings) },
                    contentWindowInsets = topLevelInsets,
                )
            }
            composable<Route.Calendar>(
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() },
            ) {
                CalendarScreen(
                    onWorkoutClick = { workout ->
                        navController.navigate(Route.ShowWorkout(workout.id))
                    },
                    onViewOnMap = { workoutId ->
                        pendingMapWorkoutId = workoutId
                        navigateToTab(Route.GlobalMap)
                    },
                    onSettings = { navController.navigate(Route.Settings) },
                    contentWindowInsets = topLevelInsets,
                )
            }
            composable<Route.StepsOverview> {
                StepsSettingsScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable<Route.WorkoutStatistics>(
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() },
            ) {
                StatisticsScreen(
                    onSettings = { navController.navigate(Route.Settings) },
                    contentWindowInsets = topLevelInsets,
                )
            }
        composable<Route.ActiveMinuteStats> {
            ActiveMinuteStatsScreen(onBack = { navController.popBackStack() })
        }
        composable<Route.ShowWorkoutFullscreenMap> { backStackEntry ->
            ShowWorkoutFullscreenMapScreen(
                id = backStackEntry.toRoute<Route.ShowWorkoutFullscreenMap>().id,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.ShowWorkoutMapDiagram> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.ShowWorkoutMapDiagram>()
            ShowWorkoutMapDiagramScreen(
                id = route.id,
                diagramType = route.diagramType,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.EditWorkoutStartEnd> { backStackEntry ->
            EditWorkoutStartEndScreen(
                id = backStackEntry.toRoute<Route.EditWorkoutStartEnd>().id,
                onBack = { navController.popBackStack() },
                onWorkoutModified = { navController.popBackStack() },
            )
        }
        composable<Route.ShareWorkout> { backStackEntry ->
            ShareWorkoutScreen(
                id = backStackEntry.toRoute<Route.ShareWorkout>().id,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.EnterWorkout> { backStackEntry ->
            EnterWorkoutScreen(
                id = backStackEntry.toRoute<Route.EnterWorkout>().id,
                onBack = { navController.popBackStack() },
                onSaved = { workoutId ->
                    navController.navigate(Route.ShowWorkout(workoutId)) {
                        popUpTo(Route.Dashboard)
                    }
                },
                onAddWorkoutType = { navController.navigate(Route.EditWorkoutType("")) },
            )
        }
        composable<Route.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToInterfaceSettings = {
                    navController.navigate(Route.InterfaceSettings)
                },
                onNavigateToRecordingSettings = {
                    navController.navigate(Route.RecordingSettings)
                },
                onNavigateToProfile = {
                    navController.navigate(Route.ProfileSettings)
                },
                onNavigateToStepTracking = {
                    navController.navigate(Route.StepsOverview)
                },
                onNavigateToBackupSettings = {
                    navController.navigate(Route.BackupSettings)
                },
                onNavigateToWorkoutTypes = {
                    navController.navigate(Route.ManageWorkoutTypes)
                },
                onNavigateToDebugSettings = {
                    navController.navigate(Route.DebugSettings)
                },
                onNavigateToAbout = {
                    navController.navigate(Route.About)
                },
            )
        }
        composable<Route.ProfileSettings> {
            ProfileSettingsScreen(onBack = { navController.popBackStack() })
        }
        composable<Route.About> {
            AboutScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.DebugSettings> {
            DebugSettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.BackupSettings> {
            BackupSettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToConfigureExportTargets = { sourceId ->
                    navController.navigate(Route.ConfigureExportTargets(sourceId))
                },
            )
        }
        composable<Route.ConfigureExportTargets> { backStackEntry ->
            ConfigureExportTargetsScreen(
                sourceId = backStackEntry.toRoute<Route.ConfigureExportTargets>().sourceId,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.InterfaceSettings> {
            InterfaceSettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.RecordingSettings> {
            RecordingSettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToVoiceAnnouncements = {
                    navController.navigate(Route.VoiceAnnouncementsSettings)
                },
                onNavigateToIntervalSets = {
                    navController.navigate(Route.ManageIntervalSets)
                },
            )
        }
        composable<Route.ManageIntervalSets> {
            ManageIntervalSetsScreen(
                onBack = { navController.popBackStack() },
                onEditSet = { setId -> navController.navigate(Route.EditIntervalSet(setId)) },
            )
        }
        composable<Route.EditIntervalSet> { backStackEntry ->
            EditIntervalSetScreen(
                setId = backStackEntry.toRoute<Route.EditIntervalSet>().setId,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.VoiceAnnouncementsSettings> {
            VoiceAnnouncementsSettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.ManageWorkoutTypes> {
            ManageWorkoutTypesScreen(
                onBack = { navController.popBackStack() },
                onEditType = { typeId ->
                    navController.navigate(Route.EditWorkoutType(typeId ?: ""))
                },
            )
        }
        composable<Route.EditWorkoutType> { backStackEntry ->
            EditWorkoutTypeScreen(
                typeId = backStackEntry.toRoute<Route.EditWorkoutType>().typeId,
                onBack = { navController.popBackStack() },
            )
        }
        composable<Route.Recording> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.Recording>()
            RecordingRoute(
                workoutTypeId = route.workoutTypeId,
                isLaunchAction = route.isLaunchAction,
                onFinish = { navController.popBackStack() },
                onNavigateToSettings = { navController.navigate(Route.RecordingSettings) },
                onNavigateToIntervalSets = { navController.navigate(Route.ManageIntervalSets) },
            )
        }
        composable<Route.ShowWorkout> { backStackEntry ->
            ShowWorkoutScreen(
                id = backStackEntry.toRoute<Route.ShowWorkout>().id,
                onBack = { navController.popBackStack() },
                onShowFullscreenMap = { workoutId ->
                    navController.navigate(Route.ShowWorkoutFullscreenMap(workoutId))
                },
                onShowDiagram = { workoutId, diagramType ->
                    navController.navigate(Route.ShowWorkoutMapDiagram(workoutId, diagramType))
                },
                onEditStartEnd = { workoutId ->
                    navController.navigate(Route.EditWorkoutStartEnd(workoutId))
                },
                onEditWorkout = { workoutId ->
                    navController.navigate(Route.EnterWorkout(workoutId))
                },
                onShareWorkout = { workoutId ->
                    navController.navigate(Route.ShareWorkout(workoutId))
                },
                onResumeWorkout = { workout ->
                    Instance.getInstance(context).db.workoutDao().resumeWorkout(workout.id)
                    navController.navigate(Route.Recording(workout.getWorkoutType(context).id))
                },
            )
        }
    }
    }
}

@Composable
private fun FitoBottomNavigationBar(
    isSelected: (MainTab) -> Boolean,
    onSelect: (MainTab) -> Unit,
) {
    Surface(
        color = NavigationBarDefaults.containerColor,
        tonalElevation = NavigationBarDefaults.Elevation,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .defaultMinSize(minHeight = 76.dp)
                .padding(horizontal = 16.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = isSelected(tab)
                val label = stringResource(tab.labelRes)
                val labelColor = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val iconTint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val labelStyle = MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = (-0.15).sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )

                Column(
                    modifier = Modifier
                        .weight(tab.weight)
                        .selectable(
                            selected = selected,
                            onClick = { if (!selected) onSelect(tab) },
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = label,
                        style = labelStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = 11.sp,
                            stepSize = 0.5.sp,
                        ),
                    )
                }
            }
        }
    }
}
