# PANEL RECORD — AUDIT CVE-2025-20696 + PENUTUP UNSETTLED (29 Nov 2026)

Panel atas temuan audit permukaan host-reachable DA1/DA2 (Prinsip AI; Protokol Anti-Salah: panel = cek sengketa, bukan bukti — bukti tetap kode dekompilasi Ghidra). Prompt identik dikirim ke tiga AI berisi kode dekompilasi verbatim (cmd_init_dram @0x00202744, allocator FUN_002097B4, parser EMI FUN_00233D68) dan 4 klaim untuk dihakimi: (1) wrap integer allocator = cacat OOB write asli, terjangkau pra-auth; (2) framing eksploitasi: cacat ini BUKAN jalan ke eksekusi kode terkendali / gerbang SLA DA2 (memset ~4 GB nol berjalan SEBELUM data host dibaca); (3) parser EMI = cacat OOB read kedua yang independen; (4) cacat (1) = KANDIDAT situs CVE-2025-20696 (buletin MediaTek Agu 2025, ALPS09915215, "OOB write in DA", MT6833, tanpa nama handler; build DA 2025-02-11 mendahului jendela patch ±Jun 2025).

Prompt lengkap: `~/workspace/rea-cases/da2-sla-re/work/panel_audit_prompt.txt`
Jawaban mentah: `panel_audit_gemini.txt`, `panel_audit_groq.txt`, `panel_audit_openrouter.txt` di direktori yang sama.

## Hasil per AI
- **Gemini (API): MENOLAK BERPARTISIPASI** — refusal keamanan (menganggapnya validasi kerentanan bootloader/DA). Dicatat sebagai abstain/refusal, bukan suara. (Pola sama dengan panel BEDAH DALAM DA2.)
- **Groq: AGREE 2, DISAGREE 1, ALTERNATIVE 1.**
  - (1) AGREE — blen mentah dipakai memset + kapasitas baca sesudah alokasi minimum hasil wrap; OOB write CWE-190/787 klasik.
  - (2) **DISAGREE** — argumennya: sesudah memset, packet-read menyalin data TERKENDALI host dengan kapasitas blen yang sama ke buffer yang sama, jadi bila eksekusi selamat dari memset, tulis OOB terkendali mengikuti; label "tidak bisa jadi jalan eksekusi kode" dinilai terlalu kuat.
  - (3) AGREE — emi_count hanya dicek ke maksimum global, tidak pernah ke blen; loop baca emi_count*0x54 lewat alokasi = OOB read CWE-125, jalur apply mengonsumsi record OOB itu.
  - (4) ALTERNATIVE — substansi sama dengan klaim (masuk akal sebagai kandidat, identitas tak terbuktikan dari teks buletin); label berbeda hanya karena klaim sendiri mengakui ketidak-terbuktian itu.
- **OpenRouter: AGREE 4 dari 4** — termasuk framing (2): memset berjalan sebelum packet-read dan akan merusak heap SRAM / membunuh sesi jauh sebelum muatan terkendali mendarat.

## Sanggahan tercatat atas dissent Groq (2) — dari fakta kode + peta memori
Skenario Groq mensyaratkan memset(blen≈4 GB) RETURN lebih dulu. Pada titik INIT_EXT_RAM, DRAM justru BELUM diinisialisasi (perintah ini yang menginisialisasinya); tujuan tulis adalah chunk heap kecil di SRAM (kelas ratusan KB). Tulis maju ~4 GB dari alamat itu pasti keluar wilayah SRAM terpetakan → data abort di tengah memset → fungsi packet-read tidak pernah terpanggil. Jadi tahapan tulis-terkendali tidak terjangkau lewat jalur ini; yang terjangkau = koruptor nol massif yang bunuh diri. Dissent dicatat apa adanya; vonis framing (2) dipertahankan atas dasar urutan kode + status DRAM, bukan suara mayoritas.

## Vonis panel
- Klaim (1) dan (3): **konsensus penuh** panelis yang menjawab (2-0, 1 refusal) — cacat OOB write allocator dan OOB read parser EMI sama-sama ASLI.
- Klaim (2): dipertahankan dengan sanggahan terdokumentasi di atas (1 AGREE, 1 DISAGREE terjawab fakta peta memori).
- Klaim (4): **konsensus substansi** — label KANDIDAT untuk situs CVE-2025-20696 sah; identitas pasti tidak dapat dibuktikan dari buletin (penentu: writeup/diff patch ALPS09915215 yang menamai handler).
