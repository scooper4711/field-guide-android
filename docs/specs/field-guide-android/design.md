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
    C --> V[view model]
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
- `app/` is the Android app: the view model, the Compose screens (Material 3) and the web view.

## The catalog's files

- The Gradle task `catalogAssets` copies `Generated/catalog.sqlite`, `Images`, `Fonts`, `Licenses` and
  `Sources/FieldGuideUI/Resources/entry.css` from the Field Guide checkout beside this one into the app's assets.
  `-PfieldGuide=<path>` names another folder; `-PfieldGuide=sample` builds with the sample catalog.
- The catalog is compressed in the APK. `CatalogInstaller` copies it to the app's no-backup files folder on first
  launch, once per version of the catalog (its size and date, written by the build as `catalog.version`).
- SQLite is the app's own (`androidx.sqlite:sqlite-bundled`), not the system's: the catalog's search needs FTS5,
  `bm25` and a `MATERIALIZED` common table expression, which Android's SQLite doesn't promise on every version.

## Pages

- A page is the catalog's HTML in `PageTemplate`'s document, shown in a `WebView`.
- The page's files load from `https://appassets.androidplatform.net/`, which `PageClient` answers from the app's
  assets (`shouldInterceptRequest`). Anything else gets a 404, and the app has no internet permission.
- `entry:` and `trait:` links are caught in `shouldOverrideUrlLoading` and handed to the view model. A link of
  another kind opens outside the app.
- JavaScript is on for the pages' own scripts only: a page's picture removes itself when its file is missing.

## Layout

- At 900 dp or wider: the sidebar (230 dp), the list (340 dp) and the page.
- Narrower: one screen at a time, with the system's Back between them.

## Versions

- `VERSION` holds the version being worked toward, and `CHANGELOG.md` what changed for users.
- The build's number is the number of commits, as in the Apple apps.

## CI

`.github/workflows/ci.yml` runs on `ubuntu-latest`: the catalog's tests with their coverage check, then Android
Lint and a debug build of the app with the sample catalog. Only GitHub's own actions are used, pinned by commit.
