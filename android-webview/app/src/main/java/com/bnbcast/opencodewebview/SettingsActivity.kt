package com.bnbcast.opencodewebview

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val urlField = findViewById<EditText>(R.id.server_url)
        val passwordField = findViewById<EditText>(R.id.server_password)
        urlField.setText(ServerConfig.serverUrl(this))
        passwordField.setText(ServerConfig.serverPassword(this))

        findViewById<Button>(R.id.save_button).setOnClickListener {
            val url = urlField.text.toString().trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                Toast.makeText(this, "Enter a URL starting with http:// or https://", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            ServerConfig.save(this, url, passwordField.text.toString())
            setResult(RESULT_OK)
            finish()
        }
    }
}
