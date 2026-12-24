package com.earlln.golfriend.data

import com.earlln.golfriend.util.LatLng
import kotlinx.coroutines.flow.Flow

enum class PinType { FRONT, CENTER, BACK }

/** One hole as imported from OpenStreetMap. */
data class ImportedHole(
    val number: Int,
    val front: LatLng?,
    val center: LatLng?,
    val back: LatLng?,
    val par: Int? = null,
    val lengthMeters: Double? = null,
    val tee: LatLng? = null
)

class CourseRepository(private val dao: CourseDao) {

    fun observeCourses(): Flow<List<CourseWithHoles>> = dao.observeCoursesWithHoles()

    suspend fun deleteCourse(course: CourseEntity) {
        dao.deleteCourse(course)
    }

    /**
     * Saves a pin at the coordinate you are standing on. This is the fallback
     * for a course OSM knows only as an outline: nothing is typed in, the
     * position is the input.
     */
    suspend fun recordPin(holeId: Long, pinType: PinType, lat: Double, lng: Double) {
        val hole = dao.getHole(holeId) ?: return
        val updated = when (pinType) {
            PinType.FRONT -> hole.copy(frontLat = lat, frontLng = lng)
            PinType.CENTER -> hole.copy(centerLat = lat, centerLng = lng)
            PinType.BACK -> hole.copy(backLat = lat, backLng = lng)
        }
        dao.updateHole(updated)
    }

    /**
     * Creates a course that has no hole data yet, with a full round of empty
     * holes waiting to be recorded. Holes with no coordinates are ignored
     * everywhere until a pin lands on them.
     */
    suspend fun createCourseWithEmptyHoles(name: String, holeCount: Int = 18): Long {
        val courseId = dao.findCourseIdByName(name) ?: dao.insertCourse(CourseEntity(name = name))
        (1..holeCount).forEach { number ->
            if (dao.getHoleByCourseAndNumber(courseId, number) == null) {
                dao.insertHole(HoleEntity(courseId = courseId, holeNumber = number))
            }
        }
        return courseId
    }

    /**
     * Creates or updates a course by name and fills in each hole from [holes].
     * Imported values win where present, so re-importing refreshes a course
     * without wiping facts this import happens not to carry.
     */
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
                backLng = imported.back?.lng ?: existing?.backLng,
                par = imported.par ?: existing?.par,
                lengthMeters = imported.lengthMeters ?: existing?.lengthMeters,
                teeLat = imported.tee?.lat ?: existing?.teeLat,
                teeLng = imported.tee?.lng ?: existing?.teeLng
            )
            if (existing != null) dao.updateHole(merged) else dao.insertHole(merged)
        }
        return courseId
    }
}
