package gambi.global.os26launcher.ui.home.compose.today

import gambi.global.os26launcher.core.designsystem.compose.LocalDsFontFamily
import android.os.Build
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.designsystem.DsCorner
import gambi.global.os26launcher.core.designsystem.DsSurface
import gambi.global.os26launcher.core.designsystem.compose.wallpaperSoftBlur
import gambi.global.os26launcher.core.glass.compose.FrostedWallpaperImage
import gambi.global.os26launcher.core.glass.compose.LocalDsBackdrop
import gambi.global.os26launcher.core.glass.compose.LocalDsFrostedBackdrop
import gambi.global.os26launcher.core.glass.compose.PagePinnedBackdrop
import gambi.global.os26launcher.core.glass.compose.pinnedBackdropOrigin
import gambi.global.os26launcher.core.glass.compose.dsGlass
import gambi.global.os26launcher.core.ui.GridMetrics
import gambi.global.os26launcher.domain.layout.TodayFlowPlanner
import gambi.global.os26launcher.domain.model.AppItem
import gambi.global.os26launcher.domain.model.GridPosition
import gambi.global.os26launcher.domain.model.PlacedAppWidget
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.model.ScreenRect
import gambi.global.os26launcher.domain.model.WidgetKind
import gambi.global.os26launcher.domain.today.TodayWidget
import gambi.global.os26launcher.ui.home.compose.HomeAppWidgetCell
import gambi.global.os26launcher.ui.home.compose.HomeIcons
import gambi.global.os26launcher.ui.home.compose.HomeRemoveBadge
import gambi.global.os26launcher.ui.home.compose.HomeWidgetCell
import gambi.global.os26launcher.ui.home.compose.HomeStackCell
import gambi.global.os26launcher.ui.home.compose.StackHoverCard
import gambi.global.os26launcher.domain.model.StackState
import gambi.global.os26launcher.ui.home.compose.MINUS_BADGE_RATIO
import gambi.global.os26launcher.ui.home.compose.WIDGET_JIGGLE_SCALE
import gambi.global.os26launcher.ui.home.compose.homeJiggle
import gambi.global.os26launcher.ui.home.compose.library.SCRIM_FLAT_DARK
import gambi.global.os26launcher.ui.home.compose.library.SCRIM_FLAT_LIGHT
import gambi.global.os26launcher.ui.home.compose.library.SCRIM_TINT_DARK
import gambi.global.os26launcher.ui.home.compose.library.SCRIM_TINT_LIGHT
import gambi.global.os26launcher.ui.home.compose.library.shrinkForBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import kotlin.math.abs

/**
 * TV-2/TV-3 — Today View (vuốt phải từ trang đầu của Home), bản Compose của `TodayView` + `TodayGridLayout` (REF 3ab9c20). Vẽ ở Activity phía
 * trên `HomeScreen`, cùng tầng với App Library; cử chỉ mở/đóng là `LibraryOverlayController` ngược chiều trong [HomeTodayState].
 *
 * Lớp, từ dưới lên:
 * 1. Nền: ảnh nền làm mờ + lớp tối, hiện dần theo tiến độ; ghi làm lớp backdrop riêng cho kính của widget (tối đa [GLASS_BUDGET] widget đầu là kính
 *    thật, JD D9).
 * 2. Trang: trượt vào từ TRÁI. Trên cùng (cố định): thanh tìm kiếm (nút mở lớp tìm kiếm); ở chế độ sửa thay bằng hai viên "+" (mở bảng chọn widget)
 *    và "Xong". Dưới: danh sách widget cuộn dọc trên lưới 4 cột cỡ ô của Home ([cells], ép 4 cột, đo trên kích thước pager); khung cuộn phủ cả màn,
 *    nội dung bắt đầu dưới thanh, cuộn lên quá đáy thanh thì widget mờ dần (hết hẳn khi đã qua [FADE_FRACTION] chiều cao của nó).
 *
 * Xếp ô ([todaySlots], như `TodayGridLayout.slots`): widget 2 × 2 lấp nửa trái rồi nửa phải của một hàng; widget 4 × 2 chiếm cả hàng (nửa phải còn
 * trống thì để trống). Chế độ sửa (như Home): nhấn giữ widget hay chỗ trống thì vào; widget rung, có dấu "−"; giữ đủ lâu rồi kéo một widget thì đổi
 * chỗ (widget khác dời bằng lò xo REORDER), kéo sát mép trên/dưới thì tự cuộn; chạm chỗ trống thì thoát.
 */
