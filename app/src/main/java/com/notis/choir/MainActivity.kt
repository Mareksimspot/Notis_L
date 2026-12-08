package com.notis.choir

import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import android.content.res.Configuration
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.notis.choir.data.Importer
import com.notis.choir.ui.AppViewModel
import com.notis.choir.ui.ConcertModeAccessDialog
import com.notis.choir.ui.ConcertsScreen
import com.notis.choir.ui.HelpScreen
import com.notis.choir.ui.Screen
import com.notis.choir.ui.ShareTargetDialog
import com.notis.choir.ui.SongsScreen
import com.notis.choir.ui.ViewerScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private var floating by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)
        floating = isInMultiWindowMode
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF2B3A67))) {
                Column(Modifier.fillMaxSize()) {
                    if (floating) FullScreenHint()
                    Box(Modifier.weight(1f)) { NotisApp(viewModel, this@MainActivity) }
                }
            }
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        floating = isInMultiWindowMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent) {
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            else -> emptyList()
        }
        viewModel.receiveShare(uris)
    }
}

@Composable
private fun NotisApp(vm: AppViewModel, activity: Activity) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    val currentConcert = (vm.screen as? Screen.Songs)?.concert
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        currentConcert?.let { vm.import(it, uris) }
    }
    val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val pdf = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf
        if (result.resultCode == Activity.RESULT_OK && pdf != null && currentConcert != null) {
            vm.import(currentConcert, listOf(pdf.uri), name = "Scan ${Importer.timestamp()}")
        }
    }
    val scanner = remember {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
        )
    }

    var showHelp by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = vm.screen != Screen.Concerts || showHelp) {
        if (showHelp) showHelp = false else vm.back()
    }

    var askConcertModeAccess by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        vm.refreshConcertMode()
        onPauseOrDispose {}
    }
    val toggleConcertMode = {
        when {
            vm.concertModeOn -> vm.setConcertMode(false)
            vm.concertModeAllowed -> vm.setConcertMode(true)
            else -> askConcertModeAccess = true
        }
    }
    if (askConcertModeAccess) {
        ConcertModeAccessDialog(
            onOpenSettings = {
                askConcertModeAccess = false
                vm.concertModeWaitingForAccess = true
                activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            onDismiss = { askConcertModeAccess = false },
        )
    }

    if (showHelp) {
        HelpScreen(onBack = { showHelp = false })
        return
    }

    when (val screen = vm.screen) {
        Screen.Concerts -> ConcertsScreen(
            concerts = vm.concerts,
            concertModeOn = vm.concertModeOn,
            onToggleConcertMode = toggleConcertMode,
            onHelp = { showHelp = true },
            snackbar = snackbar,
            onOpen = vm::openConcert,
            onCreate = { vm.openConcert(vm.createConcert(it)) },
            onRename = vm::renameConcert,
            onDelete = vm::deleteConcert,
        )
        is Screen.Songs -> SongsScreen(
            concert = screen.concert,
            songs = vm.songs,
            importing = vm.importing,
            concertModeOn = vm.concertModeOn,
            onToggleConcertMode = toggleConcertMode,
            onHelp = { showHelp = true },
            snackbar = snackbar,
            onBack = vm::back,
            onOpen = { vm.openSong(screen.concert, it) },
            onImportFiles = { pickFiles.launch(arrayOf("application/pdf", "image/*")) },
            onScan = {
                scanner.getStartScanIntent(activity)
                    .addOnSuccessListener { scan.launch(IntentSenderRequest.Builder(it).build()) }
                    .addOnFailureListener { vm.message = "The camera scanner is not available: ${it.localizedMessage}" }
            },
            onMove = { song, delta -> vm.moveSong(screen.concert, song, delta) },
            onRename = { song, name -> vm.renameSong(screen.concert, song, name) },
            onDelete = { vm.deleteSong(screen.concert, it) },
        )
        is Screen.Viewer -> {
            FullScreenSheets()
            val song = vm.songs[screen.songIndex]
            ViewerScreen(
                songs = vm.songs,
                songIndex = screen.songIndex,
                notes = vm.notesFor(song),
                piano = vm.piano,
                concertModeOn = vm.concertModeOn,
                onToggleConcertMode = toggleConcertMode,
                onSelectSong = { vm.openSong(screen.concert, it) },
                onBack = vm::back,
            )
        }
    }

    if (vm.pendingShare.isNotEmpty()) {
        ShareTargetDialog(
            fileCount = vm.pendingShare.size,
            concerts = vm.concerts,
            onPick = vm::finishShare,
            onCreate = { name: String -> vm.finishShare(vm.createConcert(name)) },
        )
    }
}

/**
 * Shown while the app runs in a floating or split-screen window, which Lenovo tablets offer for
 * any resizable app. Android 16 doesn't let tablet apps refuse it, so the app asks instead.
 */
@Composable
private fun FullScreenHint() {
    val latvian = Locale.getDefault().language == "lv"
    Surface(color = Color(0xFFFFF3CD)) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Fullscreen, null, tint = Color(0xFF6B4E00))
            Spacer(Modifier.width(12.dp))
            Text(
                if (latvian) "Notis Koristam ir paredzēta pilnekrāna režīmam. Izvērsiet logu pa visu ekrānu ar pogu loga augšmalā."
                else "Notis Koristam is made for full screen. Maximize this window with the button on its top edge.",
                color = Color(0xFF3D2C00),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Hides the system bars and keeps the screen awake while sheet music is open. */
@Composable
private fun FullScreenSheets() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
    }
}
