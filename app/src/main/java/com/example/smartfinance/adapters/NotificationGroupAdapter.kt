package com.example.smartfinance.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.smartfinance.R
import com.example.smartfinance.models.NotificationDateGroup
import com.example.smartfinance.models.NotificationItemUi

class NotificationGroupAdapter(
    private val onItemClick: (NotificationItemUi) -> Unit
) : RecyclerView.Adapter<NotificationGroupAdapter.GroupViewHolder>() {

    private var groups: List<NotificationDateGroup> = emptyList()

    fun submitGroups(newGroups: List<NotificationDateGroup>) {
        groups = newGroups
        notifyDataSetChanged()
    }

    inner class GroupViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvGroupDate: TextView = view.findViewById(R.id.tvGroupDate)
        val tvGroupRightInfo: TextView = view.findViewById(R.id.tvGroupRightInfo)
        val containerDayItems: LinearLayout = view.findViewById(R.id.containerDayItems)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification_date_group, parent, false)
        return GroupViewHolder(view)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        val group = groups[position]
        holder.tvGroupDate.text = group.dateHeader
        holder.tvGroupRightInfo.text = "${group.items.size} thông báo"

        holder.containerDayItems.removeAllViews()
        val inflater = LayoutInflater.from(holder.itemView.context)

        group.items.forEachIndexed { index, item ->
            val row = inflater.inflate(R.layout.item_notification_row, holder.containerDayItems, false)

            val tvIcon = row.findViewById<TextView>(R.id.tvRowIcon)
            val tvTitle = row.findViewById<TextView>(R.id.tvRowTitle)
            val tvSubtitle = row.findViewById<TextView>(R.id.tvRowSubtitle)
            val tvRight = row.findViewById<TextView>(R.id.tvRowRightValue)
            val dotUnread = row.findViewById<View>(R.id.dotUnread)
            val divider = row.findViewById<View>(R.id.dividerRow)

            tvIcon.text = item.iconEmoji
            tvIcon.background?.mutate()?.let {
                DrawableCompat.setTint(it, Color.parseColor(item.iconBgHex))
            }

            tvTitle.text = item.title
            tvSubtitle.text = item.subtitle
            tvRight.text = item.rightValue
            tvRight.setTextColor(Color.parseColor(item.rightColorHex))

            dotUnread.visibility = if (item.isRead) View.GONE else View.VISIBLE
            tvTitle.alpha = if (item.isRead) 0.72f else 1.0f

            // Ẩn đường kẻ ở dòng cuối cùng trong thẻ trắng
            divider.visibility = if (index == group.items.lastIndex) View.GONE else View.VISIBLE

            row.setOnClickListener { onItemClick(item) }
            holder.containerDayItems.addView(row)
        }
    }

    override fun getItemCount(): Int = groups.size
}