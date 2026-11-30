package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.text.Layout
import android.text.StaticLayout
import gambi.global.os26launcher.R
import gambi.global.os26launcher.domain.model.CategoryGroup
import gambi.global.os26launcher.domain.screentime.ScreenTimeSnapshot
import gambi.global.os26launcher.ui.home.compose.library.categoryGroupLabelRes
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.min

/**
 * ST Task 5 — widget Screen Time kiểu iOS (ảnh mẫu chủ dự án 2026-11-30; R11: nền thẻ kính + chữ trắng như mọi widget tự vẽ). Hai cỡ:
 * - **2 × 2:** vòng tròn đồng hồ cát + tổng hôm nay; biểu đồ 24 cột theo giờ (xếp chồng 3 màu nhóm + xám "khác"), nhãn trục 00 / 12 giờ; dòng
 *   cuối là nhóm hạng 1 (tên tô màu + thời gian).
 * - **4 × 2 ([medium]):** như nửa trên của bản lớn iOS: vòng tròn + tổng; biểu đồ có 3 đường lưới 0 / 30ph / 60ph (nhãn mép phải), vạch dọc nét
 *   đứt ở 00 / 06 / 12 / 18 giờ (nhãn dưới); chú thích 3 cột (tên nhóm tô màu, thời gian dưới).
 * Chưa có quyền: vòng tròn + "Thời gian sử dụng" + lời mời chạm để cấp quyền. Cột cao theo phút trong giờ (trục 0–60 phút như iOS).
 *
 * Dữ liệu: [ScreenTimeWidgetHub] (bản xem trước trong bảng chọn: [sample] = số mẫu cố định, không đọc máy). Mọi số đo theo cạnh ngắn của thẻ.
 * `prepare` dựng chuỗi / toạ độ; `draw` chỉ phát lệnh vẽ, không cấp phát (GL Task 6).
 */
