# PDF

Opens the user's own PDFs and gives their pages' lines to [`lore`](../lore/README.md). The app doesn't use it yet ([#77](https://github.com/scooper4711/field-guide-android/issues/77)).

**The only module that declares the PDF library,** [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) 2.0.27.0; `checkOnlyThisModuleHasTheLibrary` holds that. BouncyCastle is left out: only a PDF locked with a certificate needs it, and such a book is reported as protected.

## Two processes

A PDF can come from anywhere, and a big library reads it. So that happens in a process of its own, without permissions, network or any of the app's files.

| The app | The reader |
| --- | --- |
| `BookOpener` starts a reader and hands it three open files: the book, a scratch file and a pipe's end | `ReaderService`, isolated, a new process for each book |
| `BookSession` decides: whether there is room (`ScratchFiles`), whether the reader started (`ReaderStart`), and what each way of failing means | `BookTask` decides when a reader ends, and that a failed one gives no verdict |
| `PageReader` takes the pages from the pipe. It trusts no count and no number, and drops every page of a book that didn't arrive whole | `BookReader` has PDFBox read the book; `LetterStripper` hands its letters to `PageLines` in `lore`; `PageWriter` sends the pages, then the verdict and the PDF's own date |
| Stops waiting when the time is up or the user cancels (`Patience`) | Ends itself at its time limit, and when the app lets go of it |

What goes through the pipe is never stored.

**`BookOpener.kt`, `ReaderService.kt` and `DescriptorFile.kt` hold only calls into Android,** which no test on the JDK can make. So they are outside the coverage gate, and `BookOpenerTest` runs them on an emulator: a change to one of them says in its pull request which run it had. Whatever decides something goes into another file, where the JDK tests it.

**`PickedBooks` is what a run through the user's books asks** (`BookPages` in [`books`](../books/README.md)). It finds each PDF by the address Android's file picker gave, and turns the reader's verdict into the run's answer. `ResolverFiles` opens the files. They belong to another app, so whatever that app fails to give is an `IOException`. This module uses nothing else of `books`.

**`ResolverFolders` lists the folder the user chose,** and `FolderWalk` goes through those below it, as the Mac does: one that can't be listed is left out. The tree is another app's answer too, so the walk has limits (`WalkLimits`).

## What can come of a book

| Verdict | When | Is it about the book? |
| --- | --- | --- |
| `READ` | Every page was read | Yes |
| `PROTECTED` | It wants a password or a certificate | Yes |
| `BROKEN` | It is no PDF, or the library can't read it | Yes |
| `NOT_THIS_TIME` | No memory, a failed read or write, too slow, canceled, or the reader died | No |
| `NO_ROOM` | No space for the scratch file, reserved before the reading starts | No |

**PDFBox mends over a failed read** and then says that all is well. So `PlacedFile` remembers its first failure, and a book read with one is `NOT_THIS_TIME`, however whole it looks.

## Rules

- **One thread.** `BookSource` and `BookScratch` don't lock.
- **The scratch file is needed:** a big book doesn't fit in the memory an app gets. It has no name, so it is gone when the last one closes it.
- **A PDF's coordinates are turned in one place,** `LetterStripper`.
- **The PDF's own date decides which edition is newer, on every device,** and only the PDF says it. One before there were PDFs, or later than tomorrow, counts as none.
- Text from a book reaches a page only through `lore`, which escapes it.

## Tests

On the JDK, with PDFs made in the tests: everything but the two processes and their files. `check` holds 80% of lines and branches of the rest. On a device: `./gradlew :pdf:connectedDebugAndroidTest`, which CI doesn't run.
