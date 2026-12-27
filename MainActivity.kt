package com.example.punjabibrowser

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.URLUtil
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

private val PageBg = Color(0xFFEFE6D6)
private val BarBg = Color(0xFFFDF6EE)
private val PillBg = Color(0xFFE6DCC6)
private val Accent = Color(0xFF6B5A1E)
private val CardBg = Color(0xFFFDF6EE)
private val InkColor = Color(0xFF2B2415)

private const val HOME_URL = "https://www.google.com"
private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

private val SEARCH_ENGINES = listOf(
    Pair("Google", "https://www.google.com/search?q="),
    Pair("DuckDuckGo", "https://duckduckgo.com/?q="),
    Pair("Bing", "https://www.bing.com/search?q=")
)

enum class Screen { NONE, TABS, SETTINGS, BOOKMARKS, HISTORY }

data class PageEntry(val title: String, val url: String)

class BrowserTab(val id: Int, startUrl: String, val incognito: Boolean = false) {
    var url by mutableStateOf(startUrl)
    var title by mutableStateOf(if (incognito) "Incognito tab" else "New tab")
    var desktop by mutableStateOf(false)
    var thumb by mutableStateOf<ImageBitmap?>(null)
    var webView: WebView? = null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Accent,
                    surface = BarBg,
                    background = PageBg
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = PageBg) {
                    BrowserScreen()
                }
            }
        }
    }
}

fun normalizeInput(input: String, searchBase: String): String {
    val text = input.trim()
    return when {
        text.startsWith("http://") || text.startsWith("https://") -> text
        text.contains(" ") || !text.contains(".") ->
            searchBase + URLEncoder.encode(text, "UTF-8")
        else -> "https://$text"
    }
}

fun comingSoon(context: Context, label: String) {
    Toast.makeText(context, "$label is coming soon", Toast.LENGTH_SHORT).show()
}

fun captureThumb(view: WebView): ImageBitmap? {
    val vw = view.width
    val vh = view.height
    if (vw <= 0 || vh <= 0) return null
    val scale = 360f / vw
    val bmp = Bitmap.createBitmap(360, (vh * scale).toInt().coerceAtLeast(1), Bitmap.Config.RGB_565)
    val canvas = android.graphics.Canvas(bmp)
    canvas.scale(scale, scale)
    view.draw(canvas)
    return bmp.asImageBitmap()
}

@Composable
fun TabWiseLogo(logoSize: Dp = 28.dp) {
    Canvas(modifier = Modifier.size(logoSize)) {
        val w = size.width
        drawRoundRect(
            color = Accent,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(w * 0.28f)
        )
        val center = Offset(w / 2f, w / 2f)
        drawCircle(
            color = Color.White,
            radius = w * 0.3f,
            center = center,
            style = Stroke(width = w * 0.08f)
        )
        drawLine(
            color = Color.White,
            start = Offset(w * 0.2f, w / 2f),
            end = Offset(w * 0.8f, w / 2f),
            strokeWidth = w * 0.08f
        )
        drawLine(
            color = Color.White,
            start = Offset(w / 2f, w * 0.2f),
            end = Offset(w / 2f, w * 0.8f),
            strokeWidth = w * 0.08f
        )
    }
}

