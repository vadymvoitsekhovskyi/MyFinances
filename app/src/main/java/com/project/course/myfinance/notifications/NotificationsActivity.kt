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
    private var currentFilter = "all"

    private var deletedItems: List<AppNotification> = emptyList()
    private var isTrashView = false

    private lateinit var toolbar: LinearLayout
    private lateinit var selectionPanel: LinearLayout
    private lateinit var tvSelectedCount: TextView
    private lateinit var tvNotificationsTitle: TextView
    private lateinit var filterRow: LinearLayout
    private lateinit var tvTrashInfoBanner: TextView
    private lateinit var btnDeletedNotifications: ImageButton
    private lateinit var btnRestoreAllNotifications: ImageButton
    private lateinit var btnMarkAllRead: ImageButton
    private lateinit var btnDeleteAllNotifications: ImageButton
    private lateinit var btnMarkSelectedUnread: ImageView
    private lateinit var btnRestoreSelected: ImageView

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

        toolbar = findViewById(R.id.toolbar)
        selectionPanel = findViewById(R.id.selectionPanel)
        tvSelectedCount = findViewById(R.id.tvSelectedCount)
        tvNotificationsTitle = findViewById(R.id.tvNotificationsTitle)
        filterRow = findViewById(R.id.filterRow)
        tvTrashInfoBanner = findViewById(R.id.tvTrashInfoBanner)

        btnDeletedNotifications = findViewById(R.id.btnDeletedNotifications)
        btnRestoreAllNotifications = findViewById(R.id.btnRestoreAllNotifications)
        btnMarkAllRead = findViewById(R.id.btnMarkAllRead)
        btnDeleteAllNotifications = findViewById(R.id.btnDeleteAllNotifications)

        val btnCloseSelection = findViewById<ImageView>(R.id.btnCloseSelection)
        val btnSelectAll = findViewById<ImageView>(R.id.btnSelectAll)
        btnMarkSelectedUnread = findViewById(R.id.btnMarkSelectedUnread)
        btnRestoreSelected = findViewById(R.id.btnRestoreSelected)
        val btnDeleteSelected = findViewById<ImageView>(R.id.btnDeleteSelected)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            handleBackNavigation()
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackNavigation()
                }
            }
        )

        adapter = NotificationAdapter(
            items = emptyList(),
            onNotificationClick = { item ->
                if (adapter.selectedIds.isNotEmpty()) {
                    toggleSelection(item.id)
                } else {
                    openNotificationDetails(item)
                }
            },
            onItemLongClick = { item ->
                toggleSelection(item.id)
            },
            onDeleteClick = { item ->
                if (isTrashView) {
                    NotificationRepository.restoreNotification(this, item.id)
                    Toast.makeText(this, "Сповіщення відновлено", Toast.LENGTH_SHORT).show()
                } else {
                    confirmDeleteSingle(item)
                }
            }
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

        btnDeletedNotifications.setOnClickListener {
            setTrashView(true)
        }

        btnRestoreAllNotifications.setOnClickListener {
            if (deletedItems.isEmpty()) {
                Toast.makeText(this, "Кошик порожній", Toast.LENGTH_SHORT).show()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Відновити всі сповіщення")
                    .setMessage("Відновити всі видалені сповіщення (${deletedItems.size})?")
                    .setPositiveButton("Відновити всі") { _, _ ->
                        NotificationRepository.restoreAllNotifications(this)
                        Toast.makeText(this, "Усі сповіщення відновлено", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }

        btnDeleteAllNotifications.setOnClickListener {
            if (isTrashView) {
                if (deletedItems.isEmpty()) {
                    Toast.makeText(this, "Кошик порожній", Toast.LENGTH_SHORT).show()
                } else {
                    val dialog = AlertDialog.Builder(this)
                        .setTitle("Очистити видалені")
                        .setMessage("Видалити всі сповіщення з кошика назавжди без можливості відновлення?")
                        .setPositiveButton("Видалити назавжди") { _, _ ->
                            NotificationRepository.permanentlyDeleteAllNotifications(this)
                            Toast.makeText(this, "Кошик очищено", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Скасувати", null)
                        .show()
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
                        ContextCompat.getColor(this, R.color.dark_red)
                    )
                }
            } else {
                if (allItems.isEmpty()) {
                    Toast.makeText(this, "Список сповіщень порожній", Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("Видалити всі сповіщення")
                        .setMessage("Перемістити всі сповіщення у «Видалені»? Вони зберігатимуться там 30 днів.")
                        .setPositiveButton("Видалити всі") { _, _ ->
                            NotificationRepository.deleteAllNotifications(this)
                            Toast.makeText(this, "Усі сповіщення переміщено у видалені", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Скасувати", null)
                        .show()
                }
            }
        }

        btnCloseSelection.setOnClickListener { clearSelection() }

        btnSelectAll.setOnClickListener {
            adapter.selectAll()
            updateSelectionUI()
        }

        btnMarkSelectedUnread.setOnClickListener {
            val selected = adapter.selectedIds.toList()
            if (selected.isNotEmpty()) {
                NotificationRepository.markAsUnread(this, selected)
                Toast.makeText(this, "Позначено як непрочитане", Toast.LENGTH_SHORT).show()
                clearSelection()
            }
        }

        btnRestoreSelected.setOnClickListener {
            val selected = adapter.selectedIds.toList()
            if (selected.isNotEmpty()) {
                NotificationRepository.restoreNotifications(this, selected)
                Toast.makeText(this, "Відновлено сповіщень: ${selected.size}", Toast.LENGTH_SHORT).show()
                clearSelection()
            }
        }

        btnDeleteSelected.setOnClickListener {
            val selected = adapter.selectedIds.toList()
            if (selected.isEmpty()) return@setOnClickListener

            if (isTrashView) {
                val dialog = AlertDialog.Builder(this)
                    .setTitle("Видалити назавжди")
                    .setMessage("Видалити вибрані сповіщення (${selected.size}) назавжди?")
                    .setPositiveButton("Видалити") { _, _ ->
                        NotificationRepository.permanentlyDeleteNotifications(this, selected)
                        Toast.makeText(this, "Видалено назавжди", Toast.LENGTH_SHORT).show()
                        clearSelection()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
                    ContextCompat.getColor(this, R.color.dark_red)
                )
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Видалення сповіщень")
                    .setMessage("Перемістити вибрані сповіщення (${selected.size}) у «Видалені»?")
                    .setPositiveButton("Видалити") { _, _ ->
                        NotificationRepository.deleteNotifications(this, selected)
                        Toast.makeText(this, "Переміщено у видалені", Toast.LENGTH_SHORT).show()
                        clearSelection()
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

        NotificationRepository.deletedNotifications.observe(this) { list ->
            deletedItems = list
            if (isTrashView) {
                applyFilter()
            }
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

    private fun handleBackNavigation() {
        when {
            adapter.selectedIds.isNotEmpty() -> clearSelection()
            isTrashView -> setTrashView(false)
            else -> finish()
        }
    }

    private fun setTrashView(enabled: Boolean) {
        isTrashView = enabled
        adapter.isTrashMode = enabled
        clearSelection()

        if (enabled) {
            tvNotificationsTitle.text = "Видалені"
            filterRow.visibility = View.GONE
            tvTrashInfoBanner.visibility = View.VISIBLE
            btnDeletedNotifications.visibility = View.GONE
            btnMarkAllRead.visibility = View.GONE
            btnRestoreAllNotifications.visibility = View.VISIBLE
        } else {
            tvNotificationsTitle.text = "Сповіщення"
            filterRow.visibility = View.VISIBLE
            tvTrashInfoBanner.visibility = View.GONE
            btnDeletedNotifications.visibility = View.VISIBLE
            btnMarkAllRead.visibility = View.VISIBLE
            btnRestoreAllNotifications.visibility = View.GONE
        }

        applyFilter()
    }

    private fun toggleSelection(id: String) {
        adapter.toggleSelection(id)
        updateSelectionUI()
    }

    private fun clearSelection() {
        adapter.clearSelection()
        updateSelectionUI()
    }

    private fun updateSelectionUI() {
        val count = adapter.selectedIds.size
        if (count > 0) {
            toolbar.visibility = View.GONE
            selectionPanel.visibility = View.VISIBLE
            tvSelectedCount.text = "Вибрано: $count"
            btnMarkSelectedUnread.visibility = if (isTrashView) View.GONE else View.VISIBLE
            btnRestoreSelected.visibility = if (isTrashView) View.VISIBLE else View.GONE
        } else {
            toolbar.visibility = View.VISIBLE
            selectionPanel.visibility = View.GONE
        }
    }

    private fun applyFilter() {
        if (isTrashView) {
            adapter.updateData(deletedItems)
            val validSelected = adapter.selectedIds.filter { id -> deletedItems.any { it.id == id } }
            adapter.selectedIds.clear()
            adapter.selectedIds.addAll(validSelected)
            updateSelectionUI()

            if (deletedItems.isEmpty()) {
                rvNotifications.visibility = View.GONE
                layoutEmptyNotifications.visibility = View.VISIBLE
                tvEmptyNotifications.text = "Кошик видалених сповіщень порожній"
            } else {
                rvNotifications.visibility = View.VISIBLE
                layoutEmptyNotifications.visibility = View.GONE
            }
            return
        }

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

        if (isTrashView) {
            val dialog = AlertDialog.Builder(this)
                .setTitle(item.title)
                .setView(scrollView)
                .setPositiveButton("Відновити") { _, _ ->
                    NotificationRepository.restoreNotification(this, item.id)
                    Toast.makeText(this, "Сповіщення відновлено", Toast.LENGTH_SHORT).show()
                }
                .setNeutralButton("Видалити назавжди") { _, _ ->
                    NotificationRepository.permanentlyDeleteNotification(this, item.id)
                    Toast.makeText(this, "Видалено назавжди", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Закрити", null)
                .show()

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(
                ContextCompat.getColor(this, R.color.dark_red)
            )
            return
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(item.title)
            .setView(scrollView)
            .setNegativeButton("Закрити", null)
            .setNeutralButton("Видалити") { _, _ ->
                NotificationRepository.deleteNotification(this, item.id)
                Toast.makeText(this, "Переміщено у видалені", Toast.LENGTH_SHORT).show()
            }

        if (item.type == AppNotification.TYPE_APP_UPDATE) {
            builder.setPositiveButton("Перевірити оновлення") { _, _ ->
                AppUpdateManager.openUpdateSettingsDialog(this)
            }
        }

        val dialog = builder.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(
            ContextCompat.getColor(this, R.color.dark_red)
        )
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
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            private val clipPath = android.graphics.Path()
            private val cardRect = android.graphics.RectF()

            override fun getSwipeDirs(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                if (adapter.selectedIds.isNotEmpty() || isTrashView) return 0
                return super.getSwipeDirs(recyclerView, viewHolder)
            }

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

            override fun onChildDraw(
                c: android.graphics.Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                val holder = viewHolder as? NotificationAdapter.NotificationViewHolder ?: return
                val itemView = holder.itemView

                if (dX < 0f) {
                    val density = resources.displayMetrics.density
                    val cornerRadius = 14f * density
                    val iconMargin = (18 * density).toInt()

                    cardRect.set(
                        itemView.left.toFloat(),
                        itemView.top.toFloat(),
                        itemView.right.toFloat(),
                        itemView.bottom.toFloat()
                    )

                    c.save()
                    clipPath.reset()
                    clipPath.addRoundRect(
                        cardRect,
                        cornerRadius,
                        cornerRadius,
                        android.graphics.Path.Direction.CW
                    )
                    c.clipPath(clipPath)

                    paint.color = android.graphics.Color.parseColor("#C62828")
                    c.drawRect(cardRect, paint)

                    val icon = ContextCompat.getDrawable(
                        this@NotificationsActivity,
                        android.R.drawable.ic_menu_delete
                    )
                    icon?.let {
                        it.setTint(android.graphics.Color.WHITE)
                        val size = it.intrinsicHeight
                        val top = (cardRect.centerY() - size / 2f).toInt()
                        val right = (cardRect.right - iconMargin).toInt()
                        it.setBounds(right - size, top, right, top + size)
                        it.draw(c)
                    }
                    c.restore()
                }

                getDefaultUIUtil().onDraw(
                    c,
                    recyclerView,
                    holder.cardNotification,
                    dX,
                    dY,
                    actionState,
                    isCurrentlyActive
                )
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                val holder = viewHolder as? NotificationAdapter.NotificationViewHolder
                if (holder != null) {
                    getDefaultUIUtil().clearView(holder.cardNotification)
                } else {
                    super.clearView(recyclerView, viewHolder)
                }
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(rvNotifications)
    }
}