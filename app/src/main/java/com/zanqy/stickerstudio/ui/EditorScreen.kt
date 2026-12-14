package com.zanqy.stickerstudio.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zanqy.stickerstudio.data.StickerStore
import com.zanqy.stickerstudio.ml.Segmenter
import com.zanqy.stickerstudio.model.EditorState
import com.zanqy.stickerstudio.model.TextLayer
import com.zanqy.stickerstudio.util.Bitmaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Mode { Crop, Lasso, Text }

private val BG_SWATCHES = listOf(
    null,
    0xFFFFFFFF.toInt(),
    0xFF111111.toInt(),
    0xFFF5C542.toInt(),
    0xFFC03B21.toInt(),
    0xFF3F6B4E.toInt(),
    0xFF2F6FB5.toInt(),
    0xFFE27AB8.toInt()
)

private val TEXT_COLORS = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111111.toInt(),
    0xFFF5C542.toInt(),
    0xFFC03B21.toInt(),
    0xFF3F6B4E.toInt(),
    0xFF2F6FB5.toInt()
)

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
    val textFocus = remember { FocusRequester() }

    LaunchedEffect(uri) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { Bitmaps.load(context, Uri.parse(uri)) }.getOrNull()
        }
        if (loaded == null) loadError = true else state = EditorState(bitmap = loaded)
    }

    val current = state
    val dirty = current != null && (
        current.scale != 1f || current.dx != 0f || current.dy != 0f ||
            current.lasso.isNotEmpty() || current.texts.any { it.text.isNotBlank() } ||
            current.bgColor != null || current.useMask
        )

    fun requestClose() {
        if (dirty) confirmDiscard = true else onClose()
    }
    BackHandler { requestClose() }

    // Minta keyboard muncul setelah panel teks benar-benar ter-compose.
    LaunchedEffect(mode, current?.selectedText) {
        if (mode == Mode.Text) {
            kotlinx.coroutines.delay(180)
            runCatching { textFocus.requestFocus() }
        }
    }

    val preview by produceState<ImageBitmap?>(null, current?.renderKey) {
        val s = current ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { Bitmaps.render(s, 460).asImageBitmap() }.getOrNull()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Mat)
    ) {
        DotGrid(Modifier.matchParentSize(), color = Color(0x14FFFFFF), step = 26.dp)

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ---------- header ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF231D16))
                        .border(1.5.dp, Color(0x33FFFFFF), CircleShape)
                        .clickable { requestClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Batal", tint = Color(0xFFF6EEDF))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("STIKER BARU", style = MaterialTheme.typography.labelSmall, color = Color(0x66F6EEDF))
                    Text(
                        "Potong & tempel",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFF6EEDF)
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (saving || busy || current == null) Color(0xFF3A3128) else Coral)
                        .border(1.5.dp, Color(0xFF0D0A07), RoundedCornerShape(14.dp))
                        .clickable(enabled = current != null && !saving && !busy) {
                            if (saving) return@clickable
                            val s = current ?: return@clickable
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
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Text(
                        if (saving) "Menyimpan…" else "Simpan",
                        color = if (saving || busy || current == null) Color(0xFF8A7F6D) else Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // ---------- preview ----------
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF241E17))
                        .border(2.dp, Color(0xFF3A3128), RoundedCornerShape(24.dp))
                ) {
                    CheckerBoard(Modifier.matchParentSize(), cell = 13.dp)

                    if (loadError) {
                        Column(
                            Modifier
                                .matchParentSize()
                                .background(Paper)
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Foto tidak bisa dibaca", style = MaterialTheme.typography.titleLarge, color = Ink)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Formatnya mungkin tidak didukung. Coba pilih foto lain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSoft
                            )
                            Spacer(Modifier.height(18.dp))
                            ChunkyButton(text = "Kembali", onClick = onClose)
                        }
                    } else if (current == null) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Coral)
                        }
                    } else {
                        preview?.let {
                            Image(
                                bitmap = it,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    if (busy) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Color(0xAA17130E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Lime)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "Memotong latar…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFF6EEDF)
                                )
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
                                drawPath(path, Lime, style = Stroke(width = 5f, cap = StrokeCap.Round))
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
                                                lasso = listOf(Offset(pos.x / size.width, pos.y / size.height))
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

            // ---------- dock ----------
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Paper)
                    .border(2.dp, Ink, RoundedCornerShape(30.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DockTool(
                        icon = Icons.Outlined.AutoFixHigh,
                        label = "Latar",
                        active = current?.useMask == true,
                        modifier = Modifier.weight(1f)
                    ) {
                        val s = state ?: return@DockTool
                        if (s.masked != null) {
                            state = s.copy(useMask = !s.useMask)
                        } else {
                            busy = true
                            scope.launch {
                                val mask = segmenter.mask(s.bitmap)
                                val masked = mask?.let {
                                    withContext(Dispatchers.Default) { Bitmaps.withMask(s.bitmap, it) }
                                }
                                busy = false
                                if (masked == null) {
                                    Toast.makeText(
                                        context,
                                        "Tidak ada orang terdeteksi di foto ini.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    state = s.copy(masked = masked, useMask = true)
                                }
                            }
                        }
                    }
                    DockTool(
                        icon = Icons.Outlined.Gesture,
                        label = "Potong",
                        active = mode == Mode.Lasso,
                        modifier = Modifier.weight(1f)
                    ) { mode = if (mode == Mode.Lasso) Mode.Crop else Mode.Lasso }
                    DockTool(
                        icon = Icons.Outlined.TextFields,
                        label = "Teks",
                        active = mode == Mode.Text,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (mode == Mode.Text) {
                            mode = Mode.Crop
                        } else {
                            val s = state ?: return@DockTool
                            mode = Mode.Text
                            val existing = s.texts.firstOrNull()
                            if (existing == null) {
                                val layer = TextLayer(
                                    id = System.currentTimeMillis(),
                                    text = "",
                                    sizeFrac = 0.14f,
                                    color = 0xFFFFFFFF.toInt()
                                )
                                state = s.copy(texts = listOf(layer), selectedText = layer.id)
                            } else {
                                state = s.copy(selectedText = s.selectedText ?: existing.id)
                            }
                            runCatching { textFocus.requestFocus() }
                        }
                    }
                    DockTool(
                        icon = Icons.Outlined.RestartAlt,
                        label = "Reset",
                        active = false,
                        modifier = Modifier.weight(1f)
                    ) {
                        val s = state ?: return@DockTool
                        state = s.copy(
                            scale = 1f, dx = 0f, dy = 0f, lasso = emptyList(), texts = emptyList(),
                            selectedText = null
                        )
                        mode = Mode.Crop
                    }
                }

                if (mode == Mode.Lasso) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Gambar garis mengelilingi bagian yang disimpan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val s = state ?: return@TextButton
                            state = s.copy(lassoInverted = !s.lassoInverted)
                        }) {
                            Text(
                                if (current?.lassoInverted == true) "Simpan luar" else "Simpan dalam",
                                color = Coral,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        TextButton(onClick = {
                            val s = state ?: return@TextButton
                            state = s.copy(lasso = emptyList())
                        }) { Text("Hapus garis", color = InkSoft) }
                    }
                }

                if (mode == Mode.Text && current != null) {
                    val selected = current.texts.firstOrNull { it.id == current.selectedText }
                        ?: current.texts.firstOrNull()
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFFFFBF2))
                                .border(2.dp, Ink, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (selected == null || selected.text.isEmpty()) {
                                Text("Tulis di sini…", color = InkSoft, style = MaterialTheme.typography.bodyLarge)
                            }
                            BasicTextField(
                                value = selected?.text.orEmpty(),
                                onValueChange = { value ->
                                    val s = state ?: return@BasicTextField
                                    val id = selected?.id ?: return@BasicTextField
                                    state = s.copy(
                                        texts = s.texts.map {
                                            if (it.id == id) it.copy(text = value.take(60)) else it
                                        }
                                    )
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Ink,
                                    fontSize = 16.sp,
                                    fontFamily = Body,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(Coral),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(textFocus)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFFFFBF2))
                                .border(2.dp, Ink, RoundedCornerShape(14.dp))
                                .clickable {
                                    val s = state ?: return@clickable
                                    val id = selected?.id ?: return@clickable
                                    state = s.copy(
                                        texts = s.texts.filterNot { it.id == id },
                                        selectedText = null
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus teks", tint = Coral)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TEXT_COLORS.forEach { c ->
                                val isSel = selected?.color == c
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(
                                            if (isSel) 2.5.dp else 1.5.dp,
                                            if (isSel) Coral else Ink,
                                            CircleShape
                                        )
                                        .clickable {
                                            val s = state ?: return@clickable
                                            val id = selected?.id ?: return@clickable
                                            state = s.copy(
                                                texts = s.texts.map {
                                                    if (it.id == id) it.copy(color = c) else it
                                                }
                                            )
                                        }
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${(((selected?.sizeFrac ?: 0.14f) - 0.06f) / 0.24f * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSoft
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            androidx.compose.material3.Slider(
                                value = selected?.sizeFrac ?: 0.14f,
                                onValueChange = { v ->
                                    val s = state ?: return@Slider
                                    val id = selected?.id ?: return@Slider
                                    state = s.copy(
                                        texts = s.texts.map {
                                            if (it.id == id) it.copy(sizeFrac = v) else it
                                        }
                                    )
                                },
                                valueRange = 0.06f..0.30f,
                                colors = androidx.compose.material3.SliderDefaults.colors(
                                    thumbColor = Coral,
                                    activeTrackColor = Coral,
                                    inactiveTrackColor = Color(0x331B1610)
                                )
                            )
                        }
                    }
                }

                // warna latar + info ukuran (disembunyikan saat mengetik biar dock ringkas)
                if (mode != Mode.Text) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Latar", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                    Spacer(Modifier.width(10.dp))
                    Row(
                        Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BG_SWATCHES.forEach { color ->
                            val selected = current?.bgColor == color
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (color == null) Color(0xFFF1ECE2) else Color(color))
                                    .border(
                                        if (selected) 2.5.dp else 1.5.dp,
                                        if (selected) Coral else Ink,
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
                                    Text("×", color = InkSoft, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Hasil 512×512 WebP · di bawah 100 KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9A8E7A)
                )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (saveError) {
        AlertDialog(
            onDismissRequest = { saveError = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFFFFFBF2),
            title = { Text("Gagal menyimpan", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Paket maksimal ${StickerStore.MAX_STICKERS_PER_PACK} stiker, dan tiap stiker harus " +
                        "bisa dikompres di bawah 100 KB. Coba sederhanakan gambar atau hapus satu stiker dulu."
                )
            },
            confirmButton = { TextButton(onClick = { saveError = false }) { Text("Oke", color = Coral) } }
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFFFFFBF2),
            title = { Text("Buang perubahan?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Stiker ini belum disimpan. Potongan, teks, dan warna latarnya akan hilang.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onClose()
                }) { Text("Buang", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Lanjut edit", color = Ink) }
            }
        )
    }
}

@Composable
private fun DockTool(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (active) Coral else Color(0xFFFFFBF2))
                .border(2.dp, Ink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) Color.White else Ink,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Ink,
            maxLines = 1
        )
    }
}
