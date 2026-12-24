package com.earlln.golfriend.network

import kotlin.math.cos

/** Builds an Overpass QL query for golf features (OSM golf=* tagging scheme) near a point. */
object OverpassQueryBuilder {

    /**
     * Every golf course in a box around a point, with one coordinate each.
     *
     * Names are matched in the app rather than in the query: a name regex over
     * anything wider than a town is far too slow for Overpass to answer, and
     * matching locally also copes with a course mapped under a name you would
     * not have typed. The box is wide enough to cover a country the size of
     * Korea from anywhere in it.
     */
    fun coursesInAreaQuery(lat: Double, lng: Double, halfSpanDegrees: Double = 2.5): String {
        val south = lat - halfSpanDegrees
        val north = lat + halfSpanDegrees
        // Longitude degrees are narrower away from the equator; widen to match.
        val lngSpan = halfSpanDegrees / cos(Math.toRadians(lat)).coerceAtLeast(0.2)
        val west = lng - lngSpan
        val east = lng + lngSpan
        val box = "$south,$west,$north,$east"

        return """
            [out:json][timeout:60];
            (
              way["leisure"="golf_course"]($box);
              relation["leisure"="golf_course"]($box);
            );
            out center;
        """.trimIndent()
    }

    fun nearbyGolfQuery(lat: Double, lng: Double, radiusMeters: Int = 3000): String {
        val around = "around:$radiusMeters,$lat,$lng"
        return """
            [out:json][timeout:25];
            (
              way["golf"="green"]($around);
              way["golf"="hole"]($around);
              way["leisure"="golf_course"]($around);
              relation["leisure"="golf_course"]($around);
            );
            out geom;
        """.trimIndent()
    }
}
