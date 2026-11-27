package dev.nekomo.nekodim

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.nekomo.nekodim.databinding.ActivityAppListBinding
import dev.nekomo.nekodim.databinding.ItemAppBinding

class AppListActivity : AppCompatActivity() {

    private lateinit var b: ActivityAppListBinding
    private val selected = mutableSetOf<String>()

    data class AppEntry(val pkg: String, val label: String, val icon: android.graphics.drawable.Drawable)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAppListBinding.inflate(layoutInflater)
        setContentView(b.root)
        Prefs.init(this)
        selected += Prefs.perAppPackages

        b.list.layoutManager = LinearLayoutManager(this)

        Thread {
            val entries = launchableApps()
            runOnUiThread { b.list.adapter = Adapter(entries) }
        }.start()
    }

    private fun launchableApps(): List<AppEntry> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (android.os.Build.VERSION.SDK_INT >= 33)
            pm.queryIntentActivities(intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        else
            @Suppress("DEPRECATION") pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolved
            .mapNotNull { ri ->
                ri.activityInfo?.applicationInfo?.let { ai ->
                    AppEntry(ai.packageName, ri.loadLabel(pm).toString(), ri.loadIcon(pm))
                }
            }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    override fun onPause() {
        super.onPause()
        // putStringSet keeps a live reference — store a snapshot so the
        // adapter's ongoing mutations don't bypass SharedPreferences.
        Prefs.perAppPackages = selected.toSet()
        DimService.safeStart(this, DimService.ACTION_REFRESH)
    }

    private inner class Adapter(private val entries: List<AppEntry>) :
        RecyclerView.Adapter<Adapter.VH>() {

        inner class VH(val row: ItemAppBinding) : RecyclerView.ViewHolder(row.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = entries.size

        override fun onBindViewHolder(h: VH, pos: Int) {
            val e = entries[pos]
            h.row.icon.setImageDrawable(e.icon)
            h.row.name.text = e.label
            h.row.check.isChecked = e.pkg in selected
            h.row.root.setOnClickListener { h.row.check.toggle() }
            h.row.check.setOnCheckedChangeListener { _, c ->
                if (c) selected += e.pkg else selected -= e.pkg
            }
        }
    }
}
