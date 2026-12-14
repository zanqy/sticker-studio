# QA REPORT — Sticker Studio 1.2

Tanggal: 14 Des 2026 · Metode: QA bermusuhan terhadap flow contract (`docs/FLOW-CONTRACT.md`), dijalankan di perangkat nyata lewat ADB + `uiautomator dump` + screenshot + `run-as` untuk memeriksa data.

## Perangkat

| Perangkat | OS | Layar | Catatan |
|---|---|---|---|
| EVERCOSS DiktiEdu GM01 | Android 11 | 800×1280 | WhatsApp 2.26.33.76 terpasang (belum login) |
| vivo 1808 | Android 8.1 (API 27) | 720×1520 | floor `minSdk 24`, tanpa WhatsApp |

## Hasil per alur

| Alur | Perangkat | Hasil | Bukti |
|---|---|---|---|
| PACK-01 buat paket | Android 11, 8.1 | PASS | dialog nama → paket muncul di Home |
| STK-01 tambah stiker + simpan | 8.1 | PASS | `sticker_mxlziswo.webp` 61.742 B, 512×512 WebP, `tray.webp` 96×96 |
| STK-02 hapus latar (ML Kit) | 8.1 | PASS | mask on-device, hasil RGBA alpha 0–255, 28.214 B |
| STK-02 teks + simpan | 8.1 | PASS | teks putih "OKE" ada di dalam WebP hasil simpan (dicek dari piksel + vision); sumber gambar "TES FOTO" tetap utuh |
| STK-02 lasso | 8.1 | SEBAGIAN | garis lasso dan clip terbukti jalan di 1.0; guard luas polygon ditambahkan di 1.2; loop tertutup belum diuji ulang karena `input motionevent` tidak ada di Android 8.1 |
| STK-03 hapus stiker | 8.1 | PASS | file terhapus, tray dibuat ulang 96×96 (4.196 B), `contents.json` ikut berubah |
| STK-03 hapus stiker terakhir | 8.1 | PASS | paket tetap ada, 0 stiker, tray dikosongkan, Home tulis "belum ada stiker" |
| WA-01 kirim ke WhatsApp | Android 11 | PASS | WhatsApp tampil "Would you like to add Uji 1.2 to WhatsApp?" → ADD → `RESULT_OK` → app tulis "Sudah terpasang di WhatsApp." (query provider whitelist WhatsApp) |
| ERR-01 index rusak | — | belum diuji runtime | kode: `contents.json.bak` + fallback parse; tidak ada skenario crash yang dibuat |
| Back dari Pack | 8.1, 11 | PASS | kembali ke Home, app tetap foreground |
| Back dari Editor setelah diedit | 8.1 | PASS | dialog "Buang perubahan?" muncul dengan pilihan Lanjut edit / Buang |
| Back dari Home | 11 | PASS (sesuai desain) | keluar ke app sebelumnya |
| Rotasi di Editor | — | belum diuji ulang di 1.2 | `configChanges` dipertahankan; belum ada perangkat yang diputar saat sesi ini |
| Persistensi setelah app dimatikan | 8.1 | PASS | buka ulang → paket dan status "belum ada stiker" tetap sama |
| Batas 30 stiker | — | belum diuji UI | guard ada di `addSticker` + dialog "Paket sudah penuh" di PackScreen |

## Logcat

- `logcat -b crash` di vivo: satu-satunya FATAL EXCEPTION milik `com.zanqy.kasku` (aplikasi lain), **nol** untuk `com.zanqy.stickerstudio`.
- Alur 1.2 di tablet dijalankan dengan `logcat -c` sebelum mulai; tidak ada crash.

## Temuan yang diperbaiki di 1.2 (dari review QA)

| Severity | Temuan | Perbaikan |
|---|---|---|
| P1 | Hardware back di Pack/Editor keluar aplikasi | `BackHandler` di kedua layar |
| P1 | Editor ditutup tanpa konfirmasi padahal sudah diedit | deteksi `dirty` + dialog "Buang perubahan?" |
| P1 | Hapus stiker terakhir ikut menghapus paket | paket dipertahankan dalam keadaan kosong |
| P1 | Tray bisa berisi stiker 512×512 (melanggar syarat WhatsApp 96×96) | tray selalu digenerate ulang 96×96 dari stiker pertama |
| P1 | Kompresi bisa menulis file >100 KB di kualitas minimum | loop kualitas turun sampai q20, gagal dengan dialog kalau masih kebesaran |
| P1 | `contents.json` ditulis non-atomik, satu crash saat simpan bisa menghapus semua paket | tulis `.tmp` → rename, plus `contents.json.bak` dan fallback parse |
| P1 | Editor menutup otomatis saat foto gagal dibaca, tanpa jalan pulih | layar error di editor dengan tombol "Kembali" |
| P1 | Batas 30 stiker tidak ditegakkan | guard di store + dialog di PackScreen |
| P2 | Tombol hapus stiker 26dp | target sentuh diperbesar ke 40dp |
| P2 | Error simpan hanya toast | diganti dialog dengan langkah pemulihan |

## Bukti rilis

- APK: `app-release.apk`, 50.717.919 byte
- SHA-256: `12734189b559f2609598e8c881b2a493db4f76a144dc1741bd4b8d1349e9c6da`
- Versi: versionCode 3, versionName 1.2

## Known gaps (jujur, belum dikerjakan)

1. Editor tidak memulihkan state setelah process death (foto sudah disalin ke cache, tapi crop/lasso/teks hilang).
2. Belum ada pemilih emoji per stiker; semua stiker memakai 😀.
3. Belum ada kamera langsung.
4. Layout tablet memakai layout HP yang melebar, belum ada layout dua kolom.
5. Skenario `contents.json` rusak total dan batas 30 stiker belum diuji runtime (hanya lewat kode).
6. WhatsApp di tablet belum login, jadi verifikasi berhenti di `RESULT_OK` + provider whitelist, bukan melihat stiker muncul di chat.
