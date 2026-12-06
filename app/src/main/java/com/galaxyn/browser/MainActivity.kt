package com.galaxyn.browser

import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.*
import java.net.URL
import java.util.Locale

private val SpaceBg = Color(0xFF131223)
private val GlassCard = Color(0xFF1E1C38)
private val GlassBorder = Color(0xFF33305C)
private val GalaxyPurple = Color(0xFF9353F6)
private val GalaxyBlue = Color(0xFF457BF7)
private val CometCyan = Color(0xFF2CE2F2)
private val TextWhite = Color(0xFFFFFFFF)
private val TextMuted = Color(0xFFA6A4C2)

data class PendingExtensionPrompt(
    val name: String,
    val permissions: List<String>,
    val origins: List<String>,
    val result: GeckoResult<WebExtension.PermissionPromptResponse>
)

class MainActivity : ComponentActivity() {

    companion object {
        private var sharedRuntime: GeckoRuntime? = null
    }

    private lateinit var runtime: GeckoRuntime
    private lateinit var session: GeckoSession

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (sharedRuntime == null) {
            sharedRuntime = GeckoRuntime.create(applicationContext)
        }
        runtime = sharedRuntime!!

        session = GeckoSession().apply {
            settings.useTrackingProtection = true
            settings.allowJavascript = true
            open(runtime)
        }

