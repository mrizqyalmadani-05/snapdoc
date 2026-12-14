# DocScanner v1.1 — Impor Galeri + Tanda Tangan

Tanggal: 2026-12-15
Status: disetujui (pilihan pengguna)

## 1. Permintaan

1. Impor halaman dari galeri.
2. Tanda tangan digital pada dokumen.

Password/Enkripsi PDF **dibatalkan** oleh pengguna ("jarang dipakai").

## 2. Approaches yang dipertimbangkan

### Impor galeri

| Opsi | Trade-off |
|---|---|
| `READ_MEDIA_IMAGES` + query MediaStore | Melanggar batasan awal: tidak boleh minta izin media |
| `ACTION_GET_CONTENT` | Bisa, tetapi UI lama dan tidak multiple-select yang konsisten |
| **Photo Picker (`PickMultipleVisualMedia`)** — dipilih | Tanpa izin, UI sistem modern, multi-pilih, fallback otomatis di API 24+ |

### Tanda tangan

| Opsi | Trade-off |
|---|---|
| PAdES / kriptografis (BouncyCastle + sertifikat) | Kompleks, APK besar, verifikasi butuh CA/trust, tidak sesuai kebutuhan pribadi |
| **Gambar tanda tangan yang digambar di layar** — dipilih | Cepat, tanpa dependency, hasil masuk ke JPG/PDF, bisa dihapus |
| Keduanya | Waktu implementasi jauh lebih lama |

## 3. Desain

### Impor galeri

- Tombol galeri di layar pemindai membuka Photo Picker (maksimal bawaan sistem).
- URI hasil picker disalin ke `original/` lalu dirender seperti hasil kamera
  (filter `COLOR` agar warna asli terjaga; pengguna bisa ganti filter di editor).
- Alur draft sama: dokumen baru langsung membuka editor; mode "tambah halaman"
  menambah ke dokumen yang sedang diedit.
- Tidak ada izin baru di manifest.

### Tanda tangan

- Tanda tangan digambar dengan jari pada kanvas dialog (tinta hitam).
- Bitmap dipotong ke area bertinta lalu disimpan sebagai PNG transparan di
  `documents/{documentId}/signatures/{pageId}.png` (sidecar, **tanpa** perubahan
  skema Room).
- Setiap render halaman (crop/rotasi/filter/ekspor) otomatis menggambar tanda
  tangan di kanan bawah: lebar 36% halaman, margin 4%, tinggi maksimal 18%
  halaman. Karena selalu diturunkan dari original + file tanda tangan, tanda
  tangan tidak hilang saat halaman diedit ulang dan ikut tercetak di PDF/JPG.
- Tombol "Hapus tanda tangan" menghapus PNG lalu merender ulang halaman.
- Menghapus halaman/dokumen ikut menghapus file tanda tangan.

## 4. Non-goals

- Penempatan tanda tangan bebas (drag) — v1.1 hanya kanan bawah.
- Sertifikat/PAdES, password PDF.
- Impor PDF dari galeri (hanya gambar).

## 5. Verifikasi

- Build debug + signed release, unit test, lint 0 error.
- Uji manual di perangkat: picker galeri, tanda tangan, filter/rotasi setelah
  tanda tangan, ekspor PDF, hapus tanda tangan.
