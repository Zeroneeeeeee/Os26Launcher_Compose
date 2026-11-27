package gambi.global.os26launcher.ui.home.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import gambi.global.os26launcher.domain.model.PlacedStack
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.model.StackState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * SS Task 4 — ngăn xếp widget trên lưới Home: pager DỌC trong khung thẻ ([widgetCardFrame]), cắt theo bo góc của thẻ; mỗi trang là nội dung
 * của một widget con (renderer sẵn có). Chỉ giữ trang đang hiện và một trang kề mỗi phía (pin, đồng hồ có nhịp cập nhật).
 *
 * - Kéo dọc trong thẻ là vuốt ngăn xếp (cử chỉ gốc của Home không giành: tìm kiếm bỏ qua chạm bắt đầu trên ngăn xếp,
 *   [HomeDragState.stackClaims]); kéo ngang vẫn lật trang Home. Hết đầu / cuối thì dừng (hiệu ứng tràn của hệ thống), không vòng (D10).
 * - Chạm = chạm widget con đang hiện ([onChildClick]; null ở edit mode và ảnh kéo: chạm không làm gì, D11).
 * - Chấm dọc mép phải (D2, D8): ngoài thẻ (giữa khe ô), thẻ 4 × 2 thì sát mép trong; cỡ chấm cố định, khoảng cách co lại để cột chấm không
 *   cao hơn thẻ. Hiện thường trực khi [editMode]; ngoài đó hiện khi vuốt và khi trang có ngăn xếp vừa dừng trên màn ([isPageSettled]),
 *   ẩn sau [DOTS_VISIBLE_MS].
 * - Trang dừng ở widget khác → [onPageChanged] (`manual` = người dùng kéo). Widget đang hiện đổi từ ngoài (vừa gộp, Xoay vòng thông minh)
 *   → nhảy tới trang đó, không báo lại.
 */
@Composable
internal fun HomeStackCell(
    stack: PlacedStack,
    state: StackState?,
    gapXPx: Int,
    modifier: Modifier = Modifier,
    /** false (Today): ô đã là khung thẻ, vẽ kín ô; true (lưới Home): thẻ vuông kiểu iOS trong vùng ô ([widgetCardFrame]). */
    cardFrame: Boolean = true,
    editMode: Boolean,
    stackHover: Boolean = false,
    isPageSettled: () -> Boolean = { true },
    onChildClick: ((PlacedWidget) -> Unit)? = null,
    onPageChanged: (childId: Long, manual: Boolean) -> Unit = { _, _ -> },
    /** SS Task 7: trang có ngăn xếp vừa dừng trên màn (Xoay vòng thông minh chọn widget lúc này). */
    onArrive: () -> Unit = {}
) {
    val children = stack.children
    if (children.isEmpty()) return
    val childIds = children.map { it.itemId }
    val current = (state ?: StackState(stack.itemId)).resolveCurrent(childIds)
    val pagerState = rememberPagerState(initialPage = childIds.indexOf(current).coerceAtLeast(0)) { children.size }
    val latestChildren by rememberUpdatedState(children)
    val latestCurrent by rememberUpdatedState(current)
    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    val dragged = remember { BooleanArray(1) }
    var flash by remember { mutableIntStateOf(0) }

    // Widget đang hiện đổi từ ngoài (gộp, xoay vòng, đổi thứ tự): nhảy tới (không hoạt ảnh, không báo lại vì id trùng [latestCurrent]).
    LaunchedEffect(current, childIds) {
        val index = childIds.indexOf(current)
        if (index >= 0 && index != pagerState.currentPage && !pagerState.isScrollInProgress) pagerState.scrollToPage(index)
    }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { if (it is DragInteraction.Start) dragged[0] = true }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val id = latestChildren.getOrNull(page)?.itemId ?: return@collect
            if (id != latestCurrent) latestOnPageChanged(id, dragged[0])
            if (dragged[0]) flash++
            dragged[0] = false
        }
    }
    // Trang Home có ngăn xếp vừa dừng trên màn (Today vừa mở hẳn): chấm hiện một lúc; Xoay vòng thông minh xét (SS Task 7).
    val latestArrive by rememberUpdatedState(onArrive)
    LaunchedEffect(Unit) {
        snapshotFlow { isPageSettled() }.collect {
            if (it) {
                latestArrive()
                flash++
            }
        }
    }
    var flashing by remember { mutableStateOf(false) }
    LaunchedEffect(flash) {
        if (flash == 0) return@LaunchedEffect
        flashing = true
        delay(DOTS_VISIBLE_MS.milliseconds)
        flashing = false
    }
    val dotsAlpha by animateFloatAsState(
        if (children.size > 1 && (editMode || flashing || pagerState.isScrollInProgress)) 1f else 0f,
        tween(DOTS_FADE_MS),
        label = "stackDots"
    )

    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = if (cardFrame) widgetCardFrame(constraints.maxWidth, constraints.maxHeight, stack.position.spanX, gapXPx)
        else IntRect(0, 0, constraints.maxWidth, constraints.maxHeight)
        val density = LocalDensity.current
        val wDp = with(density) { frame.width.toDp() }
        val hDp = with(density) { frame.height.toDp() }
        Box(
            Modifier
                .offset { IntOffset(frame.left, frame.top) }
                .size(wDp, hDp)
                .nestedScroll(ConsumeVerticalLeftovers) // D10: kéo dọc trong thẻ là của ngăn xếp, hết trang cũng không cuộn Today
        ) {
            StackHoverCard(stackHover) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(widgetRadius(wDp, hDp))),
                    beyondViewportPageCount = 1,
                    key = { latestChildren.getOrNull(it)?.itemId ?: it.toLong() }
                ) { page ->
                    val child = children.getOrNull(page) ?: return@VerticalPager
                    WidgetCardContent(child, onChildClick?.let { click -> { click(child) } })
                }
            }
        }
        if (dotsAlpha > 0f) {
            StackDots(
                count = children.size,
                current = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                frame = frame,
                gapXPx = gapXPx,
                wide = stack.position.spanX >= 4,
                alpha = dotsAlpha
            )
        }
    }
}

