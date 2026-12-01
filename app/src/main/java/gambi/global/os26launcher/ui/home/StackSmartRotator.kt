package gambi.global.os26launcher.ui.home

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import gambi.global.os26launcher.domain.layout.StackRelevance
import gambi.global.os26launcher.domain.model.PlacedStack
import gambi.global.os26launcher.domain.model.PlacedWidget
import gambi.global.os26launcher.domain.model.StackState
import gambi.global.os26launcher.domain.model.weather.WeatherCondition
import gambi.global.os26launcher.domain.model.weather.WeatherState
import gambi.global.os26launcher.ui.widget.WeatherWidgetHub
import java.time.LocalTime

/**
 * SS Task 7 — Xoay vòng thông minh: dựng bối cảnh (giờ, pin, thời tiết của từng widget Thời tiết) rồi để [StackRelevance] chọn widget cho mỗi
 * ngăn xếp. Chỉ gọi lúc ngăn xếp CHƯA ở trước mắt người dùng (Home quay lại tiền cảnh, trang có ngăn xếp vừa dừng trên màn, Today vừa mở hẳn);
 * bỏ qua ngăn xếp đã tắt xoay vòng hoặc người dùng vừa tự vuốt trong [StackRelevance.MANUAL_COOLDOWN_MS]. Đổi thì [apply] (id ngăn xếp, id con).
 */
internal class StackSmartRotator(
    private val context: Context,
    private val states: () -> Map<Long, StackState>,
    private val apply: (stackId: Long, childId: Long) -> Unit
) {
    fun rotate(stacks: List<PlacedStack>, now: Long = System.currentTimeMillis()) {
        if (stacks.isEmpty()) return
        val all = states()
        val due = stacks.filter { s ->
            val st = all[s.itemId] ?: StackState(s.itemId)
            s.itemId > 0L && s.children.size > 1 && st.smartRotate && now - st.manualAt >= StackRelevance.MANUAL_COOLDOWN_MS
        }
        if (due.isEmpty()) return
        val signals = signals()
        due.forEach { s ->
            val ids = s.children.map { it.itemId }
            val current = (all[s.itemId] ?: StackState(s.itemId)).resolveCurrent(ids)
            val best = StackRelevance.pick(s.children.map { it.itemId to (it as? PlacedWidget)?.kind }, current, signals, ::weatherOf) // SA Q7: widget app = null
            if (best != current) apply(s.itemId, best)
        }
    }

    private fun signals(): StackRelevance.Signals {
        // Intent "dính" của hệ thống: đọc mức pin không cần đăng ký lâu dài (widget Pin không hiện thì hub không nghe).
        val battery = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return StackRelevance.Signals(LocalTime.now().hour, percent, plugged)
    }

    private fun weatherOf(widgetId: Long): StackRelevance.Weather? {
        val ready = WeatherWidgetHub.stateOf(WeatherWidgetHub.placeIdOf(widgetId)) as? WeatherState.Ready ?: return null
        val snap = ready.snapshot
        val nowS = System.currentTimeMillis() / 1000L
        val rainy = setOf(WeatherCondition.RAIN, WeatherCondition.THUNDERSTORM)
        val rainSoon = snap.condition in rainy ||
            (snap.forecast + snap.hourly).any { it.epochSeconds in nowS..nowS + RAIN_LOOKAHEAD_S && it.condition in rainy }
        return StackRelevance.Weather(rainSoon, snap.tempC)
    }

    private companion object {
        const val RAIN_LOOKAHEAD_S = 3 * 3600L // "mưa / giông trong vài giờ tới"
    }
}
