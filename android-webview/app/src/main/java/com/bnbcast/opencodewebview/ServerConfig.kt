package com.bnbcast.opencodewebview

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

/** Local-only storage for the self-hosted server address. Nothing leaves the device except to that server. */
object ServerConfig {
    private const val PREFS = "server_config"
    private const val KEY_URL = "server_url"
    private const val KEY_PASSWORD = "server_password"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun serverUrl(context: Context): String = prefs(context).getString(KEY_URL, "") ?: ""

    fun serverPassword(context: Context): String = prefs(context).getString(KEY_PASSWORD, "") ?: ""

    fun save(context: Context, url: String, password: String) {
        prefs(context).edit()
            .putString(KEY_URL, url.trim())
            .putString(KEY_PASSWORD, password)
            .apply()
    }

    fun isConfigured(context: Context): Boolean = serverUrl(context).isNotBlank()

    /** HTTP Basic credential the OpenCode server expects: user `opencode`, password = server password. */
    fun basicAuthHeader(context: Context): String? {
        val password = serverPassword(context)
        if (password.isEmpty()) return null
        val token = Base64.encodeToString("opencode:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Basic $token"
    }
}
