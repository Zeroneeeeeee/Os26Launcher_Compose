package gambi.global.os26launcher.ui.home.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.MutatePriority
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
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
import androidx.compose.ui.graphics.Color
import android.appwidget.AppWidgetManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import gambi.global.os26launcher.domain.model.PlacedAppWidget
import gambi.global.os26launcher.domain.model.PlacedStack
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.model.StackChild
import gambi.global.os26launcher.domain.model.StackState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * SS Task 4 — ngăn xếp widget trên lưới Home: pager DỌC trong khung thẻ ([cardFrame]), cắt theo bo góc của thẻ; mỗi trang là nội dung
 * của một widget con (renderer sẵn có). Chỉ giữ trang đang hiện và một trang kề mỗi phía (pin, đồng hồ có nhịp cập nhật).
 *
 * - Kéo dọc trong thẻ là vuốt ngăn xếp, kéo ngang vẫn lật trang Home (D10). Vòng sửa R2 (chủ dự án 2026-11-30, vuốt bị khựng): ngăn xếp tự
 *   bắt cử chỉ ở pass Initial ([stackSwipe]) — trước pager Home, khung cuộn Today và ô widget — thay cho cử chỉ có sẵn của pager dọc (pager
 *   ngang của Home dò slop trên cùng chuỗi chạm và hay thắng trước khi ngón lệch ngang). Tìm kiếm cũng bỏ qua chạm bắt đầu trên ngăn xếp
 *   ([HomeDragState.stackClaims]). Hết đầu / cuối thì dừng, không vòng.
 * - Chạm = chạm widget con đang hiện ([onChildClick]; null ở edit mode và ảnh kéo: chạm không làm gì). SA: con là widget app tự xử lý chạm (nút
 *   của chính widget); [onChildClick] null thì một lớp trên cùng chặn chạm vào host view. Chạm ngăn xếp ở edit mode mở "Sửa ngăn xếp" do cử chỉ
 *   gốc của Home / Today lo (SA Q10), không ở đây.
 * - SA: con là widget app của app đang ẩn ([hiddenWidgetPackages], P3-7) không hiện; không còn con nào hiện được thì không vẽ gì (giữ chỗ).
 *   Có con là widget app thì pager dựng sẵn mọi trang (C2): host view của mọi con được gắn, báo cỡ và có ảnh chụp cho "Sửa ngăn xếp".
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
    /** ST4: khe hàng của lưới (chỉ dùng cho thẻ 4 × 4, [cardFrame]). */
    gapYPx: Int = 0,
    /** false (Today): ô đã là khung thẻ, vẽ kín ô; true (lưới Home): thẻ vuông kiểu iOS trong vùng ô ([cardFrame]). */
    cardFrame: Boolean = true,
    editMode: Boolean,
    stackHover: Boolean = false,
    isPageSettled: () -> Boolean = { true },
    onChildClick: ((PlacedWidget) -> Unit)? = null,
    onPageChanged: (childId: Long, manual: Boolean) -> Unit = { _, _ -> },
    /** SS Task 7: trang có ngăn xếp vừa dừng trên màn (Xoay vòng thông minh chọn widget lúc này). */
    onArrive: () -> Unit = {},
    /** SA C3 (P3-7): (package, userSerial) của app đang ẩn: widget app của các app này không hiện. */
    hiddenWidgetPackages: Set<Pair<String, Long>> = emptySet()
) {
    val children = stack.withoutHidden(hiddenWidgetPackages).children
    if (children.isEmpty()) return
    val hostsApp = children.any { it is PlacedAppWidget }
    val childIds = children.map { it.itemId }
    val current = (state ?: StackState(stack.itemId)).resolveCurrent(childIds)
    val pagerState = rememberPagerState(initialPage = childIds.indexOf(current).coerceAtLeast(0)) { children.size }
    val latestChildren by rememberUpdatedState(children)
    val latestCurrent by rememberUpdatedState(current)
    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    val dragged = remember { BooleanArray(1) }
    var flash by remember { mutableIntStateOf(0) }
    var swiping by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Widget đang hiện đổi từ ngoài (gộp, xoay vòng, đổi thứ tự): nhảy tới (không hoạt ảnh, không báo lại vì id trùng [latestCurrent]).
    LaunchedEffect(current, childIds) {
        val index = childIds.indexOf(current)
        if (index >= 0 && index != pagerState.currentPage && !pagerState.isScrollInProgress) pagerState.scrollToPage(index)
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
        if (children.size > 1 && (editMode || flashing || swiping || pagerState.isScrollInProgress)) 1f else 0f,
        tween(DOTS_FADE_MS),
        label = "stackDots"
    )

    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = if (cardFrame) cardFrame(constraints.maxWidth, constraints.maxHeight, stack.position.spanX, stack.position.spanY, gapXPx, gapYPx)
        else IntRect(0, 0, constraints.maxWidth, constraints.maxHeight)
        val density = LocalDensity.current
        val wDp = with(density) { frame.width.toDp() }
        val hDp = with(density) { frame.height.toDp() }
        Box(
            Modifier
                .offset { IntOffset(frame.left, frame.top) }
                .size(wDp, hDp)
                .stackSwipe(pagerState, scope) { on ->
                    swiping = on
                    if (on) dragged[0] = true
                }
        ) {
            StackHoverCard(stackHover) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(widgetRadius(wDp, hDp))),
                    beyondViewportPageCount = if (hostsApp) children.size else 1, // SA C2
                    userScrollEnabled = false, // R2: cuộn do [stackSwipe]
                    key = { latestChildren.getOrNull(it)?.itemId ?: it.toLong() }
                ) { page ->
                    // PF (2026-12-03): con đang bị che hẳn (trang dựng sẵn của ngăn xếp) hoặc ngón tay đang kéo ngăn xếp (phương án b, chủ dự án 14:41) thì
                    // nhịp của widget con đứng; còn lại chạy như app mẫu (xem [LocalWidgetLive]).
                    val parentLive = LocalWidgetLive.current
                    val childLive = remember(page, parentLive) {
                        androidx.compose.runtime.derivedStateOf {
                            parentLive.value && !swiping &&
                                kotlin.math.abs(page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)) < 1f
                        }
                    }
                    when (val child = children.getOrNull(page) ?: return@VerticalPager) {
                        is PlacedWidget -> androidx.compose.runtime.CompositionLocalProvider(LocalWidgetLive provides childLive) {
                            WidgetCardContent(child, onChildClick?.let { click -> { click(child) } })
                        }
                        is PlacedAppWidget -> Box(Modifier.fillMaxSize()) {
                            HomeAppWidgetCell(child)
                            // Không bấm được (edit mode, Today chưa có hành động): lớp trên cùng nhận chạm thay host view, KHÔNG tiêu thụ nên nhấn
                            // giữ / kéo / vuốt ngăn xếp (pass Initial của cha) vẫn chạy (như ô widget app của Today).
                            if (onChildClick == null) {
                                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
                            }
                        }
                    }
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

