# Release notes — OBill

## 2.10.0

### Ringkasan
Dukungan program diskon hotspot dari server: harga coret + harga bayar, badge diskon, dan voucher Beli 1 Gratis 1 yang tampil di layar sukses serta struk.

### Perbaikan & fitur
- **Harga diskon di daftar paket:** Harga utama memakai `harga_bayar`; harga normal dicoret dan badge `Diskon Rp ...` tampil saat program potongan aktif.
- **Program Beli 1 Gratis 1:** Badge `Beli 1 Gratis 1` di daftar paket, voucher bonus tampil di layar sukses transaksi dan struk.
- **Ringkasan transaksi:** Menampilkan harga normal, diskon, harga bayar, promo B1G1, dan voucher gratis sesuai hasil perhitungan server.
- **Struk & kirim ulang:** Struk (termasuk riwayat transaksi) memuat blok `Username Gratis` / `Password Gratis` / `Berlaku sampai` untuk transaksi B1G1.
- **Kompatibel respons lama:** Semua field diskon bersifat tambahan; jika server belum mengirimkannya, tampilan kembali normal memakai `selling_price`.

### Teknis
- Model paket, submit_sale, dan receipt membaca field diskon baru (`harga_normal`, `harga_bayar`, `diskon`, `diskon_aktif`, `diskon_metode`, `diskon_program`, `b1g1`, `voucher_gratis`).
- Parser fleksibel untuk uang (number/string) dan flag (angka `0/1` maupun boolean).
- `submit_sale` menyertakan `device_id` dari paket bila tersedia.
- Versi aplikasi: 2.10.0 (versionCode 210).

---

## 2.0.9

### Ringkasan
Fitur PPOB Digiflazz aktif di aplikasi: transaksi pulsa/data/PLN/DANA, cek nama, status pending/gagal, saldo di beranda, dan struk di transaksi terbaru.

### Perbaikan & fitur
- **PPOB aktif:** Katalog, transaksi, polling status, salin/kirim token PLN via WhatsApp.
- **Cek nama:** Auto inquiry sebelum lanjut (PLN & DANA).
- **Saldo PPOB di beranda:** Ditampilkan sejajar status “Up to date” (terpisah dari saldo hotspot).
- **Sync produk:** Tombol sync katalog dengan countdown cooldown.
- **Struk terbaru:** Transaksi PPOB memakai PDF/receipt PPOB (bukan Hotspot); token dipotong sebelum `/`.

---

## 2.0.8

### Ringkasan
Transaksi hotspot lebih singkat (tanpa pilih router), perbaikan pemberitahuan update in-app, dan tombol **PPOB** di beranda sebagai fitur yang sedang disiapkan.

### Perbaikan & fitur
- **PPOB (segera hadir):** Tombol PPOB di Layanan Utama beranda — nantinya untuk jual pulsa, paket data, token listrik, tagihan BPJS/PDAM, dan pembayaran digital lainnya langsung dari OBill.
- **Transaksi lebih singkat:** Pilih paket → isi nomor WhatsApp → proses. Tidak perlu pilih router lagi.
- **Router otomatis:** Lokasi/router mengikuti paket dan akun seller.
- **Voucher dari server:** Kode voucher dibuat otomatis oleh server.
- **Semua lokasi:** Seller dengan lokasi "Semua lokasi" melihat nama router pada setiap paket.
- **Guard lokasi:** Seller tanpa lokasi tidak bisa transaksi (hubungi admin).
- **Update in-app:** Pemberitahuan update selalu muncul saat ada versi baru (`MandatoryUpdateGate`).

---

## 2.0.7

### Ringkasan
Pembaruan sistem update in-app: unduh APK langsung dengan progress bar, modal update modern, tanpa redirect ke browser/GitHub.

### Perbaikan & fitur
- **Update in-app:** Unduh & pasang dari dalam aplikasi (0–100%), buka pemasang Android otomatis.
- **Modal update:** Tampilan baru dengan versi lama/baru dan catatan rilis.
- **Cek versi:** Perbaikan token GitLab yang menyebabkan gagal cek update dari GitHub.

---

