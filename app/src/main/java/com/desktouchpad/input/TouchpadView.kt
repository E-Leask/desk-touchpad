package com.desktouchpad.input

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import com.desktouchpad.model.TouchpadSettings

/**
 * Low-latency raw [MotionEvent] touchpad surface with subtle active-finger indicators and
 * Android edge-gesture exclusion.
 *
 * Mouse pointer events (e.g., if the virtual mouse cursor moves over the phone screen on top
 * of this touchpad UI) are intentionally swallowed and ignored so the cursor cannot interact
 * with the touchpad or create an input feedback loop.
 */
class TouchpadView(context: Context) : View(context) {
    private val exclusionRect = Rect()
    private val activeTouches = mutableListOf<TouchPoint>()

    private var onMoveCallback: (Int, Int) -> Unit = { _, _ -> }
    private var onScrollCallback: (Int, Int) -> Unit = { _, _ -> }
    private var onTapCallback: (Int) -> Unit = {}

    private var isInteractive: Boolean = true
    private var currentSettings: TouchpadSettings = TouchpadSettings()

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x1AFFFFFF
        style = Paint.Style.FILL
    }

    private val touchOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x3360A5FA
        style = Paint.Style.FILL
    }

    private val touchInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC93C5FD.toInt()
        style = Paint.Style.FILL
    }

    private val engine: TouchpadGestureEngine = TouchpadGestureEngine(
        density = resources.displayMetrics.density,
        listener = object : TouchpadListener {
            override fun onMove(dx: Int, dy: Int) {
                onMoveCallback(dx, dy)
            }

            override fun onScroll(vScroll: Int, hScroll: Int) {
                onScrollCallback(vScroll, hScroll)
            }

            override fun onTap(buttonMask: Int) {
                if (currentSettings.hapticFeedback) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                onTapCallback(buttonMask)
            }
        },
    )

    fun configure(
        settings: TouchpadSettings,
        interactive: Boolean,
        onMove: (Int, Int) -> Unit,
        onScroll: (Int, Int) -> Unit,
        onTap: (Int) -> Unit,
    ) {
        currentSettings = settings
        engine.settings = settings
        isInteractive = interactive
        onMoveCallback = onMove
        onScrollCallback = onScroll
        onTapCallback = onTap
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exclusionRect.set(0, 0, w, h)
            systemGestureExclusionRects = listOf(exclusionRect)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        engine.reset()
        activeTouches.clear()
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (isMouseEvent(event)) return true
        return super.onHoverEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (isMouseEvent(event)) return true
        return super.onGenericMotionEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Never allow mouse clicks/drags to interact with the touchpad surface.
        if (isMouseEvent(event)) return true
        if (!isInteractive) return false

        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                TouchAction.DOWN
            }
            MotionEvent.ACTION_POINTER_DOWN -> TouchAction.POINTER_DOWN
            MotionEvent.ACTION_MOVE -> TouchAction.MOVE
            MotionEvent.ACTION_POINTER_UP -> TouchAction.POINTER_UP
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                TouchAction.UP
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                TouchAction.CANCEL
            }
            else -> return true
        }

        val liftedIndex = if (action == TouchAction.POINTER_UP) event.actionIndex else -1
        val points = if (action == TouchAction.UP || action == TouchAction.CANCEL) {
            emptyList()
        } else {
            buildList(event.pointerCount) {
                for (i in 0 until event.pointerCount) {
                    if (i == liftedIndex) continue
                    add(TouchPoint(event.getPointerId(i), event.getX(i), event.getY(i)))
                }
            }
        }

        engine.onTouch(action, points, event.eventTime)

        activeTouches.clear()
        activeTouches.addAll(points)
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density

        // Subtle tactile dot grid across the touchpad surface.
        val spacing = 28f * density
        val dotRadius = 1.25f * density
        var y = spacing * 0.5f
        while (y < height) {
            var x = spacing * 0.5f
            while (x < width) {
                canvas.drawCircle(x, y, dotRadius, gridPaint)
                x += spacing
            }
            y += spacing
        }

        // Subtle touch contact rings.
        val outerRadius = 26f * density
        val innerRadius = 6f * density
        for (touch in activeTouches) {
            canvas.drawCircle(touch.x, touch.y, outerRadius, touchOuterPaint)
            canvas.drawCircle(touch.x, touch.y, innerRadius, touchInnerPaint)
        }
    }

    companion object {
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
}