@Composable
internal fun HomeToday(
    state: HomeTodayState,
    model: TodayGridModel,
    apps: List<AppItem>?,
    editing: Boolean,
    backdrop: Bitmap?,
    /** Cỡ ô của lưới Home ép 4 cột; null = chưa đo được (để trống). Gọi lúc màn hiện. */
    cells: GridMetrics.Cells?,
    icons: HomeIcons,
    actions: TodayActions,
    modifier: Modifier = Modifier
) {
    // MP (2026-11-25, như ZeroPageContainerView của Launcher3 / babydola): Today luôn ở trong composition, đóng hẳn thì không vẽ; tiến độ vuốt
    // CHỈ đọc trong lambda graphicsLayer/draw nên mỗi khung vuốt không recompose (trước: `return` khi t = 0 nên mỗi lần mở dựng lại cả trang).
    val swipeState = state.swipeProgress
    val shown by remember { derivedStateOf { swipeState.floatValue > 0f } }
    val night = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val legacyGlass = Build.VERSION.SDK_INT < Build.VERSION_CODES.S // PG3: máy dưới API 31
    // MP: thu nhỏ ảnh nền ngoài luồng chính.
    val blurred by produceState<Bitmap?>(null, backdrop, legacyGlass) {
        value = if (legacyGlass) null else backdrop?.let { b -> withContext(Dispatchers.Default) { shrinkForBlur(b) } }
    }
    val todayBackdrop = rememberLayerBackdrop()
    // MP: card kính lấy mẫu nền theo vị trí trong trang, trang trượt không làm kính ghi lại mỗi khung (xem PagePinnedBackdrop).
    val pagePinned = remember(todayBackdrop) { PagePinnedBackdrop(todayBackdrop) }
    // PG1 G1 (2026-11-23, chủ dự án thấy trên máy cũ): lớp chặn chạm KHÔNG đặt ở khung phủ toàn màn — khung này còn phủ cả lúc Today đang trượt
    // đóng (t > 0), nên cú vuốt kế tiếp (LB đã nhường cho pager) bị nuốt. Đặt trên trang Today (phần đang trượt) như Thư viện: Compose tính vùng
    // chạm theo `translationX`, phần màn đã lộ ra nhận chạm của Home.
    Box(
        modifier
            .fillMaxSize()
            // Đóng hẳn: giữ composition + layout nhưng không vẽ, như View.INVISIBLE.
            // PF (2026-12-03): đọc [shown] (derivedStateOf) thay vì tiến độ: chỉ vẽ lại khi Today chuyển ẩn / hiện, không mỗi khung vuốt.
            .drawWithContent { if (shown) drawContent() }
            .then(if (shown) Modifier else Modifier.clearAndSetSemantics {})
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = swipeState.floatValue.coerceIn(0f, 1f)
                    // MP: alpha theo từng lệnh vẽ, không saveLayer toàn màn mỗi khung.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .layerBackdrop(todayBackdrop)
                .background(Color(if (night) SCRIM_FLAT_DARK else SCRIM_FLAT_LIGHT))
        ) {
            if (legacyGlass) {
                // PG3 Task 5 (Q4): dưới API 31 không có RenderEffect nên bản thu nhỏ lộ khối khi phóng; dùng bản mờ thật của ảnh nền.
                FrostedWallpaperImage(backdrop, Modifier.fillMaxSize())
            } else blurred?.let { b ->
                Image(
                    b.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize().wallpaperSoftBlur()
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (night) SCRIM_TINT_DARK else SCRIM_TINT_LIGHT)))
        }
        // PG3 Task 5: dưới API 31 lớp nền của Today đã là ảnh nền mờ, nên card lấy mẫu chính lớp này làm kính mờ tĩnh.
        CompositionLocalProvider(LocalDsBackdrop provides pagePinned, LocalDsFrostedBackdrop provides if (legacyGlass) todayBackdrop else null) {
            if (cells != null) {
                TodayPage(
                    state = state,
                    model = model,
                    apps = apps,
                    editing = editing,
                    cells = cells,
                    icons = icons,
                    actions = actions,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = -size.width * (1f - swipeState.floatValue) }
                        .pinnedBackdropOrigin(pagePinned)
                        .blockTouches()
                )
            }
        }
    }
}

/** Lớp phủ toàn màn là đích chạm (không tiêu thụ), nên Home bên dưới không nhận chạm; con vẫn nhận bình thường. Như `blockTouches` của Library. */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
        } while (event.changes.any { it.pressed })
    }
}

/** TV-3 — việc của Today View, nối vào `HomeViewModel` / Activity (như các callback của `TodayView`). */
internal class TodayActions(
    /** UF U2: vuốt xuống khi danh sách đang ở đầu (thay thanh tìm kiếm cũ). */
    val onPullSearch: () -> Unit,
    /** UF U2: công tắc "Vuốt xuống để tìm kiếm" của Home. */
    val pullSearchEnabled: () -> Boolean = { true },
    val onWidgetClick: (WidgetKind, Long) -> Unit,
    val onAppClick: (AppItem, ScreenRect?) -> Unit,
    val onEnterEditMode: () -> Unit,
    val onDone: () -> Unit,
    /** Viên "+": mở bảng chọn widget của Today. */
    val onAdd: () -> Unit,
    /** Dấu "−": hỏi xác nhận rồi xóa. */
    val onRemove: (Long) -> Unit,
    /** Thả sau khi kéo đổi chỗ: thứ tự id mới. */
    val onReorder: (List<Long>) -> Unit,
    /** SS Task 6: thả widget (id) vào giữa widget / ngăn xếp (id) cùng cỡ: gộp ngăn xếp. */
    val onStackIntent: (Long, Long) -> Unit = { _, _ -> },
    /** SS Task 6: nhấn giữ ngăn xếp ngoài chế độ sửa: menu; khung thẻ (toạ độ cửa sổ). */
    val onStackLongPress: (Long, ScreenRect) -> Unit = { _, _ -> },
    /** SA Q10: chạm ngăn xếp ở chế độ sửa → "Sửa ngăn xếp" (khung thẻ trên màn). */
    val onStackEditTap: (Long, ScreenRect) -> Unit = { _, _ -> },
    /** SS Task 6: trạng thái ngăn xếp (widget đang hiện) và báo trang dừng (ngăn xếp, widget con, tự vuốt). */
    val stackState: (Long) -> StackState? = { null },
    val onStackPageChanged: (Long, Long, Boolean) -> Unit = { _, _, _ -> },
    /** SS Task 6: ngăn xếp đang mở ở chế độ Sửa ngăn xếp (ô ẩn, thẻ của lớp phủ thay chỗ). */
    val hiddenStackId: () -> Long? = { null },
    /** SS Task 7: ngăn xếp hiện ra khi Today vừa mở hẳn (Xoay vòng thông minh). */
    val onStackArrive: (gambi.global.os26launcher.domain.model.PlacedStack) -> Unit = {}
)

/**
 * Khung (trái, trên, rộng, cao) của từng widget theo thứ tự [list] — cùng phép xếp cho bố cục và cho dò ô đích khi kéo (`TodayGridLayout.slots`).
 * ST4: phép xếp ở [TodayFlowPlanner] (có test); 4 × 4 cao 2 khối + [gapY].
 * 2026-11-24 (chủ dự án): khe DỌC giữa 2 hàng widget = [gapY] (lề 2 bên, không còn c.gutterY — 8dp, quá sát) — cộng NGOÀI [blockHeight] (chiều
 * cao khối THẬT, không còn gồm gutter cũ), nên hàng dưới cách hàng trên đúng [gapY].
 */
internal fun todaySlots(list: List<TodayWidget>, c: GridMetrics.Cells, top: Int, gapY: Int): List<IntArray> =
    TodayFlowPlanner.slots(
        list.map { TodayFlowPlanner.Item(it.wide, it.tall) },
        left = c.paddingLeft,
        top = top,
        halfW = 2 * c.cellWidth + c.gutterX,
        gapX = c.gutterX,
        blockH = blockHeight(c),
        gapY = gapY
    ).map { intArrayOf(it.left, it.top, it.width, it.height) }

