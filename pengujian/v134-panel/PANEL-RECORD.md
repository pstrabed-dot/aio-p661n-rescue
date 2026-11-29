# Panel AI v1.3.4 — Catatan Diskusi + Debat (Prinsip AI)

Panel (API, dua ronde penuh): Google Gemini (gemini-3-flash-preview), Groq GPT-OSS 120B, Groq Qwen 3.8 27B, OpenRouter Nemotron 3 Ultra 550B (free). Brief & jawaban mentah: brief-r1.md, r1-*.txt, brief-r2.md, r2-*.txt di folder ini. ChatGPT web/Gemini web tidak dipakai (jalur API cukup; tanpa friksi login).

## Ronde 1 — Diskusi (pertanyaan nav)
- Gemini: LOG (ganti Cari jadi Log; strip log dihapus; search pindah ke ikon top bar Beranda + sheet).
- GPT-OSS: TWO (long-press kartu alat membuka indeks search sebagai sheet).
- Qwen: TWO (tombol bahkan diusulkan 72dp; CTA kontekstual ganti kartu alat; ilustrasi "breathing").
- Nemotron: TWO (LogPanel strip tetap universal; nol-tap log dari semua layar).

## Ronde 2 — Debat (rencana konsolidasi P1–P8 diserang)
- P1 Nav → 2 tombol: KEEP Gemini, KEEP Nemotron, KILL GPT-OSS/Qwen (alasan keduanya menyerang P2/sheet, bukan angka dua itu sendiri; perintah user eksplisit "hilangkan navigasi search"). SELAMAT: DUA tombol.
- P2 Search jadi ikon+sheet: KILL Gemini, KILL GPT-OSS, KILL Nemotron, MODIFY Qwen. MATI — search pensiun total bersama destinasinya (penghapusan yang diminta user; asersi deep-link pensiun, diungkapkan).
- P3 Sapuan lembut: KEEP ×2, MODIFY ×2 (24dp terlalu besar di layar 720p; tonal massal mengaburkan hierarki/kontras). SELAMAT DIMODIFIKASI: radius kartu disatukan 20dp (bukan 24), Divider → spasi, tonal hanya di tempat aman (lihat P7).
- P4 Komposisi malas seksi terlipat: KEEP ×3, MODIFY ×1. SELAMAT sebagai audit: ExpandableSection memakai AnimatedVisibility (isi tidak dikomposisi saat tertutup) + log LazyColumn — terverifikasi di source; tanpa perubahan kode yang perlu.
- P5 Empty state bersama: KEEP ×2, MODIFY ×1 (teks per-alat dipertahankan), KILL ×1 (generik menyembunyikan petunjuk diagnosis). SELAMAT DIMODIFIKASI: pola visual bersama (ikon tonal + satu baris), teks tetap spesifik per konteks.
- P6 Sarang "Debug" di Lanjutan BROM: KEEP ×2, MODIFY ×1, KILL ×1 (Tes Read-Only dipakai SEBELUM flash untuk membuktikan kabel; Linecode dicari saat debug — menyarangkan = kedalaman ketuk + beban kognitif). MATI — akordeon satu tingkat dipertahankan.
- P7 Primer mengikuti status: KEEP ×3, MODIFY ×1 (tukar gaya di tengah alur merusak memori spasial). SELAMAT DIMODIFIKASI: statis, bukan dinamis — "Hubungkan ke BROM / Preloader" turun permanen ke FilledTonalButton; satu-satunya fill kuat di layar BROM = "Kirim DA + Lompat" (error).
- P8 Share sheet otomatis sesudah ekspor: KILL ×2 (perilaku kejutan; risiko OOM/intent berat di RAM 2GB), MODIFY ×2. MATI sebagai otomatis; SELAMAT sebagai manual: tombol "Bagikan" di panel log terbuka — user mengetuk bila mau; isi yang dibagikan = ekspor ter-mask yang sama (LogMaskLogic), bukan log mentah.

