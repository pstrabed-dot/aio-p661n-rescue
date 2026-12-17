# GELOMBANG 10 — Audit parser preloader (jalur a): tiga pintu pre-auth

Tanggal: 15 Des 2026. Metode: audit biner offline atas dump preloader user
(`dump_preloader_ufs.bin`, 4.194.304 byte, SHA-256
`0a8b79574967e7cc4639db1011749bd19717998801e322fb817142b656e40b73`, dihitung ulang dari berkas).
Image: header MMM 0x1000 byte, kode 0x6989C byte, nama `preloader_p661n_h334.bin`,
VA mapping terverifikasi sesi sebelumnya: VA = dump_file_offset + 0x200000
(img offset 0 = VA 0x201000). Toolchain: python3 + capstone di workspace (tanpa Ghidra).
Tidak ada perangkat disentuh dalam gelombang ini.

## Tabel vonis

```
func_addr    | handler            | field            | host_ctrl | check_type                          | verdict  | reachable_pre_auth
0x208C7E     | SEND_DA (cmd 0xD7) | len (dword ke-2) | ya        | cmp len,#0x400000; >cap -> assert-log 0x23613C -> failure path 0x235EC4 | BOUNDED  | ya (memang pintu masuknya)
0x208C7E     | SEND_DA            | len              | ya        | cmp len,#0x60000 sebelum RSA; > -> error 0x1D10 | BOUNDED  | ya
0x208C7E     | SEND_DA            | sig_len vs len   | ya        | cmp len,sig_len; len<=sig_len -> log usbdl_verify_da + gagal | BOUNDED | ya
0x208C7E     | SEND_DA            | addr (dword ke-1)| ya        | nilai host DITIMPA literal 0x40200000 di 0x208CF8 sebelum receive | BOUNDED (fixed dest) | ya
0x208C7E     | SEND_DA            | isi DA (len byte)| ya       | terima -> checksum -> gate 0x249710 -> RSA verify 0x23C944; gagal -> wipe buffer | BOUNDED | ya
0x249710     | gate mode verifikasi| config word global | tidak (efuse/config) | mode 0=skip, 0x11=verify, 0x22=cek dinamis via reg 0x24DB84; selain itu assert | BOUNDED di unit SBC (jalur verify; terbukti perangkat: DAA menolak/lolos sesuai tanda tangan) | -
(n/a)        | MMM header image    | magic/hdr_len/total_size/load/len | tidak (dari flash UFS_BOOT saat boot) | di-parse BROM chain saat boot, bukan dari host USB | NOT REACHABLE via USB | tidak
(n/a)        | cert2/seclib        | cert chain dari flash | tidak (partisi flash saat boot) | string cluster ada; handler boot-time tidak dibedah gelombang ini | UNSETTLED untuk boot-time; TIDAK REACHABLE via USB | tidak
dispatch     | SEND_AUTH 0xE2 / SLA 0xE3 / CMD_C8 0xC8 / OLD_SLA 0xC1-0xC3 | - | ya (byte perintah) | TIDAK ADA cmp/handler di dispatch 0x208A20; jatuh ke loop echo 0x208AEC | TIDAK DIIMPLEMENTASIKAN | tidak (diabaikan)
```

## Detail per pintu

### Pintu 2 (utama): handler SEND_DA di cmd dispatch preloader, 0x208C7E

Dispatch utama USB preloader terpetakan di fungsi mulai ~0x208A20: byte perintah dibaca,
digemakan, lalu cmp berantai (0x80, 0x95, 0xA1, 0xA2, 0xC4, 0xC5, 0xC6, 0xC7, 0xD0-0xD5, 0xD7, 0xD8,
0xDB, 0xE1, 0xE7, 0xF0, 0xFB, 0xFD, 0xFE). Case 0xD7 = SEND_DA di 0x208C7E:

1. Baca tiga dword dengan echo: addr -> [sp+0xC], len -> [sp+0x10], sig_len -> [sp+0x14]
   (helper baca 0x208894, helper echo-tulis 0x208830).
2. **Cap len**: `cmp.w len, #0x400000; bls lanjut`. Bila len > 4 MiB: log via printf 0x23A57C
   + assert-log 0x23613C (file/line 0x22A) yang berakhir tail-jump ke failure routine 0x235EC4.
   Penerimaan data normal tidak terjadi di jalur itu. (Halt vs reset persis di 0x235EC4: UNSETTLED,
   tidak memengaruhi vonis bounded.)
3. Kirim status 0. Daftarkan info DA (call 0x235940: tulis len/sig ke struct config).
4. **Destination dipatok**: slot addr host ditimpa literal `0x40200000` (0x208CF8) sebelum receive.
   Jadi kelas bug addr+len wrap / alamat pilihan host tidak hidup di handler ini.
5. Receive len byte via callback USB, hitung checksum XOR-16, kirim checksum+status.
6. Gate verifikasi 0x249710: baca config word global; 0 -> return 0 (skip), 0x11 (17) -> return 1,
   0x22 (34) -> cek dinamis (call 0x24DB84), nilai lain -> log + assert 0x23613C.
   Di unit SBC aktif jalur yang diambil = verify required (konsisten dengan bukti perangkat:
   DA1 stok diterima sesudah verifikasi, DA1 salah tanda tangan ditolak).
