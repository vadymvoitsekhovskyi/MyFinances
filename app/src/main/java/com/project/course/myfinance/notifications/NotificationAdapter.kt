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
    private val onDeleteClick: (AppNotification) -> Unit
) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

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

        holder.tvNotifIcon.text = when (item.type) {
            AppNotification.TYPE_APP_UPDATE -> "🚀"
            else -> "📊"
        }

        holder.tvNotifTitle.text = item.title
        holder.tvNotifMessage.text = item.message
        holder.tvNotifDate.text = dateFormatter.format(Date(item.timestamp))

        if (!item.isRead) {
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

        holder.cardNotification.setOnClickListener {
            onNotificationClick(item)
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
}