/**
 * 2026-11-24: chiều cao THẬT của một khối widget — không còn cộng gutterY cũ (khe giữa hàng tách riêng, xem [todaySlots]).
 * PW (chủ dự án 2026-11-25): khối cao bằng bề rộng một widget 2 × 2 ([c] = ô bố cục của Today) để widget 2 × 2 luôn VUÔNG, 4 × 2 cao bằng
 * 2 × 2 như iOS (trước là 2 hàng ô Home: icon + nhãn nên cao hơn rộng).
 */
private fun blockHeight(c: GridMetrics.Cells): Int = 2 * c.cellWidth + c.gutterX

/**
 * Ô BỐ CỤC của Today từ ô gốc [cells] (lưới 4 cột): giữ tổng bề rộng khối 4 cột, khe ngang = lề 2 bên (2026-11-24, xem [TodayPage]).
 * TA: bảng chọn widget dùng cùng phép này để tính cỡ dp của widget app trước khi gắn.
 */
internal fun todayLayoutCells(cells: GridMetrics.Cells): GridMetrics.Cells {
    val spanW = 4 * cells.cellWidth + 3 * cells.gutterX
    val gap = cells.paddingLeft
    return cells.copy(cellWidth = (spanW - 3 * gap) / 4, gutterX = gap)
}

/** TA — cỡ px của một khối Today: (rộng 4 × 2, rộng 2 × 2, cao) theo ô bố cục [layoutCells] ([todayLayoutCells]). */
internal fun todayBlockPx(layoutCells: GridMetrics.Cells): IntArray = intArrayOf(
    4 * layoutCells.cellWidth + 3 * layoutCells.gutterX,
    2 * layoutCells.cellWidth + layoutCells.gutterX,
    blockHeight(layoutCells)
)

