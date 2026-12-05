package com.khajat.p661nrescue.usb

import java.util.zip.CRC32

/**
 * Logika murni sesi DA XFlash/V5 (v1.0) — dari spesifikasi
 * gel6-da-session-readonly.md (ekstraksi kode Penumbra
 * `core/src/da/xflash/` + mtkclient `Library/DA/xflash/`).
 * Isinya: konstanta perintah + ALLOWLIST yang ditegakkan kode,
 * framing paket, parser storage info eMMC/UFS, parser GPT, dan
 * parser slot aktif dari partisi misc. Tanpa dependensi Android.
 *
 * Pagar (tugas v1.0 butir D; rumusan diluruskan audit total #2
 * §2.1, v1.0.1): semua opcode yang bisa terkirim dari jalur
 * Linecode adalah konstanta enum [Cmd] di file ini — perintah di
 * luar allowlist TIDAK ADA di enum, jadi mustahil terkirim;
 * transportnya (DaSessionClient.sendData) private. [validateCommand]
 * adalah jaring validasi yang dipakai DaSessionClient.sendCmd,
 * dipakai eksplisit juga oleh dua perintah setup syncSession
 * yang tidak lewat sendCmd, dan dipakai harness untuk
 * membuktikan penolakan opcode mentah (DOWNLOAD/WRITE_DATA/
 * FORMAT/WRITE_EFUSE/ekstensi keys & peek semua tertolak).
 */
object DaSessionLogic {

    const val PACKET_MAGIC: Long = 0xFEEEEEEFL
    const val DATA_TYPE_FLOW = 1
    const val DATA_TYPE_MESSAGE = 2
    const val SYNC_SIGNAL: Long = 0x434E5953L
    const val SYNC_BYTE: Int = 0xC0

    /**
     * v1.2.5 (bedah percakapan XFlash): timeout fase sinkron
     * dipersempit supaya SELURUH percakapan sinkron muat nyaman
     * di dalam masa hidup DA1 (±20 detik sesudah JUMP_DA —
     * detach perangkat di log selalu tepat +20 dtk). Acuan
     * Penumbra memasang MIN_TIMEOUT 1 detik untuk seluruh fase
     * ini (protocol.rs upload_stage1: set_timeout(MIN_TIMEOUT)
     * tepat sesudah byte 0xC0). Nilai di sini: tulis 2000 ms,
     * baca 2500 ms → kasus terburuk aritmetika
     * 2000 + (2000+2000+2500)×2 + 2500 = 17.500 ms < 20.000 ms,
     * dan DA yang sehat menjawab dalam hitungan milidetik.
     * (v1.2.4: tulis 5000 / baca 10000 — satu stall menelan
     * 5 detik dan kasus terburuknya jauh melewati masa hidup DA.)
     * v1.3.5: tulis kembali 5000 ms + deadline keras 15 dtk di
     * bawah — lihat SYNC_CONVERSATION_DEADLINE_MS.
     */
    const val SYNC_WRITE_TIMEOUT_MS = 5000
    const val SYNC_READ_TIMEOUT_MS = 2500
    /**
     * v1.3.5 (bedah T3a 29 Nov + vonis panel): deadline KERAS seluruh
     * percakapan sinkron — 15 dtk dari awal syncSession, dicek antar
     * anak tangga. Menggantikan peran aritmetika kasus-terburuk di
     * atas sesudah SYNC_WRITE_TIMEOUT_MS kembali ke 5000 ms (write
     * SETUP_ENVIRONMENT mati di byte 0 persis sesudah stall ±2 dtk =
     * batas lama, di dua run perangkat; DA sibuk boleh butuh lebih).
     * 15 dtk < masa hidup DA ±20 dtk: percakapan berhenti jujur
     * sebelum DA lepas, bukan digantung timeout per-langkah.
     */
    const val SYNC_CONVERSATION_DEADLINE_MS = 15000
    const val GPT_READ_SIZE = 32 * 1024

