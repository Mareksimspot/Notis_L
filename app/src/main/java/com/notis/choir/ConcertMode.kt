package com.notis.choir

import android.app.NotificationManager
import android.app.NotificationManager.Policy
import android.content.Context

/**
 * Silences the tablet for a concert with Do Not Disturb: no calls, messages, notifications,
 * alarms, reminders or system sounds, and no pop-up notifications. Media stays allowed so the
 * piano still sounds. Turning it off restores the Do Not Disturb settings from before.
 */
class ConcertMode(context: Context) {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences("concert_mode", Context.MODE_PRIVATE)

    /** Android lets an app change Do Not Disturb only after the user allows it in Settings. */
    val isAllowed get() = nm.isNotificationPolicyAccessGranted

    /** On when this app turned it on and Do Not Disturb is still active. */
    val isOn get() = prefs.getBoolean(KEY_ON, false) && isAllowed &&
        nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

    fun turnOn() {
        if (!isAllowed || isOn) return
        val old = nm.notificationPolicy
        prefs.edit()
            .putBoolean(KEY_ON, true)
            .putInt(KEY_FILTER, nm.currentInterruptionFilter)
            .putInt(KEY_CATEGORIES, old.priorityCategories)
            .putInt(KEY_CALLERS, old.priorityCallSenders)
            .putInt(KEY_MESSAGERS, old.priorityMessageSenders)
            .putInt(KEY_EFFECTS, old.suppressedVisualEffects)
            .apply()
        nm.notificationPolicy = Policy(
            Policy.PRIORITY_CATEGORY_MEDIA,
            Policy.PRIORITY_SENDERS_STARRED,
            Policy.PRIORITY_SENDERS_STARRED,
            Policy.SUPPRESSED_EFFECT_PEEK or Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT or
                Policy.SUPPRESSED_EFFECT_LIGHTS or Policy.SUPPRESSED_EFFECT_STATUS_BAR or
                Policy.SUPPRESSED_EFFECT_BADGE or Policy.SUPPRESSED_EFFECT_AMBIENT or
                Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST,
        )
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    fun turnOff() {
        if (!prefs.getBoolean(KEY_ON, false)) return
        if (isAllowed) {
            nm.notificationPolicy = Policy(
                prefs.getInt(KEY_CATEGORIES, 0),
                prefs.getInt(KEY_CALLERS, Policy.PRIORITY_SENDERS_ANY),
                prefs.getInt(KEY_MESSAGERS, Policy.PRIORITY_SENDERS_ANY),
                prefs.getInt(KEY_EFFECTS, 0),
            )
            nm.setInterruptionFilter(prefs.getInt(KEY_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL))
        }
        prefs.edit().putBoolean(KEY_ON, false).apply()
    }

    private companion object {
        const val KEY_ON = "on"
        const val KEY_FILTER = "previous_filter"
        const val KEY_CATEGORIES = "previous_categories"
        const val KEY_CALLERS = "previous_callers"
        const val KEY_MESSAGERS = "previous_messagers"
        const val KEY_EFFECTS = "previous_effects"
    }
}
