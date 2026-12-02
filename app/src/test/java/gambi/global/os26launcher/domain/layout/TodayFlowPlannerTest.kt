package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.layout.TodayFlowPlanner.Item
import gambi.global.os26launcher.domain.layout.TodayFlowPlanner.Slot
import org.junit.Assert.assertEquals
import org.junit.Test

/** ST4 — phép xếp tự chảy của Today ([TodayFlowPlanner]): 2 × 2 lấp nửa trái rồi nửa phải, 4 × 2 / 4 × 4 chiếm cả hàng. */
class TodayFlowPlannerTest {

    private val n = Item(wide = false)
    private val w = Item(wide = true)
    private val l = Item(wide = true, tall = true)

    // Lề trái 16, nửa hàng 150, khe ngang 12 (cả hàng 312), khối cao 150, khe dọc 12 (bậc 162), lưới bắt đầu ở y = 100.
    private fun slots(vararg items: Item) = TodayFlowPlanner.slots(items.toList(), left = 16, top = 100, halfW = 150, gapX = 12, blockH = 150, gapY = 12)

    @Test
    fun `small widgets fill the left half then the right half and wide ones take a whole row`() {
        assertEquals(
            listOf(
                Slot(16, 100, 150, 150),
                Slot(178, 100, 150, 150),
                Slot(16, 262, 312, 150),
                Slot(16, 424, 150, 150),
                Slot(16, 586, 312, 150)
            ),
            slots(n, n, w, n, w)
        )
    }

    @Test
    fun `large widget is two blocks plus the row gap tall and pushes the next row down two steps`() {
        assertEquals(
            listOf(Slot(16, 100, 312, 312), Slot(16, 424, 150, 150), Slot(178, 424, 150, 150)),
            slots(l, n, n)
        )
    }

    @Test
    fun `large widget after a lone small widget starts on the next row like a wide widget`() {
        assertEquals(listOf(Slot(16, 100, 150, 150), Slot(16, 262, 312, 312), Slot(16, 586, 312, 150)), slots(n, l, w))
    }

    @Test
    fun `first half gap is the right half of the first row holding a lone small widget`() {
        assertEquals(1, TodayFlowPlanner.firstHalfGap(listOf(n, l, n, n)))
        assertEquals(1, TodayFlowPlanner.firstHalfGap(listOf(n, w)))
        assertEquals(4, TodayFlowPlanner.firstHalfGap(listOf(l, n, n, w)))
        assertEquals(3, TodayFlowPlanner.firstHalfGap(listOf(n, n, l)))
        assertEquals(0, TodayFlowPlanner.firstHalfGap(emptyList()))
    }

    @Test
    fun `a trailing lone small widget leaves the gap at the end of the list`() {
        assertEquals(3, TodayFlowPlanner.firstHalfGap(listOf(w, l, n)))
    }
}
