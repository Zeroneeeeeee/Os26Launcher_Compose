package gambi.global.os26launcher.domain.layout

/**
 * ST4 (2026-12-02) — khung THẺ của một widget trong vùng ô của nó (px, gốc ở góc trên trái vùng ô). Thay cho `widgetCardFrame` / `stackCardFrame`
 * của PW và SA (C1, R2): mọi widget (tự vẽ, widget app, ngăn xếp) dùng chung phép này.
 *
 * Cỡ kiểu iOS ([isCardSize]: 2 × 2, 4 × 2, 4 × 4): thẻ 2 × 2 luôn VUÔNG cạnh `side`; 4 × 2 rộng 2 thẻ vuông + khe cột, cao như 2 × 2; 4 × 4 rộng
 * như 4 × 2, cao từ đỉnh thẻ vuông trên tới đáy thẻ vuông của 2 hàng dưới (= đơn vị dọc + khe hàng + `side`). Lưới app không đổi: một hàng icon
 * thường cao hơn một cột (có nhãn tên app) nên đơn vị 2 hàng cao hơn rộng → thẻ neo TRÊN, phần thừa ở đáy; tắt nhãn thì đơn vị rộng hơn cao → thẻ
 * vuông theo chiều cao, căn giữa ngang. Cỡ khác (chỉ widget app có): cả vùng ô.
 */
object WidgetCardFrame {

    data class Frame(val left: Int, val top: Int, val width: Int, val height: Int) {
        val right: Int get() = left + width
        val bottom: Int get() = top + height
    }

    /** Cỡ có thẻ vuông kiểu iOS. */
    fun isCardSize(spanX: Int, spanY: Int): Boolean = (spanX == 2 && spanY == 2) || (spanX == 4 && (spanY == 2 || spanY == 4))

    /** [widthPx] × [heightPx]: vùng ô; [gapXPx] / [gapYPx]: khe giữa 2 cột / 2 hàng của lưới đang vẽ. */
    fun of(widthPx: Int, heightPx: Int, spanX: Int, spanY: Int, gapXPx: Int, gapYPx: Int): Frame {
        val w = widthPx.coerceAtLeast(0)
        val h = heightPx.coerceAtLeast(0)
        if (!isCardSize(spanX, spanY)) return Frame(0, 0, w, h)
        val wide = spanX == 4
        val tall = spanY == 4
        val unitW = (if (wide) (w - gapXPx) / 2 else w).coerceAtLeast(0)
        val unitH = (if (tall) (h - gapYPx) / 2 else h).coerceAtLeast(0)
        val side = minOf(unitW, unitH)
        val cardW = (if (wide) 2 * side + gapXPx else side).coerceIn(0, w)
        val cardH = (if (tall) unitH + gapYPx + side else side).coerceIn(0, h)
        return Frame(((w - cardW) / 2).coerceAtLeast(0), 0, cardW, cardH)
    }
}
