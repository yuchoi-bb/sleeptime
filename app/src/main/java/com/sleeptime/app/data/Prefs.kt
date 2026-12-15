package com.sleeptime.app.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("sleeptime", Context.MODE_PRIVATE)

    var busId: String?
        get() = sp.getString("bus", null)
        set(v) = sp.edit().putString("bus", v).apply()

    var prepMinutes: Int
        get() = sp.getInt("prep", 40)
        set(v) = sp.edit().putInt("prep", v).apply()
}
