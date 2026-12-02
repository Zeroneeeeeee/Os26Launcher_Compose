package gambi.global.os26launcher.domain.layout

/**
 * ST4 (2026-12-02) — phép xếp tự chảy của Today View (chuyển từ `todaySlots` / `TodayWidgetsStore.firstHalfGap` để có test). Widget theo thứ tự
 * danh sách: 2 × 2 lấp nửa trái rồi nửa phải của một hàng; 4 × 2 chiếm cả hàng, gặp hàng chỉ có nửa trái thì xuống hàng (nửa phải bỏ trống);
 * 4 × 4 ([Item.tall]) như 4 × 2 nhưng cao 2 khối + khe dọc và đẩy hàng kế xuống 2 bậc.
 */
object TodayFlowPlanner {

    /** [tall] = 4 × 4 (luôn kèm [wide]). */
    data class Item(val wide: Boolean, val tall: Boolean = false)

    data class Slot(val left: Int, val top: Int, val width: Int, val height: Int)

    /**
     * Khung của từng widget theo thứ tự [items]. [left] / [top]: góc lưới; [halfW]: bề rộng nửa hàng (2 × 2); [gapX]: khe giữa 2 nửa (cả hàng =
     * 2 × [halfW] + [gapX]); [blockH]: chiều cao một khối (2 × 2, 4 × 2); [gapY]: khe giữa 2 hàng.
     */
    fun slots(items: List<Item>, left: Int, top: Int, halfW: Int, gapX: Int, blockH: Int, gapY: Int): List<Slot> {
        val step = blockH + gapY
        val full = 2 * halfW + gapX
        var row = 0
        var leftUsed = false
        return items.map { w ->
            if (w.wide || w.tall) {
                if (leftUsed) {
                    row++
                    leftUsed = false
                }
                val rows = if (w.tall) 2 else 1
                Slot(left, top + row * step, full, rows * blockH + (rows - 1) * gapY).also { row += rows }
            } else if (!leftUsed) {
                leftUsed = true
                Slot(left, top + row * step, halfW, blockH)
            } else {
                leftUsed = false
                Slot(left + halfW + gapX, top + row++ * step, halfW, blockH)
            }
        }
    }

    /**
     * Chủ dự án 2026-11-30: widget 2 × 2 mới lấp NỬA TRỐNG đầu tiên thay vì luôn thêm vào cuối. Trả chỉ số chen ngay sau widget 2 × 2 đứng một mình
     * bên trái của hàng có nửa phải trống đầu tiên (hàng đó kết thúc vì gặp 4 × 2 / 4 × 4); không có thì cuối danh sách.
     */
    fun firstHalfGap(items: List<Item>): Int {
        var leftUsed = false
        items.forEachIndexed { i, w ->
            if (w.wide || w.tall) {
                if (leftUsed) return i
            } else {
                leftUsed = !leftUsed
            }
        }
        return items.size
    }
}
