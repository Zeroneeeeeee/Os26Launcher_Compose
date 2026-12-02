package gambi.global.os26launcher.ui.widget

import gambi.global.os26launcher.data.clock.ClockZones
import gambi.global.os26launcher.domain.clock.ClockCitiesRepository
import gambi.global.os26launcher.domain.model.WidgetKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * CK (2026-12-02) — thành phố của các widget Đồng hồ "Thành phố" / "Giờ quốc tế" cho renderer (như [WeatherWidgetHub]: `object` sống xuyên
 * Activity, nối repository ở `LauncherApp`). Kho đổi thì [WidgetTicker.tickNow] để ô vẽ lại. Widget chưa đổi lần nào (kể cả bản xem trước,
 * `itemId = 0`) dùng mặc định: Thành phố = múi giờ máy; Giờ quốc tế = máy + [ClockZones.WORLD_DEFAULTS] (trùng máy thì thay bằng
 * [ClockZones.WORLD_SPARE]).
 */
internal object ClockCitiesHub {

    @Volatile
    private var saved: Map<Long, List<String>> = emptyMap()

    /** Tăng mỗi khi kho đổi: renderer so với số đã dựng để biết phải dựng lại bố cục (lối nhanh của kim giây). */
    @Volatile
    var version = 0
        private set

    fun init(repository: ClockCitiesRepository, scope: CoroutineScope) {
        scope.launch {
            repository.cities.collect { map ->
                withContext(Dispatchers.Main) {
                    if (map != saved) {
                        saved = map
                        version++
                        WidgetTicker.tickNow()
                    }
                }
            }
        }
    }

    /** Zone id hiện trên widget [itemId] loại [kind]: 1 với [WidgetKind.CLOCK_CITY], 4 với [WidgetKind.CLOCK_WORLD]; zone id lạ bị bỏ. */
    fun zonesOf(itemId: Long, kind: WidgetKind): List<String> {
        val own = saved[itemId].orEmpty().filter(::isValid)
        return when (kind) {
            WidgetKind.CLOCK_CITY -> listOf(own.firstOrNull() ?: ClockZones.systemZoneId())
            WidgetKind.CLOCK_WORLD -> (own + defaultsWorld()).distinct().take(WORLD_COUNT)
            else -> emptyList()
        }
    }

    /** Mặc định của Giờ quốc tế (máy trước). */
    fun defaultsWorld(): List<String> {
        val system = ClockZones.systemZoneId()
        val others = ClockZones.WORLD_DEFAULTS.map { if (it == system) ClockZones.WORLD_SPARE else it }
        return listOf(system) + others
    }

    private fun isValid(zoneId: String): Boolean = runCatching { ZoneId.of(zoneId) }.isSuccess

    const val WORLD_COUNT = 4
}
