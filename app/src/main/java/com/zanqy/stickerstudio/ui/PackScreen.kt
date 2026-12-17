package com.zanqy.stickerstudio.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Send
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zanqy.stickerstudio.data.StickerStore
import com.zanqy.stickerstudio.model.StickerItem
import com.zanqy.stickerstudio.model.StickerPack
import com.zanqy.stickerstudio.wa.StickerContentProvider
import com.zanqy.stickerstudio.wa.WhatsAppLink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackScreen(
    pack: StickerPack,
    store: StickerStore,
    onBack: () -> Unit,
    onAddSticker: () -> Unit,
    onChanged: () -> Unit,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf(pack.name) }
    var confirmDeletePack by remember { mutableStateOf(false) }
    var deletingSticker by remember { mutableStateOf<StickerItem?>(null) }
    var sendError by remember { mutableStateOf<String?>(null) }
    var sendDone by remember { mutableStateOf(false) }
    var alreadyAdded by remember { mutableStateOf(false) }
    var linked by remember { mutableStateOf(false) }
    var fullPack by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    LaunchedEffect(pack.id, sendDone) {
        linked = WhatsAppLink.isWhitelisted(context, pack.id)
    }

    val sendLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK -> sendDone = true
            Activity.RESULT_CANCELED -> {
                // WhatsApp balas CANCELED juga saat paket sudah pernah ditambahkan,
                // atau saat dialognya ditutup (CANCEL). Jangan tuduh WhatsApp menolak.
                if (WhatsAppLink.isWhitelisted(context, pack.id)) {
                    linked = true
                    alreadyAdded = true
                } else {
                    val raw = result.data?.getStringExtra("validation_error")
                    sendError = raw?.takeIf { it.isNotBlank() }
                        ?: "Permintaan ditutup sebelum selesai. Kalau tadi kamu menekan CANCEL di WhatsApp, itu normal. Kalau belum, coba kirim lagi."
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Paper)
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .inkCard(shape = RoundedCornerShape(14.dp), background = Color(0xFFFFFBF2), shadow = 3.dp)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Kembali", tint = Ink)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("PAKET", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                    Text(
                        pack.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink
                    )
                }
                Box {
                    Box(
                        Modifier
                            .size(42.dp)
                            .inkCard(shape = RoundedCornerShape(14.dp), background = Color(0xFFFFFBF2), shadow = 3.dp)
                            .clickable { menuOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Menu", tint = Ink)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Ganti nama") },
                            onClick = {
                                menuOpen = false
                                renameDraft = pack.name
                                renaming = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus paket", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuOpen = false
                                confirmDeletePack = true
                            }
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Paper)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val enough = pack.stickers.size >= StickerStore.MIN_STICKERS_FOR_WHATSAPP
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        linked -> Tag("Tersambung WhatsApp", background = Lime)
                        enough -> Tag("Siap dikirim", background = Sky)
                        else -> Tag("Butuh ${StickerStore.MIN_STICKERS_FOR_WHATSAPP - pack.stickers.size} stiker lagi", background = Sun)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChunkyButton(
                        text = "Tambah",
                        icon = Icons.Outlined.Add,
                        onClick = {
                            if (pack.stickers.size >= StickerStore.MAX_STICKERS_PER_PACK) {
                                fullPack = true
                            } else {
                                onAddSticker()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        background = Color(0xFFFFFBF2),
                        content = Ink
                    )
                    ChunkyButton(
                        text = "Ke WhatsApp",
                        icon = Icons.Outlined.Send,
                        onClick = { sendToWhatsApp(context, pack, sendLauncher::launch) },
                        enabled = enough,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            DotGrid(Modifier.matchParentSize())

            if (pack.stickers.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .inkCard(background = Color(0xFFFFFBF2))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(PaperDeep)
                                .border(2.dp, Ink, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.ContentCut,
                                contentDescription = null,
                                tint = Ink,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Lembar ini masih kosong", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Tekan \u201CTambah\u201D, pilih foto, lalu potong sesukamu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft
                        )
                        Spacer(Modifier.height(16.dp))
                        ChunkyButton(
                            text = "Tambah stiker pertama",
                            icon = Icons.Outlined.Add,
                            onClick = onAddSticker,
                            modifier = Modifier.fillMaxWidth(),
                            background = Lime,
                            content = Ink
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                ) {
                    items(pack.stickers, key = { it.file }) { sticker ->
                        Box {
                            StickerThumb(
                                file = store.stickerFile(pack.id, sticker.file),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(118.dp)
                                    .hardShadow(offset = 3.dp, corner = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, Ink, RoundedCornerShape(16.dp))
                                    .background(Color(0xFFFFFDF8))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFFBF2))
                                    .border(1.5.dp, Ink, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                IconButton(
                                    onClick = { deletingSticker = sticker },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Hapus stiker",
                                        tint = Coral,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (fullPack) {
        AlertDialog(
            onDismissRequest = { fullPack = false },
            title = { Text("Paket sudah penuh") },
            text = {
                Text(
                    "WhatsApp membatasi ${StickerStore.MAX_STICKERS_PER_PACK} stiker per paket. " +
                        "Hapus satu stiker dulu, atau buat paket baru."
                )
            },
            confirmButton = { TextButton(onClick = { fullPack = false }) { Text("Oke") } }
        )
    }

    sendError?.let { err ->
        AlertDialog(
            onDismissRequest = { sendError = null },
            title = { Text("Paket belum ditambahkan") },
            text = { Text(err, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { sendError = null }) { Text("Tutup") } }
        )
    }

    if (alreadyAdded) {
        AlertDialog(
            onDismissRequest = { alreadyAdded = false },
            title = { Text("Sudah ada di WhatsApp") },
            text = {
                Text(
                    "Paket \"" + pack.name + "\" sudah tersambung ke WhatsApp. " +
                        "Buka ikon emoji di kolom chat, lalu pilih tab stiker untuk memakainya."
                )
            },
            confirmButton = { TextButton(onClick = { alreadyAdded = false }) { Text("Oke") } }
        )
    }

    if (sendDone) {
        AlertDialog(
            onDismissRequest = { sendDone = false },
            title = { Text("Paket terkirim") },
            text = {
                Text(
                    "Buka WhatsApp, ketuk ikon emoji di kolom chat, pilih tab stiker, lalu tombol + di kanan untuk melihat paket \"" +
                        pack.name + "\"."
                )
            },
            confirmButton = { TextButton(onClick = { sendDone = false }) { Text("Oke") } }
        )
    }
}

private fun sendToWhatsApp(
    context: Context,
    pack: StickerPack,
    launch: (Intent) -> Unit
) {
    val consumer = isInstalled(context, "com.whatsapp")
    val business = isInstalled(context, "com.whatsapp.w4b")
    if (!consumer && !business) {
        Toast.makeText(context, "WhatsApp belum terpasang di HP ini.", Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.whatsapp"))
            )
        }
        return
    }

    val base = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
        putExtra("sticker_pack_id", pack.id)
        putExtra("sticker_pack_authority", StickerContentProvider.AUTHORITY)
        putExtra("sticker_pack_name", pack.name)
    }

    try {
        when {
            consumer && business -> launch(Intent.createChooser(base, "Tambahkan ke WhatsApp"))
            consumer -> launch(Intent(base).setPackage("com.whatsapp"))
            else -> launch(Intent(base).setPackage("com.whatsapp.w4b"))
        }
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada WhatsApp yang bisa menerima paket ini.", Toast.LENGTH_LONG).show()
    }
}

private fun isInstalled(context: Context, pkg: String): Boolean = runCatching {
    context.packageManager.getPackageInfo(pkg, 0)
    true
}.getOrDefault(false)
