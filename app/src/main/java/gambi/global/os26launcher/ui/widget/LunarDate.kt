package gambi.global.os26launcher.ui.widget

import android.icu.text.DateFormat
import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.time.LocalDate
import java.util.Locale

/**
 * CM (chủ dự án 2026-12-02 15:39) — ngày âm lịch cho widget Lịch (ảnh mẫu iOS: "24/10" dưới ngày dương), OFFLINE bằng `ChineseCalendar` của ICU.
 * Chỉ hiện với ngôn ngữ của các nước dùng âm lịch ([LANGUAGES]: Việt, Trung, Hàn), như iOS bật "lịch thay thế"; ngôn ngữ khác trả null.
 * Định dạng theo ngôn ngữ bằng skeleton "Md" (vi "24/10", zh "十月廿四"; tháng nhuận ICU tự thêm dấu).
 *
 * Giới hạn: ICU tính theo giờ Trung Quốc (UTC+8); âm lịch Việt (+7) / Hàn (+9) có thể lệch 1 ngày ở vài năm hiếm (ngày sóc sát nửa đêm).
 */
internal object LunarDate {

    private val LANGUAGES = setOf("vi", "zh", "ko")

    private var cachedDate: LocalDate? = null
    private var cachedLocale: Locale? = null
    private var cached: String? = null

    /** Ngày âm của [date] (ngày dương theo giờ máy) theo [locale]; null khi [locale] không dùng âm lịch. Gọi trên luồng chính (renderer). */
    fun label(date: LocalDate, locale: Locale): String? {
        if (locale.language !in LANGUAGES) return null
        if (date == cachedDate && locale == cachedLocale) return cached
        val zone = TimeZone.getTimeZone(ZONE)
        val calendar = ChineseCalendar(zone, ULocale.forLocale(locale))
        // Giữa trưa của ngày đó theo giờ Trung Quốc: không bao giờ rơi sang ngày bên cạnh.
        val noon = date.atTime(12, 0).atZone(java.time.ZoneId.of(ZONE)).toInstant().toEpochMilli()
        val text = runCatching {
            val format = DateFormat.getInstanceForSkeleton(calendar, "Md", ULocale.forLocale(locale))
            format.timeZone = zone
            format.format(java.util.Date(noon))
        }.getOrNull()
        cachedDate = date
        cachedLocale = locale
        cached = text
        return text
    }

    private const val ZONE = "Asia/Shanghai"
}