@Composable
private fun TodayPage(
    state: HomeTodayState,
    model: TodayGridModel,
    apps: List<AppItem>?,
    editing: Boolean,
    cells: GridMetrics.Cells,
    icons: HomeIcons,
    actions: TodayActions,
    modifier: Modifier
) {
    val density = LocalDensity.current
    val insets = WindowInsets.systemBars
    // UF U2: chế độ sửa của Today ẩn thanh trạng thái (như Home) → đỉnh tính theo inset "bỏ qua visibility" để danh sách không nhảy khi thanh ẩn / hiện.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val topInset = WindowInsets.systemBarsIgnoringVisibility.getTop(density)
    val bottomInset = insets.getBottom(density)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // Cử chỉ đọc chế độ sửa lúc chạy (không làm khóa của pointerInput): nhấn giữ vào chế độ sửa rồi kéo tiếp trong CÙNG chuỗi chạm.
    val editingNow = androidx.compose.runtime.rememberUpdatedState(editing)
    fun px(dp: Float): Int = (dp * density.density).toInt()

    // UF U2 (chủ dự án 2026-12-03 09:56, theo Home): bỏ thanh tìm kiếm thì đỉnh danh sách = max(thanh trạng thái, chỗ của viên "+" / "Xong") như
    // `gridTopPx = max(statusBar, editToolbarClearancePx)` của `HomeScreen`; viên nằm GIỮA mép trên màn và hàng widget đầu, chồng lên vùng thanh trạng
    // thái (chế độ sửa ẩn thanh trạng thái, `HomeActivity.setStatusBarHidden`). Trước: hàng riêng dưới thanh trạng thái, cao theo thanh tìm kiếm.
    val pillH = px(PILL_TOUCH_DP)
    val barBottom = maxOf(topInset, pillH + px(PILL_ROW_GAP_DP))
    val scrollTop = barBottom + px(SCROLL_GAP_DP)
    val gridTop = scrollTop + px(GRID_TOP_DP) // đệm trên: chỗ cho dấu "−" của hàng đầu nhô lên
    val spanW = 4 * cells.cellWidth + 3 * cells.gutterX
    // 2026-11-24 (chủ dự án): khe NGANG giữa 2 widget nửa-hàng = lề 2 bên (cells.paddingLeft), không còn là gutterX (8dp, nhỏ hơn lề) — giữ
    // TỔNG chiều rộng khối 4 cột ([spanW], neo lề trái/phải không đổi), chỉ chia lại: ô widget hiệu dụng co lại tương ứng để chỗ cho khe lớn
    // hơn. Chỉ áp cho layout NGANG (vị trí/độ rộng widget); nội dung widget (icon, nhãn…) vẫn dùng [cells] gốc.
    val layoutCells = todayLayoutCells(cells)
    val bh = blockHeight(layoutCells) // PW: theo ô bố cục (khối vuông), cùng phép với [todaySlots]
    // 2026-11-24 (chủ dự án): khe DỌC giữa 2 hàng widget cũng = lề 2 bên — cùng [widgetGapX], y hệt khe ngang.
    val widgetGapY = cells.paddingLeft

    val entries = model.entries.toList()
    val slots = todaySlots(entries, layoutCells, gridTop, widgetGapY)
    val slotById = HashMap<Long, IntArray>(slots.size * 2).also { m -> entries.forEachIndexed { i, w -> m[w.id] = slots[i] } }
    SideEffect {
        model.layout = TodayGridModel.Layout(entries.map { it.id }, slots, scrollTop)
        model.settlePx = TodayGridModel.PUSH_SETTLE_DP * density.density // SS vòng sửa 4
    }
    val glassIds = remember(entries) { entries.take(GLASS_BUDGET).mapTo(HashSet()) { it.id } }
    val backdrop = LocalDsBackdrop.current

    BoxWithConstraints(modifier) {
        val viewportH = constraints.maxHeight
        val contentBottom = if (slots.isEmpty()) 0 else slots.maxOf { it[1] + it[3] } // ST4: cao riêng từng ô
        val contentH = maxOf(viewportH, contentBottom + bottomInset + px(GRID_BOTTOM_DP))
        // Kéo: tự cuộn khi ngón tay ở sát mép trên (đáy thanh trên cùng) / mép dưới của khung.
        val dragging = model.dragId.value != null
        LaunchedEffect(dragging) {
            if (!dragging) return@LaunchedEffect
            val edge = AUTO_SCROLL_EDGE_DP * density.density
            val step = AUTO_SCROLL_STEP_DP * density.density
            while (isActive && model.dragId.value != null) {
                androidx.compose.runtime.withFrameNanos { }
                model.tick() // SS vòng sửa 4: gộp / đổi chỗ có trễ bật cả khi ngón tay đứng yên
                val y = model.fingerViewportY
                val dy = when {
                    y < scrollTop + edge && scroll.value > 0 -> -step
                    y > viewportH - edge && scroll.value < scroll.maxValue -> step
                    else -> 0f
                }
                if (dy != 0f) {
                    val consumed = scroll.scrollBy(dy)
                    model.onDragMove(Offset(model.dragFinger.x, model.dragFinger.y + consumed), scroll.value)
                }
            }
        }
        // Widget vừa thêm (sau lần nạp đầu): cuộn cho nó lọt vào khung (đáy widget + một khoảng, sát đáy khung).
        val added = model.lastAdded.value
        // Chủ dự án 2026-11-30: widget mới có thể chen vào nửa trống ở hàng TRÊN (không còn luôn ở cuối) → cuộn cả lên lẫn xuống. Chờ bảng chọn
        // trượt xuống xong rồi mới cuộn, cuộn xong mới cho widget phình ra ([TodayGridModel.revealed]).
        LaunchedEffect(added) {
            val id = added ?: return@LaunchedEffect
            delay(ADD_REVEAL_DELAY_MS)
            val s = slotById[id]
            if (s != null) {
                val below = s[1] + s[3] + px(GRID_BOTTOM_DP) - viewportH
                val above = s[1] - scrollTop - px(GRID_TOP_DP)
                when {
                    below > scroll.value -> scroll.animateScrollTo(below)
                    above < scroll.value -> scroll.animateScrollTo(above.coerceAtLeast(0))
                }
            }
            model.revealed.value = id
        }

        // UF U2: nestedScroll đứng NGOÀI verticalScroll (cha của khung cuộn) để nhận phần kéo xuống khung không dùng hết (đang ở đầu danh sách).
        // UF U2 (chủ dự án 2026-12-03 09:45): kéo xuống ở đầu danh sách thì cả danh sách NẢY xuống theo ngón (co giãn kiểu iOS) rồi lò xo về.
        val rubberMax = LocalConfiguration.current.screenHeightDp * density.density
        val pullSearch = remember(scroll) { TodayPullSearch(scroll, with(density) { PULL_SEARCH_TRIGGER_DP.dp.toPx() }) }
        pullSearch.rubberMax = rubberMax
        pullSearch.enabled = { !editingNow.value && actions.pullSearchEnabled() }
        pullSearch.onTrigger = actions.onPullSearch
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(pullSearch)
                .graphicsLayer { translationY = pullSearch.offset }
                .verticalScroll(scroll, enabled = !dragging)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { contentH.toDp() })
                    .todayGestures(model, state, scroll, { editingNow.value }, actions) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            ) {
                // Widget đang rời (vừa xóa): thu nhỏ + mờ tại chỗ rồi mới gỡ.
                model.leaving.forEach { leaving ->
                    key("leaving-${leaving.widget.id}") {
                        TodayLeaving(model, leaving, cells, layoutCells, bh, widgetGapY, apps, icons)
                    }
                }
                entries.forEach { w ->
                    key(w.id) {
                        val s = slotById.getValue(w.id)
                        CompositionLocalProvider(LocalDsBackdrop provides if (w.id in glassIds) backdrop else null) {
                            TodayEntry(
                                model = model,
                                widget = w,
                                slot = s,
                                cells = cells,
                                editing = editing,
                                apps = apps,
                                icons = icons,
                                actions = actions,
                                scroll = scroll,
                                fadeLine = barBottom.toFloat(),
                                settled = { state.swipeProgress.floatValue >= 1f } // SS: Today mở hẳn = ngăn xếp vừa hiện ra
                            )
                        }
                    }
                }
            }
        }

        // Hàng trên cùng (cố định trên khung cuộn). UF U2 (chủ dự án 2026-12-03): bỏ thanh tìm kiếm, hàng vẫn GIỮ CHỖ như Home chừa chỗ viên
        // edit mode: ngoài chế độ sửa để trống, chế độ sửa có viên "+" / "Xong"; danh sách không dịch khi vào / ra sửa. Tìm kiếm mở bằng vuốt xuống
        // ở đầu danh sách ([todayPullSearch]).
        val left = cells.paddingLeft
        if (editing) {
            val pillTop = maxOf(0, gridTop / 2 - pillH / 2) // như editToolbarTopPaddingPx của HomeScreen
            TodayPill(
                "+", TITLE_PLUS_SP, padH = 0f,
                description = stringResource(R.string.wp_add_widget),
                onClick = actions.onAdd,
                modifier = Modifier.offset { IntOffset(left, pillTop) }
            )
            Box(
                Modifier
                    .offset { IntOffset(left, pillTop) }
                    .width(with(density) { spanW.toDp() }),
                contentAlignment = Alignment.TopEnd
            ) {
                TodayPill(stringResource(R.string.home_done), TITLE_DONE_SP, padH = PILL_PADDING_H_DP, onClick = actions.onDone)
            }
        }
    }
}

