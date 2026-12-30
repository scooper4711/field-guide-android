package io.github.scooper4711.fieldguide.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WakefulnessTest {
    private val calls = mutableListOf<String>()
    private val awake = Wakefulness({ calls += "hold" }, { calls += "let go" })

    @Test
    fun itIsHeldWhileThereIsWorkAndAnewForEachBook() {
        awake.during {
            awake.renew()
            calls += "book"
        }
        assertEquals(listOf("hold", "hold", "book", "let go"), calls)
        awake.renew()
        assertEquals("let go", calls.last(), "Nobody works")
    }

    @Test
    fun itIsLetGoWhenTheWorkFails() {
        assertFailsWith<IllegalStateException> { awake.during { error("broken") } }
        assertEquals(listOf("hold", "let go"), calls)
    }

    @Test
    fun aSecondWorkerLeavesItToTheFirst() {
        awake.during {
            awake.during { calls += "nothing to do" }
            calls += "still reading"
        }
        assertEquals(listOf("hold", "hold", "nothing to do", "still reading", "let go"), calls)
    }
}
