package com.example.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView
import com.example.R
import com.example.data.AppEntry
import com.example.data.InstalledAppsRepository
import java.util.concurrent.ExecutorService

/**
 * Lightweight ViewHolder ListView adapter with async cached app icon loading.
 */
class AppListAdapter(
    context: Context,
    private val repository: InstalledAppsRepository,
    private val executor: ExecutorService
) : BaseAdapter() {

    private val inflater = LayoutInflater.from(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var items: List<AppEntry> = emptyList()
    private var lockedPackages: Set<String> = emptySet()

    fun submit(newItems: List<AppEntry>, locked: Set<String>) {
        items = newItems
        lockedPackages = locked
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): AppEntry = items[position]

    override fun getItemId(position: Int): Long = items[position].packageName.hashCode().toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val holder: ViewHolder
        val view: View
        if (convertView == null) {
            view = inflater.inflate(R.layout.item_app, parent, false)
            holder = ViewHolder(
                icon = view.findViewById(R.id.app_icon),
                label = view.findViewById(R.id.app_label),
                toggle = view.findViewById(R.id.app_switch)
            )
            view.tag = holder
        } else {
            view = convertView
            holder = convertView.tag as ViewHolder
        }

        val entry = items[position]
        holder.boundPackage = entry.packageName
        holder.label.text = entry.label
        holder.toggle.isChecked = lockedPackages.contains(entry.packageName)

        val cached = repository.getCachedIcon(entry.packageName)
        if (cached != null) {
            holder.icon.setImageDrawable(cached)
        } else {
            holder.icon.setImageResource(R.drawable.ic_apps)
            val pkg = entry.packageName
            executor.execute {
                val drawable = repository.loadIconBlocking(pkg)
                if (drawable != null) {
                    mainHandler.post {
                        if (holder.boundPackage == pkg) {
                            holder.icon.setImageDrawable(drawable)
                        }
                    }
                }
            }
        }

        return view
    }

    private class ViewHolder(
        val icon: ImageView,
        val label: TextView,
        val toggle: Switch,
        var boundPackage: String = ""
    )
}
