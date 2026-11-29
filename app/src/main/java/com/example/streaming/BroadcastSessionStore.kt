package com.example.streaming

import android.content.Context

data class PersistedBroadcast(
    val sessionId: String,
    val deviceName: String,
    val autoReconnect: Boolean,
)

/**
 * Lightweight synchronous SharedPreferences store that remembers an active CCTV / camera
 * broadcast link across screen locks, network drops, app restarts, and device reboots.
 * Cleared immediately when stopped locally or turned off remotely by the host.
 */
object BroadcastSessionStore {

    private const val PREFS_NAME = "lenslink_broadcast_persistence"
    private const val KEY_SESSION_ID = "active_session_id"
    private const val KEY_DEVICE_NAME = "active_device_name"
    private const val KEY_AUTO_RECONNECT = "auto_reconnect_enabled"

    fun save(
        context: Context,
        sessionId: String,
        deviceName: String,
        autoReconnect: Boolean = true,
    ) {
        if (sessionId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_ID, sessionId)
            .putString(KEY_DEVICE_NAME, deviceName.ifBlank { "Android Device" })
            .putBoolean(KEY_AUTO_RECONNECT, autoReconnect)
            .apply()
    }

    fun get(context: Context): PersistedBroadcast? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sessionId = prefs.getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val deviceName = prefs.getString(KEY_DEVICE_NAME, "Android Device") ?: "Android Device"
        val autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        return PersistedBroadcast(
            sessionId = sessionId,
            deviceName = deviceName,
            autoReconnect = autoReconnect,
        )
    }

    fun setAutoReconnect(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_RECONNECT, enabled)
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_ID)
            .remove(KEY_DEVICE_NAME)
            .remove(KEY_AUTO_RECONNECT)
            .apply()
    }
}
