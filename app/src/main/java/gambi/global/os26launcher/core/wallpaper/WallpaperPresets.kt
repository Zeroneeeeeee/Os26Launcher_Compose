package gambi.global.os26launcher.core.wallpaper

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import gambi.global.os26launcher.R

/**
 * WI — một hình nền cài sẵn: [id] lưu trong `appearance_wallpaper_preset` (không đổi id đã phát hành), ảnh đầy đủ [full] cho Home,
 * ảnh nhỏ [thumb] (400 px rộng, đủ nét cho khung xem trước 176 dp ở 0.3) cho ô chọn ở 0.3 và 2.2.
 */
data class WallpaperPreset(
    val id: String,
    @StringRes val name: Int,
    @DrawableRes val full: Int,
    @DrawableRes val thumb: Int,
    val isNew: Boolean = false
)

/**
 * WI — hình nền cài sẵn. Từ 2026-11-20: 6 ảnh của bản thiết kế (Figma `syeBLaaxlBxm1Gy352Yer3`, trang "Asset & thử nghiệm", node
 * `Wallpaper / …` 570:2455–570:2460), xuất 1320 × 2264, WebP chất lượng 90; ảnh nhỏ 400 px rộng. Thay 5 ảnh iOS 26/27 thử nghiệm
 * (`wi_wallpaper_1..5`, đã xóa). Id `wi_*` cũ không còn: người đã chọn ảnh cũ rơi về như AUTO ([of] trả null).
 * WI (2026-11-25): thêm 4 ảnh iOS 27 (`wp_os27_1..4`, 1320 × 2868) lên ĐẦU danh sách; ô đầu ([DEFAULT_ID]) là ô chọn sẵn ở 0.3 và
 * cũng là ảnh mặc định khi chưa chọn gì (`DefaultBackdropSource`).
 * 2026-12-28: 4 ảnh iOS 27 đó đã xóa, thay bằng 10 ảnh của chủ dự án (`wp_coral` … `wp_forest`, khoảng 900 × 2000) và 6 ảnh của bản thiết kế cũng đã bỏ.
 */
object WallpaperPresets {
    /** WI: id ảnh cài sẵn mặc định (lần chạy đầu / chưa chọn). Phải là phần tử đầu của [list]. */
    const val DEFAULT_ID = "wp_coral"

    val list: List<WallpaperPreset> = listOf(
        WallpaperPreset("wp_coral", R.string.wallpaper_preset_coral, R.drawable.wp_coral, R.drawable.wp_coral_thumb),
        WallpaperPreset("wp_twilight", R.string.wallpaper_preset_twilight, R.drawable.wp_twilight, R.drawable.wp_twilight_thumb),
        WallpaperPreset("wp_tropical", R.string.wallpaper_preset_tropical, R.drawable.wp_tropical, R.drawable.wp_tropical_thumb),
        WallpaperPreset("wp_ocean", R.string.wallpaper_preset_ocean, R.drawable.wp_ocean, R.drawable.wp_ocean_thumb),
        WallpaperPreset("wp_crystal", R.string.wallpaper_preset_crystal, R.drawable.wp_crystal, R.drawable.wp_crystal_thumb),
        WallpaperPreset("wp_glass", R.string.wallpaper_preset_glass, R.drawable.wp_glass, R.drawable.wp_glass_thumb),
        WallpaperPreset("wp_ice", R.string.wallpaper_preset_ice, R.drawable.wp_ice, R.drawable.wp_ice_thumb),
        WallpaperPreset("wp_lilac", R.string.wallpaper_preset_lilac, R.drawable.wp_lilac, R.drawable.wp_lilac_thumb),
        WallpaperPreset("wp_aurora", R.string.wallpaper_preset_aurora, R.drawable.wp_aurora, R.drawable.wp_aurora_thumb),
        WallpaperPreset("wp_forest", R.string.wallpaper_preset_forest, R.drawable.wp_forest, R.drawable.wp_forest_thumb)
    )

    /** 2026-12-28: các ảnh cài sẵn cũ đã bỏ; máy đã lưu id không còn trong [list] chuyển sang ảnh mặc định. */
    fun migrateId(id: String?): String? =
        if (id == null || of(id) != null) id else DEFAULT_ID

    /** Hình nền có id [id]; null nếu id lạ (bản cũ đã bỏ ảnh đó) hoặc null. */
    fun of(id: String?): WallpaperPreset? = id?.let { wanted -> list.firstOrNull { it.id == wanted } }

    /** Vị trí của [id] trong [list], -1 nếu không có. */
    fun indexOf(id: String?): Int = list.indexOfFirst { it.id == id }
}
