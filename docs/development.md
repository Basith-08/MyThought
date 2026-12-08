# Panduan Pengembangan

[Kembali ke README](../README.md) · [Panduan Rilis](releases.md)

## Kebutuhan

- Android Studio terbaru
- JDK 21 untuk menjalankan Gradle (target bytecode aplikasi tetap Java 11)
- Android SDK minSdk 26

## Menjalankan Proyek

1. Buka folder proyek ini di Android Studio.
2. Isi konfigurasi lokal terlebih dulu.
3. Sync Gradle.
4. Jalankan app di emulator atau device.

## Build via Terminal

```bash
./gradlew :app:assembleDebug
```

## Konfigurasi

Aplikasi membaca konfigurasi `BuildConfig` dari salah satu sumber ini:

1. `~/.gradle/gradle.properties`
2. environment variable
3. `local.properties`

Value yang wajib diisi:

- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `WEB_CLIENT_ID`

Contoh isi `local.properties`:

```properties
sdk.dir=/path/ke/android/sdk
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-supabase-anon-key
WEB_CLIENT_ID=your-google-web-client-id
```

Atau simpan di `~/.gradle/gradle.properties`:

```properties
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-supabase-anon-key
WEB_CLIENT_ID=your-google-web-client-id
```

Konfigurasi ini **tidak perlu** di-commit ke Git. `app/build.gradle.kts` sekarang hanya membaca nilainya, bukan menyimpan secret secara hardcoded.

## Migrasi dan pengujian regresi

Jalankan migrasi yang belum diterapkan secara berurutan di Supabase SQL Editor.
Proyek baru memerlukan seluruh migrasi berikut; migrasi yang sudah berhasil dijalankan tidak perlu diulang.

1. [Tabel thoughts dan RLS](../supabase/migrations/20261206000100_create_thoughts.sql)
2. [Statistik dashboard](../supabase/migrations/20261207000100_dashboard_summary.sql)
3. [Validasi isi catatan](../supabase/migrations/20261207000200_validate_thought_content.sql)
4. [Pencarian dan tag](../supabase/migrations/20261207000300_search_and_tags.sql)
5. [Mood dan statistik mingguan](../supabase/migrations/20261207000400_mood_and_weekly_summary.sql)
6. [Penyimpanan offline dan protokol sinkronisasi](../supabase/migrations/20261209000100_offline_sync.sql)

Fungsi dashboard server untuk klien lama tetap menghitung statistik dengan RLS dan zona Asia/Jakarta.
Versi offline membaca daftar serta statistik dari SQLite lokal; riwayat ditampilkan 50 catatan per halaman.
Migrasi validasi membatasi isi baru/hasil edit menjadi teks tidak kosong maksimal 5000 karakter.
Catatan lama yang tidak valid tidak dihapus; constraint divalidasi penuh jika seluruh data lama valid.

Catatan, buffer editor, dan antrean sinkronisasi disimpan di SQLite per akun.
Draft DataStore lama dipindahkan ketika editor baru pertama dibuka, sebelum data lama dibersihkan.
Buffer editor tetap ada setelah proses mati. Tombol Selesai menutup sesi menulis setelah commit lokal,
tanpa menunggu jaringan. Menghapus data aplikasi menghapus catatan lokal yang belum tersinkron.
Lihat [perilaku offline dan panduan uji](offline-and-reflection.md).
State catatan dalam ViewModel dibatasi ke satu sesi dan dibersihkan saat logout.
Jika biometrik tidak tersedia, layar tetap terkunci dan menyediakan percobaan ulang.

Jalankan pemeriksaan Android:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Unit test memakai JUnit4, coroutine test dispatcher, dan fake repository melalui constructor injection.
Test mencakup perubahan sesi, error penyimpanan, draft, invalidasi dashboard, pagination,
validasi isi, dan batas tanggal Jakarta. Test contoh aritmetika sudah diganti test perilaku.

CI juga menjalankan seluruh migrasi dan `supabase/tests/thoughts_regression.sql` pada PostgreSQL
sementara, dengan stub minimal `auth.uid()` dan dua akun uji. Test memeriksa RLS CRUD,
validasi isi, dan statistik untuk lebih dari 1000 catatan. Ini tidak memakai database produksi.
**Jangan jalankan `supabase/tests/bootstrap.sql` di proyek Supabase hosted.**
Test UI/perangkat untuk pemulihan editor, error simpan, konfirmasi hapus, konten terkunci, dan
isolasi draft lokal dapat dijalankan dengan perangkat/emulator terhubung:

```bash
./gradlew :app:connectedDebugAndroidTest
```

