package gambi.global.os26launcher.ui.home.compose.today

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import gambi.global.os26launcher.domain.layout.StackPlanner
import gambi.global.os26launcher.domain.model.GridPosition
import gambi.global.os26launcher.domain.model.PlacedAppWidget
import gambi.global.os26launcher.domain.model.PlacedStack
import gambi.global.os26launcher.domain.model.StackChild
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.today.TodayWidget

/**
 * TV-3 — dữ liệu của lưới Today (phần không vẽ của `TodayGridLayout`, REF 3ab9c20): thứ tự đang hiện (khi kéo: thứ tự xem trước), widget đang
 * rời (vừa xóa), widget vừa thêm (phình ra), phiên kéo đổi chỗ. Sống ở Activity (như `TodayView`) nên danh sách nạp từ ViewModel ngay cả khi
 * Today chưa mở, và vị trí lò xo của từng widget giữ qua các lần mở/đóng.
 *
 * Chỉ đọc/ghi trên main thread.
 */
internal class TodayGridModel {

    /** Thứ tự đang hiện. Đang kéo: thứ tự xem trước (chưa ghi). */
    val entries = mutableStateListOf<TodayWidget>()

    /** Widget vừa bị xóa: vẽ tại [Leaving.at] trong lúc thu nhỏ + mờ, rồi tự gỡ khỏi danh sách này. */
    val leaving = mutableStateListOf<Leaving>()

    class Leaving(val widget: TodayWidget, val at: Offset)

    /** Widget vừa thêm gần nhất (sau lần nạp đầu): `HomeToday` cuộn cho nó lọt vào khung. */
    val lastAdded = mutableStateOf<Long?>(null)

    /** Chủ dự án 2026-11-30: widget vừa thêm đã được cuộn tới (hoặc vốn đã trong khung): lúc này nó mới phình ra. */
    val revealed = mutableStateOf<Long?>(null)

    /** Các widget sau một widget bị xóa chỉ bắt đầu dời lên từ thời điểm này (uptime ms). */
    var slideDelayUntil = 0L
        private set

    /** Bố cục của lượt vẽ gần nhất (toạ độ nội dung khung cuộn), cho dò ô khi chạm / kéo. */
    /** [slots]: `[trái, trên, rộng, cao]` của từng widget theo [ids] (ST4: cao riêng từng ô, 4 × 4 cao 2 khối + khe). */
    class Layout(val ids: List<Long>, val slots: List<IntArray>, val scrollTop: Int)

    var layout: Layout? = null

    private val positions = HashMap<Long, Animatable<Offset, AnimationVector2D>>()
    private val popIn = HashSet<Long>()
    private var loadedOnce = false
    private var pending: List<TodayWidget>? = null

    // ---- kéo đổi chỗ ----
    val dragId = mutableStateOf<Long?>(null)
    private val dragTopLeftState = mutableStateOf(Offset.Zero)

    /** Góc trên-trái của widget đang kéo (toạ độ nội dung), bám ngón tay. */
    val dragTopLeft: Offset get() = dragTopLeftState.value

    /** Điểm ngón tay (toạ độ nội dung) và cao độ của nó trong khung (cho tự cuộn). */
    var dragFinger = Offset.Zero
        private set
    var fingerViewportY = 0f
        private set
    private var grab = Offset.Zero
    private var orderAtStart: List<Long> = emptyList()

    /**
     * SS Task 6: widget đang kéo nằm ở VÙNG GIỮA một widget tự vẽ / ngăn xếp cùng cỡ ([StackPlanner]): đích gộp (thẻ đích chỉ còn lớp kính phóng
     * to); thả lúc này là gộp ngăn xếp, không đổi chỗ.
     */
    val mergeTargetId = mutableStateOf<Long?>(null)

