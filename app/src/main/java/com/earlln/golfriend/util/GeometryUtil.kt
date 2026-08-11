package com.earlln.golfriend.util

/** Simple planar-ish helpers for small polygons (a golf green), good enough at this scale. */
object GeometryUtil {

    fun centroid(points: List<LatLng>): LatLng {
        require(points.isNotEmpty())
        val lat = points.sumOf { it.lat } / points.size
        val lng = points.sumOf { it.lng } / points.size
        return LatLng(lat, lng)
    }

    fun nearestTo(points: List<LatLng>, reference: LatLng): LatLng {
        require(points.isNotEmpty())
        return points.minByOrNull { DistanceUtil.distanceMeters(reference.lat, reference.lng, it.lat, it.lng) }!!
    }

    fun farthestFrom(points: List<LatLng>, reference: LatLng): LatLng {
        require(points.isNotEmpty())
        return points.maxByOrNull { DistanceUtil.distanceMeters(reference.lat, reference.lng, it.lat, it.lng) }!!
    }
}
