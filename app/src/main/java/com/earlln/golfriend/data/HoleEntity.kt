package com.earlln.golfriend.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "holes",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class HoleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val courseId: Long,
    val holeNumber: Int,
    val frontLat: Double? = null,
    val frontLng: Double? = null,
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val backLat: Double? = null,
    val backLng: Double? = null,
    /** Par, when the imported data carries it. */
    val par: Int? = null,
    /** Played length of the hole along its centre line, in metres. */
    val lengthMeters: Double? = null,
    /** The tee end of the hole's centre line — used to tell which hole you are standing on. */
    val teeLat: Double? = null,
    val teeLng: Double? = null
) {
    val hasAnyPin: Boolean
        get() = frontLat != null || centerLat != null || backLat != null
}
