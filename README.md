# CrAntiCheat 1.1.0 Premium
**Xiero** · Minecraft Java Edition · Paper · Roleplay RPG

**Panduan cepat** · [Command](#command) · [Permission](#permission) · [Konfigurasi](#konfigurasi) · [Pemasangan](#pemasangan) · [Kompatibilitas](#kompatibilitas-dan-build)

CrAntiCheat memeriksa gerakan dan serangan jarak dekat di server RPG. Kelima pemeriksaan memakai mode `block` pada instalasi baru. Plugin berjalan tanpa dependensi wajib.

## Command

Perintah utama `/crac` memiliki alias `/cranticheat` untuk semua subcommand. Di konsol, hilangkan tanda `/`. Ganti `<pemain>` dengan nama lengkap pemain yang sedang online. Durasi berupa bilangan bulat **1–60 detik**.

| Command | Permission | Fungsi | Contoh |
|---|---|---|---|
| `/crac` atau `/crac status` | `cranticheat.staff` | Menampilkan mode setiap pemeriksaan dan status plugin lokal. | `/cranticheat status` |
| `/crac inspect <pemain>` | `cranticheat.staff` | Menampilkan ping, status mount, sisa jeda gerak dan combat dalam tick, serta hitungan pelanggaran per jenis. | `/crac inspect Alex` |
| `/crac reload` | `cranticheat.admin` | Membaca ulang konfigurasi. Jika berhasil, seluruh data sesi dan jeda direset. Jika gagal, pengaturan lama tetap berlaku. | `/crac reload` |
| `/crac grace <pemain> <detik>` | `cranticheat.admin` | Menjeda Fly dan Teleport sementara. Pemeriksaan combat tetap aktif. | `/crac grace Alex 3` |
| `/crac skill <pemain> <detik>` | `cranticheat.admin` | Menjeda KillAura, AutoAim dan Reach sementara. Pemeriksaan gerak tetap aktif. | `/crac skill Alex 2` |
| `/crac reset <pemain>` | `cranticheat.admin` | Menghapus data sesi satu pemain, termasuk jumlah pelanggaran dan semua jeda. | `/crac reset Alex` |

Untuk dash, jalankan `crac grace Alex 3` dari konsol tepat sebelum skill aktif. Untuk serangan area yang tercatat sebagai pukulan biasa, gunakan `crac skill Alex 2` hanya selama efek berlangsung. Gunakan nama pemain dari sistem skill tepercaya. Jeda yang lebih pendek tidak memperpendek jeda aktif untuk jenis yang sama.

## Permission

| Permission | Bawaan | Akses |
|---|---|---|
| `cranticheat.staff` | OP | Menerima notifikasi dan memakai status serta inspect. |
| `cranticheat.admin` | OP | Mewarisi staff dan membuka reload, grace, skill serta reset. |
| `cranticheat.bypass` | Nonaktif | Melewati semua pemeriksaan CrAntiCheat. |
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
| `max-ping` | 250 | Semua pemeriksaan dilewati jika ping melebihi nilai ini, rentang 50–2000 ms. |
| `players-only` | `true` | Membatasi target combat ke pemain. Nilai `false` juga memeriksa entitas hidup lainnya. |

**Batas v1.1.0** — pembaruan JAR masih manual. Perintah `/crac update` belum tersedia.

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

Tidak ada pemeriksaan CPS, auto-click atau memancing. Klik cepat tetap bisa menghasilkan peringatan bila arah serangan juga mencurigakan. Tidak ada ban, kick, pemindaian file pemain, deteksi merek client atau telemetri. Tidak ada modul Freecam karena hanya muncul sebagai contoh dalam diskusi.

Mode per fitur memakai 'off', alert atau block. Block pada combat membatalkan hit yang memicu ambang. Untuk KillAura dan AutoAim, default 4 kejadian mencurigakan per jenis dalam 100 tick. Hanya hit langsung ke pemain secara default. players-only false memperluas target ke LivingEntity, berisiko pada skill mob dan hitbox khusus. Jarak pusat target di bawah 1,5 blok dilewati. Peringatan dibatasi per pemain per fitur setiap 40 tick. Hitungan bersifat sementara sampai keluar atau reload.

## Pet dan skill
MCPets dan MythicMobs opsional. Status loaded hanya menandai plugin aktif. Deteksi mount memakai kendaraan/passenger Bukkit, tanpa API khusus kedua plugin. Gerakan saat berkendara dan 16 tick setelahnya dikecualikan. Combat tetap diperiksa. Izin terbang server, elytra, riptide, efek lompat, levitasi, slow falling, air dan tangga dipertimbangkan oleh cek fly. Ada jeda gerak setelah join, respawn, teleport dan velocity signifikan. Creative, spectator, bypass dan ping di atas max-ping dikecualikan.

Untuk dash atau pet virtual tanpa kendaraan Bukkit, jalankan perintah konsol crac grace NamaPemain 3 tepat sebelum skill. Ganti nama dengan pemain aktual dari sistem skill. Ulangi hanya selama skill sah aktif. Jangan berikan bypass global ke seluruh rank. Gerak bertahap, aim halus, kondisi lag dan plugin yang mengirim damage sebagai serangan langsung bisa menghasilkan deteksi terlewat atau peringatan keliru.

## Catatan integrasi

- cranticheat.reach.exempt melewati jangkauan saja. Default false. Untuk senjata RPG, sesuaikan max-reach (3–64) dengan jangkauan legal terpanjang atau atur izin kontekstual. Jarak didasarkan pada hitbox saat event terjadi tanpa rekonstruksi latensi.
- burst-distance (4–128) mengatur batas perpindahan bertahap. Uji lintasan es, launch pad dan dash. Efek Speed dan walk speed tinggi dilewati oleh pemeriksaan bertahap, sedangkan max-step tetap berlaku.
- /crac status juga mengecek keberadaan PacketEvents, Vulcan, BotSentry, ExAntiCheat dan RayGuard pada server lokal. Tidak ada hook, pemasangan otomatis atau perubahan konfigurasi eksternal. Modul bot, Xray dan freecam tidak disertakan. Hindari dua sistem koreksi gerakan bersamaan. BotSentry di proxy tidak terlihat dari backend.

## Kompatibilitas dan build
| Paper | Java server | Verifikasi |
|---|---|---|
| 1.20.1 build 196 | 21 | Kompilasi API dan uji lokal |
| 1.20.2 sampai 1.21.11 | 21 | Target kompatibilitas, belum diuji per versi |
| 26.1 sampai 26.3 | 25 | Target kompatibilitas, belum diuji per versi |
| 26.4 build 70 alpha | 25 | Kompilasi source terhadap API dengan ECJ 3.45.0, tanpa boot |

API minimum 1.20, bytecode 17. JAR rilis dibangun dengan compiler JDK 21. 127 referensi metode dan field eksternal org.* sama pada hasil kompilasi API kedua ujung rentang. Ini bukan uji runtime. Tidak ada server live, MCPets, MythicMobs atau client mod yang dijalankan. Rentang versi server tidak menyediakan dukungan protokol lintas versi klien.

Build ulang di Linux dengan JDK 21, bash, curl, sha256sum dan Python 3 melalui ./build.sh. Default memakai Spigot API 1.20.1 shaded build 66 dengan checksum terkunci. Jika diunduh dari GitHub tanpa izin eksekusi, gunakan `bash build.sh`. Hasil lokal identik dengan build Paper 196. Untuk memakai library Paper, set API_CP ke classpath absolut API dan dependensi yang dipisahkan tanda titik dua. Lihat TESTS.txt dan jalankan sha256sum -c SHA256SUMS.

## Uji penerimaan sebelum produksi
1. Dengan pemain survival tanpa bypass, uji lompat, jatuh, berenang, tangga, elytra, knockback, portal, pearl, RTP resmi dan respawn. Periksa console serta /crac inspect.
2. Uji semua pet terbang, turun dari pet dan dash MythicMobs. Periksa mount=true saat berkendara. Jika false, atur grace dari skill sah. Uji ulang pada ping normal.
3. Di arena uji privat, cek hover dan perpindahan mendadak tanpa teleport server. Pastikan koreksi tidak menempatkan pemain dalam blok. Gunakan mode alert bila ada konflik.
4. Uji duel normal, ganti target, skill area, auto-fishing dan klik cepat. Periksa pembatalan hit di ambang dan pastikan serangan normal tetap masuk.
5. Ulangi pada tiap build Paper tujuan. Jika ada error, catat versi Java, Paper, daftar plugin dan stack trace pertama.
