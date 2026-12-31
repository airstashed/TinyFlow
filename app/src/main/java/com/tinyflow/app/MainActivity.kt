package com.tinyflow.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tinyflow.app.asr.TinyAsrNative
import com.tinyflow.app.data.NoteSource
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.service.DictationPhase
import com.tinyflow.app.service.OverlayService
import com.tinyflow.app.ui.screens.HomeScreen
import com.tinyflow.app.ui.screens.LanguagesScreen
import com.tinyflow.app.ui.screens.NotesScreen
import com.tinyflow.app.ui.screens.SettingsScreen
import com.tinyflow.app.ui.theme.BgDeep
import com.tinyflow.app.ui.theme.BgSurface
import com.tinyflow.app.ui.theme.BrandCyan
import com.tinyflow.app.ui.theme.TextSecondary
import com.tinyflow.app.ui.theme.TinyFlowTheme
import kotlinx.coroutines.launch

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Dictate", Icons.Rounded.Mic),
    NOTES("Notes", Icons.Rounded.Description),
    LANGUAGES("Languages", Icons.Rounded.Language),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TinyFlowApp
        setContent {
            TinyFlowTheme {
                TinyFlowRoot(app = app)
            }
        }
    }
}

@Composable
private fun TinyFlowRoot(app: TinyFlowApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by app.preferences.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    val engineState by app.asrEngine.state.collectAsStateWithLifecycle()
    val dictation by app.dictationController.uiState.collectAsStateWithLifecycle()
    val notes by app.notesRepository.notes.collectAsStateWithLifecycle()
    val fileProgress by app.dictationController.fileProgress.collectAsStateWithLifecycle()
    val fileStatus by app.dictationController.fileStatus.collectAsStateWithLifecycle()
    val installedPacks by app.modelManager.installedPacks.collectAsStateWithLifecycle()
    val downloadStates by app.modelManager.downloadStates.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var hasMicPermission by remember { mutableStateOf(hasPermission(context, Manifest.permission.RECORD_AUDIO)) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var isKeyboardEnabled by remember { mutableStateOf(isTinyFlowImeEnabled(context)) }
    var isOverlayRunning by remember { mutableStateOf(OverlayService.isRunning) }
    var storageMb by remember { mutableStateOf(app.modelManager.installedSizeMb()) }
    var reloadCounter by remember { mutableIntStateOf(0) }

    val tinyAsrVersion = remember {
        try { TinyAsrNative.nativeVersion() } catch (_: Throwable) { 0 }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            Toast.makeText(context, "Microphone permission is needed to dictate", Toast.LENGTH_SHORT).show()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val audioFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "meeting_recording"
            selectedTab = AppTab.NOTES
            app.dictationController.transcribeAudioFile(uri, name, settings) { res ->
                if (res.isSuccess) {
                    Toast.makeText(context, "Saved transcript to Notes!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        context,
                        res.exceptionOrNull()?.message ?: "Transcription failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = hasPermission(context, Manifest.permission.RECORD_AUDIO)
                hasOverlayPermission = Settings.canDrawOverlays(context)
                isKeyboardEnabled = isTinyFlowImeEnabled(context)
                isOverlayRunning = OverlayService.isRunning
                storageMb = app.modelManager.installedSizeMb()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.activePack, settings.threads, reloadCounter) {
        app.dictationController.updateSettingsSnapshot(settings)
        app.dictationController.ensureModelLoaded(settings)
        storageMb = app.modelManager.installedSizeMb()
    }

    LaunchedEffect(installedPacks) {
        storageMb = app.modelManager.installedSizeMb()
    }

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            NavigationBar(containerColor = BgSurface) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandCyan,
                            selectedTextColor = BrandCyan,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = BrandCyan.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(
                    settings = settings,
                    engineState = engineState,
                    dictation = dictation,
                    hasMicPermission = hasMicPermission,
                    hasOverlayPermission = hasOverlayPermission,
                    isKeyboardEnabled = isKeyboardEnabled,
                    isOverlayRunning = isOverlayRunning,
                    onMicToggle = {
                        if (!hasMicPermission) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            return@HomeScreen
                        }
                        if (dictation.phase == DictationPhase.LISTENING ||
                            dictation.phase == DictationPhase.PREPARING
                        ) {
                            app.dictationController.stopAndFinalize(source = NoteSource.DICTATION)
                        } else {
                            app.dictationController.startDictation(
                                fromOverlay = false,
                                source = NoteSource.DICTATION,
                                settings = settings
                            )
                        }
                    },
                    onCopy = { text ->
                        copyToClipboard(context, text)
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    onShare = { text -> shareText(context, text, "Share transcript") },
                    onClear = { app.dictationController.clearTranscript() },
                    onOpenLanguages = { selectedTab = AppTab.LANGUAGES },
                    onToggleOverlay = { enable ->
                        if (enable) {
                            if (!hasMicPermission) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                return@HomeScreen
                            }
                            if (!Settings.canDrawOverlays(context)) {
                                openOverlaySettings(context)
                                return@HomeScreen
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            ) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            OverlayService.start(context)
                            isOverlayRunning = true
                            scope.launch { app.preferences.setOverlayEnabled(true) }
                        } else {
                            OverlayService.stop(context)
                            isOverlayRunning = false
                            scope.launch { app.preferences.setOverlayEnabled(false) }
                        }
                    },
                    onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onOpenOverlaySettings = { openOverlaySettings(context) },
                    onOpenKeyboardSettings = {
                        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    },
                    onPickKeyboard = {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showInputMethodPicker()
                    }
                )

                AppTab.NOTES -> NotesScreen(
                    notes = notes,
                    fileProgress = fileProgress,
                    fileStatus = fileStatus,
                    onImportAudioFile = {
                        audioFileLauncher.launch(arrayOf("audio/*", "video/mp4"))
                    },
                    onCopy = { text ->
                        copyToClipboard(context, text)
                        Toast.makeText(context, "Copied note", Toast.LENGTH_SHORT).show()
                    },
                    onShare = { text -> shareText(context, text, "Share note") },
                    onShareMarkdown = { note ->
                        shareText(context, note.toMarkdown(), "Export Markdown")
                    },
                    onUpdateNote = { id, title, content ->
                        scope.launch { app.notesRepository.updateNote(id, title, content) }
                    },
                    onDeleteNote = { id ->
                        scope.launch { app.notesRepository.deleteNote(id) }
                    }
                )

                AppTab.LANGUAGES -> LanguagesScreen(
                    activePack = settings.activePack,
                    activeLang = settings.activeLang,
                    installedPacks = installedPacks,
                    downloadStates = downloadStates,
                    storageMb = storageMb,
                    onSelectLanguage = { packFile, langCode ->
                        scope.launch {
                            app.preferences.setActiveLanguage(packFile, langCode)
                            reloadCounter++
                            Toast.makeText(context, "Switched to $langCode", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDownloadPack = { pack ->
                        val job = scope.launch {
                            val res = app.modelManager.downloadPack(pack)
                            if (res.isSuccess) {
                                Toast.makeText(context, "Downloaded ${pack.displayName}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        app.modelManager.registerJob(pack.fileName, job)
                    },
                    onCancelDownload = { fileName -> app.modelManager.cancelDownload(fileName) },
                    onDeletePack = { fileName ->
                        if (app.modelManager.deletePack(fileName)) {
                            if (settings.activePack == fileName) {
                                scope.launch {
                                    app.preferences.setActiveLanguage("en-ru-uk.tzf", "en")
                                    reloadCounter++
                                }
                            }
                            storageMb = app.modelManager.installedSizeMb()
                        }
                    }
                )

                AppTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    tinyAsrVersion = tinyAsrVersion,
                    onUpdateSmartCleanup = { v -> scope.launch { app.preferences.setSmartCleanup(v) } },
                    onUpdateRemoveFillers = { v -> scope.launch { app.preferences.setRemoveFillers(v) } },
                    onUpdateSpokenPunctuation = { v -> scope.launch { app.preferences.setSpokenPunctuation(v) } },
                    onUpdateSelfCorrection = { v -> scope.launch { app.preferences.setSelfCorrection(v) } },
                    onUpdateAutoCapitalize = { v -> scope.launch { app.preferences.setAutoCapitalize(v) } },
                    onUpdateAutoSaveNotes = { v -> scope.launch { app.preferences.setAutoSaveNotes(v) } },
                    onUpdateHaptic = { v -> scope.launch { app.preferences.setHapticFeedback(v) } },
                    onUpdateBeam = { v -> scope.launch { app.preferences.setBeamWidth(v) } },
                    onUpdateThreads = { v -> scope.launch { app.preferences.setThreads(v) } }
                )
            }
        }
    }
}

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun isTinyFlowImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )
    context.startActivity(intent)
}

private fun shareText(context: Context, text: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("TinyFlow Transcript", text))
}
