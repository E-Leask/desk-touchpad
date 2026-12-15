package com.desktouchpad.input

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.desktouchpad.model.TouchpadSettings

/**
 * Low-latency raw [MotionEvent] touchpad surface with subtle active-finger indicators and
 * Android edge-gesture exclusion so swiping near the display edge never triggers system Back.
 */
class TouchpadView(context: Context) : View(context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val exclusionRect = Rect()
    private val activeTouches = mutableListOf<TouchPoint>()

    private var onMoveCallback: (Int, Int) -> Unit = { _, _ -> }
    private var onScrollCallback: (Int, Int) -> Unit = { _, _ -> }
    private var onButtonChangedCallback: (Int, Boolean) -> Unit = { _, _ -> }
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
        scheduler = DelayScheduler { delayMs, action ->
            val runnable = Runnable { action() }
            mainHandler.postDelayed(runnable, delayMs)
            object : CancellableTask {
                override fun cancel() {
                    mainHandler.removeCallbacks(runnable)
                }
            }
        },
        listener = object : TouchpadListener {
            override fun onMove(dx: Int, dy: Int) {
                onMoveCallback(dx, dy)
            }

            override fun onScroll(vScroll: Int, hScroll: Int) {
                onScrollCallback(vScroll, hScroll)
            }

            override fun onButtonChanged(buttonMask: Int, pressed: Boolean) {
                if (pressed && currentSettings.hapticFeedback) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                onButtonChangedCallback(buttonMask, pressed)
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
        onButtonChanged: (Int, Boolean) -> Unit,
        onTap: (Int) -> Unit,
    ) {
        currentSettings = settings
        engine.settings = settings
        isInteractive = interactive
        onMoveCallback = onMove
        onScrollCallback = onScroll
        onButtonChangedCallback = onButtonChanged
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

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isInteractive) return false

        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> TouchAction.DOWN
            MotionEvent.ACTION_POINTER_DOWN -> TouchAction.POINTER_DOWN
            MotionEvent.ACTION_MOVE -> TouchAction.MOVE
            MotionEvent.ACTION_POINTER_UP -> TouchAction.POINTER_UP
            MotionEvent.ACTION_UP -> TouchAction.UP
            MotionEvent.ACTION_CANCEL -> TouchAction.CANCEL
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
}
