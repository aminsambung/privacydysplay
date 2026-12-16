package com.aminsambung.privacydisplay

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar

class Prefs(context: Context) {
    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("pd", Context.MODE_PRIVATE)

    private fun setB(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    private fun setI(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    private fun getSet(k: String): Set<String> = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    private fun setSet(k: String, v: Set<String>) = sp.edit().putStringSet(k, HashSet(v)).apply()

    /** Layanan utama (foreground service) hidup */
    var protection: Boolean
        get() = sp.getBoolean("protection", false)
        set(v) = setB("protection", v)

    /** Privasi manual (tombol besar / Quick Tile) */
    var manualOn: Boolean
        get() = sp.getBoolean("manualOn", false)
        set(v) = setB("manualOn", v)

    /** 0 = Redup, 1 = Pola piksel, 2 = Jendela baca */
    var mode: Int
        get() = sp.getInt("mode", 0)
        set(v) = setI("mode", v)

    var intensity: Int
        get() = sp.getInt("intensity", 60)
        set(v) = setI("intensity", v)

    var patternGap: Int
        get() = sp.getInt("patternGap", 3)
        set(v) = setI("patternGap", v)

    var spotY: Int
        get() = sp.getInt("spotY", 35)
        set(v) = setI("spotY", v)

    var spotH: Int
        get() = sp.getInt("spotH", 25)
        set(v) = setI("spotH", v)

    var tilt: Boolean
        get() = sp.getBoolean("tilt", false)
        set(v) = setB("tilt", v)

    var tiltBoost: Int
        get() = sp.getInt("tiltBoost", 40)
        set(v) = setI("tiltBoost", v)

    var sensitive: Boolean
        get() = sp.getBoolean("sensitive", true)
        set(v) = setB("sensitive", v)

    var autoApps: Set<String>
        get() = getSet("autoApps")
        set(v) = setSet("autoApps", v)

    var schedule: Boolean
        get() = sp.getBoolean("schedule", false)
        set(v) = setB("schedule", v)

    var startMin: Int
        get() = sp.getInt("startMin", 22 * 60)
        set(v) = setI("startMin", v)

    var endMin: Int
        get() = sp.getInt("endMin", 6 * 60)
        set(v) = setI("endMin", v)

    var hideNotif: Boolean
        get() = sp.getBoolean("hideNotif", false)
        set(v) = setB("hideNotif", v)

    var hideAll: Boolean
        get() = sp.getBoolean("hideAll", true)
        set(v) = setB("hideAll", v)

    var notifOnlyActive: Boolean
        get() = sp.getBoolean("notifOnlyActive", true)
        set(v) = setB("notifOnlyActive", v)

    var notifApps: Set<String>
        get() = getSet("notifApps")
        set(v) = setSet("notifApps", v)
}

fun inSchedule(p: Prefs): Boolean {
    val c = Calendar.getInstance()
    val now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    val s = p.startMin
    val e = p.endMin
    return if (s <= e) now in s until e else (now >= s || now < e)
}
