package gambi.global.os26launcher.domain.usecase

import gambi.global.os26launcher.domain.photo.PhotoWidgetRepository
import gambi.global.os26launcher.domain.today.TodayWidgetsRepository
import gambi.global.os26launcher.domain.repository.WidgetStackRepository
import gambi.global.os26launcher.domain.weather.WeatherPlacesRepository
import javax.inject.Inject

/** TV-3 — xóa một widget khỏi Today View, dọn luôn địa điểm thời tiết và ảnh riêng của nó (như [RemoveWidgetUseCase] trên Home). */
class RemoveTodayWidgetUseCase @Inject constructor(
    private val today: TodayWidgetsRepository,
    private val weatherPlaces: WeatherPlacesRepository,
    private val photoWidgets: PhotoWidgetRepository,
    private val widgetStacks: WidgetStackRepository
) {
    suspend operator fun invoke(id: Long) {
        // SS Task 6: xóa ngăn xếp thì dọn cấu hình của mọi con; trạng thái ngăn xếp (widget_stacks) cũng bỏ.
        val removed = today.remove(id)
        removed.forEach {
            weatherPlaces.forgetWidget(it)
            photoWidgets.forget(it)
        }
        widgetStacks.forget(listOf(id))
    }
}
