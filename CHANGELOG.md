## 1.2.0-beta.6 • MCPets Mount Fallback & Aim Lock
- Menambahkan fallback metadata `AlmPet` dan event Bukkit mount/dismount untuk pet MCPets yang memakai driver model custom.
- Grace Fly aktif selama mount pet dan 30 tick setelah turun, tanpa mematikan check combat.
- AutoAim lebih cepat memberi flag pada tiga snap presisi atau perpindahan target cepat.

## 1.2.0-beta.5 • MCPets Integration
- Integrasi event mount resmi MCPets melalui hook opsional tanpa dependency wajib.
- Grace movement hanya diberikan setelah mount pet yang sah; AutoAim dan check combat tetap aktif.

## 1.2.0-beta.4 • Pet Grace & AutoAim
- Memperbaiki grace mount agar berlaku pada Fly, Teleport, freeze, dan koreksi gerakan.
- Menambahkan `autoaim-players-only`; AutoAim dapat mendeteksi lock-on ke mob tanpa mengaktifkan Killaura/Reach untuk mob RPG.
- Mempertahankan kompatibilitas konfigurasi lama dengan default AutoAim mob non-pemain.
- Menambahkan hook opsional `EntityMountPetEvent` MCPets; grace movement hanya aktif setelah mount sah dan MCPets tetap tidak wajib.

## 1.2.0-beta.3 • Auto Update
- Unduhan otomatis, validasi SHA-256 dan identitas JAR, backup, lalu pemasangan saat restart berikutnya. Pasang beta.3 manual sekali dari beta.2.
- Perintah /crac update status, check dan download. Migrasi konfigurasi ke skema 5.
- Masking blok dan cek garis pandang interaksi dijeda selama mount Bukkit dan 30 tick setelah turun. Batas jarak tetap berlaku.
- AutoAim juga memeriksa pelacakan presisi berulang dalam pertarungan jarak dekat.

## 1.2.0-beta.2 • Auto Freeze & Setback
- Freeze setelah pelanggaran mode block, dengan peringatan kepada pemain dan staf.
- Kick setelah enam upaya gerak terpisah dalam satu freeze. Tanpa ban otomatis.
- Pengaturan durasi, toleransi koreksi posisi, dan perintah admin `/crac unfreeze <pemain>`.
- Cadangan otomatis dan migrasi konfigurasi ke skema 4.

## 1.2.0-beta.1 Standalone • Build uji
GUI kontrol internal, staf, moderasi, pre-login limiter, penyamaran lokal dan validasi interaksi blok. Tidak ada dependensi plugin tambahan.

## 1.1.0 Premium — Xiero
Menambahkan Reach, deteksi perpindahan bertahap, pola hover naik-turun, pergantian tiga target dan putaran lintas tick. Tujuan rollback diperiksa di empat sudut. Menambahkan skill, reset, status plugin lokal dan migrasi skema 3.

## 1.0.1 Premium — Xiero
Keempat pemeriksaan menggunakan block secara default. Migrasi konfigurasi lama dengan cadangan otomatis.

## 1.0.0 Premium — Xiero
Rilis awal dengan empat pemeriksaan, pengecualian gerak RPG, banner berwarna, notifikasi staf, inspeksi, grace dan reload.
