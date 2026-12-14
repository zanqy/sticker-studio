# Sticker Studio

Pembuat stiker WhatsApp buatan sendiri: pilih foto, potong, hapus latar di dalam HP, simpan sebagai WebP 512×512, lalu kirim ke WhatsApp sebagai paket stiker.

Dibuat sebagai alternatif tanpa iklan dari app "Pembuat Stiker Untuk WhatsApp" (lihat teardown di https://zanqy.github.io/preview/sticker-maker-teardown/).

## Fitur

- Pilih foto lewat photo picker sistem (tanpa izin storage di Android 13+).
- Crop dengan geser + cubit.
- Potong bebas (lasso): gambar garis mengelilingi bagian yang mau disimpan.
- Hapus latar otomatis di dalam HP (ML Kit selfie segmentation, model ikut di APK, tanpa internet).
- Teks berlapis: ukuran, warna, geser posisi.
- Warna latar: transparan atau salah satu dari 7 warna.
- Simpan 512×512 WebP, otomatis dikompres di bawah 100 KB.
- Paket stiker: tambah, hapus, ganti nama, tray otomatis dari stiker pertama.
- Kirim ke WhatsApp lewat intent `ENABLE_STICKER_PACK` + `StickerContentProvider`,
  plus penanda "Sudah terpasang di WhatsApp" dari provider whitelist WhatsApp.

## Kontrak WhatsApp (jangan diubah asal-asalan)

Provider meniru `WhatsApp/stickers` (sampel resmi). Dua hal yang bikin WhatsApp
menolak paket secara diam-diam kalau salah:

1. Route `metadata/<packId>` harus ada, bukan cuma `metadata`.
2. Kolom stiker harus `sticker_file_name`, `sticker_emoji`,
   `sticker_accessibility_text`, `sticker_sound_file_name`.

Versi 1.0 salah di dua tempat itu, 1.1 memperbaikinya dan sudah diuji: WhatsApp
menampilkan dialog "Would you like to add ... to WhatsApp?", mengembalikan
RESULT_OK, dan provider whitelist WhatsApp menyatakan paketnya terpasang.

## Privasi

- **Tidak ada izin INTERNET.** Tidak ada analytics, tidak ada crash reporting, tidak ada SDK iklan.
- Satu-satunya izin: `READ_EXTERNAL_STORAGE` (maksimal Android 12L), itu pun hanya untuk picker di Android lama yang tidak memberi grant URI.
- Semua proses gambar jalan di perangkat.

## Struktur

```
app/src/main/java/com/zanqy/stickerstudio/
├── MainActivity.kt              navigasi Home → Pack → Editor
├── data/StickerStore.kt         contents.json + file stiker + kompresi WebP
├── ml/Segmenter.kt              ML Kit selfie segmentation → mask alpha
├── model/Models.kt              StickerPack, StickerItem, TextLayer, EditorState
├── ui/                          HomeScreen, PackScreen, EditorScreen, tema, komponen
├── util/Bitmaps.kt              render 512×512: crop, lasso, mask, teks, latar
└── wa/StickerContentProvider.kt kontrak WhatsApp (metadata, stickers, stickers_asset)
```

## Build

```bash
export ANDROID_HOME=$HOME/Android/Sdk
export JAVA_HOME=$HOME/jdk21
./gradlew :app:assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`

Catatan: APK release ditandatangani dengan debug key. Untuk dipasang di Play Store, buat keystore sendiri.
