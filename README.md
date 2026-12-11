# KapsulKunci

KapsulKunci adalah aplikasi brankas pesan dan pewarisan aset digital terjadwal. Pemilik dapat mengelola kapsul, anggota, peran, kontribusi, pembagian hak, pesan terenkripsi, dan kondisi rilis. Aplikasi juga menyediakan analisis kewajaran, simulasi keluarnya anggota, dashboard, dan ringkasan PDF.

## Fitur

- **Akun dan akses**: login, registrasi, pemulihan password, sesi, serta pengelolaan pengguna oleh admin.
- **Kapsul dan anggota**: kapsul Draf, peran dengan tarif per jam, anggota, bobot risiko, dan pool royalti.
- **Kontribusi**: log HOURS, CAPITAL, dan IP; bukti opsional; verifikasi atau penolakan dengan jejak audit.
- **Kalkulator ekuitas dan royalti**: pembagian berbasis kontribusi terverifikasi dengan persentase yang tepat berjumlah 100,00%.
- **Kewajaran**: temuan deterministik dan skor 0-100; AI opsional hanya menjelaskan temuan tersebut.
- **Simulasi keluar**: perbandingan redistribusi, buyout tunai, dan skema hibrida tanpa mengubah data sampai hasil diterapkan.
- **Pesan dan rilis**: isi pesan dienkripsi; kondisi rilis dapat berupa tanggal, ketidakaktifan pemilik, atau persetujuan wali. Scheduler memeriksa kapsul tersegel secara berkala dan menyimpan snapshot porsi saat rilis.
- **Dashboard dan PDF**: ringkasan per kapsul maupun global, grafik SVG, dan ekspor PDF ringkasan pembagian hak.

## Arsitektur

```text
Vaadin Views
    |
    v
Use cases ---- Presenter / SvgCharts / PdfExporter
    |
    v
Domain entities + repository interfaces
    |
    +---- JDBC adapters ---- PostgreSQL
    +---- AES-GCM adapter -- VAULT_SECRET
    +---- FileStorage ------ uploads/
    +---- AI adapter ------- OpenAI-compatible API (opsional)

ReleaseScheduler ---- ReleaseUseCase ---- snapshot porsi final
```

View menangani interaksi dan tampilan; aturan bisnis berada di use case dan kelas domain. Repository JDBC menggunakan `PreparedStatement`; H2 dalam mode PostgreSQL dipakai oleh tes.

## Prasyarat

- Java 25
- PostgreSQL
- Apache Maven (`mvn`) yang menggunakan Java 25

Buat database kosong, misalnya `kapsulkunci`, lalu salin contoh konfigurasi dan isi nilai lokal:

```powershell
Copy-Item .env.example .env
```

Atur semua placeholder di `.env`, terutama `DB_PASSWORD`, `ROOT_PASSWORD`, dan `VAULT_SECRET`. Aplikasi membaca `.env` saat mulai; berkas `.env` lokal tidak boleh dimasukkan ke repositori.

### Variabel lingkungan

| Variabel | Fungsi |
| --- | --- |
| `DB_HOST` | Host PostgreSQL (contoh lokal: `localhost`). |
| `DB_PORT` | Port PostgreSQL (umumnya `5432`). |
| `DB_DATABASE` | Nama database, contoh `kapsulkunci`. |
| `DB_USERNAME` | Pengguna database. |
| `DB_PASSWORD` | Password database lokal; isi sendiri, jangan commit. |
| `APP_PORT` | Port HTTP aplikasi (default `8080`). |
| `UPLOAD_DIR` | Direktori bukti kontribusi yang diunggah (default `uploads`). |
| `ROOT_USERNAME` | Username admin awal (default `admin`). |
| `ROOT_PASSWORD` | Password admin awal (default konfigurasi `admin`; segera ganti untuk penggunaan lokal dan jangan gunakan default di server). |
| `OPENAI_ENDPOINT` | Endpoint chat completions OpenAI-compatible; kosong bersama dua variabel AI lain untuk memakai layanan demo tanpa jaringan. |
| `OPENAI_KEY` | API key untuk layanan AI opsional. |
| `OPENAI_MODEL` | Nama model AI opsional. Isi ketiga variabel `OPENAI_*` bersama-sama. |
| `VAULT_SECRET` | Rahasia enkripsi pesan; wajib, minimal 16 karakter, dan jangan digunakan ulang dari contoh publik. |
| `RELEASE_CHECK_SECONDS` | Jeda pemeriksaan scheduler rilis dalam detik (default `60`). |

Buat secret acak baru (32 byte yang dikodekan Base64) dengan OpenSSL:

```text
openssl rand -base64 32
```

Simpan hasilnya hanya di `.env` atau secret manager. Jangan menaruh nilai hasil perintah tersebut di README, `.env.example`, atau kontrol versi.

Jalankan aplikasi:

```text
mvn spring-boot:run
```

## Skema database

