package com.zanqy.stickerstudio.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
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
                val raw = result.data?.getStringExtra("validation_error")
                sendError = raw?.takeIf { it.isNotBlank() }
                    ?: "WhatsApp menutup permintaan tanpa pesan. Biasanya karena WhatsApp belum login, atau versinya belum mendukung paket pihak ketiga."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        pack.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Menu")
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                val enough = pack.stickers.size >= StickerStore.MIN_STICKERS_FOR_WHATSAPP
                if (linked) {
                    Text(
                        "Sudah terpasang di WhatsApp.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                if (!enough) {
                    Text(
                        "Minimal ${StickerStore.MIN_STICKERS_FOR_WHATSAPP} stiker supaya bisa dipakai di WhatsApp.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (pack.stickers.size >= StickerStore.MAX_STICKERS_PER_PACK) {
                                fullPack = true
                            } else {
                                onAddSticker()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Tambah stiker")
                    }
                    Button(
                        onClick = { sendToWhatsApp(context, pack, sendLauncher::launch) },
                        enabled = enough,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Ke WhatsApp")
                    }
                }
            }
        }
    ) { inner ->
        if (pack.stickers.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Belum ada stiker.\nTekan \u201CTambah stiker\u201D, pilih foto, lalu potong.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                .height(112.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xCCFFFFFF))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(
                                onClick = { deletingSticker = sticker },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Hapus stiker",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Ganti nama paket") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(40) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameDraft.trim()
                    if (name.isNotBlank()) {
                        store.renamePack(pack.id, name)
                        onChanged()
                    }
                    renaming = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Batal") } }
        )
    }

    if (confirmDeletePack) {
        AlertDialog(
            onDismissRequest = { confirmDeletePack = false },
            title = { Text("Hapus paket?") },
            text = { Text("\u201C${pack.name}\u201D dan ${pack.stickers.size} stiker di dalamnya akan dihapus permanen.") },
            confirmButton = {
                TextButton(onClick = {
                    store.deletePack(pack.id)
                    confirmDeletePack = false
                    onDeleted()
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeletePack = false }) { Text("Batal") } }
        )
    }

    deletingSticker?.let { sticker ->
        AlertDialog(
            onDismissRequest = { deletingSticker = null },
            title = { Text("Hapus stiker ini?") },
            text = { Text("Stiker dihapus dari paket. Tindakan ini tidak bisa dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteSticker(pack.id, sticker.file)
                    deletingSticker = null
                    onChanged()
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingSticker = null }) { Text("Batal") } }
        )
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
            title = { Text("WhatsApp menolak paket") },
            text = {
                Column {
                    Text("Pesan dari WhatsApp:")
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { sendError = null }) { Text("Tutup") } }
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
