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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

private fun formatHistoryDateGroup(ts: Long): String {
    val calItem = Calendar.getInstance().apply { timeInMillis = ts }
    val calToday = Calendar.getInstance()
    val calYesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val df = SimpleDateFormat("d MMM yyyy", Locale("es", "PE"))
    val dateStr = df.format(Date(ts))
    return when {
        calItem.get(Calendar.YEAR) == calToday.get(Calendar.YEAR) &&
            calItem.get(Calendar.DAY_OF_YEAR) == calToday.get(Calendar.DAY_OF_YEAR) -> "Hoy - $dateStr"
        calItem.get(Calendar.YEAR) == calYesterday.get(Calendar.YEAR) &&
            calItem.get(Calendar.DAY_OF_YEAR) == calYesterday.get(Calendar.DAY_OF_YEAR) -> "Ayer - $dateStr"
        else -> dateStr
    }
}

@Composable
internal fun HistoryOverlay(
    colors: GalaxynPalette,
    history: List<HistoryItem>,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (HistoryItem) -> Unit,
    onOpenClearData: () -> Unit,
    onClose: () -> Unit
) {
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(history, query) {
        if (query.isBlank()) history
        else history.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }
    val grouped = remember(filtered) { filtered.groupBy { formatHistoryDateGroup(it.timestamp) } }

    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás", tint = colors.textPrimary)
                }
                Text("Historial", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = colors.primaryBlue)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = colors.textPrimary)
                }
            }

            if (searching) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar en el historial...", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.border,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                )
            }

            Text(
                text = "Borrar datos de navegación...",
                color = colors.primaryBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { onOpenClearData() }
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            )

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Tu historial está limpio.", color = colors.textMuted)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    grouped.forEach { (dateLabel, itemsInDay) ->
                        item(key = "hdr_$dateLabel") {
                            Text(
                                text = dateLabel,
                                color = colors.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                            )
                        }
                        items(itemsInDay, key = { "${it.url}_${it.timestamp}" }) { h ->
                            Surface(
                                onClick = { onOpenUrl(h.url) },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.2.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.primaryBlue, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.title, color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                        Text(h.url, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDeleteItem(h) }) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Eliminar", tint = colors.textMuted)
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
internal fun ClearBrowsingDataOverlay(
    colors: GalaxynPalette,
    historyCount: Int,
    tabCount: Int,
    onConfirmClear: (
        periodMillis: Long?,
        clearHistory: Boolean,
        clearCookies: Boolean,
        clearCache: Boolean,
        clearTabs: Boolean,
        clearForms: Boolean,
        clearSiteSettings: Boolean
    ) -> Unit,
    onClose: () -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(ClearPeriods[1]) }
    var periodMenuOpen by remember { mutableStateOf(false) }

    var chkHistory by remember { mutableStateOf(true) }
    var chkCookies by remember { mutableStateOf(true) }
    var chkCache by remember { mutableStateOf(true) }
    var chkTabs by remember { mutableStateOf(false) }
    var chkForms by remember { mutableStateOf(false) }
    var chkSiteSettings by remember { mutableStateOf(false) }

    Surface(color = colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás", tint = colors.textPrimary)
                }
                Text("Borrar datos de navegación", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Período", color = colors.textMuted, fontSize = 14.sp)
                    Box {
                        Surface(
                            onClick = { periodMenuOpen = true },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.2.dp, colors.border)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(selectedPeriod.label, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = colors.primaryBlue)
                            }
                        }
                        DropdownMenu(
                            expanded = periodMenuOpen,
                            onDismissRequest = { periodMenuOpen = false },
                            modifier = Modifier.background(colors.surface)
                        ) {
                            ClearPeriods.forEach { period ->
                                DropdownMenuItem(
                                    text = { Text(period.label, color = colors.textPrimary) },
                                    onClick = { selectedPeriod = period; periodMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                ClearOptionRow(
                    colors, Icons.Rounded.History, "Historial de navegación",
                    if (historyCount == 0) "No hay" else "$historyCount registro(s)", chkHistory
                ) { chkHistory = it }

                ClearOptionRow(
                    colors, Icons.Rounded.Cookie, "Datos de sitios y cookies",
                    "Saldrás de la mayoría de los sitios", chkCookies
                ) { chkCookies = it }

                ClearOptionRow(
                    colors, Icons.Rounded.Image, "Imágenes y archivos almacenados en caché",
                    "Libera espacio temporal en el dispositivo", chkCache
                ) { chkCache = it }

                ClearOptionRow(
                    colors, Icons.Rounded.Tab, "Pestañas",
                    "$tabCount pestaña(s) en este dispositivo", chkTabs
                ) { chkTabs = it }

                ClearOptionRow(
                    colors, Icons.Rounded.Edit, "Datos para autocompletar formularios",
                    "Sesiones y datos de formularios", chkForms
                ) { chkForms = it }

                ClearOptionRow(
                    colors, Icons.Rounded.Tune, "Configuración de sitios",
                    "Permisos guardados por página", chkSiteSettings
                ) { chkSiteSettings = it }
            }

            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Button(
                    onClick = {
                        onConfirmClear(selectedPeriod.millisAgo, chkHistory, chkCookies, chkCache, chkTabs, chkForms, chkSiteSettings)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text("Borrar datos", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ClearOptionRow(
    colors: GalaxynPalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.border),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.primaryBlue)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = colors.textMuted, fontSize = 12.sp)
            }
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = colors.primaryBlue, checkmarkColor = Color.White)
            )
        }
    }
}
// FIN_GALAXYN_HISTORY_CLEAR_UI
