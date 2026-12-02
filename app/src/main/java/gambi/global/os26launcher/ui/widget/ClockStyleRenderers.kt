package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import gambi.global.os26launcher.R
import gambi.global.os26launcher.data.clock.ClockZones
import gambi.global.os26launcher.domain.model.WidgetKind
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * CK (2026-12-02) — các kiểu Đồng hồ theo màn "Thêm tiện ích → Đồng hồ" của iOS 26 (ảnh mẫu docs/sample_widgets, không commit). Chủ dự án 14:59:
 * nền ĐẶC trắng / xám đen như ảnh mẫu, không theo thẻ kính ([WidgetRenderer.cardColor]); ô widget và bản xem trước dùng cùng màu. Chủ dự án
 * 15:01: CÓ kim giây cam (Đồng hồ III, Thành phố, Giờ quốc tế; [WidgetRenderer.ticksEverySecond]): `prepare` chạy mỗi giây khi màn đang hiện,
 * bố cục chỉ dựng lại khi phút / cỡ / ngôn ngữ / thành phố đổi ([LayoutKey]). Mọi số đo theo cạnh ngắn của thẻ; `prepare` dựng hết, `draw` không
 * cấp phát (GL Task 6). CHỈNH TAY các tỉ lệ theo mắt trên máy.
 */

/** Toạ độ điểm trên "mặt vuông bo" (siêu elip bậc [SQUARE_POWER]) bán kính [r] tại góc [deg] (0 = 12 giờ, chiều kim đồng hồ). */
private fun squareRadius(r: Float, deg: Double): Float {
    val a = Math.toRadians(deg)
    val c = abs(cos(a)).pow(SQUARE_POWER)
    val s = abs(sin(a)).pow(SQUARE_POWER)
    return (r / (c + s).pow(1.0 / SQUARE_POWER)).toFloat()
}

private const val SQUARE_POWER = 4.0

/** 60 vạch phút quanh mặt (vuông bo khi [square], tròn nếu không): vạch mốc 5 phút dài + dày ([major]), còn lại mảnh ([minor]). */
private fun buildTicks(cx: Float, cy: Float, r: Float, square: Boolean, minorLen: Float, majorLen: Float, minor: FloatArray, major: FloatArray) {
    var mi = 0
    var ma = 0
    for (i in 0 until 60) {
        val deg = i * 6.0
        val a = Math.toRadians(deg)
        val dx = sin(a).toFloat()
        val dy = -cos(a).toFloat()
        val outer = if (square) squareRadius(r, deg) else r
        val isMajor = i % 5 == 0
        val inner = outer - if (isMajor) majorLen else minorLen
        val target = if (isMajor) major else minor
        val k = if (isMajor) ma++ else mi++
        target[k * 4] = cx + dx * inner
        target[k * 4 + 1] = cy + dy * inner
        target[k * 4 + 2] = cx + dx * outer
        target[k * 4 + 3] = cy + dy * outer
    }
}

/** Kim giờ / phút của [t] tâm ([cx], [cy]): ghi đầu kim vào [out] = (giờX, giờY, phútX, phútY). */
private fun handEnds(t: ZonedDateTime, cx: Float, cy: Float, hourLen: Float, minuteLen: Float, out: FloatArray) {
    val hourA = Math.toRadians(((t.hour % 12) + t.minute / 60.0) * 30.0)
    val minuteA = Math.toRadians(t.minute * 6.0)
    out[0] = cx + sin(hourA).toFloat() * hourLen
    out[1] = cy - cos(hourA).toFloat() * hourLen
    out[2] = cx + sin(minuteA).toFloat() * minuteLen
    out[3] = cy - cos(minuteA).toFloat() * minuteLen
}

/**
 * Khoảng từ tâm tới tâm chữ số [text] ở góc [deg] sao cho mép chữ cách đầu trong của vạch ([tickInner], khoảng cách từ tâm) đúng [gap]: nửa bề
 * ngang chữ tính theo hướng ngang, nửa chiều cao chữ (≈ 0,72 cỡ chữ, chữ số không có phần dưới dòng) theo hướng dọc.
 */
