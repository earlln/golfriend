package com.earlln.golfriend.data

import com.earlln.golfriend.util.LatLng
import kotlinx.coroutines.flow.Flow

enum class PinType { FRONT, CENTER, BACK }

data class ImportedHole(
    val number: Int,
    val front: LatLng?,
    val center: LatLng?,
    val back: LatLng?
)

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

    /** Creates or updates a course by name, filling in each hole's recorded pins from [holes]. */
    suspend fun importCourse(name: String, holes: List<ImportedHole>): Long {
        val courseId = dao.findCourseIdByName(name) ?: dao.insertCourse(CourseEntity(name = name))
        holes.forEach { imported ->
            val existing = dao.getHoleByCourseAndNumber(courseId, imported.number)
            val merged = (existing ?: HoleEntity(courseId = courseId, holeNumber = imported.number)).copy(
                frontLat = imported.front?.lat ?: existing?.frontLat,
                frontLng = imported.front?.lng ?: existing?.frontLng,
                centerLat = imported.center?.lat ?: existing?.centerLat,
                centerLng = imported.center?.lng ?: existing?.centerLng,
                backLat = imported.back?.lat ?: existing?.backLat,
                backLng = imported.back?.lng ?: existing?.backLng
            )
            if (existing != null) dao.updateHole(merged) else dao.insertHole(merged)
        }
        return courseId
    }
}
