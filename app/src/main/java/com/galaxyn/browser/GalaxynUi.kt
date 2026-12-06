package com.galaxyn.browser

import android.graphics.BitmapFactory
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebExtension
import java.net.URL
import java.util.Locale

internal val SpaceBg = Color(0xFF131223)
internal val GlassCard = Color(0xFF1E1C38)
internal val GlassBorder = Color(0xFF33305C)
internal val GalaxyPurple = Color(0xFF9353F6)
internal val GalaxyBlue = Color(0xFF457BF7)
internal val CometCyan = Color(0xFF2CE2F2)
internal val TextWhite = Color(0xFFFFFFFF)
internal val TextMuted = Color(0xFFA6A4C2)

@Composable
internal fun GalaxynHomeScreen(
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
            color = TextMuted,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(26.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Busca o escribe una dirección web...", color = TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = CometCyan) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSearchSubmit() }),
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = GlassCard,
                unfocusedContainerColor = GlassCard,
                focusedBorderColor = CometCyan,
                unfocusedBorderColor = GlassBorder,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QuickTile("Google", "https://www.google.com", Icons.Rounded.Public, onQuickLink)
            QuickTile("YouTube", "https://m.youtube.com", Icons.Rounded.PlayArrow, onQuickLink)
            QuickTile("Wikipedia", "https://es.wikipedia.org", Icons.Rounded.MenuBook, onQuickLink)
            QuickTile("Noticias", "https://news.google.com", Icons.Rounded.Newspaper, onQuickLink)
        }

        Spacer(Modifier.height(26.dp))

        Surface(
            onClick = onOpenStore,
            shape = RoundedCornerShape(22.dp),
            color = GlassCard,
            border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(GalaxyPurple, CometCyan))),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(GalaxyPurple, GalaxyBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = TextWhite)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Galaxyn Extension Store",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = if (installedCount == 0) "uBlock Origin, Dark Reader y +26,000 extensiones"
                        else "$installedCount extensión(es) activa(s) · Toca para explorar",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = CometCyan)
            }
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    url: String,
    icon: ImageVector,
    onClick: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick(url) }
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GlassCard)
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = CometCyan)
        }
        Spacer(Modifier.height(6.dp))
        Text(text = label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
internal fun BottomNavigationBar(
    isHome: Boolean,
    urlText: String,
    isSecure: Boolean,
    isLoading: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    extensionCount: Int,
    onUrlChange: (String) -> Unit,
    onUrlSubmit: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onOpenStore: () -> Unit
) {
    Surface(
        color = GlassCard,
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, GlassBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (!isHome) {
                OutlinedTextField(
                    value = urlText,
                    onValueChange = onUrlChange,
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (isSecure) CometCyan else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onReload) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = "Recargar",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onUrlSubmit() }),
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SpaceBg,
                        unfocusedContainerColor = SpaceBg,
                        focusedBorderColor = GalaxyPurple,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, enabled = !isHome || canGoBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Atrás",
                        tint = if (!isHome || canGoBack) TextWhite else TextMuted.copy(alpha = 0.4f)
                    )
                }
                IconButton(onClick = onForward, enabled = canGoForward) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Adelante",
                        tint = if (canGoForward) TextWhite else TextMuted.copy(alpha = 0.4f)
                    )
                }
                IconButton(onClick = onHome) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = "Inicio",
                        tint = if (isHome) CometCyan else TextWhite
                    )
                }
                BadgedBox(
                    badge = {
                        if (extensionCount > 0) {
                            Badge(containerColor = GalaxyPurple) {
                                Text(text = "$extensionCount", color = TextWhite, fontSize = 10.sp)
                            }
                        }
                    }
                ) {
                    IconButton(onClick = onOpenStore) {
                        Icon(Icons.Rounded.Extension, contentDescription = "Extensiones", tint = CometCyan)
                    }
                }
            }
        }
    }
}

@Composable
internal fun GalaxynStoreOverlay(
    installedExtensions: List<WebExtension>,
    onClose: () -> Unit,
    onInstallAddon: (StoreAddon) -> Unit,
    onUninstall: (WebExtension) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var addons by remember { mutableStateOf<List<StoreAddon>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun loadStore(q: String) {
        loading = true
        scope.launch {
            addons = AmoStore.fetchAndroidAddons(q)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadStore("")
    }

    Surface(
        color = SpaceBg,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = TextWhite)
                }
                Text(
                    text = "Galaxyn Store",
                    color = TextWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Explorar Extensiones") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Instaladas (${installedExtensions.size})") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Buscar uBlock, Dark Reader, etc.", color = TextMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = CometCyan) },
                    trailingIcon = {
                        TextButton(onClick = { loadStore(search) }) {
                            Text("Buscar", color = CometCyan)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { loadStore(search) }),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = GlassCard,
                        unfocusedContainerColor = GlassCard,
                        focusedBorderColor = CometCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CometCyan)
                    }
                } else {
                    val installedIds = installedExtensions.map { it.id }.toSet()
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(addons) { addon ->
                            val isInstalled = installedIds.contains(addon.guid)
                            AddonStoreCard(
                                addon = addon,
                                isInstalled = isInstalled,
                                onInstall = { onInstallAddon(addon) }
                            )
                        }
                    }
                }
            } else {
                if (installedExtensions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Aún no tienes extensiones instaladas.", color = TextMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(installedExtensions) { ext ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = GlassCard,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = CometCyan)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ext.metaData.name ?: ext.id,
                                            color = TextWhite,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = ext.metaData.description ?: "Activa en Galaxyn",
                                            color = TextMuted,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onUninstall(ext) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Desinstalar",
                                            tint = Color(0xFFFF6B6B)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
@Composable
private fun AddonStoreCard(
    addon: StoreAddon,
    isInstalled: Boolean,
    onInstall: () -> Unit
) {
    var iconBitmap by remember(addon.iconUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(addon.iconUrl) {
        if (addon.iconUrl.isNotBlank()) {
            iconBitmap = withContext(Dispatchers.IO) {
                try {
                    URL(addon.iconUrl).openStream().use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassCard,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SpaceBg),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = addon.name,
                        modifier = Modifier.size(38.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = CometCyan)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = addon.name,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = addon.summary,
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "★ ${String.format(Locale.US, "%.1f", addon.rating)} · ${addon.users} usuarios",
                    color = CometCyan,
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = onInstall,
                enabled = !isInstalled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GalaxyPurple,
                    disabledContainerColor = GlassBorder
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isInstalled) "Lista" else "Instalar",
                    color = TextWhite,
                    fontSize = 12.sp
                )
            }
        }
    }
}
// FIN_GALAXYN_UI
