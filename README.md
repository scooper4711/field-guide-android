# Field Guide for Android

[![CI](https://github.com/scooper4711/field-guide-android/actions/workflows/ci.yml/badge.svg)](https://github.com/scooper4711/field-guide-android/actions/workflows/ci.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=scooper4711_field-guide-android&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=scooper4711_field-guide-android)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=scooper4711_field-guide-android&metric=coverage)](https://sonarcloud.io/summary/new_code?id=scooper4711_field-guide-android)
[![GitHub Release](https://img.shields.io/github/v/release/scooper4711/field-guide-android)](https://github.com/scooper4711/field-guide-android/releases)
[![GitHub Downloads](https://img.shields.io/github/downloads/scooper4711/field-guide-android/total)](https://github.com/scooper4711/field-guide-android/releases)
[![Platforms](https://img.shields.io/badge/platforms-Android%2010%2B%20%28phones%20%7C%20tablets%29-informational)](./app/build.gradle.kts)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

A proof of concept: [Field Guide](https://github.com/scooper4711/field-guide), the offline Pathfinder and Starfinder
compendium for the iPad, iPhone and Mac, on Android phones and tablets.

It reads the same catalog the Apple apps do. Field Guide's importer writes `catalog.sqlite` with every entry's page
as HTML, and this app ships that file with the pages' pictures, fonts and stylesheet. So the content, the search and
the pages match the Apple apps, and an update to the rules is a new import, not new code.

## What it does

- Pathfinder or Starfinder, then a category: the GM Screen, Organized Play, Actions, Bestiary, Equipment, Feats,
  Hazards, Spells, Conditions, Ancestries, Classes, Deities and the rest.
- Search names as you type, or the entries' whole text; sort by name or level.
- Filter by level, rarity, traits, source and each category's own filters, with All or Any for traits.
- A link shows its page over the open one, with Open to go there; traits show their description, and Back returns.
- Search Everything looks across all categories of the system.
- Light and dark, a three-column layout on a tablet in landscape, and one screen at a time on a phone.
- The painted look, as on the iPad, or Flat.
- Sourcebooks reads your own Paizo PDFs on the device, and shows their lore for deities, creatures, ancestries and
  classes on the pages. The PDFs stay as they are, and nothing of them leaves the device.

## What it leaves out

Everything that depends on Apple's services or on the other Tableside apps: iCloud sync, creature and item art read
from your own Paizo PDFs, battle cards and custom creatures from Turnkeeper.

## Installing

Field Guide for Android isn't on Google Play yet. Each release is an APK file on this repository's
[Releases](https://github.com/scooper4711/field-guide-android/releases) page. It needs Android 10 or later, on a phone
or a tablet.

1. On the phone or tablet, open the newest release and tap the file named `field-guide-<version>-<build>.apk`.
2. When the download is done, open it. Android asks once whether your browser (or Files app) may install apps:
   allow it in the screen it opens, then go back and tap Install.
3. Open Field Guide. The first launch takes a few seconds while it unpacks its catalog; after that it works
   without a connection, and it never asks for one.

To update, install the newer release's APK the same way: it replaces the old one and keeps your place. Every
release is signed with the same key, so Android won't replace an installed Field Guide with an APK that isn't.

To check a download, above all a first install, compare its SHA-256 with the `.sha256` file beside it on the
release page (`sha256sum field-guide-*.apk`, or `shasum -a 256` on a Mac).

## Building

The catalog isn't in this repository. Build it once in a Field Guide checkout beside this one (`make import` there);
`-PfieldGuide=<path>` points Gradle at a checkout somewhere else, and `-PfieldGuide=sample` builds the app with a
small sample catalog that needs no import.

```sh
git submodule update --init   # tabletop-kit-android, in kit/
brew install openjdk@21
brew install --cask android-commandlinetools
sdkmanager "platform-tools" "platforms;android-37.2" "emulator" "system-images;android-37.0;google_apis;arm64-v8a"

make test   # the catalog's unit tests, on this Mac
make check  # what CI runs: tests, coverage, code limits, Lint and a build with the sample catalog
make limits # the code limits alone: the Swift apps' SwiftLint limits, through detekt
make hooks  # run make limits before each commit that has Kotlin in it
make avd    # create the tablet emulator, once
make try    # build, start the emulator in a window, install and start the app
make stop   # shut the emulator down
```

## Releasing

Each pull request a user would notice adds its line under `## [Unreleased]` in `CHANGELOG.md`. To release:

1. On an up-to-date `main`, `scripts/write-release-notes.sh` writes `tmp/release-notes.md`: the Unreleased section
   and the rules data of the pinned catalog bundle.
2. The release script turns Unreleased into the new version's section, sets `VERSION`, pushes a signed `v<VERSION>`
   tag on that commit, and makes a draft release whose description is that file.
3. The Release workflow (Actions, Release, Run workflow, from `main`) builds the APK and attaches it to the draft.
4. Publish the draft.

The workflow builds on GitHub, never on a Mac, with the scripts in `kit/scripts/release/`:

- It fetches the catalog bundle that `catalog-bundle.pin` names (the bundle's release tag and its SHA-256) from the
  private repository `field-guide-bundle`, where Field Guide uploads one per import, and checks it before unpacking.
  **The pin only goes forward:** lore keeps the number of the catalog it was read with, so after a bad bundle pin a
  newer one, never the one before it.
- It fetches Field Guide's public list of sourcebooks that `book-list.pin` names (the commit, the file's SHA-256, and
  how many of the entries it names the pinned catalog lacks), and stops when any of them differs. **A new catalog bundle
  is pinned together with the list's number:** when it changes, look at the entries before you write the new one.
- It builds the signed APK with R8 and refuses one without the painted skins' art.
- It checks the APK's signer against `release-key.sha256`, the release certificate's SHA-256.
- It puts the APK and its SHA-256 on the draft release `v<VERSION>`, and refuses when that tag isn't on the commit it
  built, the release is published, or the description names other rules data than the bundle it built with.

Its secrets are in the `release` environment, which only `main` can use: `FIELD_GUIDE_BUNDLE_TOKEN` (read-only, the
bundle's repository), `RELEASE_KEYSTORE` (the keystore in base64) and `RELEASE_KEYSTORE_PASSWORD`.

The key is made once with `kit/scripts/release/make-release-key.sh` and kept outside GitHub, which can't give a secret
back, with a backup. Losing it means no installed copy can ever be updated.

## Layout

- `catalog/` is plain Kotlin with no Android in it: the catalog's queries, the filters and the search, ported from
  Field Guide's `FieldGuideKit`. Its tests run on the Mac in seconds.
- `lore/` is plain Kotlin too: the rules that find lore in the lines of a book, ported from Field Guide (see
  [its README](lore/README.md)).
- `books/` is plain Kotlin too: which book a PDF is, and keeping the lore it gave ([its README](books/README.md)).
- `pdf/` opens the user's PDFs in a process of its own ([its README](pdf/README.md)).
- `browser/` is plain Kotlin too: what the screens show and what the user does to it, with tests on a test clock.
- `app/` is the Android app: Jetpack Compose screens and the web view that shows the pages.

## Licenses

Field Guide uses trademarks and/or copyrights owned by Paizo Inc., used under Paizo's Community Use Policy
([paizo.com/licenses/communityuse](https://paizo.com/licenses/communityuse)). We are expressly prohibited from
charging you to use or access this content. Field Guide is not published, endorsed, or specifically approved by
Paizo. For more information about Paizo Inc. and Paizo products, visit [paizo.com](https://paizo.com).

Pathfinder and Starfinder are registered trademarks and copyrights of Paizo Inc.

The content comes from the Foundry VTT pf2e system repository, under the ORC License and the Open Game License. The
app's About screen lists the credits and the license texts.

The code is under the MIT License: see [LICENSE](LICENSE).
