package com.example.streaming

import android.content.Context

/**
 * Tracks which host sessions were automatically placed in Standby when the host app
 * went to background/closed versus which sessions were manually powered off into Standby.
 * - Closing the app pauses LIVE video without cutting the link signal.
 * - Reopening the app auto-resumes ONLY the auto-standby sessions, while manually powered-off
 *   links remain safely in cached standby until the host explicitly wakes them.
 */
object HostAutoStandbyStore {

    private const val PREFS_NAME = "lenslink_host_standby_store"
    private const val KEY_AUTO_STANDBY_IDS = "auto_standby_session_ids"
    private const val KEY_MANUAL_STANDBY_IDS = "manual_standby_session_ids"

    fun getAutoStandbyIds(context: Context): Set<String> {
        return prefs(context).getStringSet(KEY_AUTO_STANDBY_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun setAutoStandbyIds(context: Context, ids: Set<String>) {
        prefs(context).edit().putStringSet(KEY_AUTO_STANDBY_IDS, ids.toSet()).apply()
    }

    fun clearAutoStandbyIds(context: Context) {
        prefs(context).edit().remove(KEY_AUTO_STANDBY_IDS).apply()
    }

    fun getManualStandbyIds(context: Context): Set<String> {
        return prefs(context).getStringSet(KEY_MANUAL_STANDBY_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun markManualStandby(context: Context, sessionId: String, manualStandby: Boolean) {
        val current = getManualStandbyIds(context).toMutableSet()
        if (manualStandby) {
            current.add(sessionId)
            // Remove from auto-standby so reopening app won't unexpectedly wake a manually turned-off link
            val auto = getAutoStandbyIds(context).toMutableSet()
            if (auto.remove(sessionId)) {
                setAutoStandbyIds(context, auto)
            }
        } else {
            current.remove(sessionId)
        }
        prefs(context).edit().putStringSet(KEY_MANUAL_STANDBY_IDS, current).apply()
    }

    fun removeSession(context: Context, sessionId: String) {
        val auto = getAutoStandbyIds(context).toMutableSet()
        val manual = getManualStandbyIds(context).toMutableSet()
        auto.remove(sessionId)
        manual.remove(sessionId)
        prefs(context).edit()
            .putStringSet(KEY_AUTO_STANDBY_IDS, auto)
            .putStringSet(KEY_MANUAL_STANDBY_IDS, manual)
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
