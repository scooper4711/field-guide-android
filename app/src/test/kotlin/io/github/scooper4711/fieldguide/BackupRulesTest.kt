package io.github.scooper4711.fieldguide

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import org.w3c.dom.Element

/**
 * What leaves the device in Android's backup: what the user last chose, and nothing else. So not the lore with its
 * `device.json` and `index.json`, and not the sync's `sync.json`, wherever they lie: a rule that includes one file
 * leaves out all others.
 */
class BackupRulesTest {
    private val choices = listOf("include sharedpref:${DeviceChoiceStore.NAME}.xml")

    private fun elements(file: String): List<Element> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/$file"))
        val all = document.getElementsByTagName("*")
        return (0 until all.length).map { all.item(it) as Element }
    }

    private fun Element.rule() = "$tagName ${getAttribute("domain")}:${getAttribute("path")}"

    @Test
    fun aBackupHoldsOnlyWhatTheUserChose() {
        assertEquals(choices, elements("res/xml/backup_rules.xml").drop(1).map { it.rule() })
    }

    @Test
    fun theCloudAndANewDeviceGetTheSame() {
        val rules = elements("res/xml/data_extraction_rules.xml").filter { it.hasAttribute("domain") }
        val parts = rules.groupBy({ (it.parentNode as Element).tagName }, { it.rule() })
        assertEquals(mapOf("cloud-backup" to choices, "device-transfer" to choices), parts)
    }

    /** Without them Android takes everything but the no-backup folder. */
    @Test
    fun theAppNamesBothRules() {
        val app = elements("AndroidManifest.xml").single { it.tagName == "application" }
        val named = listOf("android:allowBackup", "android:dataExtractionRules", "android:fullBackupContent")
        assertEquals(
            listOf("true", "@xml/data_extraction_rules", "@xml/backup_rules"),
            named.map(app::getAttribute)
        )
    }
}
