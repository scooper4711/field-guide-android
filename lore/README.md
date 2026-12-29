# Lore

The rules that find lore in the user's own sourcebooks, ported from [Field Guide](https://github.com/scooper4711/field-guide)'s `Sources/SourcebookLore` at commit `83f2a0b`, whose reader is version 6. They get a book's lines and give creatures' lore. They never open a PDF.

**The limits and distances in the rules are Field Guide's.** They were found on real books. Never tune them to what another PDF library measures: a difference in what is found is looked into where the lines are made.

## What is ported

| Field Guide | Here | Tests |
| --- | --- | --- |
| `TextLine` (the types) | `TextLine.kt`, with `Box` for `CGRect` and `TextPage` for a `PDFPage` | Our own |
| `TextRepair` | `TextRepair.kt` | `TextRepairTests`, all 5 |
| `DeityLore`, `Intercession`, `StatLine` | `DeityLore.kt` | `DeityLoreTests`, all 5 |
| `CreatureLore` | `CreatureLore.kt`, `HtmlText.kt` | 2 of `CreatureWriteupsTests` |
| `DetailsLore` | `DetailsLore.kt` | Our own |
| `SourcedLore` | `SourcedLore.kt` | 1 of `SourcedLoreTests`; the other 3 need the store |
| `ColumnOrder` | `ColumnOrder.kt` | 1 of `CreatureWriteupsTests`, as three |
| `ParagraphReader`, `IntercessionReader` | The same names | Our own |
| `CreatureWriteups`, `CreatureSection` | The same names, and `StatHeading.kt` | The other 8 of `CreatureWriteupsTests` |
| `WriteupReader.bodyFont` | `BodyFont.kt` | Our own |

Not ported yet: ancestries and classes, deities' write-ups, the deity table, the list of books, and the store.

## Where it differs on purpose

- **A line's box** counts from the page's lower left corner with y growing upward, as in Field Guide. Whatever reads the PDF turns it, once.
- **Two body fonts with as many letters:** the first one wins. Field Guide leaves it to chance.
- **The number of letters** in a line is counted after accents are joined to their letters, which is close to Swift's count, not the same for joined emoji.

## Known differences in what is found

| Book | Field Guide | Here | Why |
| --- | --- | --- | --- |
| Monster Core | 443 creatures | 445 | A stat heading set on two lines, which PDFKit garbles: the Adult and Ancient Empyreal Dragon |

The 445 were found by Field Guide's own rules in PDFBox's lines. This port hasn't read a real book yet.
