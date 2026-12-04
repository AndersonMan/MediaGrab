package com.mediagrab.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediagrab.app.data.DownloadItem
import com.mediagrab.app.data.DownloadStatus
import com.mediagrab.app.ui.DownloaderViewModel

@Composable
fun DownloadsScreen(vm: DownloaderViewModel) {
    val items by vm.items.collectAsState()

    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Aucun telechargement pour l'instant",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        TextButton(
            onClick = { vm.clearFinished() },
            modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp)
        ) { Text("Nettoyer les termines") }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }) { item ->
                DownloadRow(item, vm)
            }
        }
    }
}

@Composable
private fun DownloadRow(item: DownloadItem, vm: DownloaderViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${item.kind.name.lowercase()} • ${item.outputFormat.uppercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                when (item.status) {
                    DownloadStatus.RUNNING -> {
                        LinearProgressIndicator(
                            progress = (item.progress / 100f).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${item.progress.toInt()}%  ${item.speedLabel}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    DownloadStatus.QUEUED ->
                        Text("En attente...", style = MaterialTheme.typography.labelSmall)
                    DownloadStatus.COMPLETED ->
                        StatusLine(Icons.Default.CheckCircle, Color(0xFF2E7D32), "Termine")
                    DownloadStatus.FAILED ->
                        StatusLine(Icons.Default.Error, MaterialTheme.colorScheme.error,
                            item.errorMessage ?: "Echec")
                    DownloadStatus.CANCELED ->
                        StatusLine(Icons.Default.Cancel,
                            MaterialTheme.colorScheme.onSurfaceVariant, "Annule")
                }
            }

            when (item.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED ->
                    IconButton(onClick = { vm.cancel(item.id) }) {
                        Icon(Icons.Default.Cancel, contentDescription = "Annuler")
                    }
                else ->
                    IconButton(onClick = { vm.remove(item.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Supprimer")
                    }
            }
        }
    }
}

@Composable
private fun StatusLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint,
            modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
