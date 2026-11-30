package gambi.global.os26launcher.data.photo

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import gambi.global.os26launcher.core.bitmap.BitmapScaler
import gambi.global.os26launcher.core.bitmap.ExifReader

/**
 * Widget Ảnh — đọc thư viện ảnh của máy qua MediaStore (cần `PermissionKind.PHOTOS`). Chỉ đọc id ảnh và giải mã đúng cỡ widget;
 * không chép file, không lưu gì, không log URI. Mọi hàm chạy NGOÀI luồng chính.
 */
object GalleryPhotos {
    private val collection: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    /** URI `content://media/external/images/media/<id>` của ảnh [id]: app Thư viện mở được bằng `ACTION_VIEW`. */
    fun uriOf(id: Long): Uri = ContentUris.withAppendedId(collection, id)

    /** Id mọi ảnh mà app được đọc (cả thư viện, hoặc chỉ ảnh người dùng đã chọn trên Android 14+). Lỗi/thu hồi quyền: mảng rỗng. */
    fun queryIds(context: Context): LongArray = try {
        context.contentResolver.query(collection, arrayOf(MediaStore.Images.Media._ID), null, null, null)?.use { c ->
            val col = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            LongArray(c.count).also { out ->
                var i = 0
                while (c.moveToNext() && i < out.size) out[i++] = c.getLong(col)
            }
        } ?: LongArray(0)
    } catch (e: SecurityException) {
        LongArray(0)
    } catch (e: IllegalArgumentException) {
        LongArray(0)
    }

    /**
     * Ảnh [id] cắt giữa (`centerCrop`) và thu về đúng [outW] x [outH], đã xoay theo EXIF. Giải mã bằng `inSampleSize` (không cấp phát cả ảnh gốc),
     * chặn pixel bằng [BitmapScaler.MAX_DECODE_PIXELS]. Ảnh mất/hỏng/hết bộ nhớ: null.
     */
    fun loadBitmap(context: Context, id: Long, outW: Int, outH: Int): Bitmap? {
        if (outW <= 0 || outH <= 0) return null
        val resolver = context.contentResolver
        val uri = uriOf(id)
        val orientation = try {
            resolver.openInputStream(uri)?.use { ExifReader.readOrientation(it) } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // inJustDecodeBounds: decodeStream LUÔN trả null, kết quả nằm ở outWidth/outHeight (bài học G3b) — không kiểm giá trị trả về.
        val opened = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds); true } ?: false
        if (!opened || bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        // Cỡ sau khi xoay: so với đích để chọn inSampleSize cho đúng chiều.
        val swap = ExifReader.swapsAxes(orientation)
        val srcW = if (swap) bounds.outHeight else bounds.outWidth
        val srcH = if (swap) bounds.outWidth else bounds.outHeight
        val crop = BitmapScaler.cropRegion(srcW, srcH, outW, outH)
        val sample = BitmapScaler.sampleSizeFor(srcW, srcH, outW * srcW / crop.width(), outH * srcH / crop.height(), BitmapScaler.MAX_DECODE_PIXELS)
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val upright = ExifReader.applyOrientation(decoded, orientation)
        val region = BitmapScaler.cropRegion(upright.width, upright.height, outW, outH)
        val cropped = Bitmap.createBitmap(upright, region.left, region.top, region.width(), region.height())
        if (cropped !== upright) upright.recycle()
        return BitmapScaler.scaleTo(cropped, outW, outH)
    }
}