    /**
     * ALLOWLIST perintah XFlash untuk jalur Linecode v1.0.
     * BOOT_TO & INIT_EXT_RAM & SET_CHECKSUM_LEVEL adalah MESIN SESI
     * (dipakai lapisan sesi di titik yang ditentukan spec sesi §2A),
     * bukan aksi fitur. Perintah tulis DA (DOWNLOAD, WRITE_DATA,
     * FORMAT, FORMAT_PARTITION, WRITE_EFUSE, grup SET selain
     * checksum-level & remote-sec-policy (keduanya mesin sesi
     * bernama), ekstensi 0x0Fxxxx termasuk keys/peek) SENGAJA
     * tidak ada di sini — lihat daftar hitam gel6 §7.
     */
    enum class Cmd(val code: Long) {
        // Perintah utama (grup 0x010000)
        UPLOAD(0x010002),               // baca partisi per nama (readflash)
        READ_DATA(0x010005),            // baca flash per alamat (readoffset)
        BOOT_TO(0x010008),              // mesin sesi: upload DA2 (T3b)
        DEVICE_CTRL(0x010009),
        INIT_EXT_RAM(0x01000A),         // mesin sesi: EMI bila agent=brom
        SETUP_ENVIRONMENT(0x010100),
        SETUP_HW_INIT_PARAMS(0x010101),
        // devctrl GET (grup 0x040000) — read-only
        GET_EMMC_INFO(0x040001),
        GET_UFS_INFO(0x040004),
        GET_DA_VERSION(0x040005),
        GET_EXPIRE_DATE(0x040011),
        GET_PACKET_LENGTH(0x040007),
        GET_PARTITION_TBL_CATA(0x040009),
        GET_CONNECTION_AGENT(0x04000A),
        // v1.4.2: devctrl GET untuk probe devinfo DA1 + set baca
        // reinit DA2 — kode identik di kedua acuan (mtkclient
        // xflash_param.py:48-69; Penumbra cmd.rs:65-93), semua
        // dikirim acuan lewat send_devctrl. Murni baca.
        GET_USB_SPEED(0x04000B),
        GET_RAM_INFO(0x04000C),
        GET_CHIP_ID(0x04000D),
        GET_RANDOM_ID(0x040008),
        GET_HRID(0x040014),
        DA_STOR_LIFE_CYCLE_CHECK(0x080007),
        // v1.3.8: panggilan PERTAMA kedua acuan sesudah BOOT_TO
        // (mtkclient get_sla_status, xflash_lib.py:638; Penumbra
        // handle_sla, protocol.rs:845) — GET read-only, nilai
        // 0 = SLA nonaktif di DA2. Di v1.3.7 kode ini bahkan
        // tidak ada di allowlist, jadi langkah acuan itu tidak
        // pernah terkirim (bedah v1.3.8 di STATUS.md).
        SLA_ENABLED_STATUS(0x040016),
        // v1.3.9: langkah handle_sla kedua acuan bila
        // SLA_ENABLED_STATUS = 1 — SET_REMOTE_SEC_POLICY
        // (0x02000B; mtkclient xflash_param.py:35 == Penumbra
        // cmd.rs:56). Mesin sesi tahap DA2 (pola SET_CHECKSUM_LEVEL):
        // mengirim jawaban otentikasi SLA ke DA2, BUKAN menulis
        // storage. Payload satu-satunya yang dikirim aplikasi ini
        // adalah tanda tangan dummy acuan (256 byte nol) — lihat
        // attemptDa2SlaDummyAuth di DaSessionClient.
        SET_REMOTE_SEC_POLICY(0x02000B),
        // Mesin sesi: SET_CHECKSUM_LEVEL=0 pada langkah setup §2A saja.
        SET_CHECKSUM_LEVEL(0x020003),
    }

    /** Opcode mentah yang DILARANG — untuk audit & uji penolakan. */
    val BLACKLISTED_CODES: Set<Long> = setOf(
        0x010001, // DOWNLOAD (tulis partisi)
        0x010003, // FORMAT
        0x010004, // WRITE_DATA
        0x010006, // FORMAT_PARTITION
        0x010007, // SHUTDOWN
        0x01000D, // WRITE_OTP_ZONE
        0x01000E, // WRITE_EFUSE (blow)
        0x01000F, // READ_EFUSE — read-only tapi di luar fitur v1.0 (LUBANG-7: tanpa interpretasi pun tidak dijanjikan)
        0x010010, // NAND_BMT_REMARK
        0x010011, // SRAM_WRITE_TEST
        0x0F0002, // ExtReadMem (peek) — dilarang sebagai perintah DA di v1.0
        0x0F0004, // ExtReadRegister (peek32)
        0x0F0006, // ExtKeyDerive (keys) — dilarang secara kebijakan
    )

    /** True hanya bila [value] adalah byte sinkron DA (0xC0). */
    fun isDaSyncByte(value: Int): Boolean = value == SYNC_BYTE

    // ---------- v1.3.9: percakapan DA2 sesudah BOOT_TO ----------
    //
    // Riwayat vonis (STATUS.md): kode perintah tahap DA2 identik
    // di kedua acuan dan di aplikasi ini (hipotesis "keluarga kode
    // salah" MATI di bedah v1.3.8). Probe sinkronisasi DA2
    // v1.3.8 sudah DIVONIS PERANGKAT (log 20261129-131527, tiga
    // sesi): DA2 MENOLAK percakapan sinkron gaya DA1 — probe mati
    // di SETUP_ENVIRONMENT (status/drain 0xC0010003; di satu sesi
    // endpoint OUT macet dengan tanda tangan wedge era v1.2.4).
    // UNSETTLED-1 SELESAI untuk pertanyaan sinkron: model acuan
    // benar, probe DICABUT di v1.3.9.
    //
    // Pembuka tahap DA2 yang tersisa (bedah v1.3.9, sitasi
    // berkas): kedua acuan menjalankan handle_sla yang SAMA —
    // mtkclient upload_da (xflash_lib.py:1170-1178): boot_to ->
    // get_sla_status -> handle_sla (bila SLA aktif) -> reinit;
    // Penumbra upload_da (protocol.rs:418-419): boot_to ->
    // handle_sla -> get_packet_length. handle_sla (mtkclient
    // xflash_lib.py:1040-1095; Penumbra protocol.rs:845-897):
    // baca SLA_ENABLED_STATUS (0x040016); bila 1, cari kunci RSA
    // yang modulusnya termuat di byte DA2, ambil tantangan dari
    // GET_DEV_FW_INFO (rnd = byte [4..20), structs.rs:75-80),
    // hitung respons OAEP-SHA256(rnd) dipangkatkan eksponen kunci
    // (sla.py generate_da_sla_signature; rsa.rs rsa_oaep_encrypt),
    // kirim lewat SET_REMOTE_SEC_POLICY (0x02000B). reinit
    // mtkclient (xflash_lib.py:1002-1037) BUKAN langkah keamanan:
    // semua devctrl GET informasi untuk konfigurasi host —
    // Penumbra tidak menjalankannya sama sekali sebelum membaca
    // partisi. Jadi handle_sla MENYELURUH (subsume) bagian reinit
    // yang relevan; panel tidak diperlukan (acuan tidak divergen).
    //
    // Kunci untuk DA2 INI tidak ada di acuan publik mana pun:
    // ke-46 modulus di sla_keys.py mtkclient (termasuk
    // Tecno/Infinix) + satu-satunya kunci lokal Penumbra (Motorola)
    // dicari byte-per-byte (BE, LE, word-swap) di seluruh
    // kontainer MT6833_2.bin — NOL ketemu (bedah v1.3.9). Kedua
    // acuan lalu mengambil jalur yang sama: tanda tangan DUMMY
    // 256 byte nol lewat SET_REMOTE_SEC_POLICY (mtkclient
    // xflash_lib.py:1089-1095; Penumbra protocol.rs:866-876).
    // Itulah yang dibangun di sini. GET_DEV_FW_INFO (0x040013)
    // SENGAJA tidak ditambah ke allowlist: jalur dummy kedua
    // acuan tidak pernah memanggilnya (ia hanya perlu untuk
    // jalur tanda tangan asli).
    //
    // UNSETTLED-3 (diskriminator = log run berikutnya): apakah
    // otentikasi dummy membuka operasi flash tahap DA2 di DA ini.
    // Dummy diterima + bacaan lolos => dummy membuka (SELESAI).
    // Dummy ditolak + bacaan tetap 0xC0010003 => DA2 menuntut
    // tanda tangan asli berkunci yang tidak ada di acuan publik
    // (pertanyaan kunci jadi UNSETTLED berikutnya). Dummy ditolak
    // tapi bacaan lolos => status SLA hanya informasional.

