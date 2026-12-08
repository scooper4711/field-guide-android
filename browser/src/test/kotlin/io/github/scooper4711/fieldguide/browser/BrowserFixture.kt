package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.SampleCatalog
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createTempDirectory
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** A browser on the test's own clock, and the folder its catalog is in. */
class BrowserFixture(val browser: Browser, val choices: Map<String, String>, private val scope: TestScope) {
    /** Lets everything the browser started finish. */
    fun settle() = scope.testScheduler.advanceUntilIdle()

    /** Lets this much time pass, and what is due in it run. */
    fun advance(time: Duration) {
        scope.testScheduler.advanceTimeBy(time)
        scope.testScheduler.runCurrent()
    }

    val resultNames: List<String> get() = browser.browse.value.results.map { it.name }
    val pageNames: List<String> get() = browser.pages.value.map { it.page.name }
}

/**
 * Runs `body` on a started browser. It reads the sample catalog, or whatever `install` gives for the test's folder,
 * and starts from the choices in `kept`, as if an earlier launch had made them.
 */
fun browserTest(
    install: (Path) -> String = ::installSample,
    kept: Map<String, String> = emptyMap(),
    body: BrowserFixture.() -> Unit,
) = runTest {
    val choices = kept.toMutableMap()
    val folder = createTempDirectory("browser-test")
    // A scope of its own, not the test's background scope, whose work the scheduler doesn't wait for. Reading and
    // computing get dispatchers of their own, as in the app, so the browser really leaves its thread for them.
    val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
    val dispatchers = BrowserDispatchers(StandardTestDispatcher(testScheduler), StandardTestDispatcher(testScheduler))
    val browser = Browser(scope, BrowserEnvironment(MemoryChoiceStore(choices), dispatchers) { install(folder) })
    try {
        browser.start()
        BrowserFixture(browser, choices, this).apply { settle() }.body()
    } finally {
        scope.cancel()
        browser.close()
        Files.walk(folder).sorted(Comparator.reverseOrder()).forEach(Files::delete)
    }
}

private fun installSample(folder: Path): String =
    folder.resolve("catalog.sqlite").absolutePathString().also { SampleCatalog.write(it) }