private fun numberDistance(paint: Paint, text: String, deg: Double, tickInner: Float, gap: Float): Float {
    val a = Math.toRadians(deg)
    val halfW = paint.measureText(text) / 2f
    val halfH = paint.textSize * 0.36f
    val extent = abs(sin(a)).toFloat() * halfW + abs(cos(a)).toFloat() * halfH
    return tickInner - gap - extent
}

/** Kim giây (CK 15:01) của [second] giây, tâm ([cx], [cy]): đuôi dài [tail] phía sau tâm, mũi dài [len]; ghi (đuôiX, đuôiY, mũiX, mũiY) vào [out] từ [at]. */
private fun secondEnds(second: Int, cx: Float, cy: Float, tail: Float, len: Float, out: FloatArray, at: Int = 0) {
    val a = Math.toRadians(second * 6.0)
    val dx = sin(a).toFloat()
    val dy = -cos(a).toFloat()
    out[at] = cx - dx * tail
    out[at + 1] = cy - dy * tail
    out[at + 2] = cx + dx * len
    out[at + 3] = cy + dy * len
}

/**
 * CK (15:01) — lối nhanh của kim giây: [prepare] chạy mỗi giây; nếu cỡ, phút, ngôn ngữ, kiểu giờ, widget và kho thành phố chưa đổi thì bố cục lần
 * trước vẫn đúng, renderer chỉ dựng lại kim giây.
 */
private class LayoutKey {
    private var w = -1
    private var h = -1
    private var minute = Long.MIN_VALUE
    private var locale: Locale? = null
    private var is24h = false
    private var itemId = Long.MIN_VALUE
    private var hub = -1

    fun same(width: Int, height: Int, now: ZonedDateTime, locale: Locale, is24h: Boolean, itemId: Long): Boolean =
        width == w && height == h && now.toEpochSecond() / 60 == minute && locale == this.locale && is24h == this.is24h &&
            itemId == this.itemId && ClockCitiesHub.version == hub

    fun keep(width: Int, height: Int, now: ZonedDateTime, locale: Locale, is24h: Boolean, itemId: Long) {
        w = width
        h = height
        minute = now.toEpochSecond() / 60
        this.locale = locale
        this.is24h = is24h
        this.itemId = itemId
        hub = ClockCitiesHub.version
    }
}

private fun secondPaint(context: Context) = roundPaint(context.getColor(R.color.clock_accent))

private fun roundPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    strokeCap = Paint.Cap.ROUND
}

/**
 * CK — Đồng hồ kim 2 × 2 ("Đồng hồ III" của iOS, thay mặt tròn cũ của G2c): thẻ trắng, mặt vuông bo gần kín thẻ, 60 vạch (mốc 5 phút dài, đen;
 * còn lại xám mảnh), số 12 / 3 / 6 / 9, kim giờ / phút đen, chấm tâm cam viền đen.
 */