    /** Anak tangga percakapan DA2 sesudah BOOT_TO (urutan handler 3b). */
    val DA2_POST_BOOT_STEPS: List<String> = listOf(
        "BOOT_TO",
        "SLA_STATUS",
        "SLA_AUTH",
        "PACKET_LENGTH",
        "PARTITION_TBL_CATA",
        "UPLOAD_PGPT",
        "READ_DATA_FALLBACK",
    )

    /** Ukuran tanda tangan dummy SLA kedua acuan: 256 byte nol (RSA-2048). */
    const val SLA_DUMMY_SIGNATURE_SIZE = 256

    /** Vonis langkah otentikasi SLA tahap DA2 (DaSessionClient.attemptDa2SlaDummyAuth). */
    enum class SlaAuthOutcome {
        /** SET_REMOTE_SEC_POLICY diterima (status akhir 0 / SYNC_SIGNAL). */
        ACCEPTED,
        /** SET_REMOTE_SEC_POLICY dijawab status perangkat bukan-0. */
        REJECTED,
        /** Status akhir tidak terbaca (transport) — tidak ada vonis perangkat. */
        TRANSPORT_FAILED,
    }

    /**
     * Keputusan murni vonis otentikasi dummy dari hasil
     * [sendData] devctrl SET ([sendOk]) dan status mentah
     * terakhir ([rawStatus], -1 = tidak terbaca). ACCEPTED hanya
     * bila sendData sukses (status 0 / SYNC_SIGNAL, semantik
     * send_data kedua acuan).
     */
    fun slaAuthOutcome(sendOk: Boolean, rawStatus: Long): SlaAuthOutcome = when {
        sendOk -> SlaAuthOutcome.ACCEPTED
        rawStatus == -1L -> SlaAuthOutcome.TRANSPORT_FAILED
        else -> SlaAuthOutcome.REJECTED
    }

    // ---------- v1.3.10: probe diskriminator tahap DA1 ----------
    //
    // Diskriminator bernama dari BEDAH PASCA-v1.3.9 (STATUS.md):
    // biner DA1 memuat string LOG cmd_upload/cmd_read_data
    // (string pustaka perintah bersama — string log BUKAN entri
    // dispatch), kedua acuan menerbitkan operasi flash HANYA
    // sesudah BOOT_TO, dan UPLOAD di tahap DA1 belum pernah
    // dicoba di perangkat. Probe ini menjalankan SET BACA yang
    // sama persis dengan jalur 3b (GET_PARTITION_TBL_CATA ->
    // UPLOAD "PGPT" -> fallback READ_DATA dari awal section
    // user) di sesi DA1 yang sudah tersinkron, SEBELUM BOOT_TO
    // apa pun — konstruksi paketnya adalah fungsi produksi yang
    // sama (readPartitionTblCata/uploadPartition/readData), jadi
    // yang diuji murni tahapnya, bukan byte baru. Read-only:
    // tidak ada perintah tulis yang terkirim dari jalur ini.
    //
    // Vonisnya membedakan tiga keluaran (plus jawaban kategori
    // bukan-GPT): (a) blok PGPT terbaca di tahap DA1 — hipotesis
    // hidup, tabel ditampilkan seperti jalur sukses 3b; (b)
    // perintah baca dijawab UNSUPPORTED_COMMAND — hipotesis
    // mati terbukti status perangkat; (c) transport macet /
    // timeout tanpa status vonis — dicatat apa adanya, sesi
    // ditangani pola pemulihan yang sudah ada (putuskan, Send
    // DA ulang), TANPA mesin pemulihan baru.

    /** Anak tangga set baca probe tahap DA1 (urutan handler probe). */
    val DA1_PROBE_STEPS: List<String> = listOf(
        "PARTITION_TBL_CATA",
        "UPLOAD_PGPT",
        "READ_DATA_FALLBACK",
    )

