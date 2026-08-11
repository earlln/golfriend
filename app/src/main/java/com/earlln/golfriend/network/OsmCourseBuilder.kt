package com.earlln.golfriend.network

import com.earlln.golfriend.data.ImportedHole
import com.earlln.golfriend.util.GeometryUtil

/**
 * Turns raw OSM geometry into pin coordinates.
 *
 * OSM only maps the green's shape, not today's literal flag position (nobody publishes that for
 * free), so "front/back" here means the near/far edge of the green as seen from the tee — the
 * same approximation commercial rangefinder yardage books use.
 */
object OsmCourseBuilder {

    fun buildHoles(data: OsmGolfCourseData): List<ImportedHole> {
        val holeLineByNumber = data.holeLines
            .filter { it.holeNumber != null }
            .associateBy { it.holeNumber!! }

        return data.greens
            .filter { it.holeNumber != null && it.polygon.isNotEmpty() }
            .groupBy { it.holeNumber!! }
            .map { (number, greensForHole) ->
                val polygon = greensForHole.maxByOrNull { it.polygon.size }!!.polygon
                val approachReference = holeLineByNumber[number]?.points?.firstOrNull()
                val center = GeometryUtil.centroid(polygon)

                if (approachReference != null && polygon.size >= 2) {
                    ImportedHole(
                        number = number,
                        front = GeometryUtil.nearestTo(polygon, approachReference),
                        center = center,
                        back = GeometryUtil.farthestFrom(polygon, approachReference)
                    )
                } else {
                    ImportedHole(number = number, front = null, center = center, back = null)
                }
            }
            .sortedBy { it.number }
    }
}
