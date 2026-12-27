package com.example.punjabibrowser

import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.item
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
private const val SEARCH_URL = "https://www.google.com/search?q="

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

class BrowserTab(val id: Int, startUrl: String) {
    var url by mutableStateOf(startUrl)
    var title by mutableStateOf("New tab")
    var webView: WebView? = null
}

fun normalizeInput(input: String): String {
    val text = input.trim()
    return when {
        text.startsWith("http://") || text.startsWith("https://") -> text
        text.contains(" ") || !text.contains(".") ->
            SEARCH_URL + URLEncoder.encode(text, "UTF-8")
        else -> "https://$text"
    }
}

@Composable
fun BrowserScreen() {
    val tabs = remember { mutableStateListOf(BrowserTab(1, HOME_URL)) }
    var nextId by remember { mutableIntStateOf(2) }
    var selected by remember { mutableIntStateOf(0) }
    var showTabs by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val current = tabs[selected]

    var addressText by remember { mutableStateOf(current.url) }

    LaunchedEffect(selected, current.url) {
        addressText = current.url
    }

    fun newTab() {
        tabs.add(BrowserTab(nextId++, HOME_URL))
        selected = tabs.size - 1
        showTabs = false
    }

    fun closeTab(index: Int) {
        tabs[index].webView?.destroy()
        if (tabs.size == 1) {
            tabs[0] = BrowserTab(nextId++, HOME_URL)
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
        tabs.add(BrowserTab(nextId++, HOME_URL))
        selected = 0
        showTabs = false
    }

    BackHandler(enabled = showTabs || current.webView?.canGoBack() == true) {
        if (showTabs) showTabs = false else current.webView?.goBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top toolbar: home, address pill, tab count, menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                current.url = HOME_URL
                current.webView?.loadUrl(HOME_URL)
            }) {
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
                    current.url = normalizeInput(addressText)
                    current.webView?.loadUrl(current.url)
                })
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .border(2.dp, Accent, RoundedCornerShape(8.dp))
                    .clickable { showTabs = true },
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
                        onClick = { menuOpen = false; newTab() }
                    )
                    DropdownMenuItem(
                        text = { Text("Reload") },
                        onClick = { menuOpen = false; current.webView?.reload() }
                    )
                    DropdownMenuItem(
                        text = { Text("Close all tabs") },
                        onClick = { menuOpen = false; closeAllTabs() }
                    )
                }
            }
        }

        // Page area, or the tab switcher grid
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showTabs) {
                TabSwitcher(
                    tabs = tabs,
                    selected = selected,
                    onSelect = { index ->
                        selected = index
                        showTabs = false
                    },
                    onClose = { index -> closeTab(index) },
                    onNew = { newTab() },
                    onDone = { showTabs = false }
                )
            } else {
                key(current.id) {
                    BrowserWebView(tab = current, modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Bottom bar: back, forward, new tab, reload, close tab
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
            IconButton(onClick = { newTab() }) {
                Icon(Icons.Filled.Add, contentDescription = "New tab", tint = Accent)
            }
            IconButton(onClick = { current.webView?.reload() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload", tint = Accent)
            }
            IconButton(onClick = { closeTab(selected) }) {
                Icon(Icons.Filled.Close, contentDescription = "Close tab", tint = Accent)
            }
        }
    }
}

@Composable
fun TabSwitcher(
    tabs: List<BrowserTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
    onNew: () -> Unit,
    onDone: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${tabs.size} tabs",
                style = MaterialTheme.typography.titleLarge,
                color = InkColor,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDone) {
                Text("Done", color = Accent)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tabs.size) { index ->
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
                        .height(150.dp),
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
    val textColor = if (isSelected) Color.White else InkColor
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Accent else CardBg
        )
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tab.title,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close tab", tint = textColor)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tab.url,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BrowserWebView(tab: BrowserTab, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            tab.webView ?: WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = false

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (url != null) tab.url = url
                        tab.title = view?.title ?: tab.title
                    }
                }
                loadUrl(tab.url)
                tab.webView = this
            }
        }
    )
}
