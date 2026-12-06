package com.galaxyn.browser

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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

@Composable
internal fun TabsOverlay(
    colors: GalaxynPalette,
    tabs: List<TabUiState>,
    activeTabId: Long,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = colors.textPrimary)
                }
                Text(
                    text = "Pestañas (${tabs.size})",
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onNewTab(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = NormalPalette.primaryBlue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nueva Normal", color = Color.White, fontSize = 13.sp)
                }
                Button(
                    onClick = { onNewTab(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D111C)),
                    border = BorderStroke(1.5.dp, Color(0xFF3B82F6)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color(0xFF3B82F6), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Incógnito", color = Color.White, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tabs, key = { it.id }) { tab ->
                    val cardPalette = if (tab.isIncognito) IncognitoPalette else NormalPalette
                    val isSelected = tab.id == activeTabId
                    Surface(
                        onClick = { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = cardPalette.surface,
                        border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, cardPalette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = cardPalette.primaryBlue
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (tab.isHome) {
                                        if (tab.isIncognito) "Inicio Incógnito" else "Inicio Galaxyn"
                                    } else tab.title,
                                    color = cardPalette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (tab.isHome) {
                                        if (tab.isIncognito) "Navegación privada" else "Página principal"
                                    } else tab.url,
                                    color = cardPalette.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onCloseTab(tab.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cerrar pestaña", tint = cardPalette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GalaxynStoreOverlay(
    colors: GalaxynPalette,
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

    LaunchedEffect(Unit) { loadStore("") }

    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = colors.textPrimary)
                }
                Text(
                    text = "Galaxyn Store",
                    color = colors.textPrimary,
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
                    placeholder = { Text("Buscar uBlock, Dark Reader, etc.", color = colors.textMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.primaryBlue) },
                    trailingIcon = {
                        TextButton(onClick = { loadStore(search) }) {
                            Text("Buscar", color = colors.primaryBlue)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { loadStore(search) }),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.border,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.primaryBlue)
                    }
                } else {
                    val installedIds = installedExtensions.map { it.id }.toSet()
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(addons) { addon ->
                            AddonStoreCard(colors, addon, installedIds.contains(addon.guid)) { onInstallAddon(addon) }
                        }
                    }
                }
            } else {
                if (installedExtensions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Aún no tienes extensiones instaladas.", color = colors.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(installedExtensions) { ext ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                                border = BorderStroke(1.2.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = colors.primaryBlue)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.metaData.name ?: ext.id, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                        Text(ext.metaData.description ?: "Activa en Galaxyn", color = colors.textMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onUninstall(ext) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Desinstalar", tint = Color(0xFFEF4444))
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
private fun AddonStoreCard(
    colors: GalaxynPalette,
    addon: StoreAddon,
    isInstalled: Boolean,
    onInstall: () -> Unit
) {
    var iconBitmap by remember(addon.iconUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(addon.iconUrl) {
        if (addon.iconUrl.isNotBlank()) {
            iconBitmap = withContext(Dispatchers.IO) {
                try {
                    URL(addon.iconUrl).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                } catch (_: Exception) { null }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(bitmap = iconBitmap!!, contentDescription = addon.name, modifier = Modifier.size(36.dp))
                } else {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = colors.primaryBlue)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(addon.name, color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(addon.summary, color = colors.textMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("★ ${String.format(Locale.US, "%.1f", addon.rating)} · ${addon.users} usuarios", color = colors.primaryBlue, fontSize = 11.sp)
            }

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = onInstall,
                enabled = !isInstalled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue, disabledContainerColor = colors.textMuted.copy(alpha = 0.25f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(if (isInstalled) "Lista" else "Instalar", color = Color.White, fontSize = 12.sp)
            }
        }
    }
}
// FIN_GALAXYN_TABS_STORE_UI