/** Một widget của danh sách: vị trí lò xo (FLIP khi đổi thứ tự), phình ra khi vừa thêm, bám ngón tay khi kéo, rung + dấu "−" ở chế độ sửa. */
@Composable
private fun TodayEntry(
    model: TodayGridModel,
    widget: TodayWidget,
    slot: IntArray,
    cells: GridMetrics.Cells,
    editing: Boolean,
    apps: List<AppItem>?,
    icons: HomeIcons,
    actions: TodayActions,
    scroll: ScrollState,
    fadeLine: Float,
    /** SS Task 6/7: Today đã mở hẳn (chấm của ngăn xếp hiện một lúc, Xoay vòng thông minh xét). */
    settled: () -> Boolean = { true }
) {
    val density = LocalDensity.current
    val target = Offset(slot[0].toFloat(), slot[1].toFloat())
    val pos = model.positionOf(widget.id, target)
    val dragged = model.dragId.value == widget.id
    // SS vòng sửa 4: vừa thả gộp vào ngăn xếp: co vào thẻ đích rồi mờ (như app co vào ô thư mục), không về ô cũ.
    val into = remember { Animatable(1f) }
    // Widget vừa thả còn đang bay về ô: vẽ trên các widget khác (trước đây hạ zIndex ngay lúc thả nên bay luồn dưới widget kề).
    var landing by remember { mutableStateOf(false) }
    LaunchedEffect(target, dragged) {
        if (dragged) return@LaunchedEffect
        if (model.dropId == widget.id) {
            landing = true
            pos.snapTo(model.dropAt) // vừa thả: từ chỗ ngón tay về đúng ô mới bằng lò xo REORDER
            model.dropId = null
            val targetTopLeft = model.stackDropping.value?.takeIf { it.first == widget.id }?.second?.let(model::slotTopLeft)
            if (targetTopLeft != null) {
                launch { into.animateTo(0f, tween(STACK_DROP_MS)) }
                pos.animateTo(targetTopLeft, spring(dampingRatio = REORDER_DAMPING, stiffness = REORDER_STIFFNESS))
                // Không gộp được (ghi lỗi, dữ liệu không đổi): hiện lại và về ô của mình.
                delay(STACK_DROP_GIVE_UP_MS)
                if (model.stackDropping.value?.first == widget.id) model.stackDropping.value = null
                into.snapTo(1f)
            }
        } else {
            val wait = model.slideDelayUntil - android.os.SystemClock.uptimeMillis()
            if (wait > 0) delay(wait) // widget bị xóa: các widget sau dời lên SAU một nhịp
        }
        try {
            pos.animateTo(target, spring(dampingRatio = REORDER_DAMPING, stiffness = REORDER_STIFFNESS))
        } finally {
            landing = false
        }
    }
    val appear = remember { Animatable(if (model.consumePopIn(widget.id)) 0f else 1f) }
    // Widget vừa thêm bằng bảng chọn: chờ cuộn tới nó xong mới phình ra (có giới hạn chờ, phòng khi không cuộn được).
    val waitReveal = remember { model.lastAdded.value == widget.id }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            if (waitReveal) withTimeoutOrNull(ADD_REVEAL_TIMEOUT_MS) { snapshotFlow { model.revealed.value }.first { it == widget.id } }
            appear.animateTo(1f, tween(ENTER_MS, easing = OvershootEasing))
        }
    }
    val lift = remember { Animatable(1f) }
    LaunchedEffect(dragged) { lift.animateTo(if (dragged) DRAG_SCALE else 1f, tween(DRAG_SCALE_MS)) }
    val widthDp = with(density) { slot[2].toDp() }
    val heightDp = with(density) { slot[3].toDp() } // ST4: 4 × 4 cao 2 khối + khe
    Box(
        Modifier
            .zIndex(if (dragged || landing || model.dropId == widget.id) 1f else 0f)
            .offset {
                // Sửa lỗi nháy (chủ dự án 2026-11-30): khung vừa thả, effect chưa kịp `snapTo(dropAt)` nên [pos] còn ở ô CŨ (trước lúc kéo) → widget
                // hiện một khung ở chỗ cũ rồi mới bay từ tay về. Khung đó vẽ luôn ở chỗ thả.
                // Sửa lỗi đứng (log 2026-11-30: hoạt ảnh bay chạy ngay nhưng widget đứng yên ~750 ms): ĐỌC pos.value TRƯỚC, kể cả khi không dùng.
                // Lambda này chỉ chạy lại khi State nó đã đọc đổi; nhánh dropId trả dropAt mà không đọc pos → hoạt ảnh bay không làm nó chạy lại.
                val animated = pos.value
                val p = when {
                    dragged -> model.dragTopLeft
                    model.dropId == widget.id -> model.dropAt
                    else -> animated
                }
                IntOffset(p.x.toInt(), p.y.toInt())
            }
            .requiredSize(widthDp, heightDp)
            .graphicsLayer {
                // Mờ theo phần widget đã cuộn lên quá đáy thanh trên cùng (không mờ widget đang kéo).
                val animatedY = pos.value.y // đọc trước (xem offset ở trên)
                val top = (if (dragged) model.dragTopLeft.y else if (model.dropId == widget.id) model.dropAt.y else animatedY) - scroll.value
                val passed = fadeLine - top
                alpha = if (dragged || passed <= 0f) 1f else (1f - passed / (size.height * FADE_FRACTION)).coerceIn(0f, 1f)
            }
            .graphicsLayer {
                val a = appear.value
                val m = into.value
                val s = (ENTER_SCALE + (1f - ENTER_SCALE) * a) * lift.value * (STACK_DROP_SCALE + (1f - STACK_DROP_SCALE) * m)
                scaleX = s
                scaleY = s
                alpha = (a * m).coerceIn(0f, 1f)
            }
            .homeJiggle(editing && !dragged, WIDGET_JIGGLE_SCALE)
            .graphicsLayer { if (actions.hiddenStackId() == widget.id) alpha = 0f } // SS Task 6
    ) {
        // SS Task 6: đích gộp ngăn xếp: nội dung mờ, chỉ còn lớp kính phóng to (như Home).
        StackHoverCard(model.mergeTargetId.value == widget.id) {
            TodayWidgetContent(widget, cells, editing, apps, icons, actions, settled = settled)
        }
    }
}

/** Widget vừa bị xóa: thu về [EXIT_SCALE] và mờ trong [EXIT_MS] tại chỗ cũ rồi gỡ khỏi danh sách rời. */
@Composable
private fun TodayLeaving(
    model: TodayGridModel,
    leaving: TodayGridModel.Leaving,
    cells: GridMetrics.Cells,
    layoutCells: GridMetrics.Cells,
    blockH: Int,
    gapY: Int,
    apps: List<AppItem>?,
    icons: HomeIcons
) {
    val density = LocalDensity.current
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        exit.animateTo(1f, tween(EXIT_MS, easing = AccelerateEasing))
        model.leaving.remove(leaving)
    }
    val w = if (leaving.widget.wide) 4 * layoutCells.cellWidth + 3 * layoutCells.gutterX else 2 * layoutCells.cellWidth + layoutCells.gutterX
    Box(
        Modifier
            .offset { IntOffset(leaving.at.x.toInt(), leaving.at.y.toInt()) }
            .requiredSize(with(density) { w.toDp() }, with(density) { (if (leaving.widget.tall) 2 * blockH + gapY else blockH).toDp() }) // ST4
            .graphicsLayer {
                val s = 1f - (1f - EXIT_SCALE) * exit.value
                scaleX = s
                scaleY = s
                alpha = 1f - exit.value
            }
    ) {
        TodayWidgetContent(leaving.widget, cells, editing = false, apps = apps, icons = icons, actions = null)
    }
}

