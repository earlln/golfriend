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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.earlln.golfriend.ui.components.HoleSelectorRow
import com.earlln.golfriend.ui.components.PinDistanceCard
import com.earlln.golfriend.ui.components.PinDistanceRow
import com.earlln.golfriend.ui.theme.appBackground
import com.earlln.golfriend.ui.theme.glassSurface
import com.earlln.golfriend.util.LatLng
import com.earlln.golfriend.util.NearbyHole
import com.earlln.golfriend.viewmodel.BallSource
import com.earlln.golfriend.viewmodel.ReferenceMode
import com.earlln.golfriend.viewmodel.RoundUiState
import com.earlln.golfriend.viewmodel.RoundViewModel
import kotlin.math.roundToInt

/** Callbacks the round layouts need, bundled so the layout signatures stay readable. */
private class RoundActions(
    val onCourseSelected: (Long?) -> Unit,
    val onHoleSelected: (Long) -> Unit,
    val onResumeAutoHole: () -> Unit,
    val onReferenceSelected: (ReferenceMode) -> Unit,
    val onPickBallOnMap: (LatLng) -> Unit,
    val onClearBall: () -> Unit,
    val onAimBall: () -> Unit,
    val onRetryImport: () -> Unit,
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

    // Nothing imported covers where we are, so go and fetch it — no hole data is
    // typed in by hand any more.
    LaunchedEffect(uiState.needsCourseImport) {
        if (uiState.needsCourseImport) viewModel.importCourseForCurrentPosition()
    }

    val actions = RoundActions(
        onCourseSelected = viewModel::selectCourse,
        onHoleSelected = viewModel::selectHole,
        onResumeAutoHole = viewModel::resumeAutoHole,
        onReferenceSelected = viewModel::setReferenceMode,
        onPickBallOnMap = viewModel::setBallFromMap,
        onClearBall = viewModel::clearBall,
        onAimBall = onAimBall,
        onRetryImport = { viewModel.importCourseForCurrentPosition(force = true) },
        onOpenSettings = { showSettings = true },
        onManageCourses = onManageCourses
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .appBackground()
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
                !uiState.hasAnyCourses -> NoCourseDataContent(
                    uiState = uiState,
                    onRetryImport = actions.onRetryImport,
                    onOpenSettings = actions.onOpenSettings,
                    onManageCourses = onManageCourses
                )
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
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 2.dp)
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(0.32f)
        ) {
            CourseHeader(uiState = uiState, actions = actions)

            if (uiState.testModeEnabled) {
                HoleSelectorRow(
                    holes = uiState.selectedCourse?.sortedHoles.orEmpty(),
                    selectedHoleId = uiState.selectedHole?.id,
                    onHoleSelected = actions.onHoleSelected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
            }

            Box(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                .weight(0.68f),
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
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        CourseHeader(uiState = uiState, actions = actions)

        if (uiState.testModeEnabled) {
            HoleSelectorRow(
                holes = uiState.selectedCourse?.sortedHoles.orEmpty(),
                selectedHoleId = uiState.selectedHole?.id,
                onHoleSelected = actions.onHoleSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )
        }

        Box(modifier = Modifier.padding(top = 10.dp)) {
            ReferenceBar(uiState = uiState, actions = actions)
        }

        HoleGraphic(
            uiState = uiState,
            onPickBall = actions.onPickBallOnMap,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(top = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp),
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
                .padding(top = 10.dp),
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

/**
 * Course, hole, par and length — all read from where you are standing. The course
 * can only be picked by hand in test mode; on the course it is whichever one you
 * are at.
 */
@Composable
private fun CourseHeader(
    uiState: RoundUiState,
    actions: RoundActions,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box {
            Text(
                text = uiState.selectedCourse?.course?.name ?: stringResource(R.string.no_course_found),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clickable(enabled = uiState.testModeEnabled) { expanded = true }
                    .padding(vertical = 2.dp)
            )
            if (uiState.testModeEnabled) {
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.course_auto)) },
                        onClick = {
                            actions.onCourseSelected(null)
                            expanded = false
                        }
                    )
                    uiState.courses.forEach { course: CourseWithHoles ->
                        DropdownMenuItem(
                            text = { Text(course.course.name) },
                            onClick = {
                                actions.onCourseSelected(course.course.id)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = uiState.selectedHole
                    ?.let { stringResource(R.string.hole_label_format, it.holeNumber) }
                    ?: stringResource(R.string.hole_none),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = holeFactsText(uiState),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Holes run alongside each other, so where more than one is in range the
        // choice is shown rather than guessed at.
        if (!uiState.testModeEnabled && uiState.nearbyHoles.size >= 2) {
            NearbyHoleChips(
                nearbyHoles = uiState.nearbyHoles,
                selectedHoleId = uiState.selectedHole?.id,
                onHoleSelected = actions.onHoleSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }

        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = statusText(uiState),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!uiState.isHoleAuto) {
                Text(
                    text = stringResource(R.string.hole_auto_resume),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = actions.onResumeAutoHole)
                        .padding(horizontal = 4.dp)
                )
            }
            if (uiState.importState.isError) {
                Text(
                    text = stringResource(R.string.import_retry),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = actions.onRetryImport)
                        .padding(horizontal = 4.dp)
                )
            }
        }
    }
}

/** Par and played length of the hole you are on. */
@Composable
private fun holeFactsText(uiState: RoundUiState): String {
    val par = uiState.holePar?.let { stringResource(R.string.par_format, it) }
    val length = uiState.holeLengthMeters?.let {
        stringResource(R.string.hole_length_format, it.roundToInt())
    }
    return listOfNotNull(par, length).joinToString(" · ")
}

/** One line saying where the numbers are coming from right now. */
@Composable
private fun statusText(uiState: RoundUiState): String {
    val total = uiState.courseTotalPar?.let { par ->
        uiState.courseTotalLengthMeters?.let { length ->
            stringResource(R.string.course_total_format, par, length.roundToInt())
        }
    }
    val importMessage = uiState.importState.message
    return when {
        uiState.testModeEnabled -> stringResource(R.string.test_mode_badge)
        uiState.importState.isLoading -> stringResource(R.string.importing_course)
        importMessage != null -> importMessage
        !uiState.isGpsReady -> stringResource(R.string.searching_location)
        !uiState.isOnCourse -> stringResource(R.string.off_course_hint)
        !uiState.isHoleAuto -> total ?: ""
        else -> total ?: stringResource(R.string.hole_auto_badge)
    }
}

/** Every hole within range, nearest first, so an ambiguous position is a choice and not a guess. */
@Composable
private fun NearbyHoleChips(
    nearbyHoles: List<NearbyHole>,
    selectedHoleId: Long?,
    onHoleSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(nearbyHoles, key = { it.hole.id }) { candidate ->
            val selected = candidate.hole.id == selectedHoleId
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .then(
                        if (selected) {
                            Modifier.background(MaterialTheme.colorScheme.primary, shape)
                        } else {
                            Modifier.glassSurface(shape)
                        }
                    )
                    .clickable { onHoleSelected(candidate.hole.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = listOfNotNull(
                        stringResource(R.string.hole_label_format, candidate.hole.holeNumber),
                        candidate.hole.par?.let { stringResource(R.string.par_format, it) }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${candidate.distanceMeters.roundToInt()}m",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .then(
                when {
                    selected -> Modifier.background(MaterialTheme.colorScheme.primary, shape)
                    enabled -> Modifier.glassSurface(shape)
                    else -> Modifier.glassSurface(shape, tintAlpha = 0.05f, borderAlpha = 0.08f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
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
                .glassSurface(RoundedCornerShape(24.dp))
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

/** Nothing has been imported yet: say what is happening rather than asking for data entry. */
@Composable
private fun NoCourseDataContent(
    uiState: RoundUiState,
    onRetryImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onManageCourses: () -> Unit
) {
    val importMessage = uiState.importState.message

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = when {
                uiState.importState.isLoading -> stringResource(R.string.importing_course)
                importMessage != null -> importMessage
                !uiState.isGpsReady -> stringResource(R.string.searching_location)
                else -> stringResource(R.string.courses_empty_hint)
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            onClick = onRetryImport,
            enabled = !uiState.importState.isLoading && uiState.isGpsReady,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.import_nearby_button),
                style = MaterialTheme.typography.titleLarge
            )
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onManageCourses) {
                Text(stringResource(R.string.manage_courses))
            }
            // Reachable here too: with nothing imported, this is the only screen
            // shown, and test mode has to be switchable from it.
            OutlinedButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.settings_button))
            }
        }
    }
}
