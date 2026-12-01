package gambi.global.os26launcher.domain.layout

import gambi.global.os26launcher.domain.layout.StackPlanner.Kind
import gambi.global.os26launcher.domain.layout.StackPlanner.Participant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StackPlannerTest {

    private fun p(kind: Kind, x: Int = 2, y: Int = 2, count: Int = 1) = Participant(kind, x, y, count)

    @Test
    fun `builtin and app widgets of the same size stack in any combination`() {
        assertTrue(StackPlanner.canStack(p(Kind.BUILTIN_WIDGET), p(Kind.BUILTIN_WIDGET)))
        assertTrue(StackPlanner.canStack(p(Kind.APP_WIDGET), p(Kind.BUILTIN_WIDGET)))
        assertTrue(StackPlanner.canStack(p(Kind.BUILTIN_WIDGET), p(Kind.APP_WIDGET)))
        assertTrue(StackPlanner.canStack(p(Kind.APP_WIDGET), p(Kind.APP_WIDGET)))
        assertTrue(StackPlanner.canStack(p(Kind.APP_WIDGET), p(Kind.STACK, count = 3)))
    }

    @Test
    fun `app widgets of any matching size stack`() {
        assertTrue(StackPlanner.canStack(p(Kind.APP_WIDGET, 4, 1), p(Kind.APP_WIDGET, 4, 1)))
        assertTrue(StackPlanner.canStack(p(Kind.APP_WIDGET, 1, 1), p(Kind.STACK, 1, 1, 2)))
    }

    @Test
    fun `different sizes never stack`() {
        assertFalse(StackPlanner.canStack(p(Kind.APP_WIDGET, 2, 2), p(Kind.BUILTIN_WIDGET, 4, 2)))
        assertFalse(StackPlanner.canStack(p(Kind.APP_WIDGET, 4, 1), p(Kind.APP_WIDGET, 4, 2)))
    }

    @Test
    fun `a full stack, a stack as source and other items are rejected`() {
        assertFalse(StackPlanner.canStack(p(Kind.APP_WIDGET), p(Kind.STACK, count = StackPlanner.MAX_ITEMS)))
        assertFalse(StackPlanner.canStack(p(Kind.STACK, count = 2), p(Kind.BUILTIN_WIDGET)))
        assertFalse(StackPlanner.canStack(p(Kind.OTHER), p(Kind.BUILTIN_WIDGET)))
        assertFalse(StackPlanner.canStack(p(Kind.APP_WIDGET), p(Kind.OTHER)))
    }
}
