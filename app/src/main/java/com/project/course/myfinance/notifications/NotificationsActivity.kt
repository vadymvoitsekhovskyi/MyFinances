package com.project.course.myfinance

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.project.course.myfinance.notifications.AppNotification
import com.project.course.myfinance.notifications.NotificationAdapter
import com.project.course.myfinance.notifications.NotificationRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import android.graphics.Typeface
import android.text.TextUtils
import android.widget.ScrollView

class NotificationsActivity : BaseNetworkActivity() {
    private lateinit var rvNotifications: RecyclerView
    private lateinit var layoutEmptyNotifications: LinearLayout
    private lateinit var tvEmptyNotifications: TextView
    private lateinit var btnFilterAllNotif: Button
    private lateinit var btnFilterActiveNotif: Button
    private lateinit var btnFilterReadNotif: Button
    private lateinit var adapter: NotificationAdapter

    private var allItems: List<AppNotification> = emptyList()
    private var currentFilter = "all" // "all", "active", "read"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        rvNotifications = findViewById(R.id.rvNotifications)
        layoutEmptyNotifications = findViewById(R.id.layoutEmptyNotifications)
        tvEmptyNotifications = findViewById(R.id.tvEmptyNotifications)

        btnFilterAllNotif = findViewById(R.id.btnFilterAllNotif)
        btnFilterActiveNotif = findViewById(R.id.btnFilterActiveNotif)
        btnFilterReadNotif = findViewById(R.id.btnFilterReadNotif)

        val btnMarkAllRead = findViewById<ImageButton>(R.id.btnMarkAllRead)
        val btnDeleteAllNotifications = findViewById<ImageButton>(R.id.btnDeleteAllNotifications)

        adapter = NotificationAdapter(
            items = emptyList(),
            onNotificationClick = { item -> openNotificationDetails(item) },
            onDeleteClick = { item -> confirmDeleteSingle(item) }
        )

        rvNotifications.layoutManager = LinearLayoutManager(this)
        rvNotifications.adapter = adapter
        setupSwipeToDelete()

        btnFilterAllNotif.setOnClickListener { setFilter("all") }
        btnFilterActiveNotif.setOnClickListener { setFilter("active") }
        btnFilterReadNotif.setOnClickListener { setFilter("read") }

        btnMarkAllRead.setOnClickListener {
            val hasUnread = allItems.any { !it.isRead }
            if (!hasUnread) {
                Toast.makeText(this, "Усі сповіщення вже прочитані", Toast.LENGTH_SHORT).show()
            } else {
                NotificationRepository.markAllAsRead(this)
                Toast.makeText(this, "Усі сповіщення позначено прочитаними", Toast.LENGTH_SHORT).show()
            }
        }

