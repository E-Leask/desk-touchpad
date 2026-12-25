package com.desktouchpad.model

object MouseButton {
    const val NONE = 0
    const val LEFT = 1 shl 0
    const val RIGHT = 1 shl 1
    const val MIDDLE = 1 shl 2
    const val BACK = 1 shl 3
    const val FORWARD = 1 shl 4
}

enum class BackendPreference(val displayName: String) {
    AUTO("Auto (Shizuku → Root)"),
    SHIZUKU("Shizuku only"),
    ROOT("Root (su) only"),
}

enum class ActiveBackend(val displayName: String) {
    SHIZUKU("Shizuku"),
    ROOT("Root"),
}

enum class DesktopDirection(val displayName: String) {
    AUTO("Auto"),
    RIGHT("Right"),
    LEFT("Left"),
    TOP("Top"),
    BOTTOM("Bottom"),
}

enum class ClickBarPosition(val displayName: String) {
    BOTTOM("Bottom"),
    LEFT("Left"),
    RIGHT("Right"),
    HIDDEN("Hidden"),
}

enum class ImmersiveMode(val displayName: String) {
    LANDSCAPE("Landscape"),
    ALWAYS("Always"),
    OFF("Off"),
}

enum class AppTheme(val displayName: String) {
    MIDNIGHT("Midnight"),
    RETRO_BEIGE("Retro Beige"),
    SALMON("Salmon"),
}

enum class OrientationLock(val displayName: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
    REVERSE_LANDSCAPE("Landscape (180°)"),
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val detail: String = "Creating virtual mouse…") : ConnectionState
    data class Connected(val backend: ActiveBackend) : ConnectionState
    data object ShizukuPermissionRequired : ConnectionState
    data class Error(
        val title: String,
        val message: String,
        val canRequestShizuku: Boolean = false,
    ) : ConnectionState
}

data class TouchpadSettings(
    val pointerSensitivity: Float = 1.8f,
    val pointerAcceleration: Boolean = true,
    val scrollSensitivity: Float = 1.2f,
    val naturalScroll: Boolean = true,
    val tapToClick: Boolean = true,
    val hapticFeedback: Boolean = true,
    val keepScreenOn: Boolean = true,
    val theme: AppTheme = AppTheme.MIDNIGHT,
    val orientationLock: OrientationLock = OrientationLock.AUTO,
    val immersiveMode: ImmersiveMode = ImmersiveMode.LANDSCAPE,
    val portraitClickBarPosition: ClickBarPosition = ClickBarPosition.BOTTOM,
    val landscapeClickBarPosition: ClickBarPosition = ClickBarPosition.LEFT,
    val bottomClickBarHeightDp: Float = 84f,
    val sideClickBarWidthDp: Float = 96f,
    val clickBarGapDp: Float = 10f,
    val autoJumpToDesktop: Boolean = true,
    val keepDesktopFocus: Boolean = true,
    val desktopDirection: DesktopDirection = DesktopDirection.AUTO,
    val backendPreference: BackendPreference = BackendPreference.AUTO,
)
