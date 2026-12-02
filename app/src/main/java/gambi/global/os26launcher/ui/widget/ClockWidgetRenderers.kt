package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Canvas
import gambi.global.os26launcher.R
import java.time.ZonedDateTime
import java.util.Locale

/* CK (2026-12-02): đồng hồ kim 2 × 2 của G2c (`ClockAnalogRenderer`, mặt tròn 12 vạch) đã thay bằng `ClockFaceIIIRenderer` (ClockStyleRenderers.kt). */

/**
 * Đồng hồ số 4x2: giờ lớn (12/24 giờ theo máy) và một dòng ngày; dòng ngày ẩn khi widget quá thấp. CK (chủ dự án 2026-12-02 14:59): thẻ trắng chữ
 * đen như "Đồng hồ số" của iOS, không theo thẻ kính. 15:20: kiểu này bỏ khỏi bảng chọn (thử vòng vạch quanh thẻ, không đẹp); chỉ còn để widget
 * đã đặt tiếp tục hiện.
 */
internal class ClockDigitalRenderer(private val context: Context) : WidgetRenderer {
    private val timePaint =
        newWidgetTextPaint(context, context.getColor(R.color.clock_light_ink), WidgetFont.MEDIUM, tabular = true, shadow = false) // PW; CK: nền đặc, không bóng
    private val datePaint = newWidgetTextPaint(context, context.getColor(R.color.clock_dim), WidgetFont.SEMIBOLD, shadow = false)
    private var w = 0f
    private var time = ""
    private var date = ""
    private var showDate = false
    private var timeBaseline = 0f
    private var dateBaseline = 0f
    private var description = ""

    override fun prepare(
        width: Int,
        height: Int,
        density: Float,
        now: ZonedDateTime,
        locale: Locale,
        is24h: Boolean
    ) {
        w = width.toFloat()
        val h = height.toFloat()
        time = WidgetFormat.time(now, locale, is24h)
        date = WidgetFormat.dateLong(now, locale)
        showDate = h >= HIDE_DATE_BELOW_DP * density
        timePaint.fitWidth(time, w * 0.88f, if (showDate) h * 0.46f else h * 0.58f)
        timeBaseline = timePaint.baselineAround(if (showDate) h * 0.40f else h * 0.5f)
        if (showDate) {
            datePaint.fitWidth(date, w * 0.88f, h * 0.15f)
            dateBaseline = datePaint.baselineAround(h * 0.77f)
        }
        description = context.getString(R.string.widget_clock_description, time)
    }

    override fun draw(canvas: Canvas) {
        if (w <= 0f) return
        canvas.drawText(time, w / 2f, timeBaseline, timePaint)
        if (showDate) canvas.drawText(date, w / 2f, dateBaseline, datePaint)
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card) // CK

    private companion object {
        /** CHỈNH TAY (dp): thấp hơn mức này thì chỉ còn giờ (split-screen). */
        const val HIDE_DATE_BELOW_DP = 84f
    }
}
