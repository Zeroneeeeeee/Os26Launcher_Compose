package gambi.global.os26launcher.domain.model

/**
 * SS — trạng thái một ngăn xếp widget (Home hoặc Today). [currentChildId] = 0 hoặc không còn là con: hiện widget đầu ([resolveCurrent]).
 * [manualAt]: lúc người dùng tự vuốt gần nhất (ms), Xoay vòng thông minh nghỉ sau mốc này.
 */
data class StackState(
    val stackId: Long,
    val currentChildId: Long = 0L,
    val smartRotate: Boolean = true,
    val manualAt: Long = 0L
) {
    /** Id widget đang hiện trong danh sách con [childIds] (thứ tự hiển thị); con đầu nếu chưa đặt hoặc con đã mất. */
    fun resolveCurrent(childIds: List<Long>): Long =
        if (currentChildId in childIds) currentChildId else childIds.firstOrNull() ?: 0L
}
