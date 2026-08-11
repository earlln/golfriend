package com.earlln.golfriend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.earlln.golfriend.data.CourseRepository
import com.earlln.golfriend.location.LocationTracker

class GolFriendViewModelFactory(
    private val repository: CourseRepository,
    private val locationTracker: LocationTracker
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(RoundViewModel::class.java) ->
                RoundViewModel(repository, locationTracker) as T
            modelClass.isAssignableFrom(CourseEditViewModel::class.java) ->
                CourseEditViewModel(repository, locationTracker) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
        }
    }
}
