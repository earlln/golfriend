package com.earlln.golfriend.util

import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.data.HoleEntity

object CourseFinder {

    /** Nearest recorded course to (lat, lng), based on the closest recorded pin of any hole. */
    fun findNearest(courses: List<CourseWithHoles>, lat: Double, lng: Double): CourseWithHoles? {
        return courses
            .filter { it.holes.any(HoleEntity::hasAnyPin) }
            .minByOrNull { course -> minDistanceToCourse(course, lat, lng) }
    }

    /** Distance to the nearest recorded pin of [course], or [Double.MAX_VALUE] when it has none. */
    fun distanceMetersTo(course: CourseWithHoles, lat: Double, lng: Double): Double =
        minDistanceToCourse(course, lat, lng)

    private fun minDistanceToCourse(course: CourseWithHoles, lat: Double, lng: Double): Double {
        return course.holes
            .flatMap { hole -> recordedPins(hole) }
            .minOfOrNull { (pLat, pLng) -> DistanceUtil.distanceMeters(lat, lng, pLat, pLng) }
            ?: Double.MAX_VALUE
    }

    private fun recordedPins(hole: HoleEntity): List<Pair<Double, Double>> {
        val pins = mutableListOf<Pair<Double, Double>>()
        if (hole.frontLat != null && hole.frontLng != null) pins += hole.frontLat to hole.frontLng
        if (hole.centerLat != null && hole.centerLng != null) pins += hole.centerLat to hole.centerLng
        if (hole.backLat != null && hole.backLng != null) pins += hole.backLat to hole.backLng
        return pins
    }
}
