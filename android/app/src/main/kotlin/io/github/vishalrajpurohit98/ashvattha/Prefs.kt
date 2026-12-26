package io.github.vishalrajpurohit98.ashvattha

import android.content.Context

/** The reader's choices. The widget and the reminder read them too, without opening the app. */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    var theme: ThemeMode
        get() = ThemeMode.entries.find { it.name == p.getString("theme", null) } ?: ThemeMode.LIGHT
        set(v) = p.edit().putString("theme", v.name).apply()
    var hinglish: Boolean
        get() = p.getBoolean("hinglish", false)
        set(v) = p.edit().putBoolean("hinglish", v).apply()
    var textSize: Float
        get() = p.getFloat("textSize", 1f)
        set(v) = p.edit().putFloat("textSize", v).apply()
    var welcomed: Boolean
        get() = p.getBoolean("welcomed", false)
        set(v) = p.edit().putBoolean("welcomed", v).apply()
    /** The reader does not want the invitation to the plan. */
    var noInvite: Boolean
        get() = p.getBoolean("noInvite", false)
        set(v) = p.edit().putBoolean("noInvite", v).apply()
    var remindAt: Int
        get() = p.getInt("remindAt", -1)
        set(v) = p.edit().putInt("remindAt", v).apply()
}
