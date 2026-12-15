package com.desktouchpad.uhid

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.FileDescriptor
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Manages a kernel-level virtual HID mouse via `/dev/uhid`.
 *
 * Requires privileges allowed to open `/dev/uhid` (e.g. Shizuku `shell` UID 2000 with
 * `uhid` group access, or `root` UID 0).
 */
class UhidMouseDevice : Closeable {
    private val ioLock = Any()

    @Volatile
    private var fd: FileDescriptor? = null

    @Volatile
    private var drainThread: Thread? = null

    val isOpen: Boolean
        get() = fd != null

    @Throws(IOException::class)
    fun open(deviceName: String = "DeskTouchpad Virtual Mouse") {
        synchronized(ioLock) {
            if (fd != null) {
                return
            }

            val openedFd = try {
                Os.open(UHID_PATH, OsConstants.O_RDWR, 0)
            } catch (e: ErrnoException) {
                throw IOException(
                    "Failed to open $UHID_PATH (${OsConstants.errnoName(e.errno)}): ${e.message}",
                    e,
                )
            }

            try {
                val createPacket = HidMouseDescriptor.buildCreate2Event(name = deviceName)
                writeFully(openedFd, createPacket)
                fd = openedFd
                startKernelEventDrainer(openedFd)
            } catch (t: Throwable) {
                runCatching { Os.close(openedFd) }
                fd = null
                if (t is IOException) throw t
                throw IOException("Failed to register UHID mouse device: ${t.message}", t)
            }
        }
    }

    @Throws(IOException::class)
    fun sendReport(
        buttons: Int,
        dx: Int,
        dy: Int,
        vScroll: Int = 0,
        hScroll: Int = 0,
    ) {
        synchronized(ioLock) {
            val activeFd = fd ?: return
            val packet = HidMouseDescriptor.buildInput2Event(
                buttons = buttons,
                dx = dx,
                dy = dy,
                vScroll = vScroll,
                hScroll = hScroll,
            )
            writeFully(activeFd, packet)
        }
    }

    override fun close() {
        val fdToClose: FileDescriptor?
        val threadToStop: Thread?
        synchronized(ioLock) {
            fdToClose = fd
            threadToStop = drainThread
            fd = null
            drainThread = null
            if (fdToClose != null) {
                // Release any held buttons before destroying the virtual mouse.
                runCatching {
                    writeFully(fdToClose, HidMouseDescriptor.buildInput2Event(0, 0, 0, 0, 0))
                }
                runCatching {
                    writeFully(fdToClose, HidMouseDescriptor.buildDestroyEvent())
                }
                runCatching {
                    Os.close(fdToClose)
                }
            }
        }
        threadToStop?.interrupt()
    }

    private fun startKernelEventDrainer(targetFd: FileDescriptor) {
        val thread = Thread({
            val buf = ByteArray(HidMouseDescriptor.UHID_EVENT_SIZE)
            while (fd === targetFd && !Thread.currentThread().isInterrupted) {
                try {
                    val read = Os.read(targetFd, buf, 0, buf.size)
                    if (read <= 0) break
                } catch (_: ErrnoException) {
                    break
                } catch (_: InterruptedIOException) {
                    break
                } catch (_: Throwable) {
                    break
                }
            }
        }, "uhid-event-drain").apply {
            isDaemon = true
            start()
        }
        drainThread = thread
    }

    @Throws(IOException::class)
    private fun writeFully(targetFd: FileDescriptor, data: ByteArray) {
        var offset = 0
        while (offset < data.size) {
            val written = try {
                Os.write(targetFd, data, offset, data.size - offset)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EINTR) continue
                throw IOException(
                    "UHID write failed (${OsConstants.errnoName(e.errno)}): ${e.message}",
                    e,
                )
            }
            if (written <= 0) {
                throw IOException("UHID write returned $written")
            }
            offset += written
        }
    }

    private companion object {
        const val UHID_PATH = "/dev/uhid"
    }
}