/**
 * SS R2 — cử chỉ vuốt của ngăn xếp, xét ở pass Initial nên nhận chạm TRƯỚC pager ngang của Home, khung cuộn Today và ô widget bên trong:
 * - đi quá touch slop mà trục dọc trội: ngăn xếp nhận cả chuỗi (tiêu thụ mọi sự kiện, ô widget không nhận bấm), cuộn [pager] theo ngón tay rồi
 *   dừng ở trang theo vận tốc ([FLING_VELOCITY_DP]) hoặc trang gần nhất;
 * - trục ngang trội: nhả, Home lật trang như thường;
 * - sự kiện đã bị cử chỉ cha (nhấn giữ vào edit mode / kéo ngăn xếp, ở pass Initial chạy trước) tiêu thụ: nhả.
 * [onSwipe] true lúc nhận, false lúc thả.
 */
private fun Modifier.stackSwipe(pager: PagerState, scope: CoroutineScope, onSwipe: (Boolean) -> Unit): Modifier = pointerInput(pager) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        val velocity = VelocityTracker()
        velocity.addPosition(down.uptimeMillis, down.position)
        var claimed = false
        // Một phiên cuộn duy nhất (mutex cuộn của pager, ưu tiên UserInput: cắt hoạt ảnh dừng trang của cú vuốt trước) nhận độ dời qua kênh,
        // không launch một lần cuộn cho mỗi sự kiện (lần sau cắt lần trước đang chờ → mất độ dời, khựng).
        val deltas = Channel<Float>(Channel.UNLIMITED)
        var session: Job? = null
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                if (!claimed) {
                    if (c.isConsumed) return@awaitEachGesture
                    val d = c.position - down.position
                    if (abs(d.x) > slop && abs(d.x) >= abs(d.y)) return@awaitEachGesture
                    if (abs(d.y) > slop) {
                        claimed = true
                        onSwipe(true)
                        session = scope.launch { pager.scroll(MutatePriority.UserInput) { for (px in deltas) scrollBy(px) } }
                    }
                }
                velocity.addPosition(c.uptimeMillis, c.position)
                if (claimed) {
                    event.changes.forEach { it.consume() }
                    deltas.trySend(-(c.position.y - c.previousPosition.y))
                }
            }
        } finally {
            deltas.close() // cả khi cử chỉ bị huỷ: phiên cuộn không được treo giữ mutex của pager
            if (claimed) onSwipe(false)
        }
        if (claimed) {
            onSwipe(false)
            val v = velocity.calculateVelocity().y
            val fling = FLING_VELOCITY_DP * density
            val running = session
            scope.launch {
                running?.join() // cuộn hết độ dời còn trong kênh rồi mới tính trang đích
                val pos = pager.currentPage + pager.currentPageOffsetFraction
                val target = when {
                    v < -fling -> floor(pos).toInt() + 1 // ngón đi lên: widget sau
                    v > fling -> ceil(pos).toInt() - 1
                    else -> pos.roundToInt()
                }.coerceIn(0, (pager.pageCount - 1).coerceAtLeast(0))
                pager.animateScrollToPage(target, animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }
}

/** SS R2: vận tốc (dp/s) từ đây trở lên là vuốt nhanh: sang widget kề theo chiều vuốt dù chưa quá nửa trang. */
private const val FLING_VELOCITY_DP = 400f

/** SS: widget con đang hiện của [stack] theo [state] (chưa có trạng thái / con đã mất: con đầu). */
internal fun shownChildOf(stack: PlacedStack, state: StackState?): StackChild? {
    val id = (state ?: StackState(stack.itemId)).resolveCurrent(stack.children.map { it.itemId })
    return stack.children.firstOrNull { it.itemId == id }
}

/** SA C3 (P3-7): bỏ các con là widget app của app đang ẩn ([hidden] = (package, userSerial)); hàng không bị xóa. */
internal fun PlacedStack.withoutHidden(hidden: Set<Pair<String, Long>>): PlacedStack =
    if (hidden.isEmpty()) this
    else copy(children = children.filter { it !is PlacedAppWidget || (it.provider.packageName to it.provider.userSerial) !in hidden })

/**
 * SA — ảnh tĩnh của một con (thẻ nổi của menu ngăn xếp, ảnh kéo, "Sửa ngăn xếp"): widget tự vẽ vẽ thẳng (không bấm được); widget app là ảnh chụp
 * host view ([HomeAppWidgetDragPreview]) vì mỗi id chỉ có MỘT view, gắn sang chỗ khác thì ô ngăn xếp mất view (Q5).
 */
@Composable
internal fun StackChildSnapshot(child: StackChild) {
    when (child) {
        is PlacedWidget -> WidgetCardContent(child, onClick = null)
        is PlacedAppWidget -> HomeAppWidgetDragPreview(child)
    }
}

/**
 * SA — tên dưới thẻ ở "Sửa ngăn xếp": widget tự vẽ theo loại; widget app theo nhãn provider (`AppWidgetProviderInfo.loadLabel`), không đọc được thì tên
 * gói.
 */
@Composable
internal fun stackChildLabel(child: StackChild): String = when (child) {
    is PlacedWidget -> stringResource(widgetKindNameRes(child.kind))
    is PlacedAppWidget -> {
        val context = LocalContext.current
        remember(child.appWidgetId) {
            runCatching {
                AppWidgetManager.getInstance(context).getAppWidgetInfo(child.appWidgetId)?.loadLabel(context.packageManager)?.toString()
            }.getOrNull() ?: child.provider.packageName
        }
    }
}

/** SA — đặt [content] vào khung thẻ của ngăn xếp cỡ [spanX] × [spanY] ([cardFrame]) trong vùng ô (ảnh kéo của ngăn xếp). */
@Composable
internal fun StackFramed(spanX: Int, spanY: Int, gapXPx: Int, gapYPx: Int, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frame = cardFrame(constraints.maxWidth, constraints.maxHeight, spanX, spanY, gapXPx, gapYPx)
        val density = LocalDensity.current
        Box(
            Modifier
                .offset { IntOffset(frame.left, frame.top) }
                .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() })
        ) { content() }
    }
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
