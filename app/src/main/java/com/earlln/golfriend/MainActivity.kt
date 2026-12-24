package com.earlln.golfriend

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.earlln.golfriend.ui.screens.AimScreen
import com.earlln.golfriend.ui.screens.CourseEditScreen
import com.earlln.golfriend.ui.screens.PinRecordScreen
import com.earlln.golfriend.ui.screens.RoundScreen
import com.earlln.golfriend.ui.theme.GolFriendTheme
import com.earlln.golfriend.ui.theme.appBackground
import com.earlln.golfriend.viewmodel.CourseEditViewModel
import com.earlln.golfriend.viewmodel.GolFriendViewModelFactory
import com.earlln.golfriend.viewmodel.RoundViewModel

private const val ROUTE_ROUND = "round"
private const val ROUTE_AIM = "aim_ball"
private const val ROUTE_RECORD_PINS = "record_pins"
private const val ROUTE_MANAGE_COURSES = "manage_courses"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, whatever the system is set to, so the status
        // and navigation bar icons are forced light over the gradient.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            GolFriendTheme {
                GolFriendApp()
            }
        }
    }
}

@Composable
private fun GolFriendApp() {
    val app = LocalContext.current.applicationContext as GolFriendApplication
    val factory = remember { GolFriendViewModelFactory(app.repository, app.locationTracker) }
    val navController = rememberNavController()
    // Held at the activity level so the round screen and the aiming screen
    // share one state: the ball placed while aiming is the ball the distances
    // are then measured from.
    val roundViewModel: RoundViewModel = viewModel(factory = factory)

    // Drawn edge to edge, so every screen is inset out from under the status
    // bar and the navigation bar — without this the bottom buttons sit behind
    // the system gesture bar and cannot be tapped.
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Painted before the inset padding so the gradient runs edge to edge,
            // behind the status and navigation bars as well.
            .appBackground()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        NavHost(navController = navController, startDestination = ROUTE_ROUND) {
            composable(ROUTE_ROUND) {
                RoundScreen(
                    viewModel = roundViewModel,
                    onManageCourses = { navController.navigate(ROUTE_MANAGE_COURSES) },
                    onAimBall = { navController.navigate(ROUTE_AIM) },
                    onRecordPins = { navController.navigate(ROUTE_RECORD_PINS) }
                )
            }
            composable(ROUTE_RECORD_PINS) {
                PinRecordScreen(
                    viewModel = roundViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_AIM) {
                AimScreen(
                    viewModel = roundViewModel,
                    onDone = { navController.popBackStack() }
                )
            }
            composable(ROUTE_MANAGE_COURSES) {
                val viewModel: CourseEditViewModel = viewModel(factory = factory)
                CourseEditScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
