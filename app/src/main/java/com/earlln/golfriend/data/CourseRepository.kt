package com.earlln.golfriend.data

import kotlinx.coroutines.flow.Flow

enum class PinType { FRONT, CENTER, BACK }

class CourseRepository(private val dao: CourseDao) {

    fun observeCourses(): Flow<List<CourseWithHoles>> = dao.observeCoursesWithHoles()

    suspend fun addCourse(name: String): Long {
        return dao.insertCourse(CourseEntity(name = name))
    }

    suspend fun deleteCourse(course: CourseEntity) {
        dao.deleteCourse(course)
    }

    suspend fun addHole(courseId: Long, holeNumber: Int): Long {
        return dao.insertHole(HoleEntity(courseId = courseId, holeNumber = holeNumber))
    }

    suspend fun nextHoleNumber(courseId: Long): Int {
        return (dao.getMaxHoleNumber(courseId) ?: 0) + 1
    }

    suspend fun deleteHole(hole: HoleEntity) {
        dao.deleteHole(hole)
    }

    suspend fun recordPin(holeId: Long, pinType: PinType, lat: Double, lng: Double) {
        val hole = dao.getHole(holeId) ?: return
        val updated = when (pinType) {
            PinType.FRONT -> hole.copy(frontLat = lat, frontLng = lng)
            PinType.CENTER -> hole.copy(centerLat = lat, centerLng = lng)
            PinType.BACK -> hole.copy(backLat = lat, backLng = lng)
        }
        dao.updateHole(updated)
    }
}
