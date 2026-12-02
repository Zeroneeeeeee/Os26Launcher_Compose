package gambi.global.os26launcher.ui.home.compose

import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.designsystem.compose.DsBottomSheetLayer
import gambi.global.os26launcher.core.designsystem.compose.DsRow
import gambi.global.os26launcher.core.designsystem.compose.DsRowTrailing
import gambi.global.os26launcher.core.designsystem.compose.DsSearchField
import gambi.global.os26launcher.core.designsystem.compose.DsTextStyles
import gambi.global.os26launcher.data.clock.ClockZones
import gambi.global.os26launcher.domain.clock.ClockCitiesRepository
import gambi.global.os26launcher.domain.model.WidgetKind
import gambi.global.os26launcher.ui.widget.ClockCitiesHub
import gambi.global.os26launcher.ui.widget.WidgetFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/**
 * CK (2026-12-02) — bảng chọn thành phố của widget Đồng hồ "Thành phố" / "Giờ quốc tế", mở khi chạm widget (ngoài chế độ sửa; Home, Today, con
 * của ngăn xếp). Danh sách OFFLINE ([ClockZones], tên theo ngôn ngữ máy), tìm không dấu.
 * - Thành phố: ô tìm + danh sách; chạm một thành phố là lưu và đóng.
 * - Giờ quốc tế: 4 dòng thành phố đang hiện; chạm một dòng mở ô tìm + danh sách để thay dòng đó (lưu ngay), xong quay lại 4 dòng.
 * Ghi vào [ClockCitiesRepository]; widget vẽ lại qua `ClockCitiesHub`.
 */
internal class ClockCityPicker(
    private val activity: ComponentActivity,
    private val repository: ClockCitiesRepository
) {
    private var target by mutableStateOf<Pair<Long, WidgetKind>?>(null)

    /** Giờ quốc tế: dòng đang thay (-1 = đang xem 4 dòng). */
    private var editing by mutableIntStateOf(-1)

    /** Thành phố đang hiện của widget (cập nhật ngay khi chọn, không chờ kho phát lại). */
    private var zones by mutableStateOf<List<String>>(emptyList())

    val isOpen: Boolean get() = target != null

    fun show(itemId: Long, kind: WidgetKind) {
        if (!kind.hasCities) return
        editing = if (kind == WidgetKind.CLOCK_CITY) 0 else -1
        zones = ClockCitiesHub.zonesOf(itemId, kind)
        target = itemId to kind
    }

    fun closeIfOpen() {
        target = null
        editing = -1
    }

    /** Gọi một lần trong `setContent` của `HomeActivity`, trên các lớp khác. */
    @Composable
    fun Render() {
        val (itemId, kind) = target ?: return
        val world = kind == WidgetKind.CLOCK_WORLD
        val title = stringResource(if (world) R.string.clock_world_sheet_title else R.string.clock_city_sheet_title)
        androidx.compose.runtime.key(itemId, kind) {
            DsBottomSheetLayer(onDismiss = ::closeIfOpen, title = title, maxHeightFraction = MAX_HEIGHT) {
                if (world && editing < 0) WorldRows() else Search(itemId, kind, Modifier.weight(1f)) // WC W6
            }
        }
    }

    @Composable
    private fun WorldRows() {
        val locale = currentLocale()
        val now = remember { Instant.now() }
        val zones = zones
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            zones.forEachIndexed { i, zoneId ->
                val city = remember(zoneId, locale) { ClockZones.of(zoneId, locale) }
                DsRow(
                    title = city?.name ?: zoneId,
                    onClick = { editing = i },
                    description = offsetLabel(zoneId, now),
                    trailing = DsRowTrailing.Chevron,
                    showDivider = i < zones.lastIndex
                )
            }
        }
    }

    /**
     * WC W6 (chủ dự án 2026-12-02): màn tìm cao CỐ ĐỊNH bằng chỗ tối đa của sheet ([MAX_HEIGHT] màn): [modifier] = `weight(1f)` trong vùng nội dung
     * của `DsBottomSheetLayer`, danh sách lấp phần còn lại. Trước là `weight(1f, fill = false)` nên sheet cao thấp theo số kết quả khi gõ.
     */
    @Composable
    private fun Search(itemId: Long, kind: WidgetKind, modifier: Modifier) {
        val context = LocalContext.current
        val locale = currentLocale()
        val is24h = remember { DateFormat.is24HourFormat(context) }
        val now = remember { ZonedDateTime.now() }
        val all by produceState<List<ClockZones.City>?>(null, locale) { value = withContext(Dispatchers.Default) { ClockZones.all(locale) } }
        var query by remember { mutableStateOf("") }
        val q = ClockZones.normalize(query.trim())
        val shown = remember(all, q) { all?.filter { q.isEmpty() || it.searchKey.contains(q) }.orEmpty() }
        Column(modifier.fillMaxWidth()) {
            DsSearchField(query, { query = it }, stringResource(R.string.clock_city_search_hint), Modifier.fillMaxWidth().padding(vertical = 8.dp))
            if (all != null && shown.isEmpty()) {
                BasicText(
                    stringResource(R.string.clock_city_none),
                    style = DsTextStyles.body.copy(color = colorResource(R.color.ds_text_secondary)),
                    modifier = Modifier.padding(16.dp)
                )
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) { // WC W6: lấp hết chỗ còn lại (cao cố định)
                items(shown, key = { it.zoneId }) { city ->
                    val zone = remember(city.zoneId) { runCatching { ZoneId.of(city.zoneId) }.getOrNull() }
                    DsRow(
                        title = city.name,
                        onClick = { choose(itemId, kind, city.zoneId) },
                        description = offsetLabel(city.zoneId, now.toInstant()),
                        trailing = zone?.let { DsRowTrailing.Value(WidgetFormat.time(now.withZoneSameInstant(it), locale, is24h)) } ?: DsRowTrailing.None
                    )
                }
            }
        }
    }

    /** "Hôm nay, +2 giờ" — ngày và lệch giờ so với máy. */
    @Composable
    private fun offsetLabel(zoneId: String, now: Instant): String {
        val zone = runCatching { ZoneId.of(zoneId) }.getOrNull() ?: return ""
        val diff = java.time.temporal.ChronoUnit.DAYS.between(now.atZone(ZoneId.systemDefault()).toLocalDate(), now.atZone(zone).toLocalDate())
        val day = stringResource(
            when {
                diff < 0 -> R.string.clock_day_yesterday
                diff > 0 -> R.string.clock_day_tomorrow
                else -> R.string.clock_day_today
            }
        )
        val offset = stringResource(R.string.clock_offset_hours, ClockZones.formatOffset(ClockZones.offsetMinutes(zoneId, now)))
        return "$day, $offset"
    }

    private fun choose(itemId: Long, kind: WidgetKind, zoneId: String) {
        val next = if (kind == WidgetKind.CLOCK_WORLD) {
            zones.toMutableList().also { list -> if (editing in list.indices) list[editing] = zoneId }
        } else listOf(zoneId)
        zones = next
        activity.lifecycleScope.launch { repository.set(itemId, next) }
        if (kind == WidgetKind.CLOCK_WORLD) editing = -1 else closeIfOpen()
    }

    @Composable
    private fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT // đọc theo cấu hình (quan sát được); ROOT chỉ là dự phòng, như `RendererWidgetCell`

    private companion object {
        const val MAX_HEIGHT = 0.85f
    }
}
