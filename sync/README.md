# sync

Keeps the lore of the user's own devices in step, so that a book has to be read only once. It goes through a hidden folder in the user's own Google Drive, which Google shows to no one and doesn't let anyone share. Plain Kotlin, tested on the JDK against the kit's made-up Drive. **The app doesn't use it yet** ([#77](https://github.com/scooper4711/field-guide-android/issues/77)): it has no permission to use the internet.

## What is sent, and what isn't

- **Only readings,** as the files `books` keeps, byte for byte: what a book gave. No PDF, and nothing about the user or the device.
- **Only what this device read itself.** Lore that came from Drive is never sent on, so one person's can't get into another person's Drive through a shared tablet.
- **While sync is off, nothing is asked of Google,** and no folder is made, except when the user asks to have the files removed from Drive.

## A sync

1. Is it still the folder this device knew? If it is another account's or was emptied, the sync waits for the user.
2. List the folder, and choose for each book by the files' names alone.
3. Fetch the best reading of each book when it is better than ours. When it is damaged or too big, take the next best.
4. Send each reading made here, unless Drive has it or a better one.

- **A file in Drive is never changed,** and only "remove from Google Drive" removes one. So two devices can't overwrite each other.
- **Nothing that happens in Drive removes lore here.**
- **Fetching and sending can stop between two files.** What came is kept, and the next sync goes on.

## When something goes wrong

- **The Google account changes in the middle of a sync:** nothing goes to the other account (the kit sees to that), and the sync waits for the user at once, as it would at the start. A removal ends then, and says that files were left behind.
- **Drive is full:** lore still comes in, and what couldn't be sent is sent later.
- **The folder holds more files than the kit lists:** lore comes in, and nothing is sent, since it may be there already.
- **A damaged file** is remembered by its ID and not fetched again, until the app is updated. It doesn't count as there.
- **A file for a later version of the app** is left alone, and nothing is put beside it.

## The note, `sync.json`

It holds whether sync is on or files are still to be removed, Google's number for the account, the folder's mark, the refused files' IDs, and the time of the last sync. **It never leaves the device:** it lies where Android's backup doesn't take it, and its text form in a log says none of it.

- **A note that can't be read, or is a later version's,** stays where it is, and nothing is sent or fetched. Moved away, it would look like "off" at the next start, and nobody would be told. It goes when the user turns sync on again or removes the files from Drive.
- **Removing the files from Drive** is noted before Drive is asked, and goes on after a restart until it's done. Without a readable note it is a new removal, from the account the user chooses then: there is no known folder to hold it to. The user may have asked for a removal before the note broke, so the screen has to offer it again.
- **A removal can leave files behind:** they are another account's, or another device has started again since. That is always said, also when it only shows as the user turns sync on.
- **Turning sync off** stops a sync that runs and returns when it has ended. Removing all lore turns sync off first (`Sourcebooks.removeLore`), or the next sync would bring it back.
