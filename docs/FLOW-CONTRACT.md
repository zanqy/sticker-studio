# FLOW CONTRACT — Sticker Studio

Versi 1.2 · 14 Des 2026 · bahasa user: Indonesia santai

## Alur inti

| ID | Nama | Aktor | Entry | Langkah | Sukses | Gagal + pulih | Back/exit | Data |
|---|---|---|---|---|---|---|---|---|
| PACK-01 | Buat paket baru | user | Home → "Paket baru" | isi nama → Buat | paket muncul di Home, terbuka | nama kosong → dipakai "Paket baru"; simpan gagal → dialog error, paket tidak dibuat | dialog Batal → tetap di Home | `contents.json` + folder `stickers/<id>/` |
| STK-01 | Tambah stiker dari foto | user | Pack → "Tambah stiker" | pilih foto → editor → Simpan | stiker 512×512 WebP ≤100 KB masuk grid; tray otomatis dibuat 96×96 | foto tak terbaca → layar error di editor dengan tombol "Pilih foto lain"; simpan gagal → dialog, tidak keluar editor | X/back → konfirmasi buang perubahan kalau sudah diedit | file stiker + `contents.json` |
| STK-02 | Edit stiker (crop/lasso/latar/teks) | user | editor | geser/cubit, gambar lasso, pilih warna, tambah teks | preview berubah, hasil sama dengan preview saat disimpan | hapus latar gagal (tak ada orang) → pesan, foto tetap utuh; lasso garis lurus → tidak memotong apa pun | back → konfirmasi buang | state editor (tidak dipersist; lihat Known gaps) |
| STK-03 | Hapus stiker | user | Pack → X di stiker | konfirmasi → Hapus | stiker hilang, tray diperbarui dari stiker pertama yang ada | stiker terakhir dihapus → paket tetap ada dalam keadaan kosong | dialog Batal | file dihapus + `contents.json` |
| WA-01 | Kirim paket ke WhatsApp | user | Pack → "Ke WhatsApp" | pilih WhatsApp/chooser → ADD di WhatsApp | WhatsApp balas `RESULT_OK`, provider whitelist menyatakan terpasang, app menampilkan "Sudah terpasang" | 0 stiker → tombol mati; 1+ stiker → boleh kirim (WA 2.26 menerima paket 1 stiker, diuji); WA tidak ada → tawaran pasang; WA menolak → dialog berisi `validation_error` | kembali ke Pack | WhatsApp menyimpan referensi ke provider kita |
| ERR-01 | Data index rusak | sistem | app dibuka | baca `contents.json` | paket tampil | JSON rusak → coba `contents.json.bak`; dua-duanya rusak → Home kosong + pesan | — | file index |

## Non-goals (1.2)

- Kamera langsung, emoji picker per stiker, multi-teks drag bebas, animasi stiker, stiker suara.
- Sinkronisasi/cloud, akun, iklan, analytics.
- Tablet layout khusus (dipakai layout HP yang melebar, inset tetap dijaga).

## State machine

- **Home**: `empty` → `list`.
- **Pack**: `loading` → `content` | `empty`; `send` → `sending` → `ok` | `rejected(reason)`.
- **Editor**: `loading` → `ready` | `loadError`; `ready` → `editing` → `saving` → `done` | `saveError`.
- Tidak ada state di luar daftar itu; tidak ada transisi `saving` ganda.

## Titik persistensi

- `contents.json` ditulis atomik (tmp + rename), plus `.bak` sebelum menimpa.
- Gambar stiker: `files/stickers/<packId>/<file>.webp`, tray 96×96.
- Editor tidak dipersist melewati process death (dicatat sebagai known gap).
- Rotasi: activity memakai `configChanges`, jadi editor tidak dibuat ulang.

## Invariant

- 3 ≤ jumlah stiker per paket untuk dikirim ≤ 30.
- Stiker: tepat 512×512, WebP, ≤ 100 KB.
- Tray: tepat 96×96, ≤ 50 KB, selalu gambar tray sungguhan (bukan stiker penuh).
- Tidak ada izin jaringan; satu-satunya izin `READ_EXTERNAL_STORAGE` (≤ Android 12L).
