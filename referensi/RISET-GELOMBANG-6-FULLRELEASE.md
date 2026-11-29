# RISET GELOMBANG 6 — Sapuan Terakhir sebelum FULL RELEASE v1.0
Tanggal: 27 Nov 2026 (malam) · Prinsip: prinsip mutlak — tiap jalan mati dibuktikan dari sumber primer; tidak ada sisa "belum dicoba" yang sebenarnya bisa dicoba dari kursi ini.
Dokumen pendamping: [SPEC-LINECODE-IMPLEMENTASI.md](SPEC-LINECODE-IMPLEMENTASI.md) · [gel6-da-session-readonly.md](gel6-da-session-readonly.md) · [gel6-sisa-web.md](gel6-sisa-web.md)

Catatan proses yang wajib tercatat: (1) draf pertama SPEC Linecode hilang karena penulisan agen terinterupsi (status unknown) — spec ditulis ulang induk dari kode dan seluruh klaim kuncinya dicek ulang dari disk; tidak ada hasil yang dianggap ada sebelum terverifikasi. (2) Berkas `penumbra/src/AGENTS.md` adalah prompt-injection yang sudah terdeteksi sejak gelombang RE Penumbra — diabaikan oleh semua agen gelombang ini, tidak dieksekusi, tidak memengaruhi satu pun vonis.

---

## 1. LINECODE — spesifikasi implementasi selesai (SPEC-LINECODE-IMPLEMENTASI.md)

Ekstraksi eksak dari mtkclient + Penumbra untuk hw_code `0x989` kini terdokumentasi per byte/perintah: urutan line-coding (GET_LINE_CODING 0xA1/0x21 → SET_LINE_CODING 12 byte → GET_DESCRIPTOR pemicu), primitif register access 0xDA (u32 big-endian, status LE 2 byte, 0x1A1D = cache issue), tarian geser pointer per operasi (val eksak 0xE4A5–0xE4A7 lalu 0xE49E…), trigger penuh (baca ptr_send di 0xDFE0 +8 → tulis payload ke 0x100A00 → tulis ptr_send), dan daftar patch DA lengkap untuk mode XFLASH.

