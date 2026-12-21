package com.example.myonelaunh.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

object NotificationBadgeState {

    private val _badges = MutableStateFlow<Map<String, Int>>(emptyMap())
    val badges: StateFlow<Map<String, Int>> = _badges.asStateFlow()

    private val active = ConcurrentHashMap<String, MutableSet<String>>()

    private fun shouldIgnore(sbn: StatusBarNotification): Boolean {
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return true
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return true
        if (sbn.isOngoing) return true
        return false
    }

    @Synchronized
    fun onAdded(context: Context, sbn: StatusBarNotification) {
        if (sbn.packageName == context.packageName) return
        if (shouldIgnore(sbn)) return
        val set = active.getOrPut(sbn.packageName) { mutableSetOf() }
        set.add(sbn.key)
        publish()
    }

    @Synchronized
    fun onRemoved(context: Context, sbn: StatusBarNotification) {
        val set = active[sbn.packageName] ?: return
        set.remove(sbn.key)
        if (set.isEmpty()) active.remove(sbn.packageName)
        publish()
    }

    @Synchronized
    fun sync(context: Context, list: Array<StatusBarNotification>?) {
        active.clear()
        list?.forEach { sbn ->
            if (sbn.packageName == context.packageName) return@forEach
            if (shouldIgnore(sbn)) return@forEach
            val set = active.getOrPut(sbn.packageName) { mutableSetOf() }
            set.add(sbn.key)
        }
        publish()
    }

    @Synchronized
    fun clear() {
        active.clear()
        publish()
    }

    private fun publish() {
        _badges.value = active.mapValues { it.value.size }
    }
}

class LauncherNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            NotificationBadgeState.sync(applicationContext, activeNotifications)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationBadgeState.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) {
            runCatching { NotificationBadgeState.onAdded(applicationContext, sbn) }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            runCatching { NotificationBadgeState.onRemoved(applicationContext, sbn) }
        }
    }
}

fun isNotificationAccessGranted(context: Context): Boolean {
    return runCatching {
        NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)
    }.getOrDefault(false)
}