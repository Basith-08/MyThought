# Offline, editor, pengingat, dan refleksi

[Kembali ke panduan pengembangan](development.md)

## Persiapan backend

Jalankan migrasi `20261209000100_offline_sync.sql` setelah seluruh migrasi sebelumnya
di Supabase SQL Editor, sebelum merilis APK baru. Tidak ada secret atau layanan baru.
Migrasi diuji pada PostgreSQL sementara; database Supabase hosted tidak diubah oleh proses pengembangan ini.

SQLite lokal menjadi sumber data layar. Backend tetap Supabase, melalui RPC `sync_thought`
dan `pull_thoughts`. Catatan lama di server diunduh bertahap saat ada koneksi dan sesi.
Perangkat baru perlu tersambung sekali untuk memperoleh catatan lama; data yang belum pernah
diunduh tidak tersedia offline. Penjelasan unduhan awal tetap tampil sampai semua halaman pull berhasil;
error jaringan/backend tidak disamakan dengan akun yang kosong. Login pertama tetap memerlukan internet.
Akses lokal tetap mengikuti sesi autentikasi yang tersimpan. Jika sesi hilang, login diperlukan;
ID akun lokal tidak dipakai untuk melewati autentikasi.

## Penyimpanan dan integritas

- Setiap perubahan editor dikirim ke actor dalam scope aplikasi. Buffer dipersistenkan
  terlebih dahulu; autosave catatan valid menunggu jeda 650 ms. Aksi kembali, navigasi bawah,
  dan Selesai melakukan flush eksplisit sebelum pindah layar.
- Buffer memuat teks tag mentah dan mood, sehingga input yang belum valid tidak dibuang.
  Isi kosong tidak otomatis menghapus catatan; penghapusan tetap melalui konfirmasi detail.
- Kegagalan perangkat mempertahankan teks di editor dan menyediakan Coba simpan lagi.
  Jangan keluar paksa ketika masih Menyimpan atau penyimpanan perangkat gagal.
- Tersimpan di perangkat berarti commit lokal telah selesai. Tersinkron hanya ditampilkan
  setelah respons server diterima. Error jaringan tidak membatalkan commit lokal.
- Setiap row memiliki ID UUID stabil, revisi lokal, revisi server dasar, operation ID, dan
  penanda penghapusan. Row dirty adalah antrean persisten yang digabung per catatan.
- WorkManager memakai koneksi jaringan, unique work per akun, retry exponential backoff mulai
  30 detik, dan pemeriksaan berkala 15 menit. OS dapat menunda pekerjaan. Antrean juga dicoba
  saat sesi dibuka, perubahan disimpan, dan pengguna menyegarkan riwayat/dashboard.
- RPC memeriksa akun dari JWT terhadap parameter owner. Pergantian akun menghentikan operasi
  berikutnya dan tidak memindahkan antrean. Pekerjaan akun lama baru dilanjutkan jika akun itu login lagi.
- Receipt operasi server memastikan retry setelah respons terputus tidak membuat duplikasi.
  Compare-and-set revisi mendeteksi konflik. Respons revisi lama tidak mengakui revisi lokal terbaru.
- Konflik mempertahankan versi server dan salinan tulisan lokal dengan ID terpisah. Untuk
  penghapusan yang bertabrakan dengan edit remote, versi remote disalin sebelum penanda penghapusan
  dikirim ulang. Salinan diberi label di perangkat yang menyelesaikan konflik.
- Tombstone dan receipt belum dibersihkan otomatis, karena penghapusan dini dapat membangkitkan
  data dari perangkat yang lama offline. SQLite versi 1 dibuat tanpa destructive migration;
  setiap peningkatan versi berikutnya wajib memiliki migrasi eksplisit.
- SQLite berada di penyimpanan privat aplikasi dan backup Android dinonaktifkan. Enkripsi
  database khusus belum ditambahkan. Isi jurnal tidak dimasukkan ke log atau notifikasi.

## Editor dan pengingat