    // SS vòng sửa 4 (chủ dự án 2026-11-30: trên Today không kéo widget lên widget khác để gộp được, vì widget đích đổi chỗ NGAY khi ngón tay
    // vào khung của nó, chưa kịp tới vùng giữa): theo đúng nhịp tạo thư mục của Home (`HomeDragState`). Tâm ảnh kéo ở vùng giữa đích gộp được
    // → sau [HOVER_ARM_MS] mới bật gộp; ngoài vùng giữa trên một đích GỘP ĐƯỢC → chỉ đổi chỗ khi ngón tay đã dừng (lệch ≤ [settlePx]) đủ
    // [PUSH_ARM_MS]. Đích không gộp được (khác cỡ, "App gần đây", widget app) vẫn đổi chỗ ngay như trước.
    private var pendingMerge: Long? = null
    private var pendingMergeSince = 0L
    private var pushTarget: Long? = null
    private var pushSince = 0L
    private var pushAnchor = Offset.Zero

    /**
     * Sửa lỗi kéo thả (chủ dự án 2026-11-30): sau mỗi lần đổi chỗ, bố cục chảy lại (widget 4 × 2 đẩy hàng) nên dưới ngón tay có thể là một widget
     * khác ngay khung sau → đổi qua đổi lại liên tục. Nghỉ đổi chỗ tới mốc này (uptime ms).
     */
    private var reorderQuietUntil = 0L

    /** Ngón tay lệch quá chừng này (px) thì coi là chưa dừng (HomeScreen / HomeToday gán theo mật độ: [PUSH_SETTLE_DP]). */
    var settlePx = PUSH_SETTLE_DP

    /** SS vòng sửa 4: vừa thả gộp: (widget kéo, đích). Ảnh kéo co vào thẻ đích rồi mờ (như app co vào ô thư mục); dữ liệu về thì không vẽ rời. */
    val stackDropping = mutableStateOf<Pair<Long, Long>?>(null)

    /** Widget vừa thả: `HomeToday` đặt nó tại [dropAt] rồi mới cho lò xo về ô mới. */
    var dropId: Long? = null
    var dropAt = Offset.Zero
        private set

    /** Danh sách mới từ dữ liệu (null = đang tải: bỏ qua). Đang kéo thì để sau (thả tay sẽ ghi thứ tự, dữ liệu mới về sẽ khớp). */
    fun setWidgets(list: List<TodayWidget>?) {
        if (list == null) return
        if (dragId.value != null) {
            pending = list
            return
        }
        pending = null
        if (list == entries.toList()) return
        val keep = list.mapTo(HashSet()) { it.id }
        val oldIds = entries.mapTo(HashSet()) { it.id }
        var removed = false
        entries.filter { it.id !in keep }.forEach { w ->
            // SS vòng sửa 4: widget vừa thả gộp đã co vào đích, không vẽ lại thành widget rời.
            if (stackDropping.value?.first == w.id) {
                positions.remove(w.id)
                stackDropping.value = null
                return@forEach
            }
            val at = positions.remove(w.id)?.value ?: slotOf(w.id) ?: return@forEach
            leaving.add(Leaving(w, at))
            removed = true
        }
        if (removed) slideDelayUntil = SystemClock.uptimeMillis() + EXIT_SLIDE_DELAY_MS
        if (loadedOnce) {
            val fresh = list.filter { it.id !in oldIds }
            fresh.forEach { popIn.add(it.id) }
            fresh.lastOrNull()?.let { lastAdded.value = it.id }
        }
        loadedOnce = true
        entries.clear()
        entries.addAll(list)
    }

    /** Vị trí lò xo của widget [id]; lần đầu thấy thì đặt thẳng ở [initial] (không trượt từ góc). */
    fun positionOf(id: Long, initial: Offset): Animatable<Offset, AnimationVector2D> =
        positions.getOrPut(id) { Animatable(initial, Offset.VectorConverter) }

    /** true một lần cho widget vừa thêm (phình ra tại chỗ). */
    fun consumePopIn(id: Long): Boolean = popIn.remove(id)

