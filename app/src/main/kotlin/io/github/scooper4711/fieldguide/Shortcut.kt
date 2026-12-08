package io.github.scooper4711.fieldguide

import android.content.Context
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import androidx.annotation.StringRes
import io.github.scooper4711.fieldguide.browser.Browser
import io.github.scooper4711.fieldguide.catalog.GameSystem

/** What a hardware keyboard does with Ctrl: the Mac app's Go menu, with Ctrl for Command. */
enum class Shortcut(private val keyCode: Int, @StringRes private val title: Int) {
    SEARCH_EVERYTHING(KeyEvent.KEYCODE_F, R.string.shortcut_search_everything),
    BACK(KeyEvent.KEYCODE_LEFT_BRACKET, R.string.shortcut_back),
    PATHFINDER(KeyEvent.KEYCODE_1, R.string.shortcut_pathfinder),
    STARFINDER(KeyEvent.KEYCODE_2, R.string.shortcut_starfinder);

    fun perform(browser: Browser) = when (this) {
        SEARCH_EVERYTHING -> browser.searchFromKeyboard()
        // As the Mac's Back: to an entry left, never closing the page there is nothing behind.
        BACK -> if (browser.canGoBack.value) browser.back() else Unit
        PATHFINDER -> browser.chooseSystem(GameSystem.PATHFINDER)
        STARFINDER -> browser.chooseSystem(GameSystem.STARFINDER)
    }

    companion object {
        /** The shortcut `event` types; null when it types none. */
        fun of(event: KeyEvent): Shortcut? =
            entries.firstOrNull { it.keyCode == event.keyCode && event.hasModifiers(KeyEvent.META_CTRL_ON) }

        /** The shortcuts as the system's own list of them shows them. */
        fun group(context: Context): KeyboardShortcutGroup = KeyboardShortcutGroup(
            context.getString(R.string.app_name),
            entries.map { KeyboardShortcutInfo(context.getString(it.title), it.keyCode, KeyEvent.META_CTRL_ON) },
        )
    }
}
