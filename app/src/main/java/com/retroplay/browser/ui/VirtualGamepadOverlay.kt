package com.retroplay.browser.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

@SuppressLint("ClickableViewAccessibility")
class VirtualGamepadOverlay(context: Context) : FrameLayout(context) {

    var targetWebView: WebView? = null
    var isEditMode: Boolean = false
        set(value) {
            field = value
            editBadge.visibility = if (value) View.VISIBLE else View.GONE
        }

    private var controlScale: Float = 1.0f
    private var controlAlpha: Float = 0.78f

    private var cursorX: Float = 400f
    private var cursorY: Float = 300f
    private var showCursor: Boolean = true

    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        style = Paint.Style.FILL
    }
    private val cursorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val wasdCluster: LinearLayout
    private val arrowsCluster: LinearLayout
    private val actionCluster: LinearLayout
    private val mouseCluster: LinearLayout
    private val editBadge: TextView

    init {
        setWillNotDraw(false)
        visibility = View.GONE

        editBadge = TextView(context).apply {
            text = "وضع التحريك مفعل: اسحب أي لوحة لتغيير مكانها"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#00E5FF"))
            setPadding(24, 10, 24, 10)
            textSize = 12f
            visibility = View.GONE
        }
        addView(
            editBadge,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = 16
            }
        )

        wasdCluster = buildDpadCluster(
            title = "WASD",
            up = "W" to KeyEvent.KEYCODE_W,
            left = "A" to KeyEvent.KEYCODE_A,
            down = "S" to KeyEvent.KEYCODE_S,
            right = "D" to KeyEvent.KEYCODE_D
        )
        addView(
            wasdCluster,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.START
                marginStart = 20
                bottomMargin = 24
            }
        )

        arrowsCluster = buildDpadCluster(
            title = "أسهم",
            up = "▲" to KeyEvent.KEYCODE_DPAD_UP,
            left = "◄" to KeyEvent.KEYCODE_DPAD_LEFT,
            down = "▼" to KeyEvent.KEYCODE_DPAD_DOWN,
            right = "►" to KeyEvent.KEYCODE_DPAD_RIGHT
        )
        addView(
            arrowsCluster,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                marginEnd = 20
                bottomMargin = 24
            }
        )

        actionCluster = buildActionCluster()
        addView(
            actionCluster,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                marginStart = 20
            }
        )

        mouseCluster = buildMouseCluster()
        addView(
            mouseCluster,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                marginEnd = 20
            }
        )

        applyAppearance()
    }

    fun setControlScale(scale: Float) {
        controlScale = scale.coerceIn(0.7f, 1.4f)
        applyAppearance()
    }

    fun setControlAlpha(alphaValue: Float) {
        controlAlpha = alphaValue.coerceIn(0.3f, 1.0f)
        applyAppearance()
    }

    fun getControlScale(): Float = controlScale
    fun getControlAlpha(): Float = controlAlpha

    private fun applyAppearance() {
        listOf(wasdCluster, arrowsCluster, actionCluster, mouseCluster).forEach { cluster ->
            cluster.scaleX = controlScale
            cluster.scaleY = controlScale
            cluster.alpha = controlAlpha
        }
    }

    private fun buildDpadCluster(
        title: String,
        up: Pair<String, Int>,
        left: Pair<String, Int>,
        down: Pair<String, Int>,
        right: Pair<String, Int>
    ): LinearLayout {
        val container = createClusterContainer(title)
        val grid = GridLayout(context).apply {
            rowCount = 2
            columnCount = 3
        }
        grid.addView(createSpacer())
        grid.addView(createKeyButton(up.first, up.second))
        grid.addView(createSpacer())
        grid.addView(createKeyButton(left.first, left.second))
        grid.addView(createKeyButton(down.first, down.second))
        grid.addView(createKeyButton(right.first, right.second))
        container.addView(grid)
        enableClusterDrag(container)
        return container
    }

    private fun buildActionCluster(): LinearLayout {
        val container = createClusterContainer("أزرار")
        val row = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        row.addView(createKeyButton("Space", KeyEvent.KEYCODE_SPACE, widthDp = 64))
        row.addView(createKeyButton("Enter", KeyEvent.KEYCODE_ENTER, widthDp = 64))
        row.addView(createKeyButton("Esc", KeyEvent.KEYCODE_ESCAPE, widthDp = 64))
        container.addView(row)
        enableClusterDrag(container)
        return container
    }

    private fun buildMouseCluster(): LinearLayout {
        val container = createClusterContainer("ماوس")

        val pad = TextView(context).apply {
            text = "حرك المؤشر هنا"
            setTextColor(Color.parseColor("#9AA5B4"))
            textSize = 11f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#222B3A"))
                setStroke(2, Color.parseColor("#00E5FF"))
                cornerRadius = 14f
            }
            layoutParams = LinearLayout.LayoutParams(dp(120), dp(76)).apply {
                bottomMargin = dp(6)
            }
        }

        var lastTouchX = 0f
        var lastTouchY = 0f
        pad.setOnTouchListener { _, event ->
            if (isEditMode) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    showCursor = true
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.x - lastTouchX) * 1.4f
                    val dy = (event.y - lastTouchY) * 1.4f
                    lastTouchX = event.x
                    lastTouchY = event.y
                    val maxW = (width.takeIf { it > 0 } ?: 1000).toFloat()
                    val maxH = (height.takeIf { it > 0 } ?: 1000).toFloat()
                    cursorX = (cursorX + dx).coerceIn(0f, maxW)
                    cursorY = (cursorY + dy).coerceIn(0f, maxH)
                    invalidate()
                }
            }
            true
        }

        val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val leftClick = createActionButton("أيسر", 56) { dispatchMouseClick(isRight = false) }
        val rightClick = createActionButton("أيمن", 56) { dispatchMouseClick(isRight = true) }
        btnRow.addView(leftClick)
        btnRow.addView(rightClick)

        val scrollRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollUp = createActionButton("▲ تمرير", 56) { dispatchScroll(1f) }
        val scrollDown = createActionButton("▼ تمرير", 56) { dispatchScroll(-1f) }
        scrollRow.addView(scrollUp)
        scrollRow.addView(scrollDown)

        container.addView(pad)
        container.addView(btnRow)
        container.addView(scrollRow)
        enableClusterDrag(container)
        return container
    }

    private fun createClusterContainer(label: String): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#B0151B26"))
                setStroke(1, Color.parseColor("#283244"))
                cornerRadius = 18f
            }
            addView(TextView(context).apply {
                text = label
                setTextColor(Color.parseColor("#00E5FF"))
                textSize = 10f
                gravity = Gravity.CENTER
            })
        }
    }

    private fun createKeyButton(label: String, keyCode: Int, widthDp: Int = 44): Button {
        return Button(context).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#283244"))
                setStroke(1, Color.parseColor("#7C4DFF"))
                cornerRadius = 12f
            }
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(42)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnTouchListener { _, event ->
                if (isEditMode) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        sendKey(KeyEvent.ACTION_DOWN, keyCode)
                        isPressed = true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        sendKey(KeyEvent.ACTION_UP, keyCode)
                        isPressed = false
                    }
                }
                true
            }
        }
    }

    private fun createActionButton(label: String, widthDp: Int, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            textSize = 10f
            setTextColor(Color.WHITE)
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#283244"))
                setStroke(1, Color.parseColor("#00E5FF"))
                cornerRadius = 10f
            }
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(34)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnClickListener {
                if (!isEditMode) onClick()
            }
        }
    }

    private fun createSpacer(): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(42))
    }

    private fun enableClusterDrag(cluster: View) {
        var dX = 0f
        var dY = 0f
        cluster.setOnTouchListener { v, event ->
            if (!isEditMode) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    v.x = (event.rawX + dX).coerceIn(0f, (width - v.width).toFloat().coerceAtLeast(0f))
                    v.y = (event.rawY + dY).coerceIn(0f, (height - v.height).toFloat().coerceAtLeast(0f))
                }
            }
            true
        }
    }

    private fun sendKey(action: Int, keyCode: Int) {
        val wv = targetWebView ?: return
        wv.requestFocus()
        val now = SystemClock.uptimeMillis()
        wv.dispatchKeyEvent(KeyEvent(now, now, action, keyCode, 0))
    }

    private fun dispatchMouseClick(isRight: Boolean) {
        val wv = targetWebView ?: return
        wv.requestFocus()
        if (!isRight) {
            val downTime = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, cursorX, cursorY, 0)
            val up = MotionEvent.obtain(downTime, downTime + 30, MotionEvent.ACTION_UP, cursorX, cursorY, 0)
            wv.dispatchTouchEvent(down)
            wv.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
        } else {
            val density = resources.displayMetrics.density
            val cssX = cursorX / density
            val cssY = cursorY / density
            val js = """
                (function() {
                    var el = document.elementFromPoint($cssX, $cssY) || document.body;
                    if (!el) return;
                    ['mousedown', 'mouseup', 'contextmenu'].forEach(function(t) {
                        el.dispatchEvent(new MouseEvent(t, {
                            bubbles: true, cancelable: true, button: 2, buttons: 2,
                            clientX: $cssX, clientY: $cssY
                        }));
                    });
                })();
            """.trimIndent()
            wv.evaluateJavascript(js, null)
        }
    }

    private fun dispatchScroll(vScroll: Float) {
        val wv = targetWebView ?: return
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            x = cursorX
            y = cursorY
            setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll * 3f)
        })
        val ev = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        wv.dispatchGenericMotionEvent(ev)
        ev.recycle()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (visibility == View.VISIBLE && showCursor) {
            canvas.drawCircle(cursorX, cursorY, 11f, cursorPaint)
            canvas.drawCircle(cursorX, cursorY, 11f, cursorStrokePaint)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
