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
 *
 * Mapping quality varies a lot, so nothing here is required to be present.
 * Greens and hole ways are paired by geometry rather than by a shared hole
 * number, and numbers missing from the data are filled in afterwards — a course
 * mapped without hole numbers still gives usable distances, which is the whole
 * point, even if the numbering then has to be assumed.
 */
object OsmCourseBuilder {

    /** A green this far from the end of a hole way belongs to that hole. */
    private const val GREEN_MATCH_METERS = 150.0

    fun buildHoles(data: OsmGolfCourseData): List<ImportedHole> {
        val greens = data.greens.filter { it.polygon.isNotEmpty() }
        val lines = data.holeLines.filter { it.points.size >= 2 }

        val claimedGreens = mutableSetOf<Int>()
        val drafts = mutableListOf<Draft>()

        // A hole way runs tee to green, so the green it ends at is its green.
        lines.forEach { line ->
            val greenIndex = nearestUnclaimedGreen(greens, claimedGreens, line.points.last())
            greenIndex?.let(claimedGreens::add)
            drafts += Draft(
                number = line.holeNumber ?: greenIndex?.let { greens[it].holeNumber },
                green = greenIndex?.let { greens[it].polygon },
                line = line
            )
        }

        // Greens on holes whose way is not mapped still give a pin to aim at.
        greens.forEachIndexed { index, green ->
            if (index !in claimedGreens) {
                drafts += Draft(number = green.holeNumber, green = green.polygon, line = null)
            }
        }

        return numbered(drafts).mapNotNull { (number, draft) -> draft.toImportedHole(number) }
    }

    private fun nearestUnclaimedGreen(
        greens: List<OsmGreen>,
        claimed: Set<Int>,
        greenEnd: LatLng
    ): Int? {
        return greens.indices
            .filter { it !in claimed }
            .map { index -> index to GeometryUtil.centroid(greens[index].polygon) }
            .map { (index, center) ->
                index to DistanceUtil.distanceMeters(greenEnd.lat, greenEnd.lng, center.lat, center.lng)
            }
            .filter { (_, distance) -> distance <= GREEN_MATCH_METERS }
            .minByOrNull { (_, distance) -> distance }
            ?.first
    }

    /** Keeps the numbers the data carried and fills the rest from what is left over. */
    private fun numbered(drafts: List<Draft>): List<Pair<Int, Draft>> {
        val taken = drafts.mapNotNull { it.number }.toMutableSet()
        var next = 1

        return drafts
            .map { draft ->
                val number = draft.number ?: run {
                    while (next in taken) next++
                    next.also(taken::add)
                }
                number to draft
            }
            .sortedBy { (number, _) -> number }
    }

    private data class Draft(val number: Int?, val green: List<LatLng>?, val line: OsmHoleLine?) {

        fun toImportedHole(number: Int): ImportedHole? {
            // The hole way is drawn from the tee to the green, so its first point is the tee.
            val tee = line?.points?.firstOrNull()
            val pins = when {
                green != null && tee != null && green.size >= 2 -> Pins(
                    front = GeometryUtil.nearestTo(green, tee),
                    center = GeometryUtil.centroid(green),
                    back = GeometryUtil.farthestFrom(green, tee)
                )
                green != null -> Pins(null, GeometryUtil.centroid(green), null)
                // No green mapped, but the hole way still ends at one.
                line != null -> Pins(null, line.points.last(), null)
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

        private fun pathLengthMeters(points: List<LatLng>): Double? {
            if (points.size < 2) return null
            return points.zipWithNext()
                .sumOf { (a, b) -> DistanceUtil.distanceMeters(a.lat, a.lng, b.lat, b.lng) }
                .takeIf { it > 0.0 }
        }
    }

    private data class Pins(val front: LatLng?, val center: LatLng?, val back: LatLng?)
}
