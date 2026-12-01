package gambi.global.os26launcher.domain.layout

/**
 * Thuật toán chèn 1 item vào 1 ô của 1 trang lưới (M7 Task 5 Step 5) — hàm THUẦN, không `android.*`, không DB.
 * Dùng chung cho đường ghi thật (`LayoutReconciler.moveItem`) và cập nhật lạc quan ở UI (`HomeViewModel`), để
 * hai nơi không bao giờ lệch nhau.
 *
 * **Quy tắc (PU, chủ dự án chốt 2026-12-01, thay luật "dồn sát cả đuôi" 2026-10-28):** chỉ dịch icon khi buộc phải dịch, dịch ít
 * nhất; khe trống là chỗ chặn dây chuyền. "Ô trống" = ô tự do (xem G2c dưới) không có icon.
 * - Item đang kéo ([movingItemId]) bị gỡ khỏi chỗ cũ (để lại 1 ô trống, KHÔNG dồn — M7 Task 1 Ruling 2) rồi đặt vào ô đích.
 * - Ô đích trống: chỉ item đó đổi chỗ.
 * - **R1 — ô đích có icon:** so ô trống gần nhất phía SAU (`f`) và phía TRƯỚC (`b`) ô đích, cùng trang. Phía sau gần hơn hoặc bằng
 *   (hoặc chỉ có phía sau): icon từ ô đích tới trước `f` dịch +1 ô. Phía trước gần hơn hẳn (hoặc chỉ có phía trước): icon từ sau `b` tới
 *   ô đích lùi 1 ô. Mọi icon khác đứng yên, khe khác giữ nguyên. Kéo trong cùng trang: ô cũ của item là một ô trống như mọi ô khác.
 * - **R2 — trang kín (không còn ô trống):** icon từ ô đích tới cuối trang dịch +1, icon cuối tràn vào ô tự do đầu tiên của trang kế theo
 *   R1 chỉ chiều sau (lặp nếu trang kế cũng kín); hết trang thì tạo trang mới ở cuối ([Plan.newPages]). Không bao giờ xếp lại cả trang,
 *   không bao giờ đẩy ngược về trang trước. Xem [chainInsert].
 * - Kéo về đúng ô đang đứng: không đổi gì ([Plan.placements] rỗng). Kéo về ô cũ đã trống: chỉ item đó đổi chỗ,
 *   các item từng bị đẩy trước đó KHÔNG tự về lại (hành vi chốt, để lại khe trống).
 *
 * **G2c — item nhiều ô (widget):** xem [PageGeometry]. "Ô trống", "dịch 1 ô" và "thứ tự đọc" ở trên được hiểu trên dãy ô tự do S (ô
 * không bị widget phủ); widget không bao giờ bị dịch bởi chèn icon. Ô đích bị widget phủ được đổi thành ô tự do đầu tiên có
 * chỉ số đọc lớn hơn ([PageGeometry.resolveInsertSeq]). Trang không có widget thì S là mọi ô và kết quả y hệt trước G2c.
 *
 * **FX3 (B3) — dữ liệu lệch:** hàm này chạy trên luồng chính (`HomeViewModel`, `HomeDragState`) nên không được ném lỗi vì dữ liệu
 * DB lệch. (1) Item có ô ngoài `0 until columns` x `0 until rows` (`ensureFitsGrid` chữa lúc khởi động, không phải ở đây) hoặc nằm trong
 * ô bị widget phủ bị BỎ QUA: không chiếm ô, không bị dịch. (2) Hai icon trùng một ô: chỉ đẩy chiều sau, phần tràn có thể nhiều hơn 1
 * icon và cả khối đi sang trang kế theo đúng thứ tự ([chainInsert]).
 */
object GridInsertPlanner {

    /** [spanX]/[spanY] > 1 nghĩa là widget (G2c); mặc định 1x1 nên nơi gọi cũ không phải đổi. */
    data class Slot(
        val itemId: Long,
        val x: Int,
        val y: Int,
        val spanX: Int = 1,
        val spanY: Int = 1
    )

    /** Ảnh chụp nội dung 1 trang, theo thứ tự `rank` của trang trong danh sách truyền vào [plan]. */
    data class PageSlots(val pageId: Long, val slots: List<Slot>)

