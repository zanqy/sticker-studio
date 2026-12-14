package com.zanqy.stickerstudio

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.zanqy.stickerstudio.data.StickerStore
import com.zanqy.stickerstudio.model.StickerPack
import com.zanqy.stickerstudio.ui.EditorScreen
import com.zanqy.stickerstudio.ui.HomeScreen
import com.zanqy.stickerstudio.ui.PackScreen
import com.zanqy.stickerstudio.ui.StudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme {
                StudioApp()
            }
        }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Pack(val id: String) : Screen
    data class Editor(val packId: String, val uri: String) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = { s ->
        when (s) {
            is Screen.Home -> "home"
            is Screen.Pack -> "pack|" + s.id
            is Screen.Editor -> "editor|" + s.packId + "|" + s.uri
        }
    },
    restore = { v ->
        val parts = v.split("|", limit = 3)
        when (parts.firstOrNull()) {
            "pack" -> Screen.Pack(parts.getOrElse(1) { "" })
            "editor" -> Screen.Editor(parts.getOrElse(1) { "" }, parts.getOrElse(2) { "" })
            else -> Screen.Home
        }
    }
)

@Composable
private fun StudioApp() {
    val context = LocalContext.current
    val store = remember { StickerStore(context) }
    var packs by remember { mutableStateOf(store.load()) }
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Home) }
    var pendingPack by rememberSaveable { mutableStateOf<String?>(null) }

    fun refresh() {
        packs = store.load()
    }

    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val packId = pendingPack
        pendingPack = null
        if (uri != null && packId != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = File(context.cacheDir, "masuk_" + System.currentTimeMillis() + ".img")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("stream kosong")
                        if (file.length() < 100) error("file kosong")
                        file
                    }.onFailure {
                        Toast.makeText(context, "Gagal baca foto: ${it.message}", Toast.LENGTH_LONG).show()
                    }.getOrNull()
                }
                if (copied != null) {
                    screen = Screen.Editor(packId, Uri.fromFile(copied).toString())
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val packId = pendingPack
        if (packId != null) {
            pendingPack = packId
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    fun pickImage(packId: String) {
        pendingPack = packId
        val needsPermission = Build.VERSION.SDK_INT <= 32 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        } else {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    // Bar sistem ikut warna layar: gelap di editor, kertas di layar lain.
    val darkBars = screen is Screen.Editor
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        val color = if (darkBars) 0xFF17130E.toInt() else 0xFFF7EFDF.toInt()
        @Suppress("DEPRECATION")
        w.statusBarColor = color
        @Suppress("DEPRECATION")
        w.navigationBarColor = color
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = !darkBars
            isAppearanceLightNavigationBars = !darkBars
        }
    }

    when (val current = screen) {
        is Screen.Home -> HomeScreen(
            packs = packs,
            fileFor = { packId, fileName -> store.stickerFile(packId, fileName) },
            onCreatePack = { name ->
                val pack = store.createPack(name)
                refresh()
                screen = Screen.Pack(pack.id)
            },
            onOpenPack = { screen = Screen.Pack(it.id) },
            onAddSticker = { pack -> pickImage(pack.id) }
        )

        is Screen.Pack -> {
            val pack = packs.firstOrNull { it.id == current.id }
            if (pack == null) {
                LaunchedEffect(current.id) { screen = Screen.Home }
            } else {
                PackScreen(
                    pack = pack,
                    store = store,
                    onBack = { screen = Screen.Home },
                    onAddSticker = { pickImage(pack.id) },
                    onChanged = { refresh() },
                    onDeleted = { refresh(); screen = Screen.Home }
                )
            }
        }

        is Screen.Editor -> EditorScreen(
            store = store,
            packId = current.packId,
            uri = current.uri,
            onClose = {
                refresh()
                screen = Screen.Pack(current.packId)
            }
        )
    }
}

fun packById(packs: List<StickerPack>, id: String): StickerPack? = packs.firstOrNull { it.id == id }
