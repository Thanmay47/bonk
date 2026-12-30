package com.bonk.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.bonk.engine.ShortVideoRule

/** Why a page isn't showing. */
enum class Problem(val title: String, val detail: String) {
    OFFLINE("You're offline", "Check your connection, then try again."),
    FAILED("This page didn't load", "The site may be having trouble. Try again in a moment."),
    CRASHED("This page stopped working", "It may have run out of memory. Loading it again usually helps."),
    OUTDATED("Your web view is too old", "bonk needs a newer Android System WebView to take ads out. Update it in the Play Store."),
}

/** One web view and what the screen needs to know about it. */
class WebPage(
    private val activity: ComponentActivity,
    val site: Site,
    val shortVideos: ShortVideoRule,
    /** Called whenever the address changes, including moves within a page. */
    private val onMoved: () -> Unit,
) {
    /** Null after a crash, until the page is opened again. */
    var view by mutableStateOf<WebView?>(null)
        private set

    /** 0 to 100, or 100 when nothing is loading. */
    var progress by mutableIntStateOf(0)
        private set

    /** True once there is something to look at, so the first load can show more than a thin bar. */
    var shown by mutableStateOf(false)
        private set
    var problem by mutableStateOf<Problem?>(null)
        private set
    var canGoBack by mutableStateOf(false)
        private set

    /** The video player's own view while a video is full screen. */
    var fullScreen by mutableStateOf<View?>(null)
        private set

    /** Whether that video is wider than it is tall, so the screen can turn to fit it. */
    var wide by mutableStateOf(false)
        private set

    /** Google's sign-in address, while bonk explains that it may not work. */
    var signInAsked by mutableStateOf<String?>(null)

    /** Set by the screen, which can wait for the picker's answer. */
    var pickFiles: (types: List<String>, many: Boolean, (List<Uri>) -> Unit) -> Unit = { _, _, done -> done(emptyList()) }

    var address: String = site.home
        private set
    private var signInAllowed = false
    private var leaveFullScreen: WebChromeClient.CustomViewCallback? = null

    fun open(url: String) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            problem = Problem.OUTDATED
            return
        }
        address = url
        // The web view still holds its own error page, so keep that covered until the next page is in.
        if (problem != null) shown = false
        problem = null
        (view ?: create().also { view = it }).loadUrl(url)
    }

    /** Loads the page again, or tries again after a problem. */
    fun reload() {
        val current = view
        if (problem != null || current == null) open(address) else current.reload()
    }

    fun back() {
        when {
            fullScreen != null -> leaveFullScreen()
            else -> view?.goBack()
        }
    }

    fun signIn() {
        val url = signInAsked ?: return
        signInAsked = null
        signInAllowed = true
        open(url)
    }

    /** Leaving the screen stops the sound too. */
    fun sleep() {
        view?.onPause()
        CookieManager.getInstance().flush()
    }

    fun wake() {
        view?.onResume()
    }

    fun close() {
        leaveFullScreen()
        view?.let(::discard)
        view = null
    }

    private fun discard(web: WebView) {
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
    }

    private fun leaveFullScreen() {
        val leave = leaveFullScreen ?: return
        leaveFullScreen = null
        fullScreen = null
        wide = false
        leave.onCustomViewHidden()
    }

    // Both sites are built in the browser and show nothing without JavaScript. open() checks for the feature.
    @SuppressLint("SetJavaScriptEnabled", "RequiresFeature")
    private fun create(): WebView = WebView(activity).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        WebView.setWebContentsDebuggingEnabled(activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setGeolocationEnabled(false)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        WebViewCompat.addDocumentStartJavaScript(this, Filter.script(activity, site, shortVideos), site.origins)
        ServiceWorkerController.getInstance().apply {
            serviceWorkerWebSettings.allowFileAccess = false
            serviceWorkerWebSettings.allowContentAccess = false
            setServiceWorkerClient(object : ServiceWorkerClient() {
                override fun shouldInterceptRequest(request: WebResourceRequest) = refuseUnknown(request, Site.entries)
            })
        }
        webViewClient = Client()
        webChromeClient = Chrome()
    }

    /** Answers for hosts that aren't on the list, so the request never leaves the phone. */
    private fun refuseUnknown(request: WebResourceRequest, sites: List<Site>): WebResourceResponse? {
        val url = request.url.toString()
        if (sites.any { it.mayLoad(url) }) return null
        return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), "".byteInputStream())
    }

    /** Returns true when the page should not follow the link itself. */
    private fun follow(url: String, tapped: Boolean): Boolean {
        when (val to = site.destination(url)) {
            Destination.Here -> return false
            Destination.GoogleSignIn -> if (signInAllowed) return false else signInAsked = url
            // Pages may not open other apps on their own.
            is Destination.Other -> if (tapped) WebActivity.open(activity, to.site, to.url)
            is Destination.Browser -> if (tapped) openBrowser(to.url)
            // Without a word the site's "Open app" buttons would look broken.
            Destination.Nowhere -> if (tapped) Toast.makeText(activity, "bonk doesn't open the app from here", Toast.LENGTH_SHORT).show()
        }
        return true
    }

    private fun openBrowser(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, "No browser to open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (request.isForMainFrame) return follow(request.url.toString(), request.hasGesture())
            return !site.mayLoad(request.url.toString())
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val signIn = request.isForMainFrame && site.destination(request.url.toString()) == Destination.GoogleSignIn
            return if (signIn) null else refuseUnknown(request, listOf(site))
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            progress = 0
            problem = null
        }

        override fun onPageCommitVisible(view: WebView, url: String) {
            shown = true
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            canGoBack = view.canGoBack()
            if (site.destination(url) == Destination.Here) address = url
            onMoved()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            // Moving on before a page has loaded cancels it, which isn't a problem.
            if (!request.isForMainFrame || "ERR_ABORTED" in error.description) return
            problem = if (error.errorCode in OFFLINE_ERRORS) Problem.OFFLINE else Problem.FAILED
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (request.isForMainFrame && response.statusCode >= 500) problem = Problem.FAILED
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            if (error.url == view.url || view.url == null) problem = Problem.FAILED
        }

        /** Without this, a page that runs out of memory would take bonk and its accessibility service down with it. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            leaveFullScreen()
            this@WebPage.view = null
            discard(view)
            canGoBack = false
            shown = false
            problem = Problem.CRASHED
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress = newProgress
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            leaveFullScreen()
            leaveFullScreen = callback
            fullScreen = view
            // The site asks the browser to turn the screen, which web views can't do.
            this@WebPage.view?.evaluateJavascript(IS_WIDE) { wide = it == "true" }
        }

        override fun onHideCustomView() {
            wide = false
            leaveFullScreen = null
            fullScreen = null
        }

        override fun onShowFileChooser(view: WebView, done: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
            val types = params.acceptTypes.flatMap { it.split(',') }.map { it.trim() }.filter { '/' in it }
            pickFiles(types, params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) { files ->
                done.onReceiveValue(files.toTypedArray().ifEmpty { null })
            }
            return true
        }
    }

    private companion object {
        const val IS_WIDE = "(() => { const v = (document.fullscreenElement || document).querySelector('video'); return !!v && v.videoWidth > v.videoHeight })()"
        val OFFLINE_ERRORS = setOf(WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_TIMEOUT)
    }
}
