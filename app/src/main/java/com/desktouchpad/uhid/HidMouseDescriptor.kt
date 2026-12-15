package com.desktouchpad.uhid

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin Linux UHID (`<linux/uhid.h>`) packet encoder and standard USB HID mouse
 * report descriptor with 5 buttons, 16-bit relative X/Y movement, vertical wheel, and
 * horizontal AC Pan scrolling.
 */
object HidMouseDescriptor {
    // enum uhid_event_type from <linux/uhid.h>
    const val UHID_DESTROY: Int = 1
    const val UHID_START: Int = 2
    const val UHID_STOP: Int = 3
    const val UHID_OPEN: Int = 4
    const val UHID_CLOSE: Int = 5
    const val UHID_CREATE2: Int = 11
    const val UHID_INPUT2: Int = 12

    // BUS_VIRTUAL from <linux/input.h>
    const val BUS_VIRTUAL: Short = 0x0006

    // sizeof(struct uhid_event) on Linux
    const val UHID_EVENT_SIZE: Int = 4380

    // Size of each HID input report payload (bytes)
    const val REPORT_SIZE: Int = 7

    private const val CREATE2_HEADER_SIZE =
        4 + // type (__u32)
            128 + // name[128]
            64 + // phys[64]
            64 + // uniq[64]
            2 + // rd_size (__u16)
            2 + // bus (__u16)
            4 + // vendor (__u32)
            4 + // product (__u32)
            4 + // version (__u32)
            4 // country (__u32)

    /**
     * Standard 7-byte relative mouse HID Report Descriptor:
     * - Byte 0: Buttons bitmask (bits 0..4 = Left, Right, Middle, Back, Forward; bits 5..7 = padding)
     * - Bytes 1..2: Relative X (signed 16-bit LE, -32767..32767)
     * - Bytes 3..4: Relative Y (signed 16-bit LE, -32767..32767)
     * - Byte 5: Vertical scroll wheel (signed 8-bit, -127..127)
     * - Byte 6: Horizontal scroll / Consumer AC Pan (signed 8-bit, -127..127)
     */
    val MOUSE_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
        0x05, 0x01,                         // Usage Page (Generic Desktop Controls)
        0x09, 0x02,                         // Usage (Mouse)
        0xA1.toByte(), 0x01,                // Collection (Application)
        0x09, 0x01,                         //   Usage (Pointer)
        0xA1.toByte(), 0x00,                //   Collection (Physical)

        // 5 Buttons + 3 padding bits (1 byte)
        0x05, 0x09,                         //     Usage Page (Button)
        0x19, 0x01,                         //     Usage Minimum (Button 1 - Left)
        0x29, 0x05,                         //     Usage Maximum (Button 5 - Forward)
        0x15, 0x00,                         //     Logical Minimum (0)
        0x25, 0x01,                         //     Logical Maximum (1)
        0x95.toByte(), 0x05,                //     Report Count (5)
        0x75, 0x01,                         //     Report Size (1)
        0x81.toByte(), 0x02,                //     Input (Data, Var, Abs)
        0x95.toByte(), 0x01,                //     Report Count (1)
        0x75, 0x03,                         //     Report Size (3)
        0x81.toByte(), 0x01,                //     Input (Const, Array, Abs)

        // 16-bit Relative X and Y (4 bytes)
        0x05, 0x01,                         //     Usage Page (Generic Desktop Controls)
        0x09, 0x30,                         //     Usage (X)
        0x09, 0x31,                         //     Usage (Y)
        0x16, 0x01, 0x80.toByte(),          //     Logical Minimum (-32767)
        0x26, 0xFF.toByte(), 0x7F,          //     Logical Maximum (32767)
        0x75, 0x10,                         //     Report Size (16)
        0x95.toByte(), 0x02,                //     Report Count (2)
        0x81.toByte(), 0x06,                //     Input (Data, Var, Rel)

        // 8-bit Relative Vertical Wheel (1 byte)
        0x09, 0x38,                         //     Usage (Wheel)
        0x15, 0x81.toByte(),                //     Logical Minimum (-127)
        0x25, 0x7F,                         //     Logical Maximum (127)
        0x75, 0x08,                         //     Report Size (8)
        0x95.toByte(), 0x01,                //     Report Count (1)
        0x81.toByte(), 0x06,                //     Input (Data, Var, Rel)

        // 8-bit Relative Horizontal Pan / AC Pan (1 byte)
        0x05, 0x0C,                         //     Usage Page (Consumer)
        0x0A, 0x38, 0x02,                   //     Usage (AC Pan = 0x0238)
        0x15, 0x81.toByte(),                //     Logical Minimum (-127)
        0x25, 0x7F,                         //     Logical Maximum (127)
        0x75, 0x08,                         //     Report Size (8)
        0x95.toByte(), 0x01,                //     Report Count (1)
        0x81.toByte(), 0x06,                //     Input (Data, Var, Rel)

        0xC0.toByte(),                      //   End Collection (Physical)
        0xC0.toByte(),                      // End Collection (Application)
    )

    fun buildCreate2Event(
        name: String = "DeskTouchpad Virtual Mouse",
        phys: String = "desktouchpad/uhid0",
        uniq: String = "desktouchpad-0",
        vendorId: Int = 0x1209,
        productId: Int = 0x0001,
        version: Int = 1,
        country: Int = 0,
    ): ByteArray {
        val rd = MOUSE_REPORT_DESCRIPTOR
        val buf = ByteBuffer.allocate(CREATE2_HEADER_SIZE + rd.size)
            .order(ByteOrder.LITTLE_ENDIAN)

        buf.putInt(UHID_CREATE2)
        putFixedString(buf, name, 128)
        putFixedString(buf, phys, 64)
        putFixedString(buf, uniq, 64)
        buf.putShort(rd.size.toShort())
        buf.putShort(BUS_VIRTUAL)
        buf.putInt(vendorId)
        buf.putInt(productId)
        buf.putInt(version)
        buf.putInt(country)
        buf.put(rd)

        return buf.array()
    }

    fun buildInput2Event(
        buttons: Int,
        dx: Int,
        dy: Int,
        vScroll: Int = 0,
        hScroll: Int = 0,
    ): ByteArray {
        val clampedDx = dx.coerceIn(-32767, 32767).toShort()
        val clampedDy = dy.coerceIn(-32767, 32767).toShort()
        val clampedVScroll = vScroll.coerceIn(-127, 127).toByte()
        val clampedHScroll = hScroll.coerceIn(-127, 127).toByte()

        val buf = ByteBuffer.allocate(4 + 2 + REPORT_SIZE)
            .order(ByteOrder.LITTLE_ENDIAN)

        buf.putInt(UHID_INPUT2)
        buf.putShort(REPORT_SIZE.toShort())
        buf.put((buttons and 0x1F).toByte())
        buf.putShort(clampedDx)
        buf.putShort(clampedDy)
        buf.put(clampedVScroll)
        buf.put(clampedHScroll)

        return buf.array()
    }

    fun buildDestroyEvent(): ByteArray {
        return ByteBuffer.allocate(4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(UHID_DESTROY)
            .array()
    }

    private fun putFixedString(buf: ByteBuffer, value: String, fieldBytes: Int) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val copyLen = minOf(bytes.size, fieldBytes - 1)
        buf.put(bytes, 0, copyLen)
        repeat(fieldBytes - copyLen) {
            buf.put(0)
        }
    }
}
