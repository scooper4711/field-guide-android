package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.Asking
import io.github.scooper4711.fieldguide.books.BookRun
import io.github.scooper4711.fieldguide.books.LoreSubjects
import io.github.scooper4711.fieldguide.books.SourcebookList
import java.io.Closeable
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OrderQueueTest {
    private val root = Files.createTempDirectory("orders").toFile()
    private val made = MadeUpBooks(root)
    private val asking = Asking(SourcebookList(), LoreSubjects(), 1)
    private val queue = OrderQueue { BookRun(made.lore, asking, made) { Closeable { } } }

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun itIsIdleOnlyWhenNothingWaitsAndNobodyWorks() {
        assertTrue(queue.isIdle)
        queue.add(Order.Folder)
        assertFalse(queue.isIdle, "an order waits")
        assertTrue(queue.work { _, _ -> assertFalse(queue.isIdle, "the last order is being carried out") })
        assertTrue(queue.isIdle)
    }

    @Test
    fun aWorkerThatFailsLeavesWhatWaits() {
        queue.add(Order.Folder)
        queue.add(Order.Chosen(emptyList()))
        assertFailsWith<IllegalStateException> { queue.work { _, _ -> error("a bug") } }
        assertFalse(queue.isIdle)
        val done = mutableListOf<Order>()
        queue.work { order, _ -> done += order }
        assertEquals(listOf<Order>(Order.Chosen(emptyList())), done)
    }
}
