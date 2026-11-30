package gambi.global.os26launcher.ui.widget

import android.os.SystemClock
import androidx.compose.runtime.mutableIntStateOf
import gambi.global.os26launcher.domain.screentime.ScreenTimeRepository
import gambi.global.os26launcher.domain.screentime.ScreenTimeSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ST Task 5 — nguồn dữ liệu của widget Screen Time (cùng mẫu [BatteryWidgetHub] / [PhotoWidgetHub]: `object` sống xuyên Activity, không giữ
 * `View`). Nối với [ScreenTimeRepository] ở `LauncherApp` ([init]).
 *
 * - Chỉ đọc khi có widget Screen Time đang hiện ([acquire] / [release], đếm tham chiếu). Renderer gọi [refreshIfStale] mỗi lần `prepare`
 *   (nhịp phút của [WidgetTicker]): đọc lại tối đa một lần / [MIN_INTERVAL_MS] (R9). Home resume thì [refresh] ngay (vừa cấp quyền về).
 * - Danh sách app ẩn đổi ([ScreenTimeRepository.invalidations]) thì đọc lại ngay, không chờ nhịp.
 * - Đọc xong: đổi [state], tăng [version], [WidgetTicker.tickNow] (ô vẽ lại). Hàm công khai gọi trên luồng chính.
 */
internal object ScreenTimeWidgetHub {

    sealed interface State {
        /** Chưa bật "Truy cập dữ liệu sử dụng" (hoặc hệ thống từ chối đọc). */
        data object NoAccess : State

        /** Chưa đọc xong lần đầu. */
        data object Loading : State

        data class Ready(val snapshot: ScreenTimeSnapshot) : State
    }

    @Volatile
    var state: State = State.Loading
        private set

    /** Tăng mỗi khi [state] đổi. */
    val version = mutableIntStateOf(0)

    private var repository: ScreenTimeRepository? = null
    private var scope: CoroutineScope? = null
    private var refs = 0
    private var lastLoadAt = 0L
    private var loading: Job? = null
    private var rerun = false // có lệnh đọc ép trong lúc đang đọc: đọc lại một lần nữa khi xong

    fun init(repository: ScreenTimeRepository, scope: CoroutineScope) {
        this.repository = repository
        this.scope = scope
        // Chủ dự án 2026-11-30: ẩn app mà biểu đồ ~1 phút sau mới đổi (chờ nhịp R9). Dữ liệu hết đúng (danh sách app ẩn đổi) thì đọc lại ngay.
        scope.launch {
            repository.invalidations.collect { withContext(Dispatchers.Main) { refresh(force = true) } }
        }
    }

    fun acquire() {
        refs++
        if (refs == 1) refresh(force = true)
    }

    fun release() {
        if (refs > 0) refs--
    }

    /** Renderer gọi mỗi lần `prepare`: đọc lại nếu lần đọc trước đã quá [MIN_INTERVAL_MS]. */
    fun refreshIfStale() = refresh(force = false)

    /** Đọc lại (bỏ qua nhịp [MIN_INTERVAL_MS] khi [force]); không có widget nào đang hiện hoặc đang đọc thì thôi. */
    fun refresh(force: Boolean = true) {
        if (refs == 0) return
        val repository = repository ?: return
        val scope = scope ?: return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastLoadAt < MIN_INTERVAL_MS) return
        if (loading?.isActive == true) {
            if (force) rerun = true
            return
        }
        lastLoadAt = now
        loading = scope.launch {
            val next = try {
                if (!repository.hasAccess()) State.NoAccess
                else repository.today()?.let { State.Ready(it) } ?: State.NoAccess
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                State.NoAccess
            }
            withContext(Dispatchers.Main) {
                if (next != state) {
                    state = next
                    version.intValue++
                    WidgetTicker.tickNow()
                }
                loading = null
                if (rerun) {
                    rerun = false
                    refresh(force = true)
                }
            }
        }
    }

    private const val MIN_INTERVAL_MS = 60_000L
}
