package com.galaxyn.browser

import android.app.DownloadManager
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.mozilla.geckoview.*

@Composable
internal fun GalaxynAllOverlays(
    colors: GalaxynPalette,
    runtime: GeckoRuntime,
    storage: GalaxynStorage,
    activeTab: TabUiState?,
    activeSession: GeckoSession?,
    tabs: List<TabUiState>,
    sessions: Map<Long, GeckoSession>,
    activeTabId: Long,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    downloads: List<DownloadItem>,
    settings: GalaxynSettings,
    installedExtensions: List<WebExtension>,
    zipExtensions: List<ZipExtensionItem>,
    extensionActions: Map<String, WebExtension.Action>,
    popupExtension: Pair<String, GeckoSession>?,
    pendingPrompt: PendingExtensionPrompt?,
    showMenu: Boolean,
    showTabs: Boolean,
    showStore: Boolean,
    showBookmarks: Boolean,
    showHistory: Boolean,
    showClearData: Boolean,
    showDownloads: Boolean,
    showSettings: Boolean,
    onUpdateTab: (Long, (TabUiState) -> TabUiState) -> Unit,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onCloseAllTabs: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onBookmarksChanged: (List<BookmarkItem>) -> Unit,
    onHistoryChanged: (List<HistoryItem>) -> Unit,
    onDownloadsChanged: (List<DownloadItem>) -> Unit,
    onSettingsChanged: (GalaxynSettings) -> Unit,
    onRefreshExtensions: () -> Unit,
    onPickLocalExtension: () -> Unit,
    onOpenPopupSession: (String, GeckoSession) -> Unit,
    onClosePopup: () -> Unit,
    onUninstallZip: (ZipExtensionItem) -> Unit,
    onClearPrompt: () -> Unit,
    onOpenFindBar: () -> Unit,
    onSetOverlay: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ui = Handler(Looper.getMainLooper())

    if (showMenu && activeTab != null && activeSession != null) {
        val isBookmarked = bookmarks.any { it.url == activeTab.url }
        ThreeDotsMenuOverlay(
            colors = colors, isHome = activeTab.isHome, isBookmarked = isBookmarked, isDesktopMode = activeTab.desktopMode,
            extensionCount = installedExtensions.size + zipExtensions.size, onDismiss = { onSetOverlay("menu", false) },
            onToggleBookmark = {
                if (!activeTab.isHome && activeTab.url.isNotBlank()) {
                    onBookmarksChanged(storage.toggleBookmark(activeTab.url, activeTab.title))
                    Toast.makeText(context, if (isBookmarked) "Quitado de marcadores" else "Guardado en marcadores", Toast.LENGTH_SHORT).show()
                }
            },
            onReload = { if (!activeTab.isHome) activeSession.reload() },
            onShare = {
                if (!activeTab.isHome && activeTab.url.isNotBlank()) {
                    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, activeTab.url) }
                    context.startActivity(Intent.createChooser(i, "Compartir enlace"))
                }
            },
            onNewTab = { onNewTab(false) }, onNewIncognitoTab = { onNewTab(true) },
            onOpenBookmarks = { onSetOverlay("bookmarks", true) }, onOpenHistory = { onSetOverlay("history", true) },
            onOpenDownloads = { onSetOverlay("downloads", true) }, onOpenStore = { onRefreshExtensions(); onSetOverlay("store", true) },
            onOpenFindInPage = onOpenFindBar,
            onToggleDesktopMode = {
                val nextMode = !activeTab.desktopMode
                activeSession.settings.userAgentMode = if (nextMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                activeSession.settings.viewportMode = if (nextMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                onUpdateTab(activeTab.id) { it.copy(desktopMode = nextMode) }
                activeSession.reload()
            },
            onClearData = { onSetOverlay("cleardata", true) },
            onOpenSettings = { onSetOverlay("settings", true) }
        )
    }

    AnimatedVisibility(visible = showTabs) {
        TabsOverlay(colors, tabs, activeTabId, onSelectTab, onCloseTab, onNewTab) { onSetOverlay("tabs", false) }
    }

    AnimatedVisibility(visible = showStore) {
        GalaxynStoreOverlay(
            colors = colors,
            installedExtensions = installedExtensions,
            zipExtensions = zipExtensions,
            onClose = { onSetOverlay("store", false) },
            onInstallAddon = { addon ->
                Toast.makeText(context, "Descargando ${addon.name}...", Toast.LENGTH_SHORT).show()
                runtime.webExtensionController.install(addon.xpiUrl, null).then({ ext ->
                    ui.post { Toast.makeText(context, "¡${ext?.metaData?.name ?: addon.name} instalada!", Toast.LENGTH_SHORT).show(); onRefreshExtensions() }
                    GeckoResult.fromValue(Unit)
                }, { err ->
                    ui.post { Toast.makeText(context, "Error: ${err.message}", Toast.LENGTH_LONG).show() }
                    GeckoResult.fromValue(Unit)
                })
            },
            onOpenExtension = { ext ->
                val action = extensionActions[ext.id]
                val optUrl = ext.metaData.optionsPageUrl
                if (action != null) {
                    onSetOverlay("store", false)
                    ui.postDelayed({ action.click() }, 90)
                } else if (!optUrl.isNullOrBlank()) {
                    val pop = GeckoSession().apply {
                        open(runtime)
                        load(GeckoSession.Loader().uri(optUrl))
                    }
                    onSetOverlay("store", false)
                    onOpenPopupSession(ext.metaData.name ?: "Extensión", pop)
                } else {
                    Toast.makeText(context, "Esta extensión actúa en segundo plano (sin ventana emergente)", Toast.LENGTH_SHORT).show()
                }
            },
            onOpenZipExtension = { zipExt ->
                if (zipExt.popupPath.isBlank()) {
                    Toast.makeText(context, "Esta extensión ZIP actúa automáticamente en las páginas", Toast.LENGTH_SHORT).show()
                } else {
                    val url = ZipPopupServer.startForExtension(zipExt, activeTab?.url ?: "", activeTab?.title ?: "")
                    val pop = GeckoSession().apply {
                        open(runtime)
                        load(GeckoSession.Loader().uri(url))
                    }
                    onSetOverlay("store", false)
                    onOpenPopupSession(zipExt.name, pop)
                }
            },
            onPickLocalFile = onPickLocalExtension,
            onUninstall = { ext ->
                runtime.webExtensionController.uninstall(ext).then({
                    ui.post { Toast.makeText(context, "Extensión eliminada", Toast.LENGTH_SHORT).show(); onRefreshExtensions() }
                    GeckoResult.fromValue(Unit)
                }, { _ -> GeckoResult.fromValue(Unit) })
            },
            onUninstallZip = onUninstallZip
        )
    }

    AnimatedVisibility(visible = showBookmarks) {
        BookmarksOverlay(colors, bookmarks, { u -> onSetOverlay("bookmarks", false); onNavigate(u) }, { u -> onBookmarksChanged(storage.removeBookmark(u)) }) {
            onSetOverlay("bookmarks", false)
        }
    }

    AnimatedVisibility(visible = showHistory) {
        HistoryOverlay(
            colors = colors, history = history,
            onOpenUrl = { u -> onSetOverlay("history", false); onNavigate(u) },
            onDeleteItem = { item -> onHistoryChanged(storage.removeHistoryItem(item.url, item.timestamp)) },
            onOpenClearData = { onSetOverlay("history", false); onSetOverlay("cleardata", true) },
            onClose = { onSetOverlay("history", false) }
        )
    }

    AnimatedVisibility(visible = showClearData) {
        ClearBrowsingDataOverlay(
            colors = colors, historyCount = history.size, tabCount = tabs.size,
            onConfirmClear = { periodMillis, chkHist, chkCookies, chkCache, chkTabs, chkForms, chkSiteSettings ->
                if (chkHist) onHistoryChanged(storage.clearHistoryPeriod(periodMillis))
                var flags = 0L
                if (chkCookies) flags = flags or StorageController.ClearFlags.SITE_DATA
                if (chkCache) flags = flags or StorageController.ClearFlags.ALL_CACHES
                if (chkForms) flags = flags or StorageController.ClearFlags.AUTH_SESSIONS
                if (chkSiteSettings) flags = flags or StorageController.ClearFlags.SITE_SETTINGS
                if (flags != 0L) runtime.storageController.clearData(flags)
                if (chkTabs) onCloseAllTabs()
                Toast.makeText(context, "Datos seleccionados borrados", Toast.LENGTH_SHORT).show()
                onSetOverlay("cleardata", false)
            },
            onClose = { onSetOverlay("cleardata", false) }
        )
    }

    AnimatedVisibility(visible = showDownloads) {
        DownloadsOverlay(colors, downloads, {
            try { context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) } catch (_: Exception) {}
        }, { onDownloadsChanged(storage.clearDownloads()) }) { onSetOverlay("downloads", false) }
    }

    AnimatedVisibility(visible = showSettings) {
        SettingsOverlay(colors, settings, { next ->
            onSettingsChanged(next); storage.saveSettings(next); GalaxynEngine.applyRuntimeSettings(runtime, sessions, next)
        }) { onSetOverlay("settings", false) }
    }

    popupExtension?.let { (extTitle, popupSession) ->
        Dialog(onDismissRequest = onClosePopup, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(22.dp), color = colors.bg, border = BorderStroke(1.5.dp, colors.border),
                modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.76f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(extTitle, color = colors.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClosePopup) { Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = colors.textPrimary) }
                    }
                    HorizontalDivider(color = colors.border.copy(alpha = 0.35f))
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = { ctx ->
                            popupSession.contentDelegate = object : GeckoSession.ContentDelegate {
                                override fun onCloseRequest(session: GeckoSession) { ui.post { onClosePopup() } }
                            }
                            if (!popupSession.isOpen) popupSession.open(runtime)
                            GeckoView(ctx).apply { setSession(popupSession) }
                        }
                    )
                }
            }
        }
    }

    pendingPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false)); onClearPrompt() },
            containerColor = colors.surface,
            title = { Text("¿Instalar ${prompt.name}?", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Esta extensión solicita permisos para funcionar en Galaxyn:", color = colors.textMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    val perms = (prompt.permissions + prompt.origins).take(5)
                    if (perms.isEmpty()) Text("• Sin permisos adicionales", color = colors.primaryBlue, fontSize = 12.sp)
                    else perms.forEach { p -> Text("• $p", color = colors.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            },
            confirmButton = {
                Button(onClick = { prompt.result.complete(WebExtension.PermissionPromptResponse(true, true, false)); onClearPrompt() }, colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue)) {
                    Text("Instalar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false)); onClearPrompt() }) {
                    Text("Cancelar", color = colors.textMuted)
                }
            }
        )
    }
}
// FIN_GALAXYN_OVERLAYS
