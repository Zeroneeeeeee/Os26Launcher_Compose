package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.layout.StackRelevance.Signals
import gambi.global.os26launcher.domain.layout.StackRelevance.Weather
import gambi.global.os26launcher.domain.model.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Test

class StackRelevanceTest {

    private val noon = Signals(hour = 12, batteryPercent = 80, charging = false)
    private val morning = Signals(hour = 7, batteryPercent = 80, charging = false)
    private val noWeather: (Long) -> Weather? = { null }

    @Test
    fun `an app widget is never rotated in`() {
        // App widget 3 vs battery at its base score: equal, so the current battery stays.
        val kids = listOf(3L to null, 1L to WidgetKind.BATTERY)
        assertEquals(1L, StackRelevance.pick(kids, 1L, noon, noWeather))
        // Even when listed first and the current widget is a low-score photo.
        assertEquals(2L, StackRelevance.pick(listOf(3L to null, 2L to WidgetKind.PHOTO), 2L, noon, noWeather))
    }

    @Test
    fun `a clearly more relevant builtin widget rotates away from an app widget`() {
        val kids = listOf(3L to null, 4L to WidgetKind.WEATHER)
        assertEquals(4L, StackRelevance.pick(kids, 3L, morning, noWeather))
    }

    @Test
    fun `an app widget stays when no builtin widget scores higher`() {
        val kids = listOf(3L to null, 5L to WidgetKind.PHOTO)
        assertEquals(3L, StackRelevance.pick(kids, 3L, noon, noWeather))
    }
}
