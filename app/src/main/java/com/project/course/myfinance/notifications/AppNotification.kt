package com.project.course.myfinance.notifications

import java.util.UUID

data class AppNotification(
    val id: String = UUID.randomUUID().toString(),
    val type: String = TYPE_WEEKLY_FINANCE,
    val title: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val uniqueKey: String = "",
    val deletedAt: Long? = null
) {
    companion object {
        const val TYPE_APP_UPDATE = "app_update"
        const val TYPE_WEEKLY_FINANCE = "weekly_finance"
    }
}