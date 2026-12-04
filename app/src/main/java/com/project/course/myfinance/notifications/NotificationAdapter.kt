package com.project.course.myfinance.notifications

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.project.course.myfinance.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NotificationAdapter(
    private var items: List<AppNotification>,
    private val onNotificationClick: (AppNotification) -> Unit,
    private val onItemLongClick: (AppNotification) -> Unit,
    private val onDeleteClick: (AppNotification) -> Unit
) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    val selectedIds = mutableSetOf<String>()
    var isTrashMode: Boolean = false

    private val dateFormatter = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("uk", "UA")).apply {
        timeZone = TimeZone.getTimeZone("Europe/Kyiv")
    }

    class NotificationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardNotification: View = itemView.findViewById(R.id.cardNotification)
        val tvNotifIcon: TextView = itemView.findViewById(R.id.tvNotifIcon)
        val viewActiveDot: View = itemView.findViewById(R.id.viewActiveDot)
        val tvNotifTitle: TextView = itemView.findViewById(R.id.tvNotifTitle)
        val tvNotifMessage: TextView = itemView.findViewById(R.id.tvNotifMessage)
        val tvNotifDate: TextView = itemView.findViewById(R.id.tvNotifDate)
        val tvNotifStatus: TextView = itemView.findViewById(R.id.tvNotifStatus)
        val btnDeleteNotification: ImageButton = itemView.findViewById(R.id.btnDeleteNotification)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return NotificationViewHolder(view)
    }

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context

        val isSelected = selectedIds.contains(item.id)

        holder.tvNotifIcon.text = when {
            isSelected -> "✓"
            item.type == AppNotification.TYPE_APP_UPDATE -> "🚀"
            else -> "📊"
        }

        holder.tvNotifTitle.text = item.title
        holder.tvNotifMessage.text = item.message
        holder.tvNotifDate.text = dateFormatter.format(Date(item.timestamp))

        if (isTrashMode) {
            holder.cardNotification.setBackgroundResource(
                if (isSelected) R.drawable.bg_glossy_card_selected else R.drawable.bg_glossy_card
            )
            holder.cardNotification.alpha = if (isSelected) 1.0f else 0.85f
            holder.viewActiveDot.visibility = View.GONE

            val deletedAt = item.deletedAt ?: System.currentTimeMillis()
            val elapsedDays = ((System.currentTimeMillis() - deletedAt) / (24L * 60 * 60 * 1000)).toInt()
            val daysLeft = (30 - elapsedDays).coerceAtLeast(0)
            holder.tvNotifStatus.text = if (daysLeft > 0) "Залишилось $daysLeft дн." else "Видалиться сьогодні"
            holder.tvNotifStatus.setTextColor(ContextCompat.getColor(context, R.color.dark_orange))

            holder.btnDeleteNotification.setImageResource(R.drawable.ic_restore)
            holder.btnDeleteNotification.contentDescription = "Відновити сповіщення"
            holder.btnDeleteNotification.imageTintList =
                ContextCompat.getColorStateList(context, R.color.dark_green)
        } else {
            holder.btnDeleteNotification.setImageResource(android.R.drawable.ic_menu_delete)
            holder.btnDeleteNotification.contentDescription = "Видалити сповіщення"
            holder.btnDeleteNotification.imageTintList =
                ContextCompat.getColorStateList(context, R.color.text_muted)

            if (isSelected) {
                holder.cardNotification.setBackgroundResource(R.drawable.bg_glossy_card_selected)
                holder.cardNotification.alpha = 1.0f
                holder.viewActiveDot.visibility = if (!item.isRead) View.VISIBLE else View.GONE
                holder.tvNotifStatus.text = if (!item.isRead) "Активне" else "Прочитано"
                holder.tvNotifStatus.setTextColor(
                    ContextCompat.getColor(
                        context,
                        if (!item.isRead) R.color.dark_green else R.color.text_muted
                    )
                )
            } else if (!item.isRead) {
                holder.cardNotification.setBackgroundResource(R.drawable.bg_glossy_card_selected)
                holder.cardNotification.alpha = 1.0f
                holder.viewActiveDot.visibility = View.VISIBLE
                holder.tvNotifStatus.text = "Активне"
                holder.tvNotifStatus.setTextColor(ContextCompat.getColor(context, R.color.dark_green))
            } else {
                holder.cardNotification.setBackgroundResource(R.drawable.bg_glossy_card)
                holder.cardNotification.alpha = 0.78f
                holder.viewActiveDot.visibility = View.GONE
                holder.tvNotifStatus.text = "Прочитано"
                holder.tvNotifStatus.setTextColor(ContextCompat.getColor(context, R.color.text_muted))
            }
        }

        holder.btnDeleteNotification.visibility =
            if (selectedIds.isNotEmpty()) View.GONE else View.VISIBLE

        holder.cardNotification.setOnClickListener {
            onNotificationClick(item)
        }

        holder.cardNotification.setOnLongClickListener {
            onItemLongClick(item)
            true
        }

        holder.btnDeleteNotification.setOnClickListener {
            onDeleteClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun getItemAt(position: Int): AppNotification? = items.getOrNull(position)

    fun updateData(newItems: List<AppNotification>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun toggleSelection(id: String) {
        if (!selectedIds.add(id)) {
            selectedIds.remove(id)
        }
        notifyDataSetChanged()
    }

    fun selectAll() {
        selectedIds.clear()
        selectedIds.addAll(items.map { it.id })
        notifyDataSetChanged()
    }

    fun clearSelection() {
        if (selectedIds.isNotEmpty()) {
            selectedIds.clear()
            notifyDataSetChanged()
        }
    }
}