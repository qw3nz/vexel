package android.content

import platform.Foundation.NSUserDefaults

/** Настройки приложения поверх NSUserDefaults: только то, чем пользуется общий код. */
class SharedPreferences {
    private val store = NSUserDefaults.standardUserDefaults

    fun getBoolean(key: String, default: Boolean): Boolean =
        if (store.objectForKey(key) == null) default else store.boolForKey(key)

    fun edit() = Editor()

    inner class Editor {
        fun putBoolean(key: String, value: Boolean): Editor { store.setBool(value, key); return this }
        fun apply() {}
    }
}
