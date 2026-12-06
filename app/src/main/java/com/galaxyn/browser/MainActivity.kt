package com.galaxyn.browser

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import org.mozilla.geckoview.*

data class PendingExtensionPrompt(
    val name: String,
    val permissions: List<String>,
    val origins: List<String>,
    val result: GeckoResult<WebExtension.PermissionPromptResponse>
)

class MainActivity : ComponentActivity() {

    companion object {
        private var sharedRuntime: GeckoRuntime? = null
        private var builtInInstalled = false
        private const val CLEANER_ID = "searchcleaner@galaxyn.browser"
    }

    private lateinit var runtime: GeckoRuntime

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (sharedRuntime == null) {
            sharedRuntime = GeckoRuntime.create(applicationContext)
        }
        runtime = sharedRuntime!!

        if (!builtInInstalled) {
            builtInInstalled = true
            runtime.webExtensionController.installBuiltIn("resource://android/assets/galaxyn_search/")
        }

        setContent {
            GalaxynApp()
        }
    }

    @Composable
    private fun GalaxynApp() {
        val context = LocalContext.current
        val focusManager = LocalFocusManager.current
        val view = LocalView.current

        val tabs = remember { mutableStateListOf<TabUiState>() }
        val sessions = remember { mutableMapOf<Long, GeckoSession>() }
        var nextTabId by remember { mutableLongStateOf(1L) }
        var activeTabId by remember { mutableLongStateOf(0L) }

        var showTabs by remember { mutableStateOf(false) }
        var showStore by remember { mutableStateOf(false) }
        var installedExtensions by remember { mutableStateOf<List<WebExtension>>(emptyList()) }
        var pendingPrompt by remember { mutableStateOf<PendingExtensionPrompt?>(null) }

        fun updateTab(tabId: Long, transform: (TabUiState) -> TabUiState) {
            val idx = tabs.indexOfFirst { it.id == tabId }
            if (idx >= 0) tabs[idx] = transform(tabs[idx])
        }

        fun createNewTab(isIncognito: Boolean): Long {
            val id = nextTabId++
            val settings = GeckoSessionSettings.Builder()
                .usePrivateMode(isIncognito)
                .useTrackingProtection(true)
                .allowJavascript(true)
                .build()
            val geckoSession = GeckoSession(settings).apply { open(runtime) }

            geckoSession.navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    runOnUiThread {
                        if (!url.isNullOrBlank()) {
                            updateTab(id) {
                                if (it.isHome) it else it.copy(url = url, inputText = url)
                            }
                        }
                    }
                }

                override fun onCanGoBack(session: GeckoSession, canBack: Boolean) {
                    runOnUiThread { updateTab(id) { it.copy(canGoBack = canBack) } }
                }

                override fun onCanGoForward(session: GeckoSession, canForward: Boolean) {
                    runOnUiThread { updateTab(id) { it.copy(canGoForward = canForward) } }
                }

                override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                    runOnUiThread { geckoSession.load(GeckoSession.Loader().uri(uri)) }
                    return null
                }
            }

            geckoSession.progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    runOnUiThread { updateTab(id) { it.copy(isLoading = true, progress = 15) } }
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    runOnUiThread { updateTab(id) { it.copy(isLoading = false, progress = 100) } }
                }

                override fun onProgressChange(session: GeckoSession, p: Int) {
                    runOnUiThread { updateTab(id) { it.copy(progress = p) } }
                }

                override fun onSecurityChange(
                    session: GeckoSession,
                    securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
                ) {
                    runOnUiThread { updateTab(id) { it.copy(isSecure = securityInfo.isSecure) } }
                }
            }

            geckoSession.contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    runOnUiThread {
                        if (!title.isNullOrBlank()) updateTab(id) { it.copy(title = title) }
                    }
                }
            }

            sessions[id] = geckoSession
            tabs.add(TabUiState(id = id, isIncognito = isIncognito))
            activeTabId = id
            showTabs = false
            return id
        }

        fun closeTab(tabId: Long) {
            sessions.remove(tabId)?.close()
            val idx = tabs.indexOfFirst { it.id == tabId }
            if (idx >= 0) tabs.removeAt(idx)
            if (tabs.isEmpty()) {
                createNewTab(false)
            } else if (activeTabId == tabId) {
                activeTabId = tabs.last().id
            }
        }

        fun refreshInstalled() {
            runtime.webExtensionController.list().then({ list ->
                runOnUiThread {
                    installedExtensions = (list ?: emptyList()).filter { it.id != CLEANER_ID }
                }
                GeckoResult.fromValue(Unit)
            }, { _ -> GeckoResult.fromValue(Unit) })
        }

        val activeTab = tabs.firstOrNull { it.id == activeTabId }
        val activeSession = activeTab?.let { sessions[it.id] }
        val isIncognito = activeTab?.isIncognito == true
        val colors = if (isIncognito) IncognitoPalette else NormalPalette

        fun navigateTo(raw: String) {
            val tab = activeTab ?: return
            val sess = activeSession ?: return
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return
            val target = when {
                trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
                trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
                else -> "https://www.startpage.com/sp/search?query=${android.net.Uri.encode(trimmed)}"
            }
            updateTab(tab.id) { it.copy(isHome = false, url = target, inputText = target) }
            showStore = false
            showTabs = false
            focusManager.clearFocus()
            sess.load(GeckoSession.Loader().uri(target))
        }

        SideEffect {
            val ctrl = WindowCompat.getInsetsController(this@MainActivity.window, view)
            ctrl.isAppearanceLightStatusBars = !isIncognito
            ctrl.isAppearanceLightNavigationBars = !isIncognito
        }

        DisposableEffect(Unit) {
            if (tabs.isEmpty()) createNewTab(false)

            runtime.webExtensionController.promptDelegate = object : WebExtensionController.PromptDelegate {
                override fun onInstallPromptRequest(
                    extension: WebExtension,
                    permissions: Array<out String>,
                    origins: Array<out String>,
                    dataCollectionPermissions: Array<out String>
                ): GeckoResult<WebExtension.PermissionPromptResponse> {
                    val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                    runOnUiThread {
                        pendingPrompt = PendingExtensionPrompt(
                            name = extension.metaData.name ?: "Extensión",
                            permissions = permissions.toList(),
                            origins = origins.toList(),
                            result = result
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

            refreshInstalled()
            onDispose {
                sessions.values.forEach { it.close() }
                sessions.clear()
            }
        }

        BackHandler(enabled = showStore || showTabs || (activeTab != null && (!activeTab.isHome || activeTab.canGoBack))) {
            when {
                showStore -> showStore = false
                showTabs -> showTabs = false
                activeTab != null && activeTab.canGoBack && !activeTab.isHome -> activeSession?.goBack()
                activeTab != null && !activeTab.isHome -> updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") }
            }
        }

        MaterialTheme(
            colorScheme = if (isIncognito) {
                darkColorScheme(primary = colors.primaryBlue, background = colors.bg, surface = colors.surface)
            } else {
                lightColorScheme(primary = colors.primaryBlue, background = colors.bg, surface = colors.surface)
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .systemBarsPadding()
            ) {
                if (activeTab != null && activeSession != null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!activeTab.isHome && activeTab.isLoading && activeTab.progress in 1..99) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(colors.surface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(activeTab.progress / 100f)
                                        .fillMaxHeight()
                                        .background(colors.primaryBlue)
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx -> GeckoView(ctx).apply { setSession(activeSession) } },
                                update = { geckoView ->
                                    if (geckoView.session !== activeSession) {
                                        geckoView.releaseSession()
                                        geckoView.setSession(activeSession)
                                    }
                                }
                            )

                            if (activeTab.isHome) {
                                GalaxynHomeScreen(
                                    colors = colors,
                                    isIncognito = isIncognito,
                                    searchQuery = activeTab.inputText,
                                    onSearchChange = { txt -> updateTab(activeTab.id) { it.copy(inputText = txt) } },
                                    onSearchSubmit = { navigateTo(activeTab.inputText) },
                                    onQuickLink = { navigateTo(it) },
                                    onOpenStore = {
                                        refreshInstalled()
                                        showStore = true
                                    },
                                    installedCount = installedExtensions.size
                                )
                            }
                        }

                        BottomNavigationBar(
                            colors = colors,
                            tabCount = tabs.size,
                            tabState = activeTab,
                            extensionCount = installedExtensions.size,
                            onUrlChange = { txt -> updateTab(activeTab.id) { it.copy(inputText = txt) } },
                            onUrlSubmit = { navigateTo(activeTab.inputText) },
                            onBack = {
                                if (activeTab.canGoBack) activeSession.goBack()
                                else updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") }
                            },
                            onForward = { if (activeTab.canGoForward) activeSession.goForward() },
                            onHome = { updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") } },
                            onReload = {
                                if (!activeTab.isHome) {
                                    if (activeTab.isLoading) activeSession.stop() else activeSession.reload()
                                }
                            },
                            onOpenTabs = { showTabs = true },
                            onOpenStore = {
                                refreshInstalled()
                                showStore = true
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = showTabs) {
                    TabsOverlay(
                        colors = colors,
                        tabs = tabs,
                        activeTabId = activeTabId,
                        onSelectTab = { id ->
                            activeTabId = id
                            showTabs = false
                        },
                        onCloseTab = { id -> closeTab(id) },
                        onNewTab = { priv -> createNewTab(priv) },
                        onClose = { showTabs = false }
                    )
                }

                AnimatedVisibility(visible = showStore) {
                    GalaxynStoreOverlay(
                        colors = colors,
                        installedExtensions = installedExtensions,
                        onClose = { showStore = false },
                        onInstallAddon = { addon ->
                            Toast.makeText(context, "Descargando ${addon.name}...", Toast.LENGTH_SHORT).show()
                            runtime.webExtensionController.install(addon.xpiUrl, null).then({ ext ->
                                runOnUiThread {
                                    Toast.makeText(context, "¡${ext?.metaData?.name ?: addon.name} instalada!", Toast.LENGTH_SHORT).show()
                                    refreshInstalled()
                                }
                                GeckoResult.fromValue(Unit)
                            }, { err ->
                                runOnUiThread { Toast.makeText(context, "Error: ${err.message}", Toast.LENGTH_LONG).show() }
                                GeckoResult.fromValue(Unit)
                            })
                        },
                        onUninstall = { ext ->
                            runtime.webExtensionController.uninstall(ext).then({
                                runOnUiThread {
                                    Toast.makeText(context, "Extensión eliminada", Toast.LENGTH_SHORT).show()
                                    refreshInstalled()
                                }
                                GeckoResult.fromValue(Unit)
                            }, { _ -> GeckoResult.fromValue(Unit) })
                        }
                    )
                }

                pendingPrompt?.let { prompt ->
                    AlertDialog(
                        onDismissRequest = {
                            prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false))
                            pendingPrompt = null
                        },
                        containerColor = colors.surface,
                        title = { Text("¿Instalar ${prompt.name}?", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
                        text = {
                            Column {
                                Text("Esta extensión solicita permisos para funcionar en Galaxyn:", color = colors.textMuted, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                val perms = (prompt.permissions + prompt.origins).take(5)
                                if (perms.isEmpty()) {
                                    Text("• Sin permisos adicionales", color = colors.primaryBlue, fontSize = 12.sp)
                                } else {
                                    perms.forEach { p ->
                                        Text("• $p", color = colors.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    prompt.result.complete(WebExtension.PermissionPromptResponse(true, true, false))
                                    pendingPrompt = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue)
                            ) { Text("Instalar", color = Color.White) }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false))
                                pendingPrompt = null
                            }) { Text("Cancelar", color = colors.textMuted) }
                        }
                    )
                }
            }
        }
    }
}
// FIN_MAIN_ACTIVITY
