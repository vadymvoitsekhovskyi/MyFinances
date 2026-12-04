package com.project.course.myfinance.notifications

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object NotificationRepository {
    private const val PREFS_NAME = "app_notifications_prefs"
    private const val MAX_NOTIFICATIONS = 100
    private const val THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000
    private val gson = Gson()

    private val _notifications = MutableLiveData<List<AppNotification>>(emptyList())
    val notifications: LiveData<List<AppNotification>> = _notifications

    private val _unreadCount = MutableLiveData(0)
    val unreadCount: LiveData<Int> = _unreadCount
    private val _deletedNotifications = MutableLiveData<List<AppNotification>>(emptyList())
    val deletedNotifications: LiveData<List<AppNotification>> = _deletedNotifications
    private var loadedForUid: String? = null

    private fun currentUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid ?: "guest"

    private fun storageKey(uid: String): String = "notifications_$uid"
    private fun deletedStorageKey(uid: String): String = "deleted_notifications_$uid"

    @Synchronized
    fun ensureLoaded(context: Context) {
        val uid = currentUid()
        if (loadedForUid != uid) {
            reloadForCurrentUser(context)
        }
    }

    @Synchronized
    fun reloadForCurrentUser(context: Context) {
        val uid = currentUid()
        loadedForUid = uid
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = prefs.getString(storageKey(uid), null)

        val list: List<AppNotification> = if (rawJson.isNullOrBlank()) {
            emptyList()
        } else {
            try {
                val type = object : TypeToken<List<AppNotification>>() {}.type
                gson.fromJson<List<AppNotification>>(rawJson, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }

        val sorted = list.sortedByDescending { it.timestamp }
        publish(sorted)

        val rawDeletedJson = prefs.getString(deletedStorageKey(uid), null)
        val deletedList: List<AppNotification> = if (rawDeletedJson.isNullOrBlank()) {
            emptyList()
        } else {
            try {
                val type = object : TypeToken<List<AppNotification>>() {}.type
                gson.fromJson<List<AppNotification>>(rawDeletedJson, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }

        val now = System.currentTimeMillis()
        val validDeleted = deletedList
            .filter { now - (it.deletedAt ?: now) < THIRTY_DAYS_MS }
            .sortedByDescending { it.deletedAt ?: it.timestamp }

        if (validDeleted.size != deletedList.size) {
            prefs.edit().putString(deletedStorageKey(uid), gson.toJson(validDeleted)).apply()
        }
        _deletedNotifications.postValue(validDeleted)
    }

    @Synchronized
    fun addNotification(context: Context, notification: AppNotification): Boolean {
        ensureLoaded(context)
        val currentList = _notifications.value.orEmpty()

        val currentDeleted = purgeExpiredDeleted(context)

        if (notification.uniqueKey.isNotBlank() &&
            (currentList.any { it.uniqueKey == notification.uniqueKey } ||
                    currentDeleted.any { it.uniqueKey == notification.uniqueKey })
        ) {
            return false
        }

        val updated = (listOf(notification) + currentList)
            .sortedByDescending { it.timestamp }
            .take(MAX_NOTIFICATIONS)

        saveAndPublish(context, updated)
        return true
    }

    fun addUpdateNotification(context: Context, versionName: String, changelog: String) {
        val cleanLog = changelog.trim()
        val body = if (cleanLog.isNotBlank()) {
            "\uD83D\uDE80 Вийшла версія v$versionName.\n$cleanLog"
        } else {
            "\uD83D\uDD14 Доступна нова версія застосунку v$versionName. Натисніть, щоб переглянути деталі та встановити."
        }

        addNotification(
            context = context,
            notification = AppNotification(
                type = AppNotification.TYPE_APP_UPDATE,
                title = "Доступне оновлення v$versionName",
                message = body,
                timestamp = System.currentTimeMillis(),
                isRead = false,
                uniqueKey = "update_$versionName"
            )
        )
    }

    @Synchronized
    fun markAsRead(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _notifications.value.orEmpty().map {
            if (it.id == id && !it.isRead) it.copy(isRead = true) else it
        }
        saveAndPublish(context, updated)
    }

    @Synchronized
    fun markAllAsRead(context: Context) {
        ensureLoaded(context)
        val updated = _notifications.value.orEmpty().map {
            if (!it.isRead) it.copy(isRead = true) else it
        }
        saveAndPublish(context, updated)
    }

    @Synchronized
    fun markAsUnread(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        ensureLoaded(context)
        val idSet = ids.toSet()
        val updated = _notifications.value.orEmpty().map {
            if (it.id in idSet && it.isRead) it.copy(isRead = false) else it
        }
        saveAndPublish(context, updated)
    }

    @Synchronized
    fun deleteNotification(context: Context, id: String) {
        deleteNotifications(context, listOf(id))
    }

    @Synchronized
    fun deleteNotifications(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        ensureLoaded(context)
        val idSet = ids.toSet()
        val currentActive = _notifications.value.orEmpty()
        val toMove = currentActive.filter { it.id in idSet }
        if (toMove.isEmpty()) return

        val now = System.currentTimeMillis()
        val remainingActive = currentActive.filterNot { it.id in idSet }
        val currentDeleted = purgeExpiredDeleted(context)
        val updatedDeleted = (toMove.map { it.copy(deletedAt = now) } + currentDeleted)
            .sortedByDescending { it.deletedAt ?: it.timestamp }

        saveAndPublish(context, remainingActive)
        saveAndPublishDeleted(context, updatedDeleted)
    }

    @Synchronized
    fun deleteAllNotifications(context: Context) {
        ensureLoaded(context)
        val currentActive = _notifications.value.orEmpty()
        if (currentActive.isEmpty()) return

        val now = System.currentTimeMillis()
        val currentDeleted = purgeExpiredDeleted(context)
        val updatedDeleted = (currentActive.map { it.copy(deletedAt = now) } + currentDeleted)
            .sortedByDescending { it.deletedAt ?: it.timestamp }

        saveAndPublish(context, emptyList())
        saveAndPublishDeleted(context, updatedDeleted)
    }

    @Synchronized
    fun restoreNotification(context: Context, id: String) {
        restoreNotifications(context, listOf(id))
    }

    @Synchronized
    fun restoreNotifications(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        ensureLoaded(context)
        val idSet = ids.toSet()
        val currentDeleted = purgeExpiredDeleted(context)
        val toRestore = currentDeleted.filter { it.id in idSet }
        if (toRestore.isEmpty()) return

        val remainingDeleted = currentDeleted.filterNot { it.id in idSet }
        val updatedActive = (toRestore.map { it.copy(deletedAt = null) } + _notifications.value.orEmpty())
            .sortedByDescending { it.timestamp }
            .take(MAX_NOTIFICATIONS)

        saveAndPublish(context, updatedActive)
        saveAndPublishDeleted(context, remainingDeleted)
    }

    @Synchronized
    fun restoreAllNotifications(context: Context) {
        ensureLoaded(context)
        val currentDeleted = purgeExpiredDeleted(context)
        if (currentDeleted.isEmpty()) return

        val updatedActive = (currentDeleted.map { it.copy(deletedAt = null) } + _notifications.value.orEmpty())
            .sortedByDescending { it.timestamp }
            .take(MAX_NOTIFICATIONS)

        saveAndPublish(context, updatedActive)
        saveAndPublishDeleted(context, emptyList())
    }

    @Synchronized
    fun permanentlyDeleteNotification(context: Context, id: String) {
        permanentlyDeleteNotifications(context, listOf(id))
    }

    @Synchronized
    fun permanentlyDeleteNotifications(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        ensureLoaded(context)
        val idSet = ids.toSet()
        val updatedDeleted = purgeExpiredDeleted(context).filterNot { it.id in idSet }
        saveAndPublishDeleted(context, updatedDeleted)
    }

    @Synchronized
    fun permanentlyDeleteAllNotifications(context: Context) {
        ensureLoaded(context)
        saveAndPublishDeleted(context, emptyList())
    }

    private fun purgeExpiredDeleted(context: Context): List<AppNotification> {
        val now = System.currentTimeMillis()
        val current = _deletedNotifications.value.orEmpty()
        val valid = current.filter { now - (it.deletedAt ?: now) < THIRTY_DAYS_MS }
        if (valid.size != current.size) {
            saveAndPublishDeleted(context, valid)
        }
        return valid
    }

    private fun saveAndPublishDeleted(context: Context, list: List<AppNotification>) {
        val uid = currentUid()
        loadedForUid = uid
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(deletedStorageKey(uid), gson.toJson(list))
            .apply()
        _deletedNotifications.postValue(list)
    }

    private fun saveAndPublish(context: Context, list: List<AppNotification>) {
        val uid = currentUid()
        loadedForUid = uid
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(storageKey(uid), gson.toJson(list))
            .apply()
        publish(list)
    }

    private fun publish(list: List<AppNotification>) {
        _notifications.postValue(list)
        _unreadCount.postValue(list.count { !it.isRead })
    }
}