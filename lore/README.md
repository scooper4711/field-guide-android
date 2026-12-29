# Lore

The rules that find lore in the user's own sourcebooks, ported from [Field Guide](https://github.com/scooper4711/field-guide)'s `Sources/SourcebookLore` at commit `83f2a0b`, whose reader is version 6. They get a book's lines and give creatures' lore, ancestries' and classes' Details, and deities' write-ups and tables. They never open a PDF.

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
| `DetailsWriteups` | The same name, `DetailsSectionReader`, `DetailsHeadings` and `DetailsParagraphs` | `DetailsWriteupsTests`, all 7, and our own |
| `DeityWriteups` | The same name | `DeityWriteupsTests`, all 6, and our own |
| `WriteupReader` | The same name, and `StatLineRules` | The same, and our own |
| `DeityTable`, `TableHeader` | The same names, on words instead of lines | `DeityTableTests`, both, and our own |
| `contentLines` of all three | `PageContent.kt` | Our own |
| `WriteupReader.bodyFont` | `BodyFont.kt` | Our own |

The list of books and the choice of what a page shows are in [`books`](../books/README.md).

## How lines are made

Field Guide gets its lines from PDFKit. Here a PDF reader gives letters, and `PageLines` makes the lines. **These rules are our own, not a port.** `Letter` is the border: its text, font, size and place are all this module knows of a PDF.

- **A line is cut at every gap wider than 0.8 of the font size,** since a reader often gives two columns as one line. The pieces on the same side of the columns' split are then joined again.
- **A line neither starts nor ends in a space,** in its text or in its box, and a space the reader adds is never a second one.
- **One hyphen and one space:** U+2010 and U+2011 become "-", and U+00A0 a space. PDF readers disagree about which hyphens are which.
- **Joined letters ("fi" as one sign) are taken apart.** Pictures and control characters are dropped.

**A page with a deity table's header also keeps its words,** each with its own place. A reader makes one line of cells that stand close together, so the table is read from words, and Field Guide's repairs of PDFKit's line boxes aren't needed. Other pages have no words, since a book has very many.

What judged them is Field Guide's own rules, run on lines made this way and on PDFKit's: they found every creature of Monster Core and every deity of Divine Mysteries that Field Guide finds, apart from the differences listed below.

## Where it differs on purpose

- **The soft hyphen** is kept until a paragraph is joined. Field Guide drops it with the control characters.
- **A line's box** counts from the page's lower left corner with y growing upward, as in Field Guide. Whatever reads the PDF turns it, once.
- **The deity table's columns** are parted where the fewest words stand between two labels. Field Guide parts them no further right than halfway, which on the real table cuts through Cleric Spells: with that border only 181 of 378 Divine Font cells held nothing but heal and harm, with this one all do.
- **Two body fonts with as many letters:** the first one wins. Field Guide leaves it to chance.
- **The number of letters** in a line is counted after accents are joined to their letters, which is close to Swift's count, not the same for joined emoji.
- **Two names compared** (`matchKey`) keep "ß" and letters no accent can be taken from ("ø", "ł"), which Field Guide folds. It matters the day a key is stored where Field Guide reads it.

## Known differences in what is found

| Book | Field Guide | Here | Why |
| --- | --- | --- | --- |
| Monster Core | 443 creatures | 445 | A stat heading set on two lines, which PDFKit garbles: the Adult and Ancient Empyreal Dragon |
| Player Core | The bullets in 9 of the 16 ancestries and classes are lost, so their lists are paragraphs | The lists | PDFKit gives a bullet as a line of its own, which stands in the margin that is cut off. PDFBox gives it with its text |
| Player Core | The deity Faith in the Fallen has no stat line | One, "Title" | Not looked into |
| Divine Mysteries | The Spirit Wall | Other capitals | The two readers disagree about upper and lower case in fonts of small capitals. Which is right isn't looked into |

These are differences between the readers: they were found by running Field Guide's own rules on both readers' lines.

**The deity table on the real one:** in the Divine Mysteries Web Supplement both readers find the same 378 deities. This one gives each of them 15 stat lines, and all cells but those of two columns, one weapon and one hyphen equal Field Guide's. The two are Cleric Spells and Divine Font, where the border differs on purpose, see above. A made-up PDF of 60 deities in eight columns, 7 points apart, comes out as drawn.

**The port against Field Guide's rules, on the same lines:** equal in every field for all 249 deities of Divine Mysteries, all 16 ancestries and classes of Player Core, and everything in Field Guide's two sample books. From the letters of Monster Core, the lines made here and the port's rules give the same 445 creatures as Field Guide's rules on the lines of the trial that chose the PDF library.
