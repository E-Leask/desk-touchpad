package com.desktouchpad.input

import com.desktouchpad.model.MouseButton
import com.desktouchpad.model.TouchpadSettings
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.truncate

enum class TouchAction {
    DOWN,
    POINTER_DOWN,
    MOVE,
    POINTER_UP,
    UP,
    CANCEL,
}

data class TouchPoint(
    val id: Int,
    val x: Float,
    val y: Float,
)

interface TouchpadListener {
    fun onMove(dx: Int, dy: Int)
    fun onScroll(vScroll: Int, hScroll: Int)
    fun onTap(buttonMask: Int)
}

/**
 * Pure-Kotlin laptop touchpad gesture state machine.
 *
 * Supports:
 * - Single-finger cursor motion with density normalization, optional velocity acceleration,
 *   and fractional sub-pixel remainder accumulation.
 * - Instant single-finger tap-to-click (zero-latency).
 * - Two-finger tap for Right Click.
 * - Three-finger tap for Middle Click.
 * - Two-finger vertical & horizontal scrolling (with natural scroll toggle & axis stabilization).
 *
 * Dragging is performed by holding the dedicated Left Click button while moving on the touchpad.
 */
class TouchpadGestureEngine(
    private val density: Float,
    private val listener: TouchpadListener,
) {
    var settings: TouchpadSettings = TouchpadSettings()

    private enum class State {
        IDLE,
        ONE_FINGER_DOWN,
        MOVING,
        TWO_FINGER_DOWN,
        TWO_FINGER_SCROLLING,
        THREE_FINGER_DOWN,
        IGNORE_UNTIL_UP,
    }

    private var state: State = State.IDLE
    private var downTimeMs: Long = 0L
    private var lastMoveTimeMs: Long = 0L
    private var maxPointers: Int = 0
    private var primaryPointerId: Int = -1

    private val startPoints = HashMap<Int, TouchPoint>()
    private val lastPoints = HashMap<Int, TouchPoint>()

    private var residualX: Float = 0f
    private var residualY: Float = 0f
    private var scrollResidualX: Float = 0f
    private var scrollResidualY: Float = 0f

    fun onTouch(action: TouchAction, pointers: List<TouchPoint>, timestampMs: Long) {
        when (action) {
            TouchAction.CANCEL -> reset()
            TouchAction.DOWN -> handleDown(pointers, timestampMs)
            TouchAction.POINTER_DOWN -> handlePointerDown(pointers, timestampMs)
            TouchAction.MOVE -> handleMove(pointers, timestampMs)
            TouchAction.POINTER_UP -> handlePointerUp(pointers)
            TouchAction.UP -> handleUp(timestampMs)
        }
    }

    fun reset() {
        state = State.IDLE
        clearTracking()
    }

    private fun handleDown(pointers: List<TouchPoint>, timestampMs: Long) {
        val first = pointers.firstOrNull() ?: return
        clearTracking()
        downTimeMs = timestampMs
        lastMoveTimeMs = timestampMs
        maxPointers = 1
        primaryPointerId = first.id
        startPoints[first.id] = first
        lastPoints[first.id] = first
        state = State.ONE_FINGER_DOWN
    }

    private fun handlePointerDown(pointers: List<TouchPoint>, timestampMs: Long) {
        if (pointers.isEmpty()) return
        if (state == State.IDLE) {
            handleDown(listOf(pointers.first()), timestampMs)
            if (pointers.size == 1) return
        }

        maxPointers = maxOf(maxPointers, pointers.size)
        for (p in pointers) {
            if (!startPoints.containsKey(p.id)) {
                startPoints[p.id] = p
            }
            lastPoints[p.id] = p
        }
        lastMoveTimeMs = timestampMs

        when (state) {
            State.ONE_FINGER_DOWN -> {
                if (pointers.size == 2) {
                    state = State.TWO_FINGER_DOWN
                } else if (pointers.size >= 3) {
                    state = State.THREE_FINGER_DOWN
                }
            }
            State.MOVING -> {
                if (pointers.size >= 2) {
                    scrollResidualX = 0f
                    scrollResidualY = 0f
                    state = State.TWO_FINGER_SCROLLING
                }
            }
            State.TWO_FINGER_DOWN -> {
                if (pointers.size >= 3) {
                    state = State.THREE_FINGER_DOWN
                }
            }
            else -> Unit
        }
    }

    private fun handleMove(pointers: List<TouchPoint>, timestampMs: Long) {
        if (pointers.isEmpty()) return
        val dtSec = ((timestampMs - lastMoveTimeMs) / 1000f).coerceIn(0.002f, 0.1f)

        when (state) {
            State.ONE_FINGER_DOWN -> {
                val p = pointers.firstOrNull { it.id == primaryPointerId } ?: pointers.first()
                val start = startPoints[p.id] ?: p
                if (distanceDp(start, p) >= TAP_SLOP_DP) {
                    state = State.MOVING
                    val prev = lastPoints[p.id] ?: start
                    emitPointerMove(p.x - prev.x, p.y - prev.y, dtSec)
                    updateLastPoints(pointers, timestampMs)
                }
            }

            State.MOVING -> {
                val p = pointers.firstOrNull { it.id == primaryPointerId } ?: pointers.first()
                primaryPointerId = p.id
                val prev = lastPoints[p.id]
                if (prev != null) {
                    emitPointerMove(p.x - prev.x, p.y - prev.y, dtSec)
                }
                updateLastPoints(pointers, timestampMs)
            }

            State.TWO_FINGER_DOWN -> {
                val maxTravel = pointers.maxOfOrNull { p ->
                    val start = startPoints[p.id] ?: p
                    distanceDp(start, p)
                } ?: 0f

                if (maxTravel >= SCROLL_SLOP_DP) {
                    if (pointers.size >= 2) {
                        state = State.TWO_FINGER_SCROLLING
                        scrollResidualX = 0f
                        scrollResidualY = 0f
                        emitTwoFingerScroll(pointers)
                    } else {
                        state = State.IGNORE_UNTIL_UP
                    }
                    updateLastPoints(pointers, timestampMs)
                }
            }

            State.TWO_FINGER_SCROLLING -> {
                if (pointers.size >= 2) {
                    emitTwoFingerScroll(pointers)
                }
                updateLastPoints(pointers, timestampMs)
            }

            State.THREE_FINGER_DOWN -> {
                val maxTravel = pointers.maxOfOrNull { p ->
                    val start = startPoints[p.id] ?: p
                    distanceDp(start, p)
                } ?: 0f
                if (maxTravel >= SCROLL_SLOP_DP) {
                    state = State.IGNORE_UNTIL_UP
                }
            }

            State.IDLE, State.IGNORE_UNTIL_UP -> Unit
        }
    }

    private fun handlePointerUp(remainingPointers: List<TouchPoint>) {
        lastPoints.clear()
        for (p in remainingPointers) {
            lastPoints[p.id] = p
        }

        if (state == State.TWO_FINGER_SCROLLING && remainingPointers.size < 2) {
            state = State.IGNORE_UNTIL_UP
        }
    }

    private fun handleUp(timestampMs: Long) {
        val elapsed = timestampMs - downTimeMs

        when (state) {
            State.ONE_FINGER_DOWN -> {
                if (settings.tapToClick && maxPointers == 1 && elapsed <= TAP_TIMEOUT_MS) {
                    listener.onTap(MouseButton.LEFT)
                }
            }

            State.TWO_FINGER_DOWN -> {
                if (settings.tapToClick && maxPointers == 2 && elapsed <= TWO_FINGER_TAP_TIMEOUT_MS) {
                    listener.onTap(MouseButton.RIGHT)
                }
            }

            State.THREE_FINGER_DOWN -> {
                if (settings.tapToClick && maxPointers == 3 && elapsed <= TWO_FINGER_TAP_TIMEOUT_MS) {
                    listener.onTap(MouseButton.MIDDLE)
                }
            }

            else -> Unit
        }

        state = State.IDLE
        clearTracking()
    }

    private fun emitPointerMove(rawDx: Float, rawDy: Float, dtSec: Float) {
        val safeDensity = density.coerceAtLeast(0.5f)
        val dpX = rawDx / safeDensity
        val dpY = rawDy / safeDensity

        val accel = if (settings.pointerAcceleration) {
            val speedDpPerSec = hypot(dpX.toDouble(), dpY.toDouble()).toFloat() / dtSec
            val ramp = ((speedDpPerSec - ACCEL_MIN_SPEED_DP) / (ACCEL_MAX_SPEED_DP - ACCEL_MIN_SPEED_DP))
                .coerceIn(0f, 1f)
            1.0f + ramp * ACCEL_MAX_BOOST
        } else {
            1.0f
        }

        val scale = settings.pointerSensitivity * BASE_POINTER_GAIN * accel
        residualX += dpX * scale
        residualY += dpY * scale

        val outX = truncate(residualX).toInt()
        val outY = truncate(residualY).toInt()
        residualX -= outX
        residualY -= outY

        if (outX != 0 || outY != 0) {
            listener.onMove(outX, outY)
        }
    }

    private fun emitTwoFingerScroll(pointers: List<TouchPoint>) {
        var sumDx = 0f
        var sumDy = 0f
        var count = 0
        for (p in pointers) {
            val prev = lastPoints[p.id] ?: continue
            sumDx += (p.x - prev.x)
            sumDy += (p.y - prev.y)
            count++
        }
        if (count == 0) return

        val safeDensity = density.coerceAtLeast(0.5f)
        var avgDpX = (sumDx / count) / safeDensity
        var avgDpY = (sumDy / count) / safeDensity

        if (abs(avgDpY) > abs(avgDpX) * AXIS_LOCK_RATIO) {
            avgDpX = 0f
        } else if (abs(avgDpX) > abs(avgDpY) * AXIS_LOCK_RATIO) {
            avgDpY = 0f
        }

        val stepDp = (BASE_SCROLL_STEP_DP / settings.scrollSensitivity.coerceAtLeast(0.2f))

        // HID vertical wheel: +1 scrolls viewport UP (content DOWN).
        val vDelta = if (settings.naturalScroll) avgDpY else -avgDpY

        // HID horizontal AC Pan: +1 pans viewport RIGHT (content LEFT).
        val hDelta = if (settings.naturalScroll) -avgDpX else avgDpX

        scrollResidualY += vDelta / stepDp
        scrollResidualX += hDelta / stepDp

        val vTicks = truncate(scrollResidualY).toInt()
        val hTicks = truncate(scrollResidualX).toInt()
        scrollResidualY -= vTicks
        scrollResidualX -= hTicks

        if (vTicks != 0 || hTicks != 0) {
            listener.onScroll(vTicks, hTicks)
        }
    }

    private fun updateLastPoints(pointers: List<TouchPoint>, timestampMs: Long) {
        lastPoints.clear()
        for (p in pointers) {
            lastPoints[p.id] = p
        }
        lastMoveTimeMs = timestampMs
    }

    private fun clearTracking() {
        startPoints.clear()
        lastPoints.clear()
        residualX = 0f
        residualY = 0f
        scrollResidualX = 0f
        scrollResidualY = 0f
        maxPointers = 0
        primaryPointerId = -1
    }

    private fun distanceDp(a: TouchPoint, b: TouchPoint): Float {
        val safeDensity = density.coerceAtLeast(0.5f)
        return hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat() / safeDensity
    }

    companion object {
        const val TAP_TIMEOUT_MS: Long = 200L
        const val TWO_FINGER_TAP_TIMEOUT_MS: Long = 260L
        const val TAP_SLOP_DP: Float = 8f
        const val SCROLL_SLOP_DP: Float = 8f

        private const val BASE_POINTER_GAIN: Float = 1.6f
        private const val ACCEL_MIN_SPEED_DP: Float = 60f
        private const val ACCEL_MAX_SPEED_DP: Float = 900f
        private const val ACCEL_MAX_BOOST: Float = 1.6f
        private const val BASE_SCROLL_STEP_DP: Float = 18f
        private const val AXIS_LOCK_RATIO: Float = 1.6f
    }
}
