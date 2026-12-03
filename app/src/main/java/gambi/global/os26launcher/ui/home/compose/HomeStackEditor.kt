package gambi.global.os26launcher.ui.home.compose

import gambi.global.os26launcher.core.designsystem.compose.LocalDsFontFamily
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.SideEffect
import gambi.global.os26launcher.domain.model.StackChild
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.Backdrop
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.designsystem.DsCorner
import gambi.global.os26launcher.core.designsystem.DsSurface
import gambi.global.os26launcher.core.glass.compose.dsGlass
import gambi.global.os26launcher.core.glass.compose.LocalDsBackdrop
import gambi.global.os26launcher.core.glass.compose.LocalDsFrostedBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.TransformOrigin
import gambi.global.os26launcher.domain.layout.StackPlanner
import gambi.global.os26launcher.domain.model.PlacedStack
import gambi.global.os26launcher.domain.model.StackState
import gambi.global.os26launcher.ui.home.StackMenuState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * SS Task 5 (D9) — chế độ "Sửa ngăn xếp": lớp phủ riêng trong cửa sổ Home, TÁCH HẲN edit mode của Home (icon không rung, không có "−" trên lưới).
 *
 * - Vào: ngăn xếp phóng từ khung của nó ([StackMenuState.anchor]) ra giữa màn bằng lò xo như mở thư mục; nền Home mờ + tối (HomeScreen, cùng
 *   lớp mờ của thư mục); xong thì các widget rung.
 * - Bố cục (ảnh iOS chủ dự án gửi 2026-11-27): khung kính bo góc lớn, trong là danh sách dọc các widget con ở cỡ thật, widget đang chọn ở giữa,
 *   widget trên / dưới ló một phần; mỗi widget có "−" ở góc trên trái và tên loại bên dưới; chấm dọc bên phải theo widget ở giữa.
 * - Thanh trên: "+" (mở thẳng bảng chọn widget, mờ khi đủ [StackPlanner.MAX_ITEMS]) và "Xong". Thanh dưới: nút tròn Xoay vòng thông minh
 *   kèm Bật / Tắt.
 * - Vuốt dọc trong khung: cuộn (dừng ở một widget, quá đầu / cuối thì kéo nặng tay rồi về). Nhấn giữ rồi kéo: đổi thứ tự (widget theo tay,
 *   các widget khác dạt chỗ; kéo gần mép thì danh sách cuộn theo); thả → [onReorder].
 * - Widget ở giữa dừng hẳn → [onCenterChanged] (ngăn xếp trên lưới hiện widget đó khi thoát).
 * - Thoát ("Xong", Back, phím Home, chạm ngoài khung — nơi gọi đặt [editor] = null): hết rung, thu về đúng khung trên lưới.
 */