    /** Vị trí CUỐI của 1 item. [pageIndex] = chỉ số trong `pages`; `pages.size + k` là trang mới thứ k (từ 0). */
    data class Placement(val itemId: Long, val pageIndex: Int, val x: Int, val y: Int)

    /** [placements] chỉ gồm item THỰC SỰ đổi chỗ (so với ảnh chụp đầu vào). Item không có trong `pages` (kéo từ dock) luôn có mặt. */
    data class Plan(
        val placements: List<Placement>,
        val newPages: Int,
        /** G2c: true = từ chối (widget chồng widget khác hoặc lớn hơn lưới); [placements] rỗng, người gọi không ghi gì và đưa item về chỗ cũ. */
        val rejected: Boolean = false
    )

    /**
     * [movingSpanX]/[movingSpanY] > 1 hoặc slot của item đang kéo có span > 1: item đang kéo là widget (G2c), xem [planWidget].
     * Item kéo từ trang tự có span qua slot của nó trong [pages]; item đến từ dock/thư mục không có slot nên người gọi truyền span.
     */
    fun plan(
        pages: List<PageSlots>,
        movingItemId: Long,
        targetPageIndex: Int,
        targetX: Int,
        targetY: Int,
        columns: Int,
        rows: Int,
        movingSpanX: Int = 1,
        movingSpanY: Int = 1
    ): Plan {
        require(targetPageIndex in pages.indices) { "targetPageIndex $targetPageIndex ngoài khoảng 0 until ${pages.size}" }
        val own =
            pages.firstNotNullOfOrNull { p -> p.slots.firstOrNull { it.itemId == movingItemId } }
        val spanX = maxOf(movingSpanX, own?.spanX ?: 1)
        val spanY = maxOf(movingSpanY, own?.spanY ?: 1)
        if (spanX > 1 || spanY > 1) return planWidget(
            pages,
            movingItemId,
            targetPageIndex,
            targetX,
            targetY,
            columns,
            rows,
            spanX,
            spanY
        )

        val original = HashMap<Long, Triple<Int, Int, Int>>()
        pages.forEachIndexed { pi, page ->
            page.slots.forEach {
                original[it.itemId] = Triple(pi, it.x, it.y)
            }
        }

        val working =
            pages.map { page -> page.slots.filter { it.itemId != movingItemId }.toMutableList() }
                .toMutableList()
        val result = LinkedHashMap<Long, Placement>()

        // PU R1: trang đích đẩy về ô trống gần nhất (cả hai phía). R2: phần tràn vào đầu trang kế, chỉ chiều sau, lặp tới khi hết tràn.
        var pageIndex = targetPageIndex
        var targetIndex = targetY * columns + targetX
        var newPages = 0
        var carry = listOf(Slot(movingItemId, targetX, targetY))
        var bothWays = true
        while (carry.isNotEmpty()) {
            if (pageIndex == working.size) {
                working.add(mutableListOf())
                newPages++
            }
            val inPage = working[pageIndex]
            val free = PageGeometry.freeIndices(inPage, columns, rows)
            val k = PageGeometry.resolveInsertSeq(free, targetIndex)
            // k < 0: trang bị widget phủ kín, không có chỗ cho icon (ca biên; widget <= 4x2 trên lưới >= 4x5 không gây ra): sang trang kế.
            if (k >= 0) carry = chainInsert(inPage, pageIndex, free, k, carry, bothWays, columns, rows, result)
            pageIndex++
            targetIndex = 0
            bothWays = false
        }

        // Item đang kéo đứng đầu (như trước PU), phần còn lại theo trang rồi thứ tự đọc.
        val changed = result.values
            .filter { original[it.itemId] != Triple(it.pageIndex, it.x, it.y) }
            .sortedBy { if (it.itemId == movingItemId) 0 else 1 }
        return Plan(changed, newPages)
    }

