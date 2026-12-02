package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.model.WidgetKind

/**
 * SS Task 7 — Xoay vòng thông minh (plan SS mục "Xoay vòng thông minh"): điểm "đáng xem lúc này" của từng loại widget tự vẽ, chỉ từ dữ liệu sẵn
 * có trên máy. Hàm thuần (không đọc đồng hồ / pin / mạng): nơi gọi dựng [Signals]. Ngăn xếp chỉ đổi widget khi một widget khác có điểm CAO HƠN
 * hẳn widget đang hiện ([pick]); bằng điểm thì giữ nguyên, để không nhảy qua lại.
 */
object StackRelevance {

    /** Người dùng vừa tự vuốt ngăn xếp: không tự xoay trong chừng này (1 giờ). */
    const val MANUAL_COOLDOWN_MS = 60 * 60 * 1000L

    /** Pin từ mức này trở xuống là "pin yếu". */
    const val LOW_BATTERY_PERCENT = 20

    /** Nhiệt độ cực đoan (°C): từ [HOT_C] trở lên hoặc từ [COLD_C] trở xuống. */
    const val HOT_C = 35.0
    const val COLD_C = 5.0

    /** Thời tiết của một widget Thời tiết (theo địa điểm của nó); null = chưa có dữ liệu. */
    data class Weather(val rainSoon: Boolean, val tempC: Double)

    /** Bối cảnh lúc xét: [hour] 0–23 giờ địa phương; pin null = không đọc được. */
    data class Signals(val hour: Int, val batteryPercent: Int?, val charging: Boolean)

    fun score(kind: WidgetKind, s: Signals, weather: Weather?): Int = when (kind) {
        WidgetKind.WEATHER -> {
            var v = BASE_WEATHER
            if (s.hour in MORNING) v += MORNING_BONUS
            if (weather != null) {
                if (weather.rainSoon) v += RAIN_BONUS
                if (weather.tempC >= HOT_C || weather.tempC <= COLD_C) v += EXTREME_BONUS
            }
            v
        }
        WidgetKind.BATTERY -> {
            var v = BASE_LOW
            val level = s.batteryPercent
            if (level != null && level <= LOW_BATTERY_PERCENT) v += LOW_BATTERY_BONUS
            if (s.charging) v += CHARGING_BONUS
            v
        }
        WidgetKind.CALENDAR, WidgetKind.CALENDAR_MONTH -> if (s.hour in EARLY_DAY) BASE_WEATHER + MORNING_BONUS else BASE_WEATHER
        WidgetKind.CLOCK, WidgetKind.CLOCK_DIGITAL, WidgetKind.CLOCK_CITY, WidgetKind.CLOCK_WORLD -> BASE_WEATHER // CK: mọi kiểu đồng hồ như CLOCK
        WidgetKind.PHOTO, WidgetKind.RECENTS, WidgetKind.SCREEN_TIME -> BASE_LOW
    }

    /**
     * SA Q7: điểm cố định của widget app khác (không có tín hiệu liên quan như WidgetKit) = mức nền thấp nhất của widget tự vẽ. Không bao giờ cao HƠN
     * widget nào nên không bao giờ được xoay tới; widget tự vẽ có điểm cao hơn hẳn thì xoay đi khỏi nó.
     */
    const val APP_WIDGET_SCORE = 1 // = BASE_LOW (khai báo trước BASE_LOW nên không tham chiếu được)

    /**
     * Widget nên hiện trong ngăn xếp có [children] (id, loại; loại null = widget app khác, điểm [APP_WIDGET_SCORE]) đang hiện [currentId]: id có điểm
     * cao nhất nếu cao HƠN điểm của [currentId] (nhiều id cùng cao nhất: id đứng trước), không thì [currentId]. [weatherOf] trả thời tiết của một
     * widget Thời tiết theo id.
     */
    fun pick(children: List<Pair<Long, WidgetKind?>>, currentId: Long, s: Signals, weatherOf: (Long) -> Weather?): Long {
        if (children.isEmpty()) return currentId
        val scored = children.map { (id, kind) ->
            id to if (kind == null) APP_WIDGET_SCORE else score(kind, s, if (kind == WidgetKind.WEATHER) weatherOf(id) else null)
        }
        val currentScore = scored.firstOrNull { it.first == currentId }?.second ?: Int.MIN_VALUE
        val best = scored.maxBy { it.second } // maxBy: phần tử ĐẦU trong các phần tử bằng nhau
        return if (best.second > currentScore) best.first else currentId
    }

    private val MORNING = 6..8 // 6–9 giờ
    private val EARLY_DAY = 5..9
    private const val BASE_WEATHER = 2
    private const val BASE_LOW = 1
    private const val MORNING_BONUS = 4
    private const val RAIN_BONUS = 6
    private const val EXTREME_BONUS = 5
    private const val LOW_BATTERY_BONUS = 8
    private const val CHARGING_BONUS = 5
}
