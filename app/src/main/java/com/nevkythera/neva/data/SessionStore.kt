/**
 * Local persistence for the login session (token, user id, username) and the generated device id.
 */

package com.nevkythera.neva.data

import android.content.Context

class SessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE,
    )

    val isLoggedIn: Boolean
        get() = prefs.getString(KEY_TOKEN, "").orEmpty().isNotEmpty()

    val token: String?
        get() = prefs.getString(KEY_TOKEN, "").orEmpty().ifEmpty { null }

    val username: String
        get() = prefs.getString(KEY_USERNAME, "").orEmpty()

    val userId: Long
        get() = prefs.getLong(KEY_USER_ID, 0L)

    val deviceId: String
        get() {
            val saved = prefs.getString(KEY_DEVICE, "").orEmpty()
            if (saved.isNotEmpty()) return saved
            val generated = (1..15).map { (0..9).random() }.joinToString("")
            prefs.edit().putString(KEY_DEVICE, generated).apply()
            return generated
        }

    fun saveLogin(token: String, userId: Long, username: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_USERNAME, username)
            .apply()
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .apply()
    }

    private companion object {
        const val PREF_NAME = "neva_session"
        const val KEY_TOKEN = "usertoken"
        const val KEY_USER_ID = "user_id"
        const val KEY_USERNAME = "username"
        const val KEY_DEVICE = "device"
    }
}
