package com.desktouchpad.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.desktouchpad.input.TouchAction
import com.desktouchpad.input.TouchPoint
import com.desktouchpad.input.TouchpadGestureEngine
import com.desktouchpad.input.TouchpadListener
import com.desktouchpad.model.BackendPreference
import com.desktouchpad.model.ClickBarPosition
import com.desktouchpad.model.ConnectionState
import com.desktouchpad.model.MouseButton
import com.desktouchpad.model.TouchpadSettings
import com.desktouchpad.ui.theme.AccentAmber
import com.desktouchpad.ui.theme.AccentGreen
import com.desktouchpad.ui.theme.AccentRed
import com.desktouchpad.ui.theme.BorderSubtle
import com.desktouchpad.ui.theme.SurfaceButton
import com.desktouchpad.ui.theme.SurfaceButtonPressed
import com.desktouchpad.ui.theme.SurfaceDeep
import com.desktouchpad.ui.theme.SurfacePad

private val GridDotColor = Color(0x1AFFFFFF)
private val TouchOuterColor = Color(0x3360A5FA)
private val TouchInnerColor = Color(0xCC93C5FD)

@Composable
fun TouchpadScreen(
    connectionState: ConnectionState,
    settings: TouchpadSettings,
    hasExternalDisplay: Boolean,
    isLandscape: Boolean,
    isImmersive: Boolean,
    showSettings: Boolean,
    onShowSettingsChanged: (Boolean) -> Unit,
    onMove: (Int, Int) -> Unit,
    onScroll: (Int, Int) -> Unit,
    onGestureTap: (Int) -> Unit,
    onBarButtonChanged: (Int, Boolean) -> Unit,
    onJumpToDesktop: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onUpdateSettings: (TouchpadSettings) -> Unit,
    onBackendChanged: (BackendPreference) -> Unit,
) {
    // Default collapsed in landscape so the top edge stays pure touchpad; resets cleanly on rotation.
    var headerExpanded by remember(isLandscape) { mutableStateOf(!isLandscape) }
    val isConnected = connectionState is ConnectionState.Connected

    val clickBarPosition = if (isLandscape) {
        settings.landscapeClickBarPosition
    } else {
        settings.portraitClickBarPosition
    }
    val gapDp = settings.clickBarGapDp.dp
    val insets = if (isImmersive) WindowInsets.displayCutout else WindowInsets.safeDrawing
    val outerVerticalPadding = if (isLandscape) 6.dp else 8.dp
    val outerHorizontalPadding = if (isLandscape) 8.dp else 10.dp

    // Anchor the floating pill on the opposite side of a right-docked click bar so it never crowds it.
    val anchorStart = clickBarPosition == ClickBarPosition.RIGHT

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDeep)
            .windowInsetsPadding(insets)
            .padding(horizontal = outerHorizontalPadding, vertical = outerVerticalPadding),
    ) {
        when (clickBarPosition) {
            ClickBarPosition.HIDDEN -> {
                TouchpadSurfaceBox(
                    connectionState = connectionState,
                    settings = settings,
                    isConnected = isConnected,
                    hasExternalDisplay = hasExternalDisplay,
                    headerExpanded = headerExpanded || !isConnected,
                    anchorStart = anchorStart,
                    onToggleHeaderExpanded = { headerExpanded = !headerExpanded },
                    onJumpToDesktop = onJumpToDesktop,
                    onTogglePower = { if (isConnected) onDisconnect() else onConnect() },
                    onMove = onMove,
                    onScroll = onScroll,
                    onGestureTap = onGestureTap,
                    onConnect = onConnect,
                    onRequestShizukuPermission = onRequestShizukuPermission,
                    onOpenSettings = { onShowSettingsChanged(true) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            ClickBarPosition.BOTTOM -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    TouchpadSurfaceBox(
                        connectionState = connectionState,
                        settings = settings,
                        isConnected = isConnected,
                        hasExternalDisplay = hasExternalDisplay,
                        headerExpanded = headerExpanded || !isConnected,
                        anchorStart = anchorStart,
                        onToggleHeaderExpanded = { headerExpanded = !headerExpanded },
                        onJumpToDesktop = onJumpToDesktop,
                        onTogglePower = { if (isConnected) onDisconnect() else onConnect() },
                        onMove = onMove,
                        onScroll = onScroll,
                        onGestureTap = onGestureTap,
                        onConnect = onConnect,
                        onRequestShizukuPermission = onRequestShizukuPermission,
                        onOpenSettings = { onShowSettingsChanged(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    if (gapDp > 0.dp) {
                        Spacer(modifier = Modifier.height(gapDp))
                    }
                    HorizontalMouseButtonBar(
                        height = settings.bottomClickBarHeightDp.dp,
                        enabled = isConnected,
                        hapticEnabled = settings.hapticFeedback,
                        onLeftChanged = { pressed -> onBarButtonChanged(MouseButton.LEFT, pressed) },
                        onRightChanged = { pressed -> onBarButtonChanged(MouseButton.RIGHT, pressed) },
                    )
                }
            }

            ClickBarPosition.LEFT -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    VerticalMouseButtonBar(
                        width = settings.sideClickBarWidthDp.dp,
                        enabled = isConnected,
                        hapticEnabled = settings.hapticFeedback,
                        onLeftChanged = { pressed -> onBarButtonChanged(MouseButton.LEFT, pressed) },
                        onRightChanged = { pressed -> onBarButtonChanged(MouseButton.RIGHT, pressed) },
                    )
                    if (gapDp > 0.dp) {
                        Spacer(modifier = Modifier.width(gapDp))
                    }
                    TouchpadSurfaceBox(
                        connectionState = connectionState,
                        settings = settings,
                        isConnected = isConnected,
                        hasExternalDisplay = hasExternalDisplay,
                        headerExpanded = headerExpanded || !isConnected,
                        anchorStart = anchorStart,
                        onToggleHeaderExpanded = { headerExpanded = !headerExpanded },
                        onJumpToDesktop = onJumpToDesktop,
                        onTogglePower = { if (isConnected) onDisconnect() else onConnect() },
                        onMove = onMove,
                        onScroll = onScroll,
                        onGestureTap = onGestureTap,
                        onConnect = onConnect,
                        onRequestShizukuPermission = onRequestShizukuPermission,
                        onOpenSettings = { onShowSettingsChanged(true) },
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f),
                    )
                }
            }

            ClickBarPosition.RIGHT -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    TouchpadSurfaceBox(
                        connectionState = connectionState,
                        settings = settings,
                        isConnected = isConnected,
                        hasExternalDisplay = hasExternalDisplay,
                        headerExpanded = headerExpanded || !isConnected,
                        anchorStart = anchorStart,
                        onToggleHeaderExpanded = { headerExpanded = !headerExpanded },
                        onJumpToDesktop = onJumpToDesktop,
                        onTogglePower = { if (isConnected) onDisconnect() else onConnect() },
                        onMove = onMove,
                        onScroll = onScroll,
                        onGestureTap = onGestureTap,
                        onConnect = onConnect,
                        onRequestShizukuPermission = onRequestShizukuPermission,
                        onOpenSettings = { onShowSettingsChanged(true) },
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f),
                    )
                    if (gapDp > 0.dp) {
                        Spacer(modifier = Modifier.width(gapDp))
                    }
                    VerticalMouseButtonBar(
                        width = settings.sideClickBarWidthDp.dp,
                        enabled = isConnected,
                        hapticEnabled = settings.hapticFeedback,
                        onLeftChanged = { pressed -> onBarButtonChanged(MouseButton.LEFT, pressed) },
                        onRightChanged = { pressed -> onBarButtonChanged(MouseButton.RIGHT, pressed) },
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            connectionState = connectionState,
            isLandscape = isLandscape,
            onUpdateSettings = onUpdateSettings,
            onBackendChanged = onBackendChanged,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            onDismiss = { onShowSettingsChanged(false) },
        )
    }
}

