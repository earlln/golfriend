package com.earlln.golfriend.network

import com.earlln.golfriend.util.LatLng
import org.json.JSONObject

data class OsmGreen(val holeNumber: Int?, val polygon: List<LatLng>)
data class OsmHoleLine(val holeNumber: Int?, val par: Int?, val points: List<LatLng>)

/** A golf course found by name, with one coordinate to fetch its holes from. */
data class OsmCourseHit(val name: String, val position: LatLng)

data class OsmGolfCourseData(
    val name: String?,
    val greens: List<OsmGreen>,
    val holeLines: List<OsmHoleLine>
)

/** Parses an Overpass `out geom;` JSON response using OSM's golf=* tagging scheme. */
object OsmGolfParser {

    /** Parses an `out center;` response: named golf courses and where each one is. */
    fun parseCourseSearch(json: String): List<OsmCourseHit> {
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val hits = mutableListOf<OsmCourseHit>()

        for (i in 0 until elements.length()) {
            val element = elements.getJSONObject(i)
            val name = element.optJSONObject("tags")?.optString("name", "")?.takeIf { it.isNotBlank() }
                ?: continue
            val center = element.optJSONObject("center")
            val lat = center?.optDouble("lat") ?: element.optDouble("lat", Double.NaN)
            val lng = center?.optDouble("lon") ?: element.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lng.isNaN()) continue

            if (hits.none { it.name == name }) hits += OsmCourseHit(name, LatLng(lat, lng))
        }
        return hits
    }

    fun parse(json: String): OsmGolfCourseData {
        val elements = JSONObject(json).optJSONArray("elements")
            ?: return OsmGolfCourseData(null, emptyList(), emptyList())

        var courseName: String? = null
        val greens = mutableListOf<OsmGreen>()
        val holeLines = mutableListOf<OsmHoleLine>()

        for (i in 0 until elements.length()) {
            val element = elements.getJSONObject(i)
            val tags = element.optJSONObject("tags") ?: JSONObject()

            if (courseName == null && tags.optString("leisure") == "golf_course") {
                tags.optString("name", "").takeIf { it.isNotBlank() }?.let { courseName = it }
            }

            val geometry = element.optJSONArray("geometry") ?: continue
            val points = ArrayList<LatLng>(geometry.length())
            for (j in 0 until geometry.length()) {
                val point = geometry.optJSONObject(j) ?: continue
                if (!point.has("lat") || !point.has("lon")) continue
                points += LatLng(point.getDouble("lat"), point.getDouble("lon"))
            }
            if (points.isEmpty()) continue

            val holeNumber = tags.optString("ref", "").trim().toIntOrNull()

            when (tags.optString("golf")) {
                "green" -> greens += OsmGreen(holeNumber, points)
                "hole" -> holeLines += OsmHoleLine(
                    holeNumber = holeNumber,
                    par = tags.optString("par", "").trim().toIntOrNull(),
                    points = points
                )
            }
        }

        return OsmGolfCourseData(courseName, greens, holeLines)
    }
}
