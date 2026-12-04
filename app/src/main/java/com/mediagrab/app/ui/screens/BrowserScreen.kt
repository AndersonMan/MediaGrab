package com.mediagrab.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mediagrab.app.data.DownloadKind
import com.mediagrab.app.sniffer.MediaSniffer
import com.mediagrab.app.ui.DownloaderViewModel

/**
 * Navigateur integre : l'utilisateur ouvre un site, et le sniffer liste
 * automatiquement les flux media detectes, telechargeables en un tap.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(vm: DownloaderViewModel) {
    val context = LocalContext.current
    var address by remember { mutableStateOf("https://") }
    val detected = remember { mutableStateListOf<MediaSniffer.DetectedMedia>() }

    val sniffer = remember {
        MediaSniffer { media ->
            if (detected.none { it.url == media.url }) detected.add(media)
        }
    }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ) = run {
                    sniffer.inspect(request)
                    super.shouldInterceptRequest(view, request)
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            singleLine = true,
            label = { Text("Adresse du site") },
            trailingIcon = {
                IconButton(onClick = {
                    detected.clear(); sniffer.reset()
                    webView.loadUrl(normalizeUrl(address))
                }) { Icon(Icons.Default.Search, contentDescription = "Aller") }
            },
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        )

        if (detected.isNotEmpty()) {
            Surface(tonalElevation = 2.dp) {
                Column(Modifier.padding(8.dp)) {
                    Text("Medias detectes (${detected.size})",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(4.dp))
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(detected) { media ->
                            DetectedRow(media, vm)
                            Divider()
                        }
                    }
                }
            }
        }

        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
}

@Composable
private fun DetectedRow(media: MediaSniffer.DetectedMedia, vm: DownloaderViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(media.kindLabel, style = MaterialTheme.typography.bodyMedium)
            Text(media.url, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { vm.quickDownload(media.url, DownloadKind.VIDEO) }) {
            Icon(Icons.Default.Download, contentDescription = "Telecharger video")
        }
        IconButton(onClick = { vm.quickDownload(media.url, DownloadKind.AUDIO) }) {
            Icon(Icons.Default.Audiotrack, contentDescription = "Telecharger audio")
        }
    }
}

private fun normalizeUrl(input: String): String {
    val t = input.trim()
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        t.contains(".") && !t.contains(" ") -> "https://$t"
        else -> "https://www.google.com/search?q=" +
            java.net.URLEncoder.encode(t, "UTF-8")
    }
}
