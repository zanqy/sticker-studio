package com.zanqy.stickerstudio.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zanqy.stickerstudio.data.StickerStore
import com.zanqy.stickerstudio.ml.Segmenter
import com.zanqy.stickerstudio.model.EditorState
import com.zanqy.stickerstudio.model.TextLayer
import com.zanqy.stickerstudio.util.Bitmaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Mode { Crop, Lasso, Text }

private val SWATCHES = listOf(
    null,
    0xFFFFFFFF.toInt(),
    0xFF111111.toInt(),
    0xFFF5C542.toInt(),
    0xFFC03B21.toInt(),
    0xFF3F6B4E.toInt(),
    0xFF2F6FB5.toInt(),
    0xFFE27AB8.toInt()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    store: StickerStore,
    packId: String,
    uri: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val segmenter = remember { Segmenter() }
    DisposableEffect(Unit) { onDispose { segmenter.close() } }

    var state by remember { mutableStateOf<EditorState?>(null) }
    var mode by remember { mutableStateOf(Mode.Crop) }
    var busy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    var textDialog by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var textSize by remember { mutableStateOf(0.14f) }
    var textColor by remember { mutableStateOf(0xFFFFFFFF.toInt()) }

    LaunchedEffect(uri) {
        android.util.Log.d("StickerStudio", "editor open uri=$uri")
        val loaded = withContext(Dispatchers.IO) {
            runCatching { Bitmaps.load(context, android.net.Uri.parse(uri)) }
                .onFailure { android.util.Log.e("StickerStudio", "load gagal", it) }
                .getOrNull()
        }
        android.util.Log.d("StickerStudio", "bitmap loaded=${loaded?.width}x${loaded?.height}")
        if (loaded == null) {
            loadError = true
        } else {
            state = EditorState(bitmap = loaded)
        }
    }

    val current = state
    val dirty = current != null && (
        current.scale != 1f || current.dx != 0f || current.dy != 0f ||
            current.lasso.isNotEmpty() || current.texts.isNotEmpty() ||
            current.bgColor != null || current.useMask
        )

    fun requestClose() {
        if (dirty) confirmDiscard = true else onClose()
    }

    BackHandler { requestClose() }

    val previewPx = 460
    val preview by produceState<ImageBitmap?>(initialValue = null, key1 = current?.renderKey) {
        val s = current ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { Bitmaps.render(s, previewPx).asImageBitmap() }.getOrNull()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Stiker baru", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = { requestClose() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Batal")
                    }
                },
                actions = {
                    TextButton(
                        enabled = current != null && !saving && !busy,
                        onClick = {
                            if (saving) return@TextButton
                            val s = current ?: return@TextButton
                            saving = true
                            scope.launch {
                                val out = withContext(Dispatchers.Default) { Bitmaps.render(s, 512) }
                                val item = withContext(Dispatchers.IO) { store.addSticker(packId, out) }
                                saving = false
                                if (item != null) {
                                    Toast.makeText(context, "Stiker tersimpan.", Toast.LENGTH_SHORT).show()
                                    onClose()
                                } else {
                                    saveError = true
                                }
                            }
                        }
                    ) { Text(if (saving) "Menyimpan…" else "Simpan") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .navigationBarsPadding()
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    CheckerBoard(Modifier.matchParentSize(), cell = 12.dp)
                    preview?.let {
                        androidx.compose.foundation.Image(
                            bitmap = it,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (loadError) {
                        Column(
                            Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Foto tidak bisa dibaca", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Formatnya mungkin tidak didukung. Coba pilih foto lain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(onClick = onClose) { Text("Kembali") }
                        }
                    } else if (current == null) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (busy) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Color(0x66FFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(10.dp))
                                Text("Memotong latar…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (mode == Mode.Lasso && current != null) {
                        Canvas(Modifier.matchParentSize()) {
                            if (current.lasso.size > 1) {
                                val path = Path()
                                current.lasso.forEachIndexed { i, p ->
                                    if (i == 0) path.moveTo(p.x * size.width, p.y * size.height)
                                    else path.lineTo(p.x * size.width, p.y * size.height)
                                }
                                drawPath(path, Color(0xFFFF3B30), style = Stroke(width = 4f, cap = StrokeCap.Round))
                            }
                        }
                    }
                    if (current != null && mode != Mode.Lasso) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .pointerInput(mode, current.selectedText) {
                                    if (mode == Mode.Crop) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val s = state ?: return@detectTransformGestures
                                            state = s.copy(
                                                scale = (s.scale * zoom).coerceIn(0.7f, 6f),
                                                dx = s.dx + pan.x / size.width,
                                                dy = s.dy + pan.y / size.height
                                            )
                                        }
                                    } else {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val s = state ?: return@detectDragGestures
                                            val id = s.selectedText ?: return@detectDragGestures
                                            state = s.copy(
                                                texts = s.texts.map {
                                                    if (it.id == id) it.copy(
                                                        nx = (it.nx + drag.x / size.width).coerceIn(0.05f, 0.95f),
                                                        ny = (it.ny + drag.y / size.height).coerceIn(0.05f, 0.95f)
                                                    ) else it
                                                }
                                            )
                                        }
                                    }
                                }
                        )
                    }
                    if (current != null && mode == Mode.Lasso) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { pos ->
                                            val s = state ?: return@detectDragGestures
                                            state = s.copy(
                                                lasso = listOf(
                                                    Offset(pos.x / size.width, pos.y / size.height)
                                                )
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val s = state ?: return@detectDragGestures
                                            state = s.copy(
                                                lasso = s.lasso + Offset(
                                                    change.position.x / size.width,
                                                    change.position.y / size.height
                                                )
                                            )
                                        }
                                    )
                                }
                        )
                    }
                }
            }

            Text(
                "Hasil akhir 512 × 512 · WebP · di bawah 100 KB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolChip(Icons.Outlined.AutoFixHigh, "Hapus latar", current?.useMask == true) {
                    val s = state ?: return@ToolChip
                    if (s.masked != null) {
                        state = s.copy(useMask = !s.useMask)
                    } else {
                        busy = true
                        scope.launch {
                            val mask = segmenter.mask(s.bitmap)
                            val masked = mask?.let { withContext(Dispatchers.Default) { Bitmaps.withMask(s.bitmap, it) } }
                            busy = false
                            if (masked == null) {
                                Toast.makeText(context, "Tidak ada orang terdeteksi di foto ini.", Toast.LENGTH_LONG).show()
                            } else {
                                state = s.copy(masked = masked, useMask = true)
                            }
                        }
                    }
                }
                ToolChip(Icons.Outlined.Gesture, "Potong bebas", mode == Mode.Lasso) {
                    mode = if (mode == Mode.Lasso) Mode.Crop else Mode.Lasso
                }
                ToolChip(Icons.Outlined.TextFields, "Teks", mode == Mode.Text) {
                    mode = if (mode == Mode.Text) Mode.Crop else Mode.Text
                }
                ToolChip(Icons.Outlined.RestartAlt, "Reset", false) {
                    val s = state ?: return@ToolChip
                    state = s.copy(scale = 1f, dx = 0f, dy = 0f, lasso = emptyList(), texts = emptyList())
                    mode = Mode.Crop
                }
            }

            Spacer(Modifier.height(10.dp))

            when (mode) {
                Mode.Crop -> Unit
                Mode.Lasso -> Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Gambar garis mengelilingi bagian yang disimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        val s = state ?: return@TextButton
                        state = s.copy(lassoInverted = !s.lassoInverted)
                    }) { Text(if (current?.lassoInverted == true) "Luar" else "Dalam") }
                    TextButton(onClick = {
                        val s = state ?: return@TextButton
                        state = s.copy(lasso = emptyList())
                    }) { Text("Hapus garis") }
                }

                Mode.Text -> Column(Modifier.padding(horizontal = 18.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        current?.texts?.forEach { t ->
                            val selected = current.selectedText == t.id
                            Text(
                                t.text.take(14),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .pointerInput(t.id) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val s = state ?: return@detectDragGestures
                                            state = s.copy(
                                                selectedText = t.id,
                                                texts = s.texts.map {
                                                    if (it.id == t.id) it.copy(
                                                        nx = (it.nx + drag.x / size.width).coerceIn(0.05f, 0.95f),
                                                        ny = (it.ny + drag.y / size.height).coerceIn(0.05f, 0.95f)
                                                    ) else it
                                                }
                                            )
                                        }
                                    }
                            )
                        }
                        TextButton(onClick = {
                            textDraft = ""
                            textDialog = true
                        }) { Text("+ Teks") }
                        if (!current?.texts.isNullOrEmpty()) {
                            TextButton(onClick = {
                                val s = state ?: return@TextButton
                                val id = s.selectedText ?: s.texts.lastOrNull()?.id
                                state = s.copy(
                                    texts = s.texts.filterNot { it.id == id },
                                    selectedText = null
                                )
                            }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Latar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SWATCHES.forEach { color ->
                    val selected = current?.bgColor == color
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (color == null) Color(0xFFF1ECE2) else Color(color))
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .pointerInput(color) {
                                detectTapGestures {
                                    val s = state ?: return@detectTapGestures
                                    state = s.copy(bgColor = color)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (color == null) {
                            Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    if (saveError) {
        AlertDialog(
            onDismissRequest = { saveError = false },
            title = { Text("Gagal menyimpan") },
            text = {
                Text(
                    "Paket maksimal ${StickerStore.MAX_STICKERS_PER_PACK} stiker, dan tiap stiker harus " +
                        "bisa dikompres di bawah 100 KB. Coba sederhanakan gambar atau hapus satu stiker dulu."
                )
            },
            confirmButton = { TextButton(onClick = { saveError = false }) { Text("Oke") } }
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Buang perubahan?") },
            text = { Text("Stiker ini belum disimpan. Potongan, teks, dan warna latarnya akan hilang.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onClose()
                }) { Text("Buang", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Lanjut edit") }
            }
        )
    }

    if (textDialog) {
        AlertDialog(
            onDismissRequest = { textDialog = false },
            title = { Text("Tambah teks") },
            text = {
                Column {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it.take(60) },
                        placeholder = { Text("Tulis sesuatu…") },
                        singleLine = false,
                        maxLines = 3
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Ukuran", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = textSize,
                        onValueChange = { textSize = it },
                        valueRange = 0.06f..0.30f
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0xFFFFFFFF.toInt(),
                            0xFF111111.toInt(),
                            0xFFF5C542.toInt(),
                            0xFFC03B21.toInt(),
                            0xFF3F6B4E.toInt(),
                            0xFF2F6FB5.toInt()
                        ).forEach { c ->
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(
                                        if (textColor == c) 2.dp else 1.dp,
                                        if (textColor == c) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .pointerInput(c) {
                                        detectTapGestures { textColor = c }
                                    }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val s = state
                    if (s != null && textDraft.isNotBlank()) {
                        val layer = TextLayer(
                            id = System.currentTimeMillis(),
                            text = textDraft.trim(),
                            sizeFrac = textSize,
                            color = textColor
                        )
                        state = s.copy(texts = s.texts + layer, selectedText = layer.id)
                        mode = Mode.Text
                    }
                    textDialog = false
                }) { Text("Tambah") }
            },
            dismissButton = { TextButton(onClick = { textDialog = false }) { Text("Batal") } }
        )
    }
}