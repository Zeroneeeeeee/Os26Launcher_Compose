package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.layout.GridInsertPlanner.PageSlots
import gambi.global.os26launcher.domain.layout.GridInsertPlanner.Placement
import gambi.global.os26launcher.domain.layout.GridInsertPlanner.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridInsertPlannerTest {

    private fun slot(id: Long, x: Int, y: Int, spanX: Int = 1, spanY: Int = 1) = Slot(id, x, y, spanX, spanY)

    private fun page(id: Long, vararg slots: Slot) = PageSlots(id, slots.toList())

    /** Page full of ids 1..8 in reading order on a 4x2 grid. */
    private fun fullPage4x2(id: Long = 100L) =
        PageSlots(id, (0 until 8).map { slot((it + 1).toLong(), it % 4, it / 4) })

    @Test
    fun `empty target moves only the dragged item`() {
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 1, 0)))
        val plan = GridInsertPlanner.plan(pages, 1, 0, 2, 1, columns = 4, rows = 2)
        assertEquals(listOf(Placement(1, 0, 2, 1)), plan.placements)
        assertEquals(0, plan.newPages)
        assertFalse(plan.rejected)
    }

    @Test
    fun `occupied target pushes the run forward into the nearest gap`() {
        // PU R1: no gap before (1,0); the gap at (3,0) absorbs the push and item 4 at (0,1) stays.
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 1, 0), slot(3, 2, 0), slot(4, 0, 1)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 1, 0, columns = 4, rows = 2)
        assertEquals(
            listOf(Placement(9, 0, 1, 0), Placement(2, 0, 2, 0), Placement(3, 0, 3, 0)),
            plan.placements
        )
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `equal distance to gaps before and after pushes forward`() {
        // PU R1: gaps at (1,0) and (3,0) are both one cell from (2,0); ties go forward.
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 2, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 2, 0, columns = 4, rows = 2)
        assertEquals(listOf(Placement(9, 0, 2, 0), Placement(2, 0, 3, 0)), plan.placements)
    }

    @Test
    fun `moving within the page onto an occupied cell pushes toward the vacated cell`() {
        // PU R1: the dragged item's old cell (2,0) is the nearest gap after (0,0), no gap before it.
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 1, 0), slot(3, 2, 0)))
        val plan = GridInsertPlanner.plan(pages, 3, 0, 0, 0, columns = 4, rows = 2)
        assertEquals(
            listOf(Placement(3, 0, 0, 0), Placement(1, 0, 1, 0), Placement(2, 0, 2, 0)),
            plan.placements
        )
    }

    @Test
    fun `drop on own cell yields no placements`() {
        val pages = listOf(page(100, slot(1, 1, 0), slot(2, 2, 0)))
        val plan = GridInsertPlanner.plan(pages, 1, 0, 1, 0, columns = 4, rows = 2)
        assertTrue(plan.placements.isEmpty())
        assertEquals(0, plan.newPages)
        assertFalse(plan.rejected)
    }

    @Test
    fun `full page overflows into the head of the next existing page`() {
        // PU R2: page 0 has no gap; item 8 overflows to (0,0) of page 1 and pushes 20 into the gap at (1,0).
        val pages = listOf(fullPage4x2(100), page(101, slot(20, 0, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 0, 0, columns = 4, rows = 2)
        val expected = listOf(Placement(9, 0, 0, 0)) +
                (1..7).map { Placement(it.toLong(), 0, it % 4, it / 4) } +
                listOf(Placement(8, 1, 0, 0), Placement(20, 1, 1, 0))
        assertEquals(expected, plan.placements)
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `overflow past the last page creates a new page`() {
        val plan = GridInsertPlanner.plan(listOf(fullPage4x2()), 9, 0, 3, 1, columns = 4, rows = 2)
        assertEquals(listOf(Placement(9, 0, 3, 1), Placement(8, 1, 0, 0)), plan.placements)
        assertEquals(1, plan.newPages)
    }

    @Test
    fun `target covered by a widget resolves to the next free cell`() {
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2), slot(1, 2, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 0, 0, columns = 4, rows = 2)
        assertEquals(listOf(Placement(9, 0, 2, 0), Placement(1, 0, 3, 0)), plan.placements)
    }

    @Test
    fun `items outside the grid are ignored and never treated as occupants`() {
        // Item 1 at x=4 has reading index 4, the same as (0,1), but is outside 0 until columns (FX3).
        val pages = listOf(page(100, slot(1, 4, 0), slot(2, 1, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 0, 1, columns = 4, rows = 2)
        assertEquals(listOf(Placement(9, 0, 0, 1)), plan.placements)
    }

    @Test
    fun `overflow of more than one item moves as a block to a new page`() {
        // Item 10 shares a cell with item 8, so the page holds 9 items on 8 cells (FX3).
        val pages = listOf(PageSlots(100, fullPage4x2().slots + slot(10, 3, 1)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 2, 1, columns = 4, rows = 2)
        assertEquals(
            listOf(
                Placement(9, 0, 2, 1),
                Placement(7, 0, 3, 1),
                Placement(8, 1, 0, 0),
                Placement(10, 1, 1, 0)
            ),
            plan.placements
        )
        assertEquals(1, plan.newPages)
    }

    @Test
    fun `widget overlapping another widget is rejected`() {
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 1, 1, columns = 4, rows = 4, movingSpanX = 2, movingSpanY = 2)
        assertTrue(plan.rejected)
        assertTrue(plan.placements.isEmpty())
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `widget larger than the grid is rejected`() {
        val pages = listOf(page(100))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 4, movingSpanX = 5, movingSpanY = 1)
        assertTrue(plan.rejected)
        assertTrue(plan.placements.isEmpty())
    }

    @Test
    fun `widget anchor is clamped into the grid and displaces nothing on free cells`() {
        val pages = listOf(page(100, slot(1, 0, 0)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 3, 3, columns = 4, rows = 4, movingSpanX = 2, movingSpanY = 2)
        assertEquals(listOf(Placement(60, 0, 2, 2)), plan.placements)
        assertFalse(plan.rejected)
    }

    @Test
    fun `widget covering icons packs the tail into free cells after the anchor`() {
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 1, 0), slot(3, 2, 0), slot(4, 3, 0)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 1, 0, columns = 4, rows = 2, movingSpanX = 2, movingSpanY = 1)
        assertEquals(
            listOf(
                Placement(60, 0, 1, 0),
                Placement(2, 0, 3, 0),
                Placement(3, 0, 0, 1),
                Placement(4, 0, 1, 1)
            ),
            plan.placements
        )
        assertEquals(0, plan.newPages)
    }

    // ---- WS: đổi chỗ widget ----

    @Test
    fun `widget dropped onto one widget on the same page swaps places`() {
        // 4x4: W 2x2 ở (0,0), D 2x2 ở (2,2); kéo D lên (0,0): D vào (0,0), W về (2,2).
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2), slot(60, 2, 2, 2, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 4)
        assertFalse(plan.rejected)
        assertEquals(listOf(Placement(60, 0, 0, 0), Placement(50, 0, 2, 2)), plan.placements)
    }

    @Test
    fun `swap falls back to the other widget anchor when the target would overlap its new spot`() {
        // 4x4: W 4x2 ở (0,0), D 4x2 ở (0,2); kéo D lên 1 hàng (0,1): W ở (0,2) sẽ chồng D ở (0,1) -> D lấy đúng neo của W (0,0).
        val pages = listOf(page(100, slot(50, 0, 0, 4, 2), slot(60, 0, 2, 4, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 1, columns = 4, rows = 4)
        assertFalse(plan.rejected)
        assertEquals(listOf(Placement(60, 0, 0, 0), Placement(50, 0, 0, 2)), plan.placements)
    }

    @Test
    fun `swap is rejected when the other widget does not fit at the old spot`() {
        // 4x3: W 4x1 ở (0,0), D 2x2 ở (2,1); W (rộng 4) không vừa neo (2,1).
        val pages = listOf(page(100, slot(50, 0, 0, 4, 1), slot(60, 2, 1, 2, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 3)
        assertTrue(plan.rejected)
        assertTrue(plan.placements.isEmpty())
    }

    @Test
    fun `widget overlapping two widgets is rejected`() {
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2), slot(51, 2, 0, 2, 2), slot(60, 0, 2, 4, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 4)
        assertTrue(plan.rejected)
    }

    @Test
    fun `widget from another page does not swap`() {
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2)), page(101, slot(60, 0, 0, 2, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 4)
        assertTrue(plan.rejected)
    }

    @Test
    fun `icons covered by the swapped widget are packed after the earlier anchor`() {
        // 4x5: W 2x2 (0,0), D 2x1 (0,3), icon 1 ở (1,4), icon 2 ở (0,2). Kéo D lên (0,0): D (0,0), W 2x2 về (0,3) phủ icon 1.
        // Đuôi từ neo nhỏ nhất (0): icon 2 rồi icon 1 dồn sát vào ô tự do đầu tiên (2,0), (3,0).
        val pages = listOf(page(100, slot(50, 0, 0, 2, 2), slot(60, 0, 3, 2, 1), slot(1, 1, 4), slot(2, 0, 2)))
        val plan = GridInsertPlanner.plan(pages, 60, 0, 0, 0, columns = 4, rows = 5)
        assertFalse(plan.rejected)
        assertEquals(
            listOf(
                Placement(60, 0, 0, 0),
                Placement(50, 0, 0, 3),
                Placement(2, 0, 2, 0),
                Placement(1, 0, 3, 0)
            ),
            plan.placements
        )
    }

    @Test
    fun `gap after the run stops the push and later icons stay`() {
        // PU R1 (plan T1), 4x3: A B _ C / D E F _ / G. Before PU the tail was packed and G jumped to (3,1).
        val pages = listOf(
            page(100, slot(1, 0, 0), slot(2, 1, 0), slot(3, 3, 0), slot(4, 0, 1), slot(5, 1, 1), slot(6, 2, 1), slot(7, 0, 2))
        )
        val plan = GridInsertPlanner.plan(pages, 9, 0, 1, 0, columns = 4, rows = 3)
        assertEquals(listOf(Placement(9, 0, 1, 0), Placement(2, 0, 2, 0)), plan.placements)
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `nearer gap before the target pulls the run backward`() {
        // PU R1 (plan T2): 1 2 _ 3 / 4 5 6 _; drag 1 onto 3. Gap before (2,0) is 1 away, gap after (3,1) is 4 away.
        val pages = listOf(page(100, slot(1, 0, 0), slot(2, 1, 0), slot(3, 3, 0), slot(4, 0, 1), slot(5, 1, 1), slot(6, 2, 1)))
        val plan = GridInsertPlanner.plan(pages, 1, 0, 3, 0, columns = 4, rows = 2)
        assertEquals(listOf(Placement(1, 0, 3, 0), Placement(3, 0, 2, 0)), plan.placements)
    }

    @Test
    fun `only a gap before the target pulls the run backward`() {
        // PU R1 (plan T7): page full except (0,0); drop on the last cell, the whole run slides back one cell.
        val pages = listOf(PageSlots(100, fullPage4x2().slots.filter { it.itemId != 1L }), page(101, slot(20, 0, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 3, 1, columns = 4, rows = 2)
        val expected = listOf(Placement(9, 0, 3, 1)) + (2..8).map { Placement(it.toLong(), 0, (it - 2) % 4, (it - 2) / 4) }
        assertEquals(expected, plan.placements)
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `overflow never re-sorts the next page beyond its first gap`() {
        // PU R2: page 1 is 20 _ _ 21; before PU the whole page was packed and 21 jumped to (2,0).
        val pages = listOf(fullPage4x2(100), page(101, slot(20, 0, 0), slot(21, 3, 0)))
        val plan = GridInsertPlanner.plan(pages, 9, 0, 0, 0, columns = 4, rows = 2)
        val expected = listOf(Placement(9, 0, 0, 0)) +
                (1..7).map { Placement(it.toLong(), 0, it % 4, it / 4) } +
                listOf(Placement(8, 1, 0, 0), Placement(20, 1, 1, 0))
        assertEquals(expected, plan.placements)
        assertEquals(0, plan.newPages)
    }

    @Test
    fun `cascade over full pages is absorbed by the dragged item's hole`() {
        // PU R2 (plan T5): two full pages; drag the last icon of page 1 to (0,0) of page 0. No new page.
        val pages = listOf(fullPage4x2(100), PageSlots(101, (0 until 8).map { slot(11L + it, it % 4, it / 4) }))
        val plan = GridInsertPlanner.plan(pages, 18, 0, 0, 0, columns = 4, rows = 2)
        val expected = listOf(Placement(18, 0, 0, 0)) +
                (1..7).map { Placement(it.toLong(), 0, it % 4, it / 4) } +
                listOf(Placement(8, 1, 0, 0)) +
                (1..7).map { Placement(10L + it, 1, it % 4, it / 4) }
        assertEquals(expected, plan.placements)
        assertEquals(0, plan.newPages)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `target page index out of range throws`() {
        GridInsertPlanner.plan(listOf(page(100)), 1, 1, 0, 0, columns = 4, rows = 2)
    }
}