@Composable
internal fun HomeStackEditor(
    editor: StackMenuState?,
    stack: PlacedStack?,
    state: StackState?,
    progress: Animatable<Float, *>,
    iconSizePx: Int,
    backdrop: Backdrop?,
    onAdd: (PlacedStack) -> Unit,
    onExit: () -> Unit,
    onCenterChanged: (stackId: Long, childId: Long) -> Unit,
    onRemoveChild: (Long) -> Unit,
    onReorder: (stackId: Long, orderedChildIds: List<Long>) -> Unit,
    onSmartRotate: (stackId: Long, enabled: Boolean) -> Unit,
    /** SS R4: nền của kính mờ tĩnh dưới API 31 (ảnh chụp mờ của lớp phía sau); null = nền đang có. */
    frosted: Backdrop? = null,
    /** Vòng sửa 3: bảng chọn widget (mở từ "+") còn hiện: widget mới chờ bảng đóng hẳn rồi mới phình ra. */
    holdEnter: () -> Boolean = { false }
) {
    var shown by remember { mutableStateOf(editor) }
    // Ngăn xếp cuối cùng còn thấy: vẽ tiếp trong lúc thu về (ngăn xếp vừa giải tán thì [stack] đã null).
    val held = remember { arrayOfNulls<PlacedStack>(1) }
    if (stack != null && stack.itemId == (editor ?: shown)?.stackId) held[0] = stack
    LaunchedEffect(editor) {
        if (editor != null) {
            shown = editor
            progress.animateTo(1f, spring(dampingRatio = OPEN_DAMPING, stiffness = OPEN_STIFFNESS))
        } else {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = CLOSE_STIFFNESS))
            shown = null
        }
    }
    val m = shown ?: return
    val s = held[0]?.takeIf { it.itemId == m.stackId } ?: return
    // SS R4: khung, "+", "Xong", nút xoay vòng là kính theo API: kính thật lấy mẫu [backdrop] từ API 31, dưới đó kính mờ tĩnh lấy mẫu [frosted]
    // (ảnh chụp mờ của lớp phía sau, như bảng thư mục).
    CompositionLocalProvider(
        LocalDsBackdrop provides (backdrop ?: LocalDsBackdrop.current),
        LocalDsFrostedBackdrop provides (frosted ?: LocalDsFrostedBackdrop.current)
    ) {
        key(m.stackId) {
            StackEditorContent(
                m, s, state, progress.value, editor != null, iconSizePx, backdrop, onAdd, onExit, onCenterChanged, onRemoveChild, onReorder, onSmartRotate,
                holdEnter = holdEnter
            )
        }
    }
}

