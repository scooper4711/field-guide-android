# Architecture

How Field Guide for Android is put together, read from the code at commit d44cfd3. Details and reasons are in the [design](docs/specs/field-guide-android/design.md).

## In short

Field Guide shows the open rules of Pathfinder and Starfinder, offline. This app is a reader: the [Apple app](https://github.com/scooper4711/field-guide)'s import has already turned the rules into finished pages in one database, and that database is packed into this app when it is built. So the app has no rules of its own to get wrong. Finding, filtering and going back and forth are plain Kotlin without Android, and what draws the screens is thin. It has no permission to use the internet.

## Components

What goes into the app when it is built. **An arrow means "goes into".**

```mermaid
flowchart TB
    import["Field Guide's import"]
    bundle["Catalog, pictures, fonts, licenses"]
    looks["Painted looks"]
    list["Field Guide's list of sourcebooks"]
    number["The catalog's number"]
    check["The build's checks"]
    app["Field Guide for Android"]

    import --> bundle
    import --> looks
    bundle --> check
    list --> check
    number --> check
    looks --> check
    check --> app
```

The checks are `checkCatalog`, `checkSkins`, `checkBookList` and `catalogNumber`. They stop a build whose data has a category, a filter or a look that this app doesn't know, or a list of books it can't use, which it would otherwise leave out without a word. Without Field Guide's data, the app is built with a small made-up catalog.

**The catalog's number** goes a longer way: from the pinned bundle's tag into the app as `catalog.number`, and from there into the name of every reading, so that lore says which catalog it was read with. A release without a number isn't built.

**The permissions** are a list in `app/build.gradle.kts`, each with its reason. A build that asks Android for another one stops, also when a library brought it.

What the app talks to while it runs. **An arrow means "asks".**

```mermaid
flowchart LR
    app["Field Guide for Android"]
    others["Browser, mail app"]
    picker["Android's file picker"]
    pdfs["The user's PDFs"]
    assets["Files packed in the app"]
    copy["The catalog, unpacked"]

    app -->|"a link to outside"| others
    app -->|"which folder or PDFs"| picker
    app -->|"only those chosen"| pdfs
    app --> assets
    app --> copy
```

It gives the other Tableside Toolkit apps nothing, and takes only Field Guide's data, at build time. How the data gets here is described in the kit's [COOPERATION.md](https://github.com/scooper4711/tabletop-kit/blob/main/COOPERATION.md#the-android-apps).

## Dependency graph

Each Gradle module and the modules it names. **An arrow means "depends on".** Test dependencies are left out. The modules whose names start with `kit` come from [tabletop-kit-android](https://github.com/scooper4711/tabletop-kit-android).

```mermaid
flowchart TB
    app --> browser
    app --> pdf
    app --> skins
    app --> about["kit-about-compose"]
    app --> compose["kit-skin-compose"]
    browser --> catalog
    browser --> books
    pdf --> lore
    pdf --> books
    books --> lore
    books --> files["kit-files"]
    sync --> books
    sync --> drive["kit-drive"]
    drive --> http["kit-http"]
    skins --> kitSkins["kit-skins"]
    compose --> kitSkins
```

`browser` doesn't know `pdf`: `app` hands it over, so that everything but the opening of a PDF is tested without a device.

`sync` stands apart from the app: it is tested against a made-up Drive only, and the app has no permission to use the internet.

To make the graph again, run this in the repository's root, and again in `kit/`:

```sh
grep -E '^ *(api|implementation)\(project' */build.gradle.kts
```

## Subsystems

The names are the Apple app's. **An arrow means "uses".**

```mermaid
flowchart TB
    window["App and window"]
    lists["Lists and filters"]
    pages["Pages"]
    models["Models"]
    looks["Looks"]
    catalog["Catalog"]

    window --> lists
    window --> pages
    lists --> models
    pages --> models
    lists --> looks
    pages --> looks
    models --> catalog
    models --> books["Books"]
```

App and window also uses Models, Looks, Books and the PDF reader itself: it creates all four.

| Subsystem | Responsible for | Not for | Module |
| --- | --- | --- | --- |
| Catalog | Reading, searching and filtering `catalog.sqlite` | What is on the screen | `catalog` |
| Models | What the screens show, and what a tap does | Drawing | `browser` |
| App and window | Starting, unpacking the catalog, how many columns fit, About, and keeping the app awake and alive while books are read | Which entry is open, which book is read | `app`: the root package, `FieldGuideScreen`, `Panes` |
| Sourcebooks screen | Asking for the folder or the PDFs, and drawing how far the reading is and how each book stands | Reading a book | `app`: `SourcebooksScreen`, `BookSource`, `SourcebookRowItem` |
| Lists and filters | Drawing the sidebar, the list, the filters, Search Everything | Which entries match | `app`: `Sidebar`, `EntryListPane`, `FilterSheet`, `GlobalSearchPane` |
| Pages | Drawing a page, and catching its links | Where a link leads | `app`: `PagePane`, `PageWebView`, `PeekView` |
| Looks | Field Guide's additions to the painted looks | Drawing a painted face: the kit does | `skins`; `app`: `ui/skin` |
| Lore rules | Making a page's lines from its letters, finding creatures' and deities' lore and ancestries' and classes' Details in the lines of a book, and writing it as a page's HTML | Opening a PDF, keeping what was found | `lore` |
| PDF reader | Opening the user's PDFs in a process of its own, handing their letters to the lore rules, and saying how it went | Finding lore, keeping what was found | `pdf` |
| Books | Knowing which book a PDF is, asking it for its lore, reading many of them one after another, and keeping what each book gave, a file for each reading, and what this device knows of its PDFs | Opening a PDF, the rules that find lore | `books` |
| Sync | Which readings of the user's other devices come to this one through their Google Drive, and which go there; when it waits for the user | Speaking to Google: the kit does. What a reading holds | `sync` |

| Subsystem | Owns | Called by | Runs |
| --- | --- | --- | --- |
| Catalog | Its connection to the database, which it only reads | Models | Off the main thread, one read at a time for each connection |
| Models | The open entry, the entries left for Back, the searches, the choices | The screens | State on the main thread, except that of `Sourcebooks`; reading and filtering off it |
| App and window | The unpacked catalog, the notification, the wake lock | Android | Main thread; unpacking off it, and the books on a thread made for each reading |
| Sourcebooks screen | Nothing | Lists and filters: the sidebar opens it | Main thread |
| Lists and filters | Nothing | App and window | Main thread |
| Pages | The web view | App and window | Main thread; a page's files are answered on the web view's own |
| Looks | Nothing | The screens | Main thread |
| Lore rules | Nothing | Models, Books, PDF reader | Wherever it is called |
| Books | The readings, `device.json` and `index.json` | Models, for the lore a page shows and for reading the user's books | A thread of the caller's, never the main one, and a timer's while a book's rules run |
| Sync | `sync.json` | Nobody yet | A thread of the caller's, never the main one, one thing at a time |
| PDF reader | Nothing: its scratch file in the cache has no name, and is gone when the book is done | Books, through `BookPages` | A thread of the caller's, and one in a process of its own |

### Models

`Browser` is the object the screens talk to, except the Sourcebooks screen, which talks to `Sourcebooks`: books are read for the whole app, also while no screen is there. **An arrow means "calls".**

```mermaid
flowchart TB
    browser["Browser"]
    list["CategoryList"]
    everything["EverythingSearch"]
    links["LinkTaps"]
    peeks["Peeks"]
    navigator["EntryNavigator"]
    reader["CatalogReader"]

    browser --> list
    browser --> everything
    browser --> links
    browser --> navigator
    links --> peeks
    list --> reader
    everything --> reader
    peeks --> reader
    screen["Sourcebooks screen"] --> sourcebooks["Sourcebooks"]
    sourcebooks -.->|"there is new lore"| browser
```

| Part | What it does |
| --- | --- |
| `CategoryList` | One category's entries, and which of them the search and the filters leave |
| `EverythingSearch` | The search across all categories |
| `LinkTaps`, `Peeks` | Where a tapped link leads, and the page that shows over the open one |
| `EntryNavigator` | The entries left, for Back |
| `CatalogReader` | Opens the catalog, and says why when it can't be read |
| `Sourcebooks` | The user's books: what is being read, and how each one stands |

- **The newest request wins.** A list, a search or a link that is still being read is stopped when the next one comes. Changes of the open page wait for each other instead, in the order they were asked for.
- **`Sourcebooks` never runs on the main thread,** except for canceling and its state. One worker at a time reads the books, on a thread of its own, since stopping a run interrupts that thread.
- **The catalog is opened twice,** so a slow search of the texts never holds up a page.

## How data moves

### The first start

What happens once for each new catalog. **An arrow is a call, a dotted arrow its answer.**

```mermaid
sequenceDiagram
    participant V as CatalogViewModel
    participant B as Browser
    participant I as CatalogInstaller
    participant C as Catalog

    V->>B: start
    B->>I: install
    I->>I: copy the catalog out of the app
    I-->>B: its path
    B->>C: open
    B->>C: categories and entries
    B-->>V: the list to show
```

The copy gets its real name only when it is whole, so one that was cut short is never used. The catalog of an earlier version is deleted first.

### A tapped link

What happens when the reader taps a link on a page.

```mermaid
sequenceDiagram
    participant W as Web view
    participant B as Browser
    participant C as Catalog
    participant P as Peek

    W->>B: link, and where it was touched
    B->>C: the page it leads to
    C-->>B: finished HTML
    B-->>P: show it over the page
    P->>B: Open
    B-->>W: the entry in full
```

A link to a website or a mail address goes to the app the device uses for it.

### Reading the user's books

What happens after the user chose a folder.

```mermaid
sequenceDiagram
    participant U as Sourcebooks screen
    participant S as Sourcebooks
    participant R as ReadingService
    participant B as BookRun
    participant P as PDF reader

    U->>S: this folder
    S->>R: stay alive, show the notification
    S->>B: the folder's PDFs
    loop each new book
        B->>P: its pages
        P-->>B: lines
        B->>B: find the lore, keep it
    end
    S-->>U: what it came to
```

The service reads nothing itself. So when Android refuses it, or ends it after its six hours, no book is lost: what was read is kept, and Check Again goes on with the rest.

## Rules that hold it together

- **Logic never goes in a composable or in the view model.** It goes in `browser`, where it is tested without a device.
- **`pdf` answers for the books' files and keeps nothing.** Of `books` it uses only what `BookPages` asks of it, never what keeps the lore or decides what to read.
- **Only `pdf` knows the PDF library,** and a PDF is only ever opened in its isolated process: see [its README](pdf/README.md).
- **Nothing of a book's words goes to Android's log,** not even in a failure's message: a user may send that log along with a report.
- **`catalog`, `browser`, `skins`, `lore` and `books` never import Android's framework,** and use only what Java 8's library has, since the oldest Android we support lacks the rest.
- **A reading's file says nothing about the device or the user.** What does is in `device.json`, which never leaves the device: see [the module's README](books/README.md).
- **Only `Catalog` knows the database's tables.**
- **The lore rules' limits are Field Guide's.** They are never tuned to what another PDF library measures.
- **Nothing writes to the catalog.** A change to an entry is made in Field Guide's import.
- **Only `sync` compiles against the kit's Drive.** Models turns the sync off through a function it is given, before it removes lore.
- **Nothing that happens in Drive removes lore from the device.**
- **A book's words reach a page only through the lore rules' HTML,** which escapes every one of them: a reading can come from another device, so its words are a stranger's. `ShelvedLoreTest` follows a hostile one from its file to the page.
- **A page never loads from the network.** Everything it asks for comes from the app's own files, and anything else is refused.
- **No Paizo text and no Field Guide data in this repository.** The sample catalog's words are made up.

## What is stored where

Nobody but this app reads what it stores. Only the preferences are in Android's backup and move to a new device; `BackupRulesTest` holds the rules to that.

| What | Where | Owner |
| --- | --- | --- |
| The catalog as packed | The app's assets, `catalog.sqlite` | Field Guide's import |
| Pictures, fonts, licenses, painted looks | The app's assets | Field Guide's import |
| The pages' stylesheet, `entry.css` | The app's assets | Field Guide's user interface |
| The catalog as unpacked | `catalog/` in the no-backup folder, named for its version | App and window |
| What the user's books gave | `lore/` in the no-backup folder | Books |
| This device's note of the sync, once the app has one | `sync.json` beside it | Sync |
| System, category, Stats or Lore, Painted or Flat | The app's preferences, `choices` | Models; Looks for the last |
| What was on the screen, for when Android ends the app | Android's saved state, as text | Models |

**What this app expects of Field Guide's files:** the tables of `catalog.sqlite`, the keys of its categories and filters, the links inside pages (`entry:` and `trait:`), and the format of the looks' `skins.json`. Field Guide's own document names this app as a reader of them.

## How it differs from the Apple app

- **No import.** The Apple app's is the only one. Two would sooner or later disagree about a rule.
- **No syncing of lore,** and new books are read only when the user asks: reading takes minutes and battery.
- **No battle cards.** Their stat blocks and art aren't in what this app gets.
- **No custom creatures and no art from the user's PDFs.** They need the library that the Apple apps share.
- **Models is a module.** In the Apple app it is a group within the user interface. Here it is apart, so it can be tested without a device.
- **It brings its own SQLite,** since Android's lacks the text search on some devices.
- **The catalog is unpacked at the first start,** because SQLite can't open a file inside an Android app.
- **The painted looks come as data.** The Apple app has them in code, and exports them for this one.
