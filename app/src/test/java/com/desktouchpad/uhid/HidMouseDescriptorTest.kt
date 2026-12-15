package com.desktouchpad.uhid

import com.desktouchpad.model.MouseButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class HidMouseDescriptorTest {

    @Test
    fun create2PacketMatchesKernelStructLayout() {
        val packet = HidMouseDescriptor.buildCreate2Event(
            name = "DeskTouchpad Test",
            phys = "phys0",
            uniq = "uniq0",
            vendorId = 0x1209,
            productId = 0x0042,
            version = 3,
            country = 0,
        )

        val rd = HidMouseDescriptor.MOUSE_REPORT_DESCRIPTOR
        assertEquals(280 + rd.size, packet.size)

        val buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(HidMouseDescriptor.UHID_CREATE2, buf.getInt(0))

        val nameBytes = ByteArray(128)
        buf.position(4)
        buf.get(nameBytes)
        val nameStr = String(nameBytes, Charsets.UTF_8).trimEnd('\u0000')
        assertEquals("DeskTouchpad Test", nameStr)

        assertEquals(rd.size.toShort(), buf.getShort(260))
        assertEquals(HidMouseDescriptor.BUS_VIRTUAL, buf.getShort(262))
        assertEquals(0x1209, buf.getInt(264))
        assertEquals(0x0042, buf.getInt(268))
        assertEquals(3, buf.getInt(272))
        assertEquals(0, buf.getInt(276))

        // Verify descriptor starts with Usage Page (Generic Desktop) + Usage (Mouse)
        assertEquals(0x05.toByte(), packet[280])
        assertEquals(0x01.toByte(), packet[281])
        assertEquals(0x09.toByte(), packet[282])
        assertEquals(0x02.toByte(), packet[283])
        // Ends with two End Collection items (0xC0, 0xC0)
        assertEquals(0xC0.toByte(), packet[packet.lastIndex - 1])
        assertEquals(0xC0.toByte(), packet[packet.lastIndex])
    }

    @Test
    fun input2PacketEncodesButtonsAxesAndClampsBounds() {
        val packet = HidMouseDescriptor.buildInput2Event(
            buttons = MouseButton.LEFT or MouseButton.RIGHT,
            dx = 50000,
            dy = -50000,
            vScroll = 200,
            hScroll = -200,
        )

        assertEquals(13, packet.size)
        val buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(HidMouseDescriptor.UHID_INPUT2, buf.getInt(0))
        assertEquals(HidMouseDescriptor.REPORT_SIZE.toShort(), buf.getShort(4))
        assertEquals((MouseButton.LEFT or MouseButton.RIGHT).toByte(), buf.get(6))
        assertEquals(32767.toShort(), buf.getShort(7))
        assertEquals((-32767).toShort(), buf.getShort(9))
        assertEquals(127.toByte(), buf.get(11))
        assertEquals((-127).toByte(), buf.get(12))
    }

    @Test
    fun destroyPacketHasValidType() {
        val packet = HidMouseDescriptor.buildDestroyEvent()
        assertEquals(4, packet.size)
        val type = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN).getInt(0)
        assertEquals(HidMouseDescriptor.UHID_DESTROY, type)
    }

    @Test
    fun longDeviceNameIsSafelyTruncatedAndNullTerminated() {
        val longName = "A".repeat(300)
        val packet = HidMouseDescriptor.buildCreate2Event(name = longName)
        // Byte at end of 128-byte name field (offset 4 + 127 = 131) must remain NUL.
        assertEquals(0.toByte(), packet[131])
        assertTrue(packet[130] == 'A'.code.toByte())
    }
}
