# 高雄物語 Kaohsiung Story

Game 3D untuk belajar bahasa Mandarin Taiwan (TOCFL B1). Kamu jadi mahasiswa Teknik Sipil di 正修科技大學, naik motor keliling Kaohsiung, kerja di 長榮鋼鐵, belanja di pasar malam, dan menyelesaikan misi percakapan. Semua kalimat bisa ditampilkan dengan 注音 dan pinyin, dan setiap hanzi bisa diketuk untuk melihat artinya.

Versi ini dibuat untuk **HP Android**: layar penuh mendatar (landscape), joystick sentuh, menu ☰, dan suara Mandarin dari Google TTS di HP.

## Cara memasang di HP

1. Buka tab **Releases** di repo ini (atau halaman `.../releases/latest`).
2. Download **Kaohsiung-Story.apk** dari HP.
3. Buka file-nya. Kalau diminta, izinkan "Instal aplikasi tidak dikenal" untuk browser/File Manager.
4. Buka 高雄物語 dan main dengan HP posisi mendatar.

Aplikasi mengecek rilis terbaru di GitHub setiap dibuka dan menawarkan update. Bisa juga lewat menu ☰ → **Cek update**.

### Tanpa memasang APK (lewat browser)

Kalau GitHub Pages aktif, game juga bisa dibuka di Chrome HP: `https://romeoarp.github.io/Kaohsiung-Story/`. Pilih menu Chrome → **Tambahkan ke layar utama** supaya jadi ikon seperti aplikasi dan bisa dimainkan offline.

## Suara

Game memakai suara Mandarin di HP. Supaya terdengar natural:

- Pengaturan Android → **Text-to-speech** → mesin: **Speech Services by Google**.
- Unduh data suara **中文 (台灣)**.
- Di game, buka ☰ → pilih suara untuk karakter ♂ pria dan ♀ wanita, lalu tekan tombol speaker untuk mencoba.

## Fitur AI

Ngobrol bebas, menjawab dengan kalimat sendiri, dan "Tanya arti (AI)" memakai Claude, jadi hanya berjalan di versi claude.ai. Di HP tombol-tombol itu disembunyikan. Semua 18 misi, kamus, radio, motor, dan peta tetap bisa dimainkan offline.

## Isi repo

| Folder | Isi |
|---|---|
| `web/` | Game (index.html) + library (three.js r128, pinyin-pro, opencc-js) + ikon + PWA |
| `android/` | Aplikasi Android (WebView layar penuh, Android TTS, auto-update) |
| `.github/workflows/android-release.yml` | Setiap push ke `main` membangun APK dan menerbitkan Release `v1.0.<nomor>` |
| `.github/workflows/pages.yml` | Menerbitkan `web/` ke GitHub Pages |

## Kunci tanda tangan (sekali saja, disarankan)

Tanpa kunci tetap, setiap APK ditandatangani kunci sementara dan update harus uninstall dulu (progress game ikut hilang). Buat kunci sekali di laptop:

```bash
keytool -genkeypair -v -keystore kaohsiung.jks -alias kaohsiung -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 kaohsiung.jks > kaohsiung.b64   # di Windows: certutil -encode kaohsiung.jks kaohsiung.b64
```

Lalu di GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

- `KEYSTORE_BASE64`: isi file `kaohsiung.b64`
- `KEYSTORE_PASSWORD`: password keystore
- `KEY_ALIAS`: `kaohsiung`
- `KEY_PASSWORD`: password kunci (biasanya sama)

Simpan `kaohsiung.jks` baik-baik dan **jangan** di-commit ke repo.

## Mengaktifkan GitHub Pages

**Settings → Pages → Build and deployment → Source: GitHub Actions**. Setelah itu workflow "Web (GitHub Pages)" akan menerbitkan game.