@Composable
private fun StackEditorContent(
    m: StackMenuState,
    s: PlacedStack,
    state: StackState?,
    p: Float,
    active: Boolean,
    iconSizePx: Int,
    backdrop: Backdrop?,
    onAdd: (PlacedStack) -> Unit,
    onExit: () -> Unit,
    onCenterChanged: (Long, Long) -> Unit,
    onRemoveChild: (Long) -> Unit,
    onReorder: (Long, List<Long>) -> Unit,
    onSmartRotate: (Long, Boolean) -> Unit,
    holdEnter: () -> Boolean = { false }
) {
    val density = LocalDensity.current
    val d = density.density
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val childIds = s.children.map { it.itemId }
    val byId = s.children.associateBy { it.itemId }
    val latestIds by rememberUpdatedState(childIds)
    val scroll = remember {
        val current = (state ?: StackState(s.itemId)).resolveCurrent(childIds)
        Animatable(childIds.indexOf(current).coerceAtLeast(0).toFloat())
    }
    // Đổi thứ tự: thứ tự tạm trong lúc kéo, widget đang kéo và chỗ của nó (toạ độ trong vùng danh sách).
    val order = remember { mutableStateListOf<Long>() }
    var reordering by remember { mutableStateOf(false) }
    var pickedId by remember { mutableStateOf<Long?>(null) }
    var pickedY by remember { mutableFloatStateOf(0f) }
    val ids: List<Long> = if (reordering) order.toList() else childIds
    // Vòng sửa 2: id đã thấy (widget mới phình ra) và widget đang rời (vừa xóa).
    val known = remember { HashSet(childIds) }
    val leaving = remember { mutableStateListOf<LeavingItem>() }
    val lastChildren = remember { arrayListOf<StackChild>().apply { addAll(s.children) } }
    // Vòng sửa 3: phát hiện widget vừa mất NGAY trong lần dựng này (không đợi effect một khung sau), để cùng lần dựng đó các widget còn lại
    // chọn lò xo có trễ ([removedNow]) thay vì trượt ngay lúc hộp thoại xác nhận còn đang đóng.
    val nowIds = childIds.toHashSet()
    val removedNow = lastChildren.any { it.itemId !in nowIds }
    if (removedNow) {
        lastChildren.forEachIndexed { index, c ->
            if (c.itemId !in nowIds && leaving.none { it.child.itemId == c.itemId }) leaving.add(LeavingItem(c, index.toFloat()))
        }
    }
    SideEffect {
        lastChildren.clear()
        lastChildren.addAll(s.children)
    }

    // Số con đổi: thêm (về widget mới ở cuối), bớt (kẹp lại trong danh sách).
    val lastSize = remember { intArrayOf(childIds.size) }
    val latestHoldEnter by rememberUpdatedState(holdEnter)
    LaunchedEffect(childIds.size) {
        val last = (childIds.size - 1).coerceAtLeast(0)
        val grew = childIds.size > lastSize[0]
        lastSize[0] = childIds.size
        // Vòng sửa 3 (chủ dự án 2026-11-30: hoạt ảnh xong trước khi hộp thoại / bảng chọn kịp đóng): chờ lớp phủ đóng hẳn rồi mới cuộn.
        if (grew) {
            snapshotFlow { latestHoldEnter() }.first { !it }
            delay(ENTER_DELAY_MS.toLong())
            scroll.animateTo(last.toFloat(), spring(dampingRatio = 0.85f, stiffness = SCROLL_STIFFNESS))
        } else if (scroll.value > last) {
            snapshotFlow { isRemoveDialogShown }.first { !it }
            delay(REMOVE_SLIDE_DELAY_MS.toLong())
            scroll.animateTo(last.toFloat(), tween(REMOVE_SLIDE_MS, easing = FastOutSlowInEasing))
        }
    }
    // Widget ở giữa dừng hẳn: báo (bỏ lần đầu, lúc mở chưa phải người dùng chọn).
    LaunchedEffect(Unit) {
        snapshotFlow { if (scroll.isRunning || reordering) null else latestIds.getOrNull(scroll.value.roundToInt()) }
            .filterNotNull().distinctUntilChanged().drop(1)
            .collect { onCenterChanged(s.itemId, it) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rootW = constraints.maxWidth.toFloat()
        val rootH = constraints.maxHeight.toFloat()
        val a = m.anchor
        // SS R4: đệm quanh widget đủ rộng cho dấu "−"; thẻ quá rộng (4 × 2) thì THU NHỎ widget trong chế độ này ([fit]), không bóp đệm.
        val baseW = (a.right - a.left).toFloat()
        val baseH = (a.bottom - a.top).toFloat()
        val fitX = if (baseW <= 0f) 1f else (rootW - 2f * (EDGE_DP + PAD_X_DP) * d) / baseW
        // ST4: ngăn xếp 4 × 4 cao: cả khung (thẻ giữa + 2 phần ló + nhãn + đệm dọc) không quá [MAX_FRAME_HEIGHT] chiều cao màn.
        val fitY = if (baseH <= 0f) 1f else (rootH * MAX_FRAME_HEIGHT - LABEL_DP * d - 2f * PAD_Y_DP * d) / (baseH * (1f + 2f * PEEK_RATIO))
        val fit = minOf(1f, fitX, fitY).coerceAtLeast(MIN_FIT)
        val cardW = baseW * fit
        val cardH = baseH * fit
        val labelH = LABEL_DP * d
        val peek = cardH * PEEK_RATIO
        val step = cardH + labelH + SPACING_DP * d
        val padX = PAD_X_DP * d
        val padY = PAD_Y_DP * d
        val listH = peek * 2f + cardH + labelH
        val frameW = cardW + 2f * padX
        val frameH = listH + 2f * padY
        val frameLeft = (rootW - frameW) / 2f
        val frameTop = (rootH - frameH) / 2f - LIFT_DP * d
        val listTop = frameTop + padY
        // Hoạt ảnh vào / ra: cả cụm dời từ khung trên lưới (thẻ ở giữa trùng khung đó khi p = 0).
        val tx = (a.left - (frameLeft + padX)) * (1f - p)
        val ty = (a.top - (listTop + peek)) * (1f - p)
        val dpOf = { px: Float -> with(density) { px.toDp() } }
        val jiggling = active && p > JIGGLE_FROM

        // Nền: chạm ngoài khung = thoát.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, enabled = active, onClick = onExit)
        )
        // Khung kính.
        Spacer(
            Modifier
                .offset { IntOffset((frameLeft + tx).roundToInt(), (frameTop + ty).roundToInt()) }
                .size(dpOf(frameW), dpOf(frameH))
                .graphicsLayer {
                    alpha = p.coerceIn(0f, 1f)
                    val k = FRAME_FROM_SCALE + (1f - FRAME_FROM_SCALE) * p
                    scaleX = k
                    scaleY = k
                }
                .dsGlass(DsSurface.CARD, DsCorner.Fixed(FRAME_RADIUS_DP, glass = true), backdrop, frosted = LocalDsFrostedBackdrop.current)
                .clickable(interactionSource = null, indication = null) { } // chạm trong khung (ngoài danh sách) không thoát
        )
        // Danh sách widget.
        Box(
            Modifier
                .offset { IntOffset((frameLeft + tx).roundToInt(), (listTop + ty).roundToInt()) }
                .size(dpOf(frameW), dpOf(listH))
                .clip(RoundedCornerShape(dpOf(maxOf(0f, FRAME_RADIUS_DP * d - padY))))
                .pointerInput(s.itemId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        val velocity = VelocityTracker()
                        velocity.addPosition(down.uptimeMillis, down.position)
                        var lifted = false
                        var moved = false
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) {
                                    lifted = true
                                    break
                                }
                                velocity.addPosition(c.uptimeMillis, c.position)
                                if ((c.position - down.position).getDistance() > slop) {
                                    moved = true
                                    break
                                }
                            }
                        }
                        val n = latestIds.size
                        if (lifted || n == 0) return@awaitEachGesture
                        val centerY = peek + cardH / 2f // tâm thẻ ở giữa (toạ độ vùng danh sách)
                        if (moved) {
                            scope.launch { scroll.stop() }
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                velocity.addPosition(c.uptimeMillis, c.position)
                                val dy = c.position.y - c.previousPosition.y
                                c.consume()
                                val cur = scroll.value
                                val resist = if (cur < 0f || cur > n - 1) RUBBER else 1f
                                scope.launch { scroll.snapTo(cur - dy / step * resist) }
                            }
                            val v = velocity.calculateVelocity().y
                            val target = (scroll.value - v / step * FLING_FACTOR).roundToInt().coerceIn(0, n - 1)
                            scope.launch { scroll.animateTo(target.toFloat(), spring(dampingRatio = 0.85f, stiffness = SCROLL_STIFFNESS)) }
                        } else {
                            // Nhấn giữ: đổi thứ tự.
                            val start = (scroll.value + (down.position.y - centerY) / step).roundToInt().coerceIn(0, n - 1)
                            val ids0 = latestIds
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            order.clear()
                            order.addAll(ids0)
                            val baseY = peek + (start - scroll.value) * step
                            pickedId = ids0[start]
                            pickedY = baseY
                            reordering = true
                            var lastAuto = 0L
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                c.consume()
                                pickedY = baseY + (c.position.y - down.position.y)
                                val off = (pickedY + cardH / 2f - centerY) / step
                                val target = (scroll.value + off).roundToInt().coerceIn(0, n - 1)
                                val idx = order.indexOf(ids0[start])
                                if (idx >= 0 && target != idx) {
                                    order.removeAt(idx)
                                    order.add(target, ids0[start])
                                }
                                // Kéo quá nửa bước so với chỗ giữa: danh sách cuộn theo một widget (cách nhau [AUTO_SCROLL_MS]).
                                if (c.uptimeMillis - lastAuto > AUTO_SCROLL_MS && abs(off) > AUTO_SCROLL_FROM) {
                                    val next = (scroll.value.roundToInt() + if (off > 0f) 1 else -1).coerceIn(0, n - 1)
                                    if (next.toFloat() != scroll.value) {
                                        lastAuto = c.uptimeMillis
                                        scope.launch { scroll.animateTo(next.toFloat(), spring(dampingRatio = 1f, stiffness = SCROLL_STIFFNESS)) }
                                    }
                                }
                            }
                            val newOrder = order.toList()
                            if (newOrder != ids0) onReorder(s.itemId, newOrder)
                            pickedId = null
                            reordering = false
                        }
                    }
                }
        ) {
            val r = iconSizePx * MINUS_BADGE_RATIO / 2f
            val removeLabel = stringResource(R.string.widget_remove_title)
            ids.forEachIndexed { i, id ->
                // Không `return@key` trong `key {}` (composable inline): trình biên dịch để sót dấu `$$$$$NON_LOCAL_RETURN$$$$$`, D8 từ chối class.
                key(id) {
                    val child = byId[id]
                    // Vừa xóa một widget: chờ hộp thoại đóng + widget rời thu một nhịp rồi mới trượt lên (như Today, EXIT_SLIDE_DELAY_MS).
                    val slot by animateFloatAsState(
                        i.toFloat(),
                        if (removedNow) tween(REMOVE_SLIDE_MS, delayMillis = REMOVE_SLIDE_DELAY_MS, easing = FastOutSlowInEasing)
                        else spring(dampingRatio = 0.85f, stiffness = SLOT_STIFFNESS),
                        label = "stackSlot"
                    )
                    // Vòng sửa 2: widget vừa thêm (không có lúc mở chế độ) phình ra tại chỗ.
                    val isNew = remember { id !in known }
                    SideEffect { known.add(id) }
                    val appear = remember { Animatable(if (isNew) 0f else 1f) }
                    LaunchedEffect(Unit) {
                        if (appear.value < 1f) {
                            snapshotFlow { latestHoldEnter() }.first { !it } // chờ bảng chọn widget đóng
                            delay(ENTER_DELAY_MS.toLong()) // bảng còn trượt xuống một lúc sau khi đóng
                            appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = APPEAR_STIFFNESS))
                        }
                    }
                    val picked = id == pickedId
                    val dist = abs(slot - scroll.value)
                    if (child != null && (picked || dist <= RENDER_RANGE)) {
                        val y = if (picked) pickedY else peek + (slot - scroll.value) * step
                        val itemAlpha = if (picked) 1f else (1f - NEIGHBOR_DIM * minOf(1f, dist)) * (if (dist < 0.5f) 1f else p)
                        val a0 = appear.value
                        StackEditorItem(
                            child = child, x = padX, y = y, cardW = cardW, cardH = cardH, labelH = labelH, baseW = baseW, baseH = baseH, fit = fit,
                            alpha = itemAlpha * a0.coerceIn(0f, 1f),
                            scale = (if (picked) PICKED_SCALE else 1f) * (ENTER_SCALE + (1f - ENTER_SCALE) * a0),
                            front = picked, jiggle = jiggling && !picked, iconSizePx = iconSizePx, badgeR = r, removeLabel = removeLabel,
                            badgeVisible = active && p > JIGGLE_FROM && !picked
                        ) { onRemoveChild(id) }
                    }
                }
            }
            // Vòng sửa 2: widget vừa xóa thu nhỏ + mờ tại chỗ cũ, widget sau trượt lên lấp chỗ (lò xo của slot).
            leaving.forEach { l ->
                key("leaving", l.child.itemId) {
                    val exit = remember { Animatable(1f) }
                    LaunchedEffect(Unit) {
                        snapshotFlow { isRemoveDialogShown }.first { !it } // chờ hộp thoại xác nhận đóng hẳn
                        exit.animateTo(0f, tween(EXIT_MS, easing = FastOutSlowInEasing))
                        leaving.remove(l)
                    }
                    val e = exit.value
                    StackEditorItem(
                        child = l.child, x = padX, y = peek + (l.slot - scroll.value) * step, cardW = cardW, cardH = cardH, labelH = labelH,
                        baseW = baseW, baseH = baseH, fit = fit, alpha = e.coerceIn(0f, 1f), scale = EXIT_SCALE + (1f - EXIT_SCALE) * e,
                        front = false, jiggle = false, iconSizePx = iconSizePx, badgeR = r, removeLabel = removeLabel, badgeVisible = false
                    ) {}
                }
            }
            StackDots(
                count = ids.size,
                current = { scroll.value },
                frame = IntRect(padX.roundToInt(), peek.roundToInt(), (padX + cardW).roundToInt(), (peek + cardH).roundToInt()),
                gapXPx = padX.roundToInt(),
                wide = s.position.spanX >= 4,
                alpha = p.coerceIn(0f, 1f)
            )
        }
        // Thanh trên: "+" và "Xong".
        val pillTouch = with(density) { androidx.compose.ui.res.dimensionResource(R.dimen.home_edit_pill_touch).toPx() }
        val addLabel = stringResource(R.string.stack_add_widget)
        Row(
            Modifier
                .offset { IntOffset((frameLeft + tx).roundToInt(), (frameTop + ty - pillTouch - BAR_GAP_DP * d).roundToInt()) }
                .width(dpOf(frameW))
                .graphicsLayer { alpha = p.coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditPill(
                "+", bold = true, onClick = { onAdd(s) },
                modifier = Modifier.semantics { contentDescription = addLabel },
                enabled = active && s.children.size < StackPlanner.MAX_ITEMS
            )
            EditPill(stringResource(R.string.home_done), bold = true, onClick = { if (active) onExit() })
        }
        // Thanh dưới: Xoay vòng thông minh.
        val rotateOn = (state ?: StackState(s.itemId)).smartRotate
        val rotateLabel = stringResource(R.string.stack_smart_rotate)
        val stateLabel = stringResource(if (rotateOn) R.string.cc_state_on else R.string.cc_state_off)
        Column(
            Modifier
                .offset { IntOffset(0, (frameTop + frameH + ty + BAR_GAP_DP * d * 2f).roundToInt()) }
                .width(dpOf(rootW))
                .graphicsLayer { alpha = p.coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .size(ROTATE_BUTTON_DP.dp)
                    .dsGlass(DsSurface.CONTROL, DsCorner.Pill, backdrop, realGlass = true)
                    .semantics { contentDescription = "$rotateLabel, $stateLabel" }
                    .clickable(interactionSource = null, indication = null, role = Role.Switch, enabled = active) {
                        onSmartRotate(s.itemId, !rotateOn)
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(R.drawable.ic_widget_refresh),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White.copy(alpha = if (rotateOn) 1f else ROTATE_OFF_ALPHA)),
                    modifier = Modifier.size(ROTATE_ICON_DP.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            BasicText(rotateLabel, style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center))
            BasicText(stateLabel, style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center))
        }
    }
}

