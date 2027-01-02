# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Sourcebooks, under Search Everything: choose the folder with your own Paizo PDFs, or add PDFs one by one, and their
  lore for deities, creatures, ancestries and classes shows on the pages. The books are read on your device
- Your settings, such as the game system you last chose, are in Android's own backup when it is on, and come along to a
  new device. The lore from your books stays out of it
- About Field Guide shows the app's version and build, and its text can be selected and copied

### Changed
- A creature's abilities have their name first, as in the Actions list: "Rejuvenation (Lich)", not "(Lich)
  Rejuvenation"; a mythic ability has "mythic" among its traits instead of "(Mythic)" before its name
- The filters' menus and the Style menu have a small arrow, so it shows that a tap opens a list

### Fixed
- Names with an accented letter are sorted among the names with the plain letter: "Ōmukade" is under O, not after Z
- With large text, the titles in the filters stay whole: the controls beside them move below when there's no room

## [0.1.0] - 2026-12-09

### Added
- Field Guide's compendium for Pathfinder and Starfinder on Android phones and tablets, read offline
- Search by name or through the entries' text, sort by name or level, and filters for level, rarity, traits, source
  and each category's own
- Links between entries, trait descriptions, and Search Everything across a system's categories
- Light and dark, three columns on a tablet in landscape, and one screen at a time on a phone
- On a phone, Search Everything is also above each list, and a list is where you left it when you come back
  from an entry
- Filters fit their values: a few show as pills with counts, more in a menu, and many in a field that suggests
  values as you type; the level range can no longer be reversed
- Each category has a symbol in the sidebar; Organized Play's is the Society emblem of the system shown
- The painted look, as on the iPad: Pathfinder on parchment and paper banners, Starfinder on a starship's plates,
  with each entry under its name and level; Style in the sidebar switches between Painted and Flat
- The system and the category you chose last are remembered; a first launch shows Pathfinder's Spells
- An entry without a picture shows two initials, and a name in quotation marks is sorted by its first letter
- A link shows its page in a popover beside it, or in a sheet on a phone, with Open to go there
- Open shows the entry in its own category's list, and Back returns to each entry you left, at the place you
  were reading, as a browser does
- A deity or a creature with a description shows it on a Lore tab; a creature's Stats or Lore choice is remembered
- About shows Paizo's notices and has links to the Community Use Policy, paizo.com, the author and the privacy
  policy
- A tablet held upright shows the list and the page side by side, with the categories a tap away
- When Android closes the app in the background, your search, filters and open entry are there when you return
- Large text, screen readers and Android's higher contrast setting are catered for, and a small tablet held
  upright gives the page most of its width
- Keyboard shortcuts: Ctrl+F searches everything, Ctrl+[ goes back, Ctrl+1 and Ctrl+2 switch between Pathfinder
  and Starfinder

[0.1.0]: https://github.com/scooper4711/field-guide-android/releases/tag/v0.1.0
