package gambi.global.os26launcher.ui.home.compose

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.min
import gambi.global.os26launcher.core.designsystem.DsCorner
import gambi.global.os26launcher.core.designsystem.DsSurface
import gambi.global.os26launcher.core.glass.compose.dsGlass
import gambi.global.os26launcher.domain.layout.WidgetCardFrame
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.model.WidgetKind
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import gambi.global.os26launcher.ui.widget.BatteryWidgetHub
import gambi.global.os26launcher.ui.widget.ScreenTimeWidgetHub
import gambi.global.os26launcher.ui.widget.PHOTO_SWAP_SECONDS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import gambi.global.os26launcher.ui.widget.WidgetRenderers
import gambi.global.os26launcher.ui.widget.WidgetTicker
import java.time.ZonedDateTime
import java.util.Locale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import gambi.global.os26launcher.core.glass.GlassRole
import gambi.global.os26launcher.core.glass.compose.dsFrosted
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import gambi.global.os26launcher.R
import gambi.global.os26launcher.ui.widget.WeatherWidgetHub

/**
 * JH1 Task 3 — widget tự vẽ (đồng hồ, lịch, thời tiết, ảnh) trên Home Compose. Nội dung do CHÍNH `WidgetRenderer` của Home View vẽ lên canvas
 * của Compose (JH1 phương án A), nên hai Home trùng điểm ảnh. Thẻ nền là kính thật CARD (JH1 D4), bo `min(rộng, cao) × 0.12` như
 * `IconCellView.WIDGET_CORNER_RATIO`.
 *
 * Nhịp phút lấy từ `WidgetTicker` (cùng nguồn với ô View): mỗi nhịp tăng [tick], composition gọi lại `prepare` (dựng chuỗi, bố cục — không
 * cấp phát trong lúc vẽ, luật GL Task 6) rồi `drawBehind` đọc giá trị mới nên vẽ lại.
 */
@Composable
internal fun HomeWidgetCell(widget: PlacedWidget, onClick: (() -> Unit)? = null, gapXPx: Int? = null, stackHover: Boolean = false, gapYPx: Int = 0) {
    if (gapXPx == null) {
        WidgetCardContent(widget, onClick)
        return
    }
    // PW (chủ dự án 2026-11-25): thẻ widget luôn vuông (2 × 2) / cao bằng thẻ 2 × 2 (4 × 2) / cao 2 thẻ + khe hàng (4 × 4, ST4) trong vùng ô, xem [cardFrame].
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frame = cardFrame(constraints.maxWidth, constraints.maxHeight, widget.position.spanX, widget.position.spanY, gapXPx, gapYPx)
        val density = LocalDensity.current
        Box(
            Modifier
                .offset { IntOffset(frame.left, frame.top) }
                .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() })
        ) { StackHoverCard(stackHover) { WidgetCardContent(widget, onClick) } }
    }
}

/**
 * SS (D1) + vòng sửa R1 (chủ dự án 2026-11-30): widget / ngăn xếp đang là đích gộp ngăn xếp: widget vẫn hiện nguyên, một tấm kính lớn hơn thẻ
 * (dư ĐỀU bốn phía, mỗi phía [STACK_HOVER_MARGIN] × cạnh ngắn — SA vòng sửa R1: phóng theo tỉ lệ thì thẻ dẹt dư ngang dày hơn dư dọc) hiện SAU nó, phóng 0,6 → 1 bằng lò xo HOVER (900 / 0.6), cùng kiểu kính với tấm sau app đích khi sắp tạo thư mục
 * (`dsFrosted(GlassRole.FOLDER_CELL)`, `HomeAppCell`). Hết hover thì thu về. Tấm kính tràn ra ngoài ô (không bị cắt).
 */
@Composable
internal fun StackHoverCard(hover: Boolean, content: @Composable () -> Unit) {
    val t by animateFloatAsState(if (hover) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "stackHover")
    // Chỉ tấm kính căn giữa; nội dung giữ căn trên-trái: ở Today, dấu "−" của widget nằm TRONG [content] (căn giữa thì dấu lệch vào giữa thẻ).
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (t > 0f) {
            val margin = minOf(maxWidth, maxHeight) * STACK_HOVER_MARGIN
            val w = maxWidth + margin * 2
            val h = maxHeight + margin * 2
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredSize(w, h)
                    .graphicsLayer {
                        val s = 0.6f + 0.4f * t
                        scaleX = s
                        scaleY = s
                        alpha = t.coerceIn(0f, 1f)
                    }
                    .dsFrosted(GlassRole.FOLDER_CELL, RoundedCornerShape(widgetRadius(w, h)))
            )
        }
        content()
    }
}