    /**
     * PU — chèn [carry] (có thứ tự) vào vị trí [k] của dãy ô tự do [free] của [inPage] (trang [pageIndex]) theo dây chuyền; trả phần tràn
     * khỏi trang (rỗng, hoặc đúng 1 icon khi trang kín). "Ô trống" = ô của [free] không có icon.
     * - Chiều sau (R1 / R2): `carry[0]` vào `free[k]`; icon đang ở đó cùng phần còn lại của [carry] dời sang ô kế, cứ thế tới khi ô trống
     *   hút hết dây chuyền hoặc hết trang (phần còn lại là tràn).
     * - [bothWays] (R1, chỉ cho item đang thả, [carry] đúng 1 phần tử): ô đích có icon thì so ô trống gần nhất phía sau `f` và phía trước
     *   `b`; phía trước gần hơn hẳn (`k - b < f - k`, hoặc không có `f`) thì icon ở `free[b+1..k]` lùi 1 ô. Bằng nhau: chiều sau.
     * - FX3: icon ngoài lưới hoặc trong ô bị widget phủ bị bỏ qua (đứng yên). Trang có hai icon trùng một ô thì chỉ đẩy chiều sau (chiều
     *   trước không chắc đủ chỗ); icon trùng ô cũng dời theo dây chuyền nên tràn có thể nhiều hơn 1.
     */
    private fun chainInsert(
        inPage: MutableList<Slot>,
        pageIndex: Int,
        free: IntArray,
        k: Int,
        carry: List<Slot>,
        bothWays: Boolean,
        columns: Int,
        rows: Int,
        result: MutableMap<Long, Placement>
    ): List<Slot> {
        val n = free.size
        val occ = Array(n) { ArrayList<Slot>(1) }
        val indexed = HashSet<Long>()
        for (s in inPage) {
            if (PageGeometry.isWidget(s) || !isInside(s, columns, rows)) continue
            val seq = PageGeometry.seqOf(free, s.y * columns + s.x)
            if (seq < 0) continue
            occ[seq].add(s)
            indexed.add(s.itemId)
        }
        for (cell in occ) cell.sortBy { it.itemId }

        val backward = bothWays && carry.size == 1 && occ[k].isNotEmpty() && occ.none { it.size > 1 } && run {
            val f = (k + 1 until n).firstOrNull { occ[it].isEmpty() }
            val b = (k - 1 downTo 0).firstOrNull { occ[it].isEmpty() }
            b != null && (f == null || k - b < f - k)
        }
        var rest: List<Slot>
        if (backward) {
            rest = occ[k].toList()
            occ[k] = arrayListOf(carry[0])
            var s = k - 1
            while (rest.isNotEmpty() && s >= 0) { // luôn gặp ô trống b trước khi s < 0
                val next = rest.drop(1) + occ[s]
                occ[s] = arrayListOf(rest[0])
                rest = next
                s--
            }
        } else {
            rest = carry
            var s = k
            while (rest.isNotEmpty() && s < n) {
                val next = rest.drop(1) + occ[s]
                occ[s] = arrayListOf(rest[0])
                rest = next
                s++
            }
        }

        inPage.removeAll { it.itemId in indexed }
        occ.forEachIndexed { seq, cell ->
            val r = free[seq]
            for (slot in cell) {
                inPage.add(Slot(slot.itemId, r % columns, r / columns))
                result[slot.itemId] = Placement(slot.itemId, pageIndex, r % columns, r / columns)
            }
        }
        return rest
    }

