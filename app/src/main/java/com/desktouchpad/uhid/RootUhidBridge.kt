package com.desktouchpad.uhid

import androidx.annotation.Keep
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import kotlin.system.exitProcess

/**
 * Standalone entry point executed via `su` + `app_process` when using the Root fallback
 * backend without Shizuku. Reads compact binary mouse reports from stdin and forwards them
 * to [UhidMouseDevice]. Automatically destroys the virtual mouse on EOF or close command.
 */
@Keep
object RootUhidBridge {
    const val CMD_REPORT: Int = 0x01
    const val CMD_CLOSE: Int = 0x02

    const val RESPONSE_OK: String = "OK"
    const val RESPONSE_ERR_PREFIX: String = "ERR:"

    @Keep
    @JvmStatic
    fun main(args: Array<String>) {
        val deviceName = args.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: "DeskTouchpad Virtual Mouse"
        val device = UhidMouseDevice()

        try {
            device.open(deviceName)
            System.out.println(RESPONSE_OK)
            System.out.flush()
        } catch (t: Throwable) {
            System.out.println("$RESPONSE_ERR_PREFIX${t.message ?: t::class.java.simpleName}")
            System.out.flush()
            exitProcess(1)
        }

        val input = DataInputStream(BufferedInputStream(System.`in`))
        try {
            while (true) {
                val cmd = input.read()
                if (cmd == -1 || cmd == CMD_CLOSE) {
                    break
                }
                if (cmd == CMD_REPORT) {
                    val buttons = input.readUnsignedByte()
                    val dx = input.readShort().toInt()
                    val dy = input.readShort().toInt()
                    val vScroll = input.readByte().toInt()
                    val hScroll = input.readByte().toInt()
                    device.sendReport(buttons, dx, dy, vScroll, hScroll)
                }
            }
        } catch (_: EOFException) {
            // Parent disconnected; clean shutdown.
        } catch (_: Throwable) {
            // Stream closed or I/O error; clean shutdown.
        } finally {
            device.close()
        }
    }
}
