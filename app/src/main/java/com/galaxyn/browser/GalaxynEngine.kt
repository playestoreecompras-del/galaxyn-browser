package com.galaxyn.browser

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.webkit.URLUtil
import android.widget.Toast
import org.mozilla.geckoview.*
import java.io.File

internal data class PendingExtensionPrompt(
    val name: String,
    val permissions: List<String>,
    val origins: List<String>,
    val result: GeckoResult<WebExtension.PermissionPromptResponse>
)

internal object GalaxynEngine {
    const val CLEANER_ID = "searchcleaner@galaxyn.browser"
    private val mainHandler = Handler(Looper.getMainLooper())

    fun displayUrlOrQuery(url: String, currentShown: String = ""): String {
        val uri = Uri.parse(url)
        if (url.contains("startpage.com")) {
            uri.getQueryParameter("query")?.takeIf { it.isNotBlank() }?.let { return it }
            uri.getQueryParameter("q")?.takeIf { it.isNotBlank() }?.let { return it }
            if (currentShown.isNotBlank() && !currentShown.contains("startpage.com")) return currentShown
            return "Búsqueda en Galaxyn"
        }
        if (url.contains("mojeek.com/search")) {
            uri.getQueryParameter("q")?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return url
    }

    fun buildTargetAndShown(raw: String, engine: SearchEngineOption): Pair<String, String> {
        val trimmed = raw.trim()
        val isDirectUrl = trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            (trimmed.contains(".") && !trimmed.contains(" "))
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            isDirectUrl -> "https://$trimmed"
            else -> engine.queryTemplate + Uri.encode(trimmed)
        }
        val shown = if (isDirectUrl) target else trimmed
        return Pair(target, shown)
    }

