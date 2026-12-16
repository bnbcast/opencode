package com.bnbcast.opencodewebview

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowInsets
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

/**
 * Thin WebView wrapper around the web UI served by a self-hosted OpenCode server.
 *
 * Privacy contract: this app contains no analytics, crash reporting, ads, or
 * third-party SDKs. Its only network peer is the server URL the user enters.
 * Certificate errors are never ignored.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var capabilityWarnedForUrl: String? = null

    companion object {
        private const val REQUEST_FILE_CHOOSER = 1001
        private const val REQUEST_SETTINGS = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        webView = findViewById(R.id.webview)
        configureWebView()
        applyWindowInsets()

        if (!ServerConfig.isConfigured(this)) {
            openSettings()
        } else {
            loadServer()
        }
    }

    private fun applyWindowInsets() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        webView.setOnApplyWindowInsetsListener { view: View, insets: WindowInsets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        webView.requestApplyInsets()
    }

    /** True only when [other] has the same scheme, host, and effective port as the configured server. */
    private fun sameOrigin(other: Uri): Boolean {
        val server = Uri.parse(ServerConfig.serverUrl(this)) ?: return false
        if (!server.scheme.equals(other.scheme, ignoreCase = true)) return false
        if (!server.host.equals(other.host, ignoreCase = true)) return false
        return effectivePort(server) == effectivePort(other)
    }

    private fun effectivePort(uri: Uri): Int {
        if (uri.port != -1) return uri.port
        return if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80
    }

    private fun configureWebView() {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            loadWithOverviewMode = true
            useWideViewPort = true
            // allowFileAccess/allowContentAccess default to false at targetSdk 35;
            // content access is re-enabled below only for the file picker results
            // via the chooser intent's URI grants.
            allowContentAccess = true
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Keep navigation inside the self-hosted server. Anything else
                // (docs, external links) goes to the user's browser.
                if (sameOrigin(request.url)) return false
                openExternally(request.url)
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                if (url == null || url == capabilityWarnedForUrl) return
                // The web bundle needs JSPI (WebAssembly.Suspending). On devices
                // with a frozen System WebView this is a dead end worth surfacing.
                view.evaluateJavascript(
                    "(typeof WebAssembly !== 'undefined' && typeof WebAssembly.Suspending === 'function') ? 'ok' : 'missing'"
                ) { result ->
                    if (result != null && result.contains("missing") && capabilityWarnedForUrl != url) {
                        capabilityWarnedForUrl = url
                        showWebViewUpdateDialog()
                    }
                }
            }

            @Suppress("DEPRECATION")
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    // Stay on the page: a server restart or transient DNS failure
                    // should not dump the user on the settings form. The action-bar
                    // menu (always visible with this theme) leads to Settings.
                    Toast.makeText(
                        this@MainActivity,
                        "Could not load the server: ${error.description}. Use the menu to check server settings.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = fileChooserParams?.acceptTypes?.firstOrNull { it.isNotBlank() } ?: "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                }
                return try {
                    startActivityForResult(intent, REQUEST_FILE_CHOOSER)
                    true
                } catch (e: ActivityNotFoundException) {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            handleDownload(url, userAgent, contentDisposition, mimetype)
        })
    }

    private fun handleDownload(url: String, userAgent: String, contentDisposition: String, mimetype: String?) {
        val uri = Uri.parse(url)
        when (uri.scheme?.lowercase()) {
            "http", "https" -> {
                val manager = getSystemService(DownloadManager::class.java) ?: return
                val fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimetype)
                val request = DownloadManager.Request(uri).apply {
                    setTitle(fileName)
                    setMimeType(mimetype)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    userAgent?.let { addRequestHeader("User-Agent", it) }
                    CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                    // Credentials only ever go to the configured server origin.
                    if (sameOrigin(uri)) {
                        ServerConfig.basicAuthHeader(this@MainActivity)?.let { addRequestHeader("Authorization", it) }
                    }
                }
                try {
                    manager.enqueue(request)
                    Toast.makeText(this, "Downloading $fileName", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            "blob" -> Toast.makeText(
                this,
                "This download type can't be saved from the app wrapper — open the page in a browser to save it.",
                Toast.LENGTH_LONG,
            ).show()
            else -> Toast.makeText(this, "Unsupported download link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openExternally(url: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showWebViewUpdateDialog() {
        val pkg = WebView.getCurrentWebViewPackage()?.packageName
        AlertDialog.Builder(this)
            .setTitle("WebView is too old")
            .setMessage(
                "This device's System WebView does not support the technology the OpenCode web UI needs. " +
                    "Updating WebView (usually via the Play Store) should fix it.",
            )
            .setPositiveButton("Update WebView") { _, _ ->
                if (pkg != null) {
                    openExternally(Uri.parse("market://details?id=$pkg"))
                } else {
                    openExternally(Uri.parse("market://details?id=com.google.android.webview"))
                }
            }
            .setNegativeButton("Dismiss", null)
            .show()
    }

    private fun loadServer() {
        var url = ServerConfig.serverUrl(this)
        if (url.isBlank()) return
        // The boot script strips `auth_token` from the URL, stores the session
        // token, and uses it for every fetch/SSE/WebSocket-ticket call — unlike
        // a loadUrl header, which a reload would drop.
        ServerConfig.authToken(this)?.let { token ->
            url = Uri.parse(url).buildUpon().appendQueryParameter("auth_token", token).build().toString()
        }
        val headers = mutableMapOf<String, String>()
        ServerConfig.basicAuthHeader(this)?.let { headers["Authorization"] = it }
        webView.loadUrl(url, headers)
    }

    private fun openSettings() {
        startActivityForResult(Intent(this, SettingsActivity::class.java), REQUEST_SETTINGS)
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menu?.add(0, 1, 0, R.string.menu_settings)
        menu?.add(0, 2, 0, R.string.menu_reload)
        menu?.add(0, 3, 0, R.string.menu_open_external)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        1 -> { openSettings(); true }
        2 -> { loadServer(); true }
        3 -> {
            val url = ServerConfig.serverUrl(this)
            if (url.isNotBlank()) openExternally(Uri.parse(url))
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_FILE_CHOOSER -> {
                val results = WebChromeClient.FileChooserParams.parseResult(resultCode, data)
                filePathCallback?.onReceiveValue(results)
                filePathCallback = null
            }
            REQUEST_SETTINGS -> if (ServerConfig.isConfigured(this)) {
                // The previous server's cookies/tokens must not survive a switch.
                CookieManager.getInstance().removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
                webView.clearHistory()
                webView.clearCache(true)
                capabilityWarnedForUrl = null
                loadServer()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::webView.isInitialized) webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Kept for simple back-key history navigation on pre-33 devices")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