Test ini tidak menggantikan pemeriksaan integrasi login Google dan prompt biometrik sistem
serta pergantian akun nyata di perangkat.

## Pencarian dan Tag

Jalankan migrasi pencarian dan tag sebelum memasang versi aplikasi yang mendukung fitur ini.
Catatan lama tetap tersedia, dengan daftar tag kosong.

- Tambahkan atau edit tag melalui kolom **Tag (opsional)** pada layar tulis/detail.
- Pisahkan tag dengan koma, misalnya `pekerjaan, keluarga, ide baru`.
- Maksimal lima tag per catatan, masing-masing 24 karakter. Tag diawali huruf/angka dan
  dapat berisi huruf, angka, spasi, tanda hubung, atau garis bawah.
- Aplikasi merapikan spasi, mengubah tag menjadi huruf kecil, dan menghapus duplikat.
- Isi, teks tag, dan mood buffer editor disimpan bersamaan di SQLite per akun.
- Cari isi catatan melalui kolom **Cari isi catatan** di Riwayat. Pencarian tidak membedakan
  huruf besar/kecil, mencakup catatan akun yang sudah tersedia lokal, dan menerima maksimal 200 karakter.
  Karakter seperti `%` dan `_` diperlakukan sebagai teks biasa.
- Gabungkan kata kunci dengan satu filter tag. Tombol **Reset filter** muncul ketika
  pencarian tidak menghasilkan catatan.
- Hasil dimuat 50 catatan per halaman; perubahan filter memulai kembali dari halaman pertama.

Fungsi `search_thoughts` dan `get_thought_tags` memakai hak pemanggil dan RLS.
Daftar tag hanya berasal dari catatan akun yang sedang login.
Klien offline memakai substring literal pada catatan SQLite per akun. Fungsi RPC tetap tersedia untuk klien lama.

CI menjalankan seluruh file `supabase/tests/*_regression.sql`, termasuk pengujian tag,
pencarian lintas halaman, karakter literal, dan isolasi data antar-akun.

## Mood dan Statistik Mingguan

Jalankan migrasi mood di atas sebelum memasang APK yang mendukung fitur ini.
Jika migrasi sebelumnya sudah diterapkan, cukup jalankan migrasi baru tersebut.

- Pilih **Mood (opsional)** saat menulis atau mengedit: Sangat sedih, Sedih, Biasa,
  Senang, atau Sangat senang. **Tanpa mood** menghapus mood yang sudah dipilih.
- Catatan lama tetap tanpa mood. Mood draft disimpan bersama isi dan tag per akun.
- Dashboard **Mood 7 Hari** menghitung hari ini dan enam hari sebelumnya dalam
  zona waktu perangkat, berdasarkan tanggal pembuatan catatan, bukan tanggal edit.
- Setiap catatan dihitung sekali; beberapa catatan pada hari yang sama tetap dihitung
  terpisah. Catatan tanpa mood ditampilkan terpisah dan tidak masuk distribusi.
- Semua mood dengan jumlah tertinggi ditampilkan jika seri. Ringkasan harian tetap
  menampilkan hari tanpa mood, dan periode kosong menampilkan ajakan menulis.
- Mengedit atau menghapus catatan memperbarui statistik melalui invalidasi dashboard.

Versi offline menghitung agregasi lokal. Fungsi server tetap memakai hak pemanggil dan RLS. CI turut menjalankan
`mood_regression.sql` untuk batas tujuh hari WIB, nilai mood, catatan lama,
dan isolasi akun. Unit/device test mencakup pemulihan mood draft, edit/hapus mood,
pemulihan editor, ringkasan kosong, dan jumlah yang seri.

## Struktur Proyek

Kode aplikasi berada di `app/src/main/java/com/asfine/mythought/`:

| Folder | Tanggung jawab |
| --- | --- |
| `auth/` | State autentikasi dan scope ViewModel per sesi |
| `core/` | Konfigurasi, validasi isi, waktu Jakarta, dan pengaturan |
| `data/` | Supabase client, penyimpanan draft, model, dan repository |
| `navigation/` | Alur login, layar utama, dan penguncian biometrik |
| `ui/` | Layar dan komponen Jetpack Compose |
| `viewmodel/` | State layar serta koordinasi request dan draft |

Migrasi dan test database berada di [supabase/](../supabase/).

## Catatan

- Deep link login memakai scheme `com.asfine.mythought://login`
- Aplikasi menggunakan splash screen saat startup
- Parsing tanggal sudah dibuat lebih aman untuk menghindari crash saat data timestamp tidak valid
- Tombol login Google memakai `GetSignInWithGoogleOption`; kegagalan kredensial dicatat dengan tag Logcat `GoogleSignIn`
