# CrAntiCheat 1.2.0-beta.5 Standalone • Build uji
**Xiero** · Minecraft Java Edition · Paper · Roleplay RPG

**Panduan cepat** · [Command](#command) · [Permission](#permission) · [Konfigurasi](#konfigurasi) · [Pemasangan](#pemasangan) · [Kompatibilitas](#kompatibilitas-dan-build)

CrAntiCheat memeriksa gerakan dan serangan jarak dekat di server RPG. Kelima pemeriksaan memakai mode `block` pada instalasi baru. Plugin berjalan tanpa dependensi wajib.

## Auto Freeze dan Setback

Mode `block` menahan pemain ketika Fly, Teleport, Reach, KillAura atau AutoAim melewati ambang. Fly mencoba mengembalikan pemain ke pijakan aman. Jika tidak tersedia, pemain didorong turun. Teleport ilegal dibatalkan. Serangan yang melanggar dibatalkan. Mode `alert` dan `off` tidak memicu freeze.

Pemain mendapat peringatan. Gerak horizontal, lompatan, pukulan, peluncuran proyektil dan interaksi biasa ditahan. Kamera dan gerak turun tetap diizinkan. Diam sampai timer habis akan melepas pemain. Sistem menilai gerak yang diterima server, bukan niat pemain. Menahan tombol jalan juga bisa memicu kick. Tidak ada ban otomatis.

| Opsi di bawah `freeze` | Default | Fungsi |
|---|---|---|
| `enabled` | true | Mengaktifkan freeze tanpa mengubah mode deteksi. |
| `fly`, `teleport`, `reach` | 3 | Durasi per aturan dalam detik. |
| `killaura`, `autoaim` | 5 | Durasi saat ambang combat tercapai. |
| `repeat-seconds` | 10 | Durasi minimal pelanggaran berikutnya dalam satu sesi. |
| `repeat-window-seconds` | 60 | Jendela pengulangan sejak freeze terakhir. |
| `kick` | true | Bila false, pemain tetap tertahan tanpa kick. |
| `attempts` | 6 | Jumlah upaya dalam satu freeze sebelum kick. |
| `interval-ticks` | 6 | Jarak minimum antarhitungan. |

Waktu memakai 20 tick per detik. Sepuluh tick awal tidak dihitung. Abaikan gerak horizontal di bawah 0,08 blok jika kenaikan juga di bawah 0,15 blok. Teleport resmi, velocity signifikan dan jeda tick di atas 150 ms mereset hitungan. Mount Bukkit dikecualikan. Jeda skill gerakan dan combat tetap terpisah. Gunakan `/crac inspect Alex` untuk melihat sisa tick dan jumlah upaya. `/crac unfreeze Alex` melepas tahanan dan membersihkan jendela pengulangan tanpa menghapus statistik. Migrasi ke skema 5 mencadangkan config lama.

Uji dua skenario di staging. Setelah terdeteksi dan dikoreksi, berhenti sampai lepas tanpa kick. Ulangi pelanggaran lalu paksa gerakan berkali-kali dan periksa log. Uji pet, skill, teleport dan knockback sebelum produksi. Untuk kalibrasi awal, set `freeze.kick: false` melalui bagian YAML freeze.

## Command

### Modul mandiri v1.2.0-beta.5

Pasang hanya JAR dalam folder plugins. Tidak memerlukan plugin tambahan, koneksi lisensi maupun akses GitHub. Jangan memasang dua sistem rollback bersamaan. Kick otomatis hanya berlaku untuk upaya gerak berulang selama freeze. Pantau MSPT di server uji sebelum produksi.

| Command | Izin dengan awalan cranticheat. | Fungsi |
|---|---|---|
| `/crac menu` | staff | Membuka GUI. Admin dapat mengganti mode lima pemeriksaan dan menyalakan atau mematikan empat proteksi tambahan. Perubahan disimpan ke config.yml. |
| `/crac help`, `/crac logs` | staff | Panduan dan 10 catatan terbaru dari buffer 100 notifikasi, tindakan moderasi dan perubahan GUI. Log juga masuk ke console. |
| `/crac spec` | tools | Masuk spectator atau kembali ke lokasi dan mode asal. |
| `/crac next` | tools | Berpindah ke pemain yang bisa dilihat dalam sesi spectator, termasuk lintas dunia. |
| `/crac vanish` | tools | Sembunyi dari pemain tanpa izin tools sampai dimatikan atau keluar. Tidak menyamarkan pesan join, quit atau chat. |
| `/crac invsee Alex`, `/crac endersee Alex` | tools | Salinan inventaris atau ender chest pemain online, hanya-baca. Buka ulang untuk memperbarui. |
| `/crac kick Alex` | moderate | Memutus sesi pemain online. |
| `/crac ban Alex`, `/crac tempban Alex 2h` | moderate | Blokir UUID pemain online permanen atau sementara. Satuan s, m, h atau d, maksimal 365 hari. |
| `/crac mute Alex` | moderate | Memblokir chat Paper dan perintah pesan umum. Saluran chat khusus dan alias eksternal bisa berbeda. |
| `/crac unban Alex`, `/crac unmute Alex` | moderate | Mencabut hukuman CrAntiCheat lewat nama atau UUID, termasuk offline. |

Sanksi tersimpan di `plugins/CrAntiCheat/moderation.yml`. Hanya command unban dan unmute yang mencabut sanksi. Reset sesi tidak menghapus ban atau mute. Jaga backup file tersebut.

### Proteksi tambahan

Keempat opsi memakai nilai true atau false, default true juga saat upgrade. Tombol GUI mengubah logika internal.

- `antibot` membatasi upaya pada tahap pre-login, 12 per IP dalam 10 detik, 5 per UUID dalam 30 detik dan 80 global dalam 5 detik. Berpotensi membatasi koneksi sah dari IP bersama. Pastikan proxy meneruskan alamat asli. Tidak melindungi jaringan dari DDoS.
- `freecam` menolak klik kanan dan penghancuran blok terlalu jauh atau terhalang blok opak berdasarkan ray trace. Kamera pasif di sisi klien tetap mungkin digunakan.
- `esp` menyembunyikan pemain tanpa garis pandang pada jarak 8–96 blok tiap 6 tick. Pemain glowing dikecualikan. Tab list dapat berubah. Tidak menyamarkan mob atau peti.
- `xray` mengganti tampilan bijih tertutup dengan blok biasa setelah chunk dikirim. Area lokal 13 × 13 × 13, satu lapisan per tick per pemain dan maksimal 512 masker. Tidak mengubah blok dunia. Data chunk asli tetap dapat dibaca client. Untuk proteksi lebih kuat gunakan Anti-Xray bawaan Paper dan matikan opsi lokal jika terjadi konflik.

### Pemeriksaan utama

Perintah utama `/crac` memiliki alias `/cranticheat` untuk semua subcommand. Di konsol, hilangkan tanda `/`. Ganti `<pemain>` dengan nama lengkap pemain yang sedang online. Durasi berupa bilangan bulat **1–60 detik**.

| Command | Permission | Fungsi | Contoh |
|---|---|---|---|
| `/crac` atau `/crac status` | `cranticheat.staff` | Menampilkan mode setiap pemeriksaan dan status plugin lokal. | `/cranticheat status` |
| `/crac inspect <pemain>` | `cranticheat.staff` | Menampilkan ping, status mount, sisa jeda gerak dan combat dalam tick, serta hitungan pelanggaran per jenis. | `/crac inspect Alex` |
| `/crac reload` | `cranticheat.admin` | Membaca ulang konfigurasi. Jika berhasil, seluruh data sesi dan jeda direset. Jika gagal, pengaturan lama tetap berlaku. | `/crac reload` |
| `/crac grace <pemain> <detik>` | `cranticheat.admin` | Menjeda Fly dan Teleport sementara. Pemeriksaan combat tetap aktif. | `/crac grace Alex 3` |
| `/crac skill <pemain> <detik>` | `cranticheat.admin` | Menjeda KillAura, AutoAim dan Reach sementara. Pemeriksaan gerak tetap aktif. | `/crac skill Alex 2` |
| `/crac unfreeze <pemain>` | `cranticheat.admin` | Melepas freeze tanpa menghapus statistik. | `/crac unfreeze Alex` |
| `/crac reset <pemain>` | `cranticheat.admin` | Menghapus data sesi satu pemain, termasuk jumlah pelanggaran dan semua jeda. | `/crac reset Alex` |

Untuk dash, jalankan `crac grace Alex 3` dari konsol tepat sebelum skill aktif. Untuk serangan area yang tercatat sebagai pukulan biasa, gunakan `crac skill Alex 2` hanya selama efek berlangsung. Gunakan nama pemain dari sistem skill tepercaya. Jeda yang lebih pendek tidak memperpendek jeda aktif untuk jenis yang sama.

## Permission

| Permission | Bawaan | Akses |
|---|---|---|
| `cranticheat.tools` | OP | Mewarisi staff. Memberi akses spectator, vanish, invsee dan endersee. |
| `cranticheat.moderate` | OP | Mewarisi staff. Memberi akses kick, ban, tempban, mute dan pencabutan hukuman. |
| `cranticheat.immune` | OP | Mencegah tindakan moderasi dan pemeriksaan inventaris oleh orang lain melalui CrAntiCheat. |
| `cranticheat.staff` | OP | Menerima notifikasi dan memakai status serta inspect. |
| `cranticheat.admin` | OP | Mewarisi staff dan membuka reload, grace, skill serta reset. |
| `cranticheat.bypass` | Nonaktif | Melewati pemeriksaan gerakan, combat dan dunia. Batas pre-login dan moderasi tetap berlaku. |
| `cranticheat.flight` | Nonaktif | Melewati Fly dan pemeriksaan perpindahan bertahap. Batas satu langkah `max-step` tetap aktif. Izin ini tidak memberi kemampuan terbang. |
| `cranticheat.reach.exempt` | Nonaktif | Melewati Reach saja. KillAura dan AutoAim tetap aktif. |

**Pembagian akses** — berikan `cranticheat.staff` kepada moderator dan `cranticheat.admin` kepada pengelola tepercaya. OP tidak otomatis mendapat bypass. Hindari wildcard `cranticheat.*` karena dapat mencakup semua pengecualian.

## Konfigurasi

Edit `plugins/CrAntiCheat/config.yml`, jalankan `/crac reload` lalu periksa `/crac status`. Gunakan `block` untuk mengoreksi gerakan atau membatalkan serangan sambil mengirim notifikasi, `alert` untuk notifikasi saja, atau `'off'` untuk menonaktifkan pemeriksaan.

| Opsi | Default | Keterangan |
|---|---|---|
| `fly`, `teleport`, `killaura`, `autoaim`, `reach` | `block` | Mode diatur terpisah untuk setiap pemeriksaan. |
| `max-step` | 8 | Jarak maksimum per event gerakan dalam blok, rentang 2–100. |
| `burst-distance` | 10 | Perpindahan horizontal bersih dalam jendela 5 tick, rentang 4–128 blok. |
| `air-ticks` | 24 | Lama minimum tanpa tumpuan untuk evaluasi Fly, rentang 12–200 tick. |
| `max-reach` | 4,5 | Jarak dari mata ke titik terdekat hitbox, rentang 3–64 blok. Tulis `4.5` di YAML. |
| `combat-hits` | 4 | Ambang kejadian mencurigakan per jenis untuk KillAura dan AutoAim, rentang 2–30. Reach langsung berlaku. |
| `window-ticks` | 100 | Jendela penghitungan kejadian combat, rentang 10–600 tick. |
| `max-ping` | 250 | Pemeriksaan movement dan combat dilewati jika ping melebihi nilai ini, rentang 50–2000 ms. |
| `players-only` | `true` | Membatasi target Killaura/Reach ke pemain. Nilai `false` juga memeriksa entitas hidup lainnya. |
| `autoaim-players-only` | `false` | Jika `true`, AutoAim hanya memeriksa pemain. Nilai `false` juga mengawasi lock-on ke mob tanpa mengaktifkan Killaura/Reach pada mob. |

### Auto update

Dari beta.2 atau lebih lama, matikan server, cadangkan data dan ganti JAR lama dengan satu JAR beta.3. Nyalakan server. Pemeriksaan pertama berjalan setelah 100 tick (sekitar 5 detik pada 20 TPS), kemudian setiap 6 jam. Proses jaringan berjalan asinkron. Server tidak direstart otomatis.

```yaml
auto-update:
  enabled: true
  download: true
  channel: auto
  interval-hours: 6
```

`auto` mengikuti rilis stabil untuk versi stabil dan mengizinkan semua prarilis untuk versi uji. `beta` mencakup alpha, beta, rc dan stabil. `stable` hanya stabil. Interval 1–168 jam. Pilih `download: false` untuk pemeriksaan saja atau `enabled: false` untuk menonaktifkan updater. Gunakan `/crac reload` setelah mengubah config.

| Perintah | Izin | Fungsi |
|---|---|---|
| `/crac update status` | cranticheat.staff | Versi aktif, kanal dan hasil terakhir |
| `/crac update check` | cranticheat.admin | Periksa tanpa mengunduh |
| `/crac update download` | cranticheat.admin | Unduh dan siapkan pembaruan sekali meski download otomatis nonaktif |

Updater memeriksa 30 rilis publik terakhir dari xieryzen/CrAntiCheat melalui HTTPS, ID repo, penerbit dan pengunggah GitHub Actions, batas ukuran, digest SHA-256 API untuk JAR dan SHA256SUMS.txt, isi checksum, nama, kelas utama, author dan versi plugin. Kepercayaan tetap bergantung pada GitHub dan workflow repo. Belum ada tanda tangan digital independen. Repo privat, akses dibatasi, aset tidak lengkap atau verifikasi gagal menghentikan pembaruan.

Backup berisi JAR aktif, checksum JAR, config.yml dan moderation.yml bila tersedia di `plugins/CrAntiCheat/backups/<versi>-<id>/`. Paper memuat pengganti dari folder update (default `plugins/update/`) pada restart penuh berikutnya. Nama file dipertahankan. Periksa versi dengan `/crac status`. File pending tidak ditimpa. Menonaktifkan updater tidak membatalkan file pending.

Untuk rollback, matikan server, keluarkan JAR CrAntiCheat pending dari folder update, pulihkan satu JAR lama dan config yang sesuai dari backup, atur `auto-update.enabled` ke false sebelum start. Pulihkan moderation.yml hanya bila perlu agar perubahan moderasi baru tetap tersimpan. Backup tidak dihapus otomatis.

### Pet dan AutoAim

Saat memakai kendaraan Bukkit dan selama 30 tick setelah turun, CrAntiCheat memulihkan tampilan blok yang disamarkan dan menjeda cek garis pandang interaksi. Batas jarak 7 blok tetap berlaku jika Freecam aktif. Gunakan `/crac grace <pemain> <detik>` untuk pet virtual yang tidak tercatat sebagai kendaraan. Uji naik dan turun MCPets di area bijih serta interaksi blok. AutoAim juga mengukur arah ke mata atau pusat badan target yang sama dengan galat maksimal 0,35° setelah perubahan arah minimal 3° antarserangan. Deteksi bersifat heuristik. Uji PvP normal dan pelacakan otomatis sebelum produksi.

## Migrasi

Upgrade dari v1.0.1 menambahkan reach dan burst-distance serta mencadangkan config. Mode khusus v1.0.1 dipertahankan. Pada upgrade dari v1.0.0, konfigurasi tanpa config-version dicadangkan di folder plugin sebagai config-backup-*.bak. Mode alert lama diubah sekali ke block. Pilihan off dan ambang khusus dipertahankan. Setelah upgrade, periksa /crac status. Untuk kembali ke versi lama, pulihkan juga file cadangan.

## Pemasangan
1. Cadangkan folder plugins dan gunakan server uji lebih dulu. Matikan server, salin hanya JAR dari folder plugins ke plugins/ server. Jangan pasang mod klien di server.
2. Start ulang. Periksa banner warna merah, emas, aqua dan status ONLINE. Warna mengikuti dukungan terminal. Jalankan /crac status.
3. Edit plugins/CrAntiCheat/config.yml lalu /crac reload. Jika konfigurasi ditolak saat reload, pengaturan lama tetap aktif. Reload berhasil menghapus riwayat sesi.
4. Untuk upgrade, cadangkan konfigurasi dan ganti JAR lama saat server mati. Untuk rollback, kembalikan cadangan atau lepas JAR lalu start ulang.

## Cakupan
| Pemeriksaan | Default | Cara kerja |
|---|---|---|
| fly | block | Mencari hover termasuk pola naik-turun atau naik terus tanpa tumpuan, minimal 24 tick. Mengembalikan pemain ke posisi berpijak terakhir yang lolos pengecekan dasar atau memberi dorongan turun bila posisi tidak tersedia. |
| teleport | block | Membatalkan gerak biasa lebih dari 8 blok per event, termasuk loncatan acak. Memeriksa juga pergeseran horizontal bersih lebih dari 10 blok dalam jendela 5 tick. Tujuan acak tidak bisa dibuktikan dari satu gerakan. Teleport resmi via PlayerTeleportEvent, termasuk RTP, portal dan perintah server, tetap diizinkan. |
| killaura | block | Serangan langsung dengan sudut tidak wajar, termasuk perpindahan target cepat di luar arah pandang. |
| reach | block | Langsung membatalkan serangan ketika jarak dari mata ke titik terdekat hitbox melebihi 4,5 blok. |
| autoaim | block | Putaran pandangan besar dalam satu atau beberapa event yang berulang kali langsung mengarah presisi ke tengah badan atau mata target saat menyerang. |

Tidak ada pemeriksaan CPS, auto-click atau memancing. Klik cepat tetap bisa menghasilkan peringatan bila arah serangan juga mencurigakan. Tidak ada ban otomatis dari pelanggaran combat atau gerakan.

Mode per fitur memakai 'off', alert atau block. Block pada combat membatalkan hit yang memicu ambang. Untuk KillAura dan AutoAim, default 4 kejadian mencurigakan per jenis dalam 100 tick. Hanya hit langsung ke pemain secara default. players-only false memperluas target ke LivingEntity, berisiko pada skill mob dan hitbox khusus. Jarak pusat target di bawah 1,5 blok dilewati. Peringatan dibatasi per pemain per fitur setiap 40 tick. Hitungan bersifat sementara sampai keluar atau reload.

## Pet dan skill
MCPets dan MythicMobs opsional. Jika MCPets terpasang, hook `EntityMountPetEvent` resmi dipakai untuk memberi grace hanya setelah mount sah; tanpa MCPets, deteksi tetap memakai kendaraan/passenger Bukkit. Gerakan saat berkendara dan 30 tick setelahnya dikecualikan dari Fly, Teleport, freeze, dan koreksi; grace manual juga memakai pengecualian yang sama. Combat tetap diperiksa. Untuk pet virtual/plugin lain tanpa event mount, jalankan `crac grace NamaPemain 3` tepat sebelum naik atau saat skill mount dimulai. Izin terbang server, elytra, riptide, efek lompat, levitasi, slow falling, air dan tangga dipertimbangkan oleh cek fly. Ada jeda gerak setelah join, respawn, teleport dan velocity signifikan. Creative, spectator, bypass dan ping di atas max-ping dikecualikan.

Untuk dash atau pet virtual tanpa kendaraan Bukkit, jalankan perintah konsol crac grace NamaPemain 3 tepat sebelum skill. Ganti nama dengan pemain aktual dari sistem skill. Ulangi hanya selama skill sah aktif. Jangan berikan bypass global ke seluruh rank. Gerak bertahap, aim halus, kondisi lag dan plugin yang mengirim damage sebagai serangan langsung bisa menghasilkan deteksi terlewat atau peringatan keliru.

## Catatan integrasi

- cranticheat.reach.exempt melewati jangkauan saja. Default false. Untuk senjata RPG, sesuaikan max-reach (3–64) dengan jangkauan legal terpanjang atau atur izin kontekstual. Jarak didasarkan pada hitbox saat event terjadi tanpa rekonstruksi latensi.
- burst-distance (4–128) mengatur batas perpindahan bertahap. Uji lintasan es, launch pad dan dash. Efek Speed dan walk speed tinggi dilewati oleh pemeriksaan bertahap, sedangkan max-step tetap berlaku.

## Kompatibilitas dan build
| Paper | Java server | Verifikasi |
|---|---|---|
| 1.20.1 build 196 | 21 | Kompilasi API dan uji lokal |
| 1.20.2 sampai 1.21.11 | 21 | Target kompatibilitas, belum diuji per versi |
| 26.1 sampai 26.3 | 25 | Target kompatibilitas, belum diuji per versi |
| 26.4 build 70 alpha | 25 | Kompilasi source terhadap API dengan ECJ 3.45.0, tanpa boot |

API minimum 1.20, bytecode 17. JAR rilis dibangun dengan compiler JDK 21. Referensi metode dan field eksternal org.* sama pada hasil kompilasi API kedua ujung rentang. Ini bukan uji runtime. Tidak ada server live, MCPets, MythicMobs atau client mod yang dijalankan. Rentang versi server tidak menyediakan dukungan protokol lintas versi klien.

Gunakan Linux, JDK 21, bash, curl, unzip, zip dan Python 3. Jalankan `bash package.sh` untuk mengunduh dependensi dengan verifikasi SHA-256, menjalankan tes dan membuat paket di `dist/`. Untuk build offline dengan library server yang sudah tersedia, gunakan contoh berikut.

```bash
API_CP="$(find /srv/paper/libraries -name '*.jar' | paste -sd:)" bash build.sh
sha256sum -c SHA256SUMS
```

Kode StaffSpectator diadaptasi dari CrSecure 1.0.14 karya Xiero. Tidak ada JAR vendor yang disertakan. Uji lokal mencakup logika murni dan metadata, tanpa menjalankan server.

## Uji penerimaan sebelum produksi
1. Dengan pemain survival tanpa bypass, uji lompat, jatuh, berenang, tangga, elytra, knockback, portal, pearl, RTP resmi dan respawn. Periksa console serta /crac inspect.
2. Uji semua pet terbang, turun dari pet dan dash MythicMobs. Periksa mount=true saat berkendara. Jika false, atur grace dari skill sah. Uji ulang pada ping normal.
3. Di arena uji privat, cek hover dan perpindahan mendadak tanpa teleport server. Pastikan koreksi tidak menempatkan pemain dalam blok. Gunakan mode alert bila ada konflik.
4. Uji duel normal, ganti target, skill area, auto-fishing dan klik cepat. Periksa pembatalan hit di ambang dan pastikan serangan normal tetap masuk.
5. Ulangi pada tiap build Paper tujuan. Jika ada error, catat versi Java, Paper, daftar plugin dan stack trace pertama.
6. Uji GUI sebagai moderator dan admin, mode spectator lintas dimensi, pemulihan saat login, vanish, pembatalan interaksi inventaris, mute, unmute, tempban dan unban dengan akun uji. Periksa render bijih setelah ditambang, garis pandang, proxy dan performa saat ramai.

## GitHub Releases

Unduh dari [Releases](https://github.com/xieryzen/CrAntiCheat/releases). Pilih JAR dari versi yang dituju. File lama di root atau folder plugins repo adalah arsip v1.1.0. Untuk verifikasi unduh JAR, ZIP dan SHA256SUMS.txt dari rilis yang sama, lalu jalankan `sha256sum -c SHA256SUMS.txt`. Repo privat memerlukan akses GitHub.

### Menerbitkan patch

1. Ubah versi di resources/plugin.yml, misalnya `version: '1.2.0-beta.4'`. Gunakan `MAJOR.MINOR.PATCH` untuk stabil atau akhiran `-alpha.N`, `-beta.N`, `-rc.N` untuk uji.
2. Tambahkan bagian `## 1.2.0-beta.4` dan catatan perubahan di awal CHANGELOG.md. Perbarui dokumentasi. Kirim perubahan bersamaan ke main.
3. Actions menguji pull request dan push ke main. Hanya versi baru yang lolos pada main yang menghasilkan tag v, rilis dan aset. Versi yang sama tidak menimpa rilis. Untuk pengulangan setelah kegagalan, jalankan workflow manual dari main.
4. Periksa tab Actions dan Releases. Prarilis tidak menggantikan rilis stabil terbaru. Updater beta.3+ menyiapkan versi yang sesuai untuk restart berikutnya.
