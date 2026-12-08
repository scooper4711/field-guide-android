package io.github.scooper4711.fieldguide

import android.content.Context
import androidx.core.content.edit
import io.github.scooper4711.fieldguide.browser.ChoiceStore

/** The user's choices in the app's own settings on the device. They are left out of backups (the manifest's rules). */
class DeviceChoiceStore(context: Context) : ChoiceStore {
    private val settings = context.getSharedPreferences("choices", Context.MODE_PRIVATE)

    override fun read(key: String): String? = settings.getString(key, null)

    override fun write(key: String, value: String) = settings.edit { putString(key, value) }
}
