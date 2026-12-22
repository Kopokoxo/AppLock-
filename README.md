# KunciApp

Pengunci aplikasi Android super ringan berbasis **Android XML/View murni** (tanpa Jetpack Compose, Material 3, atau pustaka UI berat).

## Unduh APK

APK versi terbaru otomatis di-build oleh GitHub Actions dan muncul di halaman **[Releases](../../releases/latest)** repo ini lengkap dengan keterangan versi dan ukuran file.

## Fitur Utama

- **Ringan & hemat RAM**: APK *release* di-minify (R8 + shrink resources) dan layanan berjalan berbasis *event* (`AccessibilityService`) tanpa *polling* latar belakang.
- **Tema ikut sistem**: Otomatis menyesuaikan mode terang/gelap dan warna dinamis Material You (Android 12–14+).
- **Sidik jari otomatis**: Mengikuti biometrik sistem (`android.hardware.biometrics.BiometricPrompt`).
- **Setup awal simpel**: Langsung masukkan dan konfirmasi **PIN 4 digit**.
- **Layar kunci bersih**: Tanpa gambar/ikon aplikasi dan tanpa tombol reset di layar kunci.
- **Reset PIN aman**: Hanya tersedia di dalam aplikasi setelah berhasil dibuka.
- **Kunci otomatis**: Aplikasi langsung terkunci kembali begitu Anda keluar.

## Menaikkan Versi Rilis

1. Ubah `versionCode` dan `versionName` di `app/build.gradle.kts`.
2. Push perubahan ke branch `main`.
3. Rilis baru beserta file `KunciApp-v<versi>-b<build>.apk` akan muncul otomatis di tab **Releases**.

HANYA UNTUK PEMAKAIAN SAYA SENDIRI !

> **Catatan update di HP**: Agar APK rilis berikutnya bisa menimpa instalasi lama tanpa *uninstall*, tambahkan GitHub Secrets opsional `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, dan `KEY_PASSWORD` (dengan `keyAlias = upload`). Tanpa secret tersebut, workflow tetap berjalan otomatis membuat APK bertanda tangan baru.
