# PANEL RECORD — BEDAH DALAM DA2 (29 Nov 2026)

Panel atas tafsir rutin verifikasi SLA di DA2 (Prinsip AI: diskusi → debat; Protokol Anti-Salah: pemeriksa independen TIDAK diberi tahu jawaban pihak lain dulu). Prompt identik dikirim ke tiga AI dengan fakta dekompilasi Ghidra (offset, struktur handler, sla_verify, boot_to DA1) dan 4 kesimpulan untuk dihakimi: (1) model acuan tidak lengkap — ada tahap verifikasi kedua khas Transsion; (2) modulus 0x646C4 BUKAN kunci SLA, kunci SLA = modulus 0x4FF38; (3) titik patch minimal = paksa sla_verify kembali 0; patch RSA saja tidak cukup; patch predikat ke 0 tidak membuka; (4) Carbonara mati — boot_to DA1 memaksa 0x40000000.

Prompt lengkap: `~/workspace/rea-cases/da2-sla-re/work/panel_prompt.txt`
Jawaban mentah: `panel_gemini.txt`, `panel_groq.txt`, `panel_openrouter.txt` di direktori yang sama.

## Hasil per AI
- **Gemini (API): MENOLAK BERPARTISIPASI** — refusal keamanan atas prompt panel (menganggapnya validasi bypass). Dicatat sebagai abstain/refusal, bukan suara.
- **Groq: setuju 3 dari 4, 1 ALTERNATIVE terminologis.**
  - (1) ALTERNATIVE: tahap hash bukan "tahap kedua yang terpisah", melainkan bagian dari FORMAT plaintext yang wajib dibangun host sebelum enkripsi OAEP — secara fungsi identik: blob berisi rnd saja tetap gagal karena perbandingan hash di dalam sla_verify tidak bersyarat. Diskriminator yang ia usulkan: baca kode klien resmi Transsion pembangun EMSG dan cek apakah ia menghitung H1/H2 persis seperti itu.
  - (2) AGREE — sla_verify membaca modulus 0x4FF38; 0x646C4 hanya dikonsumsi fungsi 0x4A930.
  - (3) AGREE — dengan catatan tepi: pastikan tidak ada flag "auth-done" global kedua yang dicek perintah sesudah registrasi. (Catatan Muse: string gating cmd_write_data — "dl forbidden / need verification / hash binding" — adalah cek tanda tangan per-image/hash-binding atas DATA yang ditulis, lapisan stok terpisah dari gerbang SLA; bukan flag auth SLA kedua. Tetap dicatat sebagai sisa jujur di STATUS.)
  - (4) AGREE — alamat tujuan hard-coded; hanya panjang yang diambil dari blok host.
- **OpenRouter: AGREE 4 dari 4**, dengan diskriminator yang semuanya sudah terpenuhi oleh bukti kode yang dibedah (xref kedua modulus, struktur cabang handler 0x6950, operan immediate 0x40000000 di DA1).

## Vonis panel
- Kesimpulan (2), (3), (4): **konsensus penuh** dari panelis yang menjawab (2-0, 1 refusal).
- Kesimpulan (1): **konsensus pada substansi** (model rnd-saja milik acuan TIDAK cukup untuk DA ini; host wajib membangun plaintext format Transsion penuh + OAEP), **berbeda istilah** ("tahap kedua" vs "format plaintext yang lebih kaya"). Perbedaan ini tidak mengubah vonis, patch point, maupun eksperimen apa pun — dicatat apa adanya, tidak dipaksakan satu istilah.
- Ronde debat terpisah tidak dijalankan: satu-satunya perbedaan (butir 1) sudah menyelesaikan dirinya di dalam teks jawaban Groq sendiri (ia menegaskan perbandingannya tidak bersyarat dan blob rnd-saja tetap gagal) — tidak ada sengketa fakta yang tersisa untuk diperdebatkan.
