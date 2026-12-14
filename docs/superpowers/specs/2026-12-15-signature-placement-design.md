# DocScanner v1.2 — Tanda Tangan Bisa Dipindah

Tanggal: 2026-12-15
Status: menunggu persetujuan

## 1. Permintaan

Tanda tangan saat ini selalu menempel di kanan bawah. Pengguna ingin
memindahkannya ke tempat yang sesuai (mis. kolom tanda tangan pada formulir),
termasuk mengatur ukurannya.

Keputusan pengguna:
- Cara: **mode "Atur posisi" layar penuh** — geser bebas + cubit untuk ukuran.
- Saat halaman di-crop ulang: **posisi relatif dipertahankan**, bisa diatur lagi.

## 2. Approaches

| Opsi | Trade-off |
|---|---|
| Drag/pinch langsung di pratinjau editor | Bentrok dengan gestur pager; pratinjau sudah memuat tanda tangan yang "terbakar" sehingga sulit dipakai sebagai acuan |
| **Mode "Atur posisi" terpisah** — dipilih | Gestur bersih, acuan halaman tanpa tanda tangan, akurat |
| 9 titik preset | Tidak bebas; tidak cocok untuk kolom tanda tangan formulir |

## 3. Desain

### Model data

`SignaturePlacement(leftFraction, topFraction, widthFraction)` — koordinat
0..1 terhadap halaman **final** (setelah crop/rotasi/filter), sehingga tidak
bergantung resolusi. Tinggi diturunkan dari rasio aspek gambar tanda tangan.

Disimpan sebagai JSON di `documents/{id}/signatures/placement_{pageId}.json`
(sidecar, **tanpa perubahan skema Room**). Bila file tidak ada, dipakai
perilaku lama: kanan bawah, lebar 36%, margin 4% — dokumen versi 1.1 tetap
tampil sama.

### Render

`ImageProcessor.render` menerima `placement: SignaturePlacement?`:

1. `width = pageWidth * widthFraction`, `height = width * sigH / sigW`.
2. Posisi = `leftFraction/topFraction`, lalu **di-clamp** agar seluruh tanda
   tangan tetap di dalam halaman (tidak bisa keluar kanvas).
3. Tinggi dibatasi 40% halaman; bila melebihi, lebar ikut diperkecil.

Tanda tangan digambar **setelah** crop, rotasi, dan filter, jadi selalu
mengikuti halaman final. Saat halaman diputar, posisi mengikuti koordinat
relatif (bisa diatur lagi bila perlu).

### UI

- Tombol **"Atur posisi"** muncul di editor bila halaman bertanda tangan
  (sebelah "Hapus tanda tangan").
- Dialog layar penuh berisi halaman yang dirender **tanpa** tanda tangan
  (pratinjau resolusi 1400 px, tidak disimpan), dengan tanda tangan sebagai
  lapisan di atasnya.
- Gestur: satu jari = geser, dua jari = cubit (lebar 10%–80% halaman).
- Tombol: **Atur ulang** (kembali ke kanan bawah), **Batal**, **Simpan**.
- Setelah Simpan: halaman dirender ulang, thumbnail/PDF lama otomatis
  dianggap basi (jalur `updatePage` yang sudah ada).

### Pembersihan

File placement dihapus bersama tanda tangan saat: hapus tanda tangan, ganti
foto halaman, hapus halaman, dan hapus dokumen.

## 4. Non-goals

- Rotasi tanda tangan sendiri (miring 45°).
- Beberapa tanda tangan per halaman.
- Posisi berbeda per ekspor (PDF vs JPG).

## 5. Verifikasi

- Unit test baru untuk perhitungan posisi + clamping.
- `assembleDebug`, `assembleRelease` bertanda tangan, lint 0 error.
- Uji perangkat: geser, cubit, simpan, cek PDF; rotate lalu cek posisi;
  crop ulang lalu pastikan posisi masih wajar; reset; hapus tanda tangan.
