package gambi.global.os26launcher.data.clock

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import gambi.global.os26launcher.core.coroutines.ApplicationScope
import gambi.global.os26launcher.domain.clock.ClockCitiesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

// Delegate ở CẤP FILE (bài học DataStoreModule). File riêng `clock_cities` (config-schema.md).
private val Context.clockCitiesDataStore: DataStore<Preferences> by preferencesDataStore(name = "clock_cities")

/**
 * CK — lưu thành phố của các widget Đồng hồ thành MỘT chuỗi `id|zone,zone;id|zone` (zone id IANA không chứa `|` `,` `;`). Mục hỏng bị bỏ khi
 * đọc; zone id lạ (máy không biết) vẫn giữ trong kho nhưng hub bỏ qua lúc vẽ.
 */
@Singleton
class ClockCitiesStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope scope: CoroutineScope
) : ClockCitiesRepository {

    override val cities: StateFlow<Map<Long, List<String>>> = context.clockCitiesDataStore.data
        .map { p -> decode(p[CITIES]) }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    override suspend fun set(widgetId: Long, zoneIds: List<String>) {
        val clean = zoneIds.filter { it.isNotBlank() && it.none { c -> c in RESERVED } }
        context.clockCitiesDataStore.edit { p ->
            val map = decode(p[CITIES]).toMutableMap()
            if (clean.isEmpty()) map.remove(widgetId) else map[widgetId] = clean
            p[CITIES] = encode(map)
        }
    }

    override suspend fun forget(widgetId: Long) {
        context.clockCitiesDataStore.edit { p ->
            val map = decode(p[CITIES])
            if (widgetId in map) p[CITIES] = encode(map - widgetId)
        }
    }

    private fun decode(raw: String?): Map<Long, List<String>> {
        if (raw.isNullOrEmpty()) return emptyMap()
        return raw.split(';').mapNotNull { entry ->
            val id = entry.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
            val zones = entry.substringAfter('|', "").split(',').filter { it.isNotBlank() }
            if (zones.isEmpty()) null else id to zones
        }.toMap()
    }

    private fun encode(map: Map<Long, List<String>>): String =
        map.entries.joinToString(";") { (id, zones) -> "$id|" + zones.joinToString(",") }

    private companion object {
        val CITIES = stringPreferencesKey("cities")
        val RESERVED = charArrayOf('|', ',', ';')
    }
}
