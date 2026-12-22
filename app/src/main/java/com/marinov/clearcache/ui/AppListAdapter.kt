package com.marinov.clearcache.ui

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.marinov.clearcache.R
import com.marinov.clearcache.data.AppInfo

/** RecyclerView adapter shared by all app-selection screens. */
class AppListAdapter(
    private val appList: MutableList<AppInfo>,
    private val toggleListener: ((AppInfo, Boolean) -> Unit)? = null
) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.list_item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val appInfo = appList[position]
        val locked = appInfo.isLocked

        holder.appName.text = appInfo.appName
        holder.appIcon.setImageDrawable(appInfo.icon)
        holder.appPackage.text = appInfo.packageName

        holder.appCheckbox.setOnCheckedChangeListener(null)
        holder.appCheckbox.isChecked = appInfo.isChecked
        holder.appCheckbox.isEnabled = !locked

        if (!locked) {
            holder.appCheckbox.setOnCheckedChangeListener { _, isChecked ->
                appInfo.isChecked = isChecked
                toggleListener?.invoke(appInfo, isChecked)
            }
        }

        // Locked apps are visually dimmed and cannot be toggled.
        holder.itemView.alpha = if (locked) 0.5f else 1.0f
        holder.itemView.isEnabled = !locked
        holder.itemView.isClickable = !locked
        holder.itemView.setOnClickListener(
            if (locked) null else View.OnClickListener {
                holder.appCheckbox.isChecked = !holder.appCheckbox.isChecked
            }
        )
    }

    override fun getItemCount(): Int = appList.size

    @SuppressLint("NotifyDataSetChanged")
    fun updateList(newList: List<AppInfo>) {
        appList.clear()
        appList.addAll(newList)
        notifyDataSetChanged()
    }

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val appIcon: ImageView = itemView.findViewById(R.id.app_icon)
        val appName: TextView = itemView.findViewById(R.id.app_name)
        val appPackage: TextView = itemView.findViewById(R.id.app_package)
        val appCheckbox: CheckBox = itemView.findViewById(R.id.app_checkbox)
    }
}
