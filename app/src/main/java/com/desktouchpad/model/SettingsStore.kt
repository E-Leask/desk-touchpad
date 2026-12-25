package com.desktouchpad.model

import android.content.Context
import android.content.SharedPreferences

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): TouchpadSettings {
        val backend = parseEnum(
            prefs.getString(KEY_BACKEND, null),
            BackendPreference.AUTO,
        )
        val direction = parseEnum(
            prefs.getString(KEY_DESKTOP_DIRECTION, null),
            DesktopDirection.AUTO,
        )
        val immersive = parseEnum(
            prefs.getString(KEY_IMMERSIVE_MODE, null),
            ImmersiveMode.LANDSCAPE,
        )
        val appTheme = parseEnum(
            prefs.getString(KEY_APP_THEME, null),
            AppTheme.MIDNIGHT,
        )
        val orientationLock = parseEnum(
            prefs.getString(KEY_ORIENTATION_LOCK, null),
            OrientationLock.AUTO,
        )
        val portraitPos = parseEnum(
            prefs.getString(KEY_PORTRAIT_CLICK_BAR_POS, null),
            ClickBarPosition.BOTTOM,
        )
        val landscapePos = parseEnum(
            prefs.getString(KEY_LANDSCAPE_CLICK_BAR_POS, null),
            ClickBarPosition.LEFT,
        )

        return TouchpadSettings(
            pointerSensitivity = prefs.getFloat(KEY_POINTER_SENSITIVITY, 1.8f).coerceIn(0.4f, 5.0f),
            pointerAcceleration = prefs.getBoolean(KEY_POINTER_ACCEL, true),
            scrollSensitivity = prefs.getFloat(KEY_SCROLL_SENSITIVITY, 1.2f).coerceIn(0.4f, 4.0f),
            naturalScroll = prefs.getBoolean(KEY_NATURAL_SCROLL, true),
            tapToClick = prefs.getBoolean(KEY_TAP_TO_CLICK, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            theme = appTheme,
            orientationLock = orientationLock,
            immersiveMode = immersive,
            portraitClickBarPosition = portraitPos,
            landscapeClickBarPosition = landscapePos,
            bottomClickBarHeightDp = prefs.getFloat(KEY_BOTTOM_CLICK_BAR_HEIGHT, 84f).coerceIn(44f, 140f),
            sideClickBarWidthDp = prefs.getFloat(KEY_SIDE_CLICK_BAR_WIDTH, 96f).coerceIn(56f, 160f),
            clickBarGapDp = prefs.getFloat(KEY_CLICK_BAR_GAP, 10f).coerceIn(0f, 28f),
            autoJumpToDesktop = prefs.getBoolean(KEY_AUTO_JUMP_DESKTOP, true),
            keepDesktopFocus = prefs.getBoolean(KEY_KEEP_DESKTOP_FOCUS, true),
            desktopDirection = direction,
            backendPreference = backend,
        )
    }

    fun save(settings: TouchpadSettings) {
        prefs.edit()
            .putFloat(KEY_POINTER_SENSITIVITY, settings.pointerSensitivity)
            .putBoolean(KEY_POINTER_ACCEL, settings.pointerAcceleration)
            .putFloat(KEY_SCROLL_SENSITIVITY, settings.scrollSensitivity)
            .putBoolean(KEY_NATURAL_SCROLL, settings.naturalScroll)
            .putBoolean(KEY_TAP_TO_CLICK, settings.tapToClick)
            .putBoolean(KEY_HAPTIC_FEEDBACK, settings.hapticFeedback)
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putString(KEY_APP_THEME, settings.theme.name)
            .putString(KEY_ORIENTATION_LOCK, settings.orientationLock.name)
            .putString(KEY_IMMERSIVE_MODE, settings.immersiveMode.name)
            .putString(KEY_PORTRAIT_CLICK_BAR_POS, settings.portraitClickBarPosition.name)
            .putString(KEY_LANDSCAPE_CLICK_BAR_POS, settings.landscapeClickBarPosition.name)
            .putFloat(KEY_BOTTOM_CLICK_BAR_HEIGHT, settings.bottomClickBarHeightDp)
            .putFloat(KEY_SIDE_CLICK_BAR_WIDTH, settings.sideClickBarWidthDp)
            .putFloat(KEY_CLICK_BAR_GAP, settings.clickBarGapDp)
            .putBoolean(KEY_AUTO_JUMP_DESKTOP, settings.autoJumpToDesktop)
            .putBoolean(KEY_KEEP_DESKTOP_FOCUS, settings.keepDesktopFocus)
            .putString(KEY_DESKTOP_DIRECTION, settings.desktopDirection.name)
            .putString(KEY_BACKEND, settings.backendPreference.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private companion object {
        const val PREFS_NAME = "desk_touchpad_prefs"
        const val KEY_POINTER_SENSITIVITY = "pointer_sensitivity"
        const val KEY_POINTER_ACCEL = "pointer_acceleration"
        const val KEY_SCROLL_SENSITIVITY = "scroll_sensitivity"
        const val KEY_NATURAL_SCROLL = "natural_scroll"
        const val KEY_TAP_TO_CLICK = "tap_to_click"
        const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_APP_THEME = "app_theme"
        const val KEY_ORIENTATION_LOCK = "orientation_lock"
        const val KEY_IMMERSIVE_MODE = "immersive_mode"
        const val KEY_PORTRAIT_CLICK_BAR_POS = "portrait_click_bar_position"
        const val KEY_LANDSCAPE_CLICK_BAR_POS = "landscape_click_bar_position"
        const val KEY_BOTTOM_CLICK_BAR_HEIGHT = "bottom_click_bar_height_dp"
        const val KEY_SIDE_CLICK_BAR_WIDTH = "side_click_bar_width_dp"
        const val KEY_CLICK_BAR_GAP = "click_bar_gap_dp"
        const val KEY_AUTO_JUMP_DESKTOP = "auto_jump_to_desktop"
        const val KEY_KEEP_DESKTOP_FOCUS = "keep_desktop_focus"
        const val KEY_DESKTOP_DIRECTION = "desktop_direction"
        const val KEY_BACKEND = "backend_preference"
    }
}