internal class ClockFaceIIIRenderer(private val context: Context) : WidgetRenderer {
    private val ink = context.getColor(R.color.clock_light_ink)
    private val card = context.getColor(R.color.clock_light_card)
    private val minorPaint = roundPaint(context.getColor(R.color.clock_dim))
    private val majorPaint = roundPaint(ink)
    private val hourPaint = roundPaint(ink)
    private val minutePaint = roundPaint(ink)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_accent) }
    private val secPaint = secondPaint(context)
    private val sec = FloatArray(4)
    private val key = LayoutKey()
    private var faceR = 0f
    private val numberPaint = newWidgetTextPaint(context, ink, WidgetFont.MEDIUM, tabular = true, shadow = false)
    private val minor = FloatArray(48 * 4)
    private val major = FloatArray(12 * 4)
    private val hands = FloatArray(4)
    private val numbers = arrayOf("12", "3", "6", "9")
    private val numberX = FloatArray(4)
    private val numberY = FloatArray(4)
    private var cx = 0f
    private var cy = 0f
    private var dot = 0f
    private var ready = false
    private var description = ""

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val m = min(width, height).toFloat()
        ready = m > 0f
        if (!ready) return
        if (key.same(width, height, now, locale, is24h, 0L)) {
            secondEnds(now.second, cx, cy, faceR * 0.16f, faceR * 0.86f, sec)
            return
        }
        cx = width / 2f
        cy = height / 2f
        val r = m * 0.5f * III_FACE
        faceR = r
        secPaint.strokeWidth = maxOf(1f, m * 0.011f)
        minorPaint.strokeWidth = maxOf(1f, m * 0.008f)
        majorPaint.strokeWidth = maxOf(1.5f, m * 0.018f)
        buildTicks(cx, cy, r, square = true, minorLen = m * 0.035f, majorLen = m * 0.085f, minor = minor, major = major)
        numberPaint.textSize = m * III_NUMBER
        for (i in 0 until 4) {
            val deg = i * 90.0
            val a = Math.toRadians(deg)
            // Chủ dự án 2026-12-02 14:53: số nhỏ lại, sát đầu trong của vạch để kim ít đè lên.
            val d = numberDistance(numberPaint, numbers[i], deg, squareRadius(r, deg) - m * 0.085f, m * NUMBER_GAP)
            numberX[i] = cx + sin(a).toFloat() * d
            numberY[i] = numberPaint.baselineAround(cy - cos(a).toFloat() * d)
        }
        handEnds(now, cx, cy, r * 0.48f, r * 0.74f, hands)
        hourPaint.strokeWidth = maxOf(2f, m * 0.045f)
        minutePaint.strokeWidth = maxOf(1.5f, m * 0.03f)
        dot = maxOf(2f, m * 0.03f)
        description = context.getString(R.string.widget_clock_description, WidgetFormat.time(now, locale, is24h))
        key.keep(width, height, now, locale, is24h, 0L)
        secondEnds(now.second, cx, cy, r * 0.16f, r * 0.86f, sec)
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        canvas.drawLines(minor, minorPaint)
        canvas.drawLines(major, majorPaint)
        for (i in 0 until 4) canvas.drawText(numbers[i], numberX[i], numberY[i], numberPaint)
        canvas.drawLine(cx, cy, hands[0], hands[1], hourPaint)
        canvas.drawLine(cx, cy, hands[2], hands[3], minutePaint)
        canvas.drawCircle(cx, cy, dot * 1.5f, ringPaint)
        canvas.drawLine(sec[0], sec[1], sec[2], sec[3], secPaint)
        canvas.drawCircle(cx, cy, dot, dotPaint)
    }

    override fun ticksEverySecond(): Boolean = true

    override fun contentDescription(): String = description

    override fun cardColor(): Int = card

    private companion object {
        const val III_FACE = 0.92f // nửa cạnh mặt vuông / nửa cạnh ngắn thẻ
        const val III_NUMBER = 0.14f // cỡ số / cạnh ngắn (chủ dự án 14:53: 70 % của 0,2)
        const val NUMBER_GAP = 0.02f // khe mép số → đầu trong vạch, × cạnh ngắn
    }
}

