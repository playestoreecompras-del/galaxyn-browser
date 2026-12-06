package com.galaxyn.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ThreeDotsMenuOverlay(
    colors: GalaxynPalette,
    isHome: Boolean,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    extensionCount: Int,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReload: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onClearData: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomEnd
    ) {
        Surface(
            color = colors.surface,
            border = BorderStroke(1.5.dp, colors.border),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(0.92f)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (!isHome) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        MenuQuickIcon(
                            colors = colors,
                            icon = if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            label = if (isBookmarked) "Guardado" else "Favorito",
                            highlighted = isBookmarked,
                            onClick = { onToggleBookmark(); onDismiss() }
                        )
                        MenuQuickIcon(colors, Icons.Rounded.Download, "Descargas") { onDismiss(); onOpenDownloads() }
                        MenuQuickIcon(colors, Icons.Rounded.Refresh, "Recargar") { onReload(); onDismiss() }
                        MenuQuickIcon(colors, Icons.Rounded.Share, "Compartir") { onShare(); onDismiss() }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.border.copy(alpha = 0.3f))
                }

                MenuRowItem(colors, Icons.Rounded.Add, "Nueva pestaña") { onDismiss(); onNewTab() }
                MenuRowItem(colors, Icons.Rounded.VisibilityOff, "Nueva pestaña de incógnito") { onDismiss(); onNewIncognitoTab() }
                MenuRowItem(colors, Icons.Rounded.Bookmarks, "Marcadores") { onDismiss(); onOpenBookmarks() }
                MenuRowItem(colors, Icons.Rounded.History, "Historial") { onDismiss(); onOpenHistory() }
                MenuRowItem(colors, Icons.Rounded.Download, "Descargas") { onDismiss(); onOpenDownloads() }
                MenuRowItem(colors, Icons.Rounded.Extension, "Extensiones ($extensionCount)") { onDismiss(); onOpenStore() }

                if (!isHome) {
                    MenuRowItem(colors, Icons.Rounded.FindInPage, "Buscar en la página") { onDismiss(); onOpenFindInPage() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleDesktopMode(); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = colors.primaryBlue)
                        Spacer(Modifier.width(14.dp))
                        Text("Sitio para computadora", color = colors.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = isDesktopMode, onCheckedChange = { onToggleDesktopMode(); onDismiss() })
                    }
                }

                MenuRowItem(colors, Icons.Rounded.DeleteSweep, "Limpiar datos de navegación") { onDismiss(); onClearData() }
                MenuRowItem(colors, Icons.Rounded.Settings, "Configuración") { onDismiss(); onOpenSettings() }
            }
        }
    }
}

@Composable
private fun MenuQuickIcon(
    colors: GalaxynPalette,
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (highlighted) colors.primaryBlue else colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(label, color = colors.textMuted, fontSize = 11.sp)
    }
}

@Composable
private fun MenuRowItem(
    colors: GalaxynPalette,
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.primaryBlue)
        Spacer(Modifier.width(14.dp))
        Text(title, color = colors.textPrimary, fontSize = 14.sp)
    }
}

@Composable
internal fun BookmarksOverlay(
    colors: GalaxynPalette,
    bookmarks: List<BookmarkItem>,
    onOpenUrl: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            OverlayTopBar(colors, "Marcadores", onClose)
            Spacer(Modifier.height(10.dp))
            if (bookmarks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No tienes marcadores guardados.", color = colors.textMuted)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(bookmarks, key = { it.url }) { b ->
                        ListItemCard(colors, Icons.Rounded.Star, b.title, b.url, { onOpenUrl(b.url) }, { onDelete(b.url) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryOverlay(
    colors: GalaxynPalette,
    history: List<HistoryItem>,
    onOpenUrl: (String) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = colors.textPrimary)
                }
                Text("Historial", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearAll) { Text("Borrar todo", color = Color(0xFFEF4444)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (history.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Tu historial está limpio.", color = colors.textMuted)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history) { h ->
                        ListItemCard(colors, Icons.Rounded.Public, h.title, h.url, { onOpenUrl(h.url) }, null)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadsOverlay(
    colors: GalaxynPalette,
    downloads: List<DownloadItem>,
    onOpenSystemDownloads: () -> Unit,
    onClearList: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = colors.textPrimary)
                }
                Text("Descargas", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (downloads.isNotEmpty()) {
                    TextButton(onClick = onClearList) { Text("Limpiar lista", color = colors.primaryBlue) }
                }
            }
            Button(
                onClick = onOpenSystemDownloads,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Abrir carpeta de Descargas del teléfono", color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
            if (downloads.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No hay descargas recientes en Galaxyn.", color = colors.textMuted)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(downloads) { d ->
                        ListItemCard(colors, Icons.Rounded.DownloadDone, d.fileName, d.url, { onOpenSystemDownloads() }, null)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsOverlay(
    colors: GalaxynPalette,
    settings: GalaxynSettings,
    onUpdateSettings: (GalaxynSettings) -> Unit,
    onClose: () -> Unit
) {
    var showAbout by remember { mutableStateOf(false) }

    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OverlayTopBar(colors, "Configuración", onClose)
            Spacer(Modifier.height(12.dp))

            Text("Buscador predeterminado", color = colors.primaryBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            SearchEngines.forEach { eng ->
                Surface(
                    onClick = { onUpdateSettings(settings.copy(searchEngineId = eng.id)) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.2.dp, if (settings.searchEngineId == eng.id) colors.primaryBlue else colors.border.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = settings.searchEngineId == eng.id, onClick = { onUpdateSettings(settings.copy(searchEngineId = eng.id)) })
                        Spacer(Modifier.width(8.dp))
                        Text(eng.name, color = colors.textPrimary, fontSize = 14.sp)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Apariencia y Privacidad", color = colors.primaryBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))

            SettingSwitchCard(colors, "Barra de navegación abajo", "Desactívalo para ponerla arriba", settings.bottomBar) {
                onUpdateSettings(settings.copy(bottomBar = it))
            }
            SettingSwitchCard(colors, "Modo Solo HTTPS", "Bloquea conexiones sin cifrado", settings.httpsOnly) {
                onUpdateSettings(settings.copy(httpsOnly = it))
            }
            SettingSwitchCard(colors, "Protección antirrastreo", "Bloquea rastreadores de anuncios", settings.trackingProtection) {
                onUpdateSettings(settings.copy(trackingProtection = it))
            }
            SettingSwitchCard(colors, "Modo oscuro en páginas web", "Solicita tema oscuro a los sitios", settings.forceDarkWeb) {
                onUpdateSettings(settings.copy(forceDarkWeb = it))
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                onClick = { showAbout = !showAbout },
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.2.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Acerca de Galaxyn · Privacidad y Licencias", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    if (showAbout) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Galaxyn v1.0 · Navegador privado para Android.\n" +
                            "Privacidad: Galaxyn no recopila, almacena en servidores ni vende tu historial o datos personales.\n" +
                            "Licencias: Este software utiliza el motor de código abierto Mozilla GeckoView bajo la Licencia Pública de Mozilla (MPL 2.0).",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchCard(
    colors: GalaxynPalette,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = colors.textMuted, fontSize = 12.sp)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun OverlayTopBar(colors: GalaxynPalette, title: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar", tint = colors.textPrimary)
        }
        Text(title, color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ListItemCard(
    colors: GalaxynPalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.primaryBlue)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = Color(0xFFEF4444))
                }
            }
        }
    }
}
// FIN_GALAXYN_MENUS_UI