/** Nội dung một widget: ô widget tự vẽ (cùng ô với Home) hoặc thẻ "App gần đây"; dấu "−" ở chế độ sửa (hỏi xác nhận rồi mới xóa). */
@Composable
private fun TodayWidgetContent(
    widget: TodayWidget,
    cells: GridMetrics.Cells,
    editing: Boolean,
    apps: List<AppItem>?,
    icons: HomeIcons,
    actions: TodayActions?,
    settled: () -> Boolean = { true }
) {
    val kind = widget.builtin
    if (widget.isStack) {
        // SS Task 6: ngăn xếp: cùng ô với Home, vẽ kín khung (ô Today đã là thẻ); chấm ra khe giữa hai cột (= lề).
        val stack = remember(widget) { widget.asPlacedStack() }
        if (stack != null) {
            HomeStackCell(
                stack,
                state = actions?.stackState?.invoke(widget.id),
                gapXPx = cells.paddingLeft,
                cardFrame = false,
                editMode = editing,
                isPageSettled = settled,
                onChildClick = if (editing || actions == null) null else ({ child -> actions.onWidgetClick(child.kind, child.itemId) }),
                onPageChanged = { childId, manual -> actions?.onStackPageChanged?.invoke(widget.id, childId, manual) },
                onArrive = { actions?.onStackArrive?.invoke(stack) }
            )
        }
    } else if (widget.isRecents) {
        TodayRecentsCard(
            columns = if (widget.wide) 4 else 2,
            apps = apps,
            icons = icons,
            interactive = !editing && actions != null,
            onAppClick = { app, rect -> actions?.onAppClick?.invoke(app, rect) }
        )
    } else if (kind != null) {
        val placed = remember(widget) { PlacedWidget(widget.id, GridPosition(0, 0, widget.spanX, widget.spanY), kind) }
        HomeWidgetCell(placed, onClick = if (editing || actions == null) null else ({ actions.onWidgetClick(kind, widget.id) }))
    } else if (widget.isAppWidget) {
        // TA: widget app khác — cùng ô với Home (thẻ kính + AppWidgetHostView của LocalHostedWidgets, một view mỗi id).
        val placed = remember(widget) {
            PlacedAppWidget(widget.id, GridPosition(0, 0, widget.spanX, widget.spanY), widget.appWidgetId!!, widget.provider!!)
        }
        HomeAppWidgetCell(placed)
        // Chế độ sửa / bản đang rời: lớp trên cùng nhận chạm thay host view (anh em trên cùng bị chạm thì host view không nhận gì), KHÔNG tiêu thụ
        // nên nhấn giữ để kéo (pass Initial của lưới) và cuộn dọc vẫn chạy.
        if (editing || actions == null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
        }
    }
    if (actions != null) { // B11: luôn dựng, ẩn/hiện có hoạt ảnh theo edit mode của Today
        val r = cells.iconSize * MINUS_BADGE_RATIO / 2f // tâm dấu ở (r/2, r/2) của thẻ, như widget trên lưới Home
        HomeRemoveBadge(cells.iconSize, r / 2f, r / 2f, stringResource(R.string.widget_remove_title), visible = editing) { actions.onRemove(widget.id) }
    }
}

/**
 * Cử chỉ của lưới (như `TodayGridLayout.dispatchTouchEvent`), xét ở pass Initial nên thấy cả chạm trên widget lẫn chỗ trống:
 * - nhấn giữ đủ lâu (không trôi): rung, vào chế độ sửa; từ đó nuốt mọi sự kiện (widget không nhận bấm, khung cuộn không cuộn);
 * - nhấn giữ trên một widget rồi trôi quá slop: kéo đổi chỗ, thả thì ghi thứ tự mới;
 * - chạm nhanh vào chỗ trống ở chế độ sửa: thoát chế độ sửa. Trôi trước khi giữ đủ lâu: nhường cho khung cuộn / widget.
 */
private fun Modifier.todayGestures(
    model: TodayGridModel,
    state: HomeTodayState,
    scroll: ScrollState,
    isEditing: () -> Boolean,
    actions: TodayActions,
    haptic: () -> Unit
): Modifier = pointerInput(model) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val badgeReach = BADGE_REACH_DP * density
        val pressed = model.entryAt(down.position, badgeReach)
        val slop = viewConfiguration.touchSlop
        var moved = false
        var lifted = false
        val waited = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    lifted = true
                    break
                }
                if ((change.position - down.position).getDistance() > slop) {
                    moved = true
                    break
                }
            }
        }
        if (waited != null) {
            if (lifted && !moved && isEditing() && pressed == null) actions.onDone() // chạm chỗ trống thì thoát chế độ sửa
            // SA Q10 (như iOS): chạm ngăn xếp ở chế độ sửa mở "Sửa ngăn xếp"; chạm trúng dấu "−" vẫn là xóa (ô dấu tự xử lý).
            val tappedStack = pressed?.takeIf { it.isStack }
            if (lifted && !moved && isEditing() && tappedStack != null && !model.inCornerBadge(tappedStack.id, down.position, BADGE_TAP_DP * density)) {
                model.slotRect(tappedStack.id, scroll.value)?.let { actions.onStackEditTap(tappedStack.id, it) }
            }
            return@awaitEachGesture
        }
        // Nhấn giữ: cuộn không được cướp chuỗi chạm này, Today không đóng bằng vuốt ngang.
        state.isHolding = true
        haptic()
        // SS Task 6: nhấn giữ ngăn xếp ngoài chế độ sửa → menu riêng; giữ rồi kéo tiếp thì vào chế độ sửa và kéo (đóng menu).
        val stackMenu = !isEditing() && pressed?.isStack == true
        if (stackMenu) {
            model.slotRect(pressed!!.id, scroll.value)?.let { actions.onStackLongPress(pressed.id, it) }
        } else if (!isEditing()) actions.onEnterEditMode()
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                event.changes.forEach { it.consume() }
                if (change == null || !change.pressed) break
                if (model.dragId.value == null) {
                    if (pressed != null && (change.position - down.position).getDistance() > slop) {
                        if (stackMenu) actions.onEnterEditMode() // SS: menu đóng trong enterTodayEditMode
                        model.startDrag(pressed, down.position, change.position, scroll.value)
                    }
                } else {
                    model.onDragMove(change.position, scroll.value)
                }
            }
        } finally {
            state.isHolding = false
            val stackDrop = model.stackDrop() // SS Task 6: thả vào giữa widget / ngăn xếp cùng cỡ = gộp
            val order = model.endDrag()
            if (stackDrop != null) actions.onStackIntent(stackDrop.first, stackDrop.second) else order?.let(actions.onReorder)
        }
    }
}

