package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.layout.WidgetCardFrame.Frame
import org.junit.Assert.assertEquals
import org.junit.Test

/** ST4 — khung thẻ kiểu iOS trong vùng ô của widget ([WidgetCardFrame]). */
class WidgetCardFrameTest {

    @Test
    fun `small card is a square anchored on top when the area is taller than wide`() {
        assertEquals(Frame(0, 0, 100, 100), WidgetCardFrame.of(100, 130, 2, 2, 10, 12))
    }

    @Test
    fun `small card is a square centered horizontally when the area is wider than tall`() {
        assertEquals(Frame(20, 0, 100, 100), WidgetCardFrame.of(140, 100, 2, 2, 10, 12))
    }

    @Test
    fun `medium card is two squares plus the column gap and as tall as a small card`() {
        assertEquals(Frame(0, 0, 210, 100), WidgetCardFrame.of(210, 130, 4, 2, 10, 12))
    }

    @Test
    fun `large card spans from the top square to the bottom of the small card two rows below`() {
        val large = WidgetCardFrame.of(210, 2 * 130 + 12, 4, 4, 10, 12)
        assertEquals(Frame(0, 0, 210, 130 + 12 + 100), large)
        val lowerSmall = WidgetCardFrame.of(100, 130, 2, 2, 10, 12)
        assertEquals(130 + 12 + lowerSmall.bottom, large.bottom)
    }

    @Test
    fun `large card fills the height when rows are shorter than columns`() {
        assertEquals(Frame(10, 0, 190, 192), WidgetCardFrame.of(210, 2 * 90 + 12, 4, 4, 10, 12))
    }

    @Test
    fun `other sizes use the whole cell area`() {
        for ((x, y) in listOf(1 to 1, 3 to 2, 4 to 3, 2 to 4, 4 to 1, 2 to 1)) {
            assertEquals("$x x $y", Frame(0, 0, 300, 200), WidgetCardFrame.of(300, 200, x, y, 10, 12))
        }
    }

    @Test
    fun `area smaller than the gaps gives a card inside the area`() {
        assertEquals(Frame(0, 0, 0, 0), WidgetCardFrame.of(0, 0, 2, 2, 10, 12))
        val tiny = WidgetCardFrame.of(5, 5, 4, 4, 10, 12)
        assertEquals(true, tiny.left >= 0 && tiny.width in 0..5 && tiny.height in 0..5)
    }

    @Test
    fun `card sizes are 2x2 4x2 and 4x4`() {
        assertEquals(true, WidgetCardFrame.isCardSize(2, 2))
        assertEquals(true, WidgetCardFrame.isCardSize(4, 2))
        assertEquals(true, WidgetCardFrame.isCardSize(4, 4))
        assertEquals(false, WidgetCardFrame.isCardSize(2, 4))
        assertEquals(false, WidgetCardFrame.isCardSize(4, 3))
    }
}
