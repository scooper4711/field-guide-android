package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageTemplateTest {
    @Test
    fun aDocumentLoadsTheStylesheetAndItsPicturesFromTheAppsOrigin() {
        val document = PageTemplate.document("""<img src="fieldguide:///images/rexard/a.webp"><p>Hi</p>""")
        assertTrue("""href="https://appassets.androidplatform.net/style/entry.css"""" in document, document)
        assertTrue("""<body><img src="https://appassets.androidplatform.net/images/rexard/a.webp"><p>Hi</p></body>"""
            in document, document)
        assertFalse("fieldguide:" in document)
        assertFalse("<script>" in document)
    }

    @Test
    fun anAnchorIsScrolledToWithItsIDEncoded() {
        val document = PageTemplate.document("<h2 id='x'>X</h2>", anchor = "a\"); alert(1) é")
        assertTrue("decodeURIComponent(\"a%22%29%3B%20alert%281%29%20%C3%A9\"))?.scrollIntoView()" in document,
                   document)
    }

    @Test
    fun aStyleIsLaidOverTheAppsStylesheetAndCannotCloseItsElement() {
        val document = PageTemplate.document("<p>Hi</p>", style = ":root{--text:#000}</style><script>")
        assertTrue("""entry.css"><style>:root{--text:#000}<\/style><script></style></head>""" in document, document)
        assertFalse("<style>" in PageTemplate.document("<p>Hi</p>"))
    }

    @Test
    fun onlyALinkToTheSamePageIsAnAnchor() {
        assertTrue(PageTemplate.isAnchor("https://appassets.androidplatform.net/#cone"))
        assertFalse(PageTemplate.isAnchor("https://appassets.androidplatform.net/images/a.webp#x"))
        assertFalse(PageTemplate.isAnchor("entry:Compendium.pf2e.x.Item.1#details"))
    }

    @Test
    fun storedFilesAreServedFromTheirFolders() {
        assertEquals("style/entry.css", PageResource.file("/style/entry.css"))
        assertTrue(PageResource.isStylesheet("style/entry.css"))
        assertFalse(PageResource.isStylesheet("fonts/Pathfinder-Icons.ttf"))
        assertEquals("fonts/Pathfinder-Icons.ttf", PageResource.file("/fonts/Pathfinder-Icons.ttf"))
        assertEquals("images/rexard/a b.webp", PageResource.file("/images/rexard/a b.webp"))
    }

    @Test
    fun anItemShowsItsStoredIconAndACreatureNothing() {
        assertEquals("images/rexard/staff.webp",
                     PageResource.file("/images/item/pf2e/Staff of Fire?fallback=rexard/staff.webp"))
        assertNull(PageResource.file("/images/item/pf2e/Staff of Fire?fallback="))
        assertNull(PageResource.file("/images/creature/pf2e.pathfinder-monster-core.5iqk"))
        assertNull(PageResource.image(""))
    }

    @Test
    fun pathsOutsideTheFoldersAreRefused() {
        assertNull(PageResource.file("/images/../catalog.sqlite"))
        assertNull(PageResource.file("/images/item/pf2e/x?fallback=../catalog.sqlite"))
        assertNull(PageResource.file("/catalog.sqlite"))
        assertNull(PageResource.file("/"))
    }

    @Test
    fun filesHaveTheirMimeTypes() {
        assertEquals("image/webp", PageResource.mimeType("images/a.WEBP"))
        assertEquals("font/woff2", PageResource.mimeType("fonts/gelasio.woff2"))
        assertEquals("text/css", PageResource.mimeType("style/entry.css"))
        assertEquals("application/octet-stream", PageResource.mimeType("images/unknown"))
    }
}
