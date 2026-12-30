package io.github.scooper4711.fieldguide.pdf

import android.database.Cursor
import java.lang.reflect.Proxy

/** Another app's answer: its columns in the order given, and in each row a text, a number or nothing for each. */
internal fun answer(columns: List<String>, vararg rows: List<Any?>): Cursor {
    var row = -1
    return Proxy.newProxyInstance(Cursor::class.java.classLoader, arrayOf(Cursor::class.java)) { _, method, arguments ->
        fun cell() = rows[row][arguments[0] as Int]
        when (method.name) {
            "moveToFirst" -> rows.isNotEmpty().also { row = 0 }
            "moveToNext" -> ++row < rows.size
            "getColumnIndex" -> columns.indexOf(arguments[0])
            "isNull" -> cell() == null
            "getLong", "getString" -> cell()
            else -> error(method.name)
        }
    } as Cursor
}
