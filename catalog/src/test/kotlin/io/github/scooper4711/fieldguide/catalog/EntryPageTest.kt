package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryPageTest {
    @Test
    fun aPlainTargetIsTheEntryAtItsTop() {
        assertEquals(EntryLink.Target("Compendium.pf2e.x.Item.1", isDetails = false, anchor = ""),
                     EntryLink.entry(of = "Compendium.pf2e.x.Item.1"))
    }

    @Test
    fun aDetailsTargetOpensTheDetails() {
        val target = EntryLink.details(of = "Compendium.pf2e.classes.Item.2")
        assertEquals(EntryLink.Target("Compendium.pf2e.classes.Item.2", isDetails = true, anchor = ""),
                     EntryLink.entry(of = target))
    }

    @Test
    fun anyOtherFragmentIsAHeadingToScrollTo() {
        assertEquals(EntryLink.Target("fieldguide.pf2e.areas", isDetails = false, anchor = "cone#2"),
                     EntryLink.entry(of = "fieldguide.pf2e.areas#cone#2"))
    }

    @Test
    fun detailsShowWithoutTheLoreMarker() {
        val page = EntryPage("id", "Elf", GameSystem.PATHFINDER, html = "<p>Elf</p>",
                             details = "<h2>Elf</h2>${EntryPage.LORE_MARKER}<h2>Elf Mechanics</h2>")
        assertEquals("<h2>Elf</h2><h2>Elf Mechanics</h2>", page.detailsWithoutLore)
    }

    @Test
    fun anItemPathNamesItsSystemNameAndIcon() {
        val item = ItemArtPath.of("item/pf2e/Staff of Fire?fallback=rexard/staff_08_b.webp")
        assertEquals(ItemArtPath(GameSystem.PATHFINDER, "Staff of Fire", "rexard/staff_08_b.webp"), item)
        assertEquals("item/pf2e/Staff of Fire?fallback=rexard/staff_08_b.webp", item?.path)
    }

    @Test
    fun anItemPathMayHaveNoIconAndASlashInItsName() {
        assertEquals(ItemArtPath(GameSystem.STARFINDER, "Rod/Staff", ""), ItemArtPath.of("item/sf2e/Rod/Staff"))
    }

    @Test
    fun otherPathsAreNotItems() {
        assertNull(ItemArtPath.of("rexard/icon.webp"))
        assertNull(ItemArtPath.of("item/dnd5e/Sword?fallback=x.webp"))
        assertNull(ItemArtPath.of("item/pf2e"))
    }
}
