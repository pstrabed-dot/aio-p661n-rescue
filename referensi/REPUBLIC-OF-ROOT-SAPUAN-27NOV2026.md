# Sapuan Penuh Grup Republic of Root (@in_root_we_trust) — 27 Nov 2026

Akses anggota terkonfirmasi (user baru bergabung; handle-nya "I may cry" muncul di pesan sambutan Rose). Baca-saja: pencarian kata kunci + daftar Files. Batas: daftar pinned tidak termuat di Telegram Web; utas balasan umumnya tidak dibuka; log 6 Nov berupa screenshot (terbaca sebagian).

## Temuan kunci baru

1. **Format bacaan target-config Penumbra terkonfirmasi dari log nyata** (Yaki, 21 Agu 2026, PenumbraGUI v3.0+(4), perangkat LJ6/HIOS 16, DA MT6789_2.bin): port `USB:0e8d:0003` → "Handshake completed" → **"SBC: true, SLA: false, DAA: true"** → unggah DA1 XML ke 0x00200000 → **GAGAL status 7017 "Protocol Error Failed to upload XML DA1"**. Artinya: (a) format tiga bit yang dibaca Uji BROM v0.26 kita persis format ini; (b) bahkan perangkat SLA:false bisa gagal di tahap unggah DA1 pada firmware terbaru (HIOS/XOS 16 diduga sudah dipatch — diskusi grup 23 Jul: XOS 16 tidak bisa flash AMT/Penumbra, downgrade bisa).
2. **Pengakuan asal DA** (Klee, 13 Jul 2026): "Soalnya da nya hasil maling — dari AMT." Konsisten penuh dengan rantai dump AMT → arsip diablosat → cermin GitHub yang kita verifikasi.
3. **Daftar resmi #163247 tidak berubah sejak 25 Jul 2026** — tidak ada pembaruan, tidak ada penambahan P661N. MT6833 tetap ☑️ "Work Pova 5 Pro" saja.
4. **Tab Files grup: NIHIL untuk kita** — tidak ada DA MT6833, tidak ada DAMT6789.bin sebagai berkas, tidak ada firmware/ROM/recovery P55 5G. Satu-satunya DA yang pernah dipos sebagai berkas: DA_BR_X6871.bin.zip (431,5 KB) dan DA_BR_MT6789_transsion.bin.zip (367,7 KB), keduanya forward rama982, 5 Feb 2026.
5. **P55 5G di grup ini = tema berulang "butuh AMT berbayar"**: server AMT kadang on/off khusus P55 5G (Neko, 22 Jun); "preload hapenya auth gila mahal" (FINOXD, 3 Sep); pertanyaan "amt buat p55 5g aman gk?" (Ibnu, 11 Nov) tanpa jawaban tuntas. Satu-satunya jejak teknis: rahlay (27 Mar) menyebut grup P55 "lagi develop scatter all slot" — tanpa berkas/hasil di grup ini.
6. Peringatan FINOXD (7 Jul): "kalo hape auth usahain jangan sampe brom" + "server off + auth + brick = jangan nangis bang" — konteks risiko hardbrick perangkat ber-auth.
7. Penumbra asalan: rilis Feb 2026 membawa "auth bypass for V6 devices" (forward XTENSEIPrjkt, 5 Feb) + tautan eksploit DA2 "heapb8" (t.me/r0rt1z2_dumpster/69). Log 6 Nov (GT 20 Pro, X6871): baris-baris "Success" per partisi di PenumbraGUI tapi HP tetap brick — pengguna berakhir membeli kredit AMT. Bukti bahwa "Success" di log GUI tidak sama dengan perangkat pulih.
8. Red state di grup ini konsisten = akibat lock BL di atas isi non-stok (banyak laporan), selaras dengan vonis wizard Lock BL kita.

## Konsistensi dengan basis pengetahuan kita
- "Transsion DAA on, SLA off" (Klee) = mekanisme yang sama dari RE Penumbra/mtkclient.
- P55 5G "gabisa" (Penumbra) diucapkan admin & anggota berpengaruh grup ini berulang kali (Jul–Nov 2026), tanpa satu pun bantahan/keberhasilan yang tercatat.
