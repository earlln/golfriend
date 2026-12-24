package com.earlln.golfriend.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {

    @Transaction
    @Query("SELECT * FROM courses ORDER BY name ASC")
    fun observeCoursesWithHoles(): Flow<List<CourseWithHoles>>

    @Insert
    suspend fun insertCourse(course: CourseEntity): Long

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Insert
    suspend fun insertHole(hole: HoleEntity): Long

    @Update
    suspend fun updateHole(hole: HoleEntity)

    @Query("SELECT * FROM holes WHERE id = :holeId LIMIT 1")
    suspend fun getHole(holeId: Long): HoleEntity?

    @Query("SELECT id FROM courses WHERE name = :name LIMIT 1")
    suspend fun findCourseIdByName(name: String): Long?

    @Query("SELECT * FROM holes WHERE courseId = :courseId AND holeNumber = :holeNumber LIMIT 1")
    suspend fun getHoleByCourseAndNumber(courseId: Long, holeNumber: Int): HoleEntity?
}
