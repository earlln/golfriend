package com.earlln.golfriend.network

import com.earlln.golfriend.data.ImportedHole
import com.earlln.golfriend.util.DistanceUtil
import com.earlln.golfriend.util.GeometryUtil
import com.earlln.golfriend.util.LatLng

/**
 * Turns raw OSM geometry into the facts the round screen needs: pin coordinates,
 * par, played length, and where the tee is.
 *
 * OSM only maps the green's shape, not today's literal flag position (nobody publishes that for
 * free), so "front/back" here means the near/far edge of the green as seen from the tee — the
 * same approximation commercial rangefinder yardage books use.
 */
object OsmCourseBuilder {

    fun buildHoles(data: OsmGolfCourseData): List<ImportedHole> {
        val greenByNumber = data.greens
            .filter { it.holeNumber != null && it.polygon.isNotEmpty() }
            .groupBy { it.holeNumber!! }
            .mapValues { (_, greens) -> greens.maxByOrNull { it.polygon.size }!!.polygon }

        val holeLineByNumber = data.holeLines
            .filter { it.holeNumber != null && it.points.isNotEmpty() }
            .groupBy { it.holeNumber!! }
            .mapValues { (_, lines) -> lines.maxByOrNull { it.points.size }!! }

        return (greenByNumber.keys + holeLineByNumber.keys)
            .sorted()
            .mapNotNull { number ->
                buildHole(number, greenByNumber[number], holeLineByNumber[number])
            }
    }

    private fun buildHole(number: Int, green: List<LatLng>?, line: OsmHoleLine?): ImportedHole? {
        // The hole way is drawn from the tee to the green, so its first point is the tee.
        val tee = line?.points?.firstOrNull()
        val pins = when {
            green != null && tee != null && green.size >= 2 -> Pins(
                front = GeometryUtil.nearestTo(green, tee),
                center = GeometryUtil.centroid(green),
                back = GeometryUtil.farthestFrom(green, tee)
            )
            green != null -> Pins(front = null, center = GeometryUtil.centroid(green), back = null)
            // No green mapped, but the hole way still ends at one.
            line != null -> Pins(front = null, center = line.points.last(), back = null)
            else -> return null
        }

        return ImportedHole(
            number = number,
            front = pins.front,
            center = pins.center,
            back = pins.back,
            par = line?.par,
            lengthMeters = line?.points?.let(::pathLengthMeters),
            tee = tee
        )
    }

    private data class Pins(val front: LatLng?, val center: LatLng?, val back: LatLng?)

    /** Played length: the hole way follows the fairway, so its own length is the honest number. */
    private fun pathLengthMeters(points: List<LatLng>): Double? {
        if (points.size < 2) return null
        return points.zipWithNext()
            .sumOf { (a, b) -> DistanceUtil.distanceMeters(a.lat, a.lng, b.lat, b.lng) }
            .takeIf { it > 0.0 }
    }
}