    /** Status penolakan perintah tak didukung (dispatcher DA). */
    const val UNSUPPORTED_COMMAND: Long = 0xC0010003L

    /** Kategori tabel partisi GPT pada GET_PARTITION_TBL_CATA. */
    const val PARTITION_TBL_CATA_GPT: Long = 0x64L

    /** Vonis probe baca tabel partisi tahap DA1. */
    enum class Da1ProbeVerdict {
        /** Blok PGPT terbaca di tahap DA1 (parse dinilai pemanggil, pola 3b). */
        READ,
        /** DA1 menjawab kategori tabel partisi dan nilainya bukan GPT (PMT). */
        CATEGORY_NOT_GPT,
        /** Perintah baca dijawab UNSUPPORTED_COMMAND — tahap DA1 tidak melayani set baca ini. */
        REJECTED,
        /** Tidak ada bacaan dan tidak ada status penolakan yang teramati — transport/timeout. */
        TRANSPORT_FAILED,
    }

    /**
     * Keputusan murni vonis probe dari bukti handler:
     * [cata] = nilai GET_PARTITION_TBL_CATA (null = tidak
     * terbaca), [blockRead] = blok PGPT berhasil dibaca lewat
     * UPLOAD atau READ_DATA, [unsupportedSeen] = status
     * UNSUPPORTED_COMMAND teramati sebagai status kirim
     * terakhir sesudah salah satu percobaan baca (sampel
     * DaSessionClient.lastSendStatus per percobaan). Kategori
     * bukan-GPT adalah jawaban perangkat yang tuntas untuk
     * anak tangga pertama, jadi ia didahulukan; bacaan yang
     * berhasil mengalahkan sampel penolakan di anak tangga
     * lain (fallback memang disediakan untuk itu).
     */
    fun da1ProbeVerdict(cata: Long?, blockRead: Boolean, unsupportedSeen: Boolean): Da1ProbeVerdict = when {
        cata != null && cata != PARTITION_TBL_CATA_GPT -> Da1ProbeVerdict.CATEGORY_NOT_GPT
        blockRead -> Da1ProbeVerdict.READ
        unsupportedSeen -> Da1ProbeVerdict.REJECTED
        else -> Da1ProbeVerdict.TRANSPORT_FAILED
    }

    /**
     * Jalur yang diambil tombol "Hubungkan Sesi DA" (Tahap 3a)
     * — v1.2.2, bedah JUMP_DA J5. DA1 TIDAK re-enumerasi sebagai
     * PID 0x2001: ia tinggal di koneksi BROM yang sama dan
     * mengirim byte sinkron 0xC0 di sana (kedua keluarga DA
     * mtkclient membaca byte itu di port lama sesudah jump_da).
     * Jadi bila byte sinkron sudah terbukti terbaca di koneksi
     * BROM sesi ini, sesi DA MENEMPEL ke koneksi itu (handoff
     * transport); pemindaian perangkat 0x2001 hanya fallback
     * untuk alur di mana re-enumerasi sungguhan terjadi.
     */
    enum class DaAttachRoute { ATTACH_BROM_CONNECTION, SCAN_DA_DEVICE }

    /** Keputusan murni rute attach sesi DA dari status sinkron koneksi BROM. */
    fun t3aAttachRoute(daSyncedOnBromConnection: Boolean): DaAttachRoute =
        if (daSyncedOnBromConnection) DaAttachRoute.ATTACH_BROM_CONNECTION
        else DaAttachRoute.SCAN_DA_DEVICE

    /**
     * v1.2.4 — Kepemilikan sesi DA mode attach. Sesi yang menempel
     * ke koneksi BromClient hanya sah selama BromClient pemiliknya
     * masih menjadi koneksi BROM yang aktif. Bukti perangkat
     * 28 Nov 14:42 (log 144342): sesi attach dari larian 1 TIDAK
     * gugur saat target lepas & sesi BROM baru tertangkap; Tahap
     * 3a larian 2 lalu menulis SYNC_SIGNAL lewat koneksi lama yang
     * sudah mati ("gagal mengirim SYNC_SIGNAL") padahal DA larian
     * 2 hidup di koneksi baru. Keputusan murni: sesi attach BASI
     * bila pemilik yang tercatat bukan koneksi BROM aktif saat
     * ini — sesi basi wajib dibuang sebelum penulisan apa pun.
     * Sesi mode buka-sendiri (PID 0x2001) tidak terikat BromClient
     * dan tidak dinilai di sini.
     */
    fun attachSessionIsStale(sessionExists: Boolean, sessionIsAttachMode: Boolean, ownerIsCurrentBrom: Boolean): Boolean =
        sessionExists && sessionIsAttachMode && !ownerIsCurrentBrom

    /**
     * v1.2.4 — Rantai pasca-lompatan OTOMATIS. DA1 hanya hidup
     * ±20 detik sesudah JUMP_DA (terukur di perangkat 28 Nov:
     * lompatan 14:41:57, USB lepas 14:42:17), jadi jeda manusia
     * untuk menekan "Hubungkan Sesi DA" + "Tahap 3a" membunuh
     * sesinya sebelum percakapan dimulai. Keputusan murni:
     * rantai otomatis (attach -> syncSession -> info storage)
     * jalan dalam alur Kirim DA yang sama, tanpa tombol, tepat
     * bila lompatan terbukti DAN byte sinkron 0xC0 terkonsumsi.
     * Tombol manual tetap ada sebagai jalur ulang.
     */
    fun shouldAutoRunDaChain(jumped: Boolean, syncByteConsumed: Boolean): Boolean =
        jumped && syncByteConsumed