        setContent {
            GalaxynApp()
        }
    }

    @Composable
    private fun GalaxynApp() {
        val context = LocalContext.current
        val focusManager = LocalFocusManager.current

        var isHome by remember { mutableStateOf(true) }
        var showStore by remember { mutableStateOf(false) }
        var currentUrl by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("") }
        var pageTitle by remember { mutableStateOf("Galaxyn") }
        var progress by remember { mutableIntStateOf(0) }
        var isLoading by remember { mutableStateOf(false) }
        var canGoBack by remember { mutableStateOf(false) }
        var canGoForward by remember { mutableStateOf(false) }
        var isSecure by remember { mutableStateOf(true) }

        var installedExtensions by remember { mutableStateOf<List<WebExtension>>(emptyList()) }
        var pendingPrompt by remember { mutableStateOf<PendingExtensionPrompt?>(null) }

        fun refreshInstalled() {
            runtime.webExtensionController.list().then({ list ->
                runOnUiThread { installedExtensions = list ?: emptyList() }
                null
            }, { _ -> null })
        }

        fun navigateTo(raw: String) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return
            val target = when {
                trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
                trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
                else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
            }
            isHome = false
            showStore = false
            urlInput = target
            focusManager.clearFocus()
            session.load(GeckoSession.Loader().uri(target))
        }

        DisposableEffect(Unit) {
            session.navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    runOnUiThread {
                        if (!url.isNullOrBlank()) {
                            currentUrl = url
                            if (!isHome) urlInput = url
                        }
                    }
                }

                override fun onCanGoBack(session: GeckoSession, canBack: Boolean) {
                    runOnUiThread { canGoBack = canBack }
                }

                override fun onCanGoForward(session: GeckoSession, canForward: Boolean) {
                    runOnUiThread { canGoForward = canForward }
                }

                override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                    runOnUiThread {
                        session.load(GeckoSession.Loader().uri(uri))
                    }
                    return null
                }
            }

            session.progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    runOnUiThread {
                        isLoading = true
                        progress = 15
                    }
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    runOnUiThread {
                        isLoading = false
                        progress = 100
                    }
                }

                override fun onProgressChange(session: GeckoSession, p: Int) {
                    runOnUiThread { progress = p }
                }

                override fun onSecurityChange(
                    session: GeckoSession,
                    securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
                ) {
                    runOnUiThread { isSecure = securityInfo.isSecure }
                }
            }

            session.contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    runOnUiThread {
                        if (!title.isNullOrBlank()) pageTitle = title
                    }
                }
            }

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
                ): GeckoResult<AllowOrDeny> {
                    return GeckoResult.allow()
                }
            }

            refreshInstalled()
            onDispose { }
        }

        BackHandler(enabled = showStore || !isHome || canGoBack) {
            when {
                showStore -> showStore = false
                canGoBack && !isHome -> session.goBack()
                !isHome -> {
                    isHome = true
                    urlInput = ""
                }
            }
        }

        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = GalaxyPurple,
                secondary = CometCyan,
                background = SpaceBg,
                surface = GlassCard
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SpaceBg)
                    .systemBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {

                    if (!isHome && isLoading && progress in 1..99) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(GlassCard)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress / 100f)
                                    .fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(GalaxyPurple, CometCyan)))
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                GeckoView(ctx).apply {
                                    setSession(session)
                                }
                            }
                        )

                        if (isHome) {
                            Surface(
                                color = SpaceBg,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                GalaxynHomeScreen(
                                    searchQuery = urlInput,
                                    onSearchChange = { urlInput = it },
                                    onSearchSubmit = { navigateTo(urlInput) },
                                    onQuickLink = { navigateTo(it) },
                                    onOpenStore = {
                                        refreshInstalled()
                                        showStore = true
                                    },
                                    installedCount = installedExtensions.size
                                )
                            }
                        }
                    }

                    BottomNavigationBar(
                        isHome = isHome,
                        urlText = urlInput,
                        isSecure = isSecure,
                        isLoading = isLoading,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        extensionCount = installedExtensions.size,
                        onUrlChange = { urlInput = it },
                        onUrlSubmit = { navigateTo(urlInput) },
                        onBack = {
                            if (canGoBack) session.goBack() else {
                                isHome = true
                                urlInput = ""
                            }
                        },
                        onForward = { if (canGoForward) session.goForward() },
                        onHome = {
                            isHome = true
                            urlInput = ""
                        },
                        onReload = {
                            if (!isHome) {
                                if (isLoading) session.stop() else session.reload()
                            }
                        },
                        onOpenStore = {
                            refreshInstalled()
                            showStore = true
                        }
                    )
                }

                AnimatedVisibility(visible = showStore) {
                    GalaxynStoreOverlay(
                        installedExtensions = installedExtensions,
                        onClose = { showStore = false },
                        onInstallAddon = { addon ->
                            Toast.makeText(context, "Descargando ${addon.name}...", Toast.LENGTH_SHORT).show()
                            runtime.webExtensionController.install(addon.xpiUrl, null).then({ ext ->
                                runOnUiThread {
                                    Toast.makeText(
                                        context,
                                        "¡${ext?.metaData?.name ?: addon.name} instalada!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    refreshInstalled()
                                }
                                null
                            }, { err ->
                                runOnUiThread {
                                    Toast.makeText(
                                        context,
                                        "Error al instalar: ${err.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                null
                            })
                        },
                        onUninstall = { ext ->
                            runtime.webExtensionController.uninstall(ext).then({
                                runOnUiThread {
                                    Toast.makeText(context, "Extensión eliminada", Toast.LENGTH_SHORT).show()
                                    refreshInstalled()
                                }
                                null
                            }, { _ -> null })
                        }
                    )
                }

                pendingPrompt?.let { prompt ->
                    AlertDialog(
                        onDismissRequest = {
                            prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false))
                            pendingPrompt = null
                        },
                        containerColor = GlassCard,
                        title = {
                            Text(
                                text = "¿Instalar ${prompt.name}?",
                                color = TextWhite,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = "Esta extensión solicita los siguientes permisos para funcionar en Galaxyn:",
                                    color = TextMuted,
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                val permsPreview = (prompt.permissions + prompt.origins).take(5)
                                if (permsPreview.isEmpty()) {
                                    Text(
                                        text = "• Sin permisos especiales adicionales",
                                        color = CometCyan,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    permsPreview.forEach { p ->
                                        Text(
                                            text = "• $p",
                                            color = TextWhite,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                                colors = ButtonDefaults.buttonColors(containerColor = GalaxyPurple)
                            ) {
                                Text("Instalar", color = TextWhite)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                prompt.result.complete(WebExtension.PermissionPromptResponse(false, false, false))
                                pendingPrompt = null
                            }) {
                                Text("Cancelar", color = TextMuted)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GalaxynHomeScreen(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onQuickLink: (String) -> Unit,
    onOpenStore: () -> Unit,
    installedCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.galaxyn_logo),
            contentDescription = "Logo Galaxyn",
            modifier = Modifier
                .size(110.dp)
                .clip(RoundedCornerShape(26.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Galaxyn",
            color = TextWhite,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Navegador moderno con extensiones reales",
            color = TextMuted
