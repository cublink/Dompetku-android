# Dompetku — Android Expense Tracker (IDR)

Aplikasi pencatat pemasukan dan pengeluaran Android (kurs **Rupiah / IDR**) berbasis **Kotlin + Jetpack Compose + Room Database** dengan animasi halus, foto aset kustom, AI Scanner, integrasi Bot Telegram dua arah, Alarm pengingat harian, dan Export laporan PDF & CSV.

## Fitur Utama
1. **Pencatatan Pemasukan & Pengeluaran**: Alur lengkap dengan sumber pemasukan (Gaji, Bonus, Hasil Investasi, Lainnya — bisa tambah manual) dan kategori pengeluaran (Makan & Minum, Transportasi, Belanja, Tagihan, Hiburan, Kesehatan, Lainnya — bisa tambah manual).
2. **Tanggal & Jam Otomatis / Manual**: Otomatis terisi tanggal dan jam saat ini, namun tetap bisa diubah manual lewat Date & Time Picker.
3. **Sumber Aset dengan Foto Kustom**: Cash, Tabungan, Investasi (bisa tambah/edit aset, atur saldo awal, dan pasang foto dari galeri).
4. **AI Scan Struk & Input Suara/Teks (Gratis + Bisa Ganti Model)**:
   - Mendukung **Gemini API** (gratis via Google AI Studio) dengan pilihan ganti model di menu Pengaturan (`gemini-2.5-flash`, `gemini-2.5-flash-lite`, `gemini-2.0-flash`, `gemini-1.5-flash`, atau model kustom).
   - Dilengkapi **parser lokal offline** untuk input teks & suara jika belum mengisi API key.
5. **Bot Telegram Dua Arah + Background Sync**:
   - Notifikasi otomatis ke Telegram setiap kali transaksi dicatat.
   - Tarik transaksi dari chat bot Telegram secara berkala di background (tiap 15 menit via `WorkManager`) atau manual (`Sync Sekarang`).
   - Perintah bot: `kopi 25rb cash`, `/keluar 50000 makan tabungan`, `/masuk 5000000 gaji tabungan`, `/saldo`.
6. **Laporan Interaktif & Export**: Grafik donut animasi, filter periode (Hari Ini, 7 Hari, Bulan Ini, Semua), serta **Export PDF & CSV**.
7. **Alarm Pengingat Harian**: Notifikasi harian di jam yang kamu tentukan (tetap aktif setelah HP restart).
8. **Login Akun Google**: Mendukung Google Sign-In (Credential Manager) dan Mode Lokal (Offline).

## Cara Download APK
1. Buka tab **Actions** di repository GitHub ini.
2. Pilih workflow **Build Dompetku APK** terbaru yang berstatus hijau (Success).
3. Scroll ke bagian **Artifacts** dan klik **Dompetku-debug-apk** untuk mengunduh file `.apk`.

## Pengaturan Opsional
- **Google Sign-In penuh**: Isi `google_web_client_id` di `app/src/main/res/values/strings.xml` dengan Web Client ID dari Google Cloud Console (atau gunakan Mode Lokal langsung tanpa konfigurasi).
- **Gemini AI**: Buat API Key gratis di [Google AI Studio](https://aistudio.google.com/) lalu masukkan di menu **Pengaturan -> AI Scan Struk & Suara** di dalam aplikasi.
- **Bot Telegram**: Buat bot di `@BotFather` untuk mendapatkan Token, dan cek Chat ID kamu di `@userinfobot`, lalu masukkan keduanya di menu **Pengaturan -> Bot Telegram**.