    /** True hanya bila [code] adalah opcode allowlist DAN bukan blacklist. */
    fun validateCommand(code: Long): Boolean {
        if (code in BLACKLISTED_CODES) return false
        return Cmd.values().any { it.code == code }
    }

    fun cmdFromCode(code: Long): Cmd? = Cmd.values().firstOrNull { it.code == code }

    // ------------------------------------------------------------------
    // Framing paket (gel6 §1): header 12 byte LE {magic, type, length}
    // ------------------------------------------------------------------

    fun buildPacket(payload: ByteArray, dataType: Int = DATA_TYPE_FLOW): ByteArray {
        val out = ByteArray(12 + payload.size)
        putU32le(out, 0, PACKET_MAGIC)
        putU32le(out, 4, dataType.toLong())
        putU32le(out, 8, payload.size.toLong())
        System.arraycopy(payload, 0, out, 12, payload.size)
        return out
    }

    /** (dataType, payloadLength) dari header 12 byte; null bila magic salah/header kurang. */
    fun parsePacketHeader(header: ByteArray): Pair<Int, Int>? {
        if (header.size < 12) return null
        if (u32le(header, 0) != PACKET_MAGIC) return null
        return u32le(header, 4).toInt() to u32le(header, 8).toInt()
    }

    fun u32le(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or ((b[off + 3].toLong() and 0xFF) shl 24)

    fun u64le(b: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 7 downTo 0) v = (v shl 8) or (b[off + i].toLong() and 0xFF)
        return v
    }

    fun putU32le(out: ByteArray, off: Int, value: Long) {
        out[off] = value.toByte()
        out[off + 1] = (value ushr 8).toByte()
        out[off + 2] = (value ushr 16).toByte()
        out[off + 3] = (value ushr 24).toByte()
    }

    fun putU64le(out: ByteArray, off: Int, value: Long) {
        for (i in 0..7) out[off + i] = (value ushr (8 * i)).toByte()
    }

    fun le32(value: Long): ByteArray = ByteArray(4).also { putU32le(it, 0, value) }

    /**
     * EnvParams 20 byte untuk SETUP_ENVIRONMENT (gel6 §2A langkah 4).
     *
     * v1.2.5 — logChannel SENGAJA DIBALIK 2 -> 1 (UART): nilai 2
     * (USB) warisan spec gel6 adalah SATU-SATUNYA byte percakapan
     * sinkron yang menyimpang dari kedua implementasi acuan.
     * mtkclient: mtk_config.py default logchannel="UART" ->
     * setup_env() mengirim log_channel=1 (xflash_lib.py). Penumbra:
     * usb_log_channel mati secara default (flag CLI --usb-log) ->
     * log_channel = 1 + 0 = 1 (protocol.rs upload_stage1).
     * Bukti perangkat 28 Nov 15:50: DA1 berhenti mengalirkan
     * endpoint OUT tepat sesudah SETUP_ENVIRONMENT diproses —
     * konsisten dengan DA mengalihkan jalur log-nya ke USB
     * (channel=2) di titik itu. Nilai lain persis acuan:
     * da_log_level=2 (mtkclient uartloglevel default 2),
     * system_os=1 (OS_LINUX, xflash_param.py), ufs_provision=0,
     * reserved=0.
     */
    fun buildEnvParams(daLogLevel: Long = 2, logChannel: Long = 1, systemOs: Long = 1): ByteArray {
        val out = ByteArray(20)
        putU32le(out, 0, daLogLevel)
        putU32le(out, 4, logChannel)
        putU32le(out, 8, systemOs)
        putU32le(out, 12, 0) // ufs_provision
        putU32le(out, 16, 0) // reserved
        return out
    }

    /** FlashOpParams 56 byte untuk READ_DATA (gel6 §3.4). */
    fun buildFlashOpParams(storageType: Long, partitionType: Long, addr: Long, size: Long): ByteArray {
        val out = ByteArray(56)
        putU32le(out, 0, storageType)
        putU32le(out, 4, partitionType)
        putU64le(out, 8, addr)
        putU64le(out, 16, size)
        return out
    }

    /** Nama status XFlash yang relevan (gel6 §6A) untuk log yang bisa dibaca. */
    fun statusName(status: Long): String? = when (status) {
        0L -> "OK"
        SYNC_SIGNAL -> "SYNC_SIGNAL"
        0x40040004L -> "PROGRESS_TICK"
        0x40040005L -> "PROGRESS_DONE"
        0xC0010001L -> "ERROR"
        0xC0010002L -> "ABORT"
        0xC0010003L -> "UNSUPPORTED_COMMAND"
        0xC0010004L -> "UNSUPPORTED_DEVCTRL (ditoleransi mtkclient untuk devctrl tak dikenal)"
        0xC0010005L -> "PROTOCOL_ERROR"
        0xC0010006L -> "PROTOCOL_BUFFER_OVERFLOW"
        0xC0010007L -> "INSUFFICIENT_BUFFER"
        0xC0020004L -> "DL_FORBIDDEN"
        0xC002002DL -> "ANTI_ROLLBACK_VIOLATION"
        0xC0020052L -> "INVALID_PARTITION_NAME"
        0xC0020053L -> "DA_VERSION_ANTI_ROLLBACK_ERROR"
        0xC0030008L -> "INVALID_GPT"
        0xC0030009L -> "INVALID_PMT"
        0xC003000EL -> "PARTITION_TABLE_NOT_EXIST"
        0xC0040006L -> "PARTITION_NOT_FOUND"
        0xC0040007L -> "READ_PARTITION_TABLE_FAILED"
        0xC0040009L -> "UNKNOWN_STORAGE_TYPE"
        0xC004000BL -> "EXCEED_AVAILABLE_RANGE"
        0xC0040050L -> "EMI_SETTING_VERSION_ERROR"
        0xC0040060L -> "UFS_ERROR"
        0xC0050004L -> "UPLOAD_EXCEPTION"
        0xC0050007L -> "READ_DATA_EXCEPTION"
        0xC0060003L -> "BROM_CMD_SEND_DA_FAILED"
        0xC0070001L -> "DA_VERSION_MISMATCH"
        0xC0070004L -> "DA_HASH_MISMATCH"
        0xC0070005L -> "DA_EXCEED_MAX_NUM"
        else -> null
    }