7. **Cap kedua**: `cmp.w len, #0x60000; bhi -> error 0x1D10`. DA1 sah 334.360 (0x51A18) lolos di bawahnya.
8. **Check sig_len**: `cmp len, sig_len; bhi verify`. Bila len <= sig_len: log string
   `%s usbdl_verify_da: da_len (0x%x) is less than sig_len (0x%x)` (VA 0x250A88) dan gagal.
9. RSA verify 0x23C944(addr, len-sig_len, addr+(len-sig_len), sig_len). Gagal -> status 0x7024
   (DAA_SIG_VERIFY_FAILED, nama dari tabel mtkclient) + buffer DA di-nol-kan (wipe).
   Sukses -> status 0 + flag byte global = 1 (dipakai gate JUMP_DA 0xD5: belum ada DA sah -> 0x7024).

Vonis pintu 2: **BOUNDED di semua field host-controlled yang diperiksa.** Tidak ada jalur
copy-sebelum-verify yang telanjang: urutannya cap -> terima ke buffer tetap -> checksum ->
gate mode -> cap kedua -> cek sig_len -> RSA. Satu-satunya UNSETTLED kecil: semantik persis
failure routine 0x235EC4 sesudah assert len>4MiB (halt/reset), tidak membuka copy.

### Pintu 1: header MMM

Header image preloader sendiri di img[0:64]: magic `4D 4D 4D 01`, hdr_len 0x38,
string `FILE_INFO`, field load `0x00200F10` di +0x1C, panjang kode `0x6989C` di +0x20.
Ini header on-flash (UFS_BOOT) yang diparse rantai boot BROM→preloader saat power-on.
Host USB tidak bisa menyodorkan MMM ini pada preloader yang sedang jalan.
Vonis: **NOT REACHABLE pre-auth via USB.** (Kelas bug overflow di parser boot-time tidak dinilai
gelombang ini dan tidak relevan: inputnya media flash, bukan host.)

### Pintu 3: cert2 / seclib image auth

String cluster ada dan terbukti: `img_auth_required`, `cert chain vfy fail`,
`cert verify, part = %s, img = %s...`, `pubk auth fail`, `seclib_img_auth_load_sig`,
`img auth ok/fail` — ini rantai verifikasi image boot-time (preloader memverifikasi
gambar partisi dari flash dengan cert chain internal) — bukan parser blob USB.

Bukti penentu dari dispatch USB: **tidak ada handler untuk perintah auth sama sekali.**
Di seluruh fungsi dispatch 0x208A20-0x209200 tidak ada `cmp #0xE2` (SEND_AUTH),
`cmp #0xE3` (SLA), `cmp #0xC8` (CMD_C8/ext-cmd), maupun `0xC1-0xC3` (OLD_SLA).
Byte-byte itu jatuh ke loop head 0x208AEC (digemakan, dibaca perintah berikutnya).
Artinya permukaan cert2 **tidak bisa diumpankan dari host** pada build preloader ini.

Vonis pintu 3: **TIDAK REACHABLE via USB pre-auth.** Kekerasan parser cert2 boot-time:
UNSETTLED (handler seclib tidak dibedah gelombang ini — string PIC/indexed-table membuat
xref langsung tidak trivial, dan kalaupun ada bug boot-time, mengeksploitasinya butuh
kemampuan menaruh image jahat di flash, yaitu sudah punya akses tulis = sirkular untuk tujuan kita).
Kaitan CVE-2025-20730: bulletin Nov 2025 memang mencantumkan MT6833 dan preloader unit ini
build 6 Jan 2025 (sebelum tambalan), tetapi dari permukaan USB yang terbukti ada di build ini,
tidak ada jalur host-controlled menuju parser cert2. Klaim lama "parser cert2 plausibel terdampak"
tetap berstatus keyakinan sedang-tinggi sebagai **kerentanan boot-time**, dan **GUGUR sebagai jalur USB**.

## Jawaban untuk kerangka [G]

- Format vonis per-field di atas menggantikan kutipan hipotetis di kerangka itu:
  field `da_len` yang sesungguhnya adalah dword ke-2 protokol SEND_DA (bukan field file DA),
  dan ia **dicap dua kali** sebelum RSA (4 MiB di pintu masuk, 0x60000 sebelum verify).
- `da_offset` tidak ada di protokol ini; alamat tujuan dipatok 0x40200000.
- "Parse-before-verify" pada jalur SEND_DA memang terjadi secara bentuk (data diterima penuh
  lalu diverifikasi), tetapi dengan tiga pagar di depannya (cap 4 MiB, dest tetap, cap 0x60000,
  sig_len<=len) dan wipe sesudah gagal — tidak ada eksekusi apa pun dari buffer itu sebelum
  tanda tangan lolos (JUMP_DA sendiri meng-gate flag global = 1 dari verifikasi sukses).
- MMM dan cert2 bukan permukaan USB pada build ini (bukti dispatch), jadi dua dari tiga pintu
  kerangka tertutup oleh arsitektur, bukan oleh bounds-check.

## Kesimpulan gelombang 10a

Jalur (a) sebagai **permukaan USB pre-auth: TERTUTUP dengan bukti disassembly.**
Yang tersisa UNSETTLED hanya kekerasan parser boot-time (MMM dari flash, cert2 dari flash) —
yang tidak bisa dicapai host USB dan tidak mengubah vonis perangkat mana pun.
Tidak ada kandidat probe perangkat baru yang lahir dari audit ini.
Gelombang 10 selesai tanpa membakar satu pun percobaan perangkat.