/** CK — Đồng hồ số 2 × 2: thẻ trắng, giờ (12 / 24 giờ theo máy) đen to nhất vừa thẻ ở giữa, vòng 60 vạch đen mảnh quanh mép (vuông bo). */
internal class ClockDigitalSmallRenderer(private val context: Context) : WidgetRenderer {
    private val ink = context.getColor(R.color.clock_light_ink)
    private val timePaint = newWidgetTextPaint(context, ink, WidgetFont.SEMIBOLD, tabular = true, shadow = false)
    private val minorPaint = roundPaint(ink)
    private val majorPaint = roundPaint(ink)
    private val minor = FloatArray(48 * 4)
    private val major = FloatArray(12 * 4)
    private var cx = 0f
    private var baseline = 0f
    private var time = ""
    private var ready = false
    private var description = ""

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val m = min(width, height).toFloat()
        ready = m > 0f
        if (!ready) return
        cx = width / 2f
        val cy = height / 2f
        minorPaint.strokeWidth = maxOf(1f, m * 0.007f)
        majorPaint.strokeWidth = maxOf(1f, m * 0.012f)
        buildTicks(cx, cy, m * 0.5f * 0.92f, square = true, minorLen = m * 0.03f, majorLen = m * 0.05f, minor = minor, major = major)
        time = WidgetFormat.time(now, locale, is24h)
        timePaint.fitWidth(time, m * 0.72f, m * 0.34f)
        baseline = timePaint.baselineAround(cy)
        description = context.getString(R.string.widget_clock_description, time)
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        canvas.drawLines(minor, minorPaint)
        canvas.drawLines(major, majorPaint)
        canvas.drawText(time, cx, baseline, timePaint)
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_light_card)
}

/**
 * CK — Thành phố 2 × 2 ("Thành phố I" của iOS): thẻ xám đen, mặt tròn tối hơn đủ 12 số trắng, mã thành phố ("TOK") trên tâm, lệch giờ so với máy ("+2") dưới tâm, kim theo
 * giờ tại thành phố, chấm tâm cam. Thành phố: [ClockCitiesHub] theo id widget ([bindItem]).
 */
internal class ClockCityRenderer(private val context: Context) : WidgetRenderer {
    private val white = context.getColor(R.color.clock_dark_ink)
    private val dim = context.getColor(R.color.clock_dim)
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_dark_face) }
    private var faceR = 0f
    private val secPaint = secondPaint(context)
    private val sec = FloatArray(4)
    private val key = LayoutKey()
    private val minorPaint = roundPaint(dim)
    private val majorPaint = roundPaint(white)
    private val hourPaint = roundPaint(white)
    private val minutePaint = roundPaint(white)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_accent) }
    private val numberPaint = newWidgetTextPaint(context, white, WidgetFont.MEDIUM, tabular = true, shadow = false)
    private val codePaint = newWidgetTextPaint(context, dim, WidgetFont.SEMIBOLD, shadow = false)
    private val offsetPaint = newWidgetTextPaint(context, dim, WidgetFont.MEDIUM, tabular = true, shadow = false)
    private val minor = FloatArray(48 * 4)
    private val major = FloatArray(12 * 4)
    private val hands = FloatArray(4)
    private val numbers = Array(12) { ((it + 11) % 12 + 1).toString() } // 12, 1, 2, … 11
    private val numberX = FloatArray(12)
    private val numberY = FloatArray(12)
    private var cx = 0f
    private var cy = 0f
    private var dot = 0f
    private var code = ""
    private var offset = ""
    private var codeBaseline = 0f
    private var offsetBaseline = 0f
    private var itemId = 0L
    private var ready = false
    private var description = ""

    override fun bindItem(itemId: Long) {
        this.itemId = itemId
    }

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val m = min(width, height).toFloat()
        ready = m > 0f
        if (!ready) return
        if (key.same(width, height, now, locale, is24h, itemId)) {
            secondEnds(now.second, cx, cy, faceR * 0.16f, faceR * 0.86f, sec)
            return
        }
        cx = width / 2f
        cy = height / 2f
        val zoneId = ClockCitiesHub.zonesOf(itemId, WidgetKind.CLOCK_CITY).first()
        val city = ClockZones.of(zoneId, locale)
        val zone = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.systemDefault())
        val t = now.withZoneSameInstant(zone)
        val r = m * 0.5f * CITY_FACE
        faceR = r
        secPaint.strokeWidth = maxOf(1f, m * 0.011f)
        minorPaint.strokeWidth = maxOf(1f, m * 0.008f)
        majorPaint.strokeWidth = maxOf(1f, m * 0.014f)
        buildTicks(cx, cy, r, square = false, minorLen = m * 0.03f, majorLen = m * 0.045f, minor = minor, major = major)
        numberPaint.textSize = m * CITY_NUMBER
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val d = numberDistance(numberPaint, numbers[i], i * 30.0, r - m * 0.045f, m * NUMBER_GAP) // 14:53: sát vạch
            numberX[i] = cx + sin(a).toFloat() * d
            numberY[i] = numberPaint.baselineAround(cy - cos(a).toFloat() * d)
        }
        code = city?.let(ClockZones::code) ?: "?"
        codePaint.textSize = m * 0.085f
        codeBaseline = codePaint.baselineAround(cy - r * 0.32f)
        offset = ClockZones.formatOffset(ClockZones.offsetMinutes(zone.id, now.toInstant()))
        offsetPaint.textSize = m * 0.085f
        offsetBaseline = offsetPaint.baselineAround(cy + r * 0.32f)
        handEnds(t, cx, cy, r * 0.46f, r * 0.72f, hands)
        hourPaint.strokeWidth = maxOf(2f, m * 0.045f)
        minutePaint.strokeWidth = maxOf(1.5f, m * 0.03f)
        dot = maxOf(2f, m * 0.03f)
        val time = WidgetFormat.time(t, locale, is24h)
        description = context.getString(R.string.widget_clock_city_description, city?.name ?: zoneId, time)
        key.keep(width, height, now, locale, is24h, itemId)
        secondEnds(now.second, cx, cy, r * 0.16f, r * 0.86f, sec)
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        canvas.drawCircle(cx, cy, faceR, facePaint)
        canvas.drawLines(minor, minorPaint)
        canvas.drawLines(major, majorPaint)
        for (i in 0 until 12) canvas.drawText(numbers[i], numberX[i], numberY[i], numberPaint)
        canvas.drawText(code, cx, codeBaseline, codePaint)
        canvas.drawText(offset, cx, offsetBaseline, offsetPaint)
        canvas.drawLine(cx, cy, hands[0], hands[1], hourPaint)
        canvas.drawLine(cx, cy, hands[2], hands[3], minutePaint)
        canvas.drawLine(sec[0], sec[1], sec[2], sec[3], secPaint)
        canvas.drawCircle(cx, cy, dot, dotPaint)
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_dark_card)

    override fun ticksEverySecond(): Boolean = true

    private companion object {
        const val CITY_FACE = 0.9f
        const val CITY_NUMBER = 0.077f // chủ dự án 14:53: 70 % của 0,11
        const val NUMBER_GAP = 0.015f
    }
}

