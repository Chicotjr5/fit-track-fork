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

import androidx.compose.ui.graphics.toArgb
import de.tadris.fitness.ui.map.ColoringStrategy
import de.tadris.fitness.ui.map.TrackStyles
import de.tadris.fitness.ui.theme.mapEndMarkerColor
import de.tadris.fitness.ui.theme.mapStartMarkerColor
import de.tadris.fitness.ui.theme.multiRouteColors
import de.tadris.fitness.util.TrackSimplifier
import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.graphics.Cap
import org.mapsforge.core.graphics.Join
import org.mapsforge.core.graphics.Paint
import org.mapsforge.core.graphics.Style
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.layer.Layer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max

class MultiTrackMapLayer(
    private val onTrackTapped: (Long) -> Unit,
    private val onEmptyTapped: () -> Unit,
) : Layer() {

    private val graphicFactory = AndroidGraphicFactory.INSTANCE
    private val multiColorsArgb = multiRouteColors.map { it.toArgb() }
    private val startFillArgb = mapStartMarkerColor.toArgb()
    private val endFillArgb = mapEndMarkerColor.toArgb()

    @Volatile
    private var tracks: List<GlobalMapTrack> = emptyList()

    @Volatile
    private var selectedIds: List<Long> = emptyList()

    @Volatile
    private var primaryColorArgb: Int = 0xFFFF5839.toInt()

    @Volatile
    private var coloringMode: GlobalMapColoringMode = GlobalMapColoringMode.NONE

    @Volatile
    private var trackStyle: String = "purple_rain"

    @Volatile
    private var lastZoomLevel: Byte = 12

    fun updateState(
        tracks: List<GlobalMapTrack>,
        selectedIds: List<Long>,
        primaryColorArgb: Int,
        coloringMode: GlobalMapColoringMode,
        trackStyle: String,
    ) {
        this.tracks = tracks
        this.selectedIds = selectedIds
        this.primaryColorArgb = primaryColorArgb
        this.coloringMode = coloringMode
        this.trackStyle = trackStyle
        requestRedraw()
    }

    fun computeVisibleBoundingBox(): BoundingBox? {
        val currentTracks = tracks
        val currentSelected = selectedIds
        val boxes = if (currentSelected.isEmpty()) {
            currentTracks.map { it.boundingBox }
        } else {
            val selectedSet = currentSelected.toHashSet()
            currentTracks.filter { it.workoutId in selectedSet }.map { it.boundingBox }
        }
        return TrackSimplifier.mergeBoundingBoxes(boxes)?.extendMeters(120)
    }

    override fun draw(
        boundingBox: BoundingBox,
        zoomLevel: Byte,
        canvas: Canvas,
        topLeftPoint: Point,
        rotation: Rotation,
    ) {
        lastZoomLevel = zoomLevel
        val currentTracks = tracks
        if (currentTracks.isEmpty()) return

        val mapSize = MercatorProjection.getMapSize(zoomLevel, displayModel.tileSize)
        val currentSelected = selectedIds
        val currentMode = coloringMode
        val gradientStrategy = if (currentMode != GlobalMapColoringMode.NONE) {
            TrackStyles.gradientStrategy(trackStyle)
        } else {
            null
        }

        when {
            currentSelected.isEmpty() -> {
                val alpha = if (currentTracks.size == 1) 0xFF else 0xD9
                if (gradientStrategy != null) {
                    for (track in currentTracks) {
                        if (!track.boundingBox.intersects(boundingBox)) continue
                        drawTrackWithGradient(track, currentMode, gradientStrategy, alpha, mapSize, topLeftPoint, canvas)
                    }
                } else {
                    val strokePaint = createStrokePaint(
                        color = withAlpha(primaryColorArgb, alpha),
                        width = WORKOUT_STROKE_WIDTH,
                    )
                    for (track in currentTracks) {
                        if (!track.boundingBox.intersects(boundingBox)) continue
                        drawPolyline(track.latitudes, track.longitudes, mapSize, topLeftPoint, canvas, strokePaint)
                    }
                }
            }

            currentSelected.size == 1 -> {
                val targetId = currentSelected.first()
                val track = currentTracks.firstOrNull { it.workoutId == targetId } ?: return
                if (!track.boundingBox.intersects(boundingBox)) return
                if (track.latitudes.size < 2) return

                if (gradientStrategy != null) {
                    drawTrackWithGradient(track, currentMode, gradientStrategy, 0xFF, mapSize, topLeftPoint, canvas)
                } else {
                    val linePaint = createStrokePaint(color = primaryColorArgb, width = WORKOUT_STROKE_WIDTH)
                    drawPolyline(track.latitudes, track.longitudes, mapSize, topLeftPoint, canvas, linePaint)
                }

                val lastIdx = track.latitudes.lastIndex
                drawEndpointMarker(track.latitudes[0], track.longitudes[0], startFillArgb, mapSize, topLeftPoint, canvas)
                drawEndpointMarker(track.latitudes[lastIdx], track.longitudes[lastIdx], endFillArgb, mapSize, topLeftPoint, canvas)
            }

            else -> {
                val trackMap = currentTracks.associateBy { it.workoutId }
                currentSelected.forEachIndexed { idx, workoutId ->
                    val track = trackMap[workoutId] ?: return@forEachIndexed
                    if (!track.boundingBox.intersects(boundingBox)) return@forEachIndexed
                    if (gradientStrategy != null) {
                        drawTrackWithGradient(track, currentMode, gradientStrategy, 0xF2, mapSize, topLeftPoint, canvas)
                    } else {
                        val color = multiColorsArgb[idx % multiColorsArgb.size]
                        val paint = createStrokePaint(color = withAlpha(color, 0xF2), width = WORKOUT_STROKE_WIDTH)
                        drawPolyline(track.latitudes, track.longitudes, mapSize, topLeftPoint, canvas, paint)
                    }
                }
            }
        }
    }

    override fun onTap(tapLatLong: LatLong?, layerXY: Point?, tapXY: Point?): Boolean {
        if (tapLatLong == null) return false
        val currentTracks = tracks
        if (currentTracks.isEmpty()) return false

        val currentSelected = selectedIds
        val candidateTracks = if (currentSelected.isEmpty()) {
            currentTracks
        } else {
            val selectedSet = currentSelected.toHashSet()
            currentTracks.filter { it.workoutId in selectedSet }
        }

        val zoom = lastZoomLevel.toInt().coerceIn(1, 20)
        val metersPerPixel = (156_543.03392 * cos(Math.toRadians(tapLatLong.latitude))) / (1L shl zoom)
        val toleranceMeters = max(20.0, 28.0 * metersPerPixel)

        var bestId: Long? = null
        var bestDist = Double.POSITIVE_INFINITY

        for (track in candidateTracks) {
            val pts = track.hitTestPoints
            if (pts.size < 2) continue
            for (i in 0 until pts.size - 1) {
                val d = TrackSimplifier.distancePointToSegmentMeters(tapLatLong, pts[i], pts[i + 1])
                if (d < bestDist) {
                    bestDist = d
                    bestId = track.workoutId
                }
            }
        }

        if (bestId != null && bestDist <= toleranceMeters) {
            onTrackTapped(bestId)
            return true
        }
        if (currentSelected.isNotEmpty()) {
            onEmptyTapped()
            return true
        }
        return false
    }

    private fun drawTrackWithGradient(
        track: GlobalMapTrack,
        mode: GlobalMapColoringMode,
        strategy: ColoringStrategy,
        alpha: Int,
        mapSize: Long,
        topLeftPoint: Point,
        canvas: Canvas,
    ) {
        val values: FloatArray
        val minVal: Float
        val maxVal: Float
        when (mode) {
            GlobalMapColoringMode.HEIGHT -> {
                values = track.elevations
                minVal = track.minElevation
                maxVal = track.maxElevation
            }
            GlobalMapColoringMode.AUTO,
            GlobalMapColoringMode.SPEED -> {
                values = track.speeds
                minVal = track.minSpeed
                maxVal = track.maxSpeed
            }
            GlobalMapColoringMode.NONE -> return
        }
        strategy.setMin(minVal.toDouble())
        strategy.setMax(maxVal.toDouble())
        drawColoredPolyline(
            latitudes = track.latitudes,
            longitudes = track.longitudes,
            values = values,
            strategy = strategy,
            alpha = alpha,
            mapSize = mapSize,
            topLeftPoint = topLeftPoint,
            canvas = canvas,
        )
    }

    private fun drawColoredPolyline(
        latitudes: DoubleArray,
        longitudes: DoubleArray,
        values: FloatArray,
        strategy: ColoringStrategy,
        alpha: Int,
        mapSize: Long,
        topLeftPoint: Point,
        canvas: Canvas,
    ) {
        val count = latitudes.size
        if (count < 2) return
        val paint = createStrokePaint(color = primaryColorArgb, width = WORKOUT_STROKE_WIDTH)
        val path = graphicFactory.createPath()
        var lastX = (MercatorProjection.longitudeToPixelX(longitudes[0], mapSize) - topLeftPoint.x).toFloat()
        var lastY = (MercatorProjection.latitudeToPixelY(latitudes[0], mapSize) - topLeftPoint.y).toFloat()
        var currentColor: Int? = null
        var hasSegments = false
        val lastIdx = count - 1

        for (i in 1..lastIdx) {
            val x = (MercatorProjection.longitudeToPixelX(longitudes[i], mapSize) - topLeftPoint.x).toFloat()
            val y = (MercatorProjection.latitudeToPixelY(latitudes[i], mapSize) - topLeftPoint.y).toFloat()
            if (i != lastIdx && abs(x - lastX) < 1f && abs(y - lastY) < 1f) continue

            val segColor = withAlpha(strategy.getColor(values[i].toDouble()), alpha)
            if (currentColor == null) {
                currentColor = segColor
                path.moveTo(lastX, lastY)
                path.lineTo(x, y)
                hasSegments = true
            } else if (segColor == currentColor) {
                path.lineTo(x, y)
            } else {
                paint.color = currentColor
                canvas.drawPath(path, paint)
                path.clear()
                currentColor = segColor
                path.moveTo(lastX, lastY)
                path.lineTo(x, y)
                hasSegments = true
            }
            lastX = x
            lastY = y
        }
        if (hasSegments && currentColor != null) {
            paint.color = currentColor
            canvas.drawPath(path, paint)
        }
    }

    private fun drawPolyline(
        latitudes: DoubleArray,
        longitudes: DoubleArray,
        mapSize: Long,
        topLeftPoint: Point,
        canvas: Canvas,
        paint: Paint,
    ) {
        val count = latitudes.size
        if (count < 2) return
        val path = graphicFactory.createPath()
        var lastX = (MercatorProjection.longitudeToPixelX(longitudes[0], mapSize) - topLeftPoint.x).toFloat()
        var lastY = (MercatorProjection.latitudeToPixelY(latitudes[0], mapSize) - topLeftPoint.y).toFloat()
        path.moveTo(lastX, lastY)
        val lastIdx = count - 1
        for (i in 1..lastIdx) {
            val x = (MercatorProjection.longitudeToPixelX(longitudes[i], mapSize) - topLeftPoint.x).toFloat()
            val y = (MercatorProjection.latitudeToPixelY(latitudes[i], mapSize) - topLeftPoint.y).toFloat()
            if (i != lastIdx && abs(x - lastX) < 1f && abs(y - lastY) < 1f) continue
            path.lineTo(x, y)
            lastX = x
            lastY = y
        }
        canvas.drawPath(path, paint)
    }

    private fun drawEndpointMarker(
        latitude: Double,
        longitude: Double,
        fillColor: Int,
        mapSize: Long,
        topLeftPoint: Point,
        canvas: Canvas,
    ) {
        val cx = (MercatorProjection.longitudeToPixelX(longitude, mapSize) - topLeftPoint.x).toInt()
        val cy = (MercatorProjection.latitudeToPixelY(latitude, mapSize) - topLeftPoint.y).toInt()

        val outerRing = graphicFactory.createPaint().apply {
            color = 0xFFFFFFFF.toInt()
            setStyle(Style.FILL)
        }
        val innerFill = graphicFactory.createPaint().apply {
            color = fillColor
            setStyle(Style.FILL)
        }
        canvas.drawCircle(cx, cy, 12, outerRing)
        canvas.drawCircle(cx, cy, 10, innerFill)
    }

    private companion object {
        const val WORKOUT_STROKE_WIDTH = 14f
    }

    private fun createStrokePaint(color: Int, width: Float): Paint =
        graphicFactory.createPaint().apply {
            this.color = color
            this.strokeWidth = width
            setStyle(Style.STROKE)
            setStrokeCap(Cap.ROUND)
            setStrokeJoin(Join.ROUND)
        }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        (alpha shl 24) or (argb and 0x00FFFFFF)
}
