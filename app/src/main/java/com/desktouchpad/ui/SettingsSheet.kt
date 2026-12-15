package com.desktouchpad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.desktouchpad.model.BackendPreference
import com.desktouchpad.model.TouchpadSettings
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: TouchpadSettings,
    onUpdateSettings: (TouchpadSettings) -> Unit,
    onBackendChanged: (BackendPreference) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Touchpad Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            // Pointer Sensitivity
            SliderRow(
                label = "Pointer Sensitivity",
                valueText = String.format(Locale.US, "%.1fx", settings.pointerSensitivity),
                value = settings.pointerSensitivity,
                valueRange = 0.5f..4.5f,
                onValueChange = { onUpdateSettings(settings.copy(pointerSensitivity = it)) },
            )

            ToggleRow(
                title = "Pointer Acceleration",
                subtitle = "Move faster across external monitors on quick swipes",
                checked = settings.pointerAcceleration,
                onCheckedChange = { onUpdateSettings(settings.copy(pointerAcceleration = it)) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Scroll Sensitivity
            SliderRow(
                label = "Two-Finger Scroll Speed",
                valueText = String.format(Locale.US, "%.1fx", settings.scrollSensitivity),
                value = settings.scrollSensitivity,
                valueRange = 0.4f..3.5f,
                onValueChange = { onUpdateSettings(settings.copy(scrollSensitivity = it)) },
            )

            ToggleRow(
                title = "Natural Scrolling",
                subtitle = "Content follows finger direction",
                checked = settings.naturalScroll,
                onCheckedChange = { onUpdateSettings(settings.copy(naturalScroll = it)) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            ToggleRow(
                title = "Tap to Click",
                subtitle = "1-finger tap = Left · 2-finger tap = Right · 3-finger tap = Middle",
                checked = settings.tapToClick,
                onCheckedChange = { onUpdateSettings(settings.copy(tapToClick = it)) },
            )

            ToggleRow(
                title = "Tap and Drag",
                subtitle = "Double-tap and hold on the touchpad to drag windows or text",
                checked = settings.tapAndDrag,
                enabled = settings.tapToClick,
                onCheckedChange = { onUpdateSettings(settings.copy(tapAndDrag = it)) },
            )

            ToggleRow(
                title = "Haptic Feedback",
                subtitle = "Subtle vibration on clicks and taps",
                checked = settings.hapticFeedback,
                onCheckedChange = { onUpdateSettings(settings.copy(hapticFeedback = it)) },
            )

            ToggleRow(
                title = "Keep Screen Awake",
                subtitle = "Prevent phone display from sleeping while virtual mouse is active",
                checked = settings.keepScreenOn,
                onCheckedChange = { onUpdateSettings(settings.copy(keepScreenOn = it)) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Text(
                text = "UHID Mouse Backend",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BackendPreference.entries.forEach { option ->
                    val label = when (option) {
                        BackendPreference.AUTO -> "Auto"
                        BackendPreference.SHIZUKU -> "Shizuku"
                        BackendPreference.ROOT -> "Root"
                    }
                    FilterChip(
                        selected = settings.backendPreference == option,
                        onClick = {
                            if (settings.backendPreference != option) {
                                onUpdateSettings(settings.copy(backendPreference = option))
                                onBackendChanged(option)
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }
            Text(
                text = "Auto tries Shizuku (Wireless ADB, no root needed) first and falls back to Root (`su`) to create a real Linux `/dev/uhid` mouse device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
