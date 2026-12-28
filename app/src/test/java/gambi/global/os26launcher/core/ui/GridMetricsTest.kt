package gambi.global.os26launcher.core.ui

import gambi.global.os26launcher.domain.model.GridPosition
import gambi.global.os26launcher.domain.model.GridPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridMetricsTest {

    private fun cells4x6(showLabels: Boolean = true): GridMetrics.Cells =
        GridMetrics(4, 6, showLabels, LEGACY).measure(400, 800, 1f)!!

    @Test
    fun `measure at density one with labels`() {
        // Raw cell 90 x 124 px; icon = 90 * 0.9 rounded down to a multiple of 4.
        val expected = GridMetrics.Cells(
            // WC W7: gutterY 4 = GUTTER_DP 8 × ROW_GUTTER_SCALE 0,5 (khe dọc vẽ ra, 2026-11-23); ca này ghi 8 từ trước nên đỏ sẵn.
            cellWidth = 88, cellHeight = 124, iconSize = 80,
            gutterX = 8, gutterY = 4, paddingLeft = 8, paddingTop = 8,
            columns = 4, rows = 6, showLabels = true, labelScale = 1f, innerGapPx = 4, labelTextSp = 10f
        )
        assertEquals(expected, cells4x6())
    }

    @Test
    fun `measure without labels drops the inner gap`() {
        val cells = cells4x6(showLabels = false)
        assertFalse(cells.showLabels)
        assertEquals(80, cells.iconSize)
        assertEquals(0, cells.innerGapPx)
        assertEquals(1f, cells.labelScale, 0f)
    }

    @Test
    fun `measure scales with density`() {
        val cells = GridMetrics(4, 6, sizing = LEGACY).measure(800, 1600, 2f)!!
        assertEquals(176, cells.cellWidth)
        assertEquals(248, cells.cellHeight)
        assertEquals(160, cells.iconSize)
        assertEquals(16, cells.gutterX)
        assertEquals(16, cells.paddingLeft)
        assertEquals(8, cells.innerGapPx)
    }

    @Test
    fun `measure returns null for unlaid views bad grids or too narrow cells`() {
        assertNull(GridMetrics(4, 6).measure(0, 800, 1f))
        assertNull(GridMetrics(4, 6).measure(400, 0, 1f))
        assertNull(GridMetrics(0, 6).measure(400, 800, 1f))
        assertNull(GridMetrics(4, 0).measure(400, 800, 1f))
        // (200 - 16 - 24) / 4 = 40 px < 48 dp minimum.
        assertNull(GridMetrics(4, 6).measure(200, 800, 1f))
    }

    @Test
    fun `short cells keep the full label and a smaller icon`() {
        // Raw cell height 72: full-label icon 40 < 44, scale 40/44 >= 0.8 -> label kept. WC W7 (2026-12-02): the label no longer shrinks with the
        // icon (before: labelScale 40/44, inner gap 3, icon recomputed to 44).
        val cells = GridMetrics(4, 1, sizing = LEGACY).measure(400, 88, 1f)!!
        assertTrue(cells.showLabels)
        assertEquals(1f, cells.labelScale, 0f)
        assertEquals(4, cells.innerGapPx)
        assertEquals(40, cells.iconSize)
        assertEquals(72, cells.cellHeight)
    }

    @Test
    fun `very short cells hide the label and give its space to the icon`() {
        val cells = GridMetrics(4, 1, sizing = LEGACY).measure(400, 70, 1f)!!
        assertFalse(cells.showLabels)
        assertEquals(48, cells.iconSize)
        assertEquals(0, cells.innerGapPx)
        assertEquals(1f, cells.labelScale, 0f)
    }

    @Test
    fun `icon never drops below the safety floor`() {
        val cells = GridMetrics(4, 1, sizing = LEGACY).measure(400, 20, 1f)!!
        assertEquals(8, cells.iconSize)
        assertEquals(4, cells.cellHeight)
        assertFalse(cells.showLabels)
    }

    @Test
    fun `cellAt maps pixels to cells with gutters owned by the preceding cell`() {
        val cells = cells4x6()
        assertEquals(GridPosition(0, 0), cells.cellAt(8f, 8f))
        assertEquals(GridPosition(0, 0), cells.cellAt(100f, 8f)) // inside the gutter after column 0
        assertEquals(GridPosition(1, 0), cells.cellAt(104f, 8f))
        // WC W7: bước hàng = 124 + gutterY 4 (ROW_GUTTER_SCALE, 2026-11-23) nên hàng cuối hết ở y = 8 + 6 × 128 = 776; ca cũ dùng 799 (đỏ sẵn).
        assertEquals(GridPosition(3, 5), cells.cellAt(391f, 775f))
    }

    @Test
    fun `cellAt returns null in padding or past the last cell`() {
        val cells = cells4x6()
        assertNull(cells.cellAt(7f, 8f))
        assertNull(cells.cellAt(8f, 7f))
        assertNull(cells.cellAt(392f, 8f))
        assertNull(cells.cellAt(8f, 800f))
    }

    @Test
    fun `cellAt returns null for zero pitch`() {
        val cells = GridMetrics.Cells(0, 0, 0, 0, 0, 0, 0, 4, 6, true)
        assertNull(cells.cellAt(0f, 0f))
    }

    @Test
    fun `from preset copies columns rows and label flag`() {
        // Only the home pager grid caps icons to the dock height (FS 2026-11-20).
        // WC W7: P5X6 đã bỏ khỏi GridPreset (commit 4f78a5b "delete grid 5x6") nên ca này không biên dịch được; dùng P4X6.
        assertEquals(GridMetrics(4, 6, false, capToDock = true), GridMetrics.from(GridPreset.P4X6, showLabels = false))
        assertEquals(GridMetrics(4, 5, true, capToDock = true), GridMetrics.from(GridPreset.P4X5))
    }

    @Test
    fun `default sizing uses the larger icon scale and the smaller label`() {
        // Polish 2026-11-19: icon = 0.96 x cell width, later 1.0. WC W7 (2026-12-02): label 9.5sp (was 12.5sp). 2026-12-28: label 11sp; label slot 20 x 1.1 = 22 px.
        val cells = GridMetrics(4, 6).measure(400, 800, 1f)!!
        assertEquals(88, cells.iconSize) // min(90, 124 - 22 - 4) = 90 -> rounded down to 88
        assertEquals(11f, cells.labelTextSp, 0f)
        assertTrue(cells.showLabels)
    }

    @Test
    fun `dock cap applies only when enabled`() {
        // Pager 400 x 200: dock height = 200 / 6 = 33 px, cap = 26 px -> 24 after rounding; labels then too small and hidden.
        val capped = GridMetrics(2, 1, capToDock = true).measure(400, 200, 1f)!!
        assertEquals(24, capped.iconSize)
        assertFalse(capped.showLabels)
        val free = GridMetrics(2, 1).measure(400, 200, 1f)!!
        assertEquals(96, free.iconSize) // ICON_MAX_DP (icon scale 1.0; was 92 at 0.96)
        assertTrue(free.showLabels)
    }

    private companion object {
        /** Sizing before the 2026-11-19 polish (icon 0.9 x cell, 10sp label): keeps the algorithm tests independent of the tuned defaults. */
        val LEGACY = GridMetrics.IconSizing(iconScale = 0.9f, labelTextSp = 10f)
    }
}
