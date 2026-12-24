// =============================================================================
// SYNWAVE - AlarmNotices.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Phone notices of new alarms. Off until the user asks for them, and only while the application is on screen: nothing
// is kept running in the background. What was already there at the first reading is not new.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val CHANNEL = "alarms"
private const val PREFERENCES = "alarm_notices"
private const val KEY = "on"

/** Remembers which alarms have been seen since the readings of one server began. */
class NewAlarms {
    private var seen: MutableSet<String>? = null

    /** The alarms to tell about. [read] is false while nothing has been read: what was known is dropped. */
    fun take(read: Boolean, alarms: List<Alarm>): List<Alarm> {
        if (!read) {
            seen = null
            return emptyList()
        }
        val known = seen
        if (known == null) {
            seen = alarms.mapTo(mutableSetOf()) { it.id }
            return emptyList()
        }
        return alarms.filter { known.add(it.id) && it.active && it.acknowledgedBy == null && (it.severity == "ERROR" || it.severity == "CRITICAL") }
    }
}

/** The choice of the user, kept on the phone. */
object AlarmNoticeSetting {
    var on by mutableStateOf(false)
        private set

    fun load(context: Context) {
        on = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun save(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        on = value
    }
}

fun showAlarmNotice(context: Context, alarm: Alarm) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (!manager.areNotificationsEnabled()) return
    manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notice_channel), NotificationManager.IMPORTANCE_HIGH))
    val notice = Notification.Builder(context, CHANNEL)
        .setSmallIcon(android.R.drawable.stat_notify_error)
        .setContentTitle(context.getString(R.string.notice_title))
        .setContentText("${alarm.severity} ${alarm.code}")
        .build()
    manager.notify(alarm.id, 0, notice)
}
