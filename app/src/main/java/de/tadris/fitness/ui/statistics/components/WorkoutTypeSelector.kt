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

package de.tadris.fitness.ui.statistics.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.data.WorkoutType
import de.tadris.fitness.data.WorkoutTypeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.tadris.fitness.util.Icon as WorkoutIcon

@Composable
fun WorkoutTypeSelector(
    selectedTypes: List<WorkoutType>,
    onTypesSelected: (List<WorkoutType>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val allLabel = stringResource(R.string.workoutTypeAll)

    val activeTypes by produceState<List<WorkoutType>>(emptyList()) {
        value = withContext(Dispatchers.IO) {
            val workoutDao = Instance.getInstance(context).db.workoutDao()
            WorkoutTypeManager.getInstance().getAllTypesSorted(context)
                .filter { workoutDao.getLastWorkoutByType(it.id) != null }
        }
    }

    val isAllSelected = selectedTypes.size != 1
    val selectedSingleId = if (selectedTypes.size == 1) selectedTypes.first().id else null

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all", contentType = "all_chip") {
            FilterChip(
                selected = isAllSelected,
                onClick = {
                    onTypesSelected(WorkoutTypeManager.getInstance().getAllTypes(context))
                },
                label = { Text(allLabel) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_list),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }

        items(activeTypes, key = { it.id }, contentType = { "workout_type_chip" }) { type ->
            val selected = selectedSingleId == type.id
            FilterChip(
                selected = selected,
                onClick = {
                    onTypesSelected(listOf(type))
                },
                label = { Text(type.title) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(WorkoutIcon.getIcon(type.icon)),
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else Color(type.color),
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}
