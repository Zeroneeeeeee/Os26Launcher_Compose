package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextUtils
import gambi.global.os26launcher.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min

/*
 * CM (chủ dự án 2026-12-02) — nhóm Lịch theo ảnh mẫu iOS 26 (docs/sample_widgets, không commit), như nhóm Đồng hồ (CK): nền TRẮNG đặc
 * ([WidgetRenderer.cardColor]), chữ không bóng, thứ / tháng đỏ iOS. Âm lịch ([LunarDate]) chỉ với ngôn ngữ Việt / Trung / Hàn. Mọi số đo theo cạnh
 * ngắn / chiều cao thẻ; `prepare` dựng hết, `draw` không cấp phát (GL Task 6). CHỈNH TAY tỉ lệ theo mắt trên máy.
 */

private fun leftPaint(context: Context, color: Int, font: WidgetFont, tabular: Boolean = false) =
    newWidgetTextPaint(context, color, font, tabular, shadow = false).apply { textAlign = Paint.Align.LEFT }

/**
 * CM — lưới tháng (Tháng 2 × 2, nửa phải của Tiếp theo 4 × 2): đầu dòng "THÁNG 12" đỏ + vạch + âm lịch xám; hàng tên thứ; các tuần. Đầu tuần theo
 * locale (`WeekFields`, tiếng Việt: thứ Hai); cột T7 / CN xám; hôm nay số trắng đậm trên chấm đỏ.
 */
private class MonthGrid(private val context: Context) {
    private val ink = context.getColor(R.color.clock_light_ink)
    private val dim = context.getColor(R.color.clock_dim)
    private val red = context.getColor(R.color.cal_red)
    private val monthPaint = leftPaint(context, red, WidgetFont.SEMIBOLD)
    private val lunarPaint = leftPaint(context, dim, WidgetFont.SEMIBOLD, tabular = true)
    private val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.cal_separator) }
    private val headerPaint = newWidgetTextPaint(context, ink, WidgetFont.SEMIBOLD, shadow = false)
    private val headerDimPaint = newWidgetTextPaint(context, dim, WidgetFont.SEMIBOLD, shadow = false)
    private val dayPaint = newWidgetTextPaint(context, ink, WidgetFont.SEMIBOLD, tabular = true, shadow = false)
    private val dayDimPaint = newWidgetTextPaint(context, dim, WidgetFont.SEMIBOLD, tabular = true, shadow = false)
    private val todayPaint = newWidgetTextPaint(context, context.getColor(R.color.clock_light_card), WidgetFont.SEMIBOLD, tabular = true, shadow = false)
    private val todayFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = red }

    private var month = ""
    private var lunar: String? = null
    private var monthX = 0f
    private var titleBaseline = 0f
    private var sepX = 0f
    private var sepTop = 0f
    private var sepBottom = 0f
    private var lunarX = 0f
    private var labels = emptyArray<String>()
    private var weekend = BooleanArray(0)
    private var xs = FloatArray(0)
    private var baselines = FloatArray(0)
    private var todayIndex = -1
    private var todayCy = 0f
    private var todayR = 0f

    /** Vẽ trong khung ([x0], [y0]) – ([x1], [y1]); [titleSize]: cỡ chữ dòng tháng. */
    fun prepare(x0: Float, y0: Float, x1: Float, y1: Float, titleSize: Float, now: ZonedDateTime, locale: Locale) {
        month = WidgetFormat.monthFull(now, locale).uppercase(locale)
        lunar = LunarDate.label(now.toLocalDate(), locale)
        monthPaint.textSize = titleSize
        lunarPaint.textSize = titleSize
        monthX = x0
        titleBaseline = monthPaint.baselineAround(y0 + titleSize * 0.6f)
        val gap = titleSize * 0.35f
        sepX = x0 + monthPaint.measureText(month) + gap
        sepTop = y0 + titleSize * 0.1f
        sepBottom = y0 + titleSize * 1.1f
        sepPaint.strokeWidth = maxOf(1f, titleSize * 0.06f)
        lunarX = sepX + gap

        val gy0 = y0 + titleSize * 1.55f
        val first = WeekFields.of(locale).firstDayOfWeek
        val ym = YearMonth.from(now)
        val offset = ((ym.atDay(1).dayOfWeek.value - first.value) + 7) % 7
        val days = ym.lengthOfMonth()
        val weeks = (offset + days + 6) / 7
        val cellW = (x1 - x0) / 7f
        val cellH = (y1 - gy0) / (weeks + 1)
        val size = min(cellH * 0.7f, cellW * 0.5f)
        for (p in arrayOf(headerPaint, headerDimPaint, dayPaint, dayDimPaint, todayPaint)) p.textSize = size
        val shift = dayPaint.baselineAround(0f)
        labels = Array(7 + days) { i ->
            if (i < 7) WidgetFormat.weekdayNarrow(DayOfWeek.of(((first.value - 1 + i) % 7) + 1), locale) else (i - 6).toString()
        }
        weekend = BooleanArray(labels.size)
        xs = FloatArray(labels.size)
        baselines = FloatArray(labels.size)
        for (i in labels.indices) {
            val col: Int
            val row: Int
            if (i < 7) {
                col = i
                row = 0
            } else {
                val pos = offset + (i - 7)
                col = pos % 7
                row = 1 + pos / 7
            }
            val dow = DayOfWeek.of(((first.value - 1 + col) % 7) + 1)
            weekend[i] = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
            xs[i] = x0 + (col + 0.5f) * cellW
            baselines[i] = gy0 + (row + 0.5f) * cellH + shift
        }
        todayIndex = 7 + now.dayOfMonth - 1
        todayCy = baselines[todayIndex] - shift
        todayR = min(cellW, cellH) * 0.5f
    }

    fun draw(canvas: Canvas) {
        canvas.drawText(month, monthX, titleBaseline, monthPaint)
        lunar?.let {
            canvas.drawLine(sepX, sepTop, sepX, sepBottom, sepPaint)
            canvas.drawText(it, lunarX, titleBaseline, lunarPaint)
        }
        if (todayIndex in labels.indices) canvas.drawCircle(xs[todayIndex], todayCy, todayR, todayFill)
        for (i in labels.indices) {
            val p = when {
                i < 7 -> if (weekend[i]) headerDimPaint else headerPaint
                i == todayIndex -> todayPaint
                weekend[i] -> dayDimPaint
                else -> dayPaint
            }
            canvas.drawText(labels[i], xs[i], baselines[i], p)
        }
    }
}

