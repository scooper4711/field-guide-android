package io.github.scooper4711.fieldguide.books

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CatalogNumberTest {
    private val folder = Files.createTempDirectory("catalog").toFile()
    private val tag = File(folder, "tag")
    private val output = File(folder, "number")

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    private fun build(vararg more: String): String {
        CatalogNumber.write(listOf(tag.path, output.path, *more))
        return output.readText()
    }

    @Test
    fun theVersionComesBeforeTheBuild() {
        assertEquals(203_000_797, CatalogNumber.of("bundle-2.3.0-797"))
        val byAge = listOf(
            "bundle-2.2.0-652", "bundle-2.2.0-750", "bundle-2.2.1-805", "bundle-2.3.0-797", "bundle-2.9.9-99999",
            "bundle-2.10.0-1", "bundle-3.0.0-1", "bundle-9.99.9-99999",
        ).map(CatalogNumber::of)
        assertEquals(byAge.sorted().distinct(), byAge)
        assertTrue(CatalogNumber.NONE < CatalogNumber.of("bundle-0.0.0-1"))
    }

    @Test
    fun everyNumberFitsAReadingsName() {
        val name = Samples.reading.name.copy(catalog = CatalogNumber.of("bundle-9.99.9-99999"))
        assertEquals(name, ReadingName.parse(name.fileName))
    }

    @Test
    fun anythingButABundlesTagIsRefused() {
        val refused = listOf(
            "bundle-10.0.0-1", "bundle-2.100.0-1", "bundle-2.2.10-1", "bundle-2.2.0-100000", "bundle-2.2.0-0",
            "bundle-2.02.0-1", "bundle-2.2.0-0652", "bundle-2.2-652", "bundle-2.2.0", "v2.2.0-652", "2.2.0-652",
            "bundle-2.2.0-652-beta", " bundle-2.2.0-652", "bundle-2.2.0-652\n", "",
        )
        refused.forEach { assertFailsWith<IllegalArgumentException>(it) { CatalogNumber.of(it) } }
    }

    @Test
    fun aBuildTakesTheNumberOfItsBundle() {
        tag.writeText("bundle-2.2.0-652\n")
        assertEquals("202000652", build())
        assertEquals("202000652", build("release"))
    }

    @Test
    fun onlyALocalBuildMayShipACatalogWithoutANumber() {
        assertEquals("0", build())
        assertFailsWith<IllegalArgumentException> { build("release") }
    }

    @Test
    fun aTagThatCannotBeReadIsNeverNone() {
        tag.writeText("")
        assertFailsWith<IllegalArgumentException> { build() }
        tag.delete()
        tag.mkdir()
        assertFailsWith<IllegalArgumentException> { build() }
    }
}