## 2.0.6

### Ringkasan
Rilis uji: perbaikan cek update in-app (tanpa token GitLab yang memicu 404 di GitHub) dan pembersihan teks di halaman login.

### Perbaikan & fitur
- **Update checker:** Tidak mengirim token GitLab ke raw GitHub; cek versi di splash sebelum ping API; dialog update tidak auto-membuka browser.
- **Login:** Menghapus teks bantuan di bawah tombol Masuk.
- Mempertahankan fitur offline 2.0.5.

---

## 2.0.5

### Ringkasan
Mode offline lengkap: login dengan kredensial tersimpan, transaksi hotspot langsung ke MikroTik, cache paket/harga dari API, dashboard insight lokal, serta sinkronisasi otomatis transaksi offline ke server saat API kembali tersedia.

### Perbaikan & fitur
- **Login offline:** Email & password seller yang pernah sukses online disimpan (hash) agar bisa login biasa saat API down; akun cadangan internal tetap ada.
- **Transaksi lokal MikroTik:** Saat API tidak tersedia, jual voucher langsung ke router (`10.52.0.1:8728`); jenis paket mengacu ke daftar paket API yang sudah di-cache.
- **Cache paket & harga:** Disimpan saat online, diperbarui berkala (WorkManager) dan saat splash/login; dipakai sebagai acuan harga offline.
- **Dashboard offline:** Insight user hotspot MikroTik + statistik transaksi offline (pending/synced); bukan lagi layar kosong.
- **Sync otomatis:** Transaksi offline masuk outbox dan di-submit ke server saat API online (saldo, komisi, histori/laporan tetap selaras).
- **Filter profil:** Menyembunyikan profil internal (`default`, `NODE-KEEPER`, `Paket Seller`, `Teknisi`) serta user tanpa profil.

### Teknis
- Dependensi: `me.legrange:mikrotik`, WorkManager untuk sync berkala.
- Outbox lokal + cache perangkat untuk resolusi `paket_id` / `device_id` saat sync.

---

## 2.0.4

### Ringkasan
Peningkatan alur penjualan dan laporan berbasis modal, cek kuota pelanggan, avatar profil, perilaku dialog yang lebih aman, serta dialog update yang menampilkan catatan rilis dari server.

### Perbaikan & fitur
- **Saldo sebelum Jual:** Pengecekan saldo dengan ambang Rp 10.000 / Rp 30.000; dialog peringatan dan arahan ke Beranda atau halaman Jual sesuai aturan.
- **Kuota (API publik):** Modal cek sisa kuota (voucher + nomor pembeli), hasil di modal terpisah, kirim ringkasan via WhatsApp, modal tidak tertutup ketuk luar.
- **Laporan:** Modal pemilih tanggal dengan Tutup (kiri) serta Download & Lihat (kanan); tab Laporan di bottom bar membuka modal yang sama; ringkasan tanpa baris Total Komisi.
- **Transaksi paket (Jual):** Seluruh wizard dalam modal (pilih paket → lokasi → nomor WA → Generate → ringkasan dengan kode voucher → Proses); bottom nav Jual membuka modal setelah cek saldo; tab Jual menampilkan petunjuk singkat.
- **Router / lokasi:** Hanya menampilkan nama lokasi; ringkasan transaksi memakai baris label–nilai kiri–kanan (responsif).
- **Modal:** Dialog utama (transaksi, laporan, kuota) tidak tertutup oleh ketukan di luar atau tombol kembang sistem; struk PDF memiliki tombol Tutup.
- **Avatar:** Gambar avatar dari DiceBear (CC0) di kartu beranda dan profil seller; fallback huruf inisial jika gagal memuat.
- **Update wajib:** Endpoint JSON dapat menyertakan `release_notes`; dialog “Update Diperlukan” menampilkan ringkasan versi baru.

### Teknis
- **Gradle:** `org.gradle.java.home` disarankan JDK 17–21 (Java 25 tidak kompatibel dengan toolchain Gradle saat ini).
- Dependensi: Coil untuk memuat gambar avatar.

---

Versi terdahulu: lihat commit dan tag di repositori.
