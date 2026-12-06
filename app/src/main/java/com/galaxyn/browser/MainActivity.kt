package com.galaxyn.browser

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import org.mozilla.geckoview.*
import java.util.Locale

class MainActivity : ComponentActivity() {

    companion object {
        private var sharedRuntime: GeckoRuntime? = null
        private var builtInInstalled = false
    }

    private lateinit var runtime: GeckoRuntime
    private var incomingExternalUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (sharedRuntime == null) sharedRuntime = GeckoRuntime.create(applicationContext)
        runtime = sharedRuntime!!

        if (!builtInInstalled) {
            builtInInstalled = true
            GalaxynEngine.initBuiltInBridge(applicationContext, runtime)
        }
        incomingExternalUrl = intent?.dataString
        setContent { GalaxynApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incomingExternalUrl = intent.dataString
    }

    @Composable
    private fun GalaxynApp() {
        val context = LocalContext.current
        val focusManager = LocalFocusManager.current
        val view = LocalView.current
        val storage = remember { GalaxynStorage(context.applicationContext) }

        var settings by remember { mutableStateOf(storage.loadSettings()) }
        var bookmarks by remember { mutableStateOf(storage.loadBookmarks()) }
        var history by remember { mutableStateOf(storage.loadHistory()) }
        var downloads by remember { mutableStateOf(storage.loadDownloads()) }

        val tabs = remember { mutableStateListOf<TabUiState>() }
        val sessions = remember { mutableMapOf<Long, GeckoSession>() }
        var nextTabId by remember { mutableLongStateOf(1L) }
        var activeTabId by remember { mutableLongStateOf(0L) }

        var showMenu by remember { mutableStateOf(false) }
        var showTabs by remember { mutableStateOf(false) }
        var showStore by remember { mutableStateOf(false) }
        var showBookmarks by remember { mutableStateOf(false) }
        var showHistory by remember { mutableStateOf(false) }
        var showClearData by remember { mutableStateOf(false) }
        var showDownloads by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var showFindBar by remember { mutableStateOf(false) }
        var findQuery by remember { mutableStateOf("") }
        var isFullScreen by remember { mutableStateOf(false) }

        var installedExtensions by remember { mutableStateOf<List<WebExtension>>(emptyList()) }
        var zipExtensions by remember { mutableStateOf(GalaxynZipStore.loadAll(context)) }
        val extensionActions = remember { mutableStateMapOf<String, WebExtension.Action>() }
        var popupExtension by remember { mutableStateOf<Pair<String, GeckoSession>?>(null) }
        var pendingPrompt by remember { mutableStateOf<PendingExtensionPrompt?>(null) }

        fun updateTab(tabId: Long, transform: (TabUiState) -> TabUiState) {
            val idx = tabs.indexOfFirst { it.id == tabId }
            if (idx >= 0) tabs[idx] = transform(tabs[idx])
        }

        fun bindAllExtensionActions(targetSession: GeckoSession?) {
            installedExtensions.forEach { ext ->
                GalaxynEngine.attachExtensionAction(
                    ext = ext, session = targetSession,
                    onActionReady = { id, act -> extensionActions[id] = act },
                    onOpenPopup = { title, popSess -> popupExtension = Pair(title, popSess) }
                )
            }
        }

        fun refreshInstalled() {
            zipExtensions = GalaxynZipStore.loadAll(context)
            GalaxynEngine.refreshExtensions(runtime) { list ->
                installedExtensions = list
                val curr = tabs.firstOrNull { it.id == activeTabId }?.let { sessions[it.id] }
                list.forEach { ext ->
                    GalaxynEngine.attachExtensionAction(
                        ext = ext, session = curr,
                        onActionReady = { id, act -> extensionActions[id] = act },
                        onOpenPopup = { title, popSess -> popupExtension = Pair(title, popSess) }
                    )
                }
            }
        }

        fun createNewTab(isIncognito: Boolean) {
            val id = nextTabId++
            val geckoSession = GalaxynEngine.createSession(
                context = context.applicationContext, runtime = runtime, tabId = id, isIncognito = isIncognito,
                trackingProtection = settings.trackingProtection, updateTab = ::updateTab,
                onRecordHistory = { tid, u ->
                    val titleNow = tabs.firstOrNull { it.id == tid }?.title ?: u
                    history = storage.addHistory(u, titleNow)
                },
                onUpdateHistoryTitle = { tid, cleanTitle ->
                    val urlNow = tabs.firstOrNull { it.id == tid }?.url ?: ""
                    if (urlNow.isNotBlank()) history = storage.updateHistoryTitle(urlNow, cleanTitle)
                },
                onFullScreenChanged = { isFullScreen = it },
                onDownloadStarted = { dlId, name, u -> downloads = storage.addDownload(dlId, name, u) }
            )
            sessions[id] = geckoSession
            tabs.add(TabUiState(id = id, isIncognito = isIncognito))
            activeTabId = id
            showTabs = false
            bindAllExtensionActions(geckoSession)
        }

        fun closeTab(tabId: Long) {
            sessions.remove(tabId)?.close()
            val idx = tabs.indexOfFirst { it.id == tabId }
            if (idx >= 0) tabs.removeAt(idx)
            if (tabs.isEmpty()) createNewTab(false)
            else if (activeTabId == tabId) activeTabId = tabs.last().id
        }

        fun closeAllTabs() {
            sessions.values.forEach { it.close() }
            sessions.clear()
            tabs.clear()
            createNewTab(false)
        }

        fun closeCurrentPopup() {
            ZipPopupServer.stop()
            popupExtension?.second?.close()
            popupExtension = null
        }

        val activeTab = tabs.firstOrNull { it.id == activeTabId }
        val activeSession = activeTab?.let { sessions[it.id] }
        val isIncognito = activeTab?.isIncognito == true
        val colors = if (isIncognito) IncognitoPalette else NormalPalette

        fun navigateTo(raw: String) {
            val tab = activeTab ?: return
            val sess = activeSession ?: return
            if (raw.isBlank()) return
            val (target, shown) = GalaxynEngine.buildTargetAndShown(raw, storage.currentSearchEngine(settings))
            updateTab(tab.id) { it.copy(isHome = false, url = target, inputText = shown) }
            showMenu = false; showTabs = false; showBookmarks = false; showHistory = false
            focusManager.clearFocus()
            sess.load(GeckoSession.Loader().uri(target))
        }

        val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == Activity.RESULT_OK) {
                res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { if (it.isNotBlank()) navigateTo(it) }
            }
        }

        val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) GalaxynEngine.installFromLocalUri(context, runtime, uri) { refreshInstalled() }
        }

        fun launchVoiceSearch() {
            try {
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                voiceLauncher.launch(i)
            } catch (_: Exception) {
                Toast.makeText(context, "Búsqueda por voz no disponible", Toast.LENGTH_SHORT).show()
            }
        }

        LaunchedEffect(incomingExternalUrl, activeTabId) {
            val extUrl = incomingExternalUrl
            if (!extUrl.isNullOrBlank() && activeTab != null) {
                incomingExternalUrl = null; navigateTo(extUrl)
            }
        }

        SideEffect {
            val ctrl = WindowCompat.getInsetsController(this@MainActivity.window, view)
            ctrl.isAppearanceLightStatusBars = !isIncognito
            ctrl.isAppearanceLightNavigationBars = !isIncognito
        }

        DisposableEffect(Unit) {
            GalaxynEngine.applyRuntimeSettings(runtime, sessions, settings)
            if (tabs.isEmpty()) createNewTab(false)
            GalaxynEngine.setupExtensionPrompt(runtime) { pendingPrompt = it }
            refreshInstalled()
            onDispose { ZipPopupServer.stop(); sessions.values.forEach { it.close() }; sessions.clear() }
        }

        val anyOverlay = showMenu || showTabs || showStore || showBookmarks || showHistory || showClearData || showDownloads || showSettings || showFindBar || popupExtension != null
        BackHandler(enabled = anyOverlay || isFullScreen || (activeTab != null && (!activeTab.isHome || activeTab.canGoBack))) {
            when {
                popupExtension != null -> closeCurrentPopup()
                isFullScreen -> isFullScreen = false
                showMenu -> showMenu = false
                showFindBar -> { showFindBar = false; findQuery = ""; activeSession?.finder?.clear() }
                showClearData -> showClearData = false
                showStore -> showStore = false
                showTabs -> showTabs = false
                showBookmarks -> showBookmarks = false
                showHistory -> showHistory = false
                showDownloads -> showDownloads = false
                showSettings -> showSettings = false
                activeTab != null && activeTab.canGoBack && !activeTab.isHome -> activeSession?.goBack()
                activeTab != null && !activeTab.isHome -> updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") }
            }
        }

        MaterialTheme(
            colorScheme = if (isIncognito) darkColorScheme(primary = colors.primaryBlue, background = colors.bg, surface = colors.surface)
            else lightColorScheme(primary = colors.primaryBlue, background = colors.bg, surface = colors.surface)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(colors.bg).systemBarsPadding()) {
                if (activeTab != null && activeSession != null) {
                    val isSearchPage = activeTab.url.contains("startpage.com")
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!isFullScreen && !activeTab.isHome && isSearchPage) GalaxynSearchHeader(colors)
                        if (!isFullScreen && !activeTab.isHome && !isSearchPage) {
                            TopAddressBar(
                                colors = colors, tabState = activeTab,
                                onUrlChange = { txt -> updateTab(activeTab.id) { it.copy(inputText = txt) } },
                                onUrlSubmit = { navigateTo(activeTab.inputText) },
                                onVoiceSearch = { launchVoiceSearch() },
                                onReload = { if (activeTab.isLoading) activeSession.stop() else activeSession.reload() }
                            )
                        }
                        if (!isFullScreen && showFindBar) {
                            FindInPageBar(
                                colors = colors, query = findQuery,
                                onQueryChange = { q -> findQuery = q; if (q.isBlank()) activeSession.finder.clear() else activeSession.finder.find(q, 0) },
                                onPrev = { if (findQuery.isNotBlank()) activeSession.finder.find(findQuery, GeckoSession.FINDER_FIND_BACKWARDS) },
                                onNext = { if (findQuery.isNotBlank()) activeSession.finder.find(findQuery, 0) },
                                onClose = { showFindBar = false; findQuery = ""; activeSession.finder.clear() }
                            )
                        }
                        if (!activeTab.isHome && activeTab.isLoading && activeTab.progress in 1..99) {
                            Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(colors.surface)) {
                                Box(modifier = Modifier.fillMaxWidth(activeTab.progress / 100f).fillMaxHeight().background(colors.primaryBlue))
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx -> GeckoView(ctx).apply { setSession(activeSession) } },
                                update = { gv -> if (gv.session !== activeSession) { gv.releaseSession(); gv.setSession(activeSession) } }
                            )
                            if (activeTab.isHome) {
                                GalaxynHomeScreen(
                                    colors = colors, isIncognito = isIncognito, searchQuery = activeTab.inputText,
                                    onSearchChange = { txt -> updateTab(activeTab.id) { it.copy(inputText = txt) } },
                                    onSearchSubmit = { navigateTo(activeTab.inputText) },
                                    onVoiceSearch = { launchVoiceSearch() },
                                    onQuickLink = { navigateTo(it) },
                                    onOpenStore = { refreshInstalled(); showStore = true },
                                    installedCount = installedExtensions.size + zipExtensions.size
                                )
                            }
                        }

                        if (!isFullScreen) {
                            BottomActionButtonsBar(
                                colors = colors, tabCount = tabs.size, tabState = activeTab,
                                onBack = { if (activeTab.canGoBack) activeSession.goBack() else updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") } },
                                onForward = { if (activeTab.canGoForward) activeSession.goForward() },
                                onHome = { updateTab(activeTab.id) { it.copy(isHome = true, inputText = "") } },
                                onOpenTabs = { showTabs = true },
                                onOpenMenu = { refreshInstalled(); showMenu = true }
                            )
                        }
                    }
                }

                GalaxynAllOverlays(
                    colors = colors, runtime = runtime, storage = storage, activeTab = activeTab, activeSession = activeSession,
                    tabs = tabs, sessions = sessions, activeTabId = activeTabId, bookmarks = bookmarks, history = history,
                    downloads = downloads, settings = settings, installedExtensions = installedExtensions,
                    zipExtensions = zipExtensions, extensionActions = extensionActions, popupExtension = popupExtension,
                    pendingPrompt = pendingPrompt, showMenu = showMenu, showTabs = showTabs, showStore = showStore,
                    showBookmarks = showBookmarks, showHistory = showHistory, showClearData = showClearData,
                    showDownloads = showDownloads, showSettings = showSettings,
                    onUpdateTab = ::updateTab, onSelectTab = { id -> activeTabId = id; showTabs = false; bindAllExtensionActions(sessions[id]) },
                    onCloseTab = ::closeTab, onCloseAllTabs = ::closeAllTabs, onNewTab = ::createNewTab, onNavigate = ::navigateTo,
                    onBookmarksChanged = { bookmarks = it }, onHistoryChanged = { history = it },
                    onDownloadsChanged = { downloads = it }, onSettingsChanged = { settings = it },
                    onRefreshExtensions = ::refreshInstalled,
                    onPickLocalExtension = { filePickerLauncher.launch(arrayOf("*/*")) },
                    onOpenPopupSession = { title, pop -> popupExtension = Pair(title, pop) },
                    onClosePopup = ::closeCurrentPopup,
                    onUninstallZip = { z -> zipExtensions = GalaxynZipStore.removeZip(context, z.id); Toast.makeText(context, "Extensión eliminada", Toast.LENGTH_SHORT).show() },
                    onClearPrompt = { pendingPrompt = null },
                    onOpenFindBar = { showFindBar = true },
                    onSetOverlay = { key, value ->
                        when (key) {
                            "menu" -> showMenu = value; "tabs" -> showTabs = value; "store" -> showStore = value
                            "bookmarks" -> showBookmarks = value; "history" -> showHistory = value
                            "cleardata" -> showClearData = value; "downloads" -> showDownloads = value; "settings" -> showSettings = value
                        }
                    }
                )
            }
        }
    }
}
// FIN_MAIN_ACTIVITY
