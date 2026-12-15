package com.focusguard.pro.ui

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.focusguard.pro.R
import com.focusguard.pro.data.UsageTracker
import com.focusguard.pro.databinding.ItemAppBinding

data class AppItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable,
    val usedSecondsToday: Long,
    val limitMinutes: Int,
    val isLockedNow: Boolean
)

class AppAdapter(
    private var items: List<AppItem>,
    private val onAppClick: (AppItem) -> Unit
) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemAppBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context

        holder.binding.ivAppIcon.setImageDrawable(item.icon)
        holder.binding.tvAppName.text = item.appName

        val usedText = UsageTracker.formatDuration(item.usedSecondsToday)
        if (item.limitMinutes > 0) {
            holder.binding.tvUsageInfo.text = "Used: $usedText / ${item.limitMinutes}m limit"
            holder.binding.pbUsage.visibility = View.VISIBLE
            val pct = ((item.usedSecondsToday * 100) / (item.limitMinutes * 60L)).toInt().coerceIn(0, 100)
            holder.binding.pbUsage.progress = pct

            if (item.isLockedNow) {
                holder.binding.tvTimerBadge.text = "LOCKED"
                holder.binding.tvTimerBadge.setBackgroundResource(R.drawable.bg_pill_rose)
                holder.binding.tvTimerBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_rose))
            } else {
                val remMin = ((item.limitMinutes * 60L - item.usedSecondsToday).coerceAtLeast(0L)) / 60L
                holder.binding.tvTimerBadge.text = "${remMin}m left"
                holder.binding.tvTimerBadge.setBackgroundResource(R.drawable.bg_pill_emerald)
                holder.binding.tvTimerBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_emerald))
            }
        } else {
            holder.binding.tvUsageInfo.text = "Used today: $usedText"
            holder.binding.pbUsage.visibility = View.GONE
            holder.binding.tvTimerBadge.text = "Set Timer"
            holder.binding.tvTimerBadge.setBackgroundResource(R.drawable.bg_card_glass)
            holder.binding.tvTimerBadge.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
        }

        holder.itemView.setOnClickListener { onAppClick(item) }
    }

    fun updateList(newItems: List<AppItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
