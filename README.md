# Pustaka Offline

Aplikasi Android pembaca rangkuman buku **100% offline** yang dibangun dengan **Kotlin**, **Jetpack Compose**, **Room**, **Paging 3**, dan **SQLite FTS5** (`BundledSQLiteDriver`).

Aplikasi ini memuat **7.152 rangkuman buku** dalam satu database lokal terkompresi tanpa ketergantungan jaringan (*zero network permission*).

## Fitur Utama

- **100% Offline & Zero Network Permission:** Seluruh data diekstrak dari aset lokal (`books.db.bin`) ke penyimpanan internal saat pertama kali aplikasi dibuka.
- **Pencarian Instan FTS5:** Pencarian real-time berdasarkan judul, penulis, topik/kategori, maupun isi rangkuman dengan prioritas relevansi judul di urutan teratas.
- **Eksplorasi & Filter:** *Infinite scroll* berbasis Paging 3, filter **Kategori/Koleksi**, filter **Author**, tombol **Buku Acak**, serta toggle **Dark Mode** di layar utama.
- **Mode Baca Nyaman (Reader View):**
  - Pengaturan ukuran font, jenis huruf (*Serif* / *Sans*), dan tema (*Cerah*, *Sepia*, *Gelap*).
  - **Daftar Isi (TOC)** dan estimasi sisa waktu baca.
  - **Simpan & Pulihkan Posisi Baca:** Otomatis kembali ke posisi terakhir kali buku dibaca saat dibuka lagi.
  - **Pilih Teks Bebas:** Tahan lama teks langsung di halaman baca untuk memilih kata/frasa/lintas paragraf, dengan popup ringkas untuk **Salin**, **Simpan Quote**, dan **Bagikan**.
- **Pustakaku:** Manajemen **Bookmark**, **Riwayat Baca**, **Sudah Dibaca**, serta tab khusus **Quote** tersimpan.

## Teknologi

- **UI:** Jetpack Compose + Material 3
- **Database:** Room 2.8.5 + `androidx.sqlite:sqlite-bundled` (`BundledSQLiteDriver` untuk dukungan FTS5 native di semua perangkat Android)
- **Paging:** AndroidX Paging 3
- **Minimum SDK:** Android 11 (API 30) | **Target/Compile SDK:** 34

## Struktur Proyek

```text
├── android/          # Proyek Android Studio (Kotlin + Jetpack Compose)
├── scripts/          # Skrip kurasi & ekstraksi data
├── data/             # Folder database hasil kurasi (di-ignore dari Git jika >100MB)
└── PROJEKT.md        # Dokumentasi teknis & skema database
```

## Cara Build

1. Buka folder `android/` di **Android Studio** (atau gunakan terminal).
2. Pastikan `JAVA_HOME` mengarah ke JBR/JDK yang kompatibel dan Android SDK 34 tersedia.
3. Build APK debug:
   ```powershell
   cd android
   .\gradlew.bat assembleDebug
   ```
   Output APK akan tersedia di `android/app/build/outputs/apk/debug/app-debug.apk`.
