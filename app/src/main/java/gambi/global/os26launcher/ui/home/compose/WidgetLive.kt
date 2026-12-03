package gambi.global.os26launcher.ui.home.compose

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn

/**
 * PF (chủ dự án 2026-12-03: cuộn Home trên Live 4 giật, cột HWUI vượt vạch đỏ; đo: 74 % khung chậm lúc KHÔNG vuốt, dồn ở đầu mỗi giây = kim giây).
 *
 * Widget tự vẽ có nhịp riêng (kim giây mỗi giây, đổi ảnh mỗi `PHOTO_SWAP_SECONDS`) chỉ được chạy khi giá trị này là true. `HomeScreen` cung cấp cho
 * mỗi trang: true khi trang đó đang hiện trên màn (kể cả một phần, như app mẫu) và ngón tay không kéo pager (chủ dự án 14:41); trang dựng sẵn
 * ngoài màn thì false. Mỗi nhịp làm
 * cả cửa sổ vẽ lại (Live 4 ~25–30 ms / khung) nên nhịp ở trang không hiện hay chồng lên khung vuốt đều thành khung giật. Ngoài lưới Home (Today, ảnh
 * kéo, bảng chọn) mặc định luôn true.
 */
internal val LocalWidgetLive = compositionLocalOf<State<Boolean>> { AlwaysLive }

private object AlwaysLive : State<Boolean> {
    override val value: Boolean get() = true
}

/**
 * PF — nhịp giây DÙNG CHUNG cho mọi đồng hồ có kim giây: một vòng `delay` tới ranh giới giây (+[EDGE_MS]) rồi phát cho mọi ô đang nghe, trên luồng
 * chính, nên mọi kim giây đổi trong CÙNG một khung (trước PF mỗi ô một vòng riêng, có thể rơi vào các khung khác nhau = nhiều khung đắt mỗi giây).
 * Không ai nghe thì dừng (`WhileSubscribed`).
 */
internal object SecondTicker {
    private const val EDGE_MS = 15L // CK: vẽ kim giây ngay sau ranh giới giây
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val seconds: SharedFlow<Long> = flow {
        while (true) {
            delay(1000L - System.currentTimeMillis() % 1000L + EDGE_MS)
            emit(System.currentTimeMillis() / 1000L)
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed())
}
