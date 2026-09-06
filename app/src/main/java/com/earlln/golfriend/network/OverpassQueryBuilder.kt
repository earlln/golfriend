package com.earlln.golfriend.network

/** Builds an Overpass QL query for golf features (OSM golf=* tagging scheme) near a point. */
object OverpassQueryBuilder {

    /**
     * Golf courses whose name contains [name], anywhere. Used to pull a course
     * you are not standing at — trying the app at home, or loading tomorrow's
     * course tonight. `out center` gives one coordinate per course, which is
     * then fed back into [nearbyGolfQuery].
     */
    fun courseByNameQuery(name: String, limit: Int = 8): String {
        val escaped = name.trim().replace("\\", "\\\\").replace("\"", "\\\"")
        return """
            [out:json][timeout:25];
            (
              way["leisure"="golf_course"]["name"~"$escaped",i];
              relation["leisure"="golf_course"]["name"~"$escaped",i];
            );
            out center $limit;
        """.trimIndent()
    }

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
