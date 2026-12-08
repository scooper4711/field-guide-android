# Field Guide for Android: design

## The app is a reader

Field Guide's importer renders every entry's page as HTML and stores it in `catalog.sqlite` with the facts the lists
need. The Android app reads that file. It has no rules data and no rendering of its own, so the pages, the search
and the filters match the Apple apps, and a rules update is a new catalog.

```mermaid
flowchart LR
    I[Field Guide's import] --> G[catalog.sqlite, Images, Fonts, Licenses, entry.css]
    G -->|copied at build time| A[the app's assets]
    A --> C[catalog module]
    A --> W[web view]
    C --> V[browser module]
    V --> S[Compose screens]
    S --> W
```

## Modules

- `catalog/` is plain Kotlin with no Android in it, a port of Field Guide's `FieldGuideKit` file for file: the
  catalog's queries (`Catalog`), the categories and filters (`EntryCategory`, `Facet`, `EntryQuery`), Search
  Everything (`GlobalSearch`) and the page's wrapper (`PageTemplate`). Its tests run on any machine in seconds.
  - Its test fixtures hold `SampleCatalog`, which writes a small catalog in the importer's schema, and
    `SampleFieldGuide`, which writes the folder a build copies from. The catalog's tests, the app's tests and CI
    use them (requirement A3.4).
- `browser/` is plain Kotlin too: `Browser` holds what the screens show (the system, the list and its query, the
  open page, the search across categories) as `StateFlow`s and does what the user asks of it; `EntryNavigator` keeps
  the entries left, for Back; `PageTabs` says which tabs a page has and what each shows (requirement A1.4); `Peeks`
  reads the page a link leads to, which shows over the open one as a `Peek`, and `PeekPlacement` says where its
  popover goes in the window (requirement A2.9); `CatalogReader` reads the catalog and says why when it can't;
  `SearchMemory` keeps the last text search's matches and a system's entries for Search Everything; and
  `LinkDestination` says where a tapped link goes. It reads the catalog on dispatchers it is given, so its tests run
  on a test clock against the sample catalog. A search of the entries' text waits 250 ms for the next letter, since
  a query SQLite has started can't be stopped.
  - What ships from `catalog/`, `browser/` and `skins/` is compiled against Java 8's library only (`-Xjdk-release=1.8`).
    They run on Android back to version 10, which lacks most of what the JDK gained later, and neither their
    tests, which run on the JDK, nor the app's Lint would notice such a method.
  - `Choices` keeps the system, the category and a creature's side chosen last in a `ChoiceStore`: the app's
    settings on a device (`DeviceChoiceStore`), a map in a test. The keys are Field Guide's own.
  - What is only on screen (the list's search and filters, Search Everything, the open entry and those left for it)
    is a `Snapshot`, which `Browser.snapshot` gives as text and a new browser takes back (A2.6). The app hands it to
    the system through the view model's `SavedStateHandle`, only when the system asks, and it holds no more than the
    last 50 entries, since the system limits what an app may keep there. Text this version can't read is dropped.
- `skins/` is plain Kotlin as well: the painted look's data and arithmetic, ported from tabletop-kit's
  `PaintedSkins`. `SkinData` reads the skins file an app writes from its own tables (the kit's
  `skin-data-format.md`, format 1) and refuses anything the format doesn't have: an unknown key or kind that it
  skipped would be drawn wrong. `SkinFace` picks the ink for a tint, `SkinSlice` says how a piece fits a view, and
  `SkinCatalog` gives Flat unless every piece of a skin is there. Its tests read the kit's own fixtures
  (`scripts/update-skin-fixtures.sh <kit version>`), so the port is checked against the values the Swift works out.
  What the drawing needs is worked out here too, so it is tested without a device: `SkinPatches` cuts a piece into
  the patches that cover, stretch or repeat it in a view and as far past it as the layer reaches, `SkinOutline`
  gives the corners of the shapes a face cuts to, `SkinShading` recolors a shading piece for a tint, and
  `PageColors` writes a face's ink as the page's stylesheet. `SkinSlot.drawn` lists the slots the app paints, which
  the screens and the check share.
- `app/` is the Android app: `CatalogViewModel` keeps the `Browser` across the activity's restarts, `ScreenModel`
  gives its state to the Compose screens (Material 3), and the web view shows the pages. The web view notes where it
  was touched last, which is where a tapped link is: no script on the page reports it, as the iPad's does. It also
  tells the browser how far the open page is scrolled, which the navigator keeps with the entry, and scrolls a page
  that Back returns to once it is laid out.
- The painted look is drawn in `app/`'s `ui/skin`: `AppSkins` reads `assets/skins/skins.json` once and gives the
  skin of the system shown in the user's Style (`StyleChoice`, Field Guide's key `style`), Flat when the art isn't
  all there. `Modifier.skinFace` draws a face's layers behind and its front layers over what follows it, worked out
  once per size (`drawWithCache`) from `SkinPatches` and `SkinPixels`; `SkinInked` gives what lies on a face its ink
  and Material colors. The screens follow Field Guide's `PaintedScreens.swift`: the background behind every pane,
  entries on banner rows, the page on the panel under `EntryHeading` (name and level), popovers on the popover face.
  A painted page's web view gets the face's colors (`PageColors`) and a context in the face's light or dark theme,
  so Parchment's paper stays light with the device in dark mode. Sheets and dialogs keep the app's own look
  (`SystemLook`). Not drawn yet, and refused by `checkSkins` if a drawn face asks for them: frames, words placed in
  an area, paint under the system's bars. Not ported: the outline the kit adds with Increase Contrast.

