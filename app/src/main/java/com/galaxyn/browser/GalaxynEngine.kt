package com.galaxyn.browser

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import android.widget.Toast
import org.mozilla.geckoview.*

data class PendingExtensionPrompt(
    val name: String,
    val permissions: List<String>,
    val origins: List<String>,
    val result: GeckoResult<WebExtension.PermissionPromptResponse>
)

internal fun displayUrlOrQuery(url: String): String {
    val uri = Uri.parse(url)
    if (url.contains("startpage.com/sp/search")) {
        uri.getQueryParameter("query")?.takeIf { it.isNotBlank() }?.let { return it }
    }
    if (url.contains("mojeek.com/search")) {
        uri.getQueryParameter("q")?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return url
}

internal fun applyGalaxynRuntimeSettings(
    runtime: GeckoRuntime,
    sessions: Map<Long, GeckoSession>,
    s: GalaxynSettings
) {
    runtime.settings.allowInsecureConnections =
        if (s.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY else GeckoRuntimeSettings.ALLOW_ALL
    runtime.settings.preferredColorScheme =
        if (s.forceDarkWeb) GeckoRuntimeSettings.COLOR_SCHEME_DARK else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
    sessions.values.forEach { it.settings.useTrackingProtection = s.trackingProtection }
}

internal fun attachSessionDelegates(
    context: Context,
    storage: GalaxynStorage,
    tabId: Long,
    isIncognito: Boolean,
    geckoSession: GeckoSession,
    runUi: (() -> Unit) -> Unit,
    updateTab: (Long, (TabUiState) -> TabUiState) -> Unit,
    getTabTitle: (Long) -> String,
    onHistoryUpdated: (List<HistoryItem>) -> Unit,
    onDownloadsUpdated: (List<DownloadItem>) -> Unit,
    onFullScreenChanged: (Boolean) -> Unit,
    onOpenExternalUri: (Uri) -> Unit
) {
    geckoSession.navigationDelegate = object : GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean
        ) {
            runUi {
                if (!url.isNullOrBlank()) {
                    val shown = displayUrlOrQuery(url)
                    updateTab(tabId) {
                        if (it.isHome) it else it.copy(url = url, inputText = shown)
                    }
                    if (!isIncognito) {
                        onHistoryUpdated(storage.addHistory(url, getTabTitle(tabId)))
                    }
                }
            }
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny> {
            val u = request.uri
            if (u.startsWith("tel:") || u.startsWith("mailto:") || u.startsWith("geo:") || u.startsWith("whatsapp:")) {
                onOpenExternalUri(Uri.parse(u))
                return GeckoResult.deny()
            }
            return GeckoResult.allow()
        }

        override fun onCanGoBack(session: GeckoSession, canBack: Boolean) {
            runUi { updateTab(tabId) { it.copy(canGoBack = canBack) } }
        }

        override fun onCanGoForward(session: GeckoSession, canForward: Boolean) {
            runUi { updateTab(tabId) { it.copy(canGoForward = canForward) } }
        }

        override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
            runUi { geckoSession.load(GeckoSession.Loader().uri(uri)) }
            return null
        }
    }

    geckoSession.progressDelegate = object : GeckoSession.ProgressDelegate {
        override fun onPageStart(session: GeckoSession, url: String) {
            runUi { updateTab(tabId) { it.copy(isLoading = true, progress = 15) } }
        }
        override fun onPageStop(session: GeckoSession, success: Boolean) {
            runUi { updateTab(tabId) { it.copy(isLoading = false, progress = 100) } }
        }
        override fun onProgressChange(session: GeckoSession, p: Int) {
            runUi { updateTab(tabId) { it.copy(progress = p) } }
        }
        override fun onSecurityChange(session: GeckoSession, info: GeckoSession.ProgressDelegate.SecurityInformation) {
            runUi { updateTab(tabId) { it.copy(isSecure = info.isSecure) } }
        }
    }

    geckoSession.contentDelegate = object : GeckoSession.ContentDelegate {
        override fun onTitleChange(session: GeckoSession, title: String?) {
            runUi {
                if (!title.isNullOrBlank()) updateTab(tabId) { it.copy(title = title) }
            }
        }

        override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            runUi { onFullScreenChanged(fullScreen) }
        }

        override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
            runUi {
                try {
                    val fileName = URLUtil.guessFileName(
                        response.uri,
                        response.headers["Content-Disposition"],
                        response.headers["Content-Type"]
                    )
                    val req = DownloadManager.Request(Uri.parse(response.uri))
                        .setTitle(fileName)
                        .setDescription("Descargando con Galaxyn")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    val dlId = dm.enqueue(req)
                    onDownloadsUpdated(storage.addDownload(dlId, fileName, response.uri))
                    Toast.makeText(context, "Descargando $fileName...", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(context, "No se pudo iniciar la descarga", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

internal fun attachExtensionPromptDelegate(
    runtime: GeckoRuntime,
    runUi: (() -> Unit) -> Unit,
    onPrompt: (PendingExtensionPrompt) -> Unit
) {
    runtime.webExtensionController.promptDelegate = object : WebExtensionController.PromptDelegate {
        override fun onInstallPromptRequest(
            extension: WebExtension,
            permissions: Array<out String>,
            origins: Array<out String>,
            dataCollectionPermissions: Array<out String>
        ): GeckoResult<WebExtension.PermissionPromptResponse> {
            val result = GeckoResult<WebExtension.PermissionPromptResponse>()
            runUi {
                onPrompt(
                    PendingExtensionPrompt(
                        name = extension.metaData.name ?: "Extensión",
                        permissions = permissions.toList(),
                        origins = origins.toList(),
                        result = result
                    )
                )
            }
            return result
        }

        override fun onUpdatePrompt(
            currentlyInstalled: WebExtension,
            newPermissions: Array<out String>,
            newOrigins: Array<out String>,
            newDataCollectionPermissions: Array<out String>
        ): GeckoResult<AllowOrDeny> = GeckoResult.allow()
    }
}

internal fun refreshGalaxynExtensions(
    runtime: GeckoRuntime,
    cleanerId: String,
    runUi: (() -> Unit) -> Unit,
    onResult: (List<WebExtension>) -> Unit
) {
    runtime.webExtensionController.list().then({ list ->
        runUi { onResult((list ?: emptyList()).filter { it.id != cleanerId }) }
        GeckoResult.fromValue(Unit)
    }, { _ -> GeckoResult.fromValue(Unit) })
}
// FIN_GALAXYN_ENGINE
