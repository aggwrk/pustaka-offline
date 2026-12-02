# Pustaka Offline — Project Documentation

> Aplikasi Android buku ringkasan 100% offline dengan FTS5 search, Paging 3, Room Database, dan Reader View.
> Dibangun dari dump HTML situs F15 Library (~2.24 GB) menjadi APK siap-pakai.

---

## Ringkasan Hasil

| Item | Nilai |
|------|-------|
| Sumber data mentah | `d:\baca\` (~2.24 GB HTML dump) |
| Jumlah buku diekstrak | **7.152 buku** |
| Jumlah koleksi | **14 koleksi** |
| Database SQLite (`books.db`) | **199 MB** (FTS5 + VACUUM) |
| Database terkompresi (`books.db.gz → .bin`) | **84 MB** (gzip level 9) |
| APK debug | **140.8 MB** |
| FTS5 benchmark (top 20) | ≤ 15 ms |
| Unit tests | **4 passed, 0 failed** |

---

## Struktur Direktori Proyek

```
d:\buku\
├── PROJEKT.md                   ← dokumen ini
├── data\
│   ├── books.db                 ← database SQLite (199 MB, FTS5)
│   └── books.db.gz              ← backup terkompresi (84 MB)
├── scripts\
│   └── curate_books.py          ← skrip Python referensi (tidak dieksekusi)
└── android\                     ← proyek Android Studio
    ├── settings.gradle.kts
    ├── build.gradle.kts
    ├── gradle.properties
    ├── local.properties          (sdk.dir = C:\Users\w\AppData\Local\Android\Sdk)
    ├── gradlew.bat               ← Gradle wrapper (Gradle 9.9.3)
    ├── gradle\libs.versions.toml
    └── app\
        ├── build.gradle.kts
        ├── schemas\              ← Room schema JSON (auto-generated oleh KSP)
        └── src\main\
            ├── AndroidManifest.xml          (zero network permission)
            ├── assets\databases\
            │   └── books.db.bin             ← 84 MB gzip (stored raw di APK)
            ├── res\
            └── java\id\pustaka\offline\
                ├── PustakaApp.kt
                ├── MainActivity.kt
                ├── data\local\
                │   ├── DatabaseExtractor.kt
                │   ├── PustakaDatabase.kt
                │   ├── FtsQuerySanitizer.kt
                │   ├── ReaderPreferences.kt
                │   ├── entity\Entities.kt
                │   ├── model\Models.kt
                │   └── dao\BookDao.kt
                ├── data\repository\BookRepository.kt
                └── ui\
                    ├── theme\Theme.kt
                    ├── components\BookCoverCard.kt
                    ├── reader\MarkdownParser.kt
                    ├── viewmodel\MainViewModel.kt
                    ├── viewmodel\ReaderViewModel.kt
                    └── screens\
                        ├── ExploreScreen.kt
                        ├── CollectionsScreen.kt
                        ├── LibraryScreen.kt
                        └── ReaderScreen.kt
```

---

## Schema Database SQLite

### Tabel `books`

| Kolom | Tipe | Keterangan |
|-------|------|------------|
| `id` | TEXT PK | Slug unik buku |
| `title` | TEXT | Judul buku |
| `author` | TEXT | Nama penulis |
| `category` | TEXT | Kategori/genre |
| `summary` | TEXT | Isi rangkuman lengkap (Markdown/Plain) |
| `key_takeaways` | TEXT | Poin-poin utama (JSON array) |
| `read_time_minutes` | INTEGER | Estimasi waktu baca |
| `source_url` | TEXT | URL sumber asli |

### Tabel `books_fts` (FTS5 Virtual Table)

Meng-index kolom: `title`, `author`, `category`, `summary`  
Query: `SELECT * FROM books_fts WHERE books_fts MATCH ?`

### Tabel `collections`

| Kolom | Tipe |
|-------|------|
| `id` | TEXT PK |
| `name` | TEXT |
| `description` | TEXT |
| `book_count` | INTEGER |

### Tabel `book_collections` (junction)

`book_id` TEXT FK → `books(id)`  
`collection_id` TEXT FK → `collections(id)`

### Tabel `user_book_states`

| Kolom | Tipe | Keterangan |
|-------|------|------------|
| `book_id` | TEXT PK FK | |
| `is_bookmarked` | INTEGER (0/1) | Favorit/Bookmark |
| `is_read` | INTEGER (0/1) | Sudah dibaca |
| `last_read_at` | INTEGER | Timestamp Unix ms |
| `scroll_position` | INTEGER | Posisi baca terakhir |

---

## Cara Build

### Prasyarat

- **Android Studio** (Ladybug / Meerkat atau lebih baru)
- **JDK 25** (gunakan JBR bawaan Android Studio)
- **Android SDK** dengan `compileSdk = 34`
- **Gradle 9.9.3** (otomatis diunduh via wrapper)

> [!IMPORTANT]
> **Maven Central diblokir** dari jaringan ini. Semua dependensi diambil dari mirror Google:
> `maven-central.storage-download.googleapis.com/maven2/`
> Sudah dikonfigurasi di `settings.gradle.kts`.

### Langkah Build

```powershell
# Set JAVA_HOME ke JBR Android Studio
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'

