package com.desktouchpad.input

import android.view.InputDevice
import android.view.MotionEvent

object MouseEventFilter {
    fun isMouseEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE) ||
            event.isFromSource(InputDevice.SOURCE_MOUSE_RELATIVE)
        ) {
            return true
        }
        for (i in 0 until event.pointerCount) {
            if (event.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE) {
                return true
            }
        }
        return false
    }
}
