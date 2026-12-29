// The rules that find lore in the lines of the user's own books, ported from Field Guide: see lore/README.md. No
// Android and no PDF library here, so its tests run anywhere.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    `java-test-fixtures`
}
