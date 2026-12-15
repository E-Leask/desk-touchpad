package com.desktouchpad.uhid

import com.desktouchpad.model.DesktopDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayTopologyParserTest {

    @Test
    fun parsesAdjacentRightDisplay() {
        val dump = """
            DisplayTopologyGraph:
              PrimaryDisplayId: 0
              TopologyGraph:
                displayId(0):AdjacentDisplays: [AdjacentDisplay{displayId: 2, position: RIGHT, offsetDp: 0.0}]
        """.trimIndent()

        assertEquals(DesktopDirection.RIGHT, DisplayTopologyParser.parsePrimaryAdjacentDirection(dump))
    }

    @Test
    fun parsesAdjacentTopDisplay() {
        val dump = "      displayId(0):AdjacentDisplays: [(displayId=3, position=TOP, offset=12.5)]"
        assertEquals(DesktopDirection.TOP, DisplayTopologyParser.parsePrimaryAdjacentDirection(dump))
    }

    @Test
    fun parsesAdjacentLeftDisplay() {
        val dump = "      displayId(0):AdjacentDisplays: [displayId=2 position=LEFT]"
        assertEquals(DesktopDirection.LEFT, DisplayTopologyParser.parsePrimaryAdjacentDirection(dump))
    }

    @Test
    fun parsesAdjacentBottomDisplay() {
        val dump = "      displayId(0):AdjacentDisplays: [displayId=2 position=bottom]"
        assertEquals(DesktopDirection.BOTTOM, DisplayTopologyParser.parsePrimaryAdjacentDirection(dump))
    }

    @Test
    fun returnsNullWhenNoAdjacentDisplays() {
        val dump = """
            DisplayTopologyGraph:
              PrimaryDisplayId: 0
              TopologyGraph:
                displayId(0):AdjacentDisplays: []
        """.trimIndent()

        assertNull(DisplayTopologyParser.parsePrimaryAdjacentDirection(dump))
    }
}
