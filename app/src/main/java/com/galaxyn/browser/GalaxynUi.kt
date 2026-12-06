package com.galaxyn.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class GalaxynPalette(
    val bg: Color,
    val surface: Color,
    val border: Color,
    val primaryBlue: Color,
    val textPrimary: Color,
    val textMuted: Color
)

internal val NormalPalette = GalaxynPalette(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F8FF),
    border = Color(0xFF2563EB),
    primaryBlue = Color(0xFF2563EB),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xFF475569)
)

internal val IncognitoPalette = GalaxynPalette(
    bg = Color(0xFF05060A),
    surface = Color(0xFF0D111C),
    border = Color(0xFF3B82F6),
    primaryBlue = Color(0xFF3B82F6),
    textPrimary = Color(0xFFFFFFFF),
    textMuted = Color(0xFF94A3B8)
)

internal data class TabUiState(
    val id: Long,
    val isIncognito: Boolean,
    val isHome: Boolean = true,
    val title: String = "Nueva pestaña",
    val url: String = "",
    val inputText: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val desktopMode: Boolean = false
)

@Composable
internal fun GalaxynWordmark(
    colors: GalaxynPalette,
    fontSize: TextUnit,
    iconSize: Dp
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(id = R.drawable.galaxyn_logo),
            contentDescription = "Galaxyn",
            modifier = Modifier.size(iconSize),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width((iconSize.value * 0.22f).dp))
        Box {
            Text(
                text = "Galaxyn",
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                style = TextStyle(
                    color = colors.primaryBlue,
                    drawStyle = Stroke(width = if (fontSize.value > 25f) 5f else 3.5f, join = StrokeJoin.Round),
                    shadow = Shadow(
                        color = Color(0x550F172A),
                        offset = Offset(2f, 3f),
                        blurRadius = 6f
                    )
                )
            )
            Text(
                text = "Galaxyn",
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
internal fun GalaxynSearchHeader(colors: GalaxynPalette) {
    Surface(
        color = colors.bg,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            GalaxynWordmark(colors = colors, fontSize = 22.sp, iconSize = 28.dp)
        }
    }
}

@Composable
internal fun FindInPageBar(
    colors: GalaxynPalette,
    query: String,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Buscar en la página...", color = colors.textMuted, fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.bg,
                    unfocusedContainerColor = colors.bg,
                    focusedBorderColor = colors.border,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onPrev) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Anterior", tint = colors.textPrimary) }
            IconButton(onClick = onNext) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Siguiente", tint = colors.textPrimary) }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = colors.textPrimary) }
        }
    }
}

@Composable
internal fun GalaxynHomeScreen(
    colors: GalaxynPalette,
    isIncognito: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onVoiceSearch: () -> Unit,
    onQuickLink: (String) -> Unit,
    onOpenStore: () -> Unit,
    installedCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GalaxynWordmark(colors = colors, fontSize = 38.sp, iconSize = 54.dp)

        Spacer(Modifier.height(12.dp))

        if (isIncognito) {
            Surface(shape = CircleShape, color = colors.surface, border = BorderStroke(1.2.dp, colors.border)) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = colors.primaryBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Modo Incógnito", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(if (isIncognito) "Búsqueda privada..." else "Busca o escribe una dirección web...", color = colors.textMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.primaryBlue) },
            trailingIcon = {
                IconButton(onClick = onVoiceSearch) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Buscar por voz", tint = colors.primaryBlue)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSearchSubmit() }),
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                focusedBorderColor = colors.border,
                unfocusedBorderColor = colors.border,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.primaryBlue
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(22.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            QuickTile(colors, "Wikipedia", "https://es.wikipedia.org", Icons.Rounded.MenuBook, onQuickLink)
            QuickTile(colors, "Videos", "https://m.youtube.com", Icons.Rounded.PlayArrow, onQuickLink)
            QuickTile(colors, "Noticias", "https://es.wikinews.org", Icons.Rounded.Newspaper, onQuickLink)
            QuickTile(colors, "GitHub", "https://github.com", Icons.Rounded.Code, onQuickLink)
        }

        Spacer(Modifier.height(24.dp))

        Surface(
            onClick = onOpenStore,
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(1.5.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(colors.primaryBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Galaxyn Extension Store", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = if (installedCount == 0) "uBlock Origin, Dark Reader y +26,000 extensiones"
                        else "$installedCount extensión(es) activa(s) · Toca para explorar",
                        color = colors.textMuted,
                        fontSize = 12.sp
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.primaryBlue)
            }
        }
    }
}

@Composable
private fun QuickTile(
    colors: GalaxynPalette,
    label: String,
    url: String,
    icon: ImageVector,
    onClick: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick(url) }.padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.5.dp, colors.border, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = colors.primaryBlue)
        }
        Spacer(Modifier.height(6.dp))
        Text(text = label, color = colors.textMuted, fontSize = 11.sp)
    }
}

@Composable
internal fun BrowserNavigationBar(
    colors: GalaxynPalette,
    isBottom: Boolean,
    tabCount: Int,
    tabState: TabUiState,
    onUrlChange: (String) -> Unit,
    onUrlSubmit: () -> Unit,
    onVoiceSearch: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val barShape = if (isBottom) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    else RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)

    Surface(
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shape = barShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (!tabState.isHome) {
                OutlinedTextField(
                    value = tabState.inputText,
                    onValueChange = onUrlChange,
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = if (tabState.isSecure) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colors.primaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        Row {
                            IconButton(onClick = onVoiceSearch) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Voz", tint = colors.primaryBlue, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onReload) {
                                Icon(
                                    imageVector = if (tabState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = "Recargar",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onUrlSubmit() }),
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bg,
                        unfocusedContainerColor = colors.bg,
                        focusedBorderColor = colors.border,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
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
                IconButton(onClick = onBack, enabled = !tabState.isHome || tabState.canGoBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Atrás",
                        tint = if (!tabState.isHome || tabState.canGoBack) colors.textPrimary else colors.textMuted.copy(alpha = 0.4f)
                    )
                }
                IconButton(onClick = onForward, enabled = tabState.canGoForward) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Adelante",
                        tint = if (tabState.canGoForward) colors.textPrimary else colors.textMuted.copy(alpha = 0.4f)
                    )
                }
                IconButton(onClick = onHome) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = "Inicio",
                        tint = if (tabState.isHome) colors.primaryBlue else colors.textPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(2.dp, colors.primaryBlue, RoundedCornerShape(8.dp))
                        .clickable { onOpenTabs() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "$tabCount", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onOpenMenu) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menú", tint = colors.textPrimary)
                }
            }
        }
    }
}
// FIN_GALAXYN_UI
