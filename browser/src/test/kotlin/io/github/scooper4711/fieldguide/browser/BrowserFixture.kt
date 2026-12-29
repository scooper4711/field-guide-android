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
    /** The name of the entry that shows; null when none does. */
    val pageName: String? get() = browser.page.value?.page?.name
}

/**
 * How a test's browser starts: it reads the sample catalog, or whatever `install` gives for the test's folder;
 * `kept` holds its choices, as if an earlier launch had made them; and the test begins once the catalog is open
 * and its first list shows, unless `settlesStart` is false. `saved` is what an earlier browser's screen was kept
 * as, and
 * `lore` what the user's books add.
 */
class BrowserSetup(
    val install: (Path) -> String = ::installSample,
    val kept: Map<String, String> = emptyMap(),
    val settlesStart: Boolean = true,
    val saved: String? = null,
    val lore: PageLore = PageLore.NONE,
)

/** Runs `body` on a started browser. */
fun browserTest(setup: BrowserSetup = BrowserSetup(), body: BrowserFixture.() -> Unit) = runTest {
    val choices = setup.kept.toMutableMap()
    val folder = createTempDirectory("browser-test")
    // A scope of its own, not the test's background scope, whose work the scheduler doesn't wait for. Reading and
    // computing get dispatchers of their own, as in the app, so the browser really leaves its thread for them.
    val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
    val dispatchers = BrowserDispatchers(StandardTestDispatcher(testScheduler), StandardTestDispatcher(testScheduler))
    val environment = BrowserEnvironment(MemoryChoiceStore(choices), dispatchers, setup.saved, setup.lore) {
        setup.install(folder)
    }
    val browser = Browser(scope, environment)
    try {
        browser.start()
        BrowserFixture(browser, choices, this).apply { if (setup.settlesStart) settle() }.body()
    } finally {
        scope.cancel()
        browser.close()
        Files.walk(folder).sorted(Comparator.reverseOrder()).forEach(Files::delete)
    }
}

private fun installSample(folder: Path): String =
    folder.resolve("catalog.sqlite").absolutePathString().also { SampleCatalog.write(it) }