    // ------------------------------------------------------------------
    // v1.3.0 — Perintah TULIS DA (lapisan protokol saja, lihat catatan)
    //
    // Bedah scope-2 (mtkclient xflash_lib.py + Penumbra xflash/
    // flash.rs, dua implementasi independen): WRITE_DATA (0x010004)
    // dan FORMAT (0x010003) memakai FlashOpParams 56 byte yang
    // IDENTIK dengan READ_DATA (sudah terbukti strukturnya di
    // buildFlashOpParams) dan alur byte yang sama di kedua acuan.
    // Keduanya di kedua acuan HANYA dijalankan sesudah BOOT_TO DA2
    // — tidak pernah ke DA1. DOWNLOAD (0x010001) dan
    // FORMAT_PARTITION (0x010006) hanya ada di Penumbra (mtkclient:
    // enum mati, tanpa call site) → TIDAK dibangun (satu sumber).
    //
    // Perintah-perintah ini SENGAJA tetap di luar enum Cmd dan
    // tetap ditolak validateCommand (jalur umum sendCmd mustahil
    // mengirimnya — pagar v1.0 utuh). Satu-satunya jalan adalah
    // metode khusus DaSessionClient (writeData/formatFlash) yang
    // menuntut tahap DA2 terbukti di sesi itu, dan di rilis ini
    // metode itu BELUM disambungkan ke tombol UI mana pun: sesi
    // DA2 sendiri belum pernah berjalan di perangkat, jadi membuka
    // tombol tulis di atas sesi yang belum terbukti melanggar
    // disiplin gerbang proyek. Status bukti: PROVEN-OFFLINE untuk
    // byte stream (harness v130 vs fixture acuan), BUILT-UNPROVEN
    // untuk perangkat.
    // ------------------------------------------------------------------

    /** Opcode tulis DA yang dibangun di lapisan protokol (bukan allowlist umum). */
    enum class WriteCmd(val code: Long) {
        WRITE_DATA(0x010004),
        FORMAT(0x010003),
    }

    /** True hanya untuk opcode WriteCmd yang dibangun (WRITE_DATA/FORMAT). */
    fun validateWriteCommand(code: Long): Boolean = WriteCmd.values().any { it.code == code }

    /**
     * Checksum potongan WRITE_DATA: jumlah aditif byte & 0xFFFF,
     * dikirim sebagai u32 LE penuh (dua byte tinggi nol) —
     * mtkclient xflash_lib.py writeflash & Penumbra protocol.rs
     * download_data, identik.
     */
    fun additiveChecksum16(data: ByteArray, off: Int = 0, len: Int = data.size - off): Long {
        var sum = 0L
        for (i in off until off + len) sum += data[i].toInt() and 0xFF
        return sum and 0xFFFF
    }

    /**
     * Tiga bagian satu potongan WRITE_DATA (satu send_data di
     * kedua acuan): u32 0, u32 checksum aditif, data mentah.
     */
    fun buildWriteChunkParts(chunk: ByteArray): List<ByteArray> =
        listOf(le32(0), le32(additiveChecksum16(chunk)), chunk)

    // ------------------------------------------------------------------
    // Storage info (gel6 §3.2)
    // ------------------------------------------------------------------

    data class StorageInfo(
        val kindLabel: String,      // EMMC / SDMMC / UFS
        val kindCode: Long,
        val blockSize: Long,
        /** Label ukuran per section, terurut tampil. */
        val sections: List<Pair<String, Long>>,
        val cidHex: String,
        val fwverHex: String,
        val totalSize: Long,
        /** Kode storage_type untuk FlashOpParams READ_DATA. */
        val storageTypeCode: Long,
        /** Kode section user untuk READ_DATA (eMMC User=8, UFS Lu2=3). */
        val userSectionCode: Long,
    )

    /** Parse respons GET_EMMC_INFO (96 byte inti + ekstensi opsional). Null bila kind bukan 1/2. */
    fun parseEmmcInfo(data: ByteArray): StorageInfo? {
        if (data.size < 96) return null
        val kind = u32le(data, 0)
        if (kind != 1L && kind != 2L) return null
        val sections = listOf(
            "boot1" to u64le(data, 0x08),
            "boot2" to u64le(data, 0x10),
            "rpmb" to u64le(data, 0x18),
            "gp1" to u64le(data, 0x20),
            "gp2" to u64le(data, 0x28),
            "gp3" to u64le(data, 0x30),
            "gp4" to u64le(data, 0x38),
            "user" to u64le(data, 0x40),
        )
        return StorageInfo(
            kindLabel = if (kind == 1L) "EMMC" else "SDMMC",
            kindCode = kind,
            blockSize = u32le(data, 4),
            sections = sections,
            cidHex = hex(data, 0x48, 16),
            fwverHex = hex(data, 0x58, 8),
            totalSize = sections.sumOf { it.second },
            // v1.3.0 (audit byte sesi DA): kedua acuan menormalkan
            // storage_type di kabel ke 1 untuk eMMC DAN SDMMC
            // (mtkclient storage.py partitiontype_and_size;
            // Penumbra EmmcStorage::kind() selalu Emmc=1). Kode
            // mentah GET_EMMC_INFO (2 untuk SDMMC) TIDAK dikirim.
            storageTypeCode = 1,
            userSectionCode = 8,
        )
    }