    private fun slotOf(id: Long): Offset? {
        val l = layout ?: return null
        val i = l.ids.indexOf(id)
        if (i < 0) return null
        return Offset(l.slots[i][0].toFloat(), l.slots[i][1].toFloat())
    }

    /** Widget có khung chứa [pos] (toạ độ nội dung); khung nới [reach] px về phía trên-trái cho dấu "−" nhô ra góc. */
    fun entryAt(pos: Offset, reach: Float): TodayWidget? {
        val l = layout ?: return null
        val i = l.slots.indices.lastOrNull { i ->
            val s = l.slots[i]
            pos.x >= s[0] - reach && pos.x < s[0] + s[2] && pos.y >= s[1] - reach && pos.y < s[1] + s[3]
        } ?: return null
        val id = l.ids[i]
        return entries.firstOrNull { it.id == id }
    }

    /**
     * SA Q10: [pos] (toạ độ như [entryAt]) nằm trong vùng chạm của dấu "−" ở góc trên trái thẻ [id] (vùng chạm [reach] tính từ góc): chạm này là
     * xóa, không mở "Sửa ngăn xếp".
     */
    fun inCornerBadge(id: Long, pos: Offset, reach: Float): Boolean {
        val l = layout ?: return false
        val i = l.ids.indexOf(id).takeIf { it >= 0 } ?: return false
        val s = l.slots[i]
        return pos.x < s[0] + reach && pos.y < s[1] + reach
    }

    /** SS Task 6: khung thẻ của widget [id] trên màn (toạ độ cửa sổ: trang Today phủ cả màn, nội dung dịch lên [scrollValue]). */
    fun slotRect(id: Long, scrollValue: Int): gambi.global.os26launcher.domain.model.ScreenRect? {
        val l = layout ?: return null
        val i = l.ids.indexOf(id).takeIf { it >= 0 } ?: return null
        val s = l.slots[i]
        return gambi.global.os26launcher.domain.model.ScreenRect(s[0], s[1] - scrollValue, s[0] + s[2], s[1] - scrollValue + s[3])
    }

    fun startDrag(w: TodayWidget, down: Offset, pos: Offset, scrollValue: Int) {
        if (dragId.value != null) return
        val topLeft = slotOf(w.id) ?: return
        grab = down - topLeft
        orderAtStart = entries.map { it.id }
        dragId.value = w.id
        onDragMove(pos, scrollValue)
    }

    /** Ngón tay ở [pos] (toạ độ nội dung): ảnh bám theo; widget khác có khung chứa ngón tay thì widget đang kéo lấy chỗ của nó. */
    fun onDragMove(pos: Offset, scrollValue: Int) {
        val id = dragId.value ?: return
        dragFinger = pos
        fingerViewportY = pos.y - scrollValue
        dragTopLeftState.value = pos - grab
        evaluate(SystemClock.uptimeMillis())
    }

    /** SS vòng sửa 4: gọi mỗi khung trong lúc kéo (HomeToday) để gộp / đổi chỗ có trễ bật được cả khi ngón tay đứng yên. */
    fun tick() {
        if (dragId.value != null) evaluate(SystemClock.uptimeMillis())
    }

