package com.desktouchpad.model

import android.content.Context
import android.content.SharedPreferences

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): TouchpadSettings {
        val backendName = prefs.getString(KEY_BACKEND, BackendPreference.AUTO.name)
        val backend = runCatching { BackendPreference.valueOf(backendName ?: "") }
            .getOrDefault(BackendPreference.AUTO)

        val directionName = prefs.getString(KEY_DESKTOP_DIRECTION, DesktopDirection.AUTO.name)
        val direction = runCatching { DesktopDirection.valueOf(directionName ?: "") }
            .getOrDefault(DesktopDirection.AUTO)

        return TouchpadSettings(
            pointerSensitivity = prefs.getFloat(KEY_POINTER_SENSITIVITY, 1.8f).coerceIn(0.4f, 5.0f),
            pointerAcceleration = prefs.getBoolean(KEY_POINTER_ACCEL, true),
            scrollSensitivity = prefs.getFloat(KEY_SCROLL_SENSITIVITY, 1.2f).coerceIn(0.4f, 4.0f),
            naturalScroll = prefs.getBoolean(KEY_NATURAL_SCROLL, true),
            tapToClick = prefs.getBoolean(KEY_TAP_TO_CLICK, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            autoJumpToDesktop = prefs.getBoolean(KEY_AUTO_JUMP_DESKTOP, true),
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
            .putBoolean(KEY_AUTO_JUMP_DESKTOP, settings.autoJumpToDesktop)
            .putString(KEY_DESKTOP_DIRECTION, settings.desktopDirection.name)
            .putString(KEY_BACKEND, settings.backendPreference.name)
            .apply()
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
        const val KEY_AUTO_JUMP_DESKTOP = "auto_jump_to_desktop"
        const val KEY_DESKTOP_DIRECTION = "desktop_direction"
        const val KEY_BACKEND = "backend_preference"
    }
}
