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

package de.tadris.fitness.util

import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object TrackSimplifier {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    /**
     * Simplifies a GPS track using adaptive Ramer–Douglas–Peucker so the returned
     * polyline has at most [maxPoints] vertices while always keeping the first and
     * last points intact.
     */
    fun simplifyTrack(points: List<LatLong>, maxPoints: Int = 120): List<LatLong> {
        if (points.size <= 2 || maxPoints < 2 || points.size <= maxPoints) {
            return points
        }

        // Remove consecutive duplicate coordinates first
        val deduped = ArrayList<LatLong>(points.size)
        for (p in points) {
            val prev = deduped.lastOrNull()
            if (prev == null || prev.latitude != p.latitude || prev.longitude != p.longitude) {
                deduped.add(p)
            }
        }
        if (deduped.size <= maxPoints) return deduped

        // Estimate upper bound for epsilon from bounding box diagonal
        val box = computeBoundingBox(deduped) ?: return deduped
        val diagMeters = haversineMeters(
            LatLong(box.minLatitude, box.minLongitude),
            LatLong(box.maxLatitude, box.maxLongitude),
        )
        if (diagMeters <= 0.0) {
            return listOf(deduped.first(), deduped.last())
        }

        // Binary search on epsilon (in meters) to keep as much detail as possible <= maxPoints
        var low = 0.0
        var high = diagMeters
        var best = rdp(deduped, high)
        for (iter in 0 until 18) {
            val mid = (low + high) / 2.0
            val candidate = rdp(deduped, mid)
            if (candidate.size <= maxPoints) {
                best = candidate
                high = mid
            } else {
                low = mid
            }
        }
        return best
    }

    private fun rdp(points: List<LatLong>, epsilonMeters: Double): List<LatLong> {
        if (points.size <= 2) return points

        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.size - 1] = true

        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.size - 1)

        while (stack.isNotEmpty()) {
            val (startIdx, endIdx) = stack.removeLast()
            var maxDist = -1.0
            var splitIdx = -1
            val a = points[startIdx]
            val b = points[endIdx]

            for (i in (startIdx + 1) until endIdx) {
                val dist = distancePointToSegmentMeters(points[i], a, b)
                if (dist > maxDist) {
                    maxDist = dist
                    splitIdx = i
                }
            }

            if (splitIdx != -1 && maxDist > epsilonMeters) {
                keep[splitIdx] = true
                if (splitIdx - startIdx > 1) stack.addLast(startIdx to splitIdx)
                if (endIdx - splitIdx > 1) stack.addLast(splitIdx to endIdx)
            }
        }

        val result = ArrayList<LatLong>()
        for (i in points.indices) {
            if (keep[i]) result.add(points[i])
        }
        return result
    }

    fun computeBoundingBox(points: List<LatLong>): BoundingBox? {
        if (points.isEmpty()) return null
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLon = Double.POSITIVE_INFINITY
        var maxLon = Double.NEGATIVE_INFINITY
        for (p in points) {
            if (p.latitude < minLat) minLat = p.latitude
            if (p.latitude > maxLat) maxLat = p.latitude
            if (p.longitude < minLon) minLon = p.longitude
            if (p.longitude > maxLon) maxLon = p.longitude
        }
        return BoundingBox(minLat, minLon, maxLat, maxLon)
    }

    fun mergeBoundingBoxes(boxes: List<BoundingBox>): BoundingBox? {
        if (boxes.isEmpty()) return null
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLon = Double.POSITIVE_INFINITY
        var maxLon = Double.NEGATIVE_INFINITY
        for (b in boxes) {
            minLat = min(minLat, b.minLatitude)
            maxLat = max(maxLat, b.maxLatitude)
            minLon = min(minLon, b.minLongitude)
            maxLon = max(maxLon, b.maxLongitude)
        }
        return BoundingBox(minLat, minLon, maxLat, maxLon)
    }

    fun haversineMeters(a: LatLong, b: LatLong): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val sinDLat = sin(dLat / 2.0)
        val sinDLon = sin(dLon / 2.0)
        val h = sinDLat * sinDLat + cos(lat1) * cos(lat2) * sinDLon * sinDLon
        return 2.0 * EARTH_RADIUS_METERS * asin(min(1.0, sqrt(h)))
    }

    /**
     * Approximate shortest distance in meters from point [p] to line segment [a]–[b]
     * using local equirectangular projection around [p.latitude].
     */
    fun distancePointToSegmentMeters(p: LatLong, a: LatLong, b: LatLong): Double {
        val cosLat = cos(p.latitude * PI / 180.0)
        val ax = (a.longitude - p.longitude) * METERS_PER_DEGREE_LAT * cosLat
        val ay = (a.latitude - p.latitude) * METERS_PER_DEGREE_LAT
        val bx = (b.longitude - p.longitude) * METERS_PER_DEGREE_LAT * cosLat
        val by = (b.latitude - p.latitude) * METERS_PER_DEGREE_LAT

        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0.0) {
            return hypot(ax, ay)
        }
        val t = ((-ax * dx - ay * dy) / lenSq).coerceIn(0.0, 1.0)
        val projX = ax + t * dx
        val projY = ay + t * dy
        return hypot(projX, projY)
    }
}