    private fun evaluate(now: Long) {
        val id = dragId.value ?: return
        val l = layout ?: return
        val dragged = entries.firstOrNull { it.id == id } ?: return
        // 1. Gộp: tâm ảnh kéo ở vùng giữa một đích gộp được.
        val merge = mergeCandidate(dragged, l)
        if (merge != null) {
            pushTarget = null
            if (mergeTargetId.value == merge) return
            if (pendingMerge != merge) {
                pendingMerge = merge
                pendingMergeSince = now
            }
            if (now - pendingMergeSince >= HOVER_ARM_MS) mergeTargetId.value = merge
            return
        }
        pendingMerge = null
        mergeTargetId.value = null
        // 2. Đổi chỗ: ngón tay trên khung một widget khác.
        val pos = dragFinger
        val slot = l.slots.indices.firstOrNull { i ->
            val s = l.slots[i]
            l.ids[i] != id && pos.x >= s[0] && pos.x < s[0] + s[2] && pos.y >= s[1] && pos.y < s[1] + s[3]
        }
        val target = slot?.let { i -> entries.firstOrNull { it.id == l.ids[i] } }
        if (now < reorderQuietUntil) return
        if (target == null) {
            pushTarget = null
            // Sửa lỗi (chủ dự án 2026-11-30): nửa hàng TRỐNG cạnh một widget 2 × 2 (hàng sau là 4 × 2) và vùng dưới widget cuối không phải khung
            // của widget nào, nên trước đây thả vào đó là widget bật về chỗ cũ. Ô trống / đáy danh sách giờ là đích: chen ngay sau widget bên trái
            // nửa trống, hoặc về cuối danh sách.
            // Widget 4 × 2 vào nửa trống của một hàng (hàng chỉ có một 2 × 2): như vào khung widget của hàng đó, đẩy cả hàng (chủ dự án
            // 2026-11-30: trước đây không làm gì, thả ra bật về).
            val rowSlot = if (dragged.wide) {
                l.slots.indices.firstOrNull { i -> l.ids[i] != id && pos.y >= l.slots[i][1] && pos.y < l.slots[i][1] + l.slots[i][3] }
            } else null
            val index = if (rowSlot != null) rowInsertIndex(id, rowSlot, l) else emptyTargetIndex(dragged, pos, l)
            index?.let { moveTo(id, it, now) }
            return
        }
        if (!StackPlanner.canStack(dragged.asParticipant(), target.asParticipant())) {
            pushTarget = null
            // Sửa lỗi (chủ dự án 2026-11-30): widget 4 × 2 chiếm cả hàng, nên đi vào một hàng là đẩy CẢ hàng đó (hai widget 2 × 2 cùng dời),
            // không chỉ widget dưới ngón tay (trước: chỉ widget đó dời, widget kia ở lại, thả ra 4 × 2 rơi xuống hàng dưới).
            if (dragged.wide && slot != null) rowInsertIndex(id, slot, l)?.let { moveTo(id, it, now) } else reorder(id, target.id, now)
            return
        }
        if (pushTarget != target.id || (pos - pushAnchor).getDistance() > settlePx) {
            pushTarget = target.id
            pushSince = now
            pushAnchor = pos
            return
        }
        if (now - pushSince >= PUSH_ARM_MS) {
            pushTarget = null
            reorder(id, target.id, now)
        }
    }

    private fun reorder(id: Long, targetId: Long, now: Long) {
        val from = entries.indexOfFirst { it.id == id }
        val to = entries.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        val w = entries.removeAt(from)
        entries.add(to, w)
        reorderQuietUntil = now + REORDER_QUIET_MS
    }

    /**
     * Chỗ chen cho widget 4 × 2 (ST4: cả 4 × 4, `wide` luôn bật) [id] khi ngón tay vào hàng chứa khung [slot]: đi lên (hàng ở trước widget) → chen TRƯỚC widget đầu hàng; đi xuống →
     * chen SAU widget cuối hàng. Chỉ số tính khi widget kéo còn trong danh sách.
     */
    private fun rowInsertIndex(id: Long, slot: Int, l: Layout): Int? {
        val rowTop = l.slots[slot][1]
        val rowIdx = l.slots.indices.filter { l.slots[it][1] == rowTop && l.ids[it] != id }
        if (rowIdx.isEmpty()) return null
        val first = rowIdx.minOf { i -> entries.indexOfFirst { it.id == l.ids[i] } }
        val last = rowIdx.maxOf { i -> entries.indexOfFirst { it.id == l.ids[i] } }
        val from = entries.indexOfFirst { it.id == id }
        if (first < 0 || last < 0 || from < 0) return null
        return if (from < first) last + 1 else first
    }

