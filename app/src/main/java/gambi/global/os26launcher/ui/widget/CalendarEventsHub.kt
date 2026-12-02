package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.CalendarContract
import androidx.compose.runtime.mutableIntStateOf
import gambi.global.os26launcher.core.permission.PermissionKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * CM (chủ dự án 2026-12-02) — sự kiện hôm nay cho widget Lịch 4 × 2 "Tiếp theo" (cùng mẫu [ScreenTimeWidgetHub]: `object` sống xuyên Activity, nối ở
 * `LauncherApp`). Đọc `CalendarContract.Instances` (lịch đang bật hiện) từ bây giờ tới hết hôm nay, cả sự kiện cả ngày của hôm nay; bỏ sự kiện đã
 * hủy / đã từ chối; xếp sự kiện cả ngày trước rồi theo giờ bắt đầu; giữ tối đa [MAX_EVENTS].
 *
 * - Chỉ đọc khi có widget 4 × 2 đang hiện ([acquire] / [release]); renderer gọi [refreshIfStale] mỗi `prepare` (nhịp phút), tối đa một lần / phút.
 * - Lịch đổi (thêm / sửa / xóa sự kiện): `ContentObserver` đọc lại ngay. Home resume: [refresh] (vừa cấp quyền về).
 * - Chưa có quyền `READ_CALENDAR`: [State.NoAccess]. Đọc xong: đổi [state], tăng [version], [WidgetTicker.tickNow].
 * - [showsEvents]: id widget 4 × 2 đang vẽ sự kiện (renderer báo qua `bindItem`) — Home chỉ xin quyền khi chạm đúng widget này.
 * - [lastTapLeftHalf]: ô widget 4 × 2 ghi lúc ngón tay chạm xuống (trước `onClick`) — Home chỉ xin quyền khi chạm nửa trái (chỗ có dòng
 *   "Chạm để xem sự kiện"); nửa phải (lưới tháng) vẫn mở app Lịch (chủ dự án 2026-12-02 15:57).
 */
internal object CalendarEventsHub {

    data class Event(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int)

    sealed interface State {
        data object NoAccess : State
        data object Loading : State
        data class Ready(val events: List<Event>, val total: Int) : State
    }

    @Volatile
    var state: State = State.Loading
        private set

    val version = mutableIntStateOf(0)

    private var appContext: Context? = null
    private var scope: CoroutineScope? = null
    private var refs = 0
    private var lastLoadAt = 0L
    private var loading: Job? = null
    private var rerun = false
    private val eventWidgets = HashSet<Long>()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh(force = true)
    }

    fun init(context: Context, scope: CoroutineScope) {
        appContext = context.applicationContext
        this.scope = scope
    }

    fun hasAccess(context: Context): Boolean = PermissionKind.CALENDAR.isGranted(context)

    fun noteEventsWidget(itemId: Long) {
        if (itemId != 0L) eventWidgets += itemId
    }

    fun showsEvents(itemId: Long): Boolean = itemId in eventWidgets

    /** Lần chạm gần nhất vào widget 4 × 2 rơi vào nửa trái thẻ (cột ngày + sự kiện). Chỉ đọc / ghi trên main thread. */
    var lastTapLeftHalf = false

    fun acquire() {
        refs++
        if (refs == 1) {
            registerObserver()
            refresh(force = true)
        }
    }

    fun release() {
        if (refs > 0) refs--
        if (refs == 0 && observing) {
            runCatching { appContext?.contentResolver?.unregisterContentObserver(observer) }
            observing = false
        }
    }

    fun refreshIfStale() = refresh(force = false)

    fun refresh(force: Boolean = true) {
        if (refs == 0) return
        val context = appContext ?: return
        val scope = scope ?: return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastLoadAt < MIN_INTERVAL_MS) return
        if (loading?.isActive == true) {
            if (force) rerun = true
            return
        }
        lastLoadAt = now
        loading = scope.launch(Dispatchers.IO) {
            val next = try {
                if (!hasAccess(context)) State.NoAccess else read(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                State.NoAccess // SecurityException (quyền bị thu hồi) / provider lỗi
            }
            withContext(Dispatchers.Main) {
                if (next != state) {
                    state = next
                    version.intValue++
                    WidgetTicker.tickNow()
                }
                loading = null
                if (next != State.NoAccess) registerObserver() // vừa được cấp quyền
                if (rerun) {
                    rerun = false
                    refresh(force = true)
                }
            }
        }
    }

    private var observing = false

    private fun registerObserver() {
        val context = appContext ?: return
        if (observing || refs == 0 || !hasAccess(context)) return
        observing = runCatching {
            context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        }.isSuccess
    }

    private fun read(context: Context): State {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        // Khoảng rộng hơn một ngày mỗi phía: sự kiện cả ngày lưu theo nửa đêm UTC, lọc lại bằng ngày bên dưới.
        val from = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.STATUS,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
            CalendarContract.Instances.VISIBLE
        )
        val out = ArrayList<Event>()
        CalendarContract.Instances.query(context.contentResolver, projection, from, to)?.use { c ->
            while (c.moveToNext()) {
                if (c.getInt(7) == 0) continue // lịch đang tắt hiện
                if (c.getInt(5) == CalendarContract.Events.STATUS_CANCELED) continue
                if (c.getInt(6) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                val begin = c.getLong(1)
                val end = c.getLong(2)
                val allDay = c.getInt(3) != 0
                val keep = if (allDay) {
                    val first = Instant.ofEpochMilli(begin).atOffset(ZoneOffset.UTC).toLocalDate()
                    val last = Instant.ofEpochMilli(end - 1).atOffset(ZoneOffset.UTC).toLocalDate()
                    !today.isBefore(first) && !today.isAfter(last)
                } else {
                    end > nowMs && begin < endOfToday
                }
                if (!keep) continue
                out += Event(c.getString(0)?.trim().orEmpty(), begin, end, allDay, c.getInt(4))
            }
        }
        val sorted = out.sortedWith(compareBy<Event>({ !it.allDay }, { it.begin }))
        return State.Ready(sorted.take(MAX_EVENTS), sorted.size)
    }

    const val MAX_EVENTS = 3
    private const val MIN_INTERVAL_MS = 60_000L
}