# Masuk ke direktori proyek Android
Set-Location 'd:\buku\android'

# Build debug APK
.\gradlew.bat assembleDebug --no-daemon

# Build release APK (lebih kecil, teroptimasi R8)
.\gradlew.bat assembleRelease --no-daemon

# Jalankan unit tests
.\gradlew.bat testDebugUnitTest --no-daemon
```

### Output APK

| Jenis | Lokasi | Ukuran |
|-------|--------|--------|
| Debug | `app\build\outputs\apk\debug\app-debug.apk` | ~141 MB |
| Release | `app\build\outputs\apk\release\app-release-unsigned.apk` | (lebih kecil, R8 shrink) |

---

## Fitur Aplikasi

| Fitur | Implementasi |
|-------|-------------|
| **Offline 100%** | Zero network permission di Manifest |
| **Database lokal** | Room + pre-populated `books.db` via `createFromFile` |
| **Pencarian FTS5** | `BookDao.searchBooks()` → `books_fts MATCH ?` |
| **Infinite scroll** | Paging 3 + `LazyColumn` |
| **Filter Kategori/Author** | Chip filter + ModalBottomSheet |
| **Reader View** | Custom `MarkdownParser`, heading/list/blockquote |
| **Font size & tema** | `SharedPreferences` via `ReaderPreferences` |
| **Dark/Light mode** | Material 3 adaptive theme |
| **Estimasi waktu baca** | `read_time_minutes` dari DB |
| **Bookmark/Favorit** | `user_book_states.is_bookmarked` |
| **Riwayat baca** | `user_book_states.last_read_at` |
| **Tandai Sudah Dibaca** | `user_book_states.is_read` |
| **Cover art offline** | Typographic gradient (16 palet warna, tanpa gambar) |

---

## Versi Dependensi

| Library | Versi |
|---------|-------|
| AGP (Android Gradle Plugin) | 9.5.3 |
| Kotlin | 2.4.21 (built-in AGP) |
| KSP | 2.3.14 |
| Compose BOM | 2024.11.00 |
| Room | 2.8.5 |
| Paging 3 | 3.3.5 |
| Navigation Compose | 2.8.4 |
| Gradle | 9.9.3 |
| `minSdk` | 30 (Android 11+) |
| `compileSdk` / `targetSdk` | 34 |

---

## Mekanisme Database di Runtime

```
Pertama kali buka app
        ↓
DatabaseExtractor.kt
  Baca assets/databases/books.db.bin (gzip, 84 MB)
        ↓
  GZIPInputStream → tulis ke filesDir/databases/books.db (199 MB)
        ↓
PustakaDatabase.kt
  Room.createFromFile(context, extractedDbFile)
        ↓
BookDao queries + Paging 3 PagingSource
```

> [!NOTE]
> `books.db.bin` disimpan sebagai **raw (Stored, bukan Deflated)** di dalam APK berkat `androidResources { noCompress += "bin" }`. Ini mencegah double-compression (gzip dalam zip = pemborosan).

---

## Unit Tests

Lokasi: `app/src/test/java/id/pustaka/offline/`

| Test Class | Jumlah Test | Hasil |
|------------|-------------|-------|
| `FtsQuerySanitizerTest` | 3 | ✅ PASS |
| `MarkdownParserTest` | 1 | ✅ PASS |
| **Total** | **4** | **0 failures** |

---

## Catatan Teknis Penting

> [!WARNING]
> Jika membuka proyek di Android Studio di mesin **lain** (jaringan normal), ganti `pluginManagement.repositories` di `settings.gradle.kts` untuk menyertakan `mavenCentral()` atau `gradlePluginPortal()` standar.

> [!TIP]
> Untuk **release APK**, aktifkan R8 full mode di `proguard-rules.pro`:
> ```
> -allowaccessmodification
> -repackageclasses
> ```
> Ukuran APK release diperkirakan **60–80 MB** lebih kecil dari debug.
