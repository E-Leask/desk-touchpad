package com.desktouchpad.uhid

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.desktouchpad.BuildConfig
import com.desktouchpad.model.ActiveBackend
import com.desktouchpad.model.BackendPreference
import com.desktouchpad.model.ConnectionState
import com.desktouchpad.model.DesktopDirection
import com.desktouchpad.model.MouseButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Coordinates the virtual `/dev/uhid` mouse lifecycle across Shizuku (preferred, no root
 * required) and Root (`su` + `app_process`) backends, and merges button state from both
 * the touchpad gesture engine and dedicated Left/Right hardware-style buttons.
 */
class MouseBackendManager(private val appContext: Context) {
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "uhid-io").apply { isDaemon = true }
    }

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    @Volatile
    private var currentPreference: BackendPreference = BackendPreference.AUTO

    @Volatile
    private var shizukuService: IUhidMouseService? = null

    @Volatile
    private var shizukuBound: Boolean = false

    @Volatile
    private var rootProcess: Process? = null

    @Volatile
    private var rootOutput: DataOutputStream? = null

    @Volatile
    private var activeBackend: ActiveBackend? = null

    // Button bitmasks merged under buttonLock so holding Left Click while dragging works seamlessly.
    private val buttonLock = Any()
    private var barButtons: Int = MouseButton.NONE
    private var gestureButtons: Int = MouseButton.NONE

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, UhidUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("uhid_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val shizukuServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null || !service.pingBinder()) {
                handleShizukuFailure("Shizuku returned an invalid binder.")
                return
            }
            val remote = IUhidMouseService.Stub.asInterface(service)
            shizukuService = remote
            ioExecutor.execute {
                try {
                    val opened = remote.openMouse(DEVICE_NAME)
                    if (opened) {
                        activeBackend = ActiveBackend.SHIZUKU
                        _state.value = ConnectionState.Connected(ActiveBackend.SHIZUKU)
                    } else {
                        val err = remote.lastError ?: "Unknown /dev/uhid error"
                        unbindShizukuLocked()
                        handleShizukuFailure("Failed to create UHID mouse via Shizuku: $err")
                    }
                } catch (t: Throwable) {
                    unbindShizukuLocked()
                    handleShizukuFailure("Shizuku IPC error: ${t.message}")
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shizukuService = null
            shizukuBound = false
            if (activeBackend == ActiveBackend.SHIZUKU) {
                activeBackend = null
                _state.value = ConnectionState.Disconnected
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (_state.value !is ConnectionState.Connected &&
            currentPreference != BackendPreference.ROOT
        ) {
            connect(currentPreference)
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        if (activeBackend == ActiveBackend.SHIZUKU) {
            shizukuService = null
            shizukuBound = false
            activeBackend = null
            _state.value = ConnectionState.Error(
                title = "Shizuku Disconnected",
                message = "The Shizuku service stopped. Restart Shizuku or reconnect.",
            )
        }
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode != SHIZUKU_PERMISSION_REQUEST_CODE) return@OnRequestPermissionResultListener
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                connect(currentPreference)
            } else {
                if (currentPreference == BackendPreference.AUTO) {
                    ioExecutor.execute { tryConnectRoot(fallbackNote = "Shizuku permission denied.") }
                } else {
                    _state.value = ConnectionState.ShizukuPermissionRequired
                }
            }
        }

    init {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
    }

    fun connect(preference: BackendPreference) {
        currentPreference = preference
        ioExecutor.execute {
            disconnectInternal()
            when (preference) {
                BackendPreference.SHIZUKU -> tryConnectShizuku(allowRootFallback = false)
                BackendPreference.ROOT -> tryConnectRoot(fallbackNote = null)
                BackendPreference.AUTO -> tryConnectShizuku(allowRootFallback = true)
            }
        }
    }

    fun requestShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                _state.value = ConnectionState.Error(
                    title = "Shizuku Not Running",
                    message = "Start Shizuku via Wireless Debugging (ADB), then tap Retry.",
                )
                return
            }
            if (Shizuku.isPreV11()) {
                _state.value = ConnectionState.Error(
                    title = "Shizuku Update Required",
                    message = "DeskTouchpad requires Shizuku v11 or newer.",
                )
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                connect(currentPreference)
            } else {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
        } catch (t: Throwable) {
            _state.value = ConnectionState.Error(
                title = "Shizuku Unavailable",
                message = t.message ?: "Unable to reach Shizuku.",
            )
        }
    }

    fun disconnect() {
        ioExecutor.execute {
            disconnectInternal()
            _state.value = ConnectionState.Disconnected
        }
    }

    fun release() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        ioExecutor.execute {
            disconnectInternal()
        }
        ioExecutor.shutdown()
    }

    fun sendMove(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        val mask = currentButtonMask()
        enqueueReport(mask, dx, dy, 0, 0)
    }

    fun sendScroll(vScroll: Int, hScroll: Int) {
        if (vScroll == 0 && hScroll == 0) return
        val mask = currentButtonMask()
        enqueueReport(mask, 0, 0, vScroll, hScroll)
    }

    fun setBarButton(buttonMask: Int, pressed: Boolean) {
        val merged = synchronized(buttonLock) {
            val updated = if (pressed) barButtons or buttonMask else barButtons and buttonMask.inv()
            if (updated == barButtons) return
            barButtons = updated
            barButtons or gestureButtons
        }
        enqueueReport(merged, 0, 0, 0, 0)
    }

    fun tapGestureButton(buttonMask: Int) {
        val pressedMask = synchronized(buttonLock) {
            gestureButtons = gestureButtons or buttonMask
            barButtons or gestureButtons
        }
        val releasedMask = synchronized(buttonLock) {
            gestureButtons = gestureButtons and buttonMask.inv()
            barButtons or gestureButtons
        }
        enqueueReport(pressedMask, 0, 0, 0, 0)
        enqueueReport(releasedMask, 0, 0, 0, 0)
    }

    /**
     * Sends a smooth burst of relative moves across the phone's display boundary so the
     * cursor crosses onto the adjacent external Desktop Mode display without requiring any
     * finger contact on the phone touchscreen.
     */
    fun jumpToDesktop(direction: DesktopDirection, initialDelayMs: Long = 180L) {
        ioExecutor.execute {
            if (activeBackend == null) return@execute
            if (initialDelayMs > 0L) {
                runCatching { Thread.sleep(initialDelayMs) }
            }
            if (activeBackend == null) return@execute

            val resolved = resolveDesktopDirection(direction)
            val (stepX, stepY) = when (resolved) {
                DesktopDirection.RIGHT -> WARP_STEP_PX to 0
                DesktopDirection.LEFT -> -WARP_STEP_PX to 0
                DesktopDirection.TOP -> 0 to -WARP_STEP_PX
                DesktopDirection.BOTTOM -> 0 to WARP_STEP_PX
                DesktopDirection.AUTO -> WARP_STEP_PX to 0
            }

            repeat(WARP_STEPS) {
                if (activeBackend == null) return@execute
                writeReportNow(MouseButton.NONE, stepX, stepY, 0, 0)
                runCatching { Thread.sleep(WARP_STEP_DELAY_MS) }
            }
        }
    }

    private fun resolveDesktopDirection(requested: DesktopDirection): DesktopDirection {
        if (requested != DesktopDirection.AUTO) return requested
        val detectedName = when (activeBackend) {
            ActiveBackend.SHIZUKU -> runCatching { shizukuService?.detectDesktopDirection() }.getOrNull()
            ActiveBackend.ROOT -> detectDesktopDirectionViaRoot()
            null -> null
        }
        val detected = detectedName?.let { name ->
            runCatching { DesktopDirection.valueOf(name) }.getOrNull()
        }
        return detected ?: DesktopDirection.RIGHT
    }

    private fun detectDesktopDirectionViaRoot(): String? {
        return try {
            val proc = ProcessBuilder("su", "-c", "dumpsys input")
                .redirectErrorStream(true)
                .start()
            var detected: String? = null
            proc.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (line.contains("displayId(0)") && line.contains("AdjacentDisplays")) {
                        detected = DisplayTopologyParser.parsePrimaryAdjacentDirection(line)?.name
                        break
                    }
                }
            }
            proc.destroy()
            detected
        } catch (_: Throwable) {
            null
        }
    }

    private fun currentButtonMask(): Int = synchronized(buttonLock) { barButtons or gestureButtons }

    private fun enqueueReport(buttons: Int, dx: Int, dy: Int, vScroll: Int, hScroll: Int) {
        if (activeBackend == null) return
        ioExecutor.execute {
            writeReportNow(buttons, dx, dy, vScroll, hScroll)
        }
    }

    private fun writeReportNow(buttons: Int, dx: Int, dy: Int, vScroll: Int, hScroll: Int) {
        when (activeBackend) {
            ActiveBackend.SHIZUKU -> {
                val svc = shizukuService ?: return
                try {
                    svc.sendReport(buttons, dx, dy, vScroll, hScroll)
                } catch (_: Throwable) {
                    // Service died; binder listener will update state.
                }
            }
            ActiveBackend.ROOT -> {
                val out = rootOutput ?: return
                try {
                    out.writeByte(RootUhidBridge.CMD_REPORT)
                    out.writeByte(buttons and 0x1F)
                    out.writeShort(dx.coerceIn(-32767, 32767))
                    out.writeShort(dy.coerceIn(-32767, 32767))
                    out.writeByte(vScroll.coerceIn(-127, 127))
                    out.writeByte(hScroll.coerceIn(-127, 127))
                    out.flush()
                } catch (_: Throwable) {
                    closeRootLocked()
                    activeBackend = null
                    _state.value = ConnectionState.Error(
                        title = "Root Bridge Stopped",
                        message = "The root UHID helper process exited unexpectedly.",
                    )
                }
            }
            null -> Unit
        }
    }

    private fun tryConnectShizuku(allowRootFallback: Boolean) {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            if (allowRootFallback) {
                tryConnectRoot(fallbackNote = "Shizuku is not running.")
            } else {
                _state.value = ConnectionState.Error(
                    title = "Shizuku Not Running",
                    message = "Install and start Shizuku (via Wireless Debugging), then tap Connect.",
                )
            }
            return
        }

        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            _state.value = ConnectionState.Error(
                title = "Shizuku Update Required",
                message = "Please update Shizuku to v11+ to support UserService.",
            )
            return
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            _state.value = ConnectionState.ShizukuPermissionRequired
            return
        }

        _state.value = ConnectionState.Connecting("Starting Shizuku UHID service…")
        try {
            shizukuBound = true
            Shizuku.bindUserService(userServiceArgs, shizukuServiceConnection)
        } catch (t: Throwable) {
            shizukuBound = false
            handleShizukuFailure("Failed to bind Shizuku service: ${t.message}")
        }
    }

    private fun handleShizukuFailure(reason: String) {
        if (currentPreference == BackendPreference.AUTO) {
            ioExecutor.execute { tryConnectRoot(fallbackNote = reason) }
        } else {
            _state.value = ConnectionState.Error(
                title = "Shizuku Connection Failed",
                message = reason,
            )
        }
    }

    private fun tryConnectRoot(fallbackNote: String?) {
        _state.value = ConnectionState.Connecting("Starting Root UHID bridge…")
        val apkPath = appContext.applicationInfo.sourceDir
        val escapedApk = apkPath.replace("\"", "\\\"")
        val command = "CLASSPATH=\"$escapedApk\" app_process /system/bin ${RootUhidBridge::class.java.name}"

        val proc = try {
            ProcessBuilder("su", "-c", command).start()
        } catch (t: Throwable) {
            val detail = buildString {
                if (!fallbackNote.isNullOrBlank()) {
                    append(fallbackNote)
                    append("\n\n")
                }
                append("Root (`su`) is not available on this device. Install and start Shizuku via Wireless Debugging to use DeskTouchpad without root.")
            }
            _state.value = ConnectionState.Error(
                title = "Privileged Backend Required",
                message = detail,
            )
            return
        }

        try {
            val reader = BufferedReader(InputStreamReader(proc.inputStream))
            val firstLine = reader.readLine()
            if (firstLine == RootUhidBridge.RESPONSE_OK) {
                rootProcess = proc
                rootOutput = DataOutputStream(BufferedOutputStream(proc.outputStream))
                activeBackend = ActiveBackend.ROOT
                _state.value = ConnectionState.Connected(ActiveBackend.ROOT)
            } else {
                val errOutput = runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream)).readText().trim()
                }.getOrDefault("")
                proc.destroy()

                val rootErr = when {
                    firstLine != null && firstLine.startsWith(RootUhidBridge.RESPONSE_ERR_PREFIX) ->
                        firstLine.removePrefix(RootUhidBridge.RESPONSE_ERR_PREFIX)
                    errOutput.isNotBlank() -> errOutput
                    else -> "Root permission denied or `su` exited without opening /dev/uhid."
                }
                val combined = if (!fallbackNote.isNullOrBlank()) {
                    "$fallbackNote\n\nRoot fallback failed: $rootErr"
                } else {
                    rootErr
                }
                _state.value = ConnectionState.Error(
                    title = "Could Not Create Virtual Mouse",
                    message = combined,
                )
            }
        } catch (t: Throwable) {
            proc.destroy()
            _state.value = ConnectionState.Error(
                title = "Root Bridge Failed",
                message = t.message ?: "Unexpected error starting Root UHID bridge.",
            )
        }
    }

    private fun disconnectInternal() {
        synchronized(buttonLock) {
            barButtons = MouseButton.NONE
            gestureButtons = MouseButton.NONE
        }
        activeBackend = null
        unbindShizukuLocked()
        closeRootLocked()
    }

    private fun unbindShizukuLocked() {
        val svc = shizukuService
        shizukuService = null
        runCatching { svc?.closeMouse() }
        if (shizukuBound) {
            shizukuBound = false
            runCatching {
                Shizuku.unbindUserService(userServiceArgs, shizukuServiceConnection, true)
            }
        }
    }

    private fun closeRootLocked() {
        val out = rootOutput
        val proc = rootProcess
        rootOutput = null
        rootProcess = null
        runCatching {
            out?.writeByte(RootUhidBridge.CMD_CLOSE)
            out?.flush()
            out?.close()
        }
        if (proc != null) {
            runCatching {
                if (!proc.waitFor(250, TimeUnit.MILLISECONDS)) {
                    proc.destroy()
                }
            }
        }
    }

    private companion object {
        const val DEVICE_NAME = "DeskTouchpad Virtual Mouse"
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
        const val WARP_STEP_PX = 240
        const val WARP_STEPS = 14
        const val WARP_STEP_DELAY_MS = 8L
    }
}
