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

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Insert
    suspend fun insertHole(hole: HoleEntity): Long

    @Update
    suspend fun updateHole(hole: HoleEntity)

    @Delete
    suspend fun deleteHole(hole: HoleEntity)

    @Query("SELECT * FROM holes WHERE id = :holeId LIMIT 1")
    suspend fun getHole(holeId: Long): HoleEntity?

    @Query("SELECT MAX(holeNumber) FROM holes WHERE courseId = :courseId")
    suspend fun getMaxHoleNumber(courseId: Long): Int?
}
