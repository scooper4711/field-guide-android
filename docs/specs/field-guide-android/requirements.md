# Field Guide for Android: requirements

Field Guide for Android does what [Field Guide](https://github.com/scooper4711/field-guide) does on the iPad and the
iPhone. Field Guide's own requirements (`docs/specs/field-guide/requirements.md` in its repository) are the
reference: a number such as R4.3 below is a requirement there. This document says which of them apply, what differs
on Android, and what Android adds.

## A1 What applies

- A1.1 R2 (systems), R3 (categories), R4 (browsing), R5 (entries), R7.2 (offline), R7.3 (About), R7.6 (the phone
  flow) and R10.1 to R10.3 (style) apply as written, with "iPad" read as an Android tablet and "iPhone" as an
  Android phone.
- A1.2 R1 (data) is met by Field Guide itself: the Android app has no importer. It ships the catalog, pictures,
  fonts, licenses, skin art and stylesheet that Field Guide's import wrote (A3).
- A1.3 Left out: iCloud, art read from the user's PDFs (R6), battle cards (R8, R10.4), custom creatures, and what
  belongs to the Mac (R7.1's disk image, R7.4, R7.5). So a creature has no picture, and an item shows the icon
  stored with it. Sourcebook lore (R9) is A5's.
- A1.4 A deity or a creature whose page has a description section shows it on a Lore tab, as Field Guide does
  without any sourcebook: Overview and Lore for a deity, Stats and Lore for a creature. A deity's lore leaves its
  overview; a creature's stats keep the description under them. The side chosen for one creature is the side every
  creature opens on, also after Back (A2.6); every other page opens on its first tab, and Back returns to the tab
  it was left on.
- A1.5 An entry without a picture shows its initials in a list: the first letter or digit of its name's first two
  words ("AG" for "Aapoph Granitescale"), skipping quotation marks and other signs. Field Guide shows the
  category's symbol there.
- A1.6 Quotation marks in a name don't count in its order: `'Zombie' Flesh Golem` stands where "Zombie Flesh Golem"
  would, in the lists, among a level's entries, and among text matches that rank alike.

## A2 What differs on Android

- A2.1 Back is the system's Back, by gesture or button, and the arrow above a page: it closes a popover, then goes
  back to each entry left (R5.3), by a link, in the list or in a search, on the tab it was left on, as far down the
  page as its reader was, and in its category's list, with that category in view in the sidebar. With no entry left,
  a phone goes from the page to the list, then to the sidebar, and then leaves the app; a tablet, whose list stays
  beside the page, leaves the app.
- A2.2 A phone shows one screen at a time, however it is held, unless it is at least 900 dp wide. A window that
  wide shows three columns. A narrower one that is at least 600 dp wide and 600 dp high, as a tablet held upright,
  shows the list and the page side by side; a button above the list opens the sidebar over them, which a choice of
  a category or of Search Everything closes, as do Back and a tap or swipe outside it.
- A2.3 The app follows the device's light or dark setting. A painted page follows its skin's.
- A2.4 The app has no internet permission. A link to a web page or a mail address opens in the app the device uses
  for it.
- A2.5 About has a link to the developer's Ko-fi page, with the note that the app is free and has no purchases.
- A2.6 What the user last chose (system, category, style, a creature's tab) is kept on the device. What is on screen
  (search text, filters, the open entry) survives the system closing the app in the background.
  Only the choices are in Android's own backup, when it is on, and move to a new device with it.
- A2.7 The filters (R4.3) open in a sheet from the foot of the screen on a tablet too, not in a popover. The sheet
  opens whole, so a field in it and the values it suggests stay above the keyboard. A tap on a chosen value's chip
  removes it.
- A2.8 Search Everything (R4.6) is a screen of its own on a phone, reached from the sidebar and from a button
  above the list. Opening a match or a category's All closes it, so Back from the entry shows the list. On a
  tablet it takes the list's column and stays while its matches are read. A match doesn't change the category
  chosen, as on the iPad: only a link's Open and Back move the list to another entry's category (R5.3).
- A2.9 A link to an entry or a trait (R5.3, R5.5) shows its page over the open one: on a tablet in a popover at
  the place tapped, under it or over it, whichever has the room, as tall as its page up to 460 by 560 dp, in which
  a longer page scrolls; on a phone, and in any window lower than 600 dp, in a sheet from the foot of the screen.
  A tap outside it or Back closes it, and it keeps its place when the device is turned or its look changes.
  An entry's has Open, which shows the entry in full as the link names it (its Details, a heading). A link inside
  it to an entry opens that entry in full, and one to a trait shows the trait in its place.
- A2.10 A trait's description shows only so, with Done where an entry has Open, not as a page of its own. So Back
  has no pages followed to go through (R5.3), only entries.
- A2.11 A page's tabs (Overview and Details, Stats and Lore) are Android's own tabs under the entry's name, on the
  painted panel too, not the iPad's segmented control in the toolbar (Stephen, 2026-12-08).

- A2.12 A hardware keyboard has the Mac's Go menu (R7.4) with Ctrl for Command: Search Everything (Ctrl+F), with
  its field ready for typing, Back (Ctrl+[), Pathfinder (Ctrl+1) and Starfinder (Ctrl+2). Android's list of
  shortcuts names them. On a phone with a page open, the search shows once the page is left.

## A3 The catalog

- A3.1 The app reads `catalog.sqlite` as Field Guide's importer writes it and changes nothing in it.
- A3.2 A build takes the catalog and its files from a Field Guide checkout, or from a bundle of the same files. None
  of them are in this repository.
- A3.3 A build fails when the catalog has a category or a filter the app doesn't know, so the two apps can't drift
  apart unnoticed.
- A3.4 The tests and CI use a small sample catalog in the importer's schema, written by this repository's own code.
- A3.5 A build takes Field Guide's list of sourcebooks too: which book holds whose lore. A release stops when the list
  isn't the pinned one, or when it and the catalog don't fit together (`scripts/fetch-book-list.sh`).

## A4 Quality

- A4.1 Every pull request is built, tested and linted on GitHub's Linux runners, with no Mac and no emulator.
- A4.2 Changed code has tests for at least 80% of its lines and of its branches. The Compose screens are checked
  by screen tests and by hand on the emulator, at tablet and phone size, in light and dark.
- A4.3 The app works with TalkBack and with the system's largest text, and its text meets a contrast of 4.5 to 1.

## A5 The user's books

- A5.1 **Sourcebooks** stands under Search Everything. It asks for a folder or for single PDFs through Android's file
  picker, and reads only what was chosen, also in the folders below. Choosing a folder stands out until it is done.
- A5.2 New books are read only when the user asks: reading takes minutes and battery, and the screen says so before.
- A5.3 Reading goes on while another app is in front or the screen is off, with a notification that says how far it is
  and has a Cancel button. Without permission for the notification the books are read all the same.
- A5.4 Every book on Field Guide's list is shown with how it stands, and can be searched. A book that can't be read says
  what to do. A run that found nothing says so.
- A5.5 The lore shows on the pages of deities and creatures, and in the Details of ancestries and classes. Details
  without their book name the book to add.
- A5.6 Stopping a folder keeps the lore. Removing the lore asks first, and says that the books have to be read again.
- A5.7 A PDF is only read, and only in a process of its own without any permission. The PDFs and the lore stay on the
  device, outside Android's backup.
- A5.8 The build asks Android for no permission that isn't on the list in `app/build.gradle.kts`.
