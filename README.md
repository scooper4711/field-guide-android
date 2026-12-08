# Field Guide for Android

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

## What it leaves out

Everything that depends on Apple's services or on the other Tableside apps: iCloud sync, creature and item art read
from your own Paizo PDFs, battle cards, lore from your sourcebooks and custom creatures from Turnkeeper.

## Building

The catalog isn't in this repository. Build it once in a Field Guide checkout beside this one (`make import` there);
`-PfieldGuide=<path>` points Gradle at a checkout somewhere else, and `-PfieldGuide=sample` builds the app with a
small sample catalog that needs no import.

```sh
brew install openjdk@21
brew install --cask android-commandlinetools
sdkmanager "platform-tools" "platforms;android-37.2" "emulator" "system-images;android-37.0;google_apis;arm64-v8a"

make test   # the catalog's unit tests, on this Mac
make check  # what CI runs: tests, coverage, Lint and a build with the sample catalog
make avd    # create the tablet emulator, once
make try    # build, start the emulator in a window, install and start the app
make stop   # shut the emulator down
```

## Layout

- `catalog/` is plain Kotlin with no Android in it: the catalog's queries, the filters and the search, ported from
  Field Guide's `FieldGuideKit`. Its tests run on the Mac in seconds.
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