Skema dibuat otomatis saat aplikasi mulai. Tabel utama:

- `users`
- `vaults`
- `vault_roles`
- `vault_members`
- `contributions`
- `contribution_reviews`
- `vault_messages`
- `vault_guardian_approvals`
- `vault_share_snapshots`

Relasi kapsul dan data turunannya memakai foreign key; tabel kontribusi, pesan, persetujuan, dan snapshot terkait dengan kapsul atau anggota. Isi pesan hanya disimpan terenkripsi di `vault_messages`, bukan sebagai teks asli. Bukti kontribusi disimpan di direktori `UPLOAD_DIR`.

## Perhitungan dan aturan

### Porsi ekuitas dan royalti

Nilai kontribusi terverifikasi dihitung per anggota:

```text
HOURS   = jam x tarif per jam peran x bobot HOURS
CAPITAL = nominal x bobot CAPITAL
IP      = taksiran nilai x bobot IP
porsi   = nilai terbobot anggota / total nilai terbobot x 100
royalti = pendapatan royalti x pool royalti / 100 x porsi / 100
```

Uang dibulatkan ke dua desimal dengan HALF_UP. Persentase dialokasikan dengan largest-remainder agar jumlahnya tepat 100,00%; jika total kontribusi nol, semua porsi nol.

### Analisis kewajaran

Skor dimulai dari 100 dan dikurangi 20 untuk setiap temuan kritis, 8 untuk peringatan, dan 2 untuk informasi; skor minimum nol. Aturan mencakup jam per entri di atas 16 atau 24 jam, total jam anggota di atas 16 jam per hari pada rentang kontribusi, tarif implisit di luar 0,3-3 kali tarif peran, nominal CAPITAL/IP di atas lima kali median jika tersedia minimal tiga kontribusi sejenis, tanggal masa depan, nilai nonpositif, dan entri duplikat. AI hanya menjelaskan temuan dan tidak menghitung ulang angka.

### Simulasi keluar anggota

Simulasi membandingkan redistribusi proporsional, buyout tunai, dan hibrida (setengah tunai, setengah redistribusi). GOOD_LEAVER memakai vesting (default 24 bulan) dan cliff (3 bulan); BAD_LEAVER hanya menerima pengembalian modal terverifikasi sesuai faktor yang dipilih, sementara IP kembali ke kapsul dan jam kerja tidak dibayar. Rekomendasi deterministik mempertimbangkan kas tersedia dan perubahan porsi. Simulasi tidak mengubah data; aksi Terapkan menandai anggota keluar.

## Data demo dan akun

Saat database kosong, aplikasi membuat admin dari `ROOT_USERNAME`/`ROOT_PASSWORD`, sebuah kapsul demo Draf dengan empat anggota dan peran berbeda, kontribusi campuran untuk demonstrasi kewajaran, serta pesan contoh terenkripsi. Seed dapat dijalankan ulang tanpa menggandakan data demo. Ada pula kapsul demo kedua berstatus Dirilis dengan snapshot porsi dan pesan yang dapat dibuka.

Tanpa override lingkungan, konfigurasi menyediakan `admin` / `admin` sebagai akun awal. Gunakan `ROOT_USERNAME` dan `ROOT_PASSWORD` sendiri, lalu ubah password sebelum mengekspos aplikasi ke jaringan. Nilai ini bukan kredensial produksi.

## Menu dan route

- **Kapsul Saya** — `/`
- **Dashboard** — `/dashboard`
- **Profil** — `/profile`
- **Pengguna** (admin) — `/users`
- **Detail kapsul** — `/vaults/{vaultId}`
- Login — `/login`
- Registrasi — `/register`
- Lupa password — `/forgot-password`

Tombol Keluar tersedia di menu utama setelah login.

## Tes dan coverage

Jalankan seluruh tes dan pemeriksaan coverage:

```text
mvn clean verify
```

JaCoCo memeriksa coverage 100% untuk instruksi, cabang, baris, method, dan class pada kode yang diikutkan. Konfigurasi `pom.xml` mengecualikan package `framework/view` dan `framework/auth`. Tes repository menggunakan H2 dalam mode PostgreSQL.

## Batasan yang diketahui

- Jika variabel `OPENAI_*` kosong, penjelasan AI memakai layanan demo lokal; AI tidak tersedia untuk jaringan atau tidak dihitung sebagai sumber angka.
- Pemeriksaan rilis bergantung pada scheduler dan interval `RELEASE_CHECK_SECONDS`, sehingga rilis terjadwal tidak selalu terjadi tepat pada detik batasnya.
- Pemulihan password saat ini menggunakan pencocokan identitas yang tersedia di aplikasi; belum ada alur email atau verifikasi multi-faktor.
- Bukti kontribusi berada di direktori unggahan aplikasi, sedangkan enkripsi AES-GCM diterapkan pada isi pesan brankas.
- PDF adalah ringkasan informasi, bukan akta hukum atau nasihat hukum.
