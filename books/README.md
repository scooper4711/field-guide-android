# books

Asks the user's own books for their lore, keeps what they gave, and chooses which of it a page shows. Plain Kotlin, tested on the JDK. The app doesn't use it yet ([#77](https://github.com/scooper4711/field-guide-android/issues/77)).

## Three kinds of files

| File | Holds | Leaves the device? |
| --- | --- | --- |
| `fg-lore-1-<book>-<PDF>-<date>-<reader>-<version>-<asked>-<catalog>.json.gz` | One reading of one book: its lore, and which printing it came from | It's made so that it could, to the user's own other devices |
| `device.json` | The chosen folder, the PDFs looked at and what came of each, which readings were made here | Never |
| `index.json` | Which entries each reading has lore for, so that a page opens only the books it needs | Never; it's made again when it doesn't fit the readings, by name and size |

- **A reading's file is written once and never changed.** The same name always means the same lore.
- **A file from another device is kept as the bytes that came,** never written again: it can hold fields that only a later version knows.
- **The name alone says which reading of a book is the best:** the later edition, then the newer reader, then the newer catalog. Nothing is opened to choose.
- **A new field needs a new reader version or a new format number.** Otherwise two devices write two different files under one name, and one of them is lost.
- **The fields under `book` are those of Field Guide's `BookLore`,** name for name. Dates are text in whole seconds, UTC.
- **Of the three digests in the name, only the PDF's is whole.** Android takes 255 bytes for a name, and `AtomicFile` needs some of them while it writes.

## When something goes wrong

- **The app is stopped after a reading is written, before `device.json` is:** the lore is there, counts as from elsewhere, and its PDF is looked at again.
- **A broken reading** doesn't count as there, so a good one takes its place.
- **A reading that can't be opened right now** still counts as there: nothing is concluded from it.
- **A `device.json` that can't be read, or is a later version's,** is set aside under another name and never written over. The lore stays.
- **A PDF that is gone** changes nothing. Only "remove all" removes lore.

## Which book gives what

`SourcebookList` reads Field Guide's `sourcebooks.json`; the choice is ported from Field Guide's `SourcebookList.swift` and `LoreStore.swift` at commit `fdde4e7d`.

- **A deity:** the list names a book each for the stat lines, the prose and the divine intercession.
- **A creature of an adventure:** the lore of the bestiary creature the list names, else its own book's.
- **A creature of a bestiary:** the new editions first, then its own book, then the other bestiaries.
- **An ancestry or class:** the book Foundry credits.
- **The sample of the entry's game** comes after every book in these lists. When an adventure's creature shares a bestiary creature's lore, the sample is asked before the adventure's own book, as in Field Guide.

`BookQuestions` is what the reader looks for in a book. Its digest is in the reading's name, so a book is read again when the catalog or the list brings other names.

## From a book's pages to its lore

| Part | What it does |
| --- | --- |
| `SourcebookList.named` | Which book a file is, by its own name, its folder's, or the product's number |
| `BookNotice` | Which book a file with another name is, by what its last eight pages say: a sample's title, else the last copyright line that names a book of the list |
| `BookAnswer` | Puts the questions to the rules in `lore`, and gives a verdict with the lore |

- **A deity's stat lines come from a table when the book has one,** else from the write-up.
- **Whatever fails in a rule is a verdict about the book,** never a crash: nobody has checked the PDF. Only a stop passes through (`ReadingStopped`), and leaves no verdict.
- **`RULES_VERSION` goes up when the rules change what they find,** so that books are read again. It says nothing about Field Guide's own number.

Every reading is opened as if a stranger had written it: limits on its size, packed and unpacked, and a reason instead of a crash.