    /**
     * Parse respons GET_UFS_INFO. V1 = 56 byte, V2 = 200 byte; kind
     * wajib 0x30. Urutan LU mengikuti Penumbra (lu0, lu1, lu2) —
     * LUBANG-4 spec sesi: mtkclient membaca terbalik (lu2, lu1, lu0);
     * urutan ini BELUM terverifikasi di P661N, dinyatakan di UI.
     */
    fun parseUfsInfo(data: ByteArray): StorageInfo? {
        if (data.size < 56) return null
        val kind = u32le(data, 0)
        if (kind != 0x30L) return null
        val lu0 = u64le(data, 8)
        val lu1 = u64le(data, 16)
        val lu2 = u64le(data, 24)
        // v1.3.0 (audit byte sesi DA): ambang V1/V2 mengikuti
        // Penumbra UfsInfo::from_bytes — V2 untuk ukuran > 56
        // (bukan >= 200 seperti sebelumnya). Hanya offset CID/
        // fwver yang terpengaruh; offset ukuran LU sama di kedua
        // layout. hex() menjaga offset di luar jangkauan.
        val v2 = data.size > 56
        return StorageInfo(
            kindLabel = "UFS",
            kindCode = kind,
            blockSize = u32le(data, 4),
            sections = listOf("LU0" to lu0, "LU1" to lu1, "LU2" to lu2),
            cidHex = if (v2) hex(data, 34, 20) else hex(data, 32, 16),
            fwverHex = if (v2) hex(data, 54, 8) else hex(data, 48, 4),
            totalSize = lu0 + lu1 + lu2,
            storageTypeCode = 0x30,
            userSectionCode = 3,
        )
    }

    fun hex(data: ByteArray, off: Int, len: Int): String {
        if (off < 0 || off + len > data.size) return ""
        return (0 until len).joinToString("") { "%02X".format(data[off + it]) }
    }

    // ------------------------------------------------------------------
    // GPT (gel6 §3.3): parse di host dari blok PGPT 32 KiB.
    // Validasi WAJIB: CRC32 header + CRC32 array entri.
    // ------------------------------------------------------------------

    data class GptPartition(val name: String, val address: Long, val size: Long)

    /**
     * Cocok-silang nama partisi ke PGPT yang terbaca sesi ini
     * (audit total #2 lubang #7, v1.0.1): gerbang Backup memakai
     * ini supaya nama yang diminta ke DA selalu nama yang BENAR
     * ada di tabel partisi perangkat sesi itu — bukan nama paten
     * yang dipercaya buta. Perbandingan tidak peka huruf besar/
     * kecil (nama GPT di perangkat MTK konsisten kecil, tapi
     * toleransi ini tidak mengubah alamat apa pun).
     */
    fun pgptHasPartition(entries: List<GptPartition>, name: String): Boolean =
        entries.any { it.name.equals(name, ignoreCase = true) }

    data class GptResult(
        val sectorSize: Int,
        val partitions: List<GptPartition>,
    )

    fun crc32(data: ByteArray, off: Int, len: Int): Long {
        val crc = CRC32()
        crc.update(data, off, len)
        return crc.value
    }

    /**
     * Parse blok GPT (32 KiB dari awal section user). Ukuran sektor
     * dideteksi dari {512,1024,2048,4096,8192}: header "EFI PART"
     * harus ada di offset satu sektor. Mengembalikan null bila
     * signature/CRC tidak cocok — hasil parse TIDAK dipercaya tanpa
     * CRC yang lulus (perintah spec §3.3).
     */
    fun parseGpt(block: ByteArray): GptResult? {
        for (sector in intArrayOf(512, 1024, 2048, 4096, 8192)) {
            val hdr = sector
            if (hdr + 92 > block.size) continue
            if (!startsWithAscii(block, hdr, "EFI PART")) continue
            val headerSize = u32le(block, hdr + 12).toInt()
            if (headerSize < 92 || hdr + headerSize > block.size) continue
            val storedHeaderCrc = u32le(block, hdr + 16)
            val hdrCopy = block.copyOfRange(hdr, hdr + headerSize)
            putU32le(hdrCopy, 16, 0)
            if (crc32(hdrCopy, 0, headerSize) != storedHeaderCrc) continue
            val entryLba = u64le(block, hdr + 72)
            val numEntries = u32le(block, hdr + 80).toInt()
            val entrySize = u32le(block, hdr + 84).toInt()
            val storedArrayCrc = u32le(block, hdr + 88)
            // v1.3.0 (audit): entrySize tanpa batas atas + perkalian
            // Int bisa meluap (overflow) — arrayLen negatif lolos cek
            // batas lalu crc32 melempar pengecualian (crash), atau
            // arrayLen kecil-positif menggeser wilayah CRC. Semua
            // hitungan panjang sekarang Long + entrySize dibatasi.
            if (numEntries <= 0 || numEntries > 128 || entrySize < 128 || entrySize > 4096) continue
            val arrayOffL = entryLba * sector
            val arrayLenL = numEntries.toLong() * entrySize
            if (arrayOffL < 0 || arrayOffL + arrayLenL > block.size) continue
            val arrayOff = arrayOffL.toInt()
            val arrayLen = arrayLenL.toInt()
            if (crc32(block, arrayOff, arrayLen) != storedArrayCrc) continue
            val parts = mutableListOf<GptPartition>()
            for (i in 0 until numEntries) {
                val e = arrayOff + i * entrySize
                val typeGuidZero = (0 until 16).all { block[e + it] == 0.toByte() }
                if (typeGuidZero) continue
                val startLba = u64le(block, e + 32)
                val endLba = u64le(block, e + 40)
                // Entri rusak (akhir sebelum awal) dilewati — ukuran
                // negatif tidak pernah masuk daftar partisi.
                if (endLba < startLba) continue
                val name = utf16leName(block, e + 56, 72)
                parts += GptPartition(
                    name = name,
                    address = startLba * sector,
                    size = (endLba - startLba + 1) * sector,
                )
            }
            return GptResult(sector, parts)
        }
        return null
    }

