package com.focusguard.pro.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.pro.data.PrefsManager
import com.focusguard.pro.data.UsageTracker
import com.focusguard.pro.ui.LockScreenActivity

class GuardAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private var lastCheckTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = PrefsManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized) prefs = PrefsManager(this)

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val now = System.currentTimeMillis()
        if (now - lastCheckTime < 350L) return
        lastCheckTime = now

        // 1. Anti-Tamper Guard: protect Settings / Uninstall / Accessibility pages
        if (prefs.isTamperGuardEnabled() && !prefs.isAdminSessionActive()) {
            if (isSettingsOrInstaller(pkg) && containsProtectedKeywords(rootInActiveWindow)) {
                launchLockOverlay(pkg, isTamperGuard = true)
                return
            }
        }

        // 2. Per-app Daily Timer Enforcement
        val limitMins = prefs.getAppLimitMinutes(pkg)
        if (limitMins > 0 && !prefs.isTemporarilyUnlocked(pkg)) {
            val usedSecs = UsageTracker.getTodayUsageSeconds(this, pkg)
            if (usedSecs >= limitMins * 60L) {
                launchLockOverlay(pkg, isTamperGuard = false)
            }
        }
    }

    private fun isSettingsOrInstaller(pkg: String): Boolean {
        return pkg == "com.android.settings" ||
            pkg.contains("packageinstaller") ||
            pkg.contains("permissioncontroller")
    }

    private fun containsProtectedKeywords(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val text = node.text?.toString()?.lowercase() ?: ""
        val desc = node.contentDescription?.toString()?.lowercase() ?: ""
        if (text.contains("focusguard") || desc.contains("focusguard") ||
            text.contains("device admin") || text.contains("uninstall") && text.contains("focus")
        ) {
            return true
        }
        for (i in 0 until node.childCount) {
            if (containsProtectedKeywords(node.getChild(i))) return true
        }
        return false
    }

    private fun launchLockOverlay(targetPkg: String, isTamperGuard: Boolean) {
        val intent = Intent(this, LockScreenActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(LockScreenActivity.EXTRA_PACKAGE_NAME, targetPkg)
            putExtra(LockScreenActivity.EXTRA_TAMPER_GUARD, isTamperGuard)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {}
}
