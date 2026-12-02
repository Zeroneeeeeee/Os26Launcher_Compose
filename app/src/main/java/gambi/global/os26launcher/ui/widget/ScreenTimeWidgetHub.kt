package gambi.global.os26launcher.ui.widget

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.mutableIntStateOf
import gambi.global.os26launcher.domain.model.ComponentKey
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
 * - ST4: nạp sẵn bitmap icon của `topApps` ([ICON_PX], cho bản 4 × 4) qua `IconLoader` (có cache bộ nhớ theo kiểu icon: lần đọc sau trả cùng
 *   bitmap nên [state] không đổi khi dữ liệu không đổi; đổi kiểu icon thì lần đọc sau lấy icon mới).
 */
internal object ScreenTimeWidgetHub {

    sealed interface State {
        /** Chưa bật "Truy cập dữ liệu sử dụng" (hoặc hệ thống từ chối đọc). */
        data object NoAccess : State

        /** Chưa đọc xong lần đầu. */
        data object Loading : State

        /** ST4: [icons] = icon của các app trong `snapshot.topApps` (thiếu icon nào thì không có khóa đó). */
        data class Ready(val snapshot: ScreenTimeSnapshot, val icons: Map<ComponentKey, Bitmap> = emptyMap()) : State
    }

    @Volatile
    var state: State = State.Loading
        private set

    /** Tăng mỗi khi [state] đổi. */
    val version = mutableIntStateOf(0)

    private var repository: ScreenTimeRepository? = null
    private var loadIcon: (suspend (ComponentKey, Int) -> Bitmap?)? = null
    private var scope: CoroutineScope? = null
    private var refs = 0
    private var lastLoadAt = 0L
    private var loading: Job? = null
    private var rerun = false // có lệnh đọc ép trong lúc đang đọc: đọc lại một lần nữa khi xong

    /** [loadIcon]: icon của app theo kiểu icon đang chọn (`IconLoader.load`), cỡ px; ST4. */
    fun init(repository: ScreenTimeRepository, loadIcon: suspend (ComponentKey, Int) -> Bitmap?, scope: CoroutineScope) {
        this.repository = repository
        this.loadIcon = loadIcon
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
                else repository.today()?.let { State.Ready(it, icons(it)) } ?: State.NoAccess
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

    /** ST4: icon của [snapshot]`.topApps` (lỗi / không có icon: bỏ khóa đó, renderer vẽ ô giữ chỗ). */
    private suspend fun icons(snapshot: ScreenTimeSnapshot): Map<ComponentKey, Bitmap> {
        val load = loadIcon ?: return emptyMap()
        val out = HashMap<ComponentKey, Bitmap>()
        for (app in snapshot.topApps) {
            val icon = try {
                load(app.key, ICON_PX)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (icon != null) out[app.key] = icon
        }
        return out
    }

    private const val MIN_INTERVAL_MS = 60_000L

    /** ST4: cỡ nạp icon (px) cho lưới app của bản 4 × 4; renderer thu về cỡ ô khi vẽ. */
    private const val ICON_PX = 144
}
