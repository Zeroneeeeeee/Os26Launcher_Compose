package gambi.global.os26launcher.domain.repository

import gambi.global.os26launcher.domain.model.StackState
import kotlinx.coroutines.flow.Flow

/** SS — trạng thái ngăn xếp widget của Home và Today (bảng `widget_stacks`). Ngăn xếp chưa có hàng = [StackState] mặc định. */
interface WidgetStackRepository {
    val states: Flow<Map<Long, StackState>>

    /** Đặt widget đang hiện. [manual] = người dùng tự vuốt (ghi mốc để Xoay vòng thông minh nghỉ). */
    suspend fun setCurrent(stackId: Long, childId: Long, manual: Boolean)

    suspend fun setSmartRotate(stackId: Long, enabled: Boolean)

    /** Xóa trạng thái của các ngăn xếp đã bị xóa / giải tán. Id không có hàng thì bỏ qua. */
    suspend fun forget(stackIds: Collection<Long>)
}
