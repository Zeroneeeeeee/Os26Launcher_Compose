package gambi.global.os26launcher.ui.controlcenter

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import gambi.global.os26launcher.domain.model.controlcenter.EdgeConfig
import gambi.global.os26launcher.domain.model.controlcenter.EdgePosition

/**
 * G3d: dải chạm ở mép màn hình (cửa sổ overlay riêng, D2; vị trí, độ dài, độ dày và màu đổi được như app mẫu, RE mục 5.4).
 * Vẽ vạch viên thuốc mỏng sát mép ngoài dải (vùng nhận chạm vẫn là cả cửa sổ) để người dùng thấy chỗ vuốt; mọi
 * chạm chuyển cho [tracker].
 */
@SuppressLint("ViewConstructor")
class EdgeTriggerView(context: Context, private val tracker: EdgeGestureTracker) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var vertical = false
    private var atRight = false

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // TalkBack mở panel qua Cài đặt của launcher, không qua dải mép
    }

    fun apply(config: EdgeConfig) {
        paint.color = config.color
        vertical = config.position == EdgePosition.LEFT_SIDE || config.position == EdgePosition.RIGHT_SIDE
        atRight = config.position == EdgePosition.RIGHT_SIDE
        tracker.position = config.position
        invalidate()
        requestLayout() // cập nhật vùng loại trừ cử chỉ
    }

    /**
     * Dải ở cạnh trái/phải: với điều hướng cử chỉ (API 29+) vuốt vào từ cạnh là cử chỉ Back của hệ thống, sẽ lấy mất chuỗi chạm.
     * Xin hệ thống loại trừ vùng dải; hệ thống chỉ nhận tối đa 200 dp mỗi cạnh nên kẹp quanh giữa dải. Phần dải ngoài vùng
     * loại trừ vẫn mở được bằng vuốt xuống.
     */
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        systemGestureExclusionRects = if (vertical) {
            val max = (MAX_EXCLUSION_DP * resources.displayMetrics.density).toInt()
            val h = minOf(height, max)
            val top0 = (height - h) / 2
            listOf(Rect(0, top0, width, top0 + h))
        } else emptyList()
    }

    /**
     * Vạch nhìn thấy mỏng hơn vùng chạm (chủ dự án 2026-11-30: dải cũ trông quá dày): chỉ [VISIBLE_THICKNESS_FRACTION] độ dày dải,
     * không dưới [MIN_VISIBLE_DP], sát mép ngoài dải. Vùng nhận chạm vẫn là cả cửa sổ nên vuốt dễ như trước.
     */
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val full = if (vertical) w else h
        val thin = maxOf(full * VISIBLE_THICKNESS_FRACTION, MIN_VISIBLE_DP * resources.displayMetrics.density).coerceAtMost(full)
        // Chủ dự án 2026-11-30: vạch sát mép ngoài của hitbox (dải trên: mép trên; dải cạnh: mép màn hình), không căn giữa.
        when {
            !vertical -> rect.set(0f, 0f, w, thin)
            atRight -> rect.set(w - thin, 0f, w, h)
            else -> rect.set(0f, 0f, thin, h)
        }
        val r = thin / 2f
        canvas.drawRoundRect(rect, r, r, paint)
    }

    @SuppressLint("ClickableViewAccessibility") // dải mép chỉ nhận cử chỉ kéo, không có hành động bấm
    override fun onTouchEvent(event: MotionEvent): Boolean = tracker.onTouchEvent(event)

    private companion object {
        const val MAX_EXCLUSION_DP = 200
        const val VISIBLE_THICKNESS_FRACTION = 0.3f
        const val MIN_VISIBLE_DP = 4f
    }
}
