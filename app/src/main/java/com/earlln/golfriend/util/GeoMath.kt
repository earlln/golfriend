package com.earlln.golfriend.util

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Bearings and offsets on the sphere, plus a flat local frame for drawing a
 * single hole. Distances here are hole-sized (a few hundred metres), so the
 * local frame's equirectangular approximation is well under a metre off.
 */
object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /** Initial bearing from [from] to [to], degrees clockwise from true north, in [0, 360). */
    fun bearingDegrees(from: LatLng, to: LatLng): Double {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return normalizeDegrees(Math.toDegrees(atan2(y, x)))
    }

    /** The point [distanceMeters] away from [from] along [bearingDegrees] (clockwise from true north). */
    fun destination(from: LatLng, bearingDegrees: Double, distanceMeters: Double): LatLng {
        val angular = distanceMeters / EARTH_RADIUS_METERS
        val bearing = Math.toRadians(bearingDegrees)
        val lat1 = Math.toRadians(from.lat)
        val lng1 = Math.toRadians(from.lng)

        val lat2 = asin(sin(lat1) * cos(angular) + cos(lat1) * sin(angular) * cos(bearing))
        val lng2 = lng1 + atan2(
            sin(bearing) * sin(angular) * cos(lat1),
            cos(angular) - sin(lat1) * sin(lat2)
        )
        return LatLng(Math.toDegrees(lat2), normalizeLongitude(Math.toDegrees(lng2)))
    }

    /** Metres east/north of [origin]. Only meaningful within a few km of it. */
    fun toLocalMeters(origin: LatLng, point: LatLng): LocalPoint {
        val east = Math.toRadians(point.lng - origin.lng) * cos(Math.toRadians(origin.lat)) * EARTH_RADIUS_METERS
        val north = Math.toRadians(point.lat - origin.lat) * EARTH_RADIUS_METERS
        return LocalPoint(east, north)
    }

    /** Inverse of [toLocalMeters]. */
    fun fromLocalMeters(origin: LatLng, eastMeters: Double, northMeters: Double): LatLng {
        val lat = origin.lat + Math.toDegrees(northMeters / EARTH_RADIUS_METERS)
        val lng = origin.lng +
            Math.toDegrees(eastMeters / (EARTH_RADIUS_METERS * cos(Math.toRadians(origin.lat))))
        return LatLng(lat, normalizeLongitude(lng))
    }

    /**
     * Shortest distance from [point] to the segment [a]–[b]. Worked in the local
     * frame centred on [point], so the point itself is the origin and the whole
     * thing is one clamped projection.
     */
    fun distanceToSegmentMeters(point: LatLng, a: LatLng, b: LatLng): Double {
        val pa = toLocalMeters(point, a)
        val pb = toLocalMeters(point, b)
        val abEast = pb.east - pa.east
        val abNorth = pb.north - pa.north
        val lengthSquared = abEast * abEast + abNorth * abNorth
        if (lengthSquared < 1e-6) return hypot(pa.east, pa.north)

        val t = (-(pa.east * abEast + pa.north * abNorth) / lengthSquared).coerceIn(0.0, 1.0)
        return hypot(pa.east + t * abEast, pa.north + t * abNorth)
    }

    fun normalizeDegrees(degrees: Double): Double {
        val wrapped = degrees % 360.0
        return if (wrapped < 0) wrapped + 360.0 else wrapped
    }

    private fun normalizeLongitude(degrees: Double): Double {
        var lng = degrees
        while (lng > 180.0) lng -= 360.0
        while (lng < -180.0) lng += 360.0
        return lng
    }
}

/** Metres east/north of some origin, for flat drawing of one hole. */
data class LocalPoint(val east: Double, val north: Double)
