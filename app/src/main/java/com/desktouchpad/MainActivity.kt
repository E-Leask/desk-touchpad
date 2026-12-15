package com.desktouchpad

import android.content.Context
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
import com.desktouchpad.input.TouchpadView
import com.desktouchpad.model.ConnectionState
import com.desktouchpad.model.SettingsStore
import com.desktouchpad.model.TouchpadSettings
import com.desktouchpad.uhid.MouseBackendManager
import com.desktouchpad.ui.TouchpadScreen
import com.desktouchpad.ui.theme.DeskTouchpadTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var backendManager: MouseBackendManager
    private lateinit var displayManager: DisplayManager

    private val settingsFlow = MutableStateFlow(TouchpadSettings())
    private val hasExternalDisplayFlow = MutableStateFlow(false)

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
        backendManager = MouseBackendManager(applicationContext)

        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        refreshExternalDisplayState()
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        setContent {
            DeskTouchpadTheme {
                val connectionState by backendManager.state.collectAsState()
                val settings by settingsFlow.collectAsState()
                val hasExternalDisplay by hasExternalDisplayFlow.collectAsState()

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

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        // Swallow mouse hover/scroll events before they reach AndroidComposeView so Compose
        // does not see a TOUCHSCREEN -> MOUSE device switch and cancel the active finger swipe.
        if (TouchpadView.isMouseEvent(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Prevent virtual mouse clicks/drags from interacting with DeskTouchpad's own UI
        // or interrupting active touchscreen tracking in AndroidComposeView.
        if (TouchpadView.isMouseEvent(ev)) return true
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

    private fun refreshExternalDisplayState() {
        hasExternalDisplayFlow.value = displayManager.displays.size > 1
    }
}