Keputusan & temuan yang mengikat pembangun v1.0:
- **Payload terpilih: `mt6833_payload.bin` mtkclient** (612 B, sha256 `92159054…`) — yang terbukti terkirim di log #1001; payload Penumbra `brom_defuse.bin` (878 B, sha256 `7f14688e…`) adalah kode mentah yang butuh pengemasan kontainer PENUMBRALC oleh `pack_kamakiri.py` sebelum bisa dipakai logika Penumbra — jalur mtkclient lebih langsung untuk satu target.
- **Risiko anti-rollback #1001 BELUM tertutup kode lokal — kini terukur persis:** patch mtkclient menambal kemunculan *pertama* konstanta `0xC0020053`; pada berkas `MT6833_2.bin` kita konstanta itu muncul **2× di DA2 dan 1× di DA1**, dan patch DA1 tidak menyentuhnya sama sekali. Spec menetapkan penyimpangan sadar yang terukur: tambal semua kemunculan di DA2 (satu variabel berubah), DA1 tidak disentuh pada percobaan pertama.
- **Koreksi tangga Tahap 3 (dari riset sesi DA, §4 di bawah):** PGPT tidak ada di DA1. Tahap 3 resmi terbagi **3a** (DA1 jalan → storage info) dan **3b** (DA2 ter-patch ter-upload → PGPT/slot aktif). Spec sudah diperbarui.
- 6 LUBANG tercatat eksplisit di spec (selisih wValue pemicu 0x02FF vs 0x0200; dua cara ambil line-coding; umur pola patch vs #1001; endianness kode error 0xDA; re-enumerasi Android; sig_len DA1 diambil dari region DA2 di kode mtkclient) — semuanya menjadi variabel uji perangkat, tidak diisi tebakan.

## 2. Sisa gelombang lama — penutupan satu per satu (detail: gel6-sisa-web.md)

| Sisa | Status akhir | Bukti |
|---|---|---|
| (a) Kanal @itelp555gcustomrom | **BUNTU-DENGAN-BUKTI** | Pratinjau publik t.me/s hanya mengembalikan stub kontak; nol postingan terbaca. Jalur login tidak dicoba (di luar mandat baca-saja publik). Isi kanal tidak bisa diverifikasi dari luar — ditutup dari kursi ini. |
| (b) File .txt Rose "instal-customrom" | **TERTUTUP-DARI-KURSI-INI** | File berada di berkas grup Telegram; tidak ada salinan di workspace (dicari menyeluruh) dan grup diskusi tidak punya pratinjau publik. 36 catatan Rose sendiri sudah terambil verbatim gelombang sebelumnya — yang belum terbaca hanya lampiran .txt ini. Satu-satunya jalur tersisa = sesi Telegram Web induk; dicatat sebagai utang sesi induk, BUKAN sebagai hal yang bisa dicoba dari kursi riset. |
| (c) Video Bugjaeger force-fastboot ±2:25 | **TERTUTUP-MATI sebagai video publik** | 6 variasi query YouTube (EN+ID): nol yang cocok. Penguat teknis: Bugjaeger tidak memiliki fungsi force-fastboot dari perangkat mati — fungsi itu milik Android Utility di PC via preloader. Vonis: berkas video Telegram non-publik atau label keliru (Android Utility, bukan Bugjaeger). |
| (d) MEGA V680 [Factory/Signed] | **TERBUKTI metadata; isi TERTUTUP-OLEH-DESAIN** | Tautan Hovatek terdekode dari redirect: `mega.nz/file/BspWSS4C#…` (file tunggal, bukan folder). API publik MEGA: ukuran **4.409.916.421 byte**; atribut terdekripsi lokal dari kunci tautan: nama persis `[Hovatek] Itel Power 55 (P661N-H334IJK-T-GL-231124V680).7z`. Isi .7z (scatter/DA?) tidak bisa diintip tanpa unduh penuh 4,4 GB — tidak dilakukan; status paket: sumber stok V680 factory paling otoritatif yang terverifikasi keberadaannya, isi belum terverifikasi. |
| (e) Grup global P55 — jendela belum dibaca | **TERTUTUP-DARI-KURSI-INI** | Grup diskusi Telegram tidak menerbitkan pratinjau publik (sifat platform, konsisten dengan temuan stub di (a)). Yang sudah tercakup gelombang sebelumnya: jendela 20–27 Nov 2026 + pins + 36 catatan Rose + topik #upv612. Jendela lebih lama hanya bisa disapu lewat sesi Telegram Web induk — utang sesi induk, sama seperti (b). |
| (f) OTA prober — status repo | **TERBUKTI negatif: tidak ada yang baru** | Rilis repo lama terfilter P661N = tepat 6 rilis yang sama (terakhir V631→V641, 15 Mei 2025); **tidak ada rilis "from V660"**; rilis terbaru repo lama keseluruhan 31 Okt 2025. `config-P661N.yml` tidak berubah (`incremental: 250723V660`). Repo baru: nol rilis, configs tanpa P661N. Prober TIDAK dijalankan (sesuai keputusan: memakai identitas perangkat user). Rantai OTA resmi tetap berakhir di **V641**. |

## 3. RED STATE — verifikasi silang terakhir + KOREKSI eksplisit untuk Diagnosis Brick

Pertanyaan gelombang ini: apakah full flash stok via fastboot (dua slot + super + vbmeta stok) terbukti memulihkan red state di P661N/MT6833 dari kasus bernama?

**Jawaban: TIDAK terbukti. Basis bukti bernama untuk Transsion MT6833 ternyata tipis — hanya 4 kasus, semua laporan diri di XDA, tanpa log/video verifikasi, dan NOL di antaranya pulih lewat full flash fastboot:**

1. **Infinix Note 30 5G (X6711, MT6833)** — red state sesudah relock usai flash boot+super via fastboot; unlock ulang ditolak (`Unlock operation is not allowed`); **pulih via AMT** oleh teknisi. (xdaforums.com/t/…4694239)
2. **Infinix Note 30 5G (MT6833)** — pelapor mengklaim pulih via **Android Utility force-fastboot + unlock ulang** (bukan full flash; SP Flash gagal `0xC0060003`). Keyakinan sedang — klaim pelapor, masuk akal mekanismenya (red state kelas lock diselesaikan dengan mengembalikan status unlock, bukan dengan mengganti isi partisi). (xdaforums.com/t/…4665438)
3. **P661N (Harold M. Serrano)** — red state sesudah toggle OEM unlocking; Auth Bypass/SP Flash/Bypass Utility/MTKClient **semua gagal**; tidak teratasi.
4. **P661N V660 (bomi.gg, Okt 2025)** — menyatakan pulih, **metode tidak disebut sama sekali**; tidak bisa dipakai sebagai bukti apa pun.

Pembedaan kelas yang terbukti menentukan: **red state kelas lock** (timbul sesudah relock/lock dengan isi tak lagi cocok) musuhnya adalah *status lock* — jalan pulih yang bernama adalah AMT atau unlock ulang; **red state kelas vbmeta pada perangkat yang tetap unlocked** barulah kelas yang secara mekanisme bisa dipulihkan fastboot — dan untuk kelas itu, bukti MT6833 yang ada justru dari perangkat non-Transsion (Revvl 6 5G). Teori AVB umum tidak boleh lagi ditulis sebagai bukti P661N.

**KOREKSI WAJIB untuk Diagnosis Brick (v0.28 menulis red state "hanya AMT yang terbukti"):** rumusan yang benar tiga bagian —
- Red state sesudah lock/relock: yang terbukti bernama = **AMT** (1 kasus) dan **unlock ulang via force-fastboot Android Utility** (1 kasus, keyakinan sedang). Full flash fastboot pada perangkat ter-lock **tidak bisa jalan** (fastboot menolak tulis saat locked) — jadi "flash stok dulu baru lock" adalah *pencegahan*, bukan *obat*.
- Red state pada perangkat yang **masih unlocked**: full flash stok dua slot + super + vbmeta stok adalah jalan yang masuk akal secara mekanisme AVB dan menjadi isi wizard aplikasi — status buktinya untuk P661N: **belum ada kasus bernama; berlabel teori-kuat, bukan terbukti**.
- Red state P661N yang tidak teratasi juga ada kasusnya (kasus 3) — aplikasi tidak boleh menjanjikan kepastian untuk kelas ini.

Konsekuensi ke v1.0: teks Diagnosis Brick untuk red state diganti rumusan tiga bagian di atas; wizard Lock BL tetap benar sebagai pencegahan (gerbangnya justru mencegah kelas lock), dan tidak ada teks aplikasi yang boleh menyebut full flash sebagai obat red state ter-lock.

## 4. Sesi DA read-only — spesifikasi selesai (gel6-da-session-readonly.md)

- MT6833 = mode **XFLASH/V5** (brom_config mtkclient; Penumbra memilih protokol dari versi berkas DA). Sesi minimal XFlash terdokumentasi per byte: sinkron `0xC0` → SYNC_SIGNAL `0x434E5953` → SETUP_ENVIRONMENT + SETUP_HW_INIT_PARAMS → EMI → SET_CHECKSUM_LEVEL=0.
- **Allowlist read-only final** (dari kode, bukan ingatan): di DA1 — GET_CONNECTION_AGENT, GET_PACKET_LENGTH, GET_EMMC_INFO, GET_UFS_INFO, GET_EXPIRE_DATE. Sesudah DA2 — GET_PARTITION_TBL_CATA + baca PGPT/SGPT 32 KiB lalu parse GPT di host (header 92B, entri 128B, CRC32 wajib), READ_DATA/UPLOAD (baca per partisi), READ_EFUSE, keluarga GET info devctrl. Slot aktif = turunan baca partisi `misc`/`para` (suffix di offset 0x800), bukan opcode tersendiri.
- **Daftar hitam eksplisit** untuk fitur read-only: DOWNLOAD/FORMAT/WRITE_DATA/WRITE_EFUSE (blow)/grup SET/seccfg & rpmb lock-state (jalurnya baca-tulis-balik)/ekstensi keys & key-derive (kunci perangkat — dilarang secara kebijakan)/peek-poke ekstensi. Fitur v1.0 wajib memakai **allowlist**, daftar hitam hanya jaring audit.
- peek/peek32/keys ternyata bukan perintah DA bawaan melainkan ekstensi yang butuh payload tambahan di 0x68000000, dan nomor perintah ekstensinya berbeda antar-tool — alasan tambahan fitur v1.0 tidak menyentuhnya.
- 11 LUBANG tercatat (termasuk: versi persis berkas DA Transsion user menentukan XFlash-vs-XML di jalur Penumbra — di jalur mtkclient sudah pasti XFLASH dari config 0x989).

## 5. Inventarisasi celah terakhir untuk v1.0

| Item | Bukti | Risiko | Vonis |
|---|---|---|---|
| Backup NVRAM/NVDATA milik sendiri via DA (read-only) | readflash ada di kedua tool; komunitas Republic of Root mendemokan Smart Backup NVRAM sebagai langkah standar (kasus Itel RS4) | Rendah untuk backup; penyalahgunaan hanya bila restore lintas perangkat dibuka | **LAYAK v1.0** — backup saja, bersyarat sesi DA; restore ditunda ke gerbang terpisah; tulis IMEI tidak dibangun sama sekali; label "hanya perangkat sendiri" wajib di UI |
| Ekspor log sesi (.txt siap bagikan) | Sesi sudah persisten sejak v0.27 (flash-session.jsonl + History); cara user minta tolong di grup = menempel log | Sangat rendah; MEID/identitas di-mask (4 digit terakhir) | **LAYAK v1.0** |
| Info rantai versi firmware (statis) | Rantai OTA resmi V80→…→V641 + fingerprint P661N-GL (gelombang 4, disegarkan §2f) | Nol (data statis berlabel tanggal) | **LAYAK v1.0** sebagai halaman info |
| Pemeriksa kecocokan paket firmware (penguatan dry-run) | Jebakan nyata terverifikasi: dua super.img (luar ±4 GB vs Global ±1 GB), fw kecil 114,5 MB = pencocok versi bukan paket flash | Rendah (read-only terhadap file) | **LAYAK v1.0** sebagai penguatan dry-run Scatter/Full Flash yang ada |
| Baca info META mode | Gelombang 4: transport cocok, protokol frame tidak dipublikasikan; gerbang = RE SP_META.dll | Nilai info kecil vs getvar + Tes BROM yang sudah ada | **TIDAK LAYAK — parkir dengan alasan tercatat** |
| Hapus preloader untuk paksa BROM | Ditolak dossier gel5-A (satu-arah, destruktif; pintu BROM belum terbukti berguna) | Tinggi | **TIDAK DIMUAT — penolakan dipertahankan** |
| Restore NVRAM lintas perangkat / tulis IMEI | Di luar batas sah | Tinggi | **TIDAK DIMUAT** |
| Terminal manual | Dihapus atas perintah user (v0.24) | — | **Tidak dihidupkan lagi** |

## 6. DAFTAR ISI v1.0 DEFINITIF (yang dibangun dalam SATU build besar)

Status bukti: **[P]** terbukti perangkat (belum ada satu pun — jujur) · **[K]** terbukti kode/uji offline · **[R]** terbukti riset/sumber primer · **[U]** menunggu uji perangkat user.

### A. Inti yang sudah ada — dipertahankan, tanpa klaim naik kelas
1. Flasher fastboot lengkap (Flash Partisi, Perintah, Hapus, ADB Sideload, Force Fastboot) — [K][U]. Gerbang: verifikasi product v0.27 tetap.
2. Full Flash satu pintu (Scatter = default rekomendasi; Cara Grup; Upgrade Firmware) — [K][U]. Gerbang per metode tidak berubah; Lock BL hanya menerima sesi Cara Grup.
3. Wizard UBL & Lock BL bergerbang (termasuk gerbang ODM v0.27) — [K][U]. Teks pencegahan dipertegas hasil §3: lock adalah pencegahan red state, bukan obatnya.
4. Diagnosis Brick — [R], dengan **teks red state diganti rumusan tiga bagian §3** (koreksi gelombang ini wajib masuk).
5. Panduan Masuk BROM + Auto-Detect BROM — [R][U]. Kandidat pertama tetap Vol Down saja.
6. Cek DA & Auth + basis hash dikenal (8 entri) — [K][R].
7. Persistensi sesi flash + kartu sesi terputus — [K][U].

### B. Baru di v1.0 — jalur BROM/DA (dari SPEC Linecode + spec sesi DA)
8. **Tes BROM Read-Only** (sudah ada v0.26) — dipertahankan sebagai gerbang masuk semua fitur BROM. [K][U]
9. **Linecode Tahap 1 — Primitif Read-Only** — [K dari spec §2/§6]. Gerbang: kode tahap ini secara fisik tidak memuat da_write; bukti sukses/gagal = bacaan 0xDFE0 (spec §6). Vonis "unit tidak rentan" adalah hasil sah.
10. **Linecode Tahap 2 — Trigger** — [K dari spec §3/§6]. Gerbang: persetujuan user per tahap (keputusan 27 Nov) + Tahap 1 sukses di unit yang sama.
11. **Linecode Tahap 3a — DA1 + Info Storage** — [K dari spec §5 + sesi DA]. Gerbang: DA hanya MT6833_2.bin hash fd05df0a…; patch host mengikuti spec §4 termasuk penyimpangan anti-rollback terukur (semua kemunculan di DA2); perintah hanya allowlist DA1.
12. **Linecode Tahap 3b — DA2 + Info Perangkat via DA** — [K dari sesi DA]. Isi: PGPT (nama/alamat/ukuran partisi), storage info, slot aktif dari misc. Allowlist wajib; daftar hitam sesi DA berlaku sebagai audit.
13. **Kirim DA eksperimental** (v0.27) — posisinya ditegaskan sebagai anak tangga sesudah Tahap 2, bukan jalur mandiri yang terpisah dari rantai Linecode.

### C. Baru di v1.0 — pelengkap murah berisiko rendah
14. **Backup NVRAM/NVDATA (read-only, via sesi DA)** — [R][K]. Syarat: sesi DA dari fitur 11/12 aktif. Hanya backup; tanpa restore; label perangkat-sendiri.
15. **Ekspor log sesi** (.txt, identitas ter-mask) — [K].
16. **Info versi firmware** (rantai V80→V641 statis berlabel tanggal sumber) — [R].
17. **Pemeriksa kecocokan paket** di dry-run (peringatan dua super + deteksi fw-kecil) — [K][R].

### D. Sengaja TIDAK ada di v1.0 (dengan alasan, agar tidak ditanyakan ulang sebagai "belum dicoba")
Hapus-preloader paksa BROM (ditolak, destruktif) · META mode (parkir, protokol tak terpublikasi) · restore NVRAM lintas perangkat & tulis IMEI (di luar batas sah) · perintah DA tulis apa pun di jalur Linecode (gerbang perintah terpisah sesudah read-only terbukti di perangkat) · terminal manual (perintah user).

### Gerbang rilis v1.0 (definisi "99%" yang berlaku untuk build ini)
Semua fitur A–C lulus uji offline dari spec masing-masing; teks Diagnosis sesuai koreksi §3; tidak ada fitur yang menjanjikan PGPT di DA1; tidak ada klaim "terbukti di perangkat" untuk satu pun fitur tulis/BROM sebelum uji user — label status per fitur ([K]/[R]/[U]) tampil apa adanya di dokumen rilis. Pembuktian perangkat tetap tangga yang sama: Tes Read-Only → Linecode T1 → T2 → T3a → T3b, satu anak tangga satu vonis.
