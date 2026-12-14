package com.zanqy.stickerstudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zanqy.stickerstudio.model.StickerPack
import java.io.File

@Composable
fun HomeScreen(
    packs: List<StickerPack>,
    fileFor: (String, String) -> File,
    onCreatePack: (String) -> Unit,
    onOpenPack: (StickerPack) -> Unit,
    onAddSticker: (StickerPack) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    Scaffold(containerColor = Paper) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            DotGrid(Modifier.matchParentSize())

            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                item { HeroHeader(onCreate = { draftName = ""; showCreate = true }) }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "PAKET STIKER",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSoft
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .height(1.5.dp)
                                .weight(1f)
                                .background(Ink.copy(alpha = 0.25f))
                        )
                        if (packs.isNotEmpty()) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${packs.size} paket",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSoft
                            )
                        }
                    }
                }

                if (packs.isEmpty()) {
                    item { EmptySheet(onCreate = { draftName = ""; showCreate = true }) }
                } else {
                    items(packs, key = { it.id }) { pack ->
                        PackCard(
                            pack = pack,
                            trayFile = pack.tray?.let { fileFor(pack.id, it) },
                            fileFor = fileFor,
                            onClick = { onOpenPack(pack) },
                            onQuickAdd = { onAddSticker(pack) }
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Semua diproses di HP ini. Tidak ada internet, tidak ada iklan, tidak ada akun.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft
                    )
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFFFFFBF2),
            title = {
                Text("Nama paket", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(40) },
                    singleLine = true,
                    placeholder = { Text("Misal: Reaksi keseharian") },
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreatePack(draftName.trim().ifBlank { "Paket baru" })
                    showCreate = false
                }) { Text("Buat", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Batal", color = InkSoft) }
            }
        )
    }
}

@Composable
private fun HeroHeader(onCreate: () -> Unit) {
    Column(Modifier.padding(top = 20.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Sun)
                        .border(2.dp, Ink, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Face, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("STUDIO STIKER", style = MaterialTheme.typography.labelMedium)
            }
            Tag("Tanpa iklan", background = Lime, rotation = 2f)
        }

        Spacer(Modifier.height(22.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag("100% lokal", background = Sky, rotation = -3f)
            Tag("di HP ini", background = Sun, rotation = 2f)
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "Stiker sendiri,\ntanpa drama.",
            style = MaterialTheme.typography.displaySmall,
            color = Ink
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Pilih foto, potong, hapus latar, lalu kirim ke WhatsApp.\nSemua di dalam HP, nol iklan.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSoft
        )

        Spacer(Modifier.height(18.dp))

        ChunkyButton(
            text = "Paket baru",
            icon = Icons.Outlined.Add,
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmptySheet(onCreate: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .inkCard(background = Color(0xFFFFFBF2))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(PaperDeep)
                .border(2.dp, Ink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.ContentCut, contentDescription = null, tint = Ink, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("Belum ada paket stiker", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "Satu paket isi minimal 3 stiker, lalu bisa langsung dikirim ke WhatsApp.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSoft
        )
        Spacer(Modifier.height(16.dp))
        ChunkyButton(
            text = "Mulai paket pertama",
            icon = Icons.Outlined.Add,
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PackCard(
    pack: StickerPack,
    trayFile: File?,
    fileFor: (String, String) -> File,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val count = pack.stickers.size
    Row(
        Modifier
            .fillMaxWidth()
            .inkCard(background = Color(0xFFFFFBF2))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tumpukan stiker: tray + dua stiker berikutnya, masing-masing miring dikit.
        Box(
            Modifier.size(74.dp),
            contentAlignment = Alignment.Center
        ) {
            val extra = pack.stickers.filter { it.file != pack.tray }.take(2)
            extra.getOrNull(1)?.let {
                StickerThumb(
                    file = fileFor(pack.id, it.file),
                    modifier = Modifier
                        .size(56.dp)
                        .offset(x = 6.dp, y = (-2).dp)
                        .rotate(9f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, Ink, RoundedCornerShape(12.dp))
                )
            }
            extra.getOrNull(0)?.let {
                StickerThumb(
                    file = fileFor(pack.id, it.file),
                    modifier = Modifier
                        .size(58.dp)
                        .offset(x = (-6).dp, y = 2.dp)
                        .rotate(-8f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, Ink, RoundedCornerShape(12.dp))
                )
            }
            StickerThumb(
                file = trayFile,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, Ink, RoundedCornerShape(14.dp))
                    .background(Color(0xFFFFFDF8))
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                pack.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val ready = count >= 3
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (ready) Lime else Sun)
                        .border(1.dp, Ink, CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        count == 0 -> "belum ada stiker"
                        ready -> "$count stiker · siap dikirim"
                        else -> "$count stiker · butuh ${3 - count} lagi"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Tombol cepat: tambah stiker tanpa harus buka paket.
        Box(
            Modifier
                .size(42.dp)
                .hardShadow(offset = 3.dp, corner = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Lime)
                .border(2.dp, Ink, RoundedCornerShape(14.dp))
                .clickable(onClick = onQuickAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.AddAPhoto, contentDescription = "Tambah stiker", tint = Ink, modifier = Modifier.size(21.dp))
        }
    }
}
