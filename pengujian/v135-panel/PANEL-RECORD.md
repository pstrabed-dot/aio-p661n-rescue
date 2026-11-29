# PANEL v1.3.5 — Bedah T3a (Prinsip AI: diskusi → debat)

Panelis: Gemini (gemini API), Groq GPT-OSS 120B, Groq Qwen 3.8 27B, OpenRouter Nemotron 3 Ultra 550B free.
Brief & jawaban mentah: brief-r1.txt / r1-*.txt (diskusi), brief-r2.txt / r2-*.txt (debat). Qwen r2 sempat 429 (OTPM) → retry lolos.

## RONDE 1 — DISKUSI (akar masalah, konsensus kuat)
Peringkat gabungan:
1. **Transfer kontrol saat attach (CLEAR_FEATURE×2 + SET_INTERFACE di antara 0xC0 dan SYNC) = tersangka utama** (4/4 panelis peringkat 1–2). Bukti: kedua acuan nol transfer kontrol di titik itu; kegagalan mundur SATU paket persis saat mereka ditambahkan (v1.2.5); CLEAR_FEATURE pemulihan membalas -1 (EP0 DA ikut mati).
2. Desinkronisasi data-toggle host-vs-DA1 (terkait #1; dilemahkan fakta acuan menanggung kelanjutan toggle yang sama dan bekerja).
3. Timeout tulis 2000 ms terlalu pendek untuk DA sibuk + pemulihan CLEAR_FEATURE meracuni (F4 v1.2.5 memperpendek; v1.2.4 5000 ms melangkah lebih jauh).
4. Teori isi paket (log_channel) — mati untuk kegagalan v1.3.4: tulisan yang gagal adalah byte 0/20, DA tidak pernah menerima isinya.
5. Usulan gabung header+payload satu transfer (Gemini, GPT-OSS) — dibantah di debat (lihat F5).

## RONDE 2 — DEBAT atas rencana F1–F5 (vonis per butir)
- **F1 (cabut pembersihan endpoint di jalur attach): KEEP 4/4.** Syarat yang DITOLAK dengan alasan: shim ZLP sebelum SYNC (GPT-OSS — klaim reset-toggle via ZLP bukan mekanisme spec USB; byte stream tak berubah tapi manfaat tak terbukti, variabel baru), shim SET_INTERFACE sesudah klaim/sebelum 0xC0 (Nemotron — memindahkan operasi tersangka beberapa detik lebih awal; di mode attach interface diklaim BromClient jauh sebelum lompatan; 0xC0 adalah byte IN, bukan tulisan host). Kontingensi yang disepakati panel bila F1 saja gagal di tulisan PERTAMA: release/claim interface sebagai resync toggle (Gemini) — antrean eksperimen v1.3.6, bukan rilis ini.
- **F2 (hapus pemulihan CLEAR_FEATURE di writeRaw; coba lagi polos sekali + jeda 100 ms): KEEP 4/4** (2 suara dengan modifikasi yang DITOLAK: drain IN singkat sebelum retry — Qwen, berisiko memakan paket status & mengacaukan akuntansi paket; reset-toggle sebelum retry — GPT-OSS, alasan sama seperti shim ZLP).
- **F3 (timeout tulis fase sinkron kembali 5000 ms + tenggat percakapan keras 15 dtk): KEEP 4/4.** Modifikasi Qwen tenggat 30 dtk MATI: masa hidup DA ±20 dtk membuat tenggat 30 dtk tak pernah tercapai; 15 dtk menyisakan margin.
- **F4 (log durasi per transfer + nama transfer yang gagal): KEEP 4/4.**
- **F5 (jangan gabung header+payload; jangan ubah byte/urutan/bacaan/log_channel): KEEP 4/4** — pemisahan transfer persis acuan; SETUP_ENV v1.2.4 terpisah dan LOLOS; menggabung = variabel baru tanpa bukti.

## Yang tetap UNSETTLED (tidak ditebak)
- Mekanisme internal DA1: apakah transfer kontrol attach yang membunuh tumpukan USB-nya, atau desync toggle, atau DA sibuk >timeout — firmware DA tertutup; log perangkat berikutnya (dengan F4) yang membedakan: tulisan pertama gagal = toggle; tulisan lambat tapi lolos = DA sibuk; titik mati berpindah lagi = transfer kontrol bukan (satu-satunya) penyebab.
- Apakah +20 dtk = watchdog DA / batas sinkron / lain — gejala tenggat, bukan penyebab; tak ada perbaikan sisi host yang diklaim untuknya.
- Apakah jalur open() (PID 0x2001) juga harus kehilangan pembersihannya — di luar bukti (jalur itu belum pernah jalan di perangkat); dipertahankan apa adanya di rilis ini, dicatat.