/**
 * SS R1 + SA R1: tấm kính hover gộp dư ra mỗi phía chừng này × cạnh ngắn của thẻ (thẻ vuông: lớn hơn thẻ 1,1 lần như trước; tấm của thư mục là
 * 1,25 × icon, thẻ widget lớn nên ít hơn).
 */
private const val STACK_HOVER_MARGIN = 0.05f

@Composable
internal fun WidgetCardContent(widget: PlacedWidget, onClick: (() -> Unit)?) {
    // WF Task 1: "App gần đây" vẽ bằng Compose; [onClick] null (edit mode, ảnh kéo) = ô app không bấm được.
    if (widget.kind == WidgetKind.RECENTS) HomeRecentsWidget(widget, interactive = onClick != null)
    else RendererWidgetCell(widget, onClick)
}

/**
 * PW (chủ dự án 2026-11-25), SA (C1, R2), ST4 (2026-12-02) — khung THẺ của mọi widget (tự vẽ, widget app, ngăn xếp) trong vùng ô [widthPx] ×
 * [heightPx]: 2 × 2 / 4 × 2 / 4 × 4 là thẻ vuông kiểu iOS, cỡ khác cả vùng ô. Hình học ở [WidgetCardFrame] (có test); [gapXPx] / [gapYPx] là khe cột
 * / khe hàng của lưới đang vẽ (khe hàng chỉ dùng cho 4 × 4). Dùng chung cho lưới Home, ảnh kéo, bóng và dấu "−".
 */
internal fun cardFrame(widthPx: Int, heightPx: Int, spanX: Int, spanY: Int, gapXPx: Int, gapYPx: Int): IntRect =
    WidgetCardFrame.of(widthPx, heightPx, spanX, spanY, gapXPx, gapYPx).let { IntRect(it.left, it.top, it.right, it.bottom) }

