package com.desktouchpad.input

import com.desktouchpad.model.MouseButton
import com.desktouchpad.model.TouchpadSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TouchpadGestureEngineTest {

    private class FakeScheduler : DelayScheduler {
        private var pending: (() -> Unit)? = null

        override fun schedule(delayMs: Long, action: () -> Unit): CancellableTask {
            pending = action
            return object : CancellableTask {
                override fun cancel() {
                    if (pending === action) pending = null
                }
            }
        }

        fun firePending() {
            val task = pending
            pending = null
            task?.invoke()
        }
    }

    private sealed interface Event {
        data class Move(val dx: Int, val dy: Int) : Event
        data class Scroll(val v: Int, val h: Int) : Event
        data class Button(val mask: Int, val pressed: Boolean) : Event
        data class Tap(val mask: Int) : Event
    }

    private lateinit var scheduler: FakeScheduler
    private lateinit var events: MutableList<Event>
    private lateinit var engine: TouchpadGestureEngine

    @Before
    fun setUp() {
        scheduler = FakeScheduler()
        events = mutableListOf()
        engine = TouchpadGestureEngine(
            density = 1.0f,
            scheduler = scheduler,
            listener = object : TouchpadListener {
                override fun onMove(dx: Int, dy: Int) {
                    events += Event.Move(dx, dy)
                }

                override fun onScroll(vScroll: Int, hScroll: Int) {
                    events += Event.Scroll(vScroll, hScroll)
                }

                override fun onButtonChanged(buttonMask: Int, pressed: Boolean) {
                    events += Event.Button(buttonMask, pressed)
                }

                override fun onTap(buttonMask: Int) {
                    events += Event.Tap(buttonMask)
                }
            },
        )
        engine.settings = TouchpadSettings(
            pointerSensitivity = 1.0f,
            pointerAcceleration = false,
            scrollSensitivity = 1.0f,
            naturalScroll = true,
            tapToClick = true,
            tapAndDrag = true,
        )
    }

    @Test
    fun singleFingerTapEmitsLeftClickAfterWindow() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(TouchAction.UP, emptyList(), 60L)

        // Waiting for tap-and-drag window
        assertTrue(events.isEmpty())

        scheduler.firePending()
        assertEquals(listOf(Event.Tap(MouseButton.LEFT)), events)
    }

    @Test
    fun tapAndDragHoldsLeftButtonWhileMoving() {
        // First tap
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(TouchAction.UP, emptyList(), 50L)

        // Second touch within double-tap window -> press & drag
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 110L)
        engine.onTouch(TouchAction.MOVE, listOf(TouchPoint(0, 120f, 100f)), 130L)
        engine.onTouch(TouchAction.MOVE, listOf(TouchPoint(0, 140f, 110f)), 150L)
        engine.onTouch(TouchAction.UP, emptyList(), 200L)

        assertEquals(Event.Button(MouseButton.LEFT, true), events.first())
        assertTrue(events.any { it is Event.Move && it.dx > 0 })
        assertEquals(Event.Button(MouseButton.LEFT, false), events.last())
        assertTrue(events.none { it is Event.Tap })
    }

    @Test
    fun quickDoubleTapEmitsTwoLeftClicks() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(TouchAction.UP, emptyList(), 40L)

        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 100L)
        engine.onTouch(TouchAction.UP, emptyList(), 140L)

        assertEquals(
            listOf(
                Event.Button(MouseButton.LEFT, true),
                Event.Button(MouseButton.LEFT, false),
                Event.Tap(MouseButton.LEFT),
            ),
            events,
        )
    }

    @Test
    fun singleFingerMovementEmitsRelativeDeltas() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(TouchAction.MOVE, listOf(TouchPoint(0, 115f, 100f)), 16L)
        engine.onTouch(TouchAction.MOVE, listOf(TouchPoint(0, 125f, 110f)), 32L)
        engine.onTouch(TouchAction.UP, emptyList(), 50L)

        val moves = events.filterIsInstance<Event.Move>()
        assertTrue(moves.isNotEmpty())
        assertTrue(moves.sumOf { it.dx } > 0)
        assertTrue(moves.sumOf { it.dy } > 0)
        assertTrue(events.none { it is Event.Tap })
    }

    @Test
    fun twoFingerTapEmitsRightClick() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(
            TouchAction.POINTER_DOWN,
            listOf(TouchPoint(0, 100f, 100f), TouchPoint(1, 150f, 100f)),
            15L,
        )
        engine.onTouch(TouchAction.POINTER_UP, listOf(TouchPoint(1, 150f, 100f)), 80L)
        engine.onTouch(TouchAction.UP, emptyList(), 90L)

        assertEquals(listOf(Event.Tap(MouseButton.RIGHT)), events)
    }

    @Test
    fun threeFingerTapEmitsMiddleClick() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(
            TouchAction.POINTER_DOWN,
            listOf(TouchPoint(0, 100f, 100f), TouchPoint(1, 140f, 100f)),
            10L,
        )
        engine.onTouch(
            TouchAction.POINTER_DOWN,
            listOf(TouchPoint(0, 100f, 100f), TouchPoint(1, 140f, 100f), TouchPoint(2, 180f, 100f)),
            20L,
        )
        engine.onTouch(TouchAction.POINTER_UP, listOf(TouchPoint(0, 100f, 100f), TouchPoint(1, 140f, 100f)), 70L)
        engine.onTouch(TouchAction.POINTER_UP, listOf(TouchPoint(0, 100f, 100f)), 80L)
        engine.onTouch(TouchAction.UP, emptyList(), 90L)

        assertEquals(listOf(Event.Tap(MouseButton.MIDDLE)), events)
    }

    @Test
    fun twoFingerVerticalSwipeScrollsWithNaturalDirection() {
        engine.onTouch(TouchAction.DOWN, listOf(TouchPoint(0, 100f, 100f)), 0L)
        engine.onTouch(
            TouchAction.POINTER_DOWN,
            listOf(TouchPoint(0, 100f, 100f), TouchPoint(1, 150f, 100f)),
            10L,
        )
        // Drag both fingers down by 40dp -> natural scroll pulls content down -> positive wheel
        engine.onTouch(
            TouchAction.MOVE,
            listOf(TouchPoint(0, 100f, 140f), TouchPoint(1, 150f, 140f)),
            30L,
        )
        engine.onTouch(TouchAction.POINTER_UP, listOf(TouchPoint(0, 100f, 140f)), 50L)
        engine.onTouch(TouchAction.UP, emptyList(), 60L)

        val scrolls = events.filterIsInstance<Event.Scroll>()
        assertTrue(scrolls.isNotEmpty())
        assertTrue(scrolls.sumOf { it.v } > 0)
        assertEquals(0, scrolls.sumOf { it.h })
    }
}
