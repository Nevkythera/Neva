/**
 * Local persistence for display, gesture, color, and shape preferences via SharedPreferences.
 */

package com.nevkythera.neva.data

import android.content.Context

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE,
    )

    var displayScale: Float
        get() = prefs.getFloat(KEY_DISPLAY_SCALE, DEFAULT_SCALE)
        set(value) = prefs.edit().putFloat(KEY_DISPLAY_SCALE, value).apply()

    var followSystemColor: Boolean
        get() = prefs.getBoolean(KEY_FOLLOW_SYSTEM_COLOR, DEFAULT_FOLLOW_SYSTEM_COLOR)
        set(value) = prefs.edit().putBoolean(KEY_FOLLOW_SYSTEM_COLOR, value).apply()

    var customColorIndex: Int
        get() = prefs.getInt(KEY_CUSTOM_COLOR_INDEX, DEFAULT_CUSTOM_COLOR_INDEX)
        set(value) = prefs.edit().putInt(KEY_CUSTOM_COLOR_INDEX, value).apply()

    var showStatusBar: Boolean
        get() = prefs.getBoolean(KEY_SHOW_STATUS_BAR, DEFAULT_SHOW_STATUS_BAR)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_STATUS_BAR, value).apply()

    var disableSwipeBack: Boolean
        get() = prefs.getBoolean(KEY_DISABLE_SWIPE_BACK, DEFAULT_DISABLE_SWIPE_BACK)
        set(value) = prefs.edit().putBoolean(KEY_DISABLE_SWIPE_BACK, value).apply()

    var screenShape: Int
        get() = prefs.getInt(KEY_SCREEN_SHAPE, DEFAULT_SCREEN_SHAPE)
        set(value) = prefs.edit().putInt(KEY_SCREEN_SHAPE, value).apply()

    var flatList: Boolean
        get() = prefs.getBoolean(KEY_FLAT_LIST, DEFAULT_FLAT_LIST)
        set(value) = prefs.edit().putBoolean(KEY_FLAT_LIST, value).apply()

    private companion object {
        const val PREF_NAME = "neva_settings"
        const val KEY_DISPLAY_SCALE = "display_scale"
        const val KEY_FOLLOW_SYSTEM_COLOR = "follow_system_color"
        const val KEY_CUSTOM_COLOR_INDEX = "custom_color_index"
        const val KEY_SHOW_STATUS_BAR = "show_status_bar"
        const val KEY_DISABLE_SWIPE_BACK = "disable_swipe_back"
        const val KEY_SCREEN_SHAPE = "screen_shape"
        const val KEY_FLAT_LIST = "flat_list"
        const val DEFAULT_SCALE = 1f
        const val DEFAULT_FOLLOW_SYSTEM_COLOR = true
        const val DEFAULT_CUSTOM_COLOR_INDEX = 0
        const val DEFAULT_SHOW_STATUS_BAR = false
        const val DEFAULT_DISABLE_SWIPE_BACK = false
        const val DEFAULT_SCREEN_SHAPE = 0
        const val DEFAULT_FLAT_LIST = true
    }
}
