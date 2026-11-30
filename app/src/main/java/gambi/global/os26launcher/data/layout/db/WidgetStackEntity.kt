package gambi.global.os26launcher.data.layout.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * SS (Room v4) — trạng thái của một ngăn xếp widget (Smart Stack). Không nằm trong `launcher_items` để vuốt đổi widget đang hiện không làm
 * vô hiệu hóa (và dựng lại) cả bố cục Home.
 *
 * - [stackId]: id hàng ngăn xếp trong `launcher_items` (Home), hoặc id ngăn xếp của Today (dải >= 2^40, `TodayWidget.ID_BASE`). Không khóa ngoại
 *   (Today không nằm trong Room): xóa ngăn xếp thì người xóa gọi `WidgetStackRepository.forget`.
 * - [currentChildId]: widget đang hiện (theo id, không theo chỉ số, để đổi thứ tự không lệch); 0 = chưa đặt (hiện widget đầu).
 * - [smartRotate]: công tắc Xoay vòng thông minh, mặc định bật (như iOS).
 * - [manualAt]: lúc người dùng tự vuốt gần nhất (ms, `System.currentTimeMillis`), 0 = chưa; Xoay vòng thông minh nghỉ 1 giờ sau đó.
 */
@Entity(tableName = "widget_stacks")
data class WidgetStackEntity(
    @PrimaryKey val stackId: Long,
    val currentChildId: Long = 0,
    val smartRotate: Boolean = true,
    val manualAt: Long = 0
)
