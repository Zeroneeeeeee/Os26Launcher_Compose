package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextUtils
import gambi.global.os26launcher.R
import gambi.global.os26launcher.domain.model.CategoryGroup
import gambi.global.os26launcher.domain.screentime.ScreenTimeSnapshot
import gambi.global.os26launcher.ui.home.compose.library.categoryGroupLabelRes
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.min

/**
 * ST Task 5 — widget Screen Time kiểu iOS (ảnh mẫu chủ dự án 2026-11-30; R11 cũ: nền thẻ kính + chữ trắng — chủ dự án 2026-12-02 15:20 đổi: nền
 * trắng đặc, chữ đen / xám như ảnh mẫu, [cardColor]). Các cỡ:
 * - **2 × 2:** vòng tròn đồng hồ cát + tổng hôm nay; biểu đồ 24 cột theo giờ (xếp chồng 3 màu nhóm + xám "khác"), nhãn trục 00 / 12 giờ; dòng
 *   cuối là nhóm hạng 1 (tên tô màu + thời gian).
 * - **4 × 2 ([medium]):** như nửa trên của bản lớn iOS: vòng tròn + tổng; biểu đồ có 3 đường lưới 0 / 30ph / 60ph (nhãn mép phải), vạch dọc nét
 *   đứt ở 00 / 06 / 12 / 18 giờ (nhãn dưới); chú thích 3 cột (tên nhóm tô màu, thời gian dưới).
 * - **4 × 4 ([large], ST4 2026-12-02, ảnh mẫu `e66d3a3f`):** nửa trên đúng bản 4 × 2; nửa dưới nền sáng hơn ([listBg]), lưới 6 app dùng nhiều nhất
 *   xếp theo CỘT (hạng 1–3 cột trái, 4–6 cột phải như iOS): icon, tên (chữ thường), thời gian (chữ mờ, dòng dưới). Icon do [ScreenTimeWidgetHub]
 *   nạp sẵn; bản xem trước vẽ khung xương (không lộ app thật). Chưa dùng app nào: một dòng mờ giữa nửa dưới.
 * Chưa có quyền: vòng tròn + "Thời gian sử dụng" + lời mời chạm để cấp quyền. Cột cao theo phút trong giờ (trục 0–60 phút như iOS).
 *
 * Dữ liệu: [ScreenTimeWidgetHub] (bản xem trước trong bảng chọn: [sample] = số mẫu cố định, không đọc máy). Mọi số đo theo cạnh ngắn của thẻ.
 * `prepare` dựng chuỗi / toạ độ; `draw` chỉ phát lệnh vẽ, không cấp phát (GL Task 6).
 */
