package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import gambi.global.os26launcher.R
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
                if (key.mediaId == DEFAULT_MEDIA_ID) loadDefault(app, key.width, key.height) // WC W3
                else GalleryPhotos.loadBitmap(app, key.mediaId, key.width, key.height)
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

    /**
     * WC W3 (chủ dự án 2026-12-02): id giả của ẢNH MẶC ĐỊNH (cắt từ ảnh nền cài sẵn `wp_night_street`), vẽ ở bản xem trước / ảnh kéo của widget Ảnh
     * (`PhotoWidgetRenderer` khi không có widget thật). Âm nên không trùng id MediaStore. Bị [onLibraryChanged] bỏ khỏi cache thì giải mã lại.
     */
    const val DEFAULT_MEDIA_ID = -1L

    /**
     * Luồng giải mã. Ảnh mặc định đúng cỡ [width] x [height]: chọn bản 2 : 1 (`ph_default_wide`) khi widget ngang, còn lại bản vuông; cắt giữa theo tỉ lệ
     * widget rồi co về đúng cỡ (renderer kéo bitmap theo hai trục riêng nên tỉ lệ bitmap phải khớp tỉ lệ widget).
     */
    private fun loadDefault(context: Context, width: Int, height: Int): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val res = if (width >= height * 1.5f) R.drawable.ph_default_wide else R.drawable.ph_default_square
        val src = BitmapFactory.decodeResource(context.resources, res, BitmapFactory.Options().apply { inScaled = false }) ?: return null
        val target = width.toFloat() / height
        val cropW: Int
        val cropH: Int
        if (src.width.toFloat() / src.height > target) {
            cropH = src.height
            cropW = (src.height * target).toInt().coerceIn(1, src.width)
        } else {
            cropW = src.width
            cropH = (src.width / target).toInt().coerceIn(1, src.height)
        }
        val left = (src.width - cropW) / 2
        val top = (src.height - cropH) / 2
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, Rect(left, top, left + cropW, top + cropH), Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        return out
    }
}