/**
 * TV-3 — thẻ widget "App gần đây" (bản Compose của `RecentsWidgetView`): thẻ kính CARD bo `min(rộng, cao) × 0,12` chứa lưới [columns] × 2 app mở
 * gần đây (lưới riêng của thẻ, `GridMetrics` tự chừa lề). [apps] null = đang tải (thẻ trống), rỗng = chưa mở app nào (dòng chữ), có app = tối đa
 * [columns] × 2 ô. [interactive] false (chế độ sửa, bản xem trước): ô app không bấm được.
 *
 * WC W4 (chủ dự án 2026-12-02): widget "App gần đây" luôn KHÔNG nhãn tên app (Home, Today, bảng chọn; chỉ "App gần đây" của Spotlight, không phải
 * widget, có nhãn). Trước đây nhận `showLabels` của lưới Home: thẻ 4 × 2 tự ẩn nhãn vì ô nhỏ (`GridMetrics` ẩn dưới LABEL_MIN_SCALE), thẻ 2 × 2 thì
 * còn nhãn — không nhất quán.
 */
@Composable
internal fun TodayRecentsCard(
    columns: Int,
    apps: List<AppItem>?,
    icons: HomeIcons,
    interactive: Boolean,
    flatColor: Color? = null,
    onAppClick: (AppItem, ScreenRect?) -> Unit = { _, _ -> }
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth
        val hPx = if (constraints.hasBoundedHeight) constraints.maxHeight else wPx * RECENTS_ROWS / columns
        val radius = with(density) { minOf(wPx, hPx).toDp() } * RECENTS_CORNER_RATIO
        val card = if (flatColor != null) {
            Modifier.clip(RoundedCornerShape(radius)).background(flatColor)
        } else {
            Modifier.dsGlass(DsSurface.CARD, DsCorner.Fixed(radius.value, glass = true))
        }
        val inner = remember(columns, wPx, hPx) { GridMetrics(columns, RECENTS_ROWS, showLabels = false).measure(wPx, hPx, density.density) } // WC W4
        Box(Modifier.fillMaxSize().then(card)) {
            val shown = apps?.take(columns * RECENTS_ROWS)
            if (shown != null && shown.isEmpty()) {
                BasicText(
                    stringResource(R.string.today_recents_empty),
                    style = TextStyle(
                        fontFamily = LocalDsFontFamily.current,
                        color = Color.White.copy(alpha = RECENTS_EMPTY_ALPHA),
                        fontSize = if (columns >= 4) 15.sp else 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp)
                )
            }
            if (shown != null && inner != null) {
                shown.forEachIndexed { i, app ->
                    key(app.key) {
                        val x = inner.paddingLeft + (i % columns) * (inner.cellWidth + inner.gutterX)
                        val y = inner.paddingTop + (i / columns) * (inner.cellHeight + inner.gutterY)
                        gambi.global.os26launcher.ui.home.compose.HomeAppCell(
                            app, inner, icons,
                            modifier = Modifier
                                .offset { IntOffset(x, y) }
                                .requiredSize(with(density) { inner.cellWidth.toDp() }, with(density) { inner.cellHeight.toDp() }),
                            editMode = !interactive, // tắt bấm (chế độ sửa / xem trước); không có dấu "−" vì onRemove = null
                            onClick = onAppClick
                        )
                    }
                }
            }
        }
    }
}

