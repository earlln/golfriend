package com.earlln.golfriend.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earlln.golfriend.BuildConfig
import com.earlln.golfriend.R
import com.earlln.golfriend.data.CourseWithHoles
import com.earlln.golfriend.ui.components.GreenProfileGraphic
import com.earlln.golfriend.ui.components.HoleMapView
import com.earlln.golfriend.ui.components.HoleSelector
import com.earlln.golfriend.ui.components.HoleSelectorRow
import com.earlln.golfriend.ui.components.PinDistanceCard
import com.earlln.golfriend.ui.components.PinDistanceRow
import com.earlln.golfriend.util.LatLng
import com.earlln.golfriend.viewmodel.BallSource
import com.earlln.golfriend.viewmodel.ReferenceMode
import com.earlln.golfriend.viewmodel.RoundUiState
import com.earlln.golfriend.viewmodel.RoundViewModel
import kotlin.math.roundToInt

/** Callbacks the round layouts need, bundled so the layout signatures stay readable. */
private class RoundActions(
    val onCourseSelected: (Long?) -> Unit,
    val onHoleSelected: (Long) -> Unit,
    val onReferenceSelected: (ReferenceMode) -> Unit,
    val onPickBallOnMap: (LatLng) -> Unit,
    val onClearBall: () -> Unit,
    val onAimBall: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onManageCourses: () -> Unit
)

@Composable
fun RoundScreen(
    viewModel: RoundViewModel,
    onManageCourses: () -> Unit,
    onAimBall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showSettings by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        viewModel.setLocationPermissionGranted(granted)
    }

    LaunchedEffect(hasPermission) {
        viewModel.setLocationPermissionGranted(hasPermission)
    }

    val actions = RoundActions(
        onCourseSelected = viewModel::selectCourse,
        onHoleSelected = viewModel::selectHole,
        onReferenceSelected = viewModel::setReferenceMode,
        onPickBallOnMap = viewModel::setBallFromMap,
        onClearBall = viewModel::clearBall,
        onAimBall = onAimBall,
        onOpenSettings = { showSettings = true },
        onManageCourses = onManageCourses
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTitleBar()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                !hasPermission && !uiState.testModeEnabled -> PermissionRequestContent(
                    onRequestClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    onUseTestMode = { viewModel.setTestModeEnabled(true) }
                )
                !uiState.hasAnyCourses -> EmptyCoursesContent(onManageCourses = onManageCourses)
                else -> RoundContent(uiState = uiState, actions = actions)
            }
        }
    }

    if (showSettings) {
        RoundSettingsDialog(
            uiState = uiState,
            onTestModeChange = viewModel::setTestModeEnabled,
            onTestDistanceChange = viewModel::setTestDistance,
            onDeviceHeightChange = viewModel::setDeviceHeight,
            onDismiss = { showSettings = false }
        )
    }
}

/** App name and version, kept small so it never competes with the distance numbers. */
@Composable
private fun AppTitleBar(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.app_title_format, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun RoundContent(uiState: RoundUiState, actions: RoundActions) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            LandscapeRoundContent(uiState, actions)
        } else {
            PortraitRoundContent(uiState, actions)
        }
    }
}

