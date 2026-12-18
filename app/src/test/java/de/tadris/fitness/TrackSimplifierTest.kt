package de.tadris.fitness

import de.tadris.fitness.util.TrackSimplifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.sin

class TrackSimplifierTest {

    @Test
    fun simplifyTrack_handlesSmallLists() {
        assertTrue(TrackSimplifier.simplifyTrack(emptyList()).isEmpty())

        val single = listOf(LatLong(42.34, -3.70))
        assertEquals(single, TrackSimplifier.simplifyTrack(single))

        val pair = listOf(LatLong(42.34, -3.70), LatLong(42.35, -3.69))
        assertEquals(pair, TrackSimplifier.simplifyTrack(pair))
    }

    @Test
    fun simplifyTrack_respectsMaxPointsAndPreservesEndpoints() {
        val points = (0 until 500).map { i ->
            val t = i / 499.0
            val lat = 42.34 + t * 0.15 + 0.01 * sin(t * 12.0)
            val lon = -3.70 + t * 0.20
            LatLong(lat, lon)
        }

        val simplified = TrackSimplifier.simplifyTrack(points, maxPoints = 120)
        assertTrue("Expected <= 120 points, got ${simplified.size}", simplified.size <= 120)
        assertTrue("Expected at least 10 points for curved track, got ${simplified.size}", simplified.size >= 10)
        assertEquals(points.first(), simplified.first())
        assertEquals(points.last(), simplified.last())
    }

    @Test
    fun simplifyTrack_keepsSharpCorner() {
        val start = LatLong(42.34, -3.70)
        val corner = LatLong(42.40, -3.70)
        val end = LatLong(42.40, -3.60)
        val points = listOf(
            start,
            LatLong(42.36, -3.70),
            LatLong(42.38, -3.70),
            corner,
            LatLong(42.40, -3.65),
            end,
        )

        val simplified = TrackSimplifier.simplifyTrack(points, maxPoints = 3)
        assertEquals(3, simplified.size)
        assertEquals(start, simplified[0])
        assertEquals(corner, simplified[1])
        assertEquals(end, simplified[2])
    }

    @Test
    fun computeAndMergeBoundingBoxes() {
        assertNull(TrackSimplifier.computeBoundingBox(emptyList()))
        assertNull(TrackSimplifier.mergeBoundingBoxes(emptyList()))

        val b1 = TrackSimplifier.computeBoundingBox(listOf(LatLong(42.0, -4.0), LatLong(42.5, -3.5)))!!
        val b2 = TrackSimplifier.computeBoundingBox(listOf(LatLong(41.8, -3.2), LatLong(42.2, -3.0)))!!
        val merged = TrackSimplifier.mergeBoundingBoxes(listOf(b1, b2))
        assertNotNull(merged)
        assertEquals(41.8, merged!!.minLatitude, 1e-6)
        assertEquals(42.5, merged.maxLatitude, 1e-6)
        assertEquals(-4.0, merged.minLongitude, 1e-6)
        assertEquals(-3.0, merged.maxLongitude, 1e-6)
    }

    @Test
    fun distancePointToSegmentMeters_zeroOnSegmentAndPositiveOffSegment() {
        val a = LatLong(42.3400, -3.7000)
        val b = LatLong(42.3400, -3.6900)
        val mid = LatLong(42.3400, -3.6950)
        val off = LatLong(42.3410, -3.6950) // ~111m north

        assertEquals(0.0, TrackSimplifier.distancePointToSegmentMeters(mid, a, b), 0.5)
        val offDist = TrackSimplifier.distancePointToSegmentMeters(off, a, b)
        assertTrue("Expected ~111m, got $offDist", offDist in 105.0..118.0)
    }

    @Test
    fun simplifyTrack_handlesInvalidMaxPointsAndDuplicatesAndZeroDiagonal() {
        val p1 = LatLong(42.34, -3.70)
        val p2 = LatLong(42.35, -3.69)
        val p3 = LatLong(42.36, -3.68)
        val track = listOf(p1, p2, p3)

        // maxPoints < 2 returns input unchanged
        assertEquals(track, TrackSimplifier.simplifyTrack(track, maxPoints = 1))
        assertEquals(track, TrackSimplifier.simplifyTrack(track, maxPoints = 0))

        // Consecutive duplicates collapse so deduped.size <= maxPoints
        val withDuplicates = listOf(p1, p1, p2, p2, p3, p3)
        assertEquals(listOf(p1, p2, p3), TrackSimplifier.simplifyTrack(withDuplicates, maxPoints = 3))

        // All identical coordinates (>2) dedupes to single point without crashing
        val allSame = listOf(p1, p1, p1, p1)
        assertEquals(listOf(p1), TrackSimplifier.simplifyTrack(allSame, maxPoints = 2))
    }
}
