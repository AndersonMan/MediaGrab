package com.mediagrab.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mediagrab.app.data.DownloadKind
import com.mediagrab.app.data.MediaInfo
import com.mediagrab.app.ui.DownloaderViewModel
import com.mediagrab.app.ui.ResolveState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: DownloaderViewModel) {
    val clipboard = LocalClipboardManager.current
    var url by remember { mutableStateOf("") }
    val resolveState by vm.resolveState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Coller un lien", style = MaterialTheme.typography.titleLarge)
        Text(
            "Colle l'adresse d'une page ou d'un media. MediaGrab detecte le contenu et propose les formats.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("https://...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            trailingIcon = {
                IconButton(onClick = {
                    clipboard.getText()?.text?.let { url = it }
                }) { Icon(Icons.Default.ContentPaste, contentDescription = "Coller") }
            }
        )

        Button(
            onClick = { vm.resolve(url) },
            enabled = url.isNotBlank() && resolveState !is ResolveState.Loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Analyser le lien")
        }

        when (val state = resolveState) {
            is ResolveState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            is ResolveState.Error -> ErrorCard(state.message)
            is ResolveState.Success -> MediaCard(state.info, vm)
            else -> {}
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Text(
            message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun MediaCard(info: MediaInfo, vm: DownloaderViewModel) {
    val settings by vm.settings.collectAsState()
    var kind by remember { mutableStateOf(DownloadKind.VIDEO) }
    var selectedFormatId by remember { mutableStateOf<String?>(null) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (info.thumbnailUrl != null) {
                AsyncImage(
                    model = info.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            }
            Text(info.title, style = MaterialTheme.typography.titleMedium)
            info.uploader?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Choix du type de sortie
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = kind == DownloadKind.VIDEO,
                    onClick = { kind = DownloadKind.VIDEO; selectedFormatId = null },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Icon(Icons.Default.Movie, null); Spacer(Modifier.width(6.dp)); Text("Video")
                }
                SegmentedButton(
                    selected = kind == DownloadKind.AUDIO,
                    onClick = { kind = DownloadKind.AUDIO; selectedFormatId = null },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Icon(Icons.Default.Audiotrack, null); Spacer(Modifier.width(6.dp)); Text("Audio")
                }
            }

            val formats = info.formats.filter {
                if (kind == DownloadKind.AUDIO) it.isAudioOnly else !it.isAudioOnly
            }
            if (formats.isNotEmpty()) {
                Text("Qualite", style = MaterialTheme.typography.labelLarge)
                FormatDropdown(
                    formats = formats.map { it.formatId to it.label },
                    selectedId = selectedFormatId,
                    onSelected = { selectedFormatId = it }
                )
            }

            val outputFormat = if (kind == DownloadKind.AUDIO) settings.defaultAudioFormat
                else settings.defaultVideoFormat
            Button(
                onClick = { vm.download(info, kind, selectedFormatId, outputFormat) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.width(8.dp))
                Text("Telecharger en ${outputFormat.uppercase()}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormatDropdown(
    formats: List<Pair<String, String>>,
    selectedId: String?,
    onSelected: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = formats.firstOrNull { it.first == selectedId }?.second ?: "Automatique (meilleure)"

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Automatique (meilleure)") },
                onClick = { onSelected(null); expanded = false }
            )
            formats.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = { onSelected(id); expanded = false }
                )
            }
        }
    }
}