/** SS (D10): nuốt phần cuộn / vuốt mạnh pager dọc của ngăn xếp không dùng hết (ở trang đầu / cuối), để khung cuộn cha (Today) không nhận. */
private object ConsumeVerticalLeftovers : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = Offset(0f, available.y)
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity(0f, available.y)
}

/** SS: widget con đang hiện của [stack] theo [state] (chưa có trạng thái / con đã mất: con đầu). */
internal fun shownChildOf(stack: PlacedStack, state: StackState?): PlacedWidget? {
    val id = (state ?: StackState(stack.itemId)).resolveCurrent(stack.children.map { it.itemId })
    return stack.children.firstOrNull { it.itemId == id }
}

/** Cột chấm dọc của ngăn xếp, đặt theo [frame] (khung thẻ trong vùng ô): ngoài mép phải ở giữa khe ô, hoặc sát mép trong khi [wide]. */
@Composable
internal fun StackDots(count: Int, current: () -> Float, frame: IntRect, gapXPx: Int, wide: Boolean, alpha: Float) {
    val density = LocalDensity.current
    val dot = DOT_DP * density.density
    val maxGap = DOT_GAP_DP * density.density
    val inset = WIDE_INSET_DP * density.density
    val x = if (wide) frame.right - inset - dot else frame.right + (gapXPx - dot) / 2f
    Spacer(
        Modifier
            .offset { IntOffset(x.toInt(), frame.top) }
            .size(with(density) { dot.toDp() }, with(density) { frame.height.toDp() })
            .drawBehind {
                val (top, step) = stackDotLayout(count, size.height, dot, maxGap) ?: return@drawBehind
                val active = current()
                for (i in 0 until count) {
                    // Chấm đang hiện sáng dần theo độ lệch trang (vuốt giữa chừng thì hai chấm cùng nửa sáng).
                    val near = (1f - abs(active - i)).coerceIn(0f, 1f)
                    val a = (DOT_DIM + (1f - DOT_DIM) * near) * alpha
                    drawCircle(Color.White.copy(alpha = a), radius = dot / 2f, center = Offset(dot / 2f, top + i * step + dot / 2f))
                }
            }
    )
}

/**
 * SS (D2): toạ độ cột [count] chấm cỡ [dot] trong chiều cao [height]: (đỉnh chấm đầu, bước giữa hai đỉnh chấm). Khe giữa chấm tối đa [maxGap],
 * co lại để cả cột không cao hơn [height]; null nếu không vẽ (≤ 1 chấm hoặc không đủ chỗ cho chấm).
 */
internal fun stackDotLayout(count: Int, height: Float, dot: Float, maxGap: Float): Pair<Float, Float>? {
    if (count <= 1 || height <= 0f || count * dot > height) return null
    val gap = minOf(maxGap, (height - count * dot) / (count - 1))
    val total = count * dot + (count - 1) * gap
    return (height - total) / 2f to dot + gap
}

private const val DOT_DP = 5f
private const val DOT_GAP_DP = 5f
private const val WIDE_INSET_DP = 7f
private const val DOT_DIM = 0.35f
private const val DOTS_VISIBLE_MS = 1500
private const val DOTS_FADE_MS = 220
