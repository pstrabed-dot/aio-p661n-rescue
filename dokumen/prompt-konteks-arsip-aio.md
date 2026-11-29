# KONTEKS PROYEK — AIO P661N RESCUE

Saya khajat (@imaycry), pelajar, pemilik Itel P55 5G (P661N, Dimensity 6080 / MT6833). File ZIP yang saya lampirkan adalah arsip hasil riset saya selama berhari-hari tentang aplikasi penyelamat (rescue) untuk HP ini, namanya AIO P661N Rescue: aplikasi Android HP-ke-HP (via kabel OTG) untuk memulihkan HP yang brick.

Tujuan proyek ini: aplikasi tersebut bisa memulihkan semua kelas brick yang disebabkan software, termasuk hardbrick (HP mati total, preloader mati, parkir di mode BROM).

Isi ZIP:
- `proyek/STATUS.md` — catatan induk proyek: seluruh riwayat, temuan, vonis, dan status terakhir. Baca file ini pertama sebelum menyimpulkan apa pun.
- `proyek/*.bin` — file DA (Download Agent) MT6833: versi stok yang terbukti diterima HP saya di firmware V660, dan pasangan DA hasil riset yang sudah terverifikasi offline (BELUM pernah diuji di perangkat matot beneran).
- `proyek/AIO-P661N-Rescue-v1.3.10.apk` — versi terakhir aplikasi yang terbangun dan sudah diuji di HP saya.
- `catatan-panel/` — rekaman debat beberapa AI atas keputusan-keputusan penting selama riset.
- `riset-rea/` — laporan bedah kode DA, hasil emulasi, dan audit keamanan.
- `log-perangkat/` — log uji nyata dari HP saya selama proyek berjalan.
- `dokumen/` — prompt riset yang pernah dipakai dan catatan harian proyek.

Status jujur proyek saat ini: risetnya tuntas — seluruh permukaan kode DA sudah dibaca dan divonis, dan satu rantai solusi untuk hardbrick sudah ditemukan serta terbukti di level offline dan emulasi. Tetapi langkah pembangunan terakhirnya belum dikerjakan, dan rantai itu belum pernah dibuktikan di unit matot beneran.

Aturan yang selalu berlaku di proyek ini: HP utama saya yang sehat tidak pernah boleh dijadikan bahan uji brick; semua klaim harus berdasarkan bukti nyata (isi file, hash, log perangkat), bukan label atau katanya.
