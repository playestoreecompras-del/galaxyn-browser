package com.galaxyn.browser

import android.app.DownloadManager
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    pendingPrompt: PendingExtensionPrompt?,
    showMenu: Boolean,
    showTabs: Boolean,
    showStore: Boolean,
    showBookmarks: Boolean,
    showHistory: Boolean,
    showDownloads: Boolean,
    showSettings: Boolean,
    onUpdateTab: (Long, (TabUiState) -> TabUiState) -> Unit,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onBookmarksChanged: (List<BookmarkItem>) -> Unit,
    onHistoryChanged: (List<HistoryItem>) -> Unit,
    onDownloadsChanged: (List<DownloadItem>) -> Unit,
    onSettingsChanged: (GalaxynSettings) -> Unit,
    onRefreshExtensions: () -> Unit,
    onClearPrompt: () -> Unit,
    onOpenFindBar: () -> Unit,
    onSetOverlay: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ui = Handler(Looper.getMainLooper())

    if (showMenu && activeTab != null && activeSession != null) {
        val isBookmarked = bookmarks.any { it.url == activeTab.url }
        ThreeDotsMenuOverlay(
            colors = colors,
            isHome = activeTab.isHome,
            isBookmarked = isBookmarked,
            isDesktopMode = activeTab.desktopMode,
            extensionCount = installedExtensions.size,
            onDismiss = { onSetOverlay("menu", false) },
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
            onNewTab = { onNewTab(false) },
            onNewIncognitoTab = { onNewTab(true) },
            onOpenBookmarks = { onSetOverlay("bookmarks", true) },
            onOpenHistory = { onSetOverlay("history", true) },
            onOpenDownloads = { onSetOverlay("downloads", true) },
            onOpenStore = { onRefreshExtensions(); onSetOverlay("store", true) },
            onOpenFindInPage = onOpenFindBar,
            onToggleDesktopMode = {
                val nextMode = !activeTab.desktopMode
                activeSession.settings.userAgentMode = if (nextMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                activeSession.settings.viewportMode = if (nextMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                onUpdateTab(activeTab.id) { it.copy(desktopMode = nextMode) }
                activeSession.reload()
            },
            onClearData = {
                runtime.storageController.clearData(StorageController.ClearFlags.ALL)
                onHistoryChanged(storage.clearHistory())
                Toast.makeText(context, "Historial, cookies y caché borrados", Toast.LENGTH_SHORT).show()
            },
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
            onClose = { onSetOverlay("store", false) },
            onInstallAddon = { addon ->
                Toast.makeText(context, "Descargando ${addon.name}...", Toast.LENGTH_SHORT).show()
                runtime.webExtensionController.install(addon.xpiUrl, null).then({ ext ->
                    ui.post {
                        Toast.makeText(context, "¡${ext?.metaData?.name ?: addon.name} instalada!", Toast.LENGTH_SHORT).show()
                        onRefreshExtensions()
                    }
                    GeckoResult.fromValue(Unit)
                }, { err ->
                    ui.post { Toast.makeText(context, "Error: ${err.message}", Toast.LENGTH_LONG).show() }
                    GeckoResult.fromValue(Unit)
                })
            },
            onUninstall = { ext ->
                runtime.webExtensionController.uninstall(ext).then({
                    ui.post { Toast.makeText(context, "Extensión eliminada", Toast.LENGTH_SHORT).show(); onRefreshExtensions() }
                    GeckoResult.fromValue(Unit)
                }, { _ -> GeckoResult.fromValue(Unit) })
            }
        )
    }

    AnimatedVisibility(visible = showBookmarks) {
        BookmarksOverlay(colors, bookmarks, { u -> onSetOverlay("bookmarks", false); onNavigate(u) }, { u -> onBookmarksChanged(storage.removeBookmark(u)) }) {
            onSetOverlay("bookmarks", false)
        }
    }

    AnimatedVisibility(visible = showHistory) {
        HistoryOverlay(colors, history, { u -> onSetOverlay("history", false); onNavigate(u) }, { onHistoryChanged(storage.clearHistory()) }) {
            onSetOverlay("history", false)
        }
    }

    AnimatedVisibility(visible = showDownloads) {
        DownloadsOverlay(colors, downloads, {
            try { context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) } catch (_: Exception) {}
        }, { onDownloadsChanged(storage.clearDownloads()) }) {
            onSetOverlay("downloads", false)
        }
    }

    AnimatedVisibility(visible = showSettings) {
        SettingsOverlay(colors, settings, { next ->
            onSettingsChanged(next); storage.saveSettings(next)
            GalaxynEngine.applyRuntimeSettings(runtime, sessions, next)
        }) {
            onSetOverlay("settings", false)
        }
    }

    pendingPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = {
                prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false))
                onClearPrompt()
            },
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
                Button(
                    onClick = { prompt.result.complete(WebExtension.PermissionPromptResponse(true, true, false)); onClearPrompt() },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue)
                ) { Text("Instalar", color = Color.White) }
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