@Composable
private fun TouchpadSurfaceBox(
    connectionState: ConnectionState,
    settings: TouchpadSettings,
    isConnected: Boolean,
    hasExternalDisplay: Boolean,
    headerExpanded: Boolean,
    anchorStart: Boolean,
    onToggleHeaderExpanded: () -> Unit,
    onJumpToDesktop: () -> Unit,
    onTogglePower: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onScroll: (Int, Int) -> Unit,
    onGestureTap: (Int) -> Unit,
    onConnect: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val view = LocalView.current
    val latestSettings by rememberUpdatedState(settings)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnScroll by rememberUpdatedState(onScroll)
    val latestOnTap by rememberUpdatedState(onGestureTap)

    val engine = remember(density) {
        TouchpadGestureEngine(
            density = density,
            listener = object : TouchpadListener {
                override fun onMove(dx: Int, dy: Int) = latestOnMove(dx, dy)
                override fun onScroll(vScroll: Int, hScroll: Int) = latestOnScroll(vScroll, hScroll)
                override fun onTap(buttonMask: Int) {
                    if (latestSettings.hapticFeedback) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    latestOnTap(buttonMask)
                }
            },
        )
    }
    engine.settings = settings

    var activeTouches by remember { mutableStateOf<List<TouchPoint>>(emptyList()) }

    DisposableEffect(isConnected) {
        if (!isConnected) {
            engine.reset()
            activeTouches = emptyList()
        }
        onDispose {
            engine.reset()
            activeTouches = emptyList()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SurfacePad)
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .systemGestureExclusion(),
    ) {
        // Native Compose touch surface so Compose's HitPathTracker isolates pointers cleanly
        // between sibling Left/Right click buttons and the touchpad during multi-touch drag.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isConnected) {
                    if (!isConnected) return@pointerInput
                    awaitPointerEventScope {
                        var prevPressedCount = 0
                        while (true) {
                            val event = awaitPointerEvent()
                            val touchChanges = event.changes.filter { it.type != PointerType.Mouse }
                            if (touchChanges.isEmpty()) continue

                            val pressedPoints = touchChanges
                                .filter { it.pressed }
                                .map { TouchPoint(it.id.value.toInt(), it.position.x, it.position.y) }
                            val timestampMs = touchChanges.maxOf { it.uptimeMillis }

                            val newlyDownCount = touchChanges.count { it.changedToDownIgnoreConsumed() }
                            val newlyUpCount = touchChanges.count { it.changedToUpIgnoreConsumed() }

                            when {
                                prevPressedCount == 0 && pressedPoints.isNotEmpty() -> {
                                    engine.onTouch(
                                        TouchAction.DOWN,
                                        listOf(pressedPoints.first()),
                                        timestampMs,
                                    )
                                    if (pressedPoints.size > 1) {
                                        engine.onTouch(
                                            TouchAction.POINTER_DOWN,
                                            pressedPoints,
                                            timestampMs,
                                        )
                                    }
                                }

                                prevPressedCount > 0 && pressedPoints.isEmpty() -> {
                                    val action = if (event.type == PointerEventType.Release) {
                                        TouchAction.UP
                                    } else {
                                        TouchAction.CANCEL
                                    }
                                    engine.onTouch(action, emptyList(), timestampMs)
                                }

                                else -> {
                                    if (newlyDownCount > 0) {
                                        engine.onTouch(
                                            TouchAction.POINTER_DOWN,
                                            pressedPoints,
                                            timestampMs,
                                        )
                                    } else if (newlyUpCount > 0) {
                                        engine.onTouch(
                                            TouchAction.POINTER_UP,
                                            pressedPoints,
                                            timestampMs,
                                        )
                                    } else if (pressedPoints.isNotEmpty()) {
                                        engine.onTouch(
                                            TouchAction.MOVE,
                                            pressedPoints,
                                            timestampMs,
                                        )
                                    }
                                }
                            }

                            touchChanges.forEach { it.consume() }
                            prevPressedCount = pressedPoints.size
                            activeTouches = pressedPoints
                        }
                    }
                },
        ) {
            // Subtle tactile dot grid across the touchpad surface.
            val spacing = 28.dp.toPx()
            val dotRadius = 1.25.dp.toPx()
            var y = spacing * 0.5f
            while (y < size.height) {
                var x = spacing * 0.5f
                while (x < size.width) {
                    drawCircle(
                        color = GridDotColor,
                        radius = dotRadius,
                        center = Offset(x, y),
                    )
                    x += spacing
                }
                y += spacing
            }

            // Subtle touch contact rings.
            val outerRadius = 26.dp.toPx()
            val innerRadius = 6.dp.toPx()
            for (touch in activeTouches) {
                val center = Offset(touch.x, touch.y)
                drawCircle(color = TouchOuterColor, radius = outerRadius, center = center)
                drawCircle(color = TouchInnerColor, radius = innerRadius, center = center)
            }
        }

        // Collapsible Floating Corner Header Pill
        FloatingCornerHeader(
            connectionState = connectionState,
            hasExternalDisplay = hasExternalDisplay,
            expanded = headerExpanded,
            anchorStart = anchorStart,
            hapticEnabled = settings.hapticFeedback,
            onToggleExpanded = onToggleHeaderExpanded,
            onLongPressTogglePower = onTogglePower,
            onJumpToDesktop = onJumpToDesktop,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(if (anchorStart) Alignment.TopStart else Alignment.TopEnd)
                .padding(10.dp),
        )

        if (isConnected) {
            Text(
                text = "1-finger move/tap · 2-finger scroll/right-click · 3-finger middle-click",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp, start = 16.dp, end = 16.dp),
            )
        } else {
            ConnectionOverlay(
                connectionState = connectionState,
                onConnect = onConnect,
                onRequestShizukuPermission = onRequestShizukuPermission,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingCornerHeader(
    connectionState: ConnectionState,
    hasExternalDisplay: Boolean,
    expanded: Boolean,
    anchorStart: Boolean,
    hapticEnabled: Boolean,
    onToggleExpanded: () -> Unit,
    onLongPressTogglePower: () -> Unit,
    onJumpToDesktop: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = connectionState is ConnectionState.Connected
    val view = LocalView.current

    val dotColor = when (connectionState) {
        is ConnectionState.Connected -> AccentGreen
        is ConnectionState.Connecting -> AccentAmber
        is ConnectionState.ShizukuPermissionRequired -> AccentAmber
        is ConnectionState.Error -> AccentRed
        is ConnectionState.Disconnected -> Color(0xFF64748B)
    }

    val chevronIcon = when {
        anchorStart && expanded -> Icons.Default.ChevronLeft
        anchorStart && !expanded -> Icons.Default.ChevronRight
        !anchorStart && expanded -> Icons.Default.ChevronRight
        else -> Icons.Default.ChevronLeft
    }

    val expandedControls: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(
                expandFrom = if (anchorStart) Alignment.Start else Alignment.End,
            ),
            exit = fadeOut() + shrinkHorizontally(
                shrinkTowards = if (anchorStart) Alignment.Start else Alignment.End,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(
                    start = if (anchorStart) 2.dp else 6.dp,
                    end = if (anchorStart) 6.dp else 2.dp,
                ),
            ) {
                if (isConnected) {
                    Surface(
                        onClick = onJumpToDesktop,
                        shape = RoundedCornerShape(999.dp),
                        color = if (hasExternalDisplay) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        } else {
                            SurfacePad
                        },
                        border = BorderStroke(
                            1.dp,
                            if (hasExternalDisplay) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                BorderSubtle
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DesktopWindows,
                                contentDescription = "Send cursor to Desktop monitor",
                                tint = if (hasExternalDisplay) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "To Desktop",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasExternalDisplay) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Touchpad settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    val statusHandle: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .combinedClickable(
                    onClick = onToggleExpanded,
                    onLongClick = {
                        if (hapticEnabled) {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        onLongPressTogglePower()
                    },
                )
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!anchorStart) {
                Icon(
                    imageVector = chevronIcon,
                    contentDescription = if (expanded) "Collapse header" else "Expand header",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            if (anchorStart) {
                Icon(
                    imageVector = chevronIcon,
                    contentDescription = if (expanded) "Collapse header" else "Expand header",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = SurfaceButton.copy(alpha = if (expanded) 0.90f else 0.72f),
        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.9f)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (anchorStart) {
                statusHandle()
                expandedControls()
            } else {
                expandedControls()
                statusHandle()
            }
        }
    }
}

@Composable
private fun ConnectionOverlay(
    connectionState: ConnectionState,
    onConnect: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceButton.copy(alpha = 0.96f)),
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (connectionState) {
                is ConnectionState.Connecting -> {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                    Text(
                        text = connectionState.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }

                is ConnectionState.ShizukuPermissionRequired -> {
                    Text(
                        text = "Grant Shizuku Permission",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "DeskTouchpad uses Shizuku to register a virtual `/dev/uhid` mouse device for Android Desktop Mode without requiring root.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onRequestShizukuPermission) {
                        Text("Allow Shizuku Access")
                    }
                }

                is ConnectionState.Error -> {
                    Text(
                        text = connectionState.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentRed,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = connectionState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onConnect) {
                            Text("Retry")
                        }
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Backend Settings")
                        }
                    }
                }

                is ConnectionState.Disconnected -> {
                    Text(
                        text = "Virtual Mouse Paused",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Tap Connect to create the virtual mouse device for Desktop Mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onConnect) {
                        Text("Connect Mouse")
                    }
                }

                is ConnectionState.Connected -> Unit
            }
        }
    }
}

@Composable
private fun HorizontalMouseButtonBar(
    height: Dp,
    enabled: Boolean,
    hapticEnabled: Boolean,
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TouchpadClickButton(
            label = "Left Click",
            enabled = enabled,
            hapticEnabled = hapticEnabled,
            onPressedChanged = onLeftChanged,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        TouchpadClickButton(
            label = "Right Click",
            enabled = enabled,
            hapticEnabled = hapticEnabled,
            onPressedChanged = onRightChanged,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun VerticalMouseButtonBar(
    width: Dp,
    enabled: Boolean,
    hapticEnabled: Boolean,
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
) {
    val leftLabel = if (width < 72.dp) "L" else "Left"
    val rightLabel = if (width < 72.dp) "R" else "Right"

    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TouchpadClickButton(
            label = leftLabel,
            enabled = enabled,
            hapticEnabled = hapticEnabled,
            onPressedChanged = onLeftChanged,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        TouchpadClickButton(
            label = rightLabel,
            enabled = enabled,
            hapticEnabled = hapticEnabled,
            onPressedChanged = onRightChanged,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Composable
private fun TouchpadClickButton(
    label: String,
    enabled: Boolean,
    hapticEnabled: Boolean,
    onPressedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val view = LocalView.current
    val latestOnPressedChanged by rememberUpdatedState(onPressedChanged)
    val latestHapticEnabled by rememberUpdatedState(hapticEnabled)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    !enabled -> SurfaceButton.copy(alpha = 0.45f)
                    pressed -> SurfaceButtonPressed
                    else -> SurfaceButton
                }
            )
            .border(
                width = 1.dp,
                color = if (pressed && enabled) MaterialTheme.colorScheme.primary else BorderSubtle,
                shape = RoundedCornerShape(16.dp),
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val trackedId = activePointerId
                            if (trackedId == null) {
                                val down = event.changes.firstOrNull {
                                    it.changedToDownIgnoreConsumed() && it.type != PointerType.Mouse
                                } ?: continue
                                down.consume()
                                activePointerId = down.id
                                pressed = true
                                if (latestHapticEnabled) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                }
                                latestOnPressedChanged(true)
                            } else {
                                val trackedChange = event.changes.firstOrNull { it.id == trackedId }
                                if (trackedChange == null || !trackedChange.pressed) {
                                    trackedChange?.consume()
                                    activePointerId = null
                                    pressed = false
                                    latestOnPressedChanged(false)
                                } else {
                                    // Keep button held even if thumb shifts slightly while dragging.
                                    trackedChange.consume()
                                }
                            }
                        }
                    } finally {
                        if (activePointerId != null) {
                            pressed = false
                            latestOnPressedChanged(false)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
        )
    }
}