/** CM — Lịch "Ngày" 2 × 2: dòng trên "Thứ Tư" (đỏ) + "Tháng 12" (xám) căn giữa, số ngày đen rất to, âm lịch xám dưới (nếu ngôn ngữ dùng âm lịch). */
internal class CalendarSmallRenderer(private val context: Context) : WidgetRenderer {
    private val weekdayPaint = leftPaint(context, context.getColor(R.color.cal_red), WidgetFont.SEMIBOLD)
    private val monthPaint = leftPaint(context, context.getColor(R.color.clock_dim), WidgetFont.SEMIBOLD)
    private val numberPaint = newWidgetTextPaint(context, context.getColor(R.color.clock_light_ink), WidgetFont.MEDIUM, shadow = false)
    private val lunarPaint = newWidgetTextPaint(context, context.getColor(R.color.cal_lunar), WidgetFont.SEMIBOLD, tabular = true, shadow = false)
    private var cx = 0f
    private var weekday = ""
    private var month = ""
    private var number = ""
    private var lunar: String? = null
    private var weekdayX = 0f
    private var monthX = 0f
    private var topBaseline = 0f
    private var numberBaseline = 0f
    private var lunarBaseline = 0f
    private var description = ""

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val w = width.toFloat()
        val h = height.toFloat()
        val m = min(w, h)
        cx = w / 2f
        weekday = WidgetFormat.weekdayFull(now, locale)
        month = WidgetFormat.monthFull(now, locale)
        number = now.dayOfMonth.toString()
        lunar = LunarDate.label(now.toLocalDate(), locale)
        val top = m * 0.13f
        weekdayPaint.textSize = top
        monthPaint.textSize = top
        val space = top * 0.3f
        var total = weekdayPaint.measureText(weekday) + space + monthPaint.measureText(month)
        if (total > w * 0.88f) {
            val k = w * 0.88f / total
            weekdayPaint.textSize = top * k
            monthPaint.textSize = top * k
            total *= k
        }
        weekdayX = cx - total / 2f
        monthX = weekdayX + weekdayPaint.measureText(weekday) + space * (weekdayPaint.textSize / top)
        topBaseline = weekdayPaint.baselineAround(h * 0.17f)
        numberPaint.textSize = m * (if (lunar != null) 0.56f else 0.62f)
        numberBaseline = numberPaint.baselineAround(h * (if (lunar != null) 0.52f else 0.56f))
        lunar?.let {
            lunarPaint.fitWidth(it, w * 0.8f, m * 0.13f)
            lunarBaseline = lunarPaint.baselineAround(h * 0.85f)
        }
        description = context.getString(R.string.widget_calendar_description, WidgetFormat.dateLong(now, locale))
    }

    override fun draw(canvas: Canvas) {
        if (cx <= 0f) return
        canvas.drawText(weekday, weekdayX, topBaseline, weekdayPaint)
        canvas.drawText(month, monthX, topBaseline, monthPaint)
        canvas.drawText(number, cx, numberBaseline, numberPaint)
        lunar?.let { canvas.drawText(it, cx, lunarBaseline, lunarPaint) }
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card)
}

