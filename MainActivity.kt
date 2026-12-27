package com.example.punjabibrowser

import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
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

private const val HOME_URL = "https://www.google.com"
private const val SEARCH_URL = "https://www.google.com/search?q="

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
    val current = tabs[selected]

    var addressText by remember { mutableStateOf(current.url) }

    LaunchedEffect(selected, current.url) {
        addressText = current.url
    }

    BackHandler(enabled = current.webView?.canGoBack() == true) {
        current.webView?.goBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Address bar
        OutlinedTextField(
            value = addressText,
            onValueChange = { addressText = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            singleLine = true,
            label = { Text("Address or search") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                current.url = normalizeInput(addressText)
                current.webView?.loadUrl(current.url)
            })
        )

        // Navigation buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { current.webView?.goBack() },
                enabled = current.webView?.canGoBack() == true
            ) {
                Text("Back")
            }
            TextButton(
                onClick = { current.webView?.goForward() },
                enabled = current.webView?.canGoForward() == true
            ) {
                Text("Forward")
            }
            TextButton(onClick = { current.webView?.reload() }) {
                Text("Reload")
            }
            TextButton(onClick = {
                if (tabs.size == 1) {
                    current.webView?.loadUrl(HOME_URL)
                } else {
                    tabs[selected].webView?.destroy()
                    tabs.removeAt(selected)
                    selected = (selected - 1).coerceAtLeast(0)
                }
            }) {
                Text("Close")
            }
        }

        // Tab strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(tabs.size) { index ->
                val tab = tabs[index]
                Button(
                    onClick = { selected = index },
                    colors = if (index == selected) {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    }
                ) {
                    Text(tab.title.take(18).ifBlank { "Tab ${index + 1}" })
                }
            }
            item {
                TextButton(onClick = {
                    tabs.add(BrowserTab(nextId++, HOME_URL))
                    selected = tabs.size - 1
                }) {
                    Text("+ New tab")
                }
            }
        }

        // Page content: one WebView per tab, only the selected one is shown
        key(current.id) {
            BrowserWebView(tab = current, modifier = Modifier.fillMaxSize())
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
