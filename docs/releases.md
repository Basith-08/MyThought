# Panduan Rilis

[Kembali ke README](../README.md) · [Panduan Pengembangan](development.md)

## CI dan download APK

Workflow [Android CI and Release](../.github/workflows/android.yml) berjalan pada:

- Push ke `main`: unit test, Android Lint, build debug, dan test database.
- Pull request ke `main`: pemeriksaan yang sama dengan konfigurasi contoh, tanpa secrets.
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
   dan seluruh migrasi yang belum diterapkan sudah dijalankan berurutan; lihat
   [panduan migrasi](development.md#migrasi-dan-pengujian-regresi).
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

CI memeriksa constructor reflektif database WorkManager pada DEX APK yang sudah dioptimalkan.
Build dan tes debug tidak menggantikan uji startup release: pasang APK release dengan
`adb install -r`, buka aplikasi, lalu pastikan proses tetap hidup dan tidak ada crash startup.
Gunakan sertifikat yang sama agar pembaruan mempertahankan catatan lokal; jangan menghapus
data aplikasi untuk mengatasi crash akibat optimasi.

Aplikasi debug lokal memakai sertifikat berbeda dari release. Untuk beralih pertama kali, hapus
aplikasi debug jika instalasi ditolak karena sertifikat berbeda; tindakan ini menghapus pengaturan lokal.
Catatan yang sudah tersimpan di Supabase tetap ada dan dapat diakses setelah login dengan akun yang sama.
Pembaruan antar-APK release memakai keystore yang sama dan versi lebih tinggi.

### Signing release lokal (opsional)

`keystore.properties` tetap didukung dengan `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`.
CI memakai environment variable `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, dan `ANDROID_KEY_PASSWORD`; nilainya mengungguli properti lokal.
`REQUIRE_RELEASE_SIGNING=true` membuat build CI gagal jika konfigurasi signing tidak tersedia.
