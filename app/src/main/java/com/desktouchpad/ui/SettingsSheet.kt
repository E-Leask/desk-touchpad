package com.desktouchpad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.desktouchpad.BuildConfig
import com.desktouchpad.model.AppTheme
import com.desktouchpad.model.BackendPreference
import com.desktouchpad.model.ClickBarPosition
import com.desktouchpad.model.ConnectionState
import com.desktouchpad.model.DesktopDirection
import com.desktouchpad.model.ImmersiveMode
import com.desktouchpad.model.OrientationLock
import com.desktouchpad.model.TouchpadSettings
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: TouchpadSettings,
    connectionState: ConnectionState,
    isLandscape: Boolean,
    onUpdateSettings: (TouchpadSettings) -> Unit,
    onBackendChanged: (BackendPreference) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeClickBarPos = if (isLandscape) {
        settings.landscapeClickBarPosition
    } else {
        settings.portraitClickBarPosition
    }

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

            // Virtual Mouse Connection Control
            val isConnected = connectionState is ConnectionState.Connected
            val statusSummary = when (connectionState) {
                is ConnectionState.Connected -> "Active via ${connectionState.backend.displayName}"
                is ConnectionState.Connecting -> connectionState.detail
                is ConnectionState.ShizukuPermissionRequired -> "Shizuku permission required"
                is ConnectionState.Error -> connectionState.title
                is ConnectionState.Disconnected -> "Disconnected"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Virtual Mouse",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "$statusSummary · Long-press corner dot to toggle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isConnected) {
                    OutlinedButton(onClick = {
                        onDisconnect()
                        onDismiss()
                    }) {
                        Text("Disconnect")
                    }
                } else {
                    Button(onClick = {
                        onConnect()
                        onDismiss()
                    }) {
                        Text("Connect")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Appearance / Theme
            Text(
                text = "Theme",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppTheme.entries.forEach { appTheme ->
                    FilterChip(
                        selected = settings.theme == appTheme,
                        onClick = { onUpdateSettings(settings.copy(theme = appTheme)) },
                        label = { Text(appTheme.displayName) },
                    )
                }
            }
            val themeDescription = when (settings.theme) {
                AppTheme.MIDNIGHT -> "Deep dark slate touchpad with subtle blue highlights."
                AppTheme.RETRO_BEIGE -> "Vintage off-white beige hardware mouse palette with matte plastic bevels."
                AppTheme.SALMON -> "Dark and light salmon palette with subtle salmon scales, emblem watermark, and water ripples."
            }
            Text(
                text = themeDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Layout & Display
            Text(
                text = "Orientation Lock",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrientationLock.entries.forEach { lock ->
                    FilterChip(
                        selected = settings.orientationLock == lock,
                        onClick = { onUpdateSettings(settings.copy(orientationLock = lock)) },
                        label = { Text(lock.displayName) },
                    )
                }
            }
            Text(
                text = "Lock screen orientation independently of system auto-rotate (handy when resting the phone flat on a desk).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Immersive Full-Screen",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ImmersiveMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.immersiveMode == mode,
                        onClick = { onUpdateSettings(settings.copy(immersiveMode = mode)) },
                        label = { Text(mode.displayName) },
                    )
                }
            }
            Text(
                text = "Hides Android status and navigation bars to maximize touchpad area (swipe from screen edge to reveal).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = if (isLandscape) "Landscape Click Bar (Active)" else "Landscape Click Bar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClickBarPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = settings.landscapeClickBarPosition == pos,
                        onClick = { onUpdateSettings(settings.copy(landscapeClickBarPosition = pos)) },
                        label = { Text(pos.displayName) },
                    )
                }
            }

            Text(
                text = if (!isLandscape) "Portrait Click Bar (Active)" else "Portrait Click Bar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClickBarPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = settings.portraitClickBarPosition == pos,
                        onClick = { onUpdateSettings(settings.copy(portraitClickBarPosition = pos)) },
                        label = { Text(pos.displayName) },
                    )
                }
            }

            when (activeClickBarPos) {
                ClickBarPosition.BOTTOM -> {
                    SliderRow(
                        label = "Bottom Click Bar Height",
                        valueText = "${settings.bottomClickBarHeightDp.roundToInt()} dp",
                        value = settings.bottomClickBarHeightDp,
                        valueRange = 44f..140f,
                        onValueChange = {
                            onUpdateSettings(settings.copy(bottomClickBarHeightDp = it.roundToInt().toFloat()))
                        },
                    )
                }

                ClickBarPosition.LEFT, ClickBarPosition.RIGHT -> {
                    SliderRow(
                        label = "Side Click Bar Width",
                        valueText = "${settings.sideClickBarWidthDp.roundToInt()} dp",
                        value = settings.sideClickBarWidthDp,
                        valueRange = 56f..160f,
                        onValueChange = {
                            onUpdateSettings(settings.copy(sideClickBarWidthDp = it.roundToInt().toFloat()))
                        },
                    )
                }

                ClickBarPosition.HIDDEN -> Unit
            }

            if (activeClickBarPos != ClickBarPosition.HIDDEN) {
                SliderRow(
                    label = "Click Bar Dead-Zone Gap",
                    valueText = "${settings.clickBarGapDp.roundToInt()} dp",
                    value = settings.clickBarGapDp,
                    valueRange = 0f..28f,
                    onValueChange = {
                        onUpdateSettings(settings.copy(clickBarGapDp = it.roundToInt().toFloat()))
                    },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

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

            ToggleRow(
                title = "Auto-Jump Cursor to Desktop",
                subtitle = "Automatically move pointer onto external monitor when connecting",
                checked = settings.autoJumpToDesktop,
                onCheckedChange = { onUpdateSettings(settings.copy(autoJumpToDesktop = it)) },
            )

            ToggleRow(
                title = "Keep Desktop Focus",
                subtitle = "Keep right-click menus and keyboard focus on the external monitor when touching the touchpad",
                checked = settings.keepDesktopFocus,
                onCheckedChange = { onUpdateSettings(settings.copy(keepDesktopFocus = it)) },
            )

            Text(
                text = "Desktop Monitor Position",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DesktopDirection.entries.forEach { dir ->
                    FilterChip(
                        selected = settings.desktopDirection == dir,
                        onClick = { onUpdateSettings(settings.copy(desktopDirection = dir)) },
                        label = { Text(dir.displayName) },
                    )
                }
            }
            Text(
                text = "Direction from your phone screen to the external monitor (Auto reads Android's display arrangement).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Text(
                text = "DeskTouchpad v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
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
