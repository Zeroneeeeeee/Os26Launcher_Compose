package gambi.global.os26launcher.core.designsystem.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import gambi.global.os26launcher.R

/**
 * Kiểu chữ DS cho Compose, đủ 11 kiểu của `res/values/ds_type.xml` (`TextAppearance.Os26.Ds.*`): cỡ, độ đậm, line height lấy đúng
 * từ file đó (XML vẫn là nguồn; đổi số ở đó thì sửa cả ở đây). Không đặt màu: nơi dùng tự chọn token `ds_text_*`.
 *
 * - Họ font khai đủ 4 độ đậm và mỗi kiểu ghi `fontWeight`, để "Chữ đậm" của hệ thống làm đậm mọi chữ như iOS (JC, JD D7).
 * - JD F7: dùng line height của Figma (cột lineHeight trong `ds_type.xml`), căn giữa dòng, không đệm font. Các màn XML hiện tại
 *   không áp line height này (JC đo: phụ đề 1.1 cách 51 px thay vì 43 px), nên màn Compose sẽ gọn hơn màn XML: đó là chủ ý.
 */
object DsTextStyles {

    /** Font giao diện app (JC, JD): màn Cài đặt, Onboarding và mặc định của [LocalDsFontFamily]. */
    val BeVietnamProFamily = FontFamily(
        Font(R.font.be_vietnam_pro_light, FontWeight.Light),
        Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
        Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
        Font(R.font.be_vietnam_pro_bold, FontWeight.Bold)
    )

    /**
     * WC W7 + UF U1 (chủ dự án 2026-12-02 / 12-03): SF Pro Display, font của nhãn icon, widget tự vẽ và mọi chữ phía launcher (Home, Today, Thư viện,
     * Spotlight, bảng chọn, sheet, Trung tâm điều khiển). Chữ không Latin rơi về font hệ thống. (Trước UF nằm ở `ui/widget/WidgetText.kt`.)
     */
    val SfProDisplayFamily = FontFamily(
        Font(R.font.sf_pro_display_light, FontWeight.Light),
        Font(R.font.sf_pro_display_regular, FontWeight.Normal),
        Font(R.font.sf_pro_display_medium, FontWeight.Medium),
        Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
        Font(R.font.sf_pro_display_bold, FontWeight.Bold)
    )

    private val family = BeVietnamProFamily

    private val lineStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

    private fun style(weight: FontWeight, size: TextUnit, lineHeight: TextUnit) = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lineHeight,
        letterSpacing = 0.sp,
        lineHeightStyle = lineStyle
    )

    private val baseHeadingLarge = style(FontWeight.Bold, 26.sp, 34.sp)
    private val baseTitle = style(FontWeight.Bold, 20.sp, 24.sp)
    private val baseCard = style(FontWeight.Bold, 16.sp, 19.sp)
    private val baseBody = style(FontWeight.Normal, 14.sp, 17.sp)
    private val baseBodyStrong = style(FontWeight.SemiBold, 14.sp, 17.sp)
    private val baseValue = style(FontWeight.Normal, 13.sp, 16.sp)
    private val baseCaption = style(FontWeight.Normal, 12.sp, 14.sp)
    private val baseCaptionSmall = style(FontWeight.Normal, 11.sp, 13.sp)
    private val baseBadge = style(FontWeight.SemiBold, 11.sp, 13.sp)
    private val baseDisplay = style(FontWeight.Light, 40.sp, 40.sp)
    private val baseSectionHeader = style(FontWeight.SemiBold, 14.sp, 17.sp)

    /** UF U1: kiểu [base] với họ font của màn đang vẽ ([LocalDsFontFamily]); cỡ / độ đậm / line height giữ nguyên. */
    @Composable
    @ReadOnlyComposable
    private fun themed(base: TextStyle): TextStyle {
        val font = LocalDsFontFamily.current
        return if (font === family) base else base.copy(fontFamily = font)
    }

    // UF U1 (chủ dự án 2026-12-03): mỗi kiểu đọc font theo màn (phía launcher = SF Pro Display, Cài đặt / Onboarding = Be Vietnam Pro).
    val headingLarge: TextStyle @Composable @ReadOnlyComposable get() = themed(baseHeadingLarge)
    val title: TextStyle @Composable @ReadOnlyComposable get() = themed(baseTitle)
    val card: TextStyle @Composable @ReadOnlyComposable get() = themed(baseCard)
    val body: TextStyle @Composable @ReadOnlyComposable get() = themed(baseBody)
    val bodyStrong: TextStyle @Composable @ReadOnlyComposable get() = themed(baseBodyStrong)
    val value: TextStyle @Composable @ReadOnlyComposable get() = themed(baseValue)
    val caption: TextStyle @Composable @ReadOnlyComposable get() = themed(baseCaption)
    val captionSmall: TextStyle @Composable @ReadOnlyComposable get() = themed(baseCaptionSmall)
    val badge: TextStyle @Composable @ReadOnlyComposable get() = themed(baseBadge)
    val display: TextStyle @Composable @ReadOnlyComposable get() = themed(baseDisplay)
    val sectionHeader: TextStyle @Composable @ReadOnlyComposable get() = themed(baseSectionHeader)
}

/**
 * UF U1 (chủ dự án 2026-12-03: chữ phía launcher đồng nhất một font như nhãn app) — họ font chữ của màn đang vẽ. Mặc định Be Vietnam Pro (màn Cài
 * đặt, Onboarding); gốc các màn launcher (`HomeActivity`, bảng Trung tâm điều khiển, màn sửa ô CC) cung cấp [DsTextStyles.SfProDisplayFamily].
 * [DsTextStyles] và chữ tự dựng `TextStyle(...)` phía launcher đều đọc local này, nên thành phần dùng chung (hộp thoại, sheet, ô tìm, hàng) theo màn.
 */
val LocalDsFontFamily = staticCompositionLocalOf { DsTextStyles.BeVietnamProFamily }