@Composable
private fun RendererWidgetCell(widget: PlacedWidget, onClick: (() -> Unit)?) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT // đọc theo cấu hình (quan sát được); ROOT chỉ là dự phòng
    val spanX = widget.position.spanX
    val spanY = widget.position.spanY
    val renderer = remember(widget.kind, spanX, spanY) { WidgetRenderers.create(context, widget.kind, spanX, spanY) }
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(renderer) {
        val tickable = object : WidgetTicker.Tickable {
            override fun tickWidget() {
                tick++
            }
        }
        WidgetTicker.register(context, tickable)
        // BW: widget Pin đang hiện thì hub nghe pin (gỡ khi không còn widget Pin nào hiện).
        val battery = widget.kind == WidgetKind.BATTERY
        if (battery) BatteryWidgetHub.acquire(context)
        // ST: widget Screen Time đang hiện thì hub đọc thời gian dùng máy (tối đa 1 lần / phút).
        val screenTime = widget.kind == WidgetKind.SCREEN_TIME
        if (screenTime) ScreenTimeWidgetHub.acquire()
        // CM: Lịch 4 × 2 đang hiện thì hub đọc sự kiện hôm nay (mỗi phút, và ngay khi lịch đổi).
        val events = widget.kind == WidgetKind.CALENDAR && widget.position.spanX >= 4
        if (events) gambi.global.os26launcher.ui.widget.CalendarEventsHub.acquire()
        onDispose {
            WidgetTicker.unregister(tickable)
            if (battery) BatteryWidgetHub.release()
            if (screenTime) ScreenTimeWidgetHub.release()
            if (events) gambi.global.os26launcher.ui.widget.CalendarEventsHub.release()
        }
    }
    // PF (2026-12-03): nhịp riêng của widget chỉ chạy khi trang của nó đang hiện trên màn và ngón tay không kéo pager ([LocalWidgetLive]); vào lại
    // trạng thái đó thì vẽ ngay một lần cho đúng giờ / ảnh.
    val live = LocalWidgetLive.current
    // Widget Ảnh: đổi ảnh mỗi PHOTO_SWAP_SECONDS giây (nhịp phút của WidgetTicker quá thưa), chỉ khi màn đang hiện (STARTED); canh đúng ranh giới
    // khung giờ treo tường để mọi widget Ảnh đổi cùng lúc và khớp chỉ số ảnh renderer tính.
    if (widget.kind == WidgetKind.PHOTO) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, live) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val periodMs = PHOTO_SWAP_SECONDS * 1000L
                suspend fun swapLoop(): Nothing {
                    while (true) {
                        delay(periodMs - System.currentTimeMillis() % periodMs + SWAP_EDGE_MS)
                        tick++
                    }
                }
                snapshotFlow { live.value }.collectLatest { on ->
                    if (on) {
                        tick++ // PF: có thể đã qua ranh giới đổi ảnh lúc trang không hiện
                        swapLoop()
                    }
                }
            }
        }
    }
    // CK (chủ dự án 2026-12-02 15:01): đồng hồ có kim giây: vẽ lại ở mỗi ranh giới giây, chỉ khi màn đang hiện (STARTED); rời màn / ô rời composition
    // thì dừng. Renderer có lối nhanh (chỉ dựng lại kim giây khi phút chưa đổi). PF: mọi ô nghe chung [SecondTicker] (cùng một khung mỗi giây).
    if (renderer.ticksEverySecond()) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(renderer, lifecycle, live) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow { live.value }.collectLatest { on ->
                    if (on) {
                        tick++ // PF: kim đứng lúc trang không hiện / đang vuốt: nhảy về đúng giây ngay khi dừng
                        SecondTicker.seconds.collect { tick++ }
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val is24h = DateFormat.is24HourFormat(context)
        // Dựng lại khi cỡ, nhịp phút, ngôn ngữ hoặc kiểu giờ đổi; bindItem trước prepare như IconCellView.bindWidget (WX Task 5).
        val description = remember(renderer, widget.itemId, widthPx, heightPx, tick, locale, is24h) {
            renderer.bindItem(widget.itemId)
            renderer.prepare(widthPx, heightPx, density.density, ZonedDateTime.now(), locale, is24h)
            renderer.contentDescription()
        }
        // Hiệu ứng của renderer (crossfade widget Ảnh): sau mỗi lần prepare, vẽ lại từng frame tới khi renderer báo xong.
        // PF (2026-12-03, đo `idle` Live 4: 20 khung / 10 giây = 2 khung mỗi nhịp kim giây): không hiệu ứng thì KHÔNG vẽ thêm khung nào (trước là
        // do-while: luôn thêm 1 khung sau mỗi nhịp, vẽ lại lớp của widget lần 2 dù `tick` đã làm drawBehind vẽ lại trong khung của nhịp).
        var frame by remember { mutableIntStateOf(0) }
        LaunchedEffect(renderer, tick) {
            while (renderer.isAnimating()) {
                withFrameNanos { frame++ }
            }
        }
        Spacer(
            Modifier
                .fillMaxSize()
                .then(
                    // PF (2026-12-03, đo Live 4: mỗi khung ~13 ms ở pha `issue`, khung chậm dồn ở trang nhiều widget kể cả khi tắt nhịp kim giây):
                    // widget nền ĐẶC vẽ vào lớp riêng (hardware layer, `CompositingStrategy.Offscreen`): HWUI giữ ảnh của lớp giữa các khung và chỉ
                    // vẽ lại khi chính widget đổi (kim giây, phút), nên khung vuốt trang / chấm ngăn xếp / trang trôi về chỉ dán ảnh thay vì phát lại
                    // hàng trăm lệnh vẽ (vạch đồng hồ, số lịch). Widget nền KÍNH không dùng: kính lấy mẫu nền phía sau, đổi theo vị trí.
                    // Đo 2026-12-03 (Live 4): khung chậm lúc đứng yên ở trang nhiều widget 131–166 → 51–74.
                    if (renderer.cardColor() != null) {
                        Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    } else Modifier
                )
                .then(
                    // CK: renderer có nền đặc riêng (đồng hồ kiểu iOS) thì vẽ nền đó, không vẽ thẻ kính.
                    renderer.cardColor()?.let { c ->
                        Modifier.background(
                            androidx.compose.ui.graphics.Color(c),
                            androidx.compose.foundation.shape.RoundedCornerShape(widgetRadius(maxWidth, maxHeight))
                        )
                    } ?: Modifier.dsGlass(DsSurface.CARD, DsCorner.Fixed(widgetRadius(maxWidth, maxHeight).value, glass = true))
                )
                .semantics { contentDescription = description }
                // CM: Lịch 4 × 2: ghi chỗ ngón tay chạm xuống (không tiêu thụ chạm) để Home chỉ xin quyền lịch khi chạm nửa trái.
                .then(
                    if (onClick != null && widget.kind == WidgetKind.CALENDAR && spanX >= 4) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                gambi.global.os26launcher.ui.widget.CalendarEventsHub.lastTapLeftHalf = down.position.x < size.width * 0.5f
                            }
                        }
                    } else Modifier
                )
                .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onClick) else Modifier) // JH3d D4
                .drawBehind {
                    tick // đọc để vẽ lại theo nhịp (prepare đã chạy ở composition)
                    frame // đọc để vẽ lại từng frame khi renderer đang chạy hiệu ứng
                    drawIntoCanvas { renderer.draw(it.nativeCanvas) }
                }
        )
        // WR (chủ dự án 2026-11-27): nút làm mới siêu nhỏ góc dưới phải; không có ở edit mode / ảnh kéo ([onClick] null).
        if (widget.kind == WidgetKind.WEATHER && onClick != null) WeatherRefreshButton(widget.itemId, Modifier.align(Alignment.BottomEnd))
    }
}

