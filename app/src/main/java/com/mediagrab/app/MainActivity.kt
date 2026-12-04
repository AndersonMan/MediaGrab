package com.mediagrab.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediagrab.app.data.SettingsRepository
import com.mediagrab.app.data.ThemeMode
import com.mediagrab.app.ui.DownloaderViewModel
import com.mediagrab.app.ui.screens.BrowserScreen
import com.mediagrab.app.ui.screens.DownloadsScreen
import com.mediagrab.app.ui.screens.HomeScreen
import com.mediagrab.app.ui.screens.SettingsScreen
import com.mediagrab.app.ui.theme.MediaGrabTheme

class MainActivity : ComponentActivity() {

    private var sharedUrl by mutableStateOf<String?>(null)

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        sharedUrl = extractSharedUrl(intent)

        setContent {
            val settings by SettingsRepository.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MediaGrabTheme(darkTheme = darkTheme) {
                val vm: DownloaderViewModel = viewModel()
                MainScaffold(vm, initialUrl = sharedUrl)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedUrl = extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: Intent?): String? =
        if (intent?.action == Intent.ACTION_SEND)
            intent.getStringExtra(Intent.EXTRA_TEXT) else null

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Lien", Icons.Default.Link),
    BROWSER("Navigateur", Icons.Default.Public),
    DOWNLOADS("Fichiers", Icons.Default.Download),
    SETTINGS("Réglages", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(vm: DownloaderViewModel, initialUrl: String?) {
    var current by remember { mutableStateOf(Tab.HOME) }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            current = Tab.HOME
            vm.resolve(initialUrl)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("MediaGrab") }) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab,
                        onClick = { current = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            when (current) {
                Tab.HOME -> HomeScreen(vm)
                Tab.BROWSER -> BrowserScreen(vm)
                Tab.DOWNLOADS -> DownloadsScreen(vm)
                Tab.SETTINGS -> SettingsScreen(vm)
            }
        }
    }
}
