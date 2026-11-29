# PANEL v1310 — Peran modulus auth-file di dalam DA2 (29 Nov 2026, Prinsip AI)

Pertanyaan: modulus RSA-2048 dari tecno.auth yang tertanam di DA2 (relatif 0x646C4) itu (A) kunci verifikasi SLA untuk SET_REMOTE_SEC_POLICY, (B) kunci verifikasi image/USR_RSA_VFY, atau (C) keduanya?
Panelis: Gemini (gemini-3-flash-preview), Groq GPT-OSS 120B, OpenRouter Nemotron 3 Ultra. Jawaban mentah: r1-*.txt, r2-*.txt di folder ini. TIDAK ada byte kunci yang dikirim ke panel — hanya struktur & vonis.

## Ronde 1 (diskusi independen)
- Gemini: (C), 90% — error OAEP dari handler SLA terhubung ke string rsa/oaep di klaster yang sama; USR_RSA_VFY + string anti-rollback di klaster sama menunjukkan peran ganda.
- GPT-OSS: (B), ±70% — penempatan kontekstual (klaster USR_RSA_VFY/versi); modulus absen dari 12 DA MT6833 lain yang sama-sama punya string handler SLA.
- Nemotron: (B), 90% — argumen absensi yang sama + kolokasi string.

## Fakta ukur baru yang dibawa ke Ronde 2 (bedah sesi ini)
- handle_sla per-DA by design: keyring mtkclient memang berisi banyak pasangan (n,d) per-DA/OEM; host mencari modulus yang muncul di DA yang sedang dipakai → absensi modulus INI dari DA lain DIPREDIKSI juga oleh opsi (A).
- Modulus TIDAK memverifikasi tanda tangan ekor 256 byte DA1 maupun DA2 (PKCS#1 v1.5 × SHA-256/SHA-1/MD5 atas byte kode) → bukan kunci penanda tangan DA dalam konstruksi standar itu.
- Field ekor auth file bukan tanda tangan di bawah modulus ini atas awalan berkas yang jelas (konsisten: tanda tangan penerbit oleh kunci yang lebih tinggi).

## Ronde 2 (debat)
- Gemini: (A), 85% — berbalik dari (C).
- GPT-OSS: (A), ±78% — berbalik dari (B); Fact 4 "mengeliminasi peran verifikasi image standar".
- Nemotron: (A), 88% — berbalik dari (B). Usulan ujinya (cari modulus di keyring mtkclient) SUDAH dijalankan bedah v1.3.9: negatif — modulus ini tidak ada di keyring publik mana pun.

## Vonis panel: 3-0 (A)
Modulus tertanam DA2 = kunci verifikasi SLA tahap DA2 (pasangan privatnya = kunci yang dibutuhkan handle_sla). Status: INTERPRETASI konsensus panel (78–88%), BUKAN bukti perangkat. Ujian penentu tetap: respons SLA bertanda tangan asli (butuh kunci privat — belum ada) atau verifikasi tanda tangan image partisi stok di bawah modulus ini (menguji sisa peran B/C).
