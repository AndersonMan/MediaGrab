package com.mediagrab.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediagrab.app.data.ThemeMode
import com.mediagrab.app.ui.DownloaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: DownloaderViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val updateMessage by vm.updateMessage.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(updateMessage) {
        updateMessage?.let { snackbar.showSnackbar(it); vm.clearUpdateMessage() }
    }

    // Sélecteur de dossier (SAF) + permission persistante.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            vm.updateSettings { it.copy(outputTreeUri = uri.toString()) }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // --- Apparence ---
            SectionTitle("Apparence")
            Text("Thème", style = MaterialTheme.typography.bodyMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size)
                    ) {
                        Text(when (mode) {
                            ThemeMode.SYSTEM -> "Système"
                            ThemeMode.LIGHT -> "Clair"
                            ThemeMode.DARK -> "Sombre"
                        })
                    }
                }
            }

            Divider()

            // --- Téléchargement ---
            SectionTitle("Téléchargement")
            SwitchRow(
                "Multi-thread (aria2c)",
                "Télécharge en plusieurs segments pour plus de vitesse",
                settings.useAria2c
            ) { v -> vm.updateSettings { it.copy(useAria2c = v) } }

            SwitchRow(
                "Wi-Fi uniquement",
                "Bloque les téléchargements en données mobiles",
                settings.wifiOnly
            ) { v -> vm.updateSettings { it.copy(wifiOnly = v) } }

            SwitchRow(
                "Reprise automatique",
                "Continue les téléchargements interrompus (--continue)",
                settings.resumeDownloads
            ) { v -> vm.updateSettings { it.copy(resumeDownloads = v) } }

            SwitchRow(
                "Sous-titres (vidéo)",
                "Télécharge et intègre les sous-titres si disponibles",
                settings.downloadSubtitles
            ) { v -> vm.updateSettings { it.copy(downloadSubtitles = v) } }

            if (settings.downloadSubtitles) {
                OutlinedTextField(
                    value = settings.subtitleLangs,
                    onValueChange = { v -> vm.updateSettings { it.copy(subtitleLangs = v) } },
                    label = { Text("Langues (ex: en,fr)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Divider()

            // --- Formats par défaut ---
            SectionTitle("Formats par défaut")
            FormatField("Audio", settings.defaultAudioFormat,
                listOf("mp3", "m4a", "opus", "flac", "wav")) { v ->
                vm.updateSettings { it.copy(defaultAudioFormat = v) }
            }
            FormatField("Vidéo", settings.defaultVideoFormat,
                listOf("mp4", "mkv", "webm")) { v ->
                vm.updateSettings { it.copy(defaultVideoFormat = v) }
            }

            Divider()

            // --- Dossier de sortie ---
            SectionTitle("Dossier de sortie")
            Text(
                settings.outputTreeUri?.let { "Personnalisé : $it" }
                    ?: "Par défaut : Musique/MediaGrab et Films/MediaGrab",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { folderPicker.launch(null) }) {
                    Icon(Icons.Default.Folder, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Choisir un dossier")
                }
                if (settings.outputTreeUri != null) {
                    TextButton(onClick = {
                        vm.updateSettings { it.copy(outputTreeUri = null) }
                    }) { Text("Réinitialiser") }
                }
            }

            Divider()

            // --- Maintenance ---
            SectionTitle("Maintenance")
            Button(onClick = { vm.updateYtDlp() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Update, null)
                Spacer(Modifier.width(8.dp))
                Text("Mettre à jour yt-dlp")
            }
            Text(
                "Met à jour le moteur sans republier l'app, pour suivre les changements des sites.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormatField(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.uppercase(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt.uppercase()) },
                    onClick = { onSelected(opt); expanded = false }
                )
            }
        }
    }
}
