package com.earlln.golfriend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earlln.golfriend.R
import com.earlln.golfriend.data.HoleEntity
import com.earlln.golfriend.data.PinType
import com.earlln.golfriend.ui.components.HoleSelectorRow
import com.earlln.golfriend.ui.theme.glassSurface
import com.earlln.golfriend.viewmodel.RoundViewModel

/**
 * Records pin coordinates by standing on them.
 *
 * This is the fallback for a course OpenStreetMap maps only as an outline —
 * plenty of courses are mapped that way, and then your own GPS is the only
 * source of pin positions there is. Nothing is typed: you walk to the pin and
 * the position is the input.
 */
@Composable
fun PinRecordScreen(
    viewModel: RoundViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hole = uiState.selectedHole
    val pins = uiState.selectedHolePins

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_to_round),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = stringResource(R.string.record_pins_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = stringResource(R.string.record_pins_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )

        Text(
            text = stringResource(R.string.record_pick_hole),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
        HoleSelectorRow(
            holes = uiState.selectedCourse?.sortedHoles.orEmpty(),
            selectedHoleId = hole?.id,
            onHoleSelected = viewModel::selectHole,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        )

        Text(
            text = statusLine(uiState.canRecordPin, uiState.testModeEnabled, uiState.accuracyMeters),
            style = MaterialTheme.typography.titleMedium,
            color = if (uiState.canRecordPin) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
            modifier = Modifier.padding(top = 16.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RecordPinButton(
                label = stringResource(R.string.record_back_pin),
                recorded = pins.back != null,
                enabled = uiState.canRecordPin,
                onClick = { viewModel.recordPin(PinType.BACK) }
            )
            RecordPinButton(
                label = stringResource(R.string.record_center_pin),
                recorded = pins.center != null,
                enabled = uiState.canRecordPin,
                onClick = { viewModel.recordPin(PinType.CENTER) }
            )
            RecordPinButton(
                label = stringResource(R.string.record_front_pin),
                recorded = pins.front != null,
                enabled = uiState.canRecordPin,
                onClick = { viewModel.recordPin(PinType.FRONT) }
            )
        }

        Box(modifier = Modifier.weight(1f))

        Text(
            text = recordedSummary(uiState.selectedCourse?.holes.orEmpty()),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun statusLine(canRecord: Boolean, testMode: Boolean, accuracyMeters: Float?): String = when {
    testMode -> stringResource(R.string.record_blocked_test_mode)
    !canRecord -> stringResource(R.string.record_needs_gps)
    accuracyMeters != null -> stringResource(R.string.gps_accuracy_format, accuracyMeters)
    else -> ""
}

@Composable
private fun recordedSummary(holes: List<HoleEntity>): String {
    val recorded = holes.count { it.hasAnyPin }
    return stringResource(R.string.recorded_holes_format, recorded)
}

@Composable
private fun RecordPinButton(
    label: String,
    recorded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (recorded) {
                stringResource(R.string.pin_recorded)
            } else {
                stringResource(R.string.pin_not_recorded)
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (recorded) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        Button(onClick = onClick, enabled = enabled) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        }
    }
}