    /** Đưa widget [id] tới chỉ số [index] của danh sách TRƯỚC khi gỡ nó ra (chỉ số của chỗ chen). */
    private fun moveTo(id: Long, index: Int, now: Long) {
        val from = entries.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = (if (index > from) index - 1 else index).coerceIn(0, entries.size - 1)
        if (to == from) return
        val w = entries.removeAt(from)
        entries.add(to, w)
        reorderQuietUntil = now + REORDER_QUIET_MS
    }

    /**
     * Chỗ chen (chỉ số trong [entries], tính khi widget kéo còn trong danh sách) khi ngón tay [pos] ở vùng không thuộc khung widget nào:
     * - nửa phải TRỐNG của một hàng có widget 2 × 2 bên trái (chỉ cho widget 2 × 2): ngay sau widget đó;
     * - dưới hàng cuối: cuối danh sách.
     * null = không phải ô trống (khe giữa các khung, vùng trên hàng đầu).
     */
    private fun emptyTargetIndex(dragged: TodayWidget, pos: Offset, l: Layout): Int? {
        if (l.slots.isEmpty()) return null
        val left = l.slots.minOf { it[0] }
        val right = l.slots.maxOf { it[0] + it[2] }
        val lastBottom = l.slots.maxOf { it[1] + it[3] }
        if (pos.y >= lastBottom && pos.x >= left && pos.x < right) return entries.size
        if (dragged.wide) return null
        for (i in l.slots.indices) {
            val s = l.slots[i]
            val narrowLeft = s[0] == left && s[0] + s[2] < right
            if (!narrowLeft) continue
            // Hàng này có widget nào bên phải không (khung cùng đỉnh, khác chính nó)?
            val rowHasRight = l.slots.indices.any { j -> j != i && l.slots[j][1] == s[1] && l.ids[j] != dragged.id }
            if (rowHasRight) continue
            val emptyLeft = right - s[2]
            if (pos.x >= emptyLeft && pos.x < right && pos.y >= s[1] && pos.y < s[1] + s[3]) {
                val after = entries.indexOfFirst { it.id == l.ids[i] }
                return if (after < 0) null else after + 1
            }
        }
        return null
    }

    /** SS Task 6: đích gộp được mà tâm ảnh kéo ([dragged]) đang ở vùng giữa của nó (60 % vào / 70 % ra); null = không có. */
    private fun mergeCandidate(dragged: TodayWidget, l: Layout): Long? {
        val ds = l.ids.indexOf(dragged.id).takeIf { it >= 0 }?.let { l.slots[it] } ?: return null
        val center = dragTopLeft + Offset(ds[2] / 2f, ds[3] / 2f) // ST4: cỡ thật của widget kéo (4 × 4 cao hơn)
        val i = l.slots.indices.firstOrNull { i ->
            val s = l.slots[i]
            l.ids[i] != dragged.id && center.x >= s[0] && center.x < s[0] + s[2] && center.y >= s[1] && center.y < s[1] + s[3]
        } ?: return null
        val target = entries.firstOrNull { it.id == l.ids[i] } ?: return null
        if (!StackPlanner.canStack(dragged.asParticipant(), target.asParticipant())) return null
        val s = l.slots[i]
        val inside = StackPlanner.isInCenterZone(
            center.x - (s[0] + s[2] / 2f), center.y - (s[1] + s[3] / 2f), s[2].toFloat(), s[3].toFloat(),
            wasInside = mergeTargetId.value == target.id || pendingMerge == target.id
        )
        return if (inside) target.id else null
    }

    /** SS vòng sửa 4: góc trên-trái khung của widget [id] (toạ độ nội dung), cho ảnh kéo co vào đích. */
    fun slotTopLeft(id: Long): Offset? = slotOf(id)