@Composable
private fun LandscapeRoundContent(uiState: RoundUiState, actions: RoundActions) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(0.30f)
        ) {
            CourseHeader(uiState = uiState, onCourseSelected = actions.onCourseSelected)

            HoleSelector(
                holes = uiState.selectedCourse?.sortedHoles.orEmpty(),
                selectedHoleId = uiState.selectedHole?.id,
                onHoleSelected = actions.onHoleSelected,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = actions.onOpenSettings, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_button))
                }
                OutlinedButton(onClick = actions.onManageCourses, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.manage_courses))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(0.70f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ReferenceBar(uiState = uiState, actions = actions)

            HoleGraphic(
                uiState = uiState,
                onPickBall = actions.onPickBallOnMap,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.40f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.60f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PinDistanceCard(
                    label = stringResource(R.string.pin_back),
                    meters = uiState.distances?.backMeters,
                    accentColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                PinDistanceCard(
                    label = stringResource(R.string.pin_center),
                    meters = uiState.distances?.centerMeters,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                PinDistanceCard(
                    label = stringResource(R.string.pin_front),
                    meters = uiState.distances?.frontMeters,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PortraitRoundContent(uiState: RoundUiState, actions: RoundActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        CourseHeader(uiState = uiState, onCourseSelected = actions.onCourseSelected)

        HoleSelectorRow(
            holes = uiState.selectedCourse?.sortedHoles.orEmpty(),
            selectedHoleId = uiState.selectedHole?.id,
            onHoleSelected = actions.onHoleSelected,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        Box(modifier = Modifier.padding(top = 12.dp)) {
            ReferenceBar(uiState = uiState, actions = actions)
        }

        HoleGraphic(
            uiState = uiState,
            onPickBall = actions.onPickBallOnMap,
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(top = 12.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PinDistanceRow(
                label = stringResource(R.string.pin_back),
                meters = uiState.distances?.backMeters,
                accentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            PinDistanceRow(
                label = stringResource(R.string.pin_center),
                meters = uiState.distances?.centerMeters,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            PinDistanceRow(
                label = stringResource(R.string.pin_front),
                meters = uiState.distances?.frontMeters,
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = actions.onOpenSettings, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_button))
            }
            OutlinedButton(onClick = actions.onManageCourses, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.manage_courses))
            }
        }
    }
}

/** Course name plus the picker that overrides "nearest to me". */
@Composable
private fun CourseHeader(
    uiState: RoundUiState,
    onCourseSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = if (uiState.isCourseManuallySelected) {
                stringResource(R.string.course_label)
            } else {
                stringResource(R.string.nearest_course_label)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            Text(
                text = uiState.selectedCourse?.course?.name ?: stringResource(R.string.no_course_found),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clickable { expanded = true }
                    .padding(vertical = 4.dp)
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.course_auto)) },
                    onClick = {
                        onCourseSelected(null)
                        expanded = false
                    }
                )
                uiState.courses.forEach { course: CourseWithHoles ->
                    DropdownMenuItem(
                        text = { Text(course.course.name) },
                        onClick = {
                            onCourseSelected(course.course.id)
                            expanded = false
                        }
                    )
                }
            }
        }
        if (uiState.testModeEnabled) {
            Text(
                text = stringResource(R.string.test_mode_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (!uiState.isGpsReady) {
            Text(
                text = stringResource(R.string.searching_location),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Reference-point switch (me / ball) plus the two ways to place the ball. */
@Composable
private fun ReferenceBar(
    uiState: RoundUiState,
    actions: RoundActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.reference_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReferenceChip(
                label = stringResource(R.string.reference_me),
                selected = uiState.referenceMode == ReferenceMode.MY_POSITION,
                enabled = true,
                onClick = { actions.onReferenceSelected(ReferenceMode.MY_POSITION) },
                modifier = Modifier.weight(1f)
            )
            ReferenceChip(
                label = stringResource(R.string.reference_ball),
                selected = uiState.isMeasuringFromBall,
                enabled = uiState.ballPosition != null,
                onClick = { actions.onReferenceSelected(ReferenceMode.BALL) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(onClick = actions.onAimBall, modifier = Modifier.weight(2f)) {
                Text(stringResource(R.string.aim_ball_button))
            }
            if (uiState.ballPosition != null) {
                OutlinedButton(onClick = actions.onClearBall, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.clear_ball))
                }
            }
        }

        Text(
            text = ballStatusText(uiState),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun ballStatusText(uiState: RoundUiState): String {
    val ballDistance = uiState.ballFromMeMeters
    if (uiState.ballPosition == null || ballDistance == null) {
        return stringResource(R.string.ball_not_set)
    }
    val source = when (uiState.ballSource) {
        BallSource.CAMERA -> stringResource(R.string.ball_source_camera)
        BallSource.MAP -> stringResource(R.string.ball_source_map)
        null -> ""
    }
    val reference = if (uiState.isMeasuringFromBall) {
        stringResource(R.string.reference_ball_note)
    } else {
        stringResource(R.string.reference_me_note)
    }
    return "${stringResource(R.string.ball_from_me_format, ballDistance.roundToInt())} · $reference · $source"
}

@Composable
private fun ReferenceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        enabled -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = modifier
            .background(background, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

/** The hole drawn to scale when there is anything to draw, else the stylized icon. */
@Composable
private fun HoleGraphic(
    uiState: RoundUiState,
    onPickBall: (LatLng) -> Unit,
    modifier: Modifier = Modifier
) {
    val pins = uiState.selectedHolePins
    val hasPoints = pins.recorded.isNotEmpty() || uiState.myPosition != null

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
        ) {
            if (hasPoints) {
                HoleMapView(
                    pins = pins,
                    myPosition = uiState.myPosition,
                    ballPosition = uiState.ballPosition,
                    frontColor = MaterialTheme.colorScheme.secondary,
                    centerColor = MaterialTheme.colorScheme.primary,
                    backColor = MaterialTheme.colorScheme.error,
                    playerColor = MaterialTheme.colorScheme.onBackground,
                    ballColor = MaterialTheme.colorScheme.onPrimary,
                    onPickBall = onPickBall,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                GreenProfileGraphic(
                    hasFront = pins.front != null,
                    hasCenter = pins.center != null,
                    hasBack = pins.back != null,
                    backColor = MaterialTheme.colorScheme.error,
                    centerColor = MaterialTheme.colorScheme.primary,
                    frontColor = MaterialTheme.colorScheme.secondary,
                    playerColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = stringResource(R.string.map_pick_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun RoundSettingsDialog(
    uiState: RoundUiState,
    onTestModeChange: (Boolean) -> Unit,
    onTestDistanceChange: (Double) -> Unit,
    onDeviceHeightChange: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
        title = { Text(stringResource(R.string.test_mode_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.test_mode_description),
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.test_mode_toggle),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Switch(checked = uiState.testModeEnabled, onCheckedChange = onTestModeChange)
                }
                Text(
                    text = stringResource(
                        R.string.test_distance_format,
                        uiState.testDistanceMeters.roundToInt()
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = uiState.testDistanceMeters.toFloat(),
                    onValueChange = { onTestDistanceChange(it.toDouble()) },
                    valueRange = 10f..300f,
                    enabled = uiState.testModeEnabled
                )
                Text(
                    text = stringResource(R.string.device_height_format, uiState.deviceHeightMeters),
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = uiState.deviceHeightMeters.toFloat(),
                    onValueChange = { onDeviceHeightChange(it.toDouble()) },
                    valueRange = 0.5f..2.2f,
                    steps = 33
                )
                Text(
                    text = stringResource(R.string.device_height_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun PermissionRequestContent(
    onRequestClick: () -> Unit,
    onUseTestMode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.location_permission_rationale),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            onClick = onRequestClick,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.grant_permission),
                style = MaterialTheme.typography.titleLarge
            )
        }
        OutlinedButton(
            onClick = onUseTestMode,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text(stringResource(R.string.test_mode_enter))
        }
    }
}

@Composable
private fun EmptyCoursesContent(onManageCourses: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.courses_empty_hint),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            onClick = onManageCourses,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.add_course),
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}
