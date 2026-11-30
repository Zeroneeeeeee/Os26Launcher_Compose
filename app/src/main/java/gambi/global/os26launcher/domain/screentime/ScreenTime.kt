package gambi.global.os26launcher.domain.screentime

import gambi.global.os26launcher.domain.model.CategoryGroup
import gambi.global.os26launcher.domain.model.ComponentKey
import kotlinx.coroutines.flow.Flow

/** ST Task 4 — thời gian một app ở tiền cảnh hôm nay. [label] là tên hiển thị (đã phủ tên riêng). */
data class AppUsage(val key: ComponentKey, val label: String, val ms: Long)

/**
 * ST Task 4 — thời gian dùng máy hôm nay (00:00 giờ máy → [updatedAtMillis]), cho widget Screen Time.
 * - [totalMs]: mọi app có biểu tượng khởi động (kể cả app ẩn), trừ chính launcher.
 * - [topGroups]: tối đa 3 nhóm (nhóm của Thư viện) dùng nhiều nhất, giảm dần; không tính app ẩn (luật "app ẩn không lộ dấu vết").
 * - [hourly]: 24 phần tử (giờ 0..23 tính từ 00:00); mỗi mảng cỡ [HOURLY_SLOTS]: ms của nhóm hạng 1, 2, 3 trong [topGroups], rồi "khác"
 *   (nhóm ngoài top 3 và app ẩn).
 * - [topApps]: tối đa [MAX_TOP_APPS] app dùng nhiều nhất (≥ 1 giây), giảm dần; không có app ẩn.
 */
data class ScreenTimeSnapshot(
    val totalMs: Long,
    val topGroups: List<Pair<CategoryGroup, Long>>,
    val hourly: List<LongArray>,
    val topApps: List<AppUsage>,
    val updatedAtMillis: Long
) {
    companion object {
        const val HOURLY_SLOTS = 4
        const val OTHER_SLOT = 3
        const val MAX_TOP_GROUPS = 3
        const val MAX_TOP_APPS = 6
    }
}

/** ST Task 4 — nguồn thời gian dùng máy (`UsageStatsManager`). */
interface ScreenTimeRepository {
    /** Đã được bật "Truy cập dữ liệu sử dụng". */
    fun hasAccess(): Boolean

    /** Thời gian dùng hôm nay; null khi chưa có quyền hoặc hệ thống từ chối. Chạy luồng IO, gọi từ coroutine bất kỳ. */
    suspend fun today(): ScreenTimeSnapshot?

    /** Phát khi dữ liệu đã đọc không còn đúng dù thời gian chưa trôi (vd danh sách app ẩn đổi): widget đọc lại ngay. */
    val invalidations: Flow<Unit>
}
