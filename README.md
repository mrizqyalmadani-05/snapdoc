# DocScanner

Aplikasi pemindai dokumen Android: kamera → crop perspektif → filter → PDF/JPG,
tersimpan lokal, bisa dibagikan. Gratis, tanpa iklan, tanpa akun, tanpa server.

Kotlin · Jetpack Compose (Material 3) · CameraX · Room · Hilt · ML Kit · DataStore

## Fitur

- **Dua mode pindai**
  - *Otomatis* — ML Kit Document Scanner mendeteksi tepi dan meluruskan halaman
    (butuh Google Play services; tombol disembunyikan bila tidak tersedia).
  - *Manual* — kamera sendiri, atur 4 sudut, warp perspektif tanpa OpenCV.
- **Impor dari galeri** lewat Photo Picker sistem (multi-pilih, tanpa izin media);
  foto langsung menjadi halaman yang bisa di-crop/difilter.
- Editor: rotasi 90°, crop ulang dari gambar asli, 4 filter (warna, grayscale,
  hitam-putih, tingkatkan kontras), **tanda tangan gambar** (tulis dengan jari,
  ikut tercetak di PDF/JPG, bisa dihapus).
- **Atur posisi tanda tangan**: geser dengan satu jari, cubit untuk mengubah
  ukuran (10%–80% lebar halaman). Posisi disimpan per halaman sebagai koordinat
  relatif, jadi tetap wajar setelah crop/rotate/filter dan ikut ke PDF/JPG.
- Multi-halaman, ekspor PDF A4 ke lokasi pilihan lewat pemilih berkas sistem
  (tanpa izin penyimpanan), bagikan PDF atau JPG via Intent.
- Beranda dengan pencarian judul/isi OCR, pengurutan, ganti nama, hapus.
- OCR Latin on-device (model dibundel, berfungsi offline).
- Bahasa Indonesia dan Inggris, tema terang/gelap.

## Build

Butuh JDK 17+ (disarankan JDK 21 dari Android Studio) dan Android SDK 36.

```bash
./gradlew assembleDebug          # APK debug
./gradlew testDebugUnitTest      # unit test
./gradlew installDebug           # pasang ke perangkat/emulator
./gradlew assembleRelease        # APK release bertanda tangan (butuh keystore.properties)
```

### Menandatangani APK rilis

Mesin build memakai `keystore.properties` di root proyek (di-gitignore, jangan
di-commit) berisi:

```properties
storeFile=keystore/docscanner-release.jks
storePassword=...
keyAlias=docscanner
keyPassword=...
```

Bila file itu tidak ada, `assembleRelease` tetap berjalan tetapi menghasilkan
`app-release-unsigned.apk`. Simpan `keystore/` dan `keystore.properties` di tempat
aman: kunci yang sama wajib dipakai untuk membangun update aplikasi.

APK rilis yang siap dibagikan disalin ke `dist/DocScanner-<versi>.apk`.

`local.properties` berisi `sdk.dir=...` sesuai mesin Anda.

| Komponen | Versi |
|---|---|
| AGP | 8.13.2 |
| Kotlin / KSP | 2.2.21 / 2.2.21-2.0.5 |
| Compose BOM | 2025.12.01 |
| compileSdk / minSdk | 36 / 24 |
| Room | 2.8.5 |
| Hilt | 2.59.2 |

## Struktur

```
app/src/main/java/com/rizqy/docscanner/
├── data/
│   ├── file/        FileStorageManager (folder dokumen, FileProvider, salin URI)
│   ├── image/       ImageProcessor (decode+EXIF, warp, rotasi, filter)
│   ├── pdf/         PdfExporter (A4, aspect fit, atomic write)
│   ├── local/       Room: entity, DAO, database
│   ├── mapper/      entity ↔ domain
│   ├── ocr/         MlKitTextRecognizer (Latin, bundled)
│   ├── repository/  DocumentRepositoryImpl, SettingsRepositoryImpl
│   └── scanner/     MlKitDocumentScanner
├── domain/
│   ├── model/       Document, DocumentPage, Quad, FilterType, AppSettings
│   ├── repository/  kontrak
│   ├── scanner/     DocumentScanner
│   ├── ocr/         TextRecognizerService
│   ├── usecase/     CreatePage, RenderPage, SignPage, Finalize, ExportPdf, Share, OCR, dst.
│   └── util/        FileNames
├── presentation/    home, scan, editor, detail, settings, components, theme, navigation
└── di/              AppModule, IoDispatcher
```

## Alur data

```
Kamera / galeri / ML Kit ──► original/*.jpg  (tidak pernah diubah)
                        │
                        ├─ crop 4 sudut (normalized)
                        ├─ rotasi 90° bertingkat
                        ├─ filter
                        └─ tanda tangan (signatures/*.png, PNG transparan)
                        ▼
                   processed/*.jpg  ──► thumbnail, PDF, JPG, share
                        ▼
                   Room (metadata) + DataStore (pengaturan)
```

Halaman selalu dirender ulang dari `original`, jadi crop/rotasi/filter/tanda tangan
bisa diubah kapan saja tanpa kehilangan kualitas.

## Privasi

- Semua berkas di `filesDir/documents/`; `allowBackup=false` sehingga tidak ikut
  Auto Backup.
- Tidak ada permission penyimpanan; berbagi memakai `FileProvider`.
- Tidak ada SDK iklan/analitik dan tidak ada panggilan jaringan.
- ML Kit Document Scanner memakai Google Play services (modul scanner); OCR memakai
  model yang dibundel di APK dan bekerja offline.

## Batasan yang diketahui

- Ikon launcher masih vektor sederhana, belum adaptive icon.
- Skema Room belum mengekspor `schemas/` dan belum punya migrasi (versi 1).
- Tanda tangan bersifat gambar (bukan tanda tangan kriptografis/PAdES); bisa
  digeser dan diubah ukurannya, tetapi belum bisa dimiringkan.
- Tidak ada kata sandi/enkripsi PDF (dibatalkan atas permintaan).
- Uji kamera dan ML Kit perlu perangkat fisik; emulator hanya untuk UI.

## Dokumen

- Spesifikasi produk: [`aplikasi-scanner-dokumen-android (1).md`](aplikasi-scanner-dokumen-android%20(1).md)
- Brief pengembangan: [`prompt-scanner-dokumen-android.md`](prompt-scanner-dokumen-android.md)
- Design: [`docs/superpowers/specs/2026-12-14-docscanner-design.md`](docs/superpowers/specs/2026-12-14-docscanner-design.md)
- Design v1.1 (galeri + tanda tangan): [`docs/superpowers/specs/2026-12-15-gallery-import-signature-design.md`](docs/superpowers/specs/2026-12-15-gallery-import-signature-design.md)
- Design v1.2 (posisi tanda tangan): [`docs/superpowers/specs/2026-12-15-signature-placement-design.md`](docs/superpowers/specs/2026-12-15-signature-placement-design.md)
