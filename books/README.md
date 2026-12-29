# books

Keeps the lore the user's own books gave. Plain Kotlin, tested on the JDK. The app doesn't use it yet ([#77](https://github.com/scooper4711/field-guide-android/issues/77)).

## Two kinds of files

| File | Holds | Leaves the device? |
| --- | --- | --- |
| `fg-lore-1-<book>-<PDF>-<date>-<reader>-<version>-<asked>-<catalog>.json.gz` | One reading of one book: its lore, and which printing it came from | It's made so that it could, to the user's own other devices |
| `device.json` | The chosen folder, the PDFs looked at and what came of each, which readings were made here | Never |

- **A reading's file is written once and never changed.** The same name always means the same lore.
- **A file from another device is kept as the bytes that came,** never written again: it can hold fields that only a later version knows.
- **The name alone says which reading of a book is the best:** the later edition, then the newer reader, then the newer catalog. Nothing is opened to choose.
- **The fields under `book` are those of Field Guide's `BookLore`,** name for name. Dates are text in whole seconds, UTC.
- **Of the three digests in the name, only the PDF's is whole.** Android takes 255 bytes for a name, and `AtomicFile` needs some of them while it writes.

## When something goes wrong

- **The app is stopped after a reading is written, before `device.json` is:** the lore is there, counts as from elsewhere, and its PDF is looked at again.
- **A broken reading** doesn't count as there, so a good one takes its place.
- **A `device.json` that can't be read, or is a later version's,** is set aside under another name and never written over. The lore stays.
- **A PDF that is gone** changes nothing. Only "remove all" removes lore.

Every reading is opened as if a stranger had written it: limits on its size, packed and unpacked, and a reason instead of a crash.