/**
 * CK — Giờ quốc tế: thẻ xám đen, 4 thành phố ([ClockCitiesHub], theo id widget). Mỗi mặt nhỏ đủ 12 số + mã thành phố; mặt TRẮNG số đen khi ở
 * thành phố đó là ban ngày (6–18 giờ), mặt tối số trắng khi ban đêm, như iOS. 2 × 2: lưới 2 × 2 mặt. 4 × 2 ([medium]): 4 mặt một hàng, dưới mỗi
 * mặt tên thành phố (trắng), ngày so với máy ("Hôm nay / Hôm qua / Ngày mai") và lệch giờ (xám).
 */
internal class ClockWorldRenderer(private val context: Context, private val medium: Boolean) : WidgetRenderer {
    private val lightInk = context.getColor(R.color.clock_light_ink)
    private val darkInk = context.getColor(R.color.clock_dark_ink)
    private val dim = context.getColor(R.color.clock_dim)
    private val dayFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_light_card) }
    private val nightFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_dark_face) }
    private val dayNumberPaint = newWidgetTextPaint(context, lightInk, WidgetFont.MEDIUM, tabular = true, shadow = false)
    private val nightNumberPaint = newWidgetTextPaint(context, darkInk, WidgetFont.MEDIUM, tabular = true, shadow = false)
    private val dayHourPaint = roundPaint(lightInk)
    private val dayMinutePaint = roundPaint(lightInk)
    private val nightHourPaint = roundPaint(darkInk)
    private val nightMinutePaint = roundPaint(darkInk)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.clock_accent) }
    private val secPaint = secondPaint(context)
    private val sec = FloatArray(N * 4)
    private val key = LayoutKey()
    private val codePaint = newWidgetTextPaint(context, dim, WidgetFont.SEMIBOLD, shadow = false)
    private val namePaints = Array(N) { newWidgetTextPaint(context, darkInk, WidgetFont.SEMIBOLD, shadow = false) }
    private val dayPaints = Array(N) { newWidgetTextPaint(context, dim, WidgetFont.REGULAR, shadow = false) }
    private val offsetPaints = Array(N) { newWidgetTextPaint(context, dim, WidgetFont.REGULAR, tabular = true, shadow = false) }
    private val numbers = Array(12) { ((it + 11) % 12 + 1).toString() } // 12, 1, 2, … 11
    private val cx = FloatArray(N)
    private val cy = FloatArray(N)
    private val isDay = BooleanArray(N)
    private val numberX = FloatArray(N * 12)
    private val numberY = FloatArray(N * 12)
    private val hands = FloatArray(N * 4)
    private val codes = Array(N) { "" }
    private val names = Array(N) { "" }
    private val days = Array(N) { "" }
    private val offsets = Array(N) { "" }
    private val codeBaseline = FloatArray(N)
    private var nameBaseline = 0f
    private var dayBaseline = 0f
    private var offsetBaseline = 0f
    private var radius = 0f
    private var dot = 0f
    private var count = 0
    private var itemId = 0L
    private var ready = false
    private var description = ""

    override fun bindItem(itemId: Long) {
        this.itemId = itemId
    }

    override fun prepare(width: Int, height: Int, density: Float, now: ZonedDateTime, locale: Locale, is24h: Boolean) {
        val w = width.toFloat()
        val h = height.toFloat()
        val m = min(w, h)
        ready = m > 0f
        if (!ready) return
        if (key.same(width, height, now, locale, is24h, itemId)) {
            for (i in 0 until count) secondEnds(now.second, cx[i], cy[i], radius * 0.14f, radius * 0.8f, sec, i * 4)
            return
        }
        val zones = ClockCitiesHub.zonesOf(itemId, WidgetKind.CLOCK_WORLD)
        count = min(N, zones.size)
        if (medium) {
            val colW = w / N
            radius = min(colW * 0.42f, h * 0.27f)
            val textTop = h * 0.08f + radius * 2f + h * 0.05f
            val lineH = h * 0.11f
            nameBaseline = textTop + lineH * 0.85f
            dayBaseline = nameBaseline + lineH
            offsetBaseline = dayBaseline + lineH * 0.95f
            for (i in 0 until count) {
                cx[i] = colW * (i + 0.5f)
                cy[i] = h * 0.08f + radius
            }
        } else {
            radius = m * 0.21f
            for (i in 0 until count) {
                cx[i] = w / 2f + (if (i % 2 == 0) -1 else 1) * m * 0.235f
                cy[i] = h / 2f + (if (i < 2) -1 else 1) * m * 0.235f
            }
        }
        dayHourPaint.strokeWidth = maxOf(1.5f, radius * 0.09f)
        nightHourPaint.strokeWidth = dayHourPaint.strokeWidth
        dayMinutePaint.strokeWidth = maxOf(1f, radius * 0.06f)
        nightMinutePaint.strokeWidth = dayMinutePaint.strokeWidth
        dot = maxOf(1.5f, radius * 0.07f)
        secPaint.strokeWidth = maxOf(1f, radius * 0.035f)
        codePaint.textSize = radius * WORLD_CODE
        dayNumberPaint.textSize = radius * WORLD_NUMBER
        nightNumberPaint.textSize = radius * WORLD_NUMBER
        val local = now.toLocalDate()
        val spoken = StringBuilder()
        for (i in 0 until count) {
            val zoneId = zones[i]
            val city = ClockZones.of(zoneId, locale)
            val zone = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.systemDefault())
            val t = now.withZoneSameInstant(zone)
            isDay[i] = t.hour in 6 until 18
            for (k in 0 until 12) {
                val a = Math.toRadians(k * 30.0)
                val d = radius * 0.76f
                numberX[i * 12 + k] = cx[i] + sin(a).toFloat() * d
                numberY[i * 12 + k] = dayNumberPaint.baselineAround(cy[i] - cos(a).toFloat() * d)
            }
            val hand = FloatArray(4)
            handEnds(t, cx[i], cy[i], radius * 0.42f, radius * 0.62f, hand)
            System.arraycopy(hand, 0, hands, i * 4, 4)
            codes[i] = city?.let(ClockZones::code) ?: "?"
            codeBaseline[i] = codePaint.baselineAround(cy[i] - radius * 0.34f)
            names[i] = city?.name ?: zoneId.substringAfterLast('/')
            if (medium) {
                val maxW = w / N * 0.92f
                namePaints[i].fitWidth(names[i], maxW, h * 0.1f)
                val diff = ChronoUnit.DAYS.between(local, t.toLocalDate())
                days[i] = context.getString(
                    when {
                        diff < 0 -> R.string.clock_day_yesterday
                        diff > 0 -> R.string.clock_day_tomorrow
                        else -> R.string.clock_day_today
                    }
                )
                dayPaints[i].fitWidth(days[i], maxW, h * 0.085f)
                offsets[i] = context.getString(R.string.clock_offset_hours, ClockZones.formatOffset(ClockZones.offsetMinutes(zone.id, now.toInstant())))
                offsetPaints[i].fitWidth(offsets[i], maxW, h * 0.085f)
            }
            if (i > 0) spoken.append("; ")
            spoken.append(context.getString(R.string.widget_clock_city_description, names[i], WidgetFormat.time(t, locale, is24h)))
        }
        description = spoken.toString()
        key.keep(width, height, now, locale, is24h, itemId)
        for (i in 0 until count) secondEnds(now.second, cx[i], cy[i], radius * 0.14f, radius * 0.8f, sec, i * 4)
    }

    override fun draw(canvas: Canvas) {
        if (!ready) return
        for (i in 0 until count) {
            val day = isDay[i]
            canvas.drawCircle(cx[i], cy[i], radius, if (day) dayFacePaint else nightFacePaint)
            val np = if (day) dayNumberPaint else nightNumberPaint
            for (k in 0 until 12) canvas.drawText(numbers[k], numberX[i * 12 + k], numberY[i * 12 + k], np)
            canvas.drawText(codes[i], cx[i], codeBaseline[i], codePaint)
            canvas.drawLine(cx[i], cy[i], hands[i * 4], hands[i * 4 + 1], if (day) dayHourPaint else nightHourPaint)
            canvas.drawLine(cx[i], cy[i], hands[i * 4 + 2], hands[i * 4 + 3], if (day) dayMinutePaint else nightMinutePaint)
            canvas.drawLine(sec[i * 4], sec[i * 4 + 1], sec[i * 4 + 2], sec[i * 4 + 3], secPaint)
            canvas.drawCircle(cx[i], cy[i], dot, dotPaint)
            if (medium) {
                canvas.drawText(names[i], cx[i], nameBaseline, namePaints[i])
                canvas.drawText(days[i], cx[i], dayBaseline, dayPaints[i])
                canvas.drawText(offsets[i], cx[i], offsetBaseline, offsetPaints[i])
            }
        }
    }

    override fun contentDescription(): String = description

    override fun cardColor(): Int = context.getColor(R.color.clock_dark_card)

    override fun ticksEverySecond(): Boolean = true

    private companion object {
        const val N = ClockCitiesHub.WORLD_COUNT
        const val WORLD_NUMBER = 0.24f // cỡ số / bán kính mặt nhỏ
        const val WORLD_CODE = 0.2f
    }
}
