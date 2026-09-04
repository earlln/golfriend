package com.earlln.golfriend.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earlln.golfriend.R
import com.earlln.golfriend.aim.BallRange
import com.earlln.golfriend.aim.BallRangeEstimator
import com.earlln.golfriend.aim.DeviceOrientation
import com.earlln.golfriend.aim.DeviceOrientationTracker
import com.earlln.golfriend.ui.components.CameraPreview
import com.earlln.golfriend.util.GeoMath
import com.earlln.golfriend.viewmodel.RoundViewModel
import kotlin.math.roundToInt

/**
 * Aim the back camera at the ball and turn the tilt of the device into a ball
 * coordinate: the crosshair is the camera axis, so the depression angle below
 * the horizon plus the height the tablet is held at gives the ground distance,
 * and the compass gives the direction.
 */
@Composable
fun AimScreen(
    viewModel: RoundViewModel,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val tracker = remember { DeviceOrientationTracker(context) }
    val orientation by produceState<DeviceOrientation?>(initialValue = null, tracker) {
        if (tracker.isAvailable) tracker.observeOrientation().collect { value = it }
    }

    var hasCameraPermission by rememberSaveable {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraSkipped by rememberSaveable { mutableStateOf(false) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraSkipped = !granted
    }

    val range = orientation?.let {
        BallRangeEstimator.estimate(it.elevationDegrees, uiState.deviceHeightMeters)
    }
    val trueBearingDegrees = orientation?.let {
        GeoMath.normalizeDegrees(it.azimuthDegrees + uiState.magneticDeclinationDegrees)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val isWide = maxWidth > maxHeight

        if (hasCameraPermission) {
            CameraPreview(modifier = Modifier.fillMaxSize())
        }
        AimCrosshair(modifier = Modifier.fillMaxSize())

        if (!hasCameraPermission && !cameraSkipped) {
            CameraPermissionOverlay(
                onGrant = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                onSkip = { cameraSkipped = true },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Text(
            text = stringResource(R.string.aim_instruction),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )

        AimPanel(
            range = range,
            orientation = orientation,
            trueBearingDegrees = trueBearingDegrees,
            deviceHeightMeters = uiState.deviceHeightMeters,
            hasPosition = uiState.isPositionReady,
            sensorAvailable = tracker.isAvailable,
            onDeviceHeightChange = viewModel::setDeviceHeight,
            onConfirm = {
                if (trueBearingDegrees != null && range != null) {
                    viewModel.setBallFromAim(trueBearingDegrees, range.meters)
                    onDone()
                }
            },
            onCancel = onDone,
            modifier = if (isWide) {
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(360.dp)
                    .padding(16.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
            }
        )
    }
}

@Composable
private fun AimCrosshair(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val arm = size.minDimension * 0.08f
        val gap = arm * 0.35f
        val color = Color(0xFFF2C94C)

        drawCircle(color = color, radius = gap, center = center, style = Stroke(width = 3f))
        // Four ticks pointing at the centre ring, leaving the ball itself visible.
        val directions = listOf(Offset(-1f, 0f), Offset(1f, 0f), Offset(0f, -1f), Offset(0f, 1f))
        directions.forEach { direction ->
            drawLine(
                color = color,
                start = center + Offset(direction.x * gap * 1.6f, direction.y * gap * 1.6f),
                end = center + Offset(direction.x * arm, direction.y * arm),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CameraPermissionOverlay(
    onGrant: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(24.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.camera_permission_rationale),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Button(onClick = onGrant) {
            Text(stringResource(R.string.camera_permission_grant))
        }
        OutlinedButton(onClick = onSkip) {
            Text(stringResource(R.string.camera_skip))
        }
    }
}

@Composable
private fun AimPanel(
    range: BallRange?,
    orientation: DeviceOrientation?,
    trueBearingDegrees: Double?,
    deviceHeightMeters: Double,
    hasPosition: Boolean,
    sensorAvailable: Boolean,
    onDeviceHeightChange: (Double) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.aim_estimated_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = range?.let { "${it.meters.roundToInt()}" } ?: "–",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.unit_meter),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
            )
        }
        if (range != null) {
            Text(
                text = range.maxMeters?.let {
                    stringResource(R.string.aim_range_format, range.minMeters.roundToInt(), it.roundToInt())
                } ?: stringResource(R.string.aim_range_open_format, range.minMeters.roundToInt()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (orientation != null && trueBearingDegrees != null) {
            Text(
                text = stringResource(
                    R.string.aim_readout_format,
                    trueBearingDegrees.roundToInt(),
                    -orientation.elevationDegrees
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AimWarnings(
            range = range,
            orientation = orientation,
            hasPosition = hasPosition,
            sensorAvailable = sensorAvailable
        )

        Text(
            text = stringResource(R.string.device_height_format, deviceHeightMeters),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = deviceHeightMeters.toFloat(),
            onValueChange = { onDeviceHeightChange(it.toDouble()) },
            valueRange = 0.5f..2.2f,
            steps = 33
        )
        Text(
            text = stringResource(R.string.device_height_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = onConfirm,
                enabled = range != null && hasPosition,
                modifier = Modifier.weight(1.6f)
            ) {
                Text(stringResource(R.string.aim_confirm))
            }
        }
    }
}

@Composable
private fun AimWarnings(
    range: BallRange?,
    orientation: DeviceOrientation?,
    hasPosition: Boolean,
    sensorAvailable: Boolean
) {
    val warnings = buildList {
        if (!sensorAvailable) add(stringResource(R.string.aim_no_sensor))
        if (!hasPosition) add(stringResource(R.string.aim_no_position))
        if (sensorAvailable && orientation != null && range == null) {
            add(
                stringResource(
                    R.string.aim_too_flat,
                    BallRangeEstimator.MAX_RANGE_METERS.roundToInt()
                )
            )
        }
        if (orientation?.needsCompassCalibration == true) {
            add(stringResource(R.string.aim_compass_warning))
        }
        add(stringResource(R.string.aim_accuracy_note))
    }

    warnings.forEach { warning ->
        Text(
            text = warning,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
