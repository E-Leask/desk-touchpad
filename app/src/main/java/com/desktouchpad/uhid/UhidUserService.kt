package com.desktouchpad.uhid

import android.content.Context
import androidx.annotation.Keep
import kotlin.system.exitProcess

/**
 * Shizuku UserService running in a privileged process (ADB shell UID 2000 or root UID 0).
 * Creates and feeds the `/dev/uhid` virtual mouse device via Binder IPC.
 */
@Keep
class UhidUserService : IUhidMouseService.Stub {
    private val device = UhidMouseDevice()

    @Volatile
    private var lastError: String? = null

    @Keep
    constructor()

    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context)

    override fun destroy() {
        closeMouse()
        exitProcess(0)
    }

    override fun openMouse(deviceName: String?): Boolean {
        return try {
            lastError = null
            device.open(deviceName?.takeIf { it.isNotBlank() } ?: "DeskTouchpad Virtual Mouse")
            true
        } catch (t: Throwable) {
            lastError = t.message ?: t::class.java.simpleName
            false
        }
    }

    override fun closeMouse() {
        runCatching { device.close() }
    }

    override fun isMouseOpen(): Boolean = device.isOpen

    override fun sendReport(buttons: Int, dx: Int, dy: Int, vScroll: Int, hScroll: Int) {
        try {
            device.sendReport(buttons, dx, dy, vScroll, hScroll)
        } catch (t: Throwable) {
            lastError = t.message ?: t::class.java.simpleName
        }
    }

    override fun getLastError(): String? = lastError
}
