# books

Asks the user's own books for their lore, keeps what they gave, and chooses which of it a page shows. Plain Kotlin, tested on the JDK. The app shows what is kept here, but can't read a book yet ([#77](https://github.com/scooper4711/field-guide-android/issues/77)).

## Three kinds of files

| File | Holds | Leaves the device? |
| --- | --- | --- |
| `fg-lore-1-<book>-<PDF>-<date>-<reader>-<version>-<asked>-<catalog>.json.gz` | One reading of one book: its lore, and which printing it came from | It's made so that it could, to the user's own other devices |
| `device.json` | The chosen folder, the PDFs looked at and what came of each, the ones that were started without an answer, which readings were made here | Never |
| `index.json` | Which entries each reading has lore for, so that a page opens only the books it needs. An entry is made while its reading is kept | Never; it's made again when it doesn't fit the readings, by name and size |

- **A reading's file is written once and never changed.** The same name always means the same lore.
- **A file from another device is kept as the bytes that came,** never written again: it can hold fields that only a later version knows.
- **The name alone says which reading of a book is the best:** the later edition, then the newer reader, then the newer catalog. Nothing is opened to choose.
- **A new field needs a new reader version or a new format number.** Otherwise two devices write two different files under one name, and one of them is lost.
- **The fields under `book` are those of Field Guide's `BookLore`,** name for name. Dates are text in whole seconds, UTC.
- **Of the three digests in the name, only the PDF's is whole.** Android takes 255 bytes for a name, and `AtomicFile` needs some of them while it writes.

## When something goes wrong

- **The app is stopped after a reading is written, before `device.json` is:** the lore is there, counts as from elsewhere, and its PDF is opened again for its digest.
- **A broken reading** doesn't count as there, so a good one takes its place.
- **A reading that can't be opened right now** still counts as there: nothing is concluded from it.
- **A `device.json` that can't be read, or is a later version's,** is set aside under another name and never written over. The lore stays.
- **A PDF that is gone** changes nothing. Only "remove all" removes lore.

## Which book gives what

`SourcebookList` reads Field Guide's `sourcebooks.json`; `checkBookList` stops a build whose list the app can't use. The choice is ported from Field Guide's `SourcebookList.swift` and `LoreStore.swift` at commit `fdde4e7d`.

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

## Reading many books

`BookRun` reads the user's PDFs one after another, on its caller's thread. `BookPlan` says which: of a folder, the largest PDF of each book that its name says it is, unless it was answered already. What opens a PDF is behind `BookPages`, so nothing here knows Android or the PDF library.

`BookStanding` says for the screen how each book of the list stands, by the same rules and without opening a PDF.

A try is noted before a book's pages are asked for, since a book can bring down the whole app. Every end that isn't a failure takes it away. One that failed once comes last in the next run; one that failed twice is read only when the user asks for it.

| How a book's turn ends | Remembered | Read again |
| --- | --- | --- |
| It gave lore, or has none | That | No |
| A rule fails on it, or it gives more lore than any book has | It can't be read | No |
| It is protected, broken, or has more in it than any book has | That, or it can't be read | No |
| Its reader died or was too slow, or the app died | The try | In the next run, last; after two only when the user asks |
| The rules took too long | Two tries | Only when the user asks |
| The user canceled, or something else wanted the thread | Nothing, and the run ends | In the next run |
| The file is gone, changed meanwhile, or there is no room for reading it | Nothing | In the next run |
| The device can't write | Nothing more, and the run ends | In the next run, perhaps last |
| It isn't a book of the list | Nothing | When the user chooses it again |

- **An answer that is there is kept,** whatever stopped the run meanwhile. A cancel comes before a reader's failure, and an interruption nobody ordered before a failure to write.
- **Only `RunStop` interrupts the thread, and only while the rules run.** It writes down why first. At any other time an interruption could break the writing of a file.
- **The file's digest is made only when its size or date is new.** Lore of the same PDF, rules and questions that is here already, from another device too, is used instead of reading the book.
