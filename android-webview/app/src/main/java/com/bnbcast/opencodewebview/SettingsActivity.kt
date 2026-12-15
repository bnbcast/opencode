package com.bnbcast.opencodewebview

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The password field must never appear in screenshots/Recents.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_settings)

        val urlField = findViewById<EditText>(R.id.server_url)
        val passwordField = findViewById<EditText>(R.id.server_password)
        urlField.setText(ServerConfig.serverUrl(this))
        passwordField.setText(ServerConfig.serverPassword(this))

        findViewById<Button>(R.id.save_button).setOnClickListener {
            save(urlField.text.toString().trim(), passwordField.text.toString().trim())
        }
    }

    private fun save(url: String, password: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(this, "Enter a URL starting with http:// or https://", Toast.LENGTH_LONG).show()
            return
        }
        if (url.startsWith("http://") && !isPrivateOrLocalHost(Uri.parse(url).host)) {
            AlertDialog.Builder(this)
                .setTitle("Unencrypted connection")
                .setMessage(
                    "This server URL uses plain HTTP to a non-private host. Your server password would be " +
                        "sent unencrypted. Use HTTPS, a VPN, or a tunnel unless this is only reachable on your LAN.",
                )
                .setPositiveButton("Connect anyway") { _, _ -> persist(url, password) }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }
        persist(url, password)
    }

    private fun persist(url: String, password: String) {
        ServerConfig.save(this, url, password)
        setResult(RESULT_OK)
        finish()
    }

    private fun isPrivateOrLocalHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        if (host.equals("localhost", ignoreCase = true)) return true
        if (host == "::1" || host == "[::1]") return true
        if (host.endsWith(".local", ignoreCase = true)) return true
        val parts = host.split(".")
        if (parts.size != 4) return false
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 4 || nums.any { it !in 0..255 }) return false
        if (nums[0] == 127 || nums[0] == 10) return true
        if (nums[0] == 192 && nums[1] == 168) return true
        if (nums[0] == 172 && nums[1] in 16..31) return true
        if (nums[0] == 169 && nums[1] == 254) return true
        return host == "::1"
    }
}
