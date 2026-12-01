package gambi.global.os26launcher.domain.layout

import kotlin.math.abs

/**
 * SS Task 2 — luật thuần của ngăn xếp widget (Smart Stack), dùng chung cho Home và Today (plan docs/plans/SS-smart-stack.md).
 *
 * - Gộp được khi nguồn là widget (tự vẽ hoặc của app khác — SA, thay SS D3), đích là widget hoặc ngăn xếp, CÙNG cỡ, đích chưa đủ [MAX_ITEMS].
 *   Ngăn xếp không gộp vào ngăn xếp khác; hai loại widget trộn được (SA Q3).
 * - Vùng giữa (D1, D7): hình chữ nhật ở giữa thẻ đích, mỗi chiều [CENTER_ENTER_FRACTION] thẻ khi vào, [CENTER_EXIT_FRACTION] khi đã ở trong
 *   (trễ như `FolderPlanner.isInCenterZone`, để hover không chập chờn ở mép vùng). Ngoài vùng giữa là luật đổi chỗ WS.
 * - Giải tán: cùng luật thư mục (`FolderPlanner.dissolve`): còn 1 con thì con thế chỗ ngăn xếp, hết con thì xóa.
 */
object StackPlanner {

    /** Như iOS: tối đa 10 widget một ngăn xếp. */
    const val MAX_ITEMS = 10

    const val CENTER_ENTER_FRACTION = 0.6f
    const val CENTER_EXIT_FRACTION = 0.7f

    /** [APP_WIDGET]: widget của app khác (SA). */
    enum class Kind { BUILTIN_WIDGET, APP_WIDGET, STACK, OTHER }

    /** Một bên của phép gộp. [count] = số widget (1 với widget đơn, số con với ngăn xếp). */
    data class Participant(val kind: Kind, val spanX: Int, val spanY: Int, val count: Int = 1)

    fun canStack(dragged: Participant, target: Participant): Boolean =
        (dragged.kind == Kind.BUILTIN_WIDGET || dragged.kind == Kind.APP_WIDGET) &&
            (target.kind == Kind.BUILTIN_WIDGET || target.kind == Kind.APP_WIDGET || target.kind == Kind.STACK) &&
            dragged.spanX == target.spanX && dragged.spanY == target.spanY &&
            target.count < MAX_ITEMS

    /** [dx], [dy]: điểm kéo so với TÂM thẻ đích (px); [cardW], [cardH]: cỡ thẻ (px); [wasInside]: hover gộp đang bật với đích này. */
    fun isInCenterZone(dx: Float, dy: Float, cardW: Float, cardH: Float, wasInside: Boolean): Boolean {
        val f = if (wasInside) CENTER_EXIT_FRACTION else CENTER_ENTER_FRACTION
        return abs(dx) <= cardW * f / 2f && abs(dy) <= cardH * f / 2f
    }
}