## Tidak lolos dari Ronde 1 (tidak masuk rencana, dicatat)
- CTA kontekstual menggantikan kartu alat (Qwen): menyembunyikan alat di balik tebakan status; melanggar "nothing to learn" + risiko flicker status. MATI.
- Ilustrasi "breathing" berdenyut (Qwen): animasi tak berujung — melanggar aturan keras user. MATI.
- Status banner jadi chip di top bar (Qwen): banner adalah status/bukti; mengecilkannya menyembunyikan info. MATI.
- Lanjutan BROM jadi bottom sheet (Gemini): menambah lapisan modal + target deep-link hilang. MATI.
- Ikon mini-log di baris nav (GPT-OSS): menduplikasi strip log yang tetap ada. MATI.
- Spring diperlunak ke 0,95/StiffnessLow (GPT-OSS): bertentangan dengan preferensi terbukti user (press-shrink 0,90 adalah contoh konkret dari user sendiri). MATI.
- Info perangkat & Riwayat dilipat permanen (Nemotron): keduanya sudah terlipat secara bawaan; melipat permanen = menghapus akses. MATI.
- Tiga metode Full Flash digabung (Nemotron) & animateContentSize dihapus (Gemini): premis keliru — struktur sekarang sudah satu ExpandableSection berisi 3 metode, dan aplikasi tidak memakai animateContentSize. TIDAK BERLAKU.
- Haptic tick di LogPanel (Nemotron): tidak pernah masuk rencana/debat formal; tidak dikirim (disiplin: hanya yang selamat dari debat yang dibangun).

## Serangan (ii) yang ditindaklanjuti
- "Header strip log kaku charcoal sudut tajam" (Nemotron): STALE — LogPanel sekarang kartu tonal radius 20dp (v1.3.0+). Terverifikasi source; tanpa perubahan.
- Chevron beranimasi ganda (Nemotron): chevron hanya berputar (transform); tidak ada flip warna. Terverifikasi source; tanpa perubahan.
- Strip log memakan ruang vertikal (Gemini/GPT-OSS/Qwen): ditolak dengan bukti alur — user MENONTON log mengalir SELAMA operasi (Kirim DA); memindahkannya ke destinasi/sheet memaksa pindah layar di tengah operasi. Strip tetap.

## Ronde 3 — Review kode atas diff (Prinsip AI diperluas)
Panelis: Gemini, GPT-OSS 120B, Nemotron (Qwen gugur — rate limit OTPM Groq; dicatat apa adanya).
Semua temuan diverifikasi ke source satu per satu; TIDAK ada yang lolos sebagai bug nyata:
- "graphicsLayer scale tidak ada" (Gemini): kode memakai scaleX/scaleY — artefak parafrase manifest.
- "animateColorAsState untuk warna statis" (Gemini): warna kontainer memang berubah mengikuti selected (dipin v1.3.2/v1.3.3: tween 260 ms).
- "Skala ganda pressShrink x NavButton" (GPT-OSS): NavButton tidak memakai pressShrink; satu-satunya pemakai pressShrink adalah kartu alat (0,97).
- "pressShrink tween, bukan spring" (GPT-OSS): kode memakai animationSpec = Anim.Press persis.
- "ExpandableSection aslinya slideInVertically" (GPT-OSS): keliru — dipulihkan kata-per-kata: fade + expandVertically (STATUS v1.3.3).
- "Hubungkan kehilangan spinner" (GPT-OSS): premis keliru — tombol aslinya memang teks polos tanpa indikator.
- "Tween warna/crossfade tak terdokumentasi" (Nemotron): keduanya dipin STATUS v1.3.2 (200 ms) & v1.3.3 (260 ms, crossfade 180 ms).
- "Izin persisten DA hilang sesudah reboot" (ketiganya): saveRecent SUDAH memanggil takePersistableUriPermission saat file dipilih; loadRecent memvalidasi dengan membuka stream (entri basi tidak pernah tampil sebagai tombol); handler "Pakai DA terakhir" try/catch + log jujur + membersihkan state. Sudah kokoh — tanpa perubahan.
Hasil ronde 3: nol perubahan kode; nilai panelnya adalah verifikasi independen bahwa rekonstruksi setia pada konstanta terdokumentasi.
