package io.github.scooper4711.fieldguide

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.scooper4711.fieldguide.ui.FieldGuideScreen
import io.github.scooper4711.fieldguide.ui.FieldGuideTheme

class MainActivity : ComponentActivity() {
    private val holder: CatalogViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FieldGuideTheme { FieldGuideScreen(holder) } }
    }

    // Before the views, not in `onKeyShortcut` after them: a page that has the focus takes Ctrl's keys for itself.
    // Lint calls this restricted because androidx's base class marks its own override so; it is Activity's method.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val shortcut = Shortcut.of(event) ?: return super.dispatchKeyEvent(event)
        // A key held down does its work once.
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) shortcut.perform(holder.browser)
        return true
    }

    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data.add(Shortcut.group(this))
    }
}
