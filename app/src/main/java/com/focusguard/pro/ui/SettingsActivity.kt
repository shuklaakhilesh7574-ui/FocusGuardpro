package com.focusguard.pro.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.focusguard.pro.data.PrefsManager
import com.focusguard.pro.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: PrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PrefsManager(this)
        binding.switchTamperGuard.isChecked = prefs.isTamperGuardEnabled()

        binding.switchTamperGuard.setOnCheckedChangeListener { _, isChecked ->
            prefs.setTamperGuardEnabled(isChecked)
        }

        binding.btnOpenPermissions.setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }

        binding.btnUnlockAdminWindow.setOnClickListener {
            prefs.grantAdminSession(120_000L)
            Toast.makeText(this, "Settings & Uninstall allowed for 2 minutes", Toast.LENGTH_LONG).show()
        }

        binding.btnChangePin.setOnClickListener { showChangePinDialog() }
    }

    private fun showChangePinDialog() {
        val input = EditText(this).apply {
            hint = "New Master PIN (4-6 digits)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val container = LinearLayout(this).apply {
            setPadding(48, 24, 48, 12)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Change Owner Master PIN")
            .setView(container)
            .setPositiveButton("Update") { _, _ ->
                val pin = input.text.toString().trim()
                if (pin.length >= 4) {
                    prefs.setOwnerPin(pin)
                    Toast.makeText(this, "Master PIN updated", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