    private fun startsWithAscii(data: ByteArray, off: Int, s: String): Boolean {
        if (off + s.length > data.size) return false
        for (i in s.indices) if (data[off + i] != s[i].code.toByte()) return false
        return true
    }

    private fun utf16leName(data: ByteArray, off: Int, maxBytes: Int): String {
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < maxBytes && off + i + 1 < data.size) {
            val c = (data[off + i].toInt() and 0xFF) or ((data[off + i + 1].toInt() and 0xFF) shl 8)
            if (c == 0) break
            sb.append(c.toChar())
            i += 2
        }
        return sb.toString()
    }

    /**
     * Slot aktif dari isi partisi misc/para: suffix di offset 0x800
     * (definisi mtkclient; label "belum terverifikasi di P661N").
     * Mengembalikan "_a" / "_b" / null (tanpa slot / tidak terbaca).
     */
    fun parseActiveSlot(misc: ByteArray): String? {
        if (misc.size < 0x802) return null
        val suffix = String(misc, 0x800, 2, Charsets.US_ASCII)
        return if (suffix == "_a" || suffix == "_b") suffix else null
    }

    /**
     * v1.3.6 (D) — Status yang DITOLERANSI protokol: bukan kegagalan.
     * 0xC0010004 UNSUPPORTED_DEVCTRL = jawaban DA untuk devctrl yang
     * tidak dikenalnya; mtkclient menoleransinya dan sesi berlanjut
     * (terbukti di perangkat 29 Nov 2026: status ini muncul saat
     * baca tanggal kedaluwarsa di tengah sesi yang akhirnya LOLOS).
     * Emisi log untuk status ini wajib netral, bukan merah.
     */
    fun isToleratedStatus(status: Long): Boolean = status == 0xC0010004L
}

/**
 * v1.3.6 (B) — Keputusan murni rantai Kirim DA yang menyembuhkan
 * diri (self-healing): vonis per langkah percobaan + gerbang
 * percobaan ulang. Bukti perangkat 29 Nov 2026 (log
 * 20261129-090004): percobaan pertama user mati di status ekor
 * JUMP_DA; ia menekan lagi manual dan lolos — rantai kini mengulang
 * SEND_DA sendiri maksimal 2x di sesi preloader yang sama.
 *
 * Keamanan masuk-ulang SEND_DA (dinyatakan dari alur acuan):
 * handler SEND_DA preloader menulis image ke alamat SRAM yang
 * sama menimpa (tidak menumpuk) — mengirim ulang byte yang sama ke
 * sesi yang masih hidup idempoten menurut konstruksi. Bila DA1
 * sebenarnya sudah melompat, langkah gema percobaan berikutnya
 * gagal jujur (DA1 tidak menggemakan 0xD7) dan percobaan gugur
 * tanpa menyentuh flash; DA hidup hanya di SRAM — power cycle
 * target mengakhiri semuanya. Batas total: [MAX_CHAIN_ATTEMPTS]
 * percobaan, masing-masing dengan tenggat percakapan sinkron
 * 15 dtk sendiri; rantai tetap bisa dibatalkan kooperatif (C1).
 */
object DaChainLogic {

    /** 1 percobaan awal + 2 ulang otomatis (perintah user v1.3.6 B2). */
    const val MAX_CHAIN_ATTEMPTS = 3

    /** Langkah rantai tempat sebuah percobaan bisa gugur. */
    enum class ChainStep { SEND_DA, JUMP, SYNC_BYTE, SYNC_SESSION }

    /**
     * B1: hasil JUMP mana yang boleh lanjut ke tunggu byte sinkron
     * 0xC0. PROVEN tentu; STATUS_UNPROVEN juga — 0xC0 dari DA1
     * adalah penentunya. ECHO_MISMATCH berhenti: aliran byte tidak
     * bisa dipercaya.
     */
    fun jumpProceedsToSyncWait(outcome: BromReadOnlyLogic.JumpOutcome): Boolean =
        outcome != BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH

    /**
     * Gerbang percobaan ulang B2: ulang hanya bila percobaan gugur
     * SEBELUM sesi DA tersinkron (kegagalan di SEND_DA / JUMP /
     * byte sinkron / percakapan sinkron), kuota belum habis, dan
     * pekerjaan tidak dibatalkan user.
     */
    fun shouldRetryChain(attemptsUsed: Int, cancelled: Boolean): Boolean =
        !cancelled && attemptsUsed in 1 until MAX_CHAIN_ATTEMPTS
}