Pertanyaan pembuka berasal dari tiga teks lokal. Maksimal satu pertanyaan muncul pada editor
baru yang masih kosong. Indeks dan penutupan disimpan dalam buffer; pertanyaan tidak dimasukkan
ke konten. Preferensi global tersedia di Profil dan bertahan setelah aplikasi dimulai ulang.

Pengingat nonaktif secara default. Profil menyediakan waktu lokal serta harian atau hari
pilihan. Waktu berikutnya bersifat perkiraan. Satu unique WorkManager chain menggantikan jadwal
sebelumnya; perubahan waktu, zona, reboot, dan pembaruan aplikasi menghitung ulang jadwal.
Startup proses biasa memulihkan jadwal dengan KEEP, tanpa mengubah generation atau waktu jatuh tempo.
Ini juga berlaku ketika WorkManager membangunkan proses untuk mengirim pengingat.
Notifikasi yang tertunda lebih dari dua jam dilewatkan, tanpa notifikasi susulan bertumpuk.
Menonaktifkan pengingat membatalkan pekerjaan dan notifikasi yang sudah tampil.

Pada Android 13+, permintaan izin hanya muncul dalam konteks pengguna mengaktifkan pengingat.
Jika ditolak, preferensi aktif tetap dibedakan dari izin sistem; aplikasi tetap bisa digunakan,
dan tombol pengaturan sistem tersedia. Penolakan tidak menimbulkan permintaan berulang otomatis.
Ketukan notifikasi mengarahkan ke editor baru yang sudah ada, melalui login dan kunci biometrik,
tanpa membersihkan buffer.

## Refleksi

Dashboard menyediakan akses Refleksi mingguan. Rentang Senin–Minggu memakai zona perangkat
dan tanggal pembuatan catatan (bukan edit). Statistik, mood, dan tiga cuplikan terbaru dihitung
lokal dari catatan yang tidak dihapus. Jika timestamp seri, ID menjadi penentu urutan.
Minggu sebelumnya dan Minggu ini tidak membuat model penyimpanan refleksi baru.

## Uji manual

1. Login online dan tunggu unduhan catatan. Aktifkan mode pesawat, buat catatan, tunggu
   Tersimpan di perangkat, pindah layar, lalu tutup/buka aplikasi. Baca, edit, dan hapus catatan.
   Matikan mode pesawat; tunggu Tersinkron dan pastikan tidak ada duplikasi di Supabase.
2. Buka editor kosong, tutup pertanyaan, rotasi/buka ulang. Ketik langsung dan pastikan
   pertanyaan bukan isi catatan. Nonaktifkan di Profil, mulai sesi baru, lalu buka ulang aplikasi.
3. Di Profil, aktifkan pengingat dengan jadwal dekat. Uji izinkan/tolak notifikasi Android 13+,
   perubahan jam/hari/zona, lalu nonaktifkan. Ketuk notifikasi dengan draft dan biometrik aktif;
   draft harus tetap ada dan konten tetap terlindungi sebelum verifikasi.
4. Buka refleksi dengan catatan bermood/tanpa mood, catatan terhapus, dan minggu kosong.
   Berpindah minggu dalam mode pesawat; ketuk cuplikan untuk membuka detail.
5. Dua perangkat: ubah catatan yang sama ketika salah satunya offline, lalu sinkronkan.
   Kedua tulisan harus tetap tersedia. Ulangi untuk edit melawan penghapusan serta logout/login akun lain.

Tes otomatis mencakup SQLite reopen/isolasi akun, error perangkat, outbox, receipt retry,
revisi saat unggahan, konflik, tombstone, buffer/prompt, perhitungan minggu dan DST,
serta penggantian/pembatalan jadwal. Jalankan:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest :app:assembleRelease
```

CI menjalankan unit/lint/build serta semua regresi PostgreSQL. Tes perangkat memerlukan perangkat
atau emulator tersambung dan belum dijalankan otomatis oleh workflow GitHub.