    /**
     * G2c Task 2 — thả widget [spanX] x [spanY] xuống neo ([targetX], [targetY]) của trang [targetPageIndex].
     * - Neo bị kẹp vào `[0, columns - spanX] x [0, rows - spanY]`. Widget lớn hơn lưới: từ chối ([Plan.rejected]).
     * - WS (2026-11-25): hình chữ nhật chồng đúng MỘT widget khác và widget đang kéo ở cùng trang: đổi chỗ ([planSwap]); widget kia cũng
     *   có trong [Plan.placements]. Chồng nhiều widget, widget kéo từ trang khác / widget mới, hoặc đổi chỗ không vừa: từ chối.
     * - Hình chữ nhật không phủ icon nào: chỉ đặt widget, không icon nào đổi chỗ.
     * - Phủ >= 1 icon (đổi chỗ: phủ bởi widget kéo HOẶC widget bị đổi; "neo" = neo nhỏ hơn trong hai neo mới):
     *   ĐUÔI (mọi icon có chỉ số đọc >= chỉ số đọc của neo, kể cả icon bị phủ) xếp sát nhau theo thứ tự đọc vào
     *   các ô tự do (sau khi có widget mới) từ ô tự do đầu tiên có chỉ số đọc >= neo — luật "dồn sát đuôi" (PU chỉ đổi luật chèn icon, widget giữ luật này).
     *   Icon vượt hết ô tự do của trang (có thể nhiều) thành một KHỐI có thứ tự sang trang kế ([insertBlock], lặp, tạo trang nếu cần).
     */
    private fun planWidget(
        pages: List<PageSlots>,
        movingItemId: Long,
        targetPageIndex: Int,
        targetX: Int,
        targetY: Int,
        columns: Int,
        rows: Int,
        spanX: Int,
        spanY: Int
    ): Plan {
        val rejected = Plan(emptyList(), 0, rejected = true)
        if (spanX > columns || spanY > rows) return rejected

        val original = HashMap<Long, Triple<Int, Int, Int>>()
        pages.forEachIndexed { pi, page ->
            page.slots.forEach {
                original[it.itemId] = Triple(pi, it.x, it.y)
            }
        }
        val working =
            pages.map { page -> page.slots.filter { it.itemId != movingItemId }.toMutableList() }
                .toMutableList()
        val result = LinkedHashMap<Long, Placement>()
        var newPages = 0

        val tx = targetX.coerceIn(0, columns - spanX)
        val ty = targetY.coerceIn(0, rows - spanY)
        val inPage = working[targetPageIndex]
        val overlapped = inPage.filter { PageGeometry.isWidget(it) && overlaps(it, tx, ty, spanX, spanY) }
        // WS: chồng đúng một widget W và item đang kéo ở cùng trang: đổi chỗ (W về neo cũ của item kéo), xem [planSwap]. Còn lại từ chối.
        val swap = if (overlapped.isEmpty()) {
            null
        } else {
            val own = pages[targetPageIndex].slots.firstOrNull { it.itemId == movingItemId }
            (if (overlapped.size == 1 && own != null) planSwap(inPage, overlapped[0], own, tx, ty, spanX, spanY, columns, rows) else null)
                ?: return rejected
        }
        val ax = swap?.first ?: tx
        val ay = swap?.second ?: ty
        val swapped: Slot? = swap?.third

        val anchorIndex = minOf(ay * columns + ax, swapped?.let { it.y * columns + it.x } ?: Int.MAX_VALUE)
        val icons = inPage.filter { !PageGeometry.isWidget(it) && isInside(it, columns, rows) }
        val displaced = icons.any {
            (it.x in ax until ax + spanX && it.y in ay until ay + spanY) ||
                (swapped != null && it.x in swapped.x until swapped.x + swapped.spanX && it.y in swapped.y until swapped.y + swapped.spanY)
        }
        inPage.add(Slot(movingItemId, ax, ay, spanX, spanY))
        result[movingItemId] = Placement(movingItemId, targetPageIndex, ax, ay)
        if (swapped != null) {
            inPage.removeAll { it.itemId == swapped.itemId }
            inPage.add(swapped)
            result[swapped.itemId] = Placement(swapped.itemId, targetPageIndex, swapped.x, swapped.y)
        }

        var block: List<Slot> = emptyList()
        if (displaced) {
            val tail = icons.filter { it.y * columns + it.x >= anchorIndex }
                .sortedBy { it.y * columns + it.x }
            inPage.removeAll(tail)
            val free = PageGeometry.freeIndices(inPage, columns, rows)
            val k0 = PageGeometry.lowerBound(free, anchorIndex)
            val overflow = ArrayList<Slot>()
            tail.forEachIndexed { i, slot ->
                if (k0 + i < free.size) {
                    val r = free[k0 + i]
                    inPage.add(Slot(slot.itemId, r % columns, r / columns))
                    result[slot.itemId] =
                        Placement(slot.itemId, targetPageIndex, r % columns, r / columns)
                } else {
                    overflow.add(slot)
                }
            }
            block = overflow
        }

        var pageIndex = targetPageIndex
        while (block.isNotEmpty()) {
            pageIndex++
            if (pageIndex == working.size) {
                working.add(mutableListOf())
                newPages++
            }
            block = insertBlock(working[pageIndex], pageIndex, block, columns, rows, result)
        }

        val changed =
            result.values.filter { original[it.itemId] != Triple(it.pageIndex, it.x, it.y) }
        return Plan(changed, newPages)
    }

