# MyThought

MyThought adalah aplikasi Android untuk menulis, menyimpan, dan melihat kembali catatan pikiran harian. Aplikasi ini memakai **Jetpack Compose** untuk UI, **Supabase** untuk autentikasi dan penyimpanan data, serta **Google Sign-In** untuk login.

## Fitur

- Login dengan akun Google
- Menulis catatan hingga 5000 karakter
- Dashboard ringkasan aktivitas dan statistik catatan
- Riwayat catatan dengan pengelompokan tanggal
- Detail catatan untuk edit dan hapus
- Dark mode
- Kunci fingerprint/biometrik

## Stack

- Kotlin
- Jetpack Compose + Material 3
- Navigation Compose
- ViewModel
- DataStore Preferences
- Supabase Auth + PostgREST
- Google Identity / Credential Manager
- Biometric API
- Coil
- Vico Chart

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

## CI dan download APK

Workflow [Android CI and Release](.github/workflows/android.yml) berjalan pada:
- Push ke `main`: unit test dan build debug.
- Pull request ke `main`: unit test dan build dengan konfigurasi contoh, tanpa secrets.
- Tag `vMAJOR.MINOR.PATCH`: setelah pemeriksaan berhasil, build APK release bertanda tangan dan publikasikan ke GitHub Releases.
- Menu Actions → Android CI and Release → Run workflow: pemeriksaan manual, tanpa publikasi.

Download rilis publik: https://github.com/Basith-08/MyThought/releases/latest

Link APK langsung (tersedia setelah rilis pertama):
https://github.com/Basith-08/MyThought/releases/latest/download/MyThought.apk

APK memerlukan Android 8.0+ dan pengguna perlu mengizinkan instalasi dari browser/file manager.
Build debug dari CI hanya untuk pemeriksaan; APK yang dibagikan berada di Releases.

### Persiapan satu kali

1. Gunakan keystore release yang sudah ada bila aplikasi pernah didistribusikan.
   Jika belum punya, buat melalui Android Studio → Build → Generate Signed App Bundle / APK → APK → Create new.
   Simpan sebagai file `.jks` di luar repository, catat alias serta password, dan simpan cadangan yang aman.
   Gunakan key yang sama untuk semua pembaruan.
2. Ambil SHA-1 dari keystore tersebut:
   ```bash
   keytool -list -v -keystore /path/mythought-release.jks -alias mythought
   ```
   Perintah akan meminta password. Ganti path dan alias sesuai milikmu.
3. Di proyek Google Cloud yang sama dengan Web Client ID aplikasi, buat/periksa OAuth client Android:
   package `com.asfine.mythought`, SHA-1 sesuai keystore release.
   Client debug tetap dapat dipertahankan. Jika layar persetujuan OAuth masih berstatus Testing,
   akun penguji perlu terdaftar; siapkan status publikasi/audience yang sesuai sebelum membagikan ke umum.
4. Pastikan provider Google di proyek Supabase aktif, menggunakan Web Client ID yang sama,
   dan migrasi `supabase/migrations/20261206000100_create_thoughts.sql` sudah dijalankan.
5. Buka https://github.com/Basith-08/MyThought/settings/secrets/actions
   lalu tambahkan tujuh **Repository secrets** berikut:

   | Secret | Nilai |
   | --- | --- |
   | `SUPABASE_URL` | URL proyek Supabase yang sudah dipakai aplikasi |
   | `SUPABASE_ANON_KEY` | Anon/publishable key proyek tersebut; jangan gunakan service_role/secret key |
   | `WEB_CLIENT_ID` | OAuth Client ID bertipe Web application |
   | `ANDROID_KEYSTORE_BASE64` | Seluruh hasil Base64 file keystore release |
   | `ANDROID_KEYSTORE_PASSWORD` | Password keystore |
   | `ANDROID_KEY_ALIAS` | Alias key dalam keystore |
   | `ANDROID_KEY_PASSWORD` | Password key (bisa sama dengan password keystore) |

   Di Linux, tampilkan Base64 dengan:
   ```bash
   base64 -w 0 /path/mythought-release.jks
   ```
   Salin langsung ke secret GitHub. Jangan kirim Base64/password ke chat atau commit ke Git.
   File `local.properties` dan `keystore.properties` lokal tidak tersedia di runner CI.
6. Pastikan GitHub Actions diaktifkan pada repository.
   Workflow rilis meminta `contents: write` untuk mengunggah APK menggunakan token bawaan GitHub;
   tidak perlu membuat personal access token.

