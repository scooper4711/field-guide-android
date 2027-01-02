package io.github.scooper4711.fieldguide

import android.content.Context
import androidx.core.content.edit
import io.github.scooper4711.fieldguide.browser.ChoiceStore

/**
 * The user's choices in the app's own settings on the device: the one thing in Android's backup (the manifest's rules).
 * So nothing goes in here that the privacy policy doesn't name there.
 */
class DeviceChoiceStore(context: Context) : ChoiceStore {
    private val settings = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    override fun read(key: String): String? = settings.getString(key, null)

    override fun write(key: String, value: String) = settings.edit { putString(key, value) }

    internal companion object {
        /** The backup's rules name this file too, as `choices.xml`. */
        const val NAME = "choices"
    }
}