## The catalog's files

- The Gradle task `catalogAssets` copies `Generated/catalog.sqlite`, `Images`, `Fonts`, `Licenses` and
  `Sources/FieldGuideUI/Resources/entry.css` from the Field Guide checkout beside this one into the app's assets.
  `-PfieldGuide=<path>` names another folder; `-PfieldGuide=sample` builds with the sample catalog.
- It copies the painted skins too (`Generated/SkinArt`: the pictures and `skins.json`, which Field Guide's import
  writes from its own tables) into `assets/skins`. First `:skins:checkSkins` fails the build on a skins file the
  reader refuses, a slot the app draws without a face, a face the app draws with a frame (none of them has one, so
  frames aren't ported), a page's ink that doesn't read on its panel or popover, or a face that names a picture that
  isn't there. A folder
  without any art builds a Flat app; that is also what the sample build ships, the kit's format fixture as its
  skins file.
- The Society emblems are this repository's own copies (`res/drawable-nodpi/organized_play_<system>.png`) of Field
  Guide's largest renderings, so nothing breaks when Field Guide moves its own. `CategoryIcon` draws Organized Play's
  in the row's color; every other category has a Material Symbol as a vector drawable, the one nearest the iPad's
  SF Symbol (R3.7). Tabletop-kit's `scripts/emblems` holds the drawings and the script that renders them.
- The launcher icon is adaptive: the Apple icon's red and cream, with a Material Symbols book. The Apple icon's
  own glyph is an SF Symbol, which Apple's license keeps on Apple's platforms.
- The screens' words are string resources of the app. The names of systems, categories and filters are the
  catalog's, in `catalog/`, as in `FieldGuideKit`.
- Before the files are copied, `:catalog:checkCatalog` reads the catalog's systems, categories and filter keys and
  fails the build on one that `GameSystem`, `EntryCategory` or `Facet` lacks (A3.3). Without it the app would leave
  such entries and filters out without a word.
- The catalog is compressed in the APK. `CatalogInstaller` copies it to the app's no-backup files folder on first
  launch, once per version of the catalog (its size and date, written by the build as `catalog.version`).
- SQLite is the app's own (`androidx.sqlite:sqlite-bundled`), not the system's: the catalog's search needs FTS5,
  `bm25` and a `MATERIALIZED` common table expression, which Android's SQLite doesn't promise on every version.

## Pages

- A page is the catalog's HTML in `PageTemplate`'s document, shown in a `WebView`.
- The page's files load from `https://appassets.androidplatform.net/`, which `PageClient` answers from the app's
  assets (`shouldInterceptRequest`). Anything else gets a 404, and the app has no internet permission.
- Links are caught in `shouldOverrideUrlLoading` and handed to the browser: `entry:` and `trait:` links open in the
  app, web and mail links in the app the device uses for them, and a link of any other kind does nothing.
- The web view's own usage statistics are switched off in the manifest (`WebView.MetricsOptOut`), so the privacy
  policy's "nothing is sent to anyone" is something the app enforces.
- JavaScript is on for the pages' own scripts only: a page's picture removes itself when its file is missing.

## Layout

- At 900 dp or wider: the sidebar (230 dp), the list (up to 340 dp) and the page.
- At least 600 dp wide and high: the list and the page, with the sidebar in a drawer.
- Smaller: one screen at a time, with the system's Back between them.
- The sidebar widens with the device's text size, and the list narrows in a small window so the page keeps the
  larger part. A column too narrow for its title between the buttons puts the title under them
  (`ScreenLayout` has the numbers and their tests).
- Android's higher contrast setting (version 14 and later) outlines every painted face but the background in its
  ink, as the kit's Increase Contrast does (`SkinTable.outlined`).

## Versions

- `VERSION` holds the version being worked toward, and `CHANGELOG.md` what changed for users.
- The build's number is the number of commits, as in the Apple apps.

## CI

`.github/workflows/ci.yml` runs on `ubuntu-latest`: the catalog's and the browser's tests with their coverage
checks, then Android Lint and a debug build of the app with the sample catalog. Only GitHub's own actions are
used, pinned by commit.
