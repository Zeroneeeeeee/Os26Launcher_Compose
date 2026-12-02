package gambi.global.os26launcher.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.text.TextPaint
import androidx.annotation.StringRes
import gambi.global.os26launcher.R
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.min

/** CHỈNH TAY: widget Ảnh đổi sang ảnh khác mỗi chừng này giây (khi màn đang hiện; nhịp do `RendererWidgetCell` gọi). */
internal const val PHOTO_SWAP_SECONDS = 10L

/**
 * Widget Ảnh 2x2 / 4x2 (cùng một lớp, cỡ theo `prepare`): hiện một ảnh NGẪU NHIÊN của thư viện ảnh trên máy, đổi mỗi [PHOTO_SWAP_SECONDS] giây. Không
 * trạng thái, không việc nền: chỉ số ảnh = hàm băm của (`itemId`, khung [PHOTO_SWAP_SECONDS] giây của giờ treo tường), nên hai widget thường hiện hai
 * ảnh khác nhau (`RendererWidgetCell` gọi `prepare` ở mỗi ranh giới khung khi màn đang hiện). Ảnh của khung kế tiếp được giải mã trước. Ảnh vẽ phủ kín widget bằng [BitmapShader] + bo góc; bitmap giải mã NGOÀI luồng chính ở đúng
 * cỡ widget ([PhotoBitmapCache]); trong lúc chờ vẫn vẽ ảnh cũ. Ảnh đang hiện báo cho [PhotoWidgetHub] để bấm widget mở đúng ảnh đó trong Thư viện.
 *
 * Trạng thái trống: chưa có quyền đọc ảnh (bấm để cấp), thư viện không có ảnh, đang đọc thư viện, bản xem trước [sample] / ảnh kéo từ bảng chọn
 * (`itemId = 0`).
 *
 * `prepare` không chặn, không I/O; `draw` không cấp phát (GL Task 6). [bindItem] đặt lại trạng thái ở MỖI lần bind (ô tái dùng, bài học A1a).
 */