internal class ScreenTimeWidgetRenderer(
    private val context: Context,
    private val medium: Boolean,
    private val sample: Boolean,
    /** ST4: 4 × 4 (luôn kèm [medium]). */
    private val large: Boolean = false
) : WidgetRenderer {
    // Chủ dự án 2026-12-02 15:20: nền đặc trắng như ảnh mẫu (không thẻ kính, chữ đen / xám, không bóng chữ), cùng kiểu nhóm Đồng hồ (CK).
    private val textColor = context.getColor(R.color.clock_light_ink)
    private val dimColor = context.getColor(R.color.clock_dim)
    private val slotColors = intArrayOf(
        context.getColor(R.color.st_rank_1),
        context.getColor(R.color.st_rank_2),
        context.getColor(R.color.st_rank_3),
        context.getColor(R.color.st_other)
    )

    private val titlePaint = newWidgetTextPaint(context, textColor, WidgetFont.SEMIBOLD, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val totalPaint = newWidgetTextPaint(context, textColor, WidgetFont.REGULAR, tabular = true, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val axisPaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, tabular = true, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val axisRightPaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, tabular = true, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val legendNamePaints = Array(ScreenTimeSnapshot.MAX_TOP_GROUPS) { i ->
        newWidgetTextPaint(context, slotColors[i], WidgetFont.SEMIBOLD, shadow = false).apply { textAlign = Paint.Align.LEFT }
    }
    private val legendTimePaint = newWidgetTextPaint(context, textColor, WidgetFont.REGULAR, tabular = true, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val messagePaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, shadow = false).apply { textAlign = Paint.Align.LEFT }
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
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_dark_ink) } // đồng hồ cát trắng trên vòng xám

    private val glyph = Path()

    // ST4 — lưới app của bản 4 × 4 (nửa dưới).
    private val listBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.st_list_bg) }
    private val skeletonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.st_icon_bg) }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val appNamePaint = newWidgetTextPaint(context, textColor, WidgetFont.REGULAR, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val appTimePaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, tabular = true, shadow = false).apply { textAlign = Paint.Align.LEFT }
    private val emptyListPaint = newWidgetTextPaint(context, dimColor, WidgetFont.REGULAR, shadow = false)
    private val listBg = Path()
    private var listShown = false
    private var skeleton = false
    private var rowCount = 0
    private var iconRadius = 0f
    private val rowIcon = arrayOfNulls<Bitmap>(ScreenTimeSnapshot.MAX_TOP_APPS)
    private val rowIconRect = Array(ScreenTimeSnapshot.MAX_TOP_APPS) { RectF() }
    private val rowName = Array(ScreenTimeSnapshot.MAX_TOP_APPS) { "" }
    private val rowTime = Array(ScreenTimeSnapshot.MAX_TOP_APPS) { "" }
    private val rowTextX = FloatArray(ScreenTimeSnapshot.MAX_TOP_APPS)
    private val rowNameBaseline = FloatArray(ScreenTimeSnapshot.MAX_TOP_APPS)
    private val rowTimeBaseline = FloatArray(ScreenTimeSnapshot.MAX_TOP_APPS)
    private val skeletonBars = Array(ScreenTimeSnapshot.MAX_TOP_APPS * 2) { RectF() } // tên, thời gian của từng dòng
    private var emptyText = ""
    private var emptyX = 0f
    private var emptyBaseline = 0f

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
        // ST4: bản 4 × 4 vẽ phần 4 × 2 trong nửa trên ([topH]), lưới app ở nửa dưới.
        val topH = if (large) height / 2 else height
        val side = min(width, topH).toFloat()
        ready = side > 0f
        listShown = false
        emptyText = ""
        rowCount = 0
        if (!ready) return
        if (!sample) ScreenTimeWidgetHub.refreshIfStale()
        val hubState = ScreenTimeWidgetHub.state as? ScreenTimeWidgetHub.State.Ready
        val snapshot: ScreenTimeSnapshot? = if (sample) SAMPLE else hubState?.snapshot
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

        if (large) prepareList(width.toFloat(), height.toFloat(), topH.toFloat(), side, pad, snapshot, hubState?.icons.orEmpty())

        description = when (mode) {
            Mode.READY -> context.getString(R.string.widget_screen_time_description, headText)
            else -> context.getString(R.string.widget_screen_time_name)
        }
    }

    /**
     * ST4 — lưới app ở nửa dưới ([topH] → [h]) của bản 4 × 4: 2 cột × [LIST_ROWS] hàng, xếp theo cột. Bản mẫu ([sample]): khung xương; chưa có dữ
     * liệu (đang đọc): chỉ nền; có dữ liệu mà không app nào: dòng [R.string.st_no_apps].
     */
    private fun prepareList(w: Float, h: Float, topH: Float, side: Float, pad: Float, snapshot: ScreenTimeSnapshot?, icons: Map<gambi.global.os26launcher.domain.model.ComponentKey, Bitmap>) {
        listShown = true
        val corner = min(w, h) * CARD_CORNER
        listBg.reset()
        listBg.addRoundRect(0f, topH, w, h, floatArrayOf(0f, 0f, 0f, 0f, corner, corner, corner, corner), Path.Direction.CW)
        val inTop = topH + pad * LIST_PAD
        val inBottom = h - pad * LIST_PAD
        val pitch = (inBottom - inTop) / LIST_ROWS
        val icon = pitch * LIST_ICON
        iconRadius = icon * ICON_CORNER
        val colW = (w - 2 * pad) / 2f
        val textSize = pitch * LIST_TEXT
        appNamePaint.textSize = textSize
        appTimePaint.textSize = textSize
        skeleton = sample
        val apps = snapshot?.topApps.orEmpty()
        rowCount = if (sample) ScreenTimeSnapshot.MAX_TOP_APPS else min(apps.size, ScreenTimeSnapshot.MAX_TOP_APPS)
        for (i in 0 until rowCount) {
            val col = i / LIST_ROWS
            val row = i % LIST_ROWS
            val x = pad + col * colW
            val cy = inTop + pitch * (row + 0.5f)
            rowIconRect[i].set(x, cy - icon / 2f, x + icon, cy + icon / 2f)
            val textX = x + icon + icon * LIST_TEXT_GAP
            val maxTextW = (colW - (textX - x) - side * 0.02f).coerceAtLeast(0f)
            rowTextX[i] = textX
            rowNameBaseline[i] = cy - textSize * 0.12f
            rowTimeBaseline[i] = cy + textSize * 1.08f
            if (sample) {
                skeletonBars[2 * i].set(textX, cy - textSize * 0.85f, textX + maxTextW * 0.6f, cy - textSize * 0.25f)
                skeletonBars[2 * i + 1].set(textX, cy + textSize * 0.3f, textX + maxTextW * 0.35f, cy + textSize * 0.9f)
                rowIcon[i] = null
            } else {
                val app = apps[i]
                rowName[i] = TextUtils.ellipsize(app.label, appNamePaint, maxTextW, TextUtils.TruncateAt.END).toString()
                rowTime[i] = formatDuration(app.ms)
                rowIcon[i] = icons[app.key]
            }
        }
        for (i in rowCount until ScreenTimeSnapshot.MAX_TOP_APPS) rowIcon[i] = null // không giữ bitmap cũ
        if (!sample && mode == Mode.READY && rowCount == 0) {
            emptyText = context.getString(R.string.st_no_apps)
            emptyListPaint.fitWidth(emptyText, w - 2 * pad, textSize)
            emptyX = w / 2f
            emptyBaseline = emptyListPaint.baselineAround((inTop + inBottom) / 2f)
        }
    }

    /** ST4: nền + lưới app của bản 4 × 4 (vẽ trước phần trên; không cấp phát). */
    private fun drawList(canvas: Canvas) {
        if (!listShown) return
        canvas.drawPath(listBg, listBgPaint)
        for (i in 0 until rowCount) {
            val r = rowIconRect[i]
            val bmp = rowIcon[i]
            if (bmp != null && !bmp.isRecycled) canvas.drawBitmap(bmp, null, r, iconPaint)
            else canvas.drawRoundRect(r, iconRadius, iconRadius, skeletonPaint)
            if (skeleton) {
                val n = skeletonBars[2 * i]
                val t = skeletonBars[2 * i + 1]
                canvas.drawRoundRect(n, n.height() / 2f, n.height() / 2f, skeletonPaint)
                canvas.drawRoundRect(t, t.height() / 2f, t.height() / 2f, skeletonPaint)
            } else {
                canvas.drawText(rowName[i], rowTextX[i], rowNameBaseline[i], appNamePaint)
                canvas.drawText(rowTime[i], rowTextX[i], rowTimeBaseline[i], appTimePaint)
            }
        }
        if (emptyText.isNotEmpty()) canvas.drawText(emptyText, emptyX, emptyBaseline, emptyListPaint)
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        drawList(canvas) // ST4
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

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card) // 15:20: nền trắng như ảnh mẫu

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

        // ST4 — lưới app của bản 4 × 4 (CHỈNH TAY theo ảnh mẫu: icon ≈ 55 % bước hàng, chữ ≈ 23 %).
        const val LIST_ROWS = 3
        const val LIST_PAD = 0.7f // đệm trên / dưới của lưới, × đệm thẻ
        const val LIST_ICON = 0.56f // cạnh icon, × bước hàng
        const val LIST_TEXT = 0.23f // cỡ chữ tên / thời gian, × bước hàng
        const val LIST_TEXT_GAP = 0.35f // khoảng icon → chữ, × cạnh icon
        const val ICON_CORNER = 0.225f // bo ô icon giữ chỗ (như icon iOS)
        const val CARD_CORNER = 0.12f // bo thẻ widget (`IconCellView.WIDGET_CORNER_RATIO`), cho đáy nền lưới app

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
