package gambi.global.os26launcher.domain.usecase

import gambi.global.os26launcher.domain.photo.PhotoWidgetRepository
import gambi.global.os26launcher.domain.repository.AppWidgetRepository
import gambi.global.os26launcher.domain.today.TodayWidgetsRepository
import gambi.global.os26launcher.domain.repository.WidgetStackRepository
import gambi.global.os26launcher.domain.weather.WeatherPlacesRepository
import javax.inject.Inject

/**
 * TV-3 — xóa một widget khỏi Today View, dọn luôn địa điểm thời tiết và ảnh riêng của nó (như [RemoveWidgetUseCase] trên Home).
 * TA: widget app khác thì giải phóng id host SAU khi đã gỡ khỏi kho (như `LayoutReconciler`: xóa hàng trước, giải phóng sau).
 */
class RemoveTodayWidgetUseCase @Inject constructor(
    private val today: TodayWidgetsRepository,
    private val weatherPlaces: WeatherPlacesRepository,
    private val photoWidgets: PhotoWidgetRepository,
    private val widgetStacks: WidgetStackRepository,
    private val appWidgets: AppWidgetRepository,
    private val clockCities: gambi.global.os26launcher.domain.clock.ClockCitiesRepository // CK
) {
    suspend operator fun invoke(id: Long) {
        // SS Task 6: xóa ngăn xếp thì dọn cấu hình của mọi con; trạng thái ngăn xếp (widget_stacks) cũng bỏ.
        val removed = today.remove(id)
        removed.mapNotNull { it.appWidgetId }.takeIf { it.isNotEmpty() }?.let { appWidgets.release(it) }
        removed.forEach {
            weatherPlaces.forgetWidget(it.id)
            photoWidgets.forget(it.id)
            clockCities.forget(it.id) // CK
        }
        widgetStacks.forget(listOf(id))
    }
}
