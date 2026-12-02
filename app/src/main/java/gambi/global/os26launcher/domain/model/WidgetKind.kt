package gambi.global.os26launcher.domain.model

/** Kích thước một widget tính theo ô lưới. */
data class WidgetSize(val spanX: Int, val spanY: Int)

/**
 * G2c — loại widget tự vẽ. [id] là chuỗi ổn định lưu ở cột `className` của hàng `launcher_items` có `itemType = 4`: đã ghi xuống
 * DB thì KHÔNG đổi (tên enum thì đổi được khi refactor, cùng lý do `itemType` là Int, `room-schema.md` mục 3).
 *
 * Mọi cỡ trong [sizes] phải vừa preset lưới nhỏ nhất (4x5, `GridPreset`): đổi cỡ lưới không bao giờ làm một widget không còn vừa. ST4
 * (2026-12-02): cỡ lớn nhất 4x4 (thẻ kiểu iOS, `WidgetCardFrame`; Today: mã cỡ `l`).
 */
enum class WidgetKind(val id: String, val sizes: List<WidgetSize>) {
    /** CK (2026-12-02 15:20): 4 × 2 (đồng hồ số lớn) không còn trong bảng chọn; cỡ vẫn hợp lệ để widget đã đặt không mất. */
    CLOCK("clock", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),
    CALENDAR("calendar", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),

    /** G3e: thời tiết (OpenWeatherMap). Cùng `itemType = 4`, không đổi schema; `className = "weather"`. */
    WEATHER("weather", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),

    /** G3b: widget Ảnh (một ảnh hoặc bộ ảnh đổi mỗi giờ). Cùng `itemType = 4`, không đổi schema; `className = "photo"`. */
    PHOTO("photo", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),

    /**
     * WF Task 1 (chủ dự án 2026-11-25): "App gần đây" trên lưới Home (trước chỉ có ở Today). Cùng `itemType = 4`, không đổi schema;
     * `className = "recents"` (trùng `TodayWidget.RECENTS`). Vẽ bằng Compose (`HomeRecentsWidget`), không qua `WidgetRenderer`.
     */
    RECENTS("recents", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),

    /** BW (chủ dự án 2026-11-25): widget Pin của máy, chỉ 2 × 2. Cùng `itemType = 4`, không đổi schema; `className = "battery"`. */
    BATTERY("battery", listOf(WidgetSize(2, 2))),

    /**
     * ST (chủ dự án 2026-11-30): thời gian dùng máy hôm nay kiểu iOS Screen Time, 2 × 2, 4 × 2 và (ST4) 4 × 4 có lưới 6 app dùng nhiều nhất. Cùng
     * `itemType = 4`, không đổi schema; `className = "screen_time"`. Cần quyền "Truy cập dữ liệu sử dụng".
     */
    SCREEN_TIME("screen_time", listOf(WidgetSize(2, 2), WidgetSize(4, 2), WidgetSize(4, 4))),

    /** CK (chủ dự án 2026-12-02): Đồng hồ số 2 × 2 (giờ to + vòng vạch phút). Nhóm [CLOCK]. */
    CLOCK_DIGITAL("clock_digital", listOf(WidgetSize(2, 2))),

    /** CK: Thành phố — mặt kim theo giờ một thành phố (mã + lệch giờ); thành phố lưu theo id widget (`ClockCitiesRepository`). Nhóm [CLOCK]. */
    CLOCK_CITY("clock_city", listOf(WidgetSize(2, 2))),

    /** CK: Giờ quốc tế — 4 thành phố (2 × 2: lưới 4 mặt nhỏ; 4 × 2: một hàng kèm tên, ngày, lệch giờ). Nhóm [CLOCK]. */
    CLOCK_WORLD("clock_world", listOf(WidgetSize(2, 2), WidgetSize(4, 2))),

    /** CM (chủ dự án 2026-12-02): Lịch "Tháng" 2 × 2 (lưới tháng, hôm nay chấm đỏ, âm lịch theo ngôn ngữ). Nhóm [CALENDAR]. */
    CALENDAR_MONTH("calendar_month", listOf(WidgetSize(2, 2)));

    /**
     * CK — nhóm của loại trong bảng chọn (một ô gợi ý / một trang chi tiết gom mọi kiểu của nhóm, như iOS: "Đồng hồ" có Đồng hồ số, kim, Thành
     * phố, Giờ quốc tế). Loại không thuộc nhóm nào là nhóm của chính nó.
     */
    val family: WidgetKind
        get() = when (this) {
            CLOCK_DIGITAL, CLOCK_CITY, CLOCK_WORLD -> CLOCK
            CALENDAR_MONTH -> CALENDAR
            else -> this
        }

    /** CK: loại có thành phố riêng theo id widget (chạm widget mở bảng chọn thành phố). */
    val hasCities: Boolean get() = this == CLOCK_CITY || this == CLOCK_WORLD

    /** Cỡ ([spanX] x [spanY]) có được phép với loại này không (hàng DB ngoài danh sách bị bỏ qua khi đọc). */
    fun allows(spanX: Int, spanY: Int): Boolean =
        sizes.any { it.spanX == spanX && it.spanY == spanY }

    companion object {
        /** Mã lạ (bản mới hơn, dữ liệu lỗi) -> null. */
        fun fromId(id: String?): WidgetKind? = entries.find { it.id == id }
    }
}
