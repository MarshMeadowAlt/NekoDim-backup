package dev.nekomo.nekodim

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dev.nekomo.nekodim.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding

    private val swatchColors = intArrayOf(
        0xFF000000.toInt(), 0xFF212121.toInt(), 0xFF3E2723.toInt(),
        0xFF1A237E.toInt(), 0xFF4A148C.toInt(), 0xFF1B5E20.toInt()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        Prefs.init(this)

        b.enableSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.enabled = checked
            push(if (checked) DimService.ACTION_ON else DimService.ACTION_OFF)
        }

        b.levelSlider.addOnChangeListener { _, v, fromUser ->
            if (fromUser) {
                Prefs.level = v.toInt()
                b.levelValue.text = "${v.toInt()}%"
                push(DimService.ACTION_SET_LEVEL, v.toInt())
            }
        }

        buildSwatches()

        b.brightnessSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.dimBrightness = checked
            b.brightnessFloor.isEnabled = checked
            refresh()
        }
        b.brightnessFloor.addOnChangeListener { _, v, fromUser ->
            if (fromUser) { Prefs.brightnessFloor = v.toInt(); refresh() }
        }

        b.autoLightSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.autoLight = checked; refresh()
        }
        b.proximitySwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.proximityPause = checked; refresh()
        }

        b.scheduleSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.scheduleEnabled = checked
            ScheduleManager.reschedule(this)
            updateScheduleButtons()
        }
        b.startTime.setOnClickListener { pickTime(true) }
        b.endTime.setOnClickListener { pickTime(false) }

        b.perAppSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked && !AppProfileMonitor.hasUsageAccess(this)) {
                b.perAppSwitch.isChecked = false
                startActivity(AppProfileMonitor.requestIntent())
                Toast.makeText(this, R.string.grant_usage_access, Toast.LENGTH_LONG).show()
            } else {
                Prefs.perAppEnabled = checked
                b.manageApps.isEnabled = checked
                refresh()
            }
        }
        b.manageApps.setOnClickListener {
            startActivity(Intent(this, AppListActivity::class.java))
        }

        // Permission rows
        b.permOverlay.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        b.permSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
        }
        b.permUsage.setOnClickListener { startActivity(AppProfileMonitor.requestIntent()) }
        b.permAlarm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }
        b.permNotif.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncUi()
    }

    private fun syncUi() {
        b.enableSwitch.isChecked = Prefs.enabled
        b.levelSlider.value = Prefs.level.toFloat()
        b.levelValue.text = "${Prefs.level}%"
        b.brightnessSwitch.isChecked = Prefs.dimBrightness
        b.brightnessFloor.isEnabled = Prefs.dimBrightness
        b.brightnessFloor.value = Prefs.brightnessFloor.toFloat()
        b.autoLightSwitch.isChecked = Prefs.autoLight
        b.proximitySwitch.isChecked = Prefs.proximityPause
        b.scheduleSwitch.isChecked = Prefs.scheduleEnabled
        b.perAppSwitch.isChecked = Prefs.perAppEnabled
        b.manageApps.isEnabled = Prefs.perAppEnabled
        updateScheduleButtons()
        updateSwatchSelection()
        updatePermStates()
    }

    private fun buildSwatches() {
        b.colorSwatches.removeAllViews()
        val size = (44 * resources.displayMetrics.density).toInt()
        val margin = (8 * resources.displayMetrics.density).toInt()
        swatchColors.forEach { color ->
            val d = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((2 * resources.displayMetrics.density).toInt(),
                    ContextCompat.getColor(this@MainActivity, R.color.swatch_stroke))
            }
            val v = View(this)
            v.background = d
            v.isFocusable = true
            v.tag = color
            v.setOnClickListener {
                Prefs.color = color
                updateSwatchSelection()
                refresh()
            }
            val lp = android.widget.LinearLayout.LayoutParams(size, size)
            lp.setMargins(margin, margin, margin, margin)
            b.colorSwatches.addView(v, lp)
        }
    }

    private fun updateSwatchSelection() {
        for (i in 0 until b.colorSwatches.childCount) {
            val v = b.colorSwatches.getChildAt(i)
            v.alpha = if (v.tag == Prefs.color) 1f else 0.45f
        }
    }

    private fun pickTime(start: Boolean) {
        val cur = if (start) Prefs.scheduleStart else Prefs.scheduleEnd
        TimePickerDialog(this, { _, h, m ->
            val mins = h * 60 + m
            if (start) Prefs.scheduleStart = mins else Prefs.scheduleEnd = mins
            ScheduleManager.reschedule(this)
            updateScheduleButtons()
        }, cur / 60, cur % 60, true).show()
    }

    private fun updateScheduleButtons() {
        b.startTime.isEnabled = Prefs.scheduleEnabled
        b.endTime.isEnabled = Prefs.scheduleEnabled
        b.startTime.text = getString(R.string.time_start, fmt(Prefs.scheduleStart))
        b.endTime.text = getString(R.string.time_end, fmt(Prefs.scheduleEnd))
    }

    private fun fmt(mins: Int) = "%02d:%02d".format(mins / 60, mins % 60)

    private fun updatePermStates() {
        setPermState(b.permOverlay, b.permOverlayStatus, Settings.canDrawOverlays(this))
        setPermState(b.permSettings, b.permSettingsStatus, Settings.System.canWrite(this))
        setPermState(b.permUsage, b.permUsageStatus, AppProfileMonitor.hasUsageAccess(this))
        val alarmOk = Build.VERSION.SDK_INT < 31 ||
            getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        setPermState(b.permAlarm, b.permAlarmStatus, alarmOk)
        val notifOk = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        setPermState(b.permNotif, b.permNotifStatus, notifOk)
    }

    private fun setPermState(row: View, status: android.widget.TextView, granted: Boolean) {
        status.text = getString(if (granted) R.string.granted else R.string.missing)
        status.setTextColor(ContextCompat.getColor(this,
            if (granted) R.color.ok else R.color.warn))
        row.alpha = if (granted) 0.55f else 1f
    }

    private fun push(action: String, level: Int? = null) {
        if (level == null) return DimService.safeStart(this, action)
        val i = DimService.command(this, action).putExtra(DimService.EXTRA_LEVEL, level)
        runCatching {
            if (DimService.notificationsAllowed(this)) {
                ContextCompat.startForegroundService(this, i)
            } else {
                startService(i)
            }
        }
    }

    private fun refresh() = push(DimService.ACTION_REFRESH)
}