/** CM — Lịch "Tháng" 2 × 2: lưới tháng ([MonthGrid]) kín thẻ. */
internal class CalendarMonthRenderer(private val context: Context) : WidgetRenderer {
    private val grid = MonthGrid(context)
    private var ready = false
    private var description = ""

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val m = min(width, height).toFloat()
        ready = m > 0f
        if (!ready) return
        val pad = m * 0.1f
        grid.prepare(pad, pad * 0.9f, width - pad, height - pad * 0.7f, m * 0.085f, now, locale)
        description = context.getString(R.string.widget_calendar_description, WidgetFormat.dateLong(now, locale))
    }

    override fun draw(canvas: Canvas) {
        if (ready) grid.draw(canvas)
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card)
}

/**
 * CM — Lịch "Tiếp theo" 4 × 2. Nửa trái: "THỨ TƯ" đỏ + vạch + âm lịch xám, số ngày to, rồi tối đa [SHOWN] sự kiện còn lại của hôm nay (vạch màu theo
 * lịch, tên đậm, giờ xám; thừa thì "+N sự kiện khác"), hoặc "0 sự kiện hôm nay"; chưa có quyền lịch: "Chạm để xem sự kiện". Nửa phải: [MonthGrid].
 * Sự kiện từ [CalendarEventsHub]; bản xem trước ([sample]) dùng một sự kiện mẫu, không đọc lịch.
 */