    /** SS Task 6: thả khi đang hover gộp: (id widget kéo, id đích); gọi TRƯỚC [endDrag]. */
    fun stackDrop(): Pair<Long, Long>? {
        val id = dragId.value ?: return null
        val target = mergeTargetId.value ?: return null
        stackDropping.value = id to target
        return id to target
    }

    /** Thả tay: trả thứ tự mới để ghi (null = không kéo, hoặc thứ tự không đổi so với dữ liệu); dữ liệu về trong lúc kéo được áp ngay sau. */
    fun endDrag(): List<Long>? {
        val id = dragId.value ?: return null
        mergeTargetId.value = null
        pendingMerge = null
        pushTarget = null
        dropId = id
        dropAt = dragTopLeft
        dragId.value = null
        val ids = entries.map { it.id }
        val base = pending?.map { it.id } ?: orderAtStart
        pending?.let { p ->
            pending = null
            // Giữ thứ tự vừa kéo cho tới khi dữ liệu đã ghi về (tránh nháy về thứ tự cũ).
            if (ids != p.map { it.id }) {
                val byId = p.associateBy { it.id }
                val ordered = ids.mapNotNull { byId[it] }
                setWidgets(ordered + p.filter { w -> ordered.none { it.id == w.id } })
            } else {
                setWidgets(p)
            }
        }
        return if (ids != base) ids else null
    }

    companion object {
        /** CHỈNH TAY (`TodayGridLayout.EXIT_SLIDE_DELAY_MS`): các widget sau widget bị xóa bắt đầu dời sau chừng này. */
        const val EXIT_SLIDE_DELAY_MS = 180L

        /** SS vòng sửa 4: cùng nhịp với gộp thư mục / ngăn xếp trên Home (`HomeDragState.HOVER_ARM_MS`, `PUSH_ARM_MS`, `PUSH_SETTLE_DP`). */
        const val HOVER_ARM_MS = 100L
        const val PUSH_ARM_MS = 500L
        const val PUSH_SETTLE_DP = 8f

        /** Sửa lỗi kéo thả 2026-11-30: nghỉ đổi chỗ sau mỗi lần đổi (bố cục kịp chảy lại, không đổi qua đổi lại). */
        const val REORDER_QUIET_MS = 180L
    }
}

/** SS Task 6: widget Today theo luật gộp chung ([StackPlanner]). SA: widget app gộp được. Vòng sửa 5: "App gần đây" gộp được ([TodayWidget.stackKind]). */
internal fun TodayWidget.asParticipant(): StackPlanner.Participant = StackPlanner.Participant(
    kind = when {
        isStack -> StackPlanner.Kind.STACK
        stackKind != null -> StackPlanner.Kind.BUILTIN_WIDGET
        isAppWidget -> StackPlanner.Kind.APP_WIDGET
        else -> StackPlanner.Kind.OTHER
    },
    spanX = spanX,
    spanY = spanY,
    count = if (isStack) children.size else 1
)

/** SS Task 6: ngăn xếp Today dưới dạng [PlacedStack] để dùng chung ô ngăn xếp / menu / chế độ Sửa ngăn xếp của Home; null nếu không phải ngăn xếp. */
internal fun TodayWidget.asPlacedStack(): PlacedStack? {
    if (!isStack) return null
    val kids: List<StackChild> = children.mapNotNull { c ->
        val size = GridPosition(0, 0, c.spanX, c.spanY)
        val ref = c.provider
        val awid = c.appWidgetId
        val kind = c.stackKind // vòng sửa 5: gồm RECENTS
        when {
            kind != null -> PlacedWidget(c.id, size, kind)
            c.isAppWidget && ref != null && awid != null -> PlacedAppWidget(c.id, size, awid, ref) // SA
            else -> null
        }
    }
    return PlacedStack(id, GridPosition(0, 0, spanX, spanY), kids)
}
