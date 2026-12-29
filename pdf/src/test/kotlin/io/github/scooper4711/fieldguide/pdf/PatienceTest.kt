package io.github.scooper4711.fieldguide.pdf

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PatienceTest {
    @Test
    fun lastsUntilTheTimeIsUpOrItIsCanceled() {
        var now = 1000L
        var isCanceled = false
        val patience = Patience(50, { now }) { isCanceled }
        now = 1049
        patience.check()
        isCanceled = true
        assertFailsWith<IOException> { patience.check() }
        isCanceled = false
        now = 1050
        assertFailsWith<IOException> { patience.check() }
    }
}
