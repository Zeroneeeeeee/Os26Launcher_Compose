package gambi.global.os26launcher.data.clock

import android.icu.text.TimeZoneNames
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * CK (2026-12-02) — danh sách thành phố cho widget Đồng hồ, OFFLINE: zone id dạng `Vùng/Thành_phố` của `java.time` (trừ `Etc/`, `SystemV/`,
 * tên cũ / bí danh theo ICU `getCanonicalID`), tên địa phương theo ngôn ngữ máy từ ICU (`TimeZoneNames.getExemplarLocationName`, API 24+), thiếu thì tên tiếng Anh, rồi phần sau `/`
 * của zone id. Bỏ trùng theo tên hiển thị. Gọi ngoài luồng chính (dựng danh sách vài trăm mục).
 */
object ClockZones {

    data class City(val zoneId: String, val name: String, val englishName: String) {
        /** Khóa tìm: tên địa phương + tên tiếng Anh, bỏ dấu, chữ thường. */
        val searchKey: String = normalize("$name $englishName")
    }

    private val REGIONS = setOf("Africa", "America", "Antarctica", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")

    /** Mọi thành phố chọn được, xếp theo tên địa phương. */
    fun all(locale: Locale): List<City> {
        val names = TimeZoneNames.getInstance(locale)
        val english = TimeZoneNames.getInstance(Locale.ENGLISH)
        return ZoneId.getAvailableZoneIds()
            .filter { id -> id.substringBefore('/') in REGIONS && id.count { it == '/' } in 1..2 }
            .filter { id -> android.icu.util.TimeZone.getCanonicalID(id) == id } // bỏ tên cũ / bí danh (Australia/ACT = Sydney)
            .map { id -> city(id, names, english) }
            .distinctBy { it.name }
            .sortedBy { normalize(it.name) }
    }

    /** Một thành phố theo [zoneId] (zone id lạ: null). */
    fun of(zoneId: String, locale: Locale): City? {
        val zone = runCatching { ZoneId.of(zoneId) }.getOrNull() ?: return null
        return city(zone.id, TimeZoneNames.getInstance(locale), TimeZoneNames.getInstance(Locale.ENGLISH))
    }

    /** Zone id của múi giờ máy (dạng `Vùng/Thành_phố` nếu có; múi giờ lạ như `GMT+7`: `Asia/Bangkok`… không đoán, trả nguyên). */
    fun systemZoneId(): String = ZoneId.systemDefault().id

    /** Thành phố mặc định của Giờ quốc tế ngoài thành phố của máy (máy trùng một trong số này thì lấy [WORLD_SPARE]). */
    val WORLD_DEFAULTS = listOf("Asia/Tokyo", "Europe/London", "America/New_York")
    const val WORLD_SPARE = "Australia/Sydney"

    /**
     * Mã 3 chữ hiện trên mặt đồng hồ (iOS: "CUP", "TOK"), từ tên tiếng Anh: tên ≥ 3 từ lấy chữ đầu mỗi từ ("Ho Chi Minh City" → "HCM"), còn lại
     * 3 chữ cái đầu ("Tokyo" → "TOK", "New York" → "NEW").
     */
    fun code(city: City): String {
        val words = normalize(city.englishName).uppercase(Locale.ROOT).split(' ', '-', '_').filter { w -> w.any { it.isLetter() } }
        val letters = if (words.size >= 3) words.take(3).map { it.first { c -> c.isLetter() } }.joinToString("")
        else words.joinToString("").filter { it.isLetter() }.take(3)
        return letters.ifEmpty { "?" }
    }

    /** Lệch giờ của [zoneId] so với múi giờ máy lúc [now] (phút). */
    fun offsetMinutes(zoneId: String, now: Instant): Int {
        val zone = runCatching { ZoneId.of(zoneId) }.getOrNull() ?: return 0
        return (zone.rules.getOffset(now).totalSeconds - ZoneId.systemDefault().rules.getOffset(now).totalSeconds) / 60
    }

    /** "+2", "−15", "+5:30", "0" (dấu trừ U+2212 như iOS). */
    fun formatOffset(minutes: Int): String {
        if (minutes == 0) return "0"
        val sign = if (minutes > 0) "+" else "\u2212"
        val a = kotlin.math.abs(minutes)
        return if (a % 60 == 0) "$sign${a / 60}" else "$sign${a / 60}:${(a % 60).toString().padStart(2, '0')}"
    }

    private fun city(id: String, names: TimeZoneNames, english: TimeZoneNames): City {
        val fallback = id.substringAfterLast('/').replace('_', ' ')
        val en = english.getExemplarLocationName(id)?.takeIf { it.isNotBlank() } ?: fallback
        val local = names.getExemplarLocationName(id)?.takeIf { it.isNotBlank() } ?: en
        return City(id, local, en)
    }

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')
}
