package com.focusguard.pro.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.focusguard.pro.data.PrefsManager
import com.focusguard.pro.data.UsageTracker
import com.focusguard.pro.databinding.ActivityLockScreenBinding

class LockScreenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLockScreenBinding
    private lateinit var prefs: PrefsManager
    private var targetPackage = ""
    private var isTamperGuard = false

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_TAMPER_GUARD = "extra_tamper"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLockScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PrefsManager(this)
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        isTamperGuard = intent.getBooleanExtra(EXTRA_TAMPER_GUARD, false)

        if (isTamperGuard) {
            binding.tvLockBadge.text = "TAMPER PROTECTION"
            binding.tvLockTitle.text = "Protected Settings"
            binding.tvLockSubtitle.text = "Only the Owner Master PIN can modify or uninstall FocusGuard Pro."
        } else {
            try {
                val appInfo = packageManager.getApplicationInfo(targetPackage, 0)
                val appName = packageManager.getApplicationLabel(appInfo).toString()
                binding.ivLockedAppIcon.setImageDrawable(packageManager.getApplicationIcon(appInfo))
                binding.tvLockTitle.text = "$appName Locked"
                val limit = prefs.getAppLimitMinutes(targetPackage)
                val used = UsageTracker.formatDuration(UsageTracker.getTodayUsageSeconds(this, targetPackage))
                binding.tvLockSubtitle.text = "Used $used of your ${limit}m daily limit.
Only the Owner can unlock this app."
            } catch (_: Exception) {
                binding.tvLockTitle.text = "App Locked"
            }
        }

        binding.btnGoHome.setOnClickListener { goHome() }
        binding.btnOwnerUnlock.setOnClickListener { showOwnerPinDialog() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    private fun showOwnerPinDialog() {
        val input = EditText(this).apply {
            hint = "Enter Owner Master PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val container = LinearLayout(this).apply {
            setPadding(48, 24, 48, 12)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Owner Verification")
            .setView(container)
            .setPositiveButton("Verify") { _, _ ->
                val pin = input.text.toString().trim()
                if (prefs.verifyPin(pin)) {
                    if (isTamperGuard) {
                        prefs.grantAdminSession(120_000L)
                        Toast.makeText(this, "Settings unlocked for 2 minutes", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        showUnlockDurationDialog()
                    }
                } else {
                    Toast.makeText(this, "Wrong Master PIN!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showUnlockDurationDialog() {
        val options = arrayOf("+15 Minutes Extra", "+30 Minutes Extra", "Unlock for Today", "Remove App Timer")
        AlertDialog.Builder(this)
            .setTitle("Owner Unlock Options")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> prefs.grantExtraTimeMillis(targetPackage, 15 * 60_000L)
                    1 -> prefs.grantExtraTimeMillis(targetPackage, 30 * 60_000L)
                    2 -> prefs.grantExtraTimeMillis(targetPackage, 12 * 3600_000L)
                    3 -> prefs.setAppLimitMinutes(targetPackage, 0)
                }
                Toast.makeText(this, "Unlocked by Owner", Toast.LENGTH_SHORT).show()
                finish()
            }
            .show()
    }
}
