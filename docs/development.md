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
Proyek baru memerlukan ketiganya; migrasi yang sudah berhasil dijalankan tidak perlu diulang.

1. [Tabel thoughts dan RLS](../supabase/migrations/20261206000100_create_thoughts.sql)
2. [Statistik dashboard](../supabase/migrations/20261207000100_dashboard_summary.sql)
3. [Validasi isi catatan](../supabase/migrations/20261207000200_validate_thought_content.sql)

Migrasi dashboard menghitung statistik seluruh catatan di server dengan hak pemanggil (RLS tetap berlaku),
menggunakan zona waktu Asia/Jakarta. Riwayat dimuat 50 catatan per halaman.
Migrasi validasi membatasi isi baru/hasil edit menjadi teks tidak kosong maksimal 5000 karakter.
Catatan lama yang tidak valid tidak dihapus; constraint divalidasi penuh jika seluruh data lama valid.

Draft tulisan disimpan otomatis di DataStore lokal per akun, dan dibersihkan setelah penyimpanan
server berhasil. Draft tidak disinkronkan ke perangkat lain. Edit yang belum dikirim dipulihkan
melalui saved instance state. Menghapus data aplikasi juga menghapus draft lokal.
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