/**
 * WR — nút làm mới của widget thời tiết: icon [REFRESH_ICON_DP] trong vùng chạm [REFRESH_TOUCH_DP] (QĐ 5), đè lên thẻ nên chạm vào đây không mở bảng.
 * Bấm: xoay ít nhất một vòng (kể cả khi đang bị chặn 1 phút), rồi xoay tiếp chừng nào địa điểm của widget còn trong
 * [WeatherWidgetHub.refreshing]; việc làm mới do Home quyết ([WeatherWidgetHub.onRefreshTapped]).
 */
@Composable
private fun WeatherRefreshButton(itemId: Long, modifier: Modifier) {
    val refreshing by WeatherWidgetHub.refreshing.collectAsState()
    val busy = WeatherWidgetHub.placeIdOf(itemId) in refreshing
    val latestBusy by rememberUpdatedState(busy)
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    LaunchedEffect(busy) { if (busy) spinning = true }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        do {
            rotation.animateTo(rotation.value + 360f, tween(REFRESH_SPIN_MS, easing = LinearEasing))
        } while (latestBusy)
        rotation.snapTo(0f)
        spinning = false
    }
    val label = stringResource(R.string.wx_refresh_button)
    Box(
        modifier
            .size(REFRESH_TOUCH_DP.dp)
            .semantics { contentDescription = label }
            .clickable(interactionSource = null, indication = null, role = Role.Button) {
                spinning = true
                WeatherWidgetHub.onRefreshTapped?.invoke(itemId)
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painterResource(R.drawable.ic_widget_refresh),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colorResource(R.color.widget_text_dim)),
            modifier = Modifier.size(REFRESH_ICON_DP.dp).graphicsLayer { rotationZ = rotation.value }
        )
    }
}

private const val REFRESH_ICON_DP = 12
private const val REFRESH_TOUCH_DP = 32
private const val REFRESH_SPIN_MS = 700

/** Trễ nhỏ sau ranh giới khung đổi ảnh để giờ treo tường chắc chắn đã sang khung mới (như `WidgetTicker.EDGE_MS`). */
private const val SWAP_EDGE_MS = 40L

/** Bán kính thẻ widget: `min(rộng, cao) × 0.12` (`IconCellView.WIDGET_CORNER_RATIO`, companion private). */
internal fun widgetRadius(width: Dp, height: Dp): Dp = min(width, height) * WIDGET_CORNER_RATIO

private const val WIDGET_CORNER_RATIO = 0.12f