internal class CalendarMediumRenderer(private val context: Context, private val sample: Boolean = false) : WidgetRenderer {
    private val ink = context.getColor(R.color.clock_light_ink)
    private val dim = context.getColor(R.color.clock_dim)
    private val weekdayPaint = leftPaint(context, context.getColor(R.color.cal_red), WidgetFont.SEMIBOLD)
    private val lunarPaint = leftPaint(context, dim, WidgetFont.SEMIBOLD, tabular = true)
    private val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.cal_separator) }
    private val numberPaint = leftPaint(context, ink, WidgetFont.REGULAR)
    private val titlePaint = leftPaint(context, ink, WidgetFont.SEMIBOLD)
    private val timePaint = leftPaint(context, dim, WidgetFont.REGULAR, tabular = true)
    private val notePaint = leftPaint(context, dim, WidgetFont.REGULAR)
    private val barPaints = Array(SHOWN) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val grid = MonthGrid(context)

    private var x0 = 0f
    private var weekday = ""
    private var lunar: String? = null
    private var topBaseline = 0f
    private var sepX = 0f
    private var sepTop = 0f
    private var sepBottom = 0f
    private var lunarX = 0f
    private var number = ""
    private var numberBaseline = 0f
    private var shown = 0
    private val titles = Array(SHOWN) { "" }
    private val times = Array(SHOWN) { "" }
    private val bars = Array(SHOWN) { RectF() }
    private val titleBaselines = FloatArray(SHOWN)
    private val timeBaselines = FloatArray(SHOWN)
    private var textX = 0f
    private var note = ""
    private var noteBaseline = 0f
    private var barRadius = 0f
    private var itemId = 0L
    private var ready = false
    private var description = ""

    override fun bindItem(itemId: Long) {
        this.itemId = itemId
        CalendarEventsHub.noteEventsWidget(itemId)
    }

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val w = width.toFloat()
        val h = height.toFloat()
        ready = w > 0f && h > 0f
        if (!ready) return
        if (!sample) CalendarEventsHub.refreshIfStale()
        val pad = h * 0.1f
        x0 = pad
        val leftW = w * 0.46f - pad
        val top = h * 0.085f
        weekdayPaint.textSize = top
        lunarPaint.textSize = top
        weekday = WidgetFormat.weekdayFull(now, locale).uppercase(locale)
        lunar = LunarDate.label(now.toLocalDate(), locale)
        weekdayPaint.fitWidth(weekday, leftW * (if (lunar != null) 0.62f else 1f), top)
        weekdayPaint.textAlign = Paint.Align.LEFT
        topBaseline = weekdayPaint.baselineAround(pad * 0.9f + top * 0.6f)
        val gap = top * 0.35f
        sepX = x0 + weekdayPaint.measureText(weekday) + gap
        sepTop = pad * 0.9f + top * 0.1f
        sepBottom = pad * 0.9f + top * 1.1f
        sepPaint.strokeWidth = maxOf(1f, top * 0.06f)
        lunarX = sepX + gap
        number = now.dayOfMonth.toString()
        numberPaint.textSize = h * 0.26f
        numberBaseline = numberPaint.baselineAround(pad * 0.9f + top * 1.4f + h * 0.13f)

        // Sự kiện
        val evTop = h * 0.5f
        val lineH = h * 0.095f
        titlePaint.textSize = lineH * 0.95f
        timePaint.textSize = lineH * 0.85f
        notePaint.textSize = lineH * 0.9f
        val barW = maxOf(2f, h * 0.018f)
        barRadius = barW / 2f
        textX = x0 + barW + h * 0.04f
        val textW = (x0 + leftW - textX).coerceAtLeast(0f)
        val state = if (sample) null else CalendarEventsHub.state
        val events: List<CalendarEventsHub.Event>
        val total: Int
        when {
            sample -> {
                val start = now.toLocalDate().atTime(10, 0).atZone(now.zone).toInstant().toEpochMilli()
                events = listOf(CalendarEventsHub.Event(context.getString(R.string.cal_sample_event), start, start + 3_600_000L, false, SAMPLE_COLOR))
                total = 1
            }
            state is CalendarEventsHub.State.Ready -> {
                events = state.events
                total = state.total
            }
            else -> {
                events = emptyList()
                total = 0
            }
        }
        val rows = if (total > SHOWN) SHOWN - 1 else SHOWN // chỗ cho dòng "+N"
        shown = min(events.size, rows)
        val zone = ZoneId.systemDefault()
        for (i in 0 until shown) {
            val e = events[i]
            val y = evTop + i * lineH * 2.25f
            bars[i].set(x0, y, x0 + barW, y + lineH * 1.95f)
            barPaints[i].color = e.color or 0xFF000000.toInt()
            titles[i] = TextUtils.ellipsize(e.title.ifEmpty { "–" }, titlePaint, textW, TextUtils.TruncateAt.END).toString()
            times[i] = if (e.allDay) context.getString(R.string.cal_all_day)
            else WidgetFormat.time(Instant.ofEpochMilli(e.begin).atZone(zone), locale, is24h) + "–" +
                WidgetFormat.time(Instant.ofEpochMilli(e.end).atZone(zone), locale, is24h)
            titleBaselines[i] = titlePaint.baselineAround(y + lineH * 0.5f)
            timeBaselines[i] = timePaint.baselineAround(y + lineH * 1.45f)
        }
        note = when {
            sample -> ""
            state == CalendarEventsHub.State.NoAccess -> context.getString(R.string.cal_tap_for_events)
            state is CalendarEventsHub.State.Ready && total == 0 -> context.getString(R.string.cal_no_events_today)
            total > shown -> context.getString(R.string.cal_more_events, total - shown)
            else -> ""
        }
        if (note.isNotEmpty()) {
            note = TextUtils.ellipsize(note, notePaint, leftW, TextUtils.TruncateAt.END).toString()
            noteBaseline = notePaint.baselineAround(evTop + shown * lineH * 2.25f + lineH * 0.5f)
        }

        grid.prepare(w * 0.52f, pad * 0.9f, w - pad, h - pad * 0.7f, top, now, locale)
        description = context.getString(R.string.widget_calendar_description, WidgetFormat.dateLong(now, locale))
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        canvas.drawText(weekday, x0, topBaseline, weekdayPaint)
        lunar?.let {
            canvas.drawLine(sepX, sepTop, sepX, sepBottom, sepPaint)
            canvas.drawText(it, lunarX, topBaseline, lunarPaint)
        }
        canvas.drawText(number, x0, numberBaseline, numberPaint)
        for (i in 0 until shown) {
            canvas.drawRoundRect(bars[i], barRadius, barRadius, barPaints[i])
            canvas.drawText(titles[i], textX, titleBaselines[i], titlePaint)
            canvas.drawText(times[i], textX, timeBaselines[i], timePaint)
        }
        if (note.isNotEmpty()) canvas.drawText(note, x0, noteBaseline, notePaint)
        grid.draw(canvas)
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card)

    private companion object {
        const val SHOWN = 2
        const val SAMPLE_COLOR = 0xFF007AFF.toInt()
    }
}
