package com.earlln.golfriend.util

import com.earlln.golfriend.data.HoleEntity

/** A hole you could be playing right now, and how far off it you are. */
data class NearbyHole(val hole: HoleEntity, val distanceMeters: Double)

/**
 * Works out which holes you are standing on or beside, so nothing has to be
 * picked by hand.
 *
 * A hole is matched by distance to its centre line (tee to green) rather than to
 * the green alone: standing on a tee is as much "on the hole" as standing on the
 * fairway, and the tee of one hole is often nearer another hole's green. Holes
 * run alongside each other, so more than one is usually in range — they are all
 * returned, nearest first, and the round screen shows them rather than guessing.
 */
object HoleFinder {

    /** Close enough to be worth offering as the hole you are on. */
    const val NEARBY_RADIUS_METERS = 500.0

    fun findNearby(
        holes: List<HoleEntity>,
        position: LatLng,
        radiusMeters: Double = NEARBY_RADIUS_METERS
    ): List<NearbyHole> {
        return holes
            .mapNotNull { hole -> distanceTo(hole, position)?.let { NearbyHole(hole, it) } }
            .filter { it.distanceMeters <= radiusMeters }
            .sortedBy { it.distanceMeters }
    }

    /** The single closest hole, however far away it is. */
    fun nearest(holes: List<HoleEntity>, position: LatLng): NearbyHole? {
        return holes
            .mapNotNull { hole -> distanceTo(hole, position)?.let { NearbyHole(hole, it) } }
            .minByOrNull { it.distanceMeters }
    }

    /** How far [position] is from playing [hole], or null when the hole has no coordinates at all. */
    fun distanceTo(hole: HoleEntity, position: LatLng): Double? {
        val tee = latLngOrNull(hole.teeLat, hole.teeLng)
        val green = latLngOrNull(hole.centerLat, hole.centerLng)
            ?: latLngOrNull(hole.frontLat, hole.frontLng)
            ?: latLngOrNull(hole.backLat, hole.backLng)

        if (tee != null && green != null) {
            return GeoMath.distanceToSegmentMeters(position, tee, green)
        }
        return listOfNotNull(tee, green).minOfOrNull { point ->
            DistanceUtil.distanceMeters(position.lat, position.lng, point.lat, point.lng)
        }
    }

    private fun latLngOrNull(lat: Double?, lng: Double?): LatLng? =
        if (lat != null && lng != null) LatLng(lat, lng) else null
}