@Composable
fun BrowserScreen() {
    val context = LocalContext.current
    val tabs = remember { mutableStateListOf(BrowserTab(1, HOME_URL)) }
    var nextId by remember { mutableIntStateOf(2) }
    var selected by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf(Screen.NONE) }
    var menuOpen by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var tabQuery by remember { mutableStateOf("") }
    var homepage by remember { mutableStateOf(HOME_URL) }
    var engineIndex by remember { mutableIntStateOf(0) }
    val bookmarks = remember { mutableStateListOf<PageEntry>() }
    val history = remember { mutableStateListOf<PageEntry>() }

    val current = tabs[selected]
    var addressText by remember { mutableStateOf(current.url) }
    val searchBase = SEARCH_ENGINES[engineIndex].second
    val isBookmarked = bookmarks.any { it.url == current.url }

    LaunchedEffect(selected, current.url) {
        addressText = current.url
    }

    fun newTab(incognito: Boolean = false) {
        tabs.add(BrowserTab(nextId++, homepage, incognito))
        selected = tabs.size - 1
        screen = Screen.NONE
    }

    fun closeTab(index: Int) {
        tabs[index].webView?.destroy()
        if (tabs.size == 1) {
            tabs[0] = BrowserTab(nextId++, homepage)
            selected = 0
        } else {
            tabs.removeAt(index)
            if (selected > index) selected--
            if (selected >= tabs.size) selected = tabs.size - 1
        }
    }

    fun closeAllTabs() {
        tabs.forEach { it.webView?.destroy() }
        tabs.clear()
        tabs.add(BrowserTab(nextId++, homepage))
        selected = 0
        screen = Screen.NONE
    }

    fun deleteBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()
        tabs.forEach { it.webView?.clearCache(true) }
        history.clear()
        Toast.makeText(context, "Browsing data deleted", Toast.LENGTH_SHORT).show()
    }

    fun openUrl(url: String) {
        current.url = url
        current.webView?.loadUrl(url)
        screen = Screen.NONE
    }

    fun toggleBookmark() {
        val existing = bookmarks.indexOfFirst { it.url == current.url }
        if (existing >= 0) {
            bookmarks.removeAt(existing)
            Toast.makeText(context, "Bookmark removed", Toast.LENGTH_SHORT).show()
        } else {
            bookmarks.add(PageEntry(current.title, current.url))
            Toast.makeText(context, "Bookmark added", Toast.LENGTH_SHORT).show()
        }
    }

    fun recordHistory(tab: BrowserTab) {
        if (tab.incognito || tab.url.isEmpty()) return
        val last = history.lastOrNull()
        if (last == null || last.url != tab.url) {
            history.add(PageEntry(tab.title, tab.url))
        }
    }

    BackHandler(enabled = screen != Screen.NONE || current.webView?.canGoBack() == true) {
        if (screen != Screen.NONE) screen = Screen.NONE else current.webView?.goBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabWiseLogo(28.dp)
            IconButton(onClick = { openUrl(homepage) }) {
                Icon(Icons.Filled.Home, contentDescription = "Home", tint = Accent)
            }

            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                placeholder = { Text("Search or type URL") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    openUrl(normalizeInput(addressText, searchBase))
                })
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .border(2.dp, Accent, RoundedCornerShape(8.dp))
                    .clickable { screen = Screen.TABS },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tabs.size.toString(),
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = Accent)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("New tab") },
                        onClick = { menuOpen = false; newTab(false) }
                    )
                    DropdownMenuItem(
                        text = { Text("New Incognito tab") },
                        onClick = { menuOpen = false; newTab(true) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark this page") },
                        onClick = { menuOpen = false; toggleBookmark() }
                    )
                    DropdownMenuItem(
                        text = { Text("Bookmarks") },
                        onClick = { menuOpen = false; screen = Screen.BOOKMARKS }
                    )
                    DropdownMenuItem(
                        text = { Text("History") },
                        onClick = { menuOpen = false; screen = Screen.HISTORY }
                    )
                    DropdownMenuItem(
                        text = { Text("Downloads") },
                        onClick = {
                            menuOpen = false
                            context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Recent tabs") },
                        onClick = { menuOpen = false; screen = Screen.TABS }
                    )
                    DropdownMenuItem(
                        text = { Text("Share...") },
                        onClick = {
                            menuOpen = false
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, current.url)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Find in page...") },
                        onClick = { menuOpen = false; showFind = true }
                    )
                    DropdownMenuItem(
                        text = { Text(if (current.desktop) "Desktop site: On" else "Desktop site: Off") },
                        onClick = {
                            menuOpen = false
                            current.desktop = !current.desktop
                            current.webView?.settings?.userAgentString =
                                if (current.desktop) DESKTOP_UA else MOBILE_UA
                            current.webView?.reload()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ask Gemini") },
                        onClick = { menuOpen = false; comingSoon(context, "Ask Gemini") }
                    )
                    DropdownMenuItem(
                        text = { Text("Translate...") },
                        onClick = { menuOpen = false; comingSoon(context, "Translate") }
                    )
                    DropdownMenuItem(
                        text = { Text("Reading mode") },
                        onClick = { menuOpen = false; comingSoon(context, "Reading mode") }
                    )
                    DropdownMenuItem(
                        text = { Text("Install and create shortcut") },
                        onClick = { menuOpen = false; comingSoon(context, "Shortcut install") }
                    )
                    DropdownMenuItem(
                        text = { Text("Site controls") },
                        onClick = { menuOpen = false; comingSoon(context, "Site controls") }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete browsing data") },
                        onClick = { menuOpen = false; deleteBrowsingData() }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        onClick = { menuOpen = false; screen = Screen.SETTINGS }
                    )
                    DropdownMenuItem(
                        text = { Text("Help & feedback") },
                        onClick = { menuOpen = false; comingSoon(context, "Help & feedback") }
                    )
                }
            }
        }

        // Main area: web page or one of the overlay screens
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (screen) {
                Screen.TABS -> TabSwitcher(
                    tabs = tabs,
                    selected = selected,
                    query = tabQuery,
                    onQueryChange = { tabQuery = it },
                    onSelect = { index ->
                        selected = index
                        screen = Screen.NONE
                    },
                    onClose = { index -> closeTab(index) },
                    onNew = { newTab(false) },
                    onNewIncognito = { newTab(true) },
                    onCloseAll = { closeAllTabs() },
                    onDeleteData = { deleteBrowsingData() },
                    onSettings = { screen = Screen.SETTINGS },
                    onDone = { screen = Screen.NONE }
                )
                Screen.SETTINGS -> SettingsScreen(
                    homepage = homepage,
                    onHomepageChange = { homepage = it },
                    engineIndex = engineIndex,
                    onEngineChange = { engineIndex = it },
                    onDeleteData = { deleteBrowsingData() },
                    onBack = { screen = Screen.NONE }
                )
                Screen.BOOKMARKS -> EntryListScreen(
                    title = "Bookmarks",
                    entries = bookmarks.reversed(),
                    onBack = { screen = Screen.NONE },
                    onOpen = { url -> openUrl(url) }
                )
                Screen.HISTORY -> EntryListScreen(
                    title = "History",
                    entries = history.reversed(),
                    onBack = { screen = Screen.NONE },
                    onOpen = { url -> openUrl(url) },
                    onClear = { history.clear() }
                )
                Screen.NONE -> key(current.id) {
                    BrowserWebView(
                        tab = current,
                        modifier = Modifier.fillMaxSize(),
                        onLoaded = { tab -> recordHistory(tab) }
                    )
                }
            }
        }

        // Bottom bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BarBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { current.webView?.goBack() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Accent)
            }
            IconButton(onClick = { current.webView?.goForward() }) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "Forward", tint = Accent)
            }
            IconButton(onClick = { newTab(false) }) {
                Icon(Icons.Filled.Add, contentDescription = "New tab", tint = Accent)
            }
            IconButton(onClick = { current.webView?.reload() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload", tint = Accent)
            }
            IconButton(onClick = { closeTab(selected) }) {
                Icon(Icons.Filled.Close, contentDescription = "Close tab", tint = Accent)
            }
        }

        if (showFind) {
            AlertDialog(
                onDismissRequest = {
                    showFind = false
                    current.webView?.clearMatches()
                },
                title = { Text("Find in page") },
                text = {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = { current.webView?.findAllAsync(findText) }) {
                        Text("Find")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showFind = false
                        current.webView?.clearMatches()
                    }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}

@Composable
fun TabSwitcher(
    tabs: List<BrowserTab>,
    selected: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
    onNew: () -> Unit,
    onNewIncognito: () -> Unit,
    onCloseAll: () -> Unit,
    onDeleteData: () -> Unit,
    onSettings: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var moreOpen by remember { mutableStateOf(false) }
    val visible = tabs.indices.filter { i ->
        val t = tabs[i]
        query.isBlank() || t.title.contains(query, ignoreCase = true) ||
            t.url.contains(query, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabWiseLogo(28.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${tabs.size} tabs",
                style = MaterialTheme.typography.titleLarge,
                color = InkColor,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { moreOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Tab menu", tint = Accent)
                }
                DropdownMenu(
                    expanded = moreOpen,
                    onDismissRequest = { moreOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("New tab") },
                        onClick = { moreOpen = false; onNew() }
                    )
                    DropdownMenuItem(
                        text = { Text("New Incognito tab") },
                        onClick = { moreOpen = false; onNewIncognito() }
                    )
                    DropdownMenuItem(
                        text = { Text("New tab group") },
                        onClick = { moreOpen = false; comingSoon(context, "Tab groups") }
                    )
                    DropdownMenuItem(
                        text = { Text("Close all tabs") },
                        onClick = { moreOpen = false; onCloseAll() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete browsing data") },
                        onClick = { moreOpen = false; onDeleteData() }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        onClick = { moreOpen = false; onSettings() }
                    )
                }
            }
            TextButton(onClick = onDone) {
                Text("Done", color = Accent)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            placeholder = { Text("Search your tabs") }
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visible.size) { n ->
                val index = visible[n]
                TabCard(
                    tab = tabs[index],
                    isSelected = index == selected,
                    onClick = { onSelect(index) },
                    onClose = { onClose(index) }
                )
            }
            item {
                Card(
                    onClick = onNew,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    colors = CardDefaults.cardColors(containerColor = PillBg)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ New tab", color = Accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TabCard(
    tab: BrowserTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit
) {
    val textColor = if (isSelected) Accent else InkColor
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tab.title,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close tab", tint = InkColor)
                }
            }
            val thumb = tab.thumb
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = tab.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(PillBg)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tab.incognito) "Incognito" else tab.url,
                        color = InkColor.copy(alpha = 0.6f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    homepage: String,
    onHomepageChange: (String) -> Unit,
    engineIndex: Int,
    onEngineChange: (Int) -> Unit,
    onDeleteData: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Accent)
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = InkColor
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Homepage", fontWeight = FontWeight.Bold, color = InkColor)
        OutlinedTextField(
            value = homepage,
            onValueChange = onHomepageChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text("Search engine", fontWeight = FontWeight.Bold, color = InkColor)
        SEARCH_ENGINES.forEachIndexed { i, engine ->
            TextButton(onClick = { onEngineChange(i) }) {
                Text(
                    text = (if (i == engineIndex) "\u2713 " else "") + engine.first,
                    color = if (i == engineIndex) Accent else InkColor
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Privacy", fontWeight = FontWeight.Bold, color = InkColor)
        Button(onClick = onDeleteData) {
            Text("Delete browsing data")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "TabWise-Browser v0.1.0",
            color = InkColor.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun EntryListScreen(
    title: String,
    entries: List<PageEntry>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onClear: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Accent)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = InkColor,
                modifier = Modifier.weight(1f)
            )
            if (onClear != null && entries.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = Accent)
                }
            }
        }

        if (entries.isEmpty()) {
            Text(
                text = "Nothing here yet",
                color = InkColor.copy(alpha = 0.6f),
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries.size) { i ->
                    val entry = entries[i]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(entry.url) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = entry.title.ifBlank { entry.url },
                            color = InkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.url,
                            color = InkColor.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BrowserWebView(
    tab: BrowserTab,
    modifier: Modifier = Modifier,
    onLoaded: (BrowserTab) -> Unit
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            tab.webView ?: WebView(context).apply {
                settings.javaScriptEnabled = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.userAgentString = if (tab.desktop) DESKTOP_UA else MOBILE_UA
                if (tab.incognito) {
                    settings.domStorageEnabled = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                } else {
                    settings.domStorageEnabled = true
                }
                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    val request = DownloadManager.Request(Uri.parse(url))
                        .setMimeType(mimeType)
                        .addRequestHeader("User-Agent", userAgent)
                        .setTitle(fileName)
                        .setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                        )
                        .setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS,
                            fileName
                        )
                    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    manager.enqueue(request)
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = false

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (url != null) tab.url = url
                        if (view != null) {
                            tab.title = view.title ?: tab.title
                            tab.thumb = captureThumb(view)
                        }
                        onLoaded(tab)
                    }
                }
                loadUrl(tab.url)
                tab.webView = this
            }
        }
    )
}