/** Viên "+" / "Xong" của chế độ sửa: cùng kiểu viên nang của thanh edit mode Home, nhỏ hơn (vùng chạm [PILL_TOUCH_DP], chủ dự án 2026-11-20). */
@Composable
private fun TodayPill(
    text: String,
    sizeSp: Float,
    padH: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(PILL_TOUCH_DP.dp)
            .widthIn(min = PILL_MIN_WIDTH_DP.dp)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .height(dimensionResource(R.dimen.home_edit_pill_height))
                .widthIn(min = PILL_MIN_WIDTH_DP.dp)
                // DW (chủ dự án 2026-11-25): kính thật như viên "Sửa" / "Xong" của edit mode Home (`EditPill`), thay nền đen `search_scrim`.
                // Lấy mẫu nền của Today (LocalDsBackdrop); dưới API 31: kính mờ tĩnh / bề mặt CONTROL.
                .dsGlass(DsSurface.CONTROL, DsCorner.Pill, realGlass = true, lensScale = PILL_LENS_SCALE)
                .padding(horizontal = padH.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(text, style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = sizeSp.sp, fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * UF U2 (chủ dự án 2026-12-03) — kéo xuống ở ĐẦU danh sách Today:
 * - **Nảy (09:45):** phần kéo xuống mà khung cuộn không dùng được (đang ở đầu) bị TIÊU THỤ thành độ dời [offset] của cả danh sách, co giãn kiểu iOS
 *   (`(1 − 1 / (x × 0,55 / d + 1)) × d`, d = chiều cao màn [rubberMax]); kéo ngược lên thì trả độ dời trước khi cuộn; nhấc ngón thì lò xo về 0.
 *   Vì đã tiêu thụ nên hiệu ứng kéo giãn mặc định của Android không chạy chồng.
 * - **Mở tìm kiếm:** quãng ngón kéo (chưa co giãn) đủ [trigger] (64 dp như `HomeSearchSwipe`) thì gọi [onTrigger] một lần mỗi cử chỉ, chỉ khi [enabled]
 *   (ngoài chế độ sửa, công tắc "Vuốt xuống để tìm kiếm" bật). Nảy vẫn có khi tắt.
 * Ngăn xếp (pager dọc) ở trang đầu vuốt xuống cũng chuyền phần dư lên đây (chấp nhận, ghi ở plan UF).
 */
private class TodayPullSearch(private val scroll: ScrollState, private val trigger: Float) : NestedScrollConnection {
    var enabled: () -> Boolean = { false }
    var onTrigger: () -> Unit = {}
    var rubberMax = 1f

    /** Độ dời hiện của danh sách (px, ≥ 0); chỉ đọc trong `graphicsLayer` nên không recompose mỗi khung. */
    var offset by mutableFloatStateOf(0f)
        private set
    private var pulled = 0f // quãng ngón kéo xuống (chưa co giãn)
    private var fired = false

    private fun rubber(x: Float): Float = (1f - 1f / (x * RUBBER_COEFF / rubberMax + 1f)) * rubberMax

    /** Ngược của [rubber]: quãng ngón ứng với độ dời [y]. */
    private fun unrubber(y: Float): Float = if (y >= rubberMax) pulled else rubberMax * (1f / (1f - y / rubberMax) - 1f) / RUBBER_COEFF

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Đang nảy mà kéo lên: thu độ dời trước, khung cuộn chưa cuộn.
        if (source != NestedScrollSource.UserInput || offset <= 0f || available.y >= 0f) return Offset.Zero
        val next = (offset + available.y).coerceAtLeast(0f)
        val used = next - offset
        offset = next
        pulled = if (next == 0f) 0f else unrubber(next)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (available.y > 0f && scroll.value == 0) {
            pulled += available.y
            offset = rubber(pulled)
            if (!fired && pulled >= trigger && enabled()) {
                fired = true
                onTrigger()
            }
            return Offset(0f, available.y)
        }
        if (consumed.y != 0f || available.y < 0f) pulled = 0f
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        pulled = 0f
        fired = false
        if (offset <= 0f) return Velocity.Zero
        androidx.compose.animation.core.animate(offset, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f)) { v, _ -> offset = v }
        return available // đang nảy về: không cho fling cuộn tiếp
    }

    private companion object {
        /** Hệ số co giãn của UIScrollView (iOS). */
        const val RUBBER_COEFF = 0.55f
    }
}

/** UF U2: ngưỡng vuốt xuống mở tìm kiếm (= `SEARCH_TRIGGER_DP` của `HomeSearchSwipe`). */
private const val PULL_SEARCH_TRIGGER_DP = 64f

private val OvershootEasing = Easing { OvershootInterpolator(ENTER_OVERSHOOT).getInterpolation(it) }
private val AccelerateEasing = Easing { AccelerateInterpolator().getInterpolation(it) }

/** CHỈNH TAY (chủ dự án 2026-11-20 "co lại"): vùng chạm cao 44dp -> hình viên 28dp, chữ nhỏ hơn Home. */
private const val PILL_TOUCH_DP = 44f

/** DW: như `EDIT_PILL_LENS_SCALE` của Home: viên thấp nên khúc xạ thu nửa. */
private const val PILL_LENS_SCALE = 0.5f
private const val PILL_MIN_WIDTH_DP = 44f
private const val PILL_PADDING_H_DP = 14f
private const val TITLE_PLUS_SP = 18f
private const val TITLE_DONE_SP = 13f

/** CHỈNH TAY: khoảng từ thanh trên cùng tới khung cuộn, đệm trên (chỗ cho dấu "−") và đệm dưới của danh sách widget. */
private const val SCROLL_GAP_DP = 4f

/** UF U2: khe dưới viên "+" / "Xong" khi chừa chỗ cho chúng ở đỉnh (như `home_edit_pill_gap`). */
private const val PILL_ROW_GAP_DP = 2f
private const val GRID_TOP_DP = 12f
private const val GRID_BOTTOM_DP = 24f

private const val DRAG_SCALE = 1.04f
private const val DRAG_SCALE_MS = 150

/** CHỈNH TAY: widget bị xóa thu về [EXIT_SCALE] và mờ trong [EXIT_MS]; các widget sau bắt đầu dời sau `TodayGridModel.EXIT_SLIDE_DELAY_MS`. */
private const val EXIT_SCALE = 0.3f
private const val EXIT_MS = 220
private const val ADD_REVEAL_DELAY_MS = 280L // widget mới: chờ bảng chọn trượt xuống xong rồi mới cuộn tới
private const val ADD_REVEAL_TIMEOUT_MS = 1500L
private const val STACK_DROP_MS = 220 // SS vòng sửa 4: ảnh kéo co vào ngăn xếp đích
private const val STACK_DROP_SCALE = 0.6f
private const val STACK_DROP_GIVE_UP_MS = 1500L

/** CHỈNH TAY: widget mới phình từ [ENTER_SCALE] trong [ENTER_MS], nảy nhẹ. */
private const val ENTER_SCALE = 0.4f
private const val ENTER_MS = 320
private const val ENTER_OVERSHOOT = 1.2f

/** CHỈNH TAY: dải sát mép trên/dưới khung cuộn để tự cuộn khi kéo, và quãng cuộn mỗi khung hình. */
private const val AUTO_SCROLL_EDGE_DP = 56f
private const val AUTO_SCROLL_STEP_DP = 6f

/** CHỈNH TAY: widget mờ hết khi đã cuộn qua đáy thanh tìm kiếm chừng này phần chiều cao của nó. */
private const val FADE_FRACTION = 0.5f

/** Lò xo REORDER (`SpringProgress.Spec.REORDER` 300/0.85), dùng chung với Home. */
private const val REORDER_STIFFNESS = 300f
private const val REORDER_DAMPING = 0.85f

/** Dấu "−" nhô ra ngoài góc trên-trái widget: chạm trong khoảng này quanh góc vẫn tính là chạm vào widget (không thoát chế độ sửa). */
private const val BADGE_REACH_DP = 12f
/** SA Q10: chạm cách góc trên trái thẻ dưới chừng này coi là chạm dấu "−" (vùng chạm 48 dp của dấu nằm quanh góc). */
private const val BADGE_TAP_DP = 36f

private const val GLASS_BUDGET = 4
private const val RECENTS_ROWS = 2
private const val RECENTS_CORNER_RATIO = 0.12f
private const val RECENTS_EMPTY_ALPHA = 0.8f