URL Supabase, anon key, dan Web Client ID akan tertanam dalam APK. Perlindungan data tetap menggunakan
RLS per pengguna; keystore, password, Google Client Secret, dan Supabase service_role tidak boleh berada dalam APK.

### Menjalankan CI dan membuat rilis

Setelah perubahan workflow di-commit dan di-push ke `main`, buka tab Actions dan pastikan build hijau.
Kemudian buat tag dari commit yang akan dirilis:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Setelah job `Publish signed APK` berhasil, halaman Releases menyediakan `MyThought.apk` dan
`SHA256SUMS.txt`. Pengguna tidak perlu akun GitHub untuk mengunduh dari repository publik ini.

Untuk pembaruan berikutnya, gunakan tag lebih tinggi seperti `v1.0.1`.
Workflow mengisi `RELEASE_VERSION` dari tag. Gradle menghitung
`versionCode = major * 1_000_000 + minor * 1_000 + patch`.
Minor dan patch harus 0–999, kode harus positif dan maksimal 2.100.000.000.
Tag prerelease seperti `v1.0.0-beta` belum didukung.
Gunakan versi yang meningkat dan jangan pindahkan tag yang sudah dipublikasikan.

Aplikasi debug lokal memakai sertifikat berbeda dari release. Untuk beralih pertama kali, hapus
aplikasi debug jika instalasi ditolak karena sertifikat berbeda; tindakan ini menghapus pengaturan lokal.
Catatan yang sudah tersimpan di Supabase tetap ada dan dapat diakses setelah login dengan akun yang sama.
Pembaruan antar-APK release memakai keystore yang sama dan versi lebih tinggi.

### Signing release lokal (opsional)

`keystore.properties` tetap didukung dengan `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`.
CI memakai environment variable `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, dan `ANDROID_KEY_PASSWORD`; nilainya mengungguli properti lokal.
`REQUIRE_RELEASE_SIGNING=true` membuat build CI gagal jika konfigurasi signing tidak tersedia.

## Migrasi dan pengujian regresi

Sebelum memasang versi aplikasi yang memakai dashboard RPC, jalankan migrasi baru berikut
secara berurutan di Supabase SQL Editor (migrasi awal yang sudah dijalankan tidak perlu diulang):

1. `supabase/migrations/20261207000100_dashboard_summary.sql`
2. `supabase/migrations/20261207000200_validate_thought_content.sql`

Migrasi pertama menghitung statistik seluruh catatan di server dengan hak pemanggil (RLS tetap berlaku),
menggunakan zona waktu Asia/Jakarta. Riwayat dimuat 50 catatan per halaman.
Migrasi kedua membatasi isi baru/hasil edit menjadi teks tidak kosong maksimal 5000 karakter.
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

## Struktur Singkat

```text
app/src/main/java/com/asfine/mythought/
|- auth/           # AppState, GoogleAuthManager
|- core/           # Config, GoogleConfig, DateTimeUtils, AppSettingsStore
|- data/
|  |- model/       # Thought, UserProfile, DashboardSummary, WeeklyActivity
|  `- repository/  # AuthRepository, ThoughtRepository
|- navigation/     # Screen, AppNavigation, MainNavigation, NavigationManager
|- ui/
|  |- auth/        # SplashScreen, LoginScreen, ProfileScreen
|  |- components/  # AppTopBar, BottomBar, EmptyState, TimelineItem, dll
|  |- dashboard/   # DashboardScreen + components/
|  |- detail/      # ThoughtDetailScreen
|  |- history/     # HistoryScreen, HistoryItem
|  |- theme/       # Color, Theme, Type
|  `- write/       # WriteThoughtScreen
`- viewmodel/      # AuthViewModel, DashboardViewModel, DetailViewModel, ThoughtViewModel
```

## Layar Utama

- **Login**: autentikasi Google
- **Dashboard**: statistik, chart mingguan, dan catatan terbaru
- **Write**: membuat catatan baru
- **History**: daftar catatan berdasarkan tanggal
- **Detail**: lihat, edit, dan hapus catatan
- **Profile**: info akun, fingerprint, dark mode, logout

## Catatan

- Deep link login memakai scheme `com.asfine.mythought://login`
- Aplikasi menggunakan splash screen saat startup
- Parsing tanggal sudah dibuat lebih aman untuk menghindari crash saat data timestamp tidak valid
- Tombol login Google memakai `GetSignInWithGoogleOption`; kegagalan kredensial dicatat dengan tag Logcat `GoogleSignIn`
