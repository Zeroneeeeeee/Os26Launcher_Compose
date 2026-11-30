package gambi.global.os26launcher.data.screentime

/**
 * ST Task 4 (R5) — cộng thời gian ở tiền cảnh của từng package theo giờ từ dãy sự kiện `UsageEvents` (đã sắp theo thời gian). Hàm thuần, không
 * phụ thuộc Android (hằng số sự kiện chép giá trị của `UsageEvents.Event`).
 *
 * - Một package "mở" khi có ít nhất một activity của nó đang resumed (theo dõi theo lớp activity: chuyển activity trong cùng app, hai cửa sổ,
 *   không làm đứt hay đếm đôi); "đóng" khi activity cuối cùng pause / stop.
 * - Tắt màn hình (`SCREEN_NON_INTERACTIVE`) và tắt máy (`DEVICE_SHUTDOWN`) đóng mọi package (thời gian màn tắt không tính).
 * - Khoảng trước [dayStart] bị cắt (app mở từ hôm qua chỉ tính từ 00:00); package còn mở lúc [now] đóng ở [now].
 * - Chia theo giờ tính từ [dayStart] (ngày đổi giờ mùa hè dài 23/25 giờ: giờ dư dồn vào ô 23 — VN không đổi giờ).
 */
internal object ScreenTimeAggregator {

    data class Event(val pkg: String, val cls: String?, val type: Int, val timeMillis: Long)

    const val ACTIVITY_RESUMED = 1 // = MOVE_TO_FOREGROUND
    const val ACTIVITY_PAUSED = 2 // = MOVE_TO_BACKGROUND
    const val ACTIVITY_STOPPED = 23
    const val SCREEN_NON_INTERACTIVE = 16
    const val DEVICE_SHUTDOWN = 26

    const val HOURS = 24
    const val HOUR_MS = 3_600_000L

    /** package → ms tiền cảnh theo giờ (mảng [HOURS]). Package trong [ignore] (chính launcher) bỏ qua. */
    fun perAppHourly(events: Iterable<Event>, dayStart: Long, now: Long, ignore: Set<String>): Map<String, LongArray> {
        val out = HashMap<String, LongArray>()
        val resumed = HashMap<String, MutableSet<String>>() // package → lớp activity đang resumed
        val openedAt = HashMap<String, Long>()

        fun add(pkg: String, start: Long, end: Long) {
            var cursor = maxOf(start, dayStart)
            val stop = minOf(end, now)
            if (stop <= cursor) return
            val hours = out.getOrPut(pkg) { LongArray(HOURS) }
            while (cursor < stop) {
                val hour = ((cursor - dayStart) / HOUR_MS).toInt().coerceIn(0, HOURS - 1)
                val boundary = if (hour == HOURS - 1) stop else dayStart + (hour + 1) * HOUR_MS
                val segEnd = minOf(stop, boundary)
                hours[hour] += segEnd - cursor
                cursor = segEnd
            }
        }

        fun close(pkg: String, at: Long) {
            resumed.remove(pkg)
            val start = openedAt.remove(pkg) ?: return
            add(pkg, start, at)
        }

        fun closeAll(at: Long) {
            for (pkg in openedAt.keys.toList()) close(pkg, at)
            resumed.clear()
        }

        for (e in events) {
            when (e.type) {
                ACTIVITY_RESUMED -> {
                    if (e.pkg in ignore) continue
                    val set = resumed.getOrPut(e.pkg) { HashSet() }
                    if (set.isEmpty()) openedAt[e.pkg] = e.timeMillis
                    set.add(e.cls.orEmpty())
                }
                ACTIVITY_PAUSED, ACTIVITY_STOPPED -> {
                    val set = resumed[e.pkg] ?: continue
                    set.remove(e.cls.orEmpty())
                    if (set.isEmpty()) close(e.pkg, e.timeMillis)
                }
                SCREEN_NON_INTERACTIVE, DEVICE_SHUTDOWN -> closeAll(e.timeMillis)
            }
        }
        closeAll(now)
        return out
    }
}
