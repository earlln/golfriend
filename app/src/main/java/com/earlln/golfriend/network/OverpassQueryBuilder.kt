package com.earlln.golfriend.network

/** Builds an Overpass QL query for golf features (OSM golf=* tagging scheme) near a point. */
object OverpassQueryBuilder {

    fun nearbyGolfQuery(lat: Double, lng: Double, radiusMeters: Int = 2000): String {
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