internal class ScreenTimeWidgetRenderer(
    private val context: Context,
    private val medium: Boolean,
    private val sample: Boolean
) : WidgetRenderer {
    private val textColor = context.getColor(R.color.widget_text)
    private val dimColor = context.getColor(R.color.widget_text_dim)
    private val slotColors = intArrayOf(
        context.getColor(R.color.st_rank_1),
        context.getColor(R.color.st_rank_2),
        context.getColor(R.color.st_rank_3),
        context.getColor(R.color.st_other)
    )

    private val titlePaint = newWidgetTextPaint(context, textColor, WidgetFont.SEMIBOLD).apply { textAlign = Paint.Align.LEFT }
    private val totalPaint = newWidgetTextPaint(context, textColor, WidgetFont.REGULAR, tabular = true).apply { textAlign = Paint.Align.LEFT }
    private val axisPaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, tabular = true).apply { textAlign = Paint.Align.LEFT }
    private val axisRightPaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, tabular = true).apply { textAlign = Paint.Align.LEFT }
    private val legendNamePaints = Array(ScreenTimeSnapshot.MAX_TOP_GROUPS) { i ->
        newWidgetTextPaint(context, slotColors[i], WidgetFont.SEMIBOLD).apply { textAlign = Paint.Align.LEFT }
    }
    private val legendTimePaint = newWidgetTextPaint(context, textColor, WidgetFont.REGULAR, tabular = true).apply { textAlign = Paint.Align.LEFT }
    private val messagePaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR).apply { textAlign = Paint.Align.LEFT }
    private val barPaints = Array(ScreenTimeSnapshot.HOURLY_SLOTS) { i -> Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slotColors[i] } }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.getColor(R.color.st_grid)
    }
    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.getColor(R.color.st_grid)
    }
    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.st_icon_bg) }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColor }

    private val glyph = Path()
    private var ready = false
    private var mode = Mode.LOADING

    // Đầu thẻ
    private var circleCx = 0f
    private var circleCy = 0f
    private var circleR = 0f
    private var headText = ""
    private var headX = 0f
    private var headBaseline = 0f
    private var headIsTitle = false

    // Biểu đồ: [bars] = 24 × 4 × (left, top, right, bottom)
    private val bars = FloatArray(HOURS * ScreenTimeSnapshot.HOURLY_SLOTS * 4)
    private var chartLeft = 0f
    private var chartRight = 0f
    private var chartTop = 0f
    private var chartBottom = 0f
    private val gridY = FloatArray(3)
    private var gridCount = 0
    private val yLabels = arrayOf("", "", "")
    private val yLabelBaselines = FloatArray(3)
    private var yLabelX = 0f
    private val dashX = FloatArray(4)
    private var dashCount = 0
    private var dashBottom = 0f
    private val axisLabels = arrayOf("", "", "", "")
    private val axisX = FloatArray(4)
    private var axisCount = 0
    private var axisBaseline = 0f

    // Chú thích
    private val legendNames = arrayOf("", "", "")
    private val legendTimes = arrayOf("", "", "")
    private val legendX = FloatArray(3)
    private val legendTimeX = FloatArray(3)
    private var legendCount = 0
    private var legendNameBaseline = 0f
    private var legendTimeBaseline = 0f

    // Chưa có quyền
    private var message: StaticLayout? = null
    private var messageX = 0f
    private var messageY = 0f

    private var description = ""

    private enum class Mode { LOADING, NO_ACCESS, READY }

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val side = min(width, height).toFloat()
        ready = side > 0f
        if (!ready) return
        if (!sample) ScreenTimeWidgetHub.refreshIfStale()
        val snapshot: ScreenTimeSnapshot? = if (sample) SAMPLE else (ScreenTimeWidgetHub.state as? ScreenTimeWidgetHub.State.Ready)?.snapshot
        mode = when {
            snapshot != null -> Mode.READY
            ScreenTimeWidgetHub.state == ScreenTimeWidgetHub.State.NoAccess -> Mode.NO_ACCESS
            else -> Mode.LOADING
        }
        val w = width.toFloat()
        val pad = side * if (medium) PAD_MEDIUM else PAD_SMALL

        // Đầu thẻ: vòng tròn đồng hồ cát + tổng (hoặc tiêu đề khi chưa có quyền).
        val circleD = side * if (medium) CIRCLE_MEDIUM else CIRCLE_SMALL
        circleR = circleD / 2f
        circleCx = pad + circleR
        circleCy = pad + circleR
        buildHourglass(circleCx, circleCy, circleR)
        headX = pad + circleD + side * HEAD_GAP
        headIsTitle = mode == Mode.NO_ACCESS
        headText = when (mode) {
            Mode.READY -> formatDuration(snapshot!!.totalMs)
            Mode.NO_ACCESS -> context.getString(R.string.widget_screen_time_name)
            Mode.LOADING -> "–"
        }
        val headPaint = if (headIsTitle) titlePaint else totalPaint
        headPaint.fitWidth(headText, w - headX - pad, side * if (headIsTitle) TITLE_RATIO else if (medium) TOTAL_MEDIUM else TOTAL_SMALL)
        headBaseline = headPaint.baselineAround(circleCy)

        message = null
        gridCount = 0
        dashCount = 0
        axisCount = 0
        legendCount = 0
        if (mode == Mode.NO_ACCESS) {
            messagePaint.textSize = side * MESSAGE_RATIO
            val text = context.getString(R.string.st_no_access)
            message = StaticLayout.Builder.obtain(text, 0, text.length, messagePaint, (w - 2 * pad).toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(4)
                .build()
            messageX = pad
            messageY = pad + circleD + side * 0.08f
            description = context.getString(R.string.widget_screen_time_name)
            return
        }

        // Chú thích (từ đáy lên).
        val legendSize = side * LEGEND_RATIO
        legendNamePaints.forEach { it.textSize = legendSize }
        legendTimePaint.textSize = legendSize
        val groups = snapshot?.topGroups.orEmpty()
        val contentRight = w - pad
        if (medium) {
            legendTimeBaseline = side - pad
            legendNameBaseline = legendTimeBaseline - legendSize * 1.25f
            legendCount = groups.size
            val col = (contentRight - pad) / ScreenTimeSnapshot.MAX_TOP_GROUPS
            for (i in 0 until legendCount) {
                legendNames[i] = context.getString(categoryGroupLabelRes(groups[i].first))
                legendTimes[i] = formatDuration(groups[i].second)
                legendX[i] = pad + i * col
                legendTimeX[i] = legendX[i]
                legendNamePaints[i].fitWidth(legendNames[i], col - side * 0.03f, legendSize)
            }
        } else {
            legendNameBaseline = side - pad
            legendTimeBaseline = legendNameBaseline
            legendCount = min(1, groups.size)
            if (legendCount == 1) {
                legendNames[0] = context.getString(categoryGroupLabelRes(groups[0].first))
                legendTimes[0] = formatDuration(groups[0].second)
                legendX[0] = pad
                val nameW = legendNamePaints[0].measureText(legendNames[0])
                legendTimeX[0] = pad + nameW + legendSize * 0.4f
            }
        }

        // Trục giờ dưới biểu đồ.
        val axisSize = side * AXIS_RATIO
        axisPaint.textSize = axisSize
        axisRightPaint.textSize = axisSize
        val legendTop = (if (legendCount > 0) legendNameBaseline - legendSize else side - pad) - side * if (medium) 0.05f else 0.04f
        axisBaseline = legendTop
        chartTop = pad + circleD + side * CHART_GAP
        chartLeft = pad
        val y60 = formatDuration(HOUR_MS)
        if (medium) {
            yLabels[0] = y60
            yLabels[1] = formatDuration(HOUR_MS / 2)
            yLabels[2] = "0"
            val labelW = axisRightPaint.measureText(y60)
            chartRight = contentRight - labelW - side * 0.04f
            yLabelX = chartRight + side * 0.03f
        } else {
            chartRight = contentRight
        }
        chartBottom = axisBaseline - axisSize - side * 0.03f
        if (chartBottom < chartTop + side * 0.1f) chartBottom = chartTop + side * 0.1f
        val chartH = chartBottom - chartTop
        val slotW = (chartRight - chartLeft) / HOURS

        if (medium) {
            gridCount = 3
            for (i in 0 until 3) {
                gridY[i] = chartTop + chartH * i / 2f // 60ph, 30ph, 0
                yLabelBaselines[i] = axisRightPaint.baselineAround(gridY[i])
            }
            gridPaint.strokeWidth = density * 0.75f
            dashPaint.strokeWidth = density * 0.75f
            dashPaint.pathEffect = DashPathEffect(floatArrayOf(density * 2f, density * 2f), 0f)
            dashCount = 4
            dashBottom = axisBaseline
            axisCount = 4
            for (i in 0 until 4) {
                dashX[i] = chartLeft + slotW * 6 * i
                axisX[i] = dashX[i] + side * 0.02f
                axisLabels[i] = context.getString(R.string.st_axis_hour, 6 * i)
            }
        } else {
            gridCount = 1
            gridY[0] = chartBottom
            gridPaint.strokeWidth = density * 0.75f
            axisCount = 2
            for (i in 0 until 2) {
                axisX[i] = chartLeft + slotW * 12 * i
                axisLabels[i] = context.getString(R.string.st_axis_hour, 12 * i)
            }
        }

        // Cột (xếp chồng từ đáy: hạng 1, 2, 3, khác).
        val barW = slotW * BAR_FILL
        for (h in 0 until HOURS) {
            val values = snapshot?.hourly?.getOrNull(h)
            var bottom = chartBottom
            val left = chartLeft + h * slotW + (slotW - barW) / 2f
            for (s in 0 until ScreenTimeSnapshot.HOURLY_SLOTS) {
                val ms = values?.getOrNull(s) ?: 0L
                val hgt = (chartH * ms / HOUR_MS).coerceIn(0f, bottom - chartTop)
                val k = (h * ScreenTimeSnapshot.HOURLY_SLOTS + s) * 4
                bars[k] = left
                bars[k + 1] = bottom - hgt
                bars[k + 2] = left + barW
                bars[k + 3] = bottom
                bottom -= hgt
            }
        }

        description = when (mode) {
            Mode.READY -> context.getString(R.string.widget_screen_time_description, headText)
            else -> context.getString(R.string.widget_screen_time_name)
        }
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        canvas.drawCircle(circleCx, circleCy, circleR, circlePaint)
        canvas.drawPath(glyph, glyphPaint)
        canvas.drawText(headText, headX, headBaseline, if (headIsTitle) titlePaint else totalPaint)
        message?.let { layout ->
            canvas.save()
            canvas.translate(messageX, messageY)
            layout.draw(canvas)
            canvas.restore()
            return
        }
        for (i in 0 until gridCount) canvas.drawLine(chartLeft, gridY[i], chartRight, gridY[i], gridPaint)
        if (medium) for (i in 0 until gridCount) canvas.drawText(yLabels[i], yLabelX, yLabelBaselines[i], axisRightPaint)
        for (i in 0 until dashCount) canvas.drawLine(dashX[i], chartTop, dashX[i], dashBottom, dashPaint)
        for (i in 0 until axisCount) canvas.drawText(axisLabels[i], axisX[i], axisBaseline, axisPaint)
        var k = 0
        for (h in 0 until HOURS) {
            for (s in 0 until ScreenTimeSnapshot.HOURLY_SLOTS) {
                if (bars[k + 3] > bars[k + 1]) canvas.drawRect(bars[k], bars[k + 1], bars[k + 2], bars[k + 3], barPaints[s])
                k += 4
            }
        }
        for (i in 0 until legendCount) {
            canvas.drawText(legendNames[i], legendX[i], legendNameBaseline, legendNamePaints[i])
            canvas.drawText(legendTimes[i], legendTimeX[i], legendTimeBaseline, legendTimePaint)
        }
    }

    override fun contentDescription(): String = description

    /** "1g 2ph" / "53ph" / "24gi" (vi), "1h 2m" / "53m" / "24s" (en). */
    private fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        return when {
            h > 0 -> context.getString(R.string.st_dur_hm, h.toInt(), m.toInt())
            m > 0 -> context.getString(R.string.st_dur_m, m.toInt())
            else -> context.getString(R.string.st_dur_s, totalSec.toInt())
        }
    }

    /** Đồng hồ cát giữa vòng tròn: hai tam giác chạm đỉnh + thanh trên / dưới. */
    private fun buildHourglass(cx: Float, cy: Float, r: Float) {
        val hw = r * 0.42f
        val hh = r * 0.55f
        val bar = r * 0.1f
        glyph.reset()
        glyph.addRect(cx - hw - bar * 0.6f, cy - hh - bar, cx + hw + bar * 0.6f, cy - hh, Path.Direction.CW)
        glyph.addRect(cx - hw - bar * 0.6f, cy + hh, cx + hw + bar * 0.6f, cy + hh + bar, Path.Direction.CW)
        glyph.moveTo(cx - hw, cy - hh)
        glyph.lineTo(cx + hw, cy - hh)
        glyph.lineTo(cx + hw * 0.12f, cy)
        glyph.lineTo(cx + hw, cy + hh)
        glyph.lineTo(cx - hw, cy + hh)
        glyph.lineTo(cx - hw * 0.12f, cy)
        glyph.close()
    }

    private companion object {
        const val HOURS = 24
        const val HOUR_MS = 3_600_000L

        // CHỈNH TAY (ST, chỉnh mắt trên máy): tỉ lệ theo cạnh ngắn của thẻ.
        const val PAD_SMALL = 0.09f
        const val PAD_MEDIUM = 0.08f
        const val CIRCLE_SMALL = 0.19f
        const val CIRCLE_MEDIUM = 0.18f
        const val HEAD_GAP = 0.05f
        const val TOTAL_SMALL = 0.16f
        const val TOTAL_MEDIUM = 0.15f
        const val TITLE_RATIO = 0.1f
        const val MESSAGE_RATIO = 0.075f
        const val CHART_GAP = 0.07f
        const val AXIS_RATIO = 0.062f
        const val LEGEND_RATIO = 0.075f
        const val BAR_FILL = 0.55f

        private const val M = 60_000L

        /** Bảng chọn: số mẫu cố định theo ảnh mẫu (1g 2ph; Mạng xã hội 53ph, Tiện ích 2ph, Năng suất 1ph). */
        val SAMPLE = ScreenTimeSnapshot(
            totalMs = 62 * M,
            topGroups = listOf(CategoryGroup.SOCIAL to 53 * M, CategoryGroup.UTILITIES to 2 * M, CategoryGroup.PRODUCTIVITY to 1 * M),
            hourly = List(HOURS) { h ->
                when (h) {
                    1 -> longArrayOf(8 * M, 0, 0, 0)
                    2 -> longArrayOf(12 * M, 1 * M, 0, 0)
                    4 -> longArrayOf(16 * M, 0, 1 * M, 1 * M)
                    7 -> longArrayOf(1 * M, 1 * M, 0, 0)
                    8 -> longArrayOf(9 * M, 0, 0, 0)
                    9 -> longArrayOf(7 * M, 0, 0, 0)
                    else -> LongArray(ScreenTimeSnapshot.HOURLY_SLOTS)
                }
            },
            topApps = emptyList(),
            updatedAtMillis = 0L
        )
    }
}
