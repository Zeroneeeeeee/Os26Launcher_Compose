package gambi.global.os26launcher.ui.widget

import android.content.Context
import gambi.global.os26launcher.core.permission.PermissionKind
import gambi.global.os26launcher.data.photo.GalleryPhotos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Cầu nối giữa thư viện ảnh của máy và các ô widget Ảnh (view), cùng mẫu `WeatherWidgetHub`: `object` sống xuyên Activity, KHÔNG giữ `View`.
 *
 * Widget Ảnh hiện ảnh NGẪU NHIÊN của thư viện, đổi mỗi `PHOTO_SWAP_SECONDS` giây (không còn chọn ảnh riêng cho widget). Danh sách id ảnh đọc từ MediaStore ngoài luồng chính, tối đa
 * một lần mỗi giờ hoặc khi quyền đổi; đọc xong -> [WidgetTicker.tickNow]. Renderer báo ảnh đang hiện ([reportShown]) để bấm
 * widget mở đúng ảnh đó trong app Thư viện ([shownPhoto]). Không `Handler`, không receiver riêng, không việc nền.
 */
internal object PhotoWidgetHub {
    private var appContext: Context? = null
    private var scope: CoroutineScope? = null

    /** Cỡ px thật gần nhất của từng widget (renderer báo ở `prepare`). */
    private val sizes = ConcurrentHashMap<Long, Pair<Int, Int>>()

    // Mọi trường dưới chỉ truy cập trên luồng chính.
    private var ids: LongArray? = null
    private var loadedHour = Long.MIN_VALUE
    private var querying = false
    private val shown = HashMap<Long, Long>()

    fun init(context: Context, scope: CoroutineScope) {
        if (appContext != null) return
        appContext = context.applicationContext
        this.scope = scope
        // UF U3 (chủ dự án 2026-12-03): kho ảnh riêng của từng widget (màn chọn + cắt ảnh G3b) đã bỏ cùng code của nó. Máy từng dùng bản đó còn thư
        // mục ảnh + file cấu hình trong noBackupFilesDir: xóa ở nền mỗi lần khởi động (không có thì không làm gì), thay cho `sweep` của kho cũ.
        val dir = context.applicationContext.noBackupFilesDir
        scope.launch(Dispatchers.IO) {
            runCatching {
                java.io.File(dir, LEGACY_PHOTO_DIR).deleteRecursively()
                java.io.File(dir, LEGACY_PHOTO_CONFIG).delete()
            }
        }
    }

    /** UF U3: thư mục ảnh và file cấu hình của kho G3b đã bỏ (`PhotoFileStore.DIR_NAME`, `PhotoWidgetStore.FILE_NAME` cũ). */
    private const val LEGACY_PHOTO_DIR = "photo_widgets"
    private const val LEGACY_PHOTO_CONFIG = "photo_widgets.json"

    /** Luồng chính. App đã được đọc ảnh (cả thư viện, hoặc ảnh người dùng đã chọn trên Android 14+). */
    fun hasAccess(): Boolean = appContext?.let { PermissionKind.PHOTOS.isGranted(it) } == true

    /**
     * Luồng chính. Id ảnh của thư viện (null: chưa đọc xong lần nào hoặc không có quyền). Rẻ, gọi mỗi `prepare`; giờ [hour] khác lần đọc trước thì đọc
     * lại ở nền và trả danh sách cũ tới khi xong.
     */
    fun libraryIds(hour: Long): LongArray? {
        if (!hasAccess()) {
            if (ids != null) {
                ids = null
                loadedHour = Long.MIN_VALUE
                shown.clear()
            }
            return null
        }
        if (loadedHour != hour && !querying) load(hour)
        return ids
    }

    /** Luồng chính. Đọc lại thư viện ngay (vd vừa được cấp quyền), rồi vẽ lại các widget đang hiện. */
    fun refresh() {
        loadedHour = Long.MIN_VALUE
        WidgetTicker.tickNow()
    }

    private fun load(hour: Long) {
        val context = appContext ?: return
        val scope = scope ?: return
        querying = true
        scope.launch {
            val fresh = withContext(Dispatchers.IO) { GalleryPhotos.queryIds(context) }
            withContext(Dispatchers.Main) {
                querying = false
                loadedHour = hour
                ids = fresh
                val live = fresh.toHashSet()
                PhotoBitmapCache.onLibraryChanged { it in live }
                WidgetTicker.tickNow()
            }
        }
    }

    /** Luồng chính. Ảnh [mediaId] đang hiện trên widget [itemId] (null: trạng thái trống). */
    fun reportShown(itemId: Long, mediaId: Long?) {
        if (mediaId == null) shown.remove(itemId) else shown[itemId] = mediaId
    }

    /** Luồng chính. Ảnh đang hiện trên widget [itemId], để bấm mở đúng ảnh đó trong app Thư viện. */
    fun shownPhoto(itemId: Long): Long? = shown[itemId]

    fun reportSize(itemId: Long, width: Int, height: Int) {
        if (itemId > 0L && width > 0 && height > 0) sizes[itemId] = width to height
    }

    /** Cỡ px thật gần nhất của widget [itemId], null nếu chưa vẽ lần nào. */
    fun sizeOf(itemId: Long): Pair<Int, Int>? = sizes[itemId]
}
