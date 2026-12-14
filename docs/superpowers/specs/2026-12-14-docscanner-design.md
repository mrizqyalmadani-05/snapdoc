# DocScanner — Design (MVP v1.0)

Tanggal: 2026-12-14
Status: disetujui, diimplementasikan

## 1. Intent

Aplikasi Android gratis tanpa iklan untuk memindai dokumen kertas menjadi PDF/JPG,
menyimpannya lokal, dan membagikannya. Semua pemrosesan terjadi di perangkat.

**Kenapa:** pelajar, karyawan, freelancer, dan pemilik usaha kecil butuh cara cepat
mengubah kertas menjadi berkas digital tanpa langganan atau unggahan ke server.

## 2. Goals

- Pindai multi-halaman, crop perspektif, rotasi, 4 filter.
- Ekspor PDF A4 dan JPG, bagikan lewat Intent, kelola dokumen (ganti nama, hapus).
- OCR Latin lokal dan pencarian berdasarkan judul/isi teks.
- Indonesia + Inggris, Material 3, offline untuk semua fitur inti.

## 3. Non-goals (v1)

- Akun, login, sinkronisasi cloud, iklan, langganan, analitik berbayar.
- Impor dari galeri (tidak ada `READ_MEDIA_*`).
- Password PDF dan tanda tangan digital (butuh mesin PDF lain; direncanakan v1.x dengan PdfBox).
- Deteksi tepi otomatis pada kamera manual.

## 4. Keputusan pendekatan

Dua mode pemindaian, dipilih pengguna saat runtime:

| Mode | Perekam | Deteksi tepi | Catatan |
|---|---|---|---|
| Otomatis | ML Kit Document Scanner (Play services) | otomatis | modul diunduh saat pertama dipakai; disembunyikan bila Play services tidak ada |
| Manual | CameraX + UI sendiri | pengguna menggeser 4 sudut | warp perspektif murni Kotlin (`Matrix.setPolyToPoly`), tanpa OpenCV |

**Alternatif yang ditolak:** OpenCV untuk mode manual. Menambah 15–25 MB native lib,
risiko persyaratan 16 KB page size di Play, dan tidak diperlukan karena warp perspektif
sudah tersedia di Android.

**Konsekuensi:** dua jalur state kamera, tetapi mode manual tetap berfungsi di perangkat
tanpa Play services sehingga klaim "tidak wajib online" tetap jujur.

## 5. Arsitektur

MVVM + Clean Architecture dalam satu modul Gradle:

```
data/       Room, FileStorageManager, ImageProcessor, PdfExporter, ML Kit scanner/OCR
domain/     model, repository interface, use case, scanner/OCR contracts
presentation/ home, scan, editor, detail, settings, components, theme, navigation
di/         Hilt module + IoDispatcher qualifier
```

Kontrak kunci:

- `DocumentScanner` — `isAvailable()`, `createScanIntentSender(activity)`, `parseResult(intent)`.
- `TextRecognizerService` — `suspend recognize(path)`.
- `DocumentRepository` — flow ringkasan, flow dokumen, draft, halaman, finalisasi.
- `SettingsRepository` — DataStore (kualitas, format default, filter default).

## 6. Model data

`documents` + `pages` (foreign key CASCADE, index pada `documentId`):

- `pages` menyimpan `originalPath`, `processedPath`, `pageOrder`, `filter`, `rotation`,
  `corners` (4 sudut ternormalisasi 0..1), dan `recognizedText`.
- Semua render diturunkan dari **original** → crop/rotasi/filter tidak merusak gambar.
- `pdfPath` di-`NULL`-kan setiap kali halaman berubah agar ekspor tidak basi.
- Draft (`isDraft = 1`) tidak muncul di beranda dan dibersihkan saat aplikasi dibuka.

## 7. Penyimpanan & privasi

```
filesDir/documents/{documentId}/original|processed|export.pdf|thumb.jpg
```

- `android:allowBackup="false"` agar dokumen tidak ikut Auto Backup.
- Berbagi lewat `FileProvider` (`content://`), bukan `file://`.
- Hapus dokumen = hapus baris DB lalu folder; folder yatim disapu saat startup.

## 8. PDF

`android.graphics.pdf.PdfDocument` dengan halaman A4 dalam **point** (595×842),
gambar di-*aspect fit* dengan margin 12 pt, ditulis ke file `.tmp` lalu di-*rename*
agar tidak pernah menghasilkan PDF setengah jadi.

## 9. Milestone

1. Fondasi Gradle/Hilt/Room/theme — selesai
2. Data + image + PDF + scanner/OCR — selesai
3. Home/Scan/Editor/Detail/Settings + navigasi — selesai
4. Dua bahasa, unit test domain, build & perbaikan — lihat README

## 10. Yang diserahkan ke builder selanjutnya

- Ikon launcher adaptif dan splash (sekarang memakai vektor sederhana).
- Uji di perangkat fisik: kamera, ML Kit, performa 20+ halaman.
- Skema Room `exportSchema` + migrasi sebelum rilis publik.
