package gambi.global.os26launcher.domain.usecase

import gambi.global.os26launcher.domain.photo.PhotoWidgetRepository
import gambi.global.os26launcher.domain.repository.LayoutRepository
import gambi.global.os26launcher.domain.repository.WidgetStackRepository
import gambi.global.os26launcher.domain.weather.WeatherPlacesRepository
import javax.inject.Inject

/**
 * G2c — xóa một widget khỏi bố cục (xóa hàng; không dồn ô, không xóa trang trống, không ghi `hidden_apps`).
 * WX Task 5: dọn luôn địa điểm riêng của widget đó (nếu có) ở danh sách thời tiết; widget khác loại không có mục nào nên gọi này là no-op.
 * G3b Task 1: dọn luôn thư mục ảnh của widget Ảnh (cũng no-op với loại khác).
 * SS: [itemId] là ngăn xếp thì mọi widget con bị xóa cùng (dọn cấu hình của từng con) và trạng thái ngăn xếp bị xóa; [itemId] là con của ngăn
 * xếp (dấu "−" ở chế độ Sửa ngăn xếp) thì ngăn xếp còn <= 1 con được giải tán trong cùng transaction.
 */
class RemoveWidgetUseCase @Inject constructor(
    private val layoutRepository: LayoutRepository,
    private val weatherPlaces: WeatherPlacesRepository,
    private val photoWidgets: PhotoWidgetRepository,
    private val widgetStacks: WidgetStackRepository
) {
    suspend operator fun invoke(itemId: Long) {
        val removed = layoutRepository.removeItem(itemId)
        for (id in (removed + itemId).distinct()) {
            weatherPlaces.forgetWidget(id)
            photoWidgets.forget(id)
        }
        widgetStacks.forget(listOf(itemId)) // no-op nếu không phải ngăn xếp
    }
}