        btnDeleteAllNotifications.setOnClickListener {
            if (allItems.isEmpty()) {
                Toast.makeText(this, "Список сповіщень порожній", Toast.LENGTH_SHORT).show()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Видалити всі сповіщення")
                    .setMessage("Ви впевнені, що хочете очистити історію всіх сповіщень?")
                    .setPositiveButton("Видалити всі") { _, _ ->
                        NotificationRepository.deleteAllNotifications(this)
                        Toast.makeText(this, "Усі сповіщення видалено", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }

        NotificationRepository.ensureLoaded(this)
        NotificationRepository.notifications.observe(this) { list ->
            allItems = list
            applyFilter()
        }

        updateFilterButtons()
    }

    override fun onResume() {
        super.onResume()
        AppUpdateManager.resumePendingInstallIfPermitted(this)
    }

    private fun setFilter(filter: String) {
        if (currentFilter != filter) {
            currentFilter = filter
            updateFilterButtons()
            applyFilter()
        }
    }

    private fun updateFilterButtons() {
        val mapping = listOf(
            btnFilterAllNotif to "all",
            btnFilterActiveNotif to "active",
            btnFilterReadNotif to "read"
        )
        for ((button, key) in mapping) {
            if (currentFilter == key) {
                button.setBackgroundResource(R.drawable.bg_glossy_green)
                button.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
            } else {
                button.setBackgroundResource(R.drawable.bg_glossy_outline)
                button.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }
    }

    private fun applyFilter() {
        val activeCount = allItems.count { !it.isRead }
        btnFilterActiveNotif.text = if (activeCount > 0) "Активні ($activeCount)" else "Активні"

        val filtered = when (currentFilter) {
            "active" -> allItems.filter { !it.isRead }
            "read" -> allItems.filter { it.isRead }
            else -> allItems
        }

        adapter.updateData(filtered)

        if (filtered.isEmpty()) {
            rvNotifications.visibility = View.GONE
            layoutEmptyNotifications.visibility = View.VISIBLE
            tvEmptyNotifications.text = when (currentFilter) {
                "active" -> "Немає активних (непрочитаних) сповіщень"
                "read" -> "Немає прочитаних сповіщень"
                else -> "Сповіщень поки немає"
            }
        } else {
            rvNotifications.visibility = View.VISIBLE
            layoutEmptyNotifications.visibility = View.GONE
        }
    }

    private fun openNotificationDetails(item: AppNotification) {
        if (!item.isRead) {
            NotificationRepository.markAsRead(this, item.id)
        }

        val formatter = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("uk", "UA")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Kyiv")
        }
        val formattedDate = formatter.format(Date(item.timestamp))

        val density = resources.displayMetrics.density
        val collapsedMaxLines = 6
        var isExpanded = false

        val scrollView = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (24 * density).toInt(),
                (12 * density).toInt(),
                (24 * density).toInt(),
                (4 * density).toInt()
            )
        }

        val tvDate = TextView(this).apply {
            text = formattedDate
            textSize = 13f
            setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.text_muted))
            setPadding(0, 0, 0, (10 * density).toInt())
        }

        val tvMessage = TextView(this).apply {
            text = item.message
            textSize = 14.5f
            setLineSpacing(3 * density, 1f)
            setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.text_primary))
            maxLines = collapsedMaxLines
            ellipsize = TextUtils.TruncateAt.END
        }

        val tvToggleExpand = TextView(this).apply {
            text = "Показати більше"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ContextCompat.getColor(this@NotificationsActivity, R.color.dark_green))
            setPadding(0, (8 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
            visibility = View.GONE
        }

        tvMessage.post {
            val layout = tvMessage.layout
            val isOverflowing = layout != null &&
                    (layout.lineCount > collapsedMaxLines ||
                            (layout.lineCount > 0 && layout.getEllipsisCount(layout.lineCount - 1) > 0))
            if (isOverflowing) {
                tvToggleExpand.visibility = View.VISIBLE
            }
        }

        tvToggleExpand.setOnClickListener {
            isExpanded = !isExpanded
            if (isExpanded) {
                tvMessage.maxLines = Int.MAX_VALUE
                tvMessage.ellipsize = null
                tvToggleExpand.text = "Показати менше"
            } else {
                tvMessage.maxLines = collapsedMaxLines
                tvMessage.ellipsize = TextUtils.TruncateAt.END
                tvToggleExpand.text = "Показати більше"
                scrollView.smoothScrollTo(0, 0)
            }
        }

        container.addView(tvDate)
        container.addView(tvMessage)
        container.addView(tvToggleExpand)
        scrollView.addView(container)

        val builder = AlertDialog.Builder(this)
            .setTitle(item.title)
            .setView(scrollView)
            .setNegativeButton("Закрити", null)
            .setNeutralButton("Видалити") { _, _ ->
                NotificationRepository.deleteNotification(this, item.id)
                Toast.makeText(this, "Сповіщення видалено", Toast.LENGTH_SHORT).show()
            }

        if (item.type == AppNotification.TYPE_APP_UPDATE) {
            builder.setPositiveButton("Перевірити оновлення") { _, _ ->
                AppUpdateManager.openUpdateSettingsDialog(this)
            }
        }

        builder.show()
    }

    private fun confirmDeleteSingle(item: AppNotification) {
        AlertDialog.Builder(this)
            .setTitle("Видалення сповіщення")
            .setMessage("Видалити це повідомлення?")
            .setPositiveButton("Видалити") { _, _ ->
                NotificationRepository.deleteNotification(this, item.id)
                Toast.makeText(this, "Сповіщення видалено", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun setupSwipeToDelete() {
        val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return
                val item = adapter.getItemAt(pos) ?: return
                adapter.notifyItemChanged(pos)
                confirmDeleteSingle(item)
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(rvNotifications)
    }
}