/** Vòng sửa 2: widget vừa xóa khỏi chế độ Sửa ngăn xếp, vẽ ở chỗ cũ ([slot]) trong lúc thu về. */
private class LeavingItem(val child: StackChild, val slot: Float)

/**
 * Một widget trong chế độ Sửa ngăn xếp: thẻ (vẽ cỡ thật rồi thu theo [fit]), tên loại, dấu "−". Vòng sửa 2 (chủ dự án 2026-11-30, dấu "−" bị cắt
 * ở widget kề / khi đang vuốt): lớp của item có alpha < 1 (widget kề, đang vuốt) vẽ qua bộ đệm riêng CỠ BẰNG item, nên phần dấu "−" nhô ra
 * ngoài góc bị cắt. Item nới khung [BADGE_MARGIN_DP] về trên / trái để dấu nằm trọn trong lớp.
 */
@Composable
private fun StackEditorItem(
    child: StackChild,
    x: Float,
    y: Float,
    cardW: Float,
    cardH: Float,
    labelH: Float,
    baseW: Float,
    baseH: Float,
    fit: Float,
    alpha: Float,
    scale: Float,
    front: Boolean,
    jiggle: Boolean,
    iconSizePx: Int,
    badgeR: Float,
    removeLabel: String,
    badgeVisible: Boolean,
    onRemove: () -> Unit
) {
    val density = LocalDensity.current
    val m = BADGE_MARGIN_DP * density.density
    val dpOf = { px: Float -> with(density) { px.toDp() } }
    Box(
        Modifier
            .zIndex(if (front) 1f else 0f)
            .offset { IntOffset((x - m).roundToInt(), (y - m).roundToInt()) }
            .size(dpOf(cardW + m), dpOf(cardH + labelH + m))
            .graphicsLayer {
                this.alpha = alpha.coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
                // Phóng / thu quanh tâm thẻ (không quanh tâm khung đã nới).
                transformOrigin = TransformOrigin((m + cardW / 2f) / (cardW + m), (m + cardH / 2f) / (cardH + labelH + m))
            }
            .homeJiggle(jiggle, WIDGET_JIGGLE_SCALE)
    ) {
        Box(Modifier.padding(start = dpOf(m), top = dpOf(m))) {
            // Vẽ widget ở cỡ THẬT rồi thu theo [fit] quanh góc trên trái (renderer bố cục theo cỡ ô, không vẽ lại theo cỡ nhỏ).
            Box(Modifier.size(dpOf(cardW), dpOf(cardH))) {
                Box(
                    Modifier
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .requiredSize(dpOf(baseW), dpOf(baseH))
                        .graphicsLayer {
                            scaleX = fit
                            scaleY = fit
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) { StackChildSnapshot(child) } // SA Q5: widget app = ảnh chụp host view
            }
            BasicText(
                stackChildLabel(child),
                style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .offset { IntOffset(0, (cardH + LABEL_GAP_DP * density.density).roundToInt()) }
                    .width(dpOf(cardW))
            )
        }
        HomeRemoveBadge(iconSizePx, m + badgeR / 2f, m + badgeR / 2f, removeLabel, visible = badgeVisible, onClick = onRemove)
    }
}

private const val BADGE_MARGIN_DP = 16f
private const val APPEAR_STIFFNESS = 250f // vòng sửa 3: chậm lại cho kịp thấy
private const val ENTER_SCALE = 0.4f
private const val EXIT_SCALE = 0.3f // như widget rời của Today
private const val EXIT_MS = 320
private const val REMOVE_SLIDE_DELAY_MS = 380 // ~hộp thoại đóng (~200 ms) + widget rời thu một nhịp (như EXIT_SLIDE_DELAY_MS của Today)
private const val REMOVE_SLIDE_MS = 360
private const val ENTER_DELAY_MS = 280 // widget mới: chờ bảng chọn trượt xuống xong
private const val OPEN_DAMPING = 0.8f
private const val OPEN_STIFFNESS = 380f
private const val CLOSE_STIFFNESS = 500f
private const val SCROLL_STIFFNESS = 400f
private const val SLOT_STIFFNESS = 600f
private const val JIGGLE_FROM = 0.97f
private const val PEEK_RATIO = 0.28f
private const val LABEL_DP = 26f
private const val LABEL_GAP_DP = 6f
private const val SPACING_DP = 16f
private const val PAD_X_DP = 24f // R4 (chủ dự án 2026-11-30): rộng hơn để dấu "−" không bị cắt
private const val PAD_Y_DP = 20f
private const val EDGE_DP = 12f // lề tối thiểu từ khung tới mép màn
private const val MIN_FIT = 0.6f
private const val MAX_FRAME_HEIGHT = 0.85f // ST4: khung chế độ Sửa ngăn xếp cao tối đa chừng này chiều cao màn
private const val LIFT_DP = 24f
private const val BAR_GAP_DP = 8f
private const val FRAME_RADIUS_DP = 36f
private const val FRAME_FROM_SCALE = 0.85f
private const val RUBBER = 0.35f
private const val FLING_FACTOR = 0.12f
private const val AUTO_SCROLL_MS = 450L
private const val AUTO_SCROLL_FROM = 0.6f
private const val RENDER_RANGE = 2.2f
private const val NEIGHBOR_DIM = 0.3f
private const val PICKED_SCALE = 1.04f
private const val ROTATE_BUTTON_DP = 52
private const val ROTATE_ICON_DP = 22
private const val ROTATE_OFF_ALPHA = 0.5f