internal class PhotoWidgetRenderer(
    private val context: Context,
    private val sample: Boolean
) : WidgetRenderer {
    private val white = context.getColor(R.color.widget_text)
    private val dim = context.getColor(R.color.widget_text_dim)
    private val titlePaint: TextPaint = newWidgetTextPaint(context, white, WidgetFont.SEMIBOLD)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dim
        style = Paint.Style.STROKE
    }
    private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dim
        style = Paint.Style.FILL
    }
    private val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Ảnh cũ trong lúc crossfade sang ảnh mới ([photoPaint]); null khi không chuyển ảnh. */
    private val fromPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var fadeStart = 0L
    private val shaderMatrix = Matrix()
    private val rect = RectF()
    private val frame = RectF()
    private val mountain = Path()

    private var itemId = 0L
    private var w = 0f
    private var h = 0f

    private var shownBitmap: Bitmap? = null
    private var shownMediaId: Long? = null
    private var shaderW = 0
    private var shaderH = 0

    /** Đang vẽ ảnh (không phải trạng thái trống). */
    private var showingPhoto = false

    // Trạng thái trống
    @StringRes
    private var emptyRes = 0
    private var emptyTitle = ""
    private var titleBase = 0f
    private var sunCx = 0f
    private var sunCy = 0f
    private var sunR = 0f

    override fun bindItem(itemId: Long) {
        if (this.itemId != itemId) {
            this.itemId = itemId
            shownBitmap = null
            shownMediaId = null
            photoPaint.shader = null
            fromPaint.shader = null
            showingPhoto = false
        }
    }

    override fun prepare(
        width: Int,
        height: Int,
        density: Float,
        now: ZonedDateTime,
        locale: Locale,
        is24h: Boolean
    ) {
        w = width.toFloat()
        h = height.toFloat()
        rect.set(0f, 0f, w, h)
        PhotoWidgetHub.reportSize(itemId, width, height)

        val live = !sample && itemId > 0L
        val hour = Math.floorDiv(now.toEpochSecond() + now.offset.totalSeconds, 3600L)
        val ids = if (live) PhotoWidgetHub.libraryIds(hour) else null

        // Ảnh ngẫu nhiên theo (widget, khung PHOTO_SWAP_SECONDS giây); ảnh từng giải mã lỗi (bị xóa/hỏng) thì thử ảnh kế, tối đa MAX_TRIES ảnh.
        val slot = Math.floorDiv(now.toEpochSecond() + now.offset.totalSeconds, PHOTO_SWAP_SECONDS)
        var key: PhotoKey? = null
        if (ids != null && ids.isNotEmpty()) {
            val start = indexFor(slot, ids.size)
            for (k in 0 until min(ids.size, MAX_TRIES)) {
                val candidate = PhotoKey(ids[(start + k) % ids.size], width, height)
                if (PhotoBitmapCache.isFailed(candidate)) continue
                key = candidate
                break
            }
            // Giải mã trước ảnh của khung kế tiếp để lúc đổi ảnh hiện ngay, không đứng ảnh cũ chờ giải mã.
            val next = PhotoKey(ids[indexFor(slot + 1, ids.size)], width, height)
            if (next != key && !PhotoBitmapCache.isFailed(next)) PhotoBitmapCache.request(context, next)
        }
        // WC W3 (chủ dự án 2026-12-02): bản xem trước / ảnh kéo từ bảng chọn (không phải widget thật) vẽ ảnh mặc định thay cho biểu tượng.
        // Widget thật chưa có ảnh (chưa cấp quyền / thư viện trống) giữ trạng thái trống như cũ (chủ dự án chốt chỉ áp cho xem trước + ảnh kéo).
        if (!live) {
            val defaultKey = PhotoKey(PhotoBitmapCache.DEFAULT_MEDIA_ID, width, height)
            if (!PhotoBitmapCache.isFailed(defaultKey)) key = defaultKey
        }
        if (key == null) {
            if (live) PhotoWidgetHub.reportShown(itemId, null)
            showingPhoto = false
            shownBitmap = null
            shownMediaId = null
            photoPaint.shader = null
            fromPaint.shader = null
            emptyRes = when {
                !live -> 0 // xem trước ở bảng chọn: chỉ biểu tượng
                !PhotoWidgetHub.hasAccess() -> R.string.ph_empty_title
                ids == null -> 0 // đang đọc thư viện
                ids.isEmpty() -> R.string.ph_empty_library
                else -> 0 // có ảnh nhưng các ảnh thử đều giải mã lỗi: chỉ biểu tượng, không nói sai là thư viện trống
            }
            prepareEmpty(density)
            return
        }
        val ready = PhotoBitmapCache.get(key)
        if (ready != null) {
            showingPhoto = true
            if (ready !== shownBitmap || shaderW != width || shaderH != height) {
                // Đổi sang ẢNH KHÁC cùng cỡ: ảnh cũ thành lớp dưới, ảnh mới hiện dần lên (crossfade). Chỉ đổi cỡ thì không chạy hiệu ứng.
                if (ready !== shownBitmap && shownBitmap != null && shaderW == width && shaderH == height) {
                    fromPaint.shader = photoPaint.shader
                    fadeStart = SystemClock.uptimeMillis()
                }
                shownBitmap = ready
                shownMediaId = key.mediaId
                shaderW = width
                shaderH = height
                photoPaint.shader = BitmapShader(ready, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { shader ->
                    shaderMatrix.setScale(w / ready.width, h / ready.height)
                    shader.setLocalMatrix(shaderMatrix)
                }
            }
        } else {
            PhotoBitmapCache.request(context, key)
            // Ảnh cũ (nếu có) vẫn được vẽ tới khi ảnh mới giải mã xong; cỡ đổi thì kéo giãn tạm bằng ma trận. Chưa có ảnh cũ thì để trống (chỉ nền).
            val old = shownBitmap
            showingPhoto = true
            if (old != null && (shaderW != width || shaderH != height)) {
                shaderW = width
                shaderH = height
                shaderMatrix.setScale(w / old.width, h / old.height)
                (photoPaint.shader as? BitmapShader)?.setLocalMatrix(shaderMatrix)
            }
        }
        // Bấm widget mở đúng ảnh ĐANG THẤY (ảnh cũ trong lúc chờ ảnh mới giải mã).
        if (live) PhotoWidgetHub.reportShown(itemId, shownMediaId)
    }

    /** 0..1: tiến độ crossfade tính từ [fadeStart]. */
    private fun fadeProgress(): Float = ((SystemClock.uptimeMillis() - fadeStart).toFloat() / FADE_MS).coerceIn(0f, 1f)

    override fun isAnimating(): Boolean = showingPhoto && fromPaint.shader != null && fadeProgress() < 1f

    /** Chỉ số ảnh "ngẫu nhiên" nhưng cố định theo (widget, khung [slot]) trong danh sách [size] ảnh. */
    private fun indexFor(slot: Long, size: Int): Int = Math.floorMod(mix(itemId * GOLDEN + slot), size.toLong()).toInt()

    private fun prepareEmpty(density: Float) {
        val side = min(w, h)
        emptyTitle = if (emptyRes != 0) context.getString(emptyRes) else ""
        titlePaint.fitWidth(emptyTitle, w * 0.84f, side * 0.115f)
        val iconSize = side * 0.34f
        val groupH = iconSize + side * 0.07f + titlePaint.textSize
        val top = (h - groupH) / 2f
        val cx = w / 2f
        frame.set(cx - iconSize / 2f, top, cx + iconSize / 2f, top + iconSize * 0.8f)
        iconPaint.strokeWidth = maxOf(1.5f * density, iconSize * 0.07f)
        sunR = iconSize * 0.09f
        sunCx = frame.left + frame.width() * 0.3f
        sunCy = frame.top + frame.height() * 0.32f
        mountain.rewind()
        mountain.moveTo(frame.left + iconSize * 0.06f, frame.bottom - iconSize * 0.06f)
        mountain.lineTo(frame.left + frame.width() * 0.42f, frame.top + frame.height() * 0.52f)
        mountain.lineTo(frame.left + frame.width() * 0.62f, frame.top + frame.height() * 0.74f)
        mountain.lineTo(frame.left + frame.width() * 0.76f, frame.top + frame.height() * 0.58f)
        mountain.lineTo(frame.right - iconSize * 0.06f, frame.bottom - iconSize * 0.06f)
        mountain.close()
        titleBase = titlePaint.baselineAround(top + iconSize * 0.8f + side * 0.07f + titlePaint.textSize / 2f)
    }

    override fun draw(canvas: Canvas) {
        if (showingPhoto) {
            // Crossfade: ảnh cũ phủ kín bên dưới, ảnh mới đè lên với alpha tăng dần (ảnh JPEG đục nên kết quả là trộn đúng giữa hai ảnh).
            val t = fadeProgress()
            // Vẽ phủ kín hình chữ nhật, KHÔNG tự bo: thẻ kính của ô cắt theo bán kính thật (đổi theo thanh "Bo góc"), tự bo thì lệch góc.
            if (t < 1f && fromPaint.shader != null) {
                canvas.drawRect(rect, fromPaint)
                photoPaint.alpha = (255f * t * t * (3f - 2f * t)).toInt() // smoothstep
            } else {
                fromPaint.shader = null // hết hiệu ứng: nhả bitmap cũ
                photoPaint.alpha = 255
            }
            if (photoPaint.shader != null) canvas.drawRect(rect, photoPaint)
            return
        }
        val r = frame.width() * 0.12f
        canvas.drawRoundRect(frame, r, r, iconPaint)
        canvas.drawCircle(sunCx, sunCy, sunR, iconFill)
        canvas.drawPath(mountain, iconFill)
        if (emptyTitle.isNotEmpty()) canvas.drawText(emptyTitle, w / 2f, titleBase, titlePaint)
    }

    override fun contentDescription(): String = context.getString(
        when {
            showingPhoto -> R.string.ph_desc_photo
            emptyRes == R.string.ph_empty_title -> R.string.ph_desc_empty
            else -> R.string.ph_name
        }
    )

    private companion object {
        /** CHỈNH TAY: thời lượng crossfade khi đổi ảnh (ms). */
        const val FADE_MS = 800f

        /** Số ảnh thử tối đa mỗi lần `prepare` khi ảnh được chọn từng giải mã lỗi. */
        const val MAX_TRIES = 8

        /** Hằng số tỉ lệ vàng 64 bit (0x9E3779B97F4A7C15): tách hạt giống của các widget khác nhau. */
        const val GOLDEN = -0x61c8864680b583ebL

        /** Trộn bit (SplitMix64): chỉ số ảnh "ngẫu nhiên" nhưng cố định theo (widget, giờ). */
        fun mix(seed: Long): Long {
            var z = seed + GOLDEN
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }
    }
}
