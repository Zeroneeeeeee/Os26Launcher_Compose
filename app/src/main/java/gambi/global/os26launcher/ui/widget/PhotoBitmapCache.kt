package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import gambi.global.os26launcher.data.photo.GalleryPhotos
import java.util.concurrent.Executors

/** Khóa cache: một ảnh của thư viện (id MediaStore) ở một cỡ widget. Không chứa URI. */
internal data class PhotoKey(
    val mediaId: Long,
    val width: Int,
    val height: Int
)

/**
 * G3b Task 2 (D3) — cache bitmap của widget Ảnh. LRU theo byte, trần [maxBytes] = min(24 MB, maxMemory/16). Giải mã ảnh thư viện ở đúng cỡ widget chạy
 * trên MỘT luồng riêng (nối tiếp: không nhiều widget cùng cấp phát), không bao giờ trên luồng chính. Renderer giữ tham chiếu mạnh tới bitmap đang vẽ nên
 * cache chỉ phục vụ ô tái dùng / quay lại trang (bài học FX5: bộ nhớ chính nằm ở view). Mọi lỗi (ảnh bị xóa/hỏng, hết bộ nhớ) nhớ vào [failed] để không
 * thử lại vô hạn. Không bao giờ log URI hay khóa.
 */
internal object PhotoBitmapCache {
    /** CHỈNH TAY: trần cache (byte). */
    private val maxBytes: Int = minOf(24L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 16).toInt()

    private val cache = object : LruCache<PhotoKey, Bitmap>(maxBytes) {
        override fun sizeOf(key: PhotoKey, value: Bitmap): Int = value.byteCount
    }
    private val pending = HashSet<PhotoKey>() // chỉ truy cập trên luồng chính
    private val failed = HashSet<PhotoKey>() // chỉ truy cập trên luồng chính
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "photo-widget-decode").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Luồng chính. Bitmap đã giải mã, hoặc null. */
    fun get(key: PhotoKey): Bitmap? = cache.get(key)

    /** Luồng chính. Khóa này từng giải mã lỗi (ảnh bị xóa/hỏng, hết bộ nhớ): renderer bỏ qua ảnh đó. Xóa khi danh sách ảnh được đọc lại. */
    fun isFailed(key: PhotoKey): Boolean = key in failed

    /**
     * Luồng chính. Xếp lệnh giải mã ảnh [PhotoKey.mediaId] ở cỡ [PhotoKey.width] x [PhotoKey.height]; xong thì `WidgetTicker.tickNow()`. Không làm gì nếu
     * đã có lệnh đang chờ, bitmap đã có trong cache, hoặc khóa này từng lỗi.
     */
    fun request(context: Context, key: PhotoKey) {
        if (key in pending || key in failed || cache.get(key) != null) return
        pending += key
        val app = context.applicationContext
        executor.execute {
            val bmp = try {
                GalleryPhotos.loadBitmap(app, key.mediaId, key.width, key.height)
            } catch (e: OutOfMemoryError) {
                null
            } catch (e: Exception) {
                null
            }
            mainHandler.post {
                pending -= key
                if (bmp != null) cache.put(key, bmp) else failed += key
                WidgetTicker.tickNow()
            }
        }
    }

    /** Luồng chính. Danh sách ảnh vừa đọc lại: cho phép thử lại các khóa từng lỗi, bỏ bitmap của ảnh không còn trong [isLive]. */
    fun onLibraryChanged(isLive: (Long) -> Boolean) {
        failed.clear()
        for (key in cache.snapshot().keys) if (!isLive(key.mediaId)) cache.remove(key)
    }

    fun evictAll() {
        cache.evictAll()
    }
}
