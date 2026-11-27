package dev.nekomo.nekodim

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

object Prefs {
    private lateinit var p: SharedPreferences

    fun init(context: Context) {
        if (!::p.isInitialized) {
            p = context.applicationContext.getSharedPreferences("nekodim", Context.MODE_PRIVATE)
        }
    }

    var enabled: Boolean
        get() = p.getBoolean("enabled", false)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    var paused: Boolean
        get() = p.getBoolean("paused", false)
        set(v) = p.edit().putBoolean("paused", v).apply()

    /** Dim opacity 0–100 */
    var level: Int
        get() = p.getInt("level", 50)
        set(v) = p.edit().putInt("level", v.coerceIn(0, 100)).apply()

    /** Dim color (RGB). */
    var color: Int
        get() = p.getInt("color", Color.BLACK)
        set(v) = p.edit().putInt("color", v).apply()

    /** Also lower hardware brightness alongside the overlay. */
    var dimBrightness: Boolean
        get() = p.getBoolean("dim_brightness", true)
        set(v) = p.edit().putBoolean("dim_brightness", v).apply()

    /** Extra system-brightness reduction applied while dim is on, 0–100. */
    var brightnessFloor: Int
        get() = p.getInt("brightness_floor", 10)
        set(v) = p.edit().putInt("brightness_floor", v.coerceIn(0, 100)).apply()

    /** True while system brightness is held at the dim floor. Persisted so a
     * service restart doesn't re-save the dimmed level as the "original". */
    var brightnessApplied: Boolean
        get() = p.getBoolean("brightness_applied", false)
        set(v) = p.edit().putBoolean("brightness_applied", v).apply()

    /** Pre-dim system brightness (-1 = unknown). See [brightnessApplied]. */
    var savedBrightness: Int
        get() = p.getInt("saved_brightness", -1)
        set(v) = p.edit().putInt("saved_brightness", v).apply()

    var autoLight: Boolean
        get() = p.getBoolean("auto_light", false)
        set(v) = p.edit().putBoolean("auto_light", v).apply()

    var proximityPause: Boolean
        get() = p.getBoolean("proximity_pause", false)
        set(v) = p.edit().putBoolean("proximity_pause", v).apply()

    var scheduleEnabled: Boolean
        get() = p.getBoolean("schedule_enabled", false)
        set(v) = p.edit().putBoolean("schedule_enabled", v).apply()

    /** Minutes past midnight. */
    var scheduleStart: Int
        get() = p.getInt("schedule_start", 22 * 60)
        set(v) = p.edit().putInt("schedule_start", v).apply()

    var scheduleEnd: Int
        get() = p.getInt("schedule_end", 7 * 60)
        set(v) = p.edit().putInt("schedule_end", v).apply()

    var perAppEnabled: Boolean
        get() = p.getBoolean("per_app_enabled", false)
        set(v) = p.edit().putBoolean("per_app_enabled", v).apply()

    /** Packages that trigger the dim overlay. */
    var perAppPackages: Set<String>
        get() = p.getStringSet("per_app_pkgs", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("per_app_pkgs", v).apply()
}
