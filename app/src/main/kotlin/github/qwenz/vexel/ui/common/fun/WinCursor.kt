package github.qwenz.vexel.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import kotlin.math.hypot

/**
 * Виртуальный курсор Windows, как у тачпада: водишь пальцем где угодно - стрелка двигается, короткий тап - клик в месте стрелки,
 * долгое нажатие и движение - перетаскивание с зажатой кнопкой, двумя пальцами - прокрутка. Работает поверх всего приложения:
 * касания превращаются в настоящие MotionEvent и отправляются в содержимое, поэтому управляется всё, включая холст редактора.
 * Системные окна (диалоги) получают касания напрямую, мимо курсора.
 */
object WinCursor {
    private var view: CursorView? = null

    fun attach(activity: Activity) {
        if (view != null) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val target = content.getChildAt(0) ?: return
        val v = CursorView(activity, target)
        v.visibility = View.GONE
        content.addView(v, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        view = v
    }

    fun enable(on: Boolean) {
        view?.visibility = if (on) View.VISIBLE else View.GONE
    }
}

private class CursorView(ctx: Context, private val target: View) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private var cx = -1f
    private var cy = -1f
    private var lastX = 0f
    private var lastY = 0f
    private var startX = 0f
    private var startY = 0f
    private var downAt = 0L
    private var moved = false
    private var dragging = false
    private var scrolling = false
    private var ignore = false
    private var injDown = 0L
    private var scrollStartX = 0f
    private var scrollStartY = 0f
    private var rippleAt = 0L
    private val speed = 1.7f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.FILL }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.4f * d; strokeJoin = Paint.Join.ROUND
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * d }
    private val arrow = Path().apply {
        moveTo(0f, 0f); lineTo(0f, 17f); lineTo(4.3f, 13.3f); lineTo(7.1f, 19.6f)
        lineTo(9.6f, 18.5f); lineTo(6.8f, 12.3f); lineTo(12.2f, 12.3f); close()
    }
    private val longPress = Runnable {
        if (!moved && !scrolling && !ignore) { dragging = true; inject(MotionEvent.ACTION_DOWN, cx, cy, true); invalidate() }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (cx < 0f) { cx = w / 2f; cy = h / 2f }
        cx = cx.coerceIn(0f, w.toFloat()); cy = cy.coerceIn(0f, h.toFloat())
    }

    private fun inject(action: Int, x: Float, y: Float, fresh: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (fresh) injDown = now
        val e = MotionEvent.obtain(injDown, now, action, x, y, 0)
        e.source = InputDevice.SOURCE_TOUCHSCREEN
        target.dispatchTouchEvent(e)
        e.recycle()
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                ignore = false; moved = false; dragging = false; scrolling = false
                lastX = ev.x; lastY = ev.y; startX = ev.x; startY = ev.y; downAt = ev.eventTime
                postDelayed(longPress, 380)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                removeCallbacks(longPress)
                if (dragging) { inject(MotionEvent.ACTION_UP, cx, cy); dragging = false }
                if (!scrolling && !ignore) {
                    scrolling = true
                    scrollStartX = (ev.getX(0) + ev.getX(1)) / 2f; scrollStartY = (ev.getY(0) + ev.getY(1)) / 2f
                    inject(MotionEvent.ACTION_DOWN, cx, cy, true)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (scrolling) {
                    if (ev.pointerCount >= 2) {
                        val mx = (ev.getX(0) + ev.getX(1)) / 2f; val my = (ev.getY(0) + ev.getY(1)) / 2f
                        inject(MotionEvent.ACTION_MOVE, cx + (mx - scrollStartX), cy + (my - scrollStartY))
                    }
                } else if (!ignore) {
                    val dx = (ev.x - lastX) * speed; val dy = (ev.y - lastY) * speed
                    lastX = ev.x; lastY = ev.y
                    if (!moved && hypot(ev.x - startX, ev.y - startY) > 8f * d) { moved = true; removeCallbacks(longPress) }
                    cx = (cx + dx).coerceIn(0f, width.toFloat()); cy = (cy + dy).coerceIn(0f, height.toFloat())
                    if (dragging) inject(MotionEvent.ACTION_MOVE, cx, cy)
                    invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (scrolling) {
                    val mx = (ev.getX(0) + ev.getX(1)) / 2f; val my = (ev.getY(0) + ev.getY(1)) / 2f
                    inject(MotionEvent.ACTION_UP, cx + (mx - scrollStartX), cy + (my - scrollStartY))
                    scrolling = false
                }
                ignore = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPress)
                if (dragging) { inject(MotionEvent.ACTION_UP, cx, cy); dragging = false }
                else if (!ignore && !scrolling && !moved && ev.actionMasked == MotionEvent.ACTION_UP && ev.eventTime - downAt < 380) {
                    inject(MotionEvent.ACTION_DOWN, cx, cy, true); inject(MotionEvent.ACTION_UP, cx, cy)
                    rippleAt = SystemClock.uptimeMillis()
                }
                if (scrolling) { inject(MotionEvent.ACTION_UP, cx, cy); scrolling = false }
                ignore = false
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        if (cx < 0f) return
        val age = SystemClock.uptimeMillis() - rippleAt
        if (age in 0..260) {
            val k = age / 260f
            ring.color = ((1f - k) * 200).toInt() shl 24 or 0x0A84FF
            c.drawCircle(cx, cy, (6f + 22f * k) * d, ring)
            postInvalidateOnAnimation()
        }
        c.save()
        c.translate(cx, cy)
        val s = 1.25f * d
        c.scale(s, s)
        edge.strokeWidth = 1.4f
        if (dragging) fill.color = 0xFFBFE0FF.toInt() else fill.color = 0xFFFFFFFF.toInt()
        c.drawPath(arrow, fill)
        c.drawPath(arrow, edge)
        c.restore()
    }
}
