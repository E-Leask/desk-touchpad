package com.desktouchpad.uhid

import com.desktouchpad.model.DesktopDirection

/**
 * Parses Android 16's `DisplayTopologyGraph` section from `dumpsys input` to find which
 * edge (`LEFT`, `TOP`, `RIGHT`, `BOTTOM`) of the primary phone display (`displayId(0)`)
 * connects to the adjacent external desktop display.
 */
object DisplayTopologyParser {
    private val ADJACENT_LINE_REGEX = Regex("""displayId\(0\)\s*:\s*AdjacentDisplays\s*:\s*\[([^\]]*)\]""")
    private val POSITION_REGEX = Regex("""\b(LEFT|TOP|RIGHT|BOTTOM)\b""", RegexOption.IGNORE_CASE)

    fun parsePrimaryAdjacentDirection(dumpsysInput: String): DesktopDirection? {
        val lineMatch = ADJACENT_LINE_REGEX.find(dumpsysInput) ?: return null
        val insideBrackets = lineMatch.groupValues[1]
        if (insideBrackets.isBlank()) return null

        val posMatch = POSITION_REGEX.find(insideBrackets) ?: return null
        return when (posMatch.groupValues[1].uppercase()) {
            "LEFT" -> DesktopDirection.LEFT
            "TOP" -> DesktopDirection.TOP
            "RIGHT" -> DesktopDirection.RIGHT
            "BOTTOM" -> DesktopDirection.BOTTOM
            else -> null
        }
    }
}
