package com.focusguard.pro.ui

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.focusguard.pro.R
import com.focusguard.pro.data.PrefsManager
import com.focusguard.pro.data.UsageTracker
import com.focusguard.pro.databinding.ActivityMainBinding
import com.focusguard.pro.service.MonitorService
import com.focusguard.pro.utils.PermissionHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefsManager
    private lateinit var adapter: AppAdapter
    private var allApps: List<AppItem> = emptyList()
    private var currentFilter = 0 // 0=All, 1=Timed, 2=Locked

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PrefsManager(this)
        adapter = AppAdapter(emptyList()) { app -> showSetTimerDialog(app) }

        binding.rvApps.layoutManager = LinearLayoutManager(this)
        binding.rvApps.adapter = adapter

        binding.btnFixPermissions.setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.etSearchApps.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipTimed -> 1
                R.id.chipLocked -> 2
                else -> 0
            }
            applyFilter()
        }

        startMonitorService()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionBanner()
        loadApps()
    }

    private fun startMonitorService() {
        val intent = Intent(this, MonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun updatePermissionBanner() {
        val ready = PermissionHelper.areCorePermissionsGranted(this)
        binding.cardPermissionWarning.visibility = if (ready) View.GONE else View.VISIBLE
        if (ready) {
            binding.tvStatusBadge.text = "PROTECTED"
            binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_pill_emerald)
            binding.tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
        } else {
            binding.tvStatusBadge.text = "SETUP NEEDED"
            binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_pill_amber)
            binding.tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_amber))
        }
    }

    private fun loadApps() {
        val pm = packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(launchIntent, PackageManager.MATCH_ALL)
        val usageMap = if (PermissionHelper.hasUsageAccess(this)) {
            UsageTracker.getAllTodayUsageSeconds(this)
        } else {
            emptyMap()
        }

        val items = resolveInfos
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != packageName }
            .map { appInfo ->
                val pkg = appInfo.packageName
                val name = pm.getApplicationLabel(appInfo).toString()
                val icon = pm.getApplicationIcon(appInfo)
                val usedSecs = usageMap[pkg] ?: 0L
                val limitMins = prefs.getAppLimitMinutes(pkg)
                val locked = limitMins > 0 && usedSecs >= limitMins * 60L && !prefs.isTemporarilyUnlocked(pkg)
                AppItem(pkg, name, icon, usedSecs, limitMins, locked)
            }
            .sortedWith(compareByDescending<AppItem> { it.limitMinutes > 0 }.thenByDescending { it.usedSecondsToday })

        allApps = items
        val timedCount = items.count { it.limitMinutes > 0 }
        val totalSecs = usageMap.values.sum()
        binding.tvSubtitleStats.text = "$timedCount timed apps • ${UsageTracker.formatDuration(totalSecs)} screen time today"
        applyFilter()
    }

    private fun applyFilter() {
        val query = binding.etSearchApps.text?.toString()?.trim()?.lowercase() ?: ""
        val filtered = allApps.filter { app ->
            val matchesQuery = query.isEmpty() || app.appName.lowercase().contains(query)
            val matchesChip = when (currentFilter) {
                1 -> app.limitMinutes > 0
                2 -> app.isLockedNow
                else -> true
            }
            matchesQuery && matchesChip
        }
        adapter.updateList(filtered)
    }

    private fun showSetTimerDialog(app: AppItem) {
        val options = arrayOf("10 Minutes", "15 Minutes", "30 Minutes", "45 Minutes", "1 Hour", "2 Hours", "Custom Minutes...", "Remove Timer")
        val values = intArrayOf(10, 15, 30, 45, 60, 120, -1, 0)

        AlertDialog.Builder(this)
            .setTitle("Daily Timer: ${app.appName}")
            .setItems(options) { _, which ->
                val valMin = values[which]
                if (valMin == -1) {
                    showCustomMinutesDialog(app)
                } else {
                    prefs.setAppLimitMinutes(app.packageName, valMin)
                    val msg = if (valMin == 0) "Timer removed for ${app.appName}" else "${app.appName} limited to $valMin min/day"
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    loadApps()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCustomMinutesDialog(app: AppItem) {
        val input = EditText(this).apply {
            hint = "Enter minutes (e.g. 25)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            if (app.limitMinutes > 0) setText(app.limitMinutes.toString())
        }
        val container = LinearLayout(this).apply {
            setPadding(48, 24, 48, 12)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Custom Daily Limit (Minutes)")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val mins = input.text.toString().toIntOrNull() ?: 0
                if (mins > 0) {
                    prefs.setAppLimitMinutes(app.packageName, mins)
                    Toast.makeText(this, "${app.appName} set to $mins min/day", Toast.LENGTH_SHORT).show()
                    loadApps()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
