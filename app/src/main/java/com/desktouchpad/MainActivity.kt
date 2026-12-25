package com.desktouchpad

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.desktouchpad.input.MouseEventFilter
import com.desktouchpad.model.AppTheme
import com.desktouchpad.model.ConnectionState
import com.desktouchpad.model.ImmersiveMode
import com.desktouchpad.model.OrientationLock
import com.desktouchpad.model.SettingsStore
import com.desktouchpad.model.TouchpadSettings
import com.desktouchpad.uhid.MouseBackendManager
import com.desktouchpad.ui.TouchpadScreen
import com.desktouchpad.ui.theme.DeskTouchpadTheme
import com.desktouchpad.ui.theme.paletteFor
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var backendManager: MouseBackendManager
    private lateinit var displayManager: DisplayManager

    private val settingsFlow = MutableStateFlow(TouchpadSettings())
    private val hasExternalDisplayFlow = MutableStateFlow(false)
    // True whenever MainActivity owns window focus (or just resumed), so we never apply
    // FLAG_NOT_FOCUSABLE while Display 0 expects DeskTouchpad to provide a focused window.
    private val activityHasFocusFlow = MutableStateFlow(true)
    private var isResumedActivity: Boolean = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshExternalDisplayState()
        override fun onDisplayRemoved(displayId: Int) = refreshExternalDisplayState()
        override fun onDisplayChanged(displayId: Int) = refreshExternalDisplayState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        settingsStore = SettingsStore(this)
        settingsFlow.value = settingsStore.load()
        applyOrientationLock(settingsFlow.value.orientationLock)
        backendManager = MouseBackendManager(applicationContext)

        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        refreshExternalDisplayState()
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        setContent {
            val connectionState by backendManager.state.collectAsState()
            val settings by settingsFlow.collectAsState()
            val hasExternalDisplay by hasExternalDisplayFlow.collectAsState()
            val activityHasFocus by activityHasFocusFlow.collectAsState()
            val configuration = LocalConfiguration.current
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

            DeskTouchpadTheme(appTheme = settings.theme) {
                val isImmersive = shouldUseImmersive(settings.immersiveMode, isLandscape)
                var isSettingsOpen by remember { mutableStateOf(false) }

                // Only disable focusability AFTER focus has handed off to the external Desktop
                // display (activityHasFocus == false), avoiding InputDispatcher NO_WINDOW ANRs.
                val preserveDesktopFocus =
                    settings.keepDesktopFocus &&
                        connectionState is ConnectionState.Connected &&
                        hasExternalDisplay &&
                        !isSettingsOpen &&
                        !activityHasFocus

                LaunchedEffect(settings.orientationLock) {
                    applyOrientationLock(settings.orientationLock)
                }

                LaunchedEffect(preserveDesktopFocus, isImmersive, settings.theme) {
                    if (preserveDesktopFocus) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                    }
                    applySystemBarAppearance(isImmersive, settings.theme)
                }

                LaunchedEffect(settings.keepScreenOn, connectionState) {
                    val shouldKeepAwake =
                        settings.keepScreenOn && connectionState is ConnectionState.Connected
                    if (shouldKeepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                LaunchedEffect(connectionState, hasExternalDisplay) {
                    if (connectionState is ConnectionState.Connected &&
                        hasExternalDisplay &&
                        settingsFlow.value.autoJumpToDesktop
                    ) {
                        backendManager.jumpToDesktop(
                            direction = settingsFlow.value.desktopDirection,
                            initialDelayMs = 350L,
                        )
                    }
                }

                TouchpadScreen(
                    connectionState = connectionState,
                    settings = settings,
                    hasExternalDisplay = hasExternalDisplay,
                    isLandscape = isLandscape,
                    isImmersive = isImmersive,
                    showSettings = isSettingsOpen,
                    onShowSettingsChanged = { isSettingsOpen = it },
                    onMove = backendManager::sendMove,
                    onScroll = backendManager::sendScroll,
                    onGestureTap = backendManager::tapGestureButton,
                    onBarButtonChanged = backendManager::setBarButton,
                    onJumpToDesktop = {
                        backendManager.jumpToDesktop(
                            direction = settingsFlow.value.desktopDirection,
                            initialDelayMs = 180L,
                        )
                    },
                    onConnect = { backendManager.connect(settingsFlow.value.backendPreference) },
                    onDisconnect = backendManager::disconnect,
                    onRequestShizukuPermission = backendManager::requestShizukuPermission,
                    onUpdateSettings = { updated ->
                        settingsFlow.value = updated
                        settingsStore.save(updated)
                    },
                    onBackendChanged = { backend ->
                        backendManager.connect(backend)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isResumedActivity = true
        activityHasFocusFlow.value = true
    }

    override fun onPause() {
        isResumedActivity = false
        activityHasFocusFlow.value = true
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        super.onPause()
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        if (isTopResumedActivity) {
            activityHasFocusFlow.value = true
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            activityHasFocusFlow.value = true
            val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val current = settingsFlow.value
            applySystemBarAppearance(shouldUseImmersive(current.immersiveMode, isLandscape), current.theme)
        } else if (isResumedActivity) {
            // Focus moved away while DeskTouchpad remains resumed (e.g. user clicked a Desktop
            // app on the external display). Enable FLAG_NOT_FOCUSABLE so subsequent touches on
            // the touchpad don't steal focus back or dismiss Desktop right-click menus.
            activityHasFocusFlow.value = false
        }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        // Swallow mouse hover/scroll events before they reach AndroidComposeView so Compose
        // does not see a TOUCHSCREEN -> MOUSE device switch and cancel the active finger swipe.
        if (MouseEventFilter.isMouseEvent(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Prevent virtual mouse clicks/drags from interacting with DeskTouchpad's own UI
        // or interrupting active touchscreen tracking in AndroidComposeView.
        if (MouseEventFilter.isMouseEvent(ev)) return true
        return super.dispatchTouchEvent(ev)
    }

    override fun onStart() {
        super.onStart()
        backendManager.connect(settingsFlow.value.backendPreference)
    }

    override fun onStop() {
        super.onStop()
        backendManager.disconnect()
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        backendManager.release()
        super.onDestroy()
    }

    private fun applyOrientationLock(lock: OrientationLock) {
        val desired = when (lock) {
            OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            OrientationLock.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
        if (requestedOrientation != desired) {
            requestedOrientation = desired
        }
    }

    private fun shouldUseImmersive(mode: ImmersiveMode, isLandscape: Boolean): Boolean {
        return when (mode) {
            ImmersiveMode.ALWAYS -> true
            ImmersiveMode.LANDSCAPE -> isLandscape
            ImmersiveMode.OFF -> false
        }
    }

    private fun applySystemBarAppearance(immersive: Boolean, theme: AppTheme) {
        val isLight = paletteFor(theme).isLight
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun refreshExternalDisplayState() {
        hasExternalDisplayFlow.value = displayManager.displays.size > 1
    }
}
