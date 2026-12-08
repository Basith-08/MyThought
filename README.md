# MyThought

Aplikasi jurnal pribadi untuk menulis dan melihat kembali pikiran harian, dibangun dengan Kotlin, Jetpack Compose, dan Supabase.

[Download APK](https://github.com/Basith-08/MyThought/releases/latest) · [Panduan Pengembangan](docs/development.md) · [Panduan Rilis](docs/releases.md)

## Fitur

- Login dengan akun Google.
- Menulis hingga 5.000 karakter dengan autosave lokal dan sinkronisasi otomatis per akun.
- Mood opsional pada catatan, dengan statistik mood dan aktivitas tujuh hari.
- Riwayat berdasarkan tanggal dengan pemuatan bertahap, pencarian, dan filter tag.
- Baca, edit, dan hapus catatan offline; refleksi mingguan dari data perangkat.
- Pertanyaan pembuka opsional dan pengingat personal yang bisa diatur.
- Dark mode dan kunci biometrik.

Memerlukan **Android 8.0 atau lebih baru**. Catatan tersimpan di perangkat terlebih dahulu; status sinkronisasi menunjukkan apakah Supabase sudah mengonfirmasi penyimpanan.

## Mulai Mengembangkan

1. Buka proyek di Android Studio dengan **JDK 21**.
2. Isi `SUPABASE_URL`, `SUPABASE_ANON_KEY`, dan `WEB_CLIENT_ID` di `local.properties`.
3. Siapkan Google OAuth dan jalankan migrasi Supabase yang belum diterapkan.
4. Sync Gradle, lalu jalankan aplikasi.

Detail konfigurasi, migrasi, struktur kode, dan pengujian tersedia di [panduan pengembangan](docs/development.md).

```bash
./gradlew :app:assembleDebug
```

## Build dan Rilis

GitHub Actions memeriksa perubahan ke `main` dan pull request. Tag versi seperti `v1.0.0` membangun APK release bertanda tangan dan mengunggahnya ke GitHub Releases.

Lihat [panduan rilis](docs/releases.md) untuk keystore, GitHub Secrets, OAuth release, dan penomoran versi.
