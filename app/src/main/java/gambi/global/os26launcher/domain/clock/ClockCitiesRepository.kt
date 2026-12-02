package gambi.global.os26launcher.domain.clock

import kotlinx.coroutines.flow.StateFlow

/**
 * CK (2026-12-02) — thành phố của từng widget Đồng hồ "Thành phố" / "Giờ quốc tế", theo id widget (Home: id hàng `launcher_items`; Today: dải
 * id Today), như địa điểm của widget Thời tiết. Giá trị là zone id IANA (`Asia/Tokyo`) theo thứ tự hiện. Widget chưa đổi lần nào không có khóa:
 * hub dùng mặc định (thành phố của múi giờ máy, `ClockCitiesHub`), không ghi gì.
 */
interface ClockCitiesRepository {
    val cities: StateFlow<Map<Long, List<String>>>

    suspend fun set(widgetId: Long, zoneIds: List<String>)

    /** Dọn khi xóa widget (no-op nếu widget không có cấu hình). */
    suspend fun forget(widgetId: Long)
}
