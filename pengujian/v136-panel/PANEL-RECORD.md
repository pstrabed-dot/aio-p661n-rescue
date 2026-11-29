# PANEL RECORD — v1.3.6 (Prinsip AI)

Tanggal: 29 Nov 2026 (±09:2x WIB). Metode: satu ronde diskusi
(pertanyaan sama ke tiga model, tanpa debat silang — keputusan
yang diperebutkan bersifat arsitektural, bukan protokol; risiko
yang disebut panel dijawab dengan pin harness).

Peserta: Gemini API (gemini-3-flash-preview), Groq (GPT-OSS),
OpenRouter (Nemotron). Jawaban mentah: `gemini.md`, `groq.md`,
`openrouter.md` di folder ini.

## Q1 — Arsitektur warna log (Workstream D)
Pilihan: (A) field severity di model log + migrasi ratusan titik
emisi; (B) string tetap + tabel aturan murni berurutan (penimpa
NETRAL audit → pola ERROR vonis akhir audit → OK/WARN → bawaan
NETRAL).

**Vonis: B, 3-0.** Alasan bersama: menghindari refactor ratusan
titik emisi yang ter-pin harness string; tabel murni bisa diuji
unit; menegakkan "merah = gagal akhir saja" lewat pola eksplisit.
Risiko yang disebut ketiganya: kerapuhan pencocokan string —
vonis akhir bisa gagal merah bila kata-katanya berubah tanpa
memperbarui tabel. **Mitigasi yang dijalankan:** harness v136
mem-pin tabel baris audit (baris non-kegagalan → bukan ERROR;
baris vonis akhir → ERROR), jadi perubahan kata vonis yang
mematahkan tabel akan mematahkan uji secara terlihat.

## Q2 — Garis batas Hukum Teks (Workstream C)
- (a) Konten Diagnosis Brick (penyebab + jalan keluar + catatan
  kemampuan aplikasi, tampil sesudah user memilih gejala):
  **KEEP 2-1** (Gemini: HIDE). Keputusan: KEEP — itu HASIL dari
  pilihan user, bukan penjelasan fitur; seksi tetap terlipat dan
  paragraf intro seksinya dihapus.
- (b) Daftar langkah wizard + status per langkah: **KEEP 3-0** —
  status satu baris, definisi "hasil/data".
- (c) Paragraf peringatan merah permanen "STATUS: BELUM PERNAH
  DIUJI DI HP…" di bawah judul metode: **HIDE 2 / DELETE 1 —
  tidak ada yang mempertahankan tampil permanen.** Keputusan:
  paragraf tampak DIHAPUS dari ketiga metode Full Flash; isi
  peringatannya tetap hidup di (1) InfoHint seksi (dipendekkan)
  dan (2) dialog konfirmasi tiap wizard — titik keputusan —
  yang memang sudah memuat "BELUM PERNAH DIUJI DI HP". Bonus:
  paragraf itu juga melanggar Hukum Warna (merah bukan vonis
  gagal akhir).
- (d) Baris gerbang Lock BL: **KEEP 3-0** — vonis satu baris
  dengan asal-usulnya = data hasil.

## Konflik prinsip yang dicatat
Hukum Teks (hapus paragraf peringatan) vs keselamatan (peringatan
uji-perangkat): diselesaikan dengan memindahkan peringatan ke
titik keputusan (dialog konfirmasi + InfoHint), bukan menghapus
substansinya. Keselamatan tidak dikorbankan; layar kerja bersih.