    /**
     * WS — đổi chỗ widget: item kéo (chỗ cũ [own], cỡ [spanX] x [spanY]) đè lên đúng một widget [other] của [inPage] (đã gỡ item kéo).
     * [other] về neo cũ của item kéo; neo mới của item kéo thử lần lượt (a) neo đích ([ax], [ay]), (b) neo của [other] (lấy đúng chỗ nó).
     * Trả (neo x, neo y, [other] ở chỗ mới) của lựa chọn đầu tiên hợp lệ: [other] mới vừa lưới, không chồng item kéo mới, không chồng widget
     * khác; item kéo mới chỉ chồng [other] (ở chỗ cũ). null = không đổi chỗ được (người gọi từ chối).
     */
    private fun planSwap(
        inPage: List<Slot>,
        other: Slot,
        own: Slot,
        ax: Int,
        ay: Int,
        spanX: Int,
        spanY: Int,
        columns: Int,
        rows: Int
    ): Triple<Int, Int, Slot>? {
        val moved = Slot(other.itemId, own.x, own.y, other.spanX, other.spanY)
        if (moved.x < 0 || moved.y < 0 || moved.x + moved.spanX > columns || moved.y + moved.spanY > rows) return null
        val rest = inPage.filter { PageGeometry.isWidget(it) && it.itemId != other.itemId }
        if (rest.any { overlaps(it, moved.x, moved.y, moved.spanX, moved.spanY) }) return null
        val candidates = listOf(ax to ay, other.x.coerceIn(0, columns - spanX) to other.y.coerceIn(0, rows - spanY))
        for ((cx, cy) in candidates) {
            if (overlaps(moved, cx, cy, spanX, spanY)) continue
            if (rest.any { overlaps(it, cx, cy, spanX, spanY) }) continue
            return Triple(cx, cy, moved)
        }
        return null
    }

    /** Hình chữ nhật của [slot] chồng hình chữ nhật [spanX] x [spanY] neo ([x], [y]). */
    private fun overlaps(slot: Slot, x: Int, y: Int, spanX: Int, spanY: Int): Boolean =
        x < slot.x + slot.spanX && slot.x < x + spanX && y < slot.y + slot.spanY && slot.y < y + spanY

    /**
     * FX3 (B3): ô của [slot] nằm trong lưới [columns] x [rows]. Chỉ số đọc `y * columns + x` của item có `x >= columns` trùng
     * với ô của hàng kế (nhập nhằng), `y >= rows` vượt `columns * rows`; cả hai bị bỏ qua thay vì làm sai kế hoạch.
     */
    private fun isInside(slot: Slot, columns: Int, rows: Int): Boolean =
        slot.x in 0 until columns && slot.y in 0 until rows

    /**
     * Chỉ [planWidget] dùng (PU giữ nguyên luật widget; icon tràn đi [chainInsert]).
     * Chèn KHỐI icon [block] (có thứ tự) vào đầu dãy ô tự do của [inPage] (trang [pageIndex]): nếu có icon đứng trong các ô được block chiếm thì block rồi
     * MỌI icon của trang xếp sát nhau từ ô tự do đầu tiên, ngược lại chỉ đặt block. Trả phần vượt hết ô tự do (rỗng nếu vừa).
     */
    private fun insertBlock(
        inPage: MutableList<Slot>,
        pageIndex: Int,
        block: List<Slot>,
        columns: Int,
        rows: Int,
        result: MutableMap<Long, Placement>
    ): List<Slot> {
        val free = PageGeometry.freeIndices(inPage, columns, rows)
        val icons = inPage.filter { !PageGeometry.isWidget(it) && isInside(it, columns, rows) }
        val claimed = (0 until minOf(block.size, free.size)).map { free[it] }.toHashSet()
        val occupied = icons.any { it.y * columns + it.x in claimed }
        val assign = if (occupied) block + icons.sortedBy { it.y * columns + it.x } else block
        if (occupied) inPage.removeAll(icons)
        val overflow = ArrayList<Slot>()
        assign.forEachIndexed { i, slot ->
            if (i < free.size) {
                val r = free[i]
                inPage.add(Slot(slot.itemId, r % columns, r / columns))
                result[slot.itemId] = Placement(slot.itemId, pageIndex, r % columns, r / columns)
            } else {
                overflow.add(slot)
            }
        }
        return overflow
    }
}