    fun applyRuntimeSettings(runtime: GeckoRuntime, sessions: Map<Long, GeckoSession>, s: GalaxynSettings) {
        runtime.settings.allowInsecureConnections =
            if (s.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY else GeckoRuntimeSettings.ALLOW_ALL
        runtime.settings.preferredColorScheme =
            if (s.forceDarkWeb) GeckoRuntimeSettings.COLOR_SCHEME_DARK else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        sessions.values.forEach { it.settings.useTrackingProtection = s.trackingProtection }
    }

    fun createSession(
        context: Context,
        runtime: GeckoRuntime,
        tabId: Long,
        isIncognito: Boolean,
        trackingProtection: Boolean,
        updateTab: (Long, (TabUiState) -> TabUiState) -> Unit,
        onRecordHistory: (Long, String) -> Unit,
        onUpdateHistoryTitle: (Long, String) -> Unit,
        onFullScreenChanged: (Boolean) -> Unit,
        onDownloadStarted: (Long, String, String) -> Unit
    ): GeckoSession {
        val sessionSettings = GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .useTrackingProtection(trackingProtection)
            .allowJavascript(true)
            .build()
        val geckoSession = GeckoSession(sessionSettings).apply { open(runtime) }

        geckoSession.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession, url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean
            ) {
                mainHandler.post {
                    if (!url.isNullOrBlank()) {
                        updateTab(tabId) {
                            if (it.isHome) it else it.copy(url = url, inputText = displayUrlOrQuery(url, it.inputText))
                        }
                        if (!isIncognito) onRecordHistory(tabId, url)
                    }
                }
            }

            override fun onLoadRequest(session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny> {
                val u = request.uri
                if (u.startsWith("tel:") || u.startsWith("mailto:") || u.startsWith("geo:") || u.startsWith("whatsapp:")) {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                    return GeckoResult.deny()
                }
                return GeckoResult.allow()
            }

            override fun onCanGoBack(session: GeckoSession, canBack: Boolean) {
                mainHandler.post { updateTab(tabId) { it.copy(canGoBack = canBack) } }
            }

            override fun onCanGoForward(session: GeckoSession, canForward: Boolean) {
                mainHandler.post { updateTab(tabId) { it.copy(canGoForward = canForward) } }
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                mainHandler.post { geckoSession.load(GeckoSession.Loader().uri(uri)) }
                return null
            }
        }

        geckoSession.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) { mainHandler.post { updateTab(tabId) { it.copy(isLoading = true, progress = 15) } } }
            override fun onPageStop(session: GeckoSession, success: Boolean) { mainHandler.post { updateTab(tabId) { it.copy(isLoading = false, progress = 100) } } }
            override fun onProgressChange(session: GeckoSession, p: Int) { mainHandler.post { updateTab(tabId) { it.copy(progress = p) } } }
            override fun onSecurityChange(session: GeckoSession, info: GeckoSession.ProgressDelegate.SecurityInformation) {
                mainHandler.post { updateTab(tabId) { it.copy(isSecure = info.isSecure) } }
            }
        }

        geckoSession.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                mainHandler.post {
                    if (!title.isNullOrBlank()) {
                        val clean = if (title.contains("Startpage", ignoreCase = true)) "Búsqueda en Galaxyn" else title
                        updateTab(tabId) { it.copy(title = clean) }
                        if (!isIncognito) onUpdateHistoryTitle(tabId, clean)
                    }
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                mainHandler.post { onFullScreenChanged(fullScreen) }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                mainHandler.post {
                    try {
                        val fileName = URLUtil.guessFileName(response.uri, response.headers["Content-Disposition"], response.headers["Content-Type"])
                        val req = DownloadManager.Request(Uri.parse(response.uri))
                            .setTitle(fileName).setDescription("Descargando con Galaxyn")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        onDownloadStarted(dm.enqueue(req), fileName, response.uri)
                        Toast.makeText(context, "Descargando $fileName...", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, "No se pudo iniciar la descarga", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        return geckoSession
    }

    fun attachExtensionAction(
        ext: WebExtension,
        session: GeckoSession?,
        onActionReady: (String, WebExtension.Action) -> Unit,
        onOpenPopup: (String, GeckoSession) -> Unit
    ) {
        val delegate = object : WebExtension.ActionDelegate {
            override fun onBrowserAction(extension: WebExtension, s: GeckoSession?, action: WebExtension.Action) {
                mainHandler.post { onActionReady(extension.id, action) }
            }
            override fun onPageAction(extension: WebExtension, s: GeckoSession?, action: WebExtension.Action) {
                mainHandler.post { onActionReady(extension.id, action) }
            }
            override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession> {
                val popupSession = GeckoSession()
                mainHandler.post { onOpenPopup(extension.metaData.name ?: "Extensión", popupSession) }
                return GeckoResult.fromValue(popupSession)
            }
        }
        ext.setActionDelegate(delegate)
        session?.webExtensionController?.setActionDelegate(ext, delegate)
    }

    fun installFromLocalUri(context: Context, runtime: GeckoRuntime, uri: Uri, onDone: () -> Unit) {
        try {
            val tmp = File(context.cacheDir, "ext_${System.currentTimeMillis()}.xpi")
            context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            runtime.webExtensionController.install("file://${tmp.absolutePath}", WebExtensionController.INSTALLATION_METHOD_FROM_FILE).then({ ext ->
                mainHandler.post {
                    Toast.makeText(context, "¡${ext?.metaData?.name ?: "Extensión"} instalada!", Toast.LENGTH_SHORT).show()
                    onDone()
                }
                GeckoResult.fromValue(Unit)
            }, { _ ->
                mainHandler.post {
                    Toast.makeText(context, "No se pudo instalar: el archivo requiere firma válida (.xpi)", Toast.LENGTH_LONG).show()
                }
                GeckoResult.fromValue(Unit)
            })
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo leer el archivo seleccionado", Toast.LENGTH_SHORT).show()
        }
    }

    fun setupExtensionPrompt(runtime: GeckoRuntime, onPrompt: (PendingExtensionPrompt) -> Unit) {
        runtime.webExtensionController.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension, permissions: Array<out String>, origins: Array<out String>, dataCollectionPermissions: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                mainHandler.post {
                    onPrompt(PendingExtensionPrompt(extension.metaData.name ?: "Extensión", permissions.toList(), origins.toList(), result))
                }
                return result
            }
            override fun onUpdatePrompt(
                currentlyInstalled: WebExtension, newPermissions: Array<out String>, newOrigins: Array<out String>, newDataCollectionPermissions: Array<out String>
            ): GeckoResult<AllowOrDeny> = GeckoResult.allow()
        }
    }

    fun refreshExtensions(runtime: GeckoRuntime, onLoaded: (List<WebExtension>) -> Unit) {
        runtime.webExtensionController.list().then({ list ->
            mainHandler.post { onLoaded((list ?: emptyList()).filter { it.id != CLEANER_ID }) }
            GeckoResult.fromValue(Unit)
        }, { _ -> GeckoResult.fromValue(Unit) })
    }
}
// FIN_GALAXYN_ENGINE
