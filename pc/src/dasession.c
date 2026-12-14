/* dasession.c — port DaSessionClient.kt + DaSessionLogic.kt
 * (AIO v1.4.17 = v1.4.18) untuk aplikasi Windows .exe AIO BROM PC,
 * termasuk alur tombol DA Session di MainActivity.kt (BromScreen):
 * Connect DA Session, Sync + Storage Info, Upload DA2 + Partition
 * Table, Partition Table via DA1 / v2, DA1 Devinfo Probe,
 * Backup NVRAM/NVDATA.
 *
 * Protokol XFlash/V5 apa adanya dari sumber: paket Flow header
 * 12 byte LE {magic 0xFEEEEEEF, type, length}, status = paket data
 * berisi u32 LE, devctrl = DEVICE_CTRL + sub-perintah + data +
 * status. Pagar allowlist DaSessionLogic.Cmd ditegakkan di
 * send_cmd(); dua perintah setup syncSession divalidasi eksplisit
 * sebelum send_data() langsung (pengecualian bernama sumber).
 * TIDAK ada writeData/formatFlash yang diekspos (sumber juga tidak
 * menyambungkannya ke tombol tab BROM).
 *
 * Transport dari main.c (aio.h): io_write menulis semua byte atau
 * gagal, io_read_some membaca sebagian. Bacaan tepat-N di sini
 * meniru readExact sumber: potongan timeout 1000 ms sampai tenggat.
 *
 * Catatan port: header yang diizinkan tidak memuat jam dinding /
 * sleep, jadi (a) deadline percakapan sinkron 15 dtk dan deadline
 * upload 120 dtk ditegakkan sebagai anggaran stall (timeout yang
 * benar-benar habis menunggu), bukan waktu dinding; timeout
 * per-langkah persis sumber; (b) jeda 100 ms sebelum satu retry
 * tulis polos dan durasi terukur di log kegagalan tulis tidak
 * direproduksi — retry-nya sendiri, tanpa transfer kontrol,
 * persis sumber.
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include "aio.h"

/* ---------- konstanta DaSessionLogic ---------- */
#define PACKET_MAGIC        0xFEEEEEEFu
#define DATA_TYPE_FLOW      1
#define DATA_TYPE_MESSAGE   2
#define SYNC_SIGNAL         0x434E5953u
#define SYNC_BYTE           0xC0
#define SYNC_WRITE_TIMEOUT_MS        5000
#define SYNC_READ_TIMEOUT_MS         2500
#define SYNC_CONVERSATION_DEADLINE_MS 15000
#define GPT_READ_SIZE       (32 * 1024)
#define SLA_DUMMY_SIGNATURE_SIZE 256
#define UNSUPPORTED_COMMAND 0xC0010003u
#define PARTITION_TBL_CATA_GPT 0x64u
#define CATA_MAJOR_CODE     0x00040009u   /* ProbeV142Logic */
#define CATA_SELECTOR_DEFAULT 0u
#define DA2_LOAD_ADDR       0x40000000ull /* DaPatchLogic.DA2_LOAD_ADDR */
#define DA2_PATCH_OFFSET    0x10A4C       /* Kamakiri2Logic.PATCH_OFFSET */

/* Allowlist DaSessionLogic.Cmd (urutan + nama enum sumber). */
enum {
    CMD_UPLOAD, CMD_READ_DATA, CMD_BOOT_TO, CMD_DEVICE_CTRL,
    CMD_INIT_EXT_RAM, CMD_SETUP_ENVIRONMENT, CMD_SETUP_HW_INIT_PARAMS,
    CMD_GET_EMMC_INFO, CMD_GET_UFS_INFO, CMD_GET_DA_VERSION,
    CMD_GET_EXPIRE_DATE, CMD_GET_PACKET_LENGTH, CMD_GET_PARTITION_TBL_CATA,
    CMD_GET_CONNECTION_AGENT, CMD_GET_USB_SPEED, CMD_GET_RAM_INFO,
    CMD_GET_CHIP_ID, CMD_GET_RANDOM_ID, CMD_GET_HRID,
    CMD_DA_STOR_LIFE_CYCLE_CHECK, CMD_SLA_ENABLED_STATUS,
    CMD_SET_REMOTE_SEC_POLICY, CMD_SET_CHECKSUM_LEVEL,
    /* Jalur Enter BROM via DA session (bukan porting sumber AIO):
       handler bawaan DA2 stok, dibuktikan dari tabel dispatch DA2
       MT6833_2.bin (code 0x020009 -> 0x4000664D tulis; 0x0E0003 ->
       0x400065C9 baca). Keduanya di belakang whitelist register
       DA2 yang kosong di stok (status 0xC004000D bila ditolak). */
    CMD_SET_REGISTER_VALUE, CMD_DEVICE_CTRL_READ_REGISTER,
    CMD_COUNT
};
static const struct { uint32_t code; const char *name; } CMDS[CMD_COUNT] = {
    { 0x010002u, "UPLOAD" },
    { 0x010005u, "READ_DATA" },
    { 0x010008u, "BOOT_TO" },
    { 0x010009u, "DEVICE_CTRL" },
    { 0x01000Au, "INIT_EXT_RAM" },
    { 0x010100u, "SETUP_ENVIRONMENT" },
    { 0x010101u, "SETUP_HW_INIT_PARAMS" },
    { 0x040001u, "GET_EMMC_INFO" },
    { 0x040004u, "GET_UFS_INFO" },
    { 0x040005u, "GET_DA_VERSION" },
    { 0x040011u, "GET_EXPIRE_DATE" },
    { 0x040007u, "GET_PACKET_LENGTH" },
    { 0x040009u, "GET_PARTITION_TBL_CATA" },
    { 0x04000Au, "GET_CONNECTION_AGENT" },
    { 0x04000Bu, "GET_USB_SPEED" },
    { 0x04000Cu, "GET_RAM_INFO" },
    { 0x04000Du, "GET_CHIP_ID" },
    { 0x040008u, "GET_RANDOM_ID" },
    { 0x040014u, "GET_HRID" },
    { 0x080007u, "DA_STOR_LIFE_CYCLE_CHECK" },
    { 0x040016u, "SLA_ENABLED_STATUS" },
    { 0x02000Bu, "SET_REMOTE_SEC_POLICY" },
    { 0x020003u, "SET_CHECKSUM_LEVEL" },
    { 0x020009u, "SET_REGISTER_VALUE" },
    { 0x0E0003u, "DEVICE_CTRL_READ_REGISTER" },
};
/* DaSessionLogic.BLACKLISTED_CODES — audit/uji penolakan. */
static const uint32_t BLACKLISTED_CODES[] = {
    0x010001u, 0x010003u, 0x010004u, 0x010006u, 0x010007u, 0x01000Du,
    0x01000Eu, 0x01000Fu, 0x010010u, 0x010011u, 0x0F0002u, 0x0F0004u,
    0x0F0006u
};

static int validate_command(uint32_t code) {
    size_t i;
    for (i = 0; i < sizeof(BLACKLISTED_CODES) / sizeof(BLACKLISTED_CODES[0]); i++)
        if (code == BLACKLISTED_CODES[i]) return 0;
    for (i = 0; i < CMD_COUNT; i++)
        if (code == CMDS[i].code) return 1;
    return 0;
}
static int cmd_for_code(uint32_t code) {
    int i;
    for (i = 0; i < CMD_COUNT; i++)
        if (CMDS[i].code == code) return i;
    return -1;
}
static int is_tolerated_status(int64_t status) {
    return status == 0xC0010004ll; /* UNSUPPORTED_DEVCTRL */
}
static const char *status_name(int64_t status) {
    switch (status) {
    case 0:          return "OK";
    case SYNC_SIGNAL: return "SYNC_SIGNAL";
    case 0x40040004ll: return "PROGRESS_TICK";
    case 0x40040005ll: return "PROGRESS_DONE";
    case 0xC0010001ll: return "ERROR";
    case 0xC0010002ll: return "ABORT";
    case 0xC0010003ll: return "UNSUPPORTED_COMMAND";
    case 0xC0010004ll: return "UNSUPPORTED_DEVCTRL (tolerated by mtkclient for unknown devctrl)";
    case 0xC0010005ll: return "PROTOCOL_ERROR";
    case 0xC0010006ll: return "PROTOCOL_BUFFER_OVERFLOW";
    case 0xC0010007ll: return "INSUFFICIENT_BUFFER";
    case 0xC0020004ll: return "DL_FORBIDDEN";
    case 0xC002002Dll: return "ANTI_ROLLBACK_VIOLATION";
    case 0xC0020052ll: return "INVALID_PARTITION_NAME";
    case 0xC0020053ll: return "DA_VERSION_ANTI_ROLLBACK_ERROR";
    case 0xC0030008ll: return "INVALID_GPT";
    case 0xC0030009ll: return "INVALID_PMT";
    case 0xC003000Ell: return "PARTITION_TABLE_NOT_EXIST";
    case 0xC0040006ll: return "PARTITION_NOT_FOUND";
    case 0xC0040007ll: return "READ_PARTITION_TABLE_FAILED";
    case 0xC0040009ll: return "UNKNOWN_STORAGE_TYPE";
    case 0xC004000Dll: return "REGISTER_NOT_ALLOWED (stock DA2 register whitelist)";
    case 0xC004000Bll: return "EXCEED_AVAILABLE_RANGE";
    case 0xC0040050ll: return "EMI_SETTING_VERSION_ERROR";
    case 0xC0040060ll: return "UFS_ERROR";
    case 0xC0050004ll: return "UPLOAD_EXCEPTION";
    case 0xC0050007ll: return "READ_DATA_EXCEPTION";
    case 0xC0060003ll: return "BROM_CMD_SEND_DA_FAILED";
    case 0xC0070001ll: return "DA_VERSION_MISMATCH";
    case 0xC0070004ll: return "DA_HASH_MISMATCH";
    case 0xC0070005ll: return "DA_EXCEED_MAX_NUM";
    default: return NULL;
    }
}
/* statusText sumber: "0x%08X" atas Long (-1 -> 0xFFFFFFFFFFFFFFFF). */
static void status_text(int64_t status, char *out, size_t out_len) {
    const char *name = status_name(status);
    if (status < 0)
        snprintf(out, out_len, "0xFFFFFFFFFFFFFFFF%s%s%s",
                 name ? " (" : "", name ? name : "", name ? ")" : "");
    else
        snprintf(out, out_len, "0x%08X%s%s%s", (unsigned)status,
                 name ? " (" : "", name ? name : "", name ? ")" : "");
}

/* ---------- helper byte LE ---------- */
static uint32_t u32le(const uint8_t *b, int off) {
    return (uint32_t)b[off] | ((uint32_t)b[off + 1] << 8) |
           ((uint32_t)b[off + 2] << 16) | ((uint32_t)b[off + 3] << 24);
}
static uint64_t u64le(const uint8_t *b, int off) {
    uint64_t v = 0;
    int i;
    for (i = 7; i >= 0; i--) v = (v << 8) | b[off + i];
    return v;
}
static void put_u32le(uint8_t *out, int off, uint32_t v) {
    out[off] = (uint8_t)v;
    out[off + 1] = (uint8_t)(v >> 8);
    out[off + 2] = (uint8_t)(v >> 16);
    out[off + 3] = (uint8_t)(v >> 24);
}
static void put_u64le(uint8_t *out, int off, uint64_t v) {
    int i;
    for (i = 0; i < 8; i++) out[off + i] = (uint8_t)(v >> (8 * i));
}
/* EnvParams 20 byte: da_log_level=2, log_channel=1 (UART, v1.2.5),
 * system_os=1, ufs_provision=0, reserved=0. */
static void build_env_params(uint8_t out[20]) {
    memset(out, 0, 20);
    put_u32le(out, 0, 2);
    put_u32le(out, 4, 1);
    put_u32le(out, 8, 1);
}
/* FlashOpParams 56 byte untuk READ_DATA. */
static void build_flash_op_params(uint8_t out[56], uint32_t storage_type,
                                  uint32_t partition_type, uint64_t addr,
                                  uint64_t size) {
    memset(out, 0, 56);
    put_u32le(out, 0, storage_type);
    put_u32le(out, 4, partition_type);
    put_u64le(out, 8, addr);
    put_u64le(out, 16, size);
}

/* ---------- state sesi (instans DaSessionClient + state UI) ---------- */
int da_session_synced = 0;
int da_session_attached = 0;
static int sync_byte_preconsumed = 0;
static int da2_stage = 0;
static int boot_to_rejected = 0;
static int64_t last_send_status = -1;
static int write_pkt_len = 0x8000;
static int read_pkt_len = 0x8000;
static char *connection_agent = NULL;
/* Anggaran stall kumulatif (pengganti jam dinding, lihat kepala). */
static long v_elapsed_ms = 0;
/* Gerbang tangga yang relevan di modul ini (LinecodeLogic):
 * t3a_passed = storage terbaca; t3b_passed = PGPT terbaca dari DA2. */
static int t3a_passed = 0;
static int t3b_passed = 0;

typedef struct {
    int valid;
    char kind_label[8];       /* EMMC / SDMMC / UFS */
    uint32_t kind_code;
    uint32_t block_size;
    int section_count;
    const char *section_labels[8];
    uint64_t section_sizes[8];
    char cid_hex[41];
    char fwver_hex[17];
    uint64_t total_size;
    uint32_t storage_type_code;
    uint32_t user_section_code;
} StorageInfo;
static StorageInfo storage_info;

typedef struct {
    char name[37 * 3];
    uint64_t address;
    uint64_t size;
} GptPartition;
static GptPartition pgpt_entries[128];
static int pgpt_count = 0;
static int pgpt_cata_valid = 0;
static uint32_t pgpt_cata = 0;
static char active_slot[3] = "";
static int active_slot_valid = 0;

static void reset_session_state(void) {
    da_session_synced = 0;
    sync_byte_preconsumed = 0;
    da2_stage = 0;
    boot_to_rejected = 0;
    last_send_status = -1;
    write_pkt_len = 0x8000;
    read_pkt_len = 0x8000;
    free(connection_agent);
    connection_agent = NULL;
    memset(&storage_info, 0, sizeof(storage_info));
    pgpt_count = 0;
    pgpt_cata_valid = 0;
    active_slot[0] = '\0';
    active_slot_valid = 0;
    t3a_passed = 0;
    t3b_passed = 0;
}

int da_attach(int sync_byte_preconsumed_arg) {
    /* attach(): menempel ke koneksi BROM yang sama; nol transfer
     * kontrol antara byte 0xC0 dan SYNC_SIGNAL (v1.3.5). Sisa FIFO
     * BROM di .exe dilayani buffer transport main.c, bukan di sini. */
    reset_session_state();
    da_session_attached = 1;
    sync_byte_preconsumed = sync_byte_preconsumed_arg ? 1 : 0;
    log_line("DA Session: attaching to the same BROM connection (transport handoff)%s.",
             sync_byte_preconsumed
                 ? "; sync byte 0xC0 already read on this connection" : "");
    return 1;
}

void da_detach(void) {
    /* close() mode attach + disconnectDaSession(): koneksi milik
     * transport BROM tidak ditutup di sini; semua gerbang sesi gugur. */
    reset_session_state();
    da_session_attached = 0;
}

/* ---------- lapisan byte ---------- */

/* writeRaw: satu retry polos atas potongan yang sama, tanpa
 * transfer kontrol apa pun (v1.3.5). io_write menulis semua/gagal. */
static int write_raw(const uint8_t *bytes, int len, const char *label,
                     int timeout_ms) {
    if (io_write(bytes, len, timeout_ms)) return 1;
    v_elapsed_ms += timeout_ms;
    log_line("DA Session: USB write '%s' failed at byte 0/%d — one plain retry (no control transfers).",
             label, len);
    if (io_write(bytes, len, timeout_ms)) return 1;
    v_elapsed_ms += timeout_ms;
    log_line("DA Session: USB write '%s' failed again at byte 0/%d — session stops here.",
             label, len);
    return 0;
}

/* readExact dengan anggaran stall: potongan bacaan 1000 ms seperti
 * bulkTransfer sumber; anggaran berkurang saat potongan habis
 * tanpa byte. 1 = tepat count byte terbaca. */
static int read_exact_budget(uint8_t *buf, int count, int *budget_ms) {
    int got = 0;
    while (got < count) {
        int slice, n;
        if (*budget_ms <= 0) return 0;
        slice = *budget_ms < 1000 ? *budget_ms : 1000;
        n = io_read_some(buf + got, count - got, slice);
        if (n > 0) {
            if (n > count - got) n = count - got;
            got += n;
        } else {
            *budget_ms -= slice;
            v_elapsed_ms += slice;
        }
    }
    return 1;
}
static int read_exact(uint8_t *buf, int count, int timeout_ms) {
    int budget = timeout_ms;
    return read_exact_budget(buf, count, &budget);
}

/* Baca satu paket Flow; paket Message (log DA) dilewati & dicatat.
 * Hasil malloc di *out (pemanggil free). 1 = sukses. */
static int read_packet(int timeout_ms, uint8_t **out, int *out_len) {
    int budget = timeout_ms;
    *out = NULL;
    *out_len = 0;
    while (budget > 0) {
        uint8_t header[12];
        uint32_t type, length_u;
        int length;
        uint8_t *payload;
        budget--; /* anggaran virtual per paket: banjir Message berhenti */
        if (!read_exact_budget(header, 12, &budget)) return 0;
        if (u32le(header, 0) != PACKET_MAGIC) {
            log_line("DA Session: invalid packet header (wrong magic) — session considered corrupt.");
            return 0;
        }
        type = u32le(header, 4);
        length_u = u32le(header, 8);
        /* Batas kewarasan sumber: 4 MiB (audit H-6). Panjang yang
         * sebagai Int Kotlin negatif juga tertolak di sini. */
        if (length_u > 4u * 1024u * 1024u) {
            log_line("DA Session: implausible packet length (%d).",
                     (int)length_u);
            return 0;
        }
        length = (int)length_u;
        payload = (uint8_t *)malloc(length > 0 ? (size_t)length : 1);
        if (!payload) return 0;
        if (length > 0 && !read_exact_budget(payload, length, &budget)) {
            free(payload);
            return 0;
        }
        if (!da_session_synced) {
            if (length >= 4)
                log_line("DA Session: RX packet type=%d length=%d prefix=0x%08X.",
                         (int)type, length, u32le(payload, 0));
            else
                log_line("DA Session: RX packet type=%d length=%d.",
                         (int)type, length);
        }
        if (type == DATA_TYPE_MESSAGE) {
            if (length > 4) {
                /* String(payload, 4, size-4, UTF_8).trim() */
                int start = 4, end = length;
                char *text;
                while (start < end && (payload[start] == ' ' ||
                       payload[start] == '\t' || payload[start] == '\r' ||
                       payload[start] == '\n'))
                    start++;
                while (end > start && (payload[end - 1] == ' ' ||
                       payload[end - 1] == '\t' || payload[end - 1] == '\r' ||
                       payload[end - 1] == '\n'))
                    end--;
                if (end > start) {
                    int i;
                    text = (char *)malloc((size_t)(end - start) + 1);
                    if (text) {
                        memcpy(text, payload + start, (size_t)(end - start));
                        text[end - start] = '\0';
                        for (i = 0; text[i]; i++)
                            if ((uint8_t)text[i] < 0x20 && text[i] != '\t')
                                text[i] = '?';
                        log_line("DA Log: %s", text);
                        free(text);
                    }
                }
            }
            free(payload);
            continue;
        }
        *out = payload;
        *out_len = length;
        return 1;
    }
    return 0;
}

/* Paket status: payload >= 4 byte, u32 LE pertama. -1 bila gagal. */
static int64_t read_status_packet(int timeout_ms) {
    uint8_t *payload = NULL;
    int len = 0;
    int64_t status;
    if (!read_packet(timeout_ms, &payload, &len)) return -1;
    if (len < 4) {
        free(payload);
        return -1;
    }
    status = (int64_t)u32le(payload, 0);
    free(payload);
    return status;
}

/* Tulis satu paket Flow: header lalu payload per potong
 * write_pkt_len, transfer terpisah persis acuan. */
static int write_packet(const uint8_t *payload, int len, int timeout_ms) {
    uint8_t header[12];
    int pos = 0;
    put_u32le(header, 0, PACKET_MAGIC);
    put_u32le(header, 4, DATA_TYPE_FLOW);
    put_u32le(header, 8, (uint32_t)len);
    if (!da_session_synced) {
        if (len >= 4)
            log_line("DA Session: TX packet length=%d prefix=0x%08X.",
                     len, u32le(payload, 0));
        else
            log_line("DA Session: TX packet length=%d.", len);
    }
    if (!write_raw(header, 12, "header", timeout_ms)) return 0;
    while (pos < len) {
        int chunk = len - pos;
        if (chunk > write_pkt_len) chunk = write_pkt_len;
        if (!write_raw(payload + pos, chunk, "payload", timeout_ms))
            return 0;
        pos += chunk;
    }
    if (!da_session_synced)
        log_line("DA Session: TX packet finished.");
    return 1;
}

typedef struct { const uint8_t *data; int len; } Part;

/* send_data: semua bagian sebagai paket terpisah, lalu SATU paket
 * status; sukses = 0 atau SYNC_SIGNAL. */
static int send_data(const Part *parts, int part_count, int timeout_ms,
                     int write_timeout_ms) {
    int i;
    int64_t status;
    char st[160];
    for (i = 0; i < part_count; i++) {
        if (!write_packet(parts[i].data, parts[i].len, write_timeout_ms)) {
            log_line("DA Session: failed to write packet.");
            return 0;
        }
    }
    status = read_status_packet(timeout_ms);
    last_send_status = status;
    if (status != 0 && status != (int64_t)SYNC_SIGNAL) {
        status_text(status, st, sizeof(st));
        if (is_tolerated_status(status))
            log_line("DA Session: status %s — tolerated, session continues.", st);
        else
            log_line("DA Session: status %s.", st);
        return 0;
    }
    return 1;
}
static int send_data1(const uint8_t *data, int len) {
    Part p;
    p.data = data; p.len = len;
    return send_data(&p, 1, 10000, 5000);
}

/* Perintah DA tervalidasi allowlist. */
static int send_cmd_timeout(int cmd, int timeout_ms) {
    uint8_t code[4];
    Part p;
    if (!validate_command(CMDS[cmd].code)) {
        log_line("DA Session: command 0x%06X REJECTED by allowlist — not sent.",
                 CMDS[cmd].code);
        return 0;
    }
    put_u32le(code, 0, CMDS[cmd].code);
    p.data = code; p.len = 4;
    return send_data(&p, 1, timeout_ms, 5000);
}
static int send_cmd(int cmd) { return send_cmd_timeout(cmd, 10000); }

/* devctrl tanpa param: DEVICE_CTRL + sub, paket data, status.
 * Status akhir TIDAK memperbarui last_send_status (sumber). */
static int devctrl_get(int sub, uint8_t **out, int *out_len) {
    int64_t status;
    char st[160];
    *out = NULL; *out_len = 0;
    if (!send_cmd(CMD_DEVICE_CTRL)) return 0;
    if (!send_cmd(sub)) return 0;
    if (!read_packet(10000, out, out_len)) {
        log_line("DA Session: data %s could not be read.", CMDS[sub].name);
        return 0;
    }
    status = read_status_packet(10000);
    if (status != 0) {
        status_text(status, st, sizeof(st));
        log_line("DA Session: %s status %s.", CMDS[sub].name, st);
        free(*out);
        *out = NULL; *out_len = 0;
        return 0;
    }
    return 1;
}
/* devctrl dengan param: DEVICE_CTRL + sub + send_data(param). */
static int devctrl_set(int sub, const uint8_t *param, int param_len) {
    if (!send_cmd(CMD_DEVICE_CTRL)) return 0;
    if (!send_cmd(sub)) return 0;
    return send_data1(param, param_len);
}

static int clamp_pkt_len(uint32_t v) {
    int32_t s = (int32_t)v; /* u32le(...).toInt().coerceIn(0x400, 0x100000) */
    if (s < 0x400) return 0x400;
    if (s > 0x100000) return 0x100000;
    return s;
}
static void apply_packet_length(const uint8_t *pkt_len, int len, int log_it) {
    if (pkt_len && len >= 8) {
        write_pkt_len = clamp_pkt_len(u32le(pkt_len, 0));
        read_pkt_len = clamp_pkt_len(u32le(pkt_len, 4));
        if (log_it)
            log_line("DA Session: packet length write=%d read=%d.",
                     write_pkt_len, read_pkt_len);
    }
}

/* String UTF-8 ter-trim dari byte mentah (malloc; NUL interior
 * diganti '?' supaya perbandingan C tidak tertipu). */
static char *trimmed_string(const uint8_t *data, int len) {
    int start = 0, end = len, i;
    char *s;
    while (start < end && (data[start] == ' ' || data[start] == '\t' ||
           data[start] == '\r' || data[start] == '\n'))
        start++;
    while (end > start && (data[end - 1] == ' ' || data[end - 1] == '\t' ||
           data[end - 1] == '\r' || data[end - 1] == '\n'))
        end--;
    s = (char *)malloc((size_t)(end - start) + 1);
    if (!s) return NULL;
    memcpy(s, data + start, (size_t)(end - start));
    s[end - start] = '\0';
    for (i = 0; s[i]; i++)
        if ((uint8_t)s[i] < 0x20) s[i] = '?';
    return s;
}

/* ---------- urutan sesi (syncSession) ---------- */
static int sync_session(void) {
    long sync_started_at;
    uint8_t code[4], env[20], zeros[4];
    Part parts[2];
    int64_t sync_status;
    uint8_t *agent_bytes = NULL, *pkt_len = NULL;
    int agent_len = 0, pkt_len_len = 0;
    char st[160];

    if (sync_byte_preconsumed) {
        log_line("DA Session: sync byte 0xC0 already read on the BROM connection (attach) — continuing to SYNC_SIGNAL.");
    } else {
        uint8_t sync_byte = 0;
        int sync_read = read_exact(&sync_byte, 1, 8000);
        if (!sync_read || sync_byte != SYNC_BYTE) {
            if (sync_read)
                log_line("DA Session: sync byte is not 0xC0 (0x%02X) — this is not a live XFlash DA1, or the session is past the sync point.",
                         sync_byte);
            else
                log_line("DA Session: sync byte is not 0xC0 (could not be read) — this is not a live XFlash DA1, or the session is past the sync point.");
            return 0;
        }
    }
    sync_started_at = v_elapsed_ms;
#define SYNC_DEADLINE_HIT(step)                                     \
    (v_elapsed_ms - sync_started_at > SYNC_CONVERSATION_DEADLINE_MS \
        ? (log_line("DA Session: sync conversation deadline of %d ms exceeded before %s — stopping honestly (DA only lives ±20 seconds after the jump).", \
                    SYNC_CONVERSATION_DEADLINE_MS, step), 1)        \
        : 0)

    put_u32le(code, 0, SYNC_SIGNAL);
    if (!write_packet(code, 4, SYNC_WRITE_TIMEOUT_MS)) {
        log_line("DA Session: failed to send SYNC_SIGNAL.");
        return 0;
    }
    if (!validate_command(CMDS[CMD_SETUP_ENVIRONMENT].code) ||
        !validate_command(CMDS[CMD_SETUP_HW_INIT_PARAMS].code)) {
        log_line("DA Session: setup opcode REJECTED by allowlist — synchronization cancelled.");
        return 0;
    }
    if (SYNC_DEADLINE_HIT("SETUP_ENVIRONMENT")) return 0;
    put_u32le(code, 0, CMDS[CMD_SETUP_ENVIRONMENT].code);
    build_env_params(env);
    parts[0].data = code; parts[0].len = 4;
    parts[1].data = env;  parts[1].len = 20;
    if (!send_data(parts, 2, SYNC_READ_TIMEOUT_MS, SYNC_WRITE_TIMEOUT_MS)) {
        log_line("DA Session: SETUP_ENVIRONMENT failed.");
        return 0;
    }
    if (SYNC_DEADLINE_HIT("SETUP_HW_INIT_PARAMS")) return 0;
    put_u32le(code, 0, CMDS[CMD_SETUP_HW_INIT_PARAMS].code);
    memset(zeros, 0, sizeof(zeros));
    parts[0].data = code;  parts[0].len = 4;
    parts[1].data = zeros; parts[1].len = 4;
    if (!send_data(parts, 2, SYNC_READ_TIMEOUT_MS, SYNC_WRITE_TIMEOUT_MS)) {
        log_line("DA Session: SETUP_HW_INIT_PARAMS failed.");
        return 0;
    }
    if (SYNC_DEADLINE_HIT("final setup status read")) return 0;
    sync_status = read_status_packet(SYNC_READ_TIMEOUT_MS);
    if (sync_status != (int64_t)SYNC_SIGNAL) {
        status_text(sync_status, st, sizeof(st));
        log_line("DA Session: status after setup is not SYNC_SIGNAL (%s).", st);
        return 0;
    }
    if (SYNC_DEADLINE_HIT("GET_CONNECTION_AGENT")) return 0;
#undef SYNC_DEADLINE_HIT
    free(connection_agent);
    connection_agent = NULL;
    if (devctrl_get(CMD_GET_CONNECTION_AGENT, &agent_bytes, &agent_len)) {
        connection_agent = trimmed_string(agent_bytes, agent_len);
        free(agent_bytes);
    }
    log_line("DA Session: connection agent = %s.",
             connection_agent ? connection_agent : "could not be read");
    if (connection_agent && strcmp(connection_agent, "brom") == 0) {
        log_line("DA Session: agent=brom — DRAM may not be initialized (EMI from the preloader is not available in the app; the INIT_EXT_RAM step is skipped deliberately). Storage info is still attempted; the DA's answer decides.");
    }
    put_u32le(code, 0, 0);
    if (!devctrl_set(CMD_SET_CHECKSUM_LEVEL, code, 4)) {
        log_line("DA Session: SET_CHECKSUM_LEVEL=0 failed.");
        return 0;
    }
    if (devctrl_get(CMD_GET_PACKET_LENGTH, &pkt_len, &pkt_len_len)) {
        apply_packet_length(pkt_len, pkt_len_len, 1);
        free(pkt_len);
    }
    da_session_synced = 1;
    log_line("DA Session: DA1 synchronization complete.");
    return 1;
}

/* ---------- storage info ---------- */
static void hex_into(char *out, size_t out_len, const uint8_t *data,
                     int off, int len, int data_len) {
    int i;
    if (off < 0 || off + len > data_len || (size_t)(len * 2 + 1) > out_len) {
        if (out_len) out[0] = '\0';
        return;
    }
    for (i = 0; i < len; i++)
        snprintf(out + i * 2, out_len - (size_t)i * 2, "%02X", data[off + i]);
    out[len * 2] = '\0';
}
static int parse_emmc_info(const uint8_t *data, int len, StorageInfo *info) {
    static const char *labels[8] = {
        "boot1", "boot2", "rpmb", "gp1", "gp2", "gp3", "gp4", "user"
    };
    uint32_t kind;
    int i;
    if (len < 96) return 0;
    kind = u32le(data, 0);
    if (kind != 1 && kind != 2) return 0;
    memset(info, 0, sizeof(*info));
    strcpy(info->kind_label, kind == 1 ? "EMMC" : "SDMMC");
    info->kind_code = kind;
    info->block_size = u32le(data, 4);
    info->section_count = 8;
    info->total_size = 0;
    for (i = 0; i < 8; i++) {
        info->section_labels[i] = labels[i];
        info->section_sizes[i] = u64le(data, 0x08 + i * 8);
        info->total_size += info->section_sizes[i];
    }
    hex_into(info->cid_hex, sizeof(info->cid_hex), data, 0x48, 16, len);
    hex_into(info->fwver_hex, sizeof(info->fwver_hex), data, 0x58, 8, len);
    info->storage_type_code = 1; /* dinormalkan kedua acuan */
    info->user_section_code = 8;
    info->valid = 1;
    return 1;
}
static int parse_ufs_info(const uint8_t *data, int len, StorageInfo *info) {
    static const char *labels[3] = { "LU0", "LU1", "LU2" };
    uint32_t kind;
    int i, v2;
    if (len < 56) return 0;
    kind = u32le(data, 0);
    if (kind != 0x30u) return 0;
    memset(info, 0, sizeof(*info));
    strcpy(info->kind_label, "UFS");
    info->kind_code = kind;
    info->block_size = u32le(data, 4);
    info->section_count = 3;
    info->total_size = 0;
    for (i = 0; i < 3; i++) {
        info->section_labels[i] = labels[i];
        info->section_sizes[i] = u64le(data, 8 + i * 8);
        info->total_size += info->section_sizes[i];
    }
    v2 = len > 56;
    if (v2) {
        hex_into(info->cid_hex, sizeof(info->cid_hex), data, 34, 20, len);
        hex_into(info->fwver_hex, sizeof(info->fwver_hex), data, 54, 8, len);
    } else {
        hex_into(info->cid_hex, sizeof(info->cid_hex), data, 32, 16, len);
        hex_into(info->fwver_hex, sizeof(info->fwver_hex), data, 48, 4, len);
    }
    info->storage_type_code = 0x30;
    info->user_section_code = 3;
    info->valid = 1;
    return 1;
}
static void log_storage(const StorageInfo *info) {
    int i;
    log_line("Storage: %s, block %u bytes, total %llu bytes.",
             info->kind_label, info->block_size,
             (unsigned long long)info->total_size);
    for (i = 0; i < info->section_count; i++)
        log_line("  %s = %llu bytes", info->section_labels[i],
                 (unsigned long long)info->section_sizes[i]);
    log_line("  CID = %s, fwver = %s", info->cid_hex, info->fwver_hex);
    if (strcmp(info->kind_label, "UFS") == 0)
        log_line("  Note: LU order follows Penumbra; mtkclient reads it reversed (HOLE-4 of the session spec) — not yet verified on the P661N.");
}
static int read_storage_info(void) {
    uint8_t *data = NULL;
    int len = 0;
    StorageInfo info;
    if (devctrl_get(CMD_GET_EMMC_INFO, &data, &len)) {
        if (parse_emmc_info(data, len, &info)) {
            free(data);
            storage_info = info;
            log_storage(&storage_info);
            return 1;
        }
        free(data);
        data = NULL;
    }
    if (devctrl_get(CMD_GET_UFS_INFO, &data, &len)) {
        if (parse_ufs_info(data, len, &info)) {
            free(data);
            storage_info = info;
            log_storage(&storage_info);
            return 1;
        }
        free(data);
    }
    log_line("DA Session: storage info could not be read (eMMC & UFS failed to parse / rejected by DA).");
    return 0;
}
static int read_expire_date(void) {
    uint8_t *data = NULL;
    int len = 0, i;
    char *hex;
    if (!devctrl_get(CMD_GET_EXPIRE_DATE, &data, &len)) return 0;
    hex = (char *)malloc((size_t)len * 2 + 1);
    if (!hex) { free(data); return 0; }
    for (i = 0; i < len; i++)
        snprintf(hex + i * 2, 3, "%02X", data[i]);
    hex[len * 2] = '\0';
    log_line("DA Session: expire date (raw) = %s", hex);
    free(hex);
    free(data);
    return 1;
}
/* readDaVersion sumber (tidak disambungkan tombol UI; diekspos
 * dengan nama sendiri supaya protokol bacanya utuh). */
int da_read_da_version(void) {
    uint8_t *data = NULL;
    int len = 0;
    char *text;
    if (!devctrl_get(CMD_GET_DA_VERSION, &data, &len)) return 0;
    text = trimmed_string(data, len);
    free(data);
    log_line("DA Session: DA version = %s", text ? text : "");
    free(text);
    return 1;
}

/* ---------- Tahap 3b: BOOT_TO DA2 ---------- */
static int boot_to_da2(uint64_t addr, const uint8_t *data, int len) {
    uint8_t param[16];
    Part parts[2];
    int64_t tail_status;
    uint8_t *pkt_len = NULL;
    int pkt_len_len = 0;
    char st[160];
    if (!send_cmd_timeout(CMD_BOOT_TO, 30000)) {
        boot_to_rejected = 1;
        return 0;
    }
    put_u64le(param, 0, addr);
    put_u64le(param, 8, (uint64_t)len);
    parts[0].data = param; parts[0].len = 16;
    parts[1].data = data;  parts[1].len = len;
    if (!send_data(parts, 2, 60000, 5000)) {
        if (last_send_status == 0xC0070004ll)
            log_line("DA Session: BOOT_TO rejected with DA_HASH_MISMATCH — the uploaded DA2 does not match the DA2 hash stored by the running DA1.");
        log_line("DA Session: BOOT_TO DA2 failed in transfer/status.");
        boot_to_rejected = 1;
        return 0;
    }
    /* Bacaan status KEDUA kedua acuan (v1.3.0). */
    tail_status = read_status_packet(60000);
    if (tail_status != 0 && tail_status != (int64_t)SYNC_SIGNAL) {
        if (tail_status == 0xC0070004ll)
            log_line("DA Session: BOOT_TO rejected with DA_HASH_MISMATCH — the uploaded DA2 does not match the DA2 hash stored by the running DA1.");
        status_text(tail_status, st, sizeof(st));
        log_line("DA Session: BOOT_TO DA2 tail status %s — DA2 considered not booted.", st);
        boot_to_rejected = 1;
        return 0;
    }
    status_text(tail_status, st, sizeof(st));
    log_line("DA Session: BOOT_TO tail status = %s.", st);
    da2_stage = 1;
    log_line("DA Session: DA2 uploaded (%d bytes @0x%08llX) and booted.",
             len, (unsigned long long)addr);
    if (devctrl_get(CMD_GET_PACKET_LENGTH, &pkt_len, &pkt_len_len)) {
        apply_packet_length(pkt_len, pkt_len_len, 0);
        free(pkt_len);
    }
    return 1;
}

/* ---------- probe v1.4.2 ---------- */
typedef struct { const char *label; uint32_t code; } DevinfoStep;
static const DevinfoStep DA1_DEVINFO_STEPS[] = {
    { "GET_RAM_INFO", 0x04000Cu },
    { "GET_USB_SPEED", 0x04000Bu },
    { "GET_CHIP_ID", 0x04000Du },
    { "GET_RANDOM_ID", 0x040008u },
    { "GET_HRID", 0x040014u },
    { "DA_STOR_LIFE_CYCLE_CHECK", 0x080007u },
};
static const DevinfoStep DA2_REINIT_STEPS[] = {
    { "GET_RAM_INFO", 0x04000Cu },
    { "GET_EMMC_INFO", 0x040001u },
    { "GET_UFS_INFO", 0x040004u },
    { "GET_CHIP_ID", 0x04000Du },
    { "GET_DA_VERSION", 0x040005u },
    { "GET_RANDOM_ID", 0x040008u },
    { "GET_USB_SPEED", 0x04000Bu },
    { "GET_CONNECTION_AGENT", 0x04000Au },
};
static void preview_hex(const uint8_t *data, int len, char *out,
                        size_t out_len) {
    int i, n = len < 32 ? len : 32;
    size_t pos = 0;
    if (out_len) out[0] = '\0';
    for (i = 0; i < n; i++) {
        int w = snprintf(out + pos, out_len - pos, "%s%02X",
                         i ? " " : "", data[i]);
        if (w < 0 || (size_t)w >= out_len - pos) break;
        pos += (size_t)w;
    }
}
/* runDa1DevinfoProbe: toleran per item, tanpa perintah SET. */
static int run_da1_devinfo_probe(void) {
    int i, ok = 0;
    int total = (int)(sizeof(DA1_DEVINFO_STEPS) / sizeof(DA1_DEVINFO_STEPS[0]));
    int results[8];
    char summary[512];
    size_t pos = 0;
    char st[160], preview[128];
    for (i = 0; i < total; i++) {
        int cmd = cmd_for_code(DA1_DEVINFO_STEPS[i].code);
        uint8_t *data = NULL;
        int len = 0;
        if (cmd < 0) {
            log_line("DA1 devinfo probe: %s is not in the allowlist — skipped.",
                     DA1_DEVINFO_STEPS[i].label);
            results[i] = 0;
            continue;
        }
        if (!devctrl_get(cmd, &data, &len)) {
            status_text(last_send_status, st, sizeof(st));
            log_line("DA1 devinfo probe: %s failed/rejected (last status %s) — continuing to the next item.",
                     DA1_DEVINFO_STEPS[i].label, st);
            results[i] = 0;
        } else {
            preview_hex(data, len, preview, sizeof(preview));
            log_line("DA1 devinfo probe: %s read %d bytes: %s",
                     DA1_DEVINFO_STEPS[i].label, len, preview);
            free(data);
            results[i] = 1;
            ok++;
        }
    }
    pos += (size_t)snprintf(summary + pos, sizeof(summary) - pos,
                            "DA1 devinfo probe: %d/%d items read (", ok, total);
    for (i = 0; i < total; i++)
        pos += (size_t)snprintf(summary + pos, sizeof(summary) - pos,
                                "%s%s=%s", i ? ", " : "",
                                DA1_DEVINFO_STEPS[i].label,
                                results[i] ? "OK" : "failed");
    snprintf(summary + pos, sizeof(summary) - pos, ").");
    log_line("DA Session: %s", summary);
    return ok;
}
/* runDa2ReinitReads: set baca reinit mtkclient, toleran per item. */
static void run_da2_reinit_reads(void) {
    int i, ok = 0;
    int total = (int)(sizeof(DA2_REINIT_STEPS) / sizeof(DA2_REINIT_STEPS[0]));
    char st[160], preview[128];
    for (i = 0; i < total; i++) {
        int cmd = cmd_for_code(DA2_REINIT_STEPS[i].code);
        uint8_t *data = NULL;
        int len = 0;
        if (cmd < 0) continue;
        if (!devctrl_get(cmd, &data, &len)) {
            status_text(last_send_status, st, sizeof(st));
            log_line("DA2 reinit: %s failed/rejected (last status %s) — tolerated, continuing.",
                     DA2_REINIT_STEPS[i].label, st);
        } else {
            preview_hex(data, len, preview, sizeof(preview));
            log_line("DA2 reinit: %s read %d bytes: %s",
                     DA2_REINIT_STEPS[i].label, len, preview);
            free(data);
            ok++;
        }
    }
    log_line("DA Session (DA2): reinit read set complete — %d/%d items read.",
             ok, total);
}

/* Kategori tabel partisi via devctrl: 0x64 = GPT, 0x65 = PMT. */
static int read_partition_tbl_cata(uint32_t *value) {
    uint8_t *data = NULL;
    int len = 0;
    if (!devctrl_get(CMD_GET_PARTITION_TBL_CATA, &data, &len)) return 0;
    if (len < 4) { free(data); return 0; }
    *value = u32le(data, 0);
    free(data);
    return 1;
}
/* CATA sebagai perintah MAYOR 0x00040009 + selektor 0 (v1.4.2);
 * dikirim send_data langsung seperti sumber, bukan send_cmd. */
static int read_partition_tbl_cata_major(uint32_t *value) {
    uint8_t code[4];
    uint8_t *data = NULL;
    int len = 0;
    int64_t status;
    char st[160];
    put_u32le(code, 0, CATA_MAJOR_CODE);
    if (!send_data1(code, 4)) {
        status_text(last_send_status, st, sizeof(st));
        log_line("DA Session: major CATA 0x00040009 answered with status %s.", st);
        return 0;
    }
    put_u32le(code, 0, CATA_SELECTOR_DEFAULT);
    if (!send_data1(code, 4)) {
        status_text(last_send_status, st, sizeof(st));
        log_line("DA Session: major CATA — selector answered with status %s.", st);
        return 0;
    }
    if (!read_packet(10000, &data, &len)) {
        log_line("DA Session: major CATA — category data could not be read.");
        return 0;
    }
    status = read_status_packet(10000);
    last_send_status = status;
    if (status != 0) {
        status_text(status, st, sizeof(st));
        log_line("DA Session: major CATA final status %s.", st);
        free(data);
        return 0;
    }
    if (len < 4) { free(data); return 0; }
    *value = u32le(data, 0);
    free(data);
    log_line("DA Session: major CATA (full command 0x00040009) = 0x%02X.",
             *value);
    return 1;
}

/* ---------- upload / read data ---------- */
/* upload_data Penumbra: paket data sampai size byte, ack u32 0
 * per paket. Hasil malloc; boleh melebihi size sebesar paket
 * terakhir, persis ByteArrayOutputStream sumber. */
static int upload_data(uint64_t size, uint8_t **out, int *out_len) {
    uint64_t read_total = 0;
    long started_at = v_elapsed_ms;
    int budget = 120000;
    uint8_t *sink = NULL;
    size_t sink_len = 0, sink_cap = 0;
    uint8_t zero[4] = { 0, 0, 0, 0 };
    *out = NULL; *out_len = 0;
    while (read_total < size && budget > 0) {
        uint8_t *chunk = NULL;
        int chunk_len = 0;
        budget = 120000 - (int)(v_elapsed_ms - started_at);
        if (budget <= 0) break;
        if (!read_packet(budget, &chunk, &chunk_len)) {
            free(sink);
            *out_len = (int)sink_len; /* untuk log cut-off pemanggil */
            return 0;
        }
        if (chunk_len == 0) {
            free(chunk);
            break;
        }
        if (sink_len + (size_t)chunk_len > sink_cap) {
            size_t new_cap = sink_cap ? sink_cap : 65536;
            uint8_t *grown;
            while (new_cap < sink_len + (size_t)chunk_len) new_cap *= 2;
            grown = (uint8_t *)realloc(sink, new_cap);
            if (!grown) {
                free(chunk);
                free(sink);
                *out_len = (int)sink_len;
                return 0;
            }
            sink = grown;
            sink_cap = new_cap;
        }
        memcpy(sink + sink_len, chunk, (size_t)chunk_len);
        sink_len += (size_t)chunk_len;
        free(chunk);
        read_total += (uint64_t)chunk_len;
        if (!send_data1(zero, 4)) {
            log_line("DA Session: upload ack failed at byte %llu.",
                     (unsigned long long)read_total);
            free(sink);
            *out_len = (int)sink_len;
            return 0;
        }
    }
    if (read_total < size) {
        free(sink);
        *out_len = (int)sink_len;
        return 0;
    }
    if (!sink) sink = (uint8_t *)malloc(1);
    if (!sink) return 0;
    *out = sink;
    *out_len = (int)sink_len;
    return 1;
}

/* UPLOAD: baca partisi per nama. Pemanggil membatasi partisi kecil
 * (PGPT, misc, nvram, nvdata); batas sumber 512 MiB ditegakkan. */
static int upload_partition(const char *name, uint8_t **out, int *out_len) {
    uint8_t *size_data = NULL;
    int size_len = 0, got_len = 0;
    int64_t status;
    uint64_t size;
    char st[160];
    *out = NULL; *out_len = 0;
    if (!send_cmd(CMD_UPLOAD)) return 0;
    if (!send_data1((const uint8_t *)name, (int)strlen(name))) return 0;
    if (!read_packet(10000, &size_data, &size_len)) {
        log_line("DA Session: partition size of '%s' could not be read.", name);
        return 0;
    }
    status = read_status_packet(10000);
    if (status != 0) {
        status_text(status, st, sizeof(st));
        log_line("DA Session: UPLOAD '%s' status %s.", name, st);
        free(size_data);
        return 0;
    }
    if (size_len < 8) {
        log_line("DA Session: size answer for '%s' too short.", name);
        free(size_data);
        return 0;
    }
    size = u64le(size_data, 0);
    free(size_data);
    if (size > 512ull * 1024ull * 1024ull) {
        log_line("DA Session: size of '%s' implausible (%llu) — cancelled.",
                 name, (unsigned long long)size);
        return 0;
    }
    log_line("DA Session: reading '%s' (%llu bytes)...", name,
             (unsigned long long)size);
    if (!upload_data(size, out, &got_len)) {
        log_line("DA Session: read of '%s' cut off at %d/%llu bytes.",
                 name, got_len, (unsigned long long)size);
        return 0;
    }
    *out_len = got_len;
    log_line("DA Session: '%s' fully read (%d bytes).", name, got_len);
    return 1;
}

/* READ_DATA: baca flash per alamat di section user. */
static int read_data(uint64_t addr, uint64_t size, uint8_t **out,
                     int *out_len) {
    uint8_t params[56];
    int64_t status;
    char st[160];
    *out = NULL; *out_len = 0;
    if (!storage_info.valid) {
        log_line("DA Session: READ_DATA needs storage info first (storage type unknown yet).");
        return 0;
    }
    if (!send_cmd(CMD_READ_DATA)) return 0;
    build_flash_op_params(params, storage_info.storage_type_code,
                          storage_info.user_section_code, addr, size);
    if (!send_data1(params, 56)) return 0;
    status = read_status_packet(10000);
    if (status != 0) {
        status_text(status, st, sizeof(st));
        log_line("DA Session: READ_DATA status %s.", st);
        return 0;
    }
    return upload_data(size, out, out_len);
}

/* ---------- percakapan DA2 sesudah BOOT_TO (v1.3.9) ---------- */
static int read_sla_enabled_status(uint32_t *value) {
    uint8_t *data = NULL;
    int len = 0;
    if (!devctrl_get(CMD_SLA_ENABLED_STATUS, &data, &len)) {
        log_line("DA Session (DA2): SLA status could not be read (devctrl failed/rejected) — continuing without an SLA verdict.");
        return 0;
    }
    if (len < 4) {
        log_line("DA Session (DA2): SLA status answer too short (%d bytes) — continuing without an SLA verdict.", len);
        free(data);
        return 0;
    }
    *value = u32le(data, 0);
    free(data);
    log_line("DA Session (DA2): SLA_ENABLED_STATUS = %u (0 = SLA inactive in DA2).",
             *value);
    return 1;
}
static void attempt_da2_sla_dummy_auth(void) {
    uint8_t dummy[SLA_DUMMY_SIGNATURE_SIZE];
    int ok;
    char st[160];
    memset(dummy, 0, sizeof(dummy));
    log_line("DA Session (DA2): sending the reference dummy SLA authentication — SET_REMOTE_SEC_POLICY with a 256-byte zero signature (there is no SLA key for this DA in the public references).");
    ok = devctrl_set(CMD_SET_REMOTE_SEC_POLICY, dummy, sizeof(dummy));
    status_text(last_send_status, st, sizeof(st));
    if (ok)
        log_line("DA Session (DA2): dummy authentication PASSED — the device accepted SET_REMOTE_SEC_POLICY, status %s.", st);
    else if (last_send_status == -1)
        log_line("DA Session (DA2): dummy authentication status could not be read (transport) — continuing to the partition reads.");
    else
        log_line("DA Session (DA2): dummy authentication answered with status %s — continuing to the partition reads; the verdict is in the read statuses.", st);
}
static int refresh_packet_length(void) {
    uint8_t *pkt_len = NULL;
    int len = 0;
    if (!devctrl_get(CMD_GET_PACKET_LENGTH, &pkt_len, &len)) {
        log_line("DA Session (DA2): DA2 GET_PACKET_LENGTH could not be read — DA1 session packet length kept (write=%d read=%d).",
                 write_pkt_len, read_pkt_len);
        return 0;
    }
    if (len < 8) {
        log_line("DA Session (DA2): DA2 GET_PACKET_LENGTH answer too short (%d bytes) — DA1 session packet length kept.", len);
        free(pkt_len);
        return 0;
    }
    write_pkt_len = clamp_pkt_len(u32le(pkt_len, 0));
    read_pkt_len = clamp_pkt_len(u32le(pkt_len, 4));
    free(pkt_len);
    log_line("DA Session (DA2): DA2 packet length write=%d read=%d.",
             write_pkt_len, read_pkt_len);
    return 1;
}

/* ---------- Enter BROM via DA session: BOOT_TO DA2 stok + register DA2 ----------
 *
 * Bukti offline dari biner DA stok MT6833_2.bin (kontainer terpin
 * fd05df0a...; dianalisis 14 Des 2026, lihat proyek/STATUS.md):
 *  - Tabel dispatch DEVICE_CTRL DA2 memuat handler bawaan:
 *      0x0E0003 DEVICE_CTRL_READ_REGISTER -> 0x400065C9
 *      0x020009 SET_REGISTER_VALUE       -> 0x4000664D
 *  - Handler tulis: terima 8 byte {addr, value}, panggil gerbang
 *    whitelist 0x40011EFC, bila lolos *addr = value. Handler baca:
 *    terima 8 byte {addr, x}, gerbang 0x40011F60, kirim balik
 *    8 byte {addr, *addr}, lalu status handler.
 *  - Tabel whitelist DA2 di image stok KOSONG (entri pertama
 *    0xFFFFFFFF); gerbang mengembalikan 0xC004000D
 *    ("Register Write/Read is not allowed."). Di stok, kedua
 *    perintah ini karena itu diperkirakan DITOLAK tanpa menulis
 *    apa pun — pemanggil wajib berhenti di penolakan pertama.
 *  - BOOT_TO hanya menerima DA2 yang digest-nya cocok dengan slot
 *    tertanam DA1 (DA_HASH_MISMATCH 0xC0070004). DA2 ter-patch
 *    (termasuk patch gerbang ala mtkclient) TIDAK bisa lewat dari
 *    DA1 stok; DA1 ter-patch butuh bypass verifikasi BROM/preloader
 *    yang tidak ada di jalur ini (DAA aktif). Karena itu yang
 *    di-BOOT_TO adalah DA2 stok persis dari kontainer klasik.
 */
int da_boot_stock_da2(void) {
    uint8_t *da2 = NULL;
    int da2_len = 0, ok;
    uint32_t sla_value = 0;
    char st[160];

    if (!da_session_attached || !da_session_synced || !t3a_passed) {
        log_line("Enter BROM via DA: BOOT_TO DA2 is locked until the DA session is synced (Sync + Storage Info passed).");
        return 0;
    }
    if (da2_stage) {
        log_line("Enter BROM via DA: DA2 stage already booted in this session.");
        return 1;
    }
    if (boot_to_rejected) {
        log_line("Enter BROM via DA: BOOT_TO already rejected in this DA session - disconnect the session, power the target off completely, then start a new session.");
        return 0;
    }
    if (!dapatch_stock_da2(asset_da_classic, (int)asset_da_classic_len,
                           &da2, &da2_len)) {
        log_line("Enter BROM via DA: stock DA2 region cannot be extracted from the embedded classic container.");
        return 0;
    }
    log_line("Enter BROM via DA: BOOT_TO stock DA2 %d bytes @0x%08llX (unpatched - the DA1 digest check must pass).",
             da2_len, (unsigned long long)DA2_LOAD_ADDR);
    ok = boot_to_da2(DA2_LOAD_ADDR, da2, da2_len);
    free(da2);
    if (!ok) {
        status_text(last_send_status, st, sizeof(st));
        log_line("Enter BROM via DA: stock DA2 was not booted (last status %s). Nothing else is sent in this session - unplug the cable to end it.", st);
        return 0;
    }
    log_line("Enter BROM via DA: stock DA2 booted - DA2 stage reached.");
    read_sla_enabled_status(&sla_value);
    return 1;
}

/* Baca satu register via handler bawaan DA2 (DEVICE_CTRL_READ_REGISTER).
 * Wire: DEVICE_CTRL + sub (status), param 8 byte {addr, 0} sebagai satu
 * paket data, balasan data 8 byte {addr, value}, lalu paket status.
 * Return 1 hanya bila status akhir == 0; nilai selalu di-*val_out bila
 * balasan cukup panjang (pemanggil wajib mengabaikannya bila return 0). */
int da_read_register(uint32_t addr, uint32_t *val_out) {
    uint8_t param[8];
    uint8_t *data = NULL;
    int len = 0, ok;
    int64_t status;
    uint32_t echoed = 0, value = 0;
    char st[160];

    if (val_out) *val_out = 0;
    if (!da_session_synced || !da2_stage) {
        log_line("DA register READ 0x%08X: needs a booted DA2 stage - not sent.", addr);
        return 0;
    }
    put_u32le(param, 0, addr);
    put_u32le(param, 4, 0);
    if (!send_cmd(CMD_DEVICE_CTRL)) return 0;
    if (!send_cmd(CMD_DEVICE_CTRL_READ_REGISTER)) return 0;
    if (!write_packet(param, 8, 5000)) {
        log_line("DA register READ 0x%08X: param packet could not be written.", addr);
        return 0;
    }
    if (!read_packet(10000, &data, &len)) {
        log_line("DA register READ 0x%08X: data answer could not be read.", addr);
        return 0;
    }
    status = read_status_packet(10000);
    last_send_status = status;
    if (len >= 4) echoed = u32le(data, 0);
    if (len >= 8) value = u32le(data, 4);
    free(data);
    if (val_out) *val_out = value;
    ok = (status == 0);
    status_text(status, st, sizeof(st));
    log_line("DA register READ 0x%08X: echo 0x%08X value 0x%08X status %s.",
             addr, echoed, value, st);
    return ok;
}

/* Tulis satu register via handler bawaan DA2 (SET_REGISTER_VALUE).
 * Wire: DEVICE_CTRL + sub + param 8 byte {addr, value} + status
 * (devctrl_set). Di DA2 stok gerbang whitelist kosong, jadi
 * diperkirakan status 0xC004000D dan tidak ada yang tertulis;
 * return 1 hanya bila status akhir OK. */
int da_write_register(uint32_t addr, uint32_t value) {
    uint8_t param[8];
    int ok;
    char st[160];

    if (!da_session_synced || !da2_stage) {
        log_line("DA register WRITE 0x%08X: needs a booted DA2 stage - not sent.", addr);
        return 0;
    }
    put_u32le(param, 0, addr);
    put_u32le(param, 4, value);
    ok = devctrl_set(CMD_SET_REGISTER_VALUE, param, 8);
    status_text(last_send_status, st, sizeof(st));
    log_line("DA register WRITE 0x%08X <- 0x%08X: %s (status %s).",
             addr, value, ok ? "OK" : "rejected/not confirmed", st);
    return ok;
}

/* ---------- GPT + slot aktif (DaSessionLogic) ---------- */
static uint32_t crc32_ieee(const uint8_t *data, int len) {
    uint32_t crc = 0xFFFFFFFFu;
    int i, j;
    for (i = 0; i < len; i++) {
        crc ^= data[i];
        for (j = 0; j < 8; j++)
            crc = (crc >> 1) ^ (0xEDB88320u & (uint32_t)(-(int32_t)(crc & 1u)));
    }
    return crc ^ 0xFFFFFFFFu;
}
static void utf16le_name(const uint8_t *block, int off, int max_bytes,
                         int block_len, char *out, size_t out_len) {
    size_t pos = 0;
    int i = 0;
    if (out_len) out[0] = '\0';
    while (i + 1 < max_bytes && off + i + 1 < block_len) {
        unsigned c = block[off + i] | ((unsigned)block[off + i + 1] << 8);
        if (c == 0) break;
        /* UTF-8 (nama GPT perangkat MTK ASCII; BMP umum ditangani). */
        if (c < 0x80) {
            if (pos + 1 >= out_len) break;
            out[pos++] = (char)c;
        } else if (c < 0x800) {
            if (pos + 2 >= out_len) break;
            out[pos++] = (char)(0xC0 | (c >> 6));
            out[pos++] = (char)(0x80 | (c & 0x3F));
        } else {
            if (pos + 3 >= out_len) break;
            out[pos++] = (char)(0xE0 | (c >> 12));
            out[pos++] = (char)(0x80 | ((c >> 6) & 0x3F));
            out[pos++] = (char)(0x80 | (c & 0x3F));
        }
        i += 2;
    }
    if (out_len) out[pos] = '\0';
}
/* parseGpt: CRC32 header + array entri WAJIB lulus. Hasil ke
 * entries temp; pemanggil commit ke pgpt_entries hanya bila sukses
 * (pola pgptEntries sumber). */
static int parse_gpt(const uint8_t *block, int block_len, int *sector_out,
                     GptPartition *entries, int *count_out) {
    static const int sectors[5] = { 512, 1024, 2048, 4096, 8192 };
    int s;
    for (s = 0; s < 5; s++) {
        int sector = sectors[s];
        int hdr = sector;
        int32_t header_size, num_entries, entry_size;
        uint32_t stored_header_crc, stored_array_crc;
        uint64_t entry_lba, array_off, array_len;
        uint8_t *hdr_copy;
        int i, count = 0;
        if (hdr + 92 > block_len) continue;
        if (memcmp(block + hdr, "EFI PART", 8) != 0) continue;
        header_size = (int32_t)u32le(block, hdr + 12);
        if (header_size < 92 || hdr + header_size > block_len) continue;
        stored_header_crc = u32le(block, hdr + 16);
        hdr_copy = (uint8_t *)malloc((size_t)header_size);
        if (!hdr_copy) return 0;
        memcpy(hdr_copy, block + hdr, (size_t)header_size);
        put_u32le(hdr_copy, 16, 0);
        if (crc32_ieee(hdr_copy, header_size) != stored_header_crc) {
            free(hdr_copy);
            continue;
        }
        free(hdr_copy);
        entry_lba = u64le(block, hdr + 72);
        num_entries = (int32_t)u32le(block, hdr + 80);
        entry_size = (int32_t)u32le(block, hdr + 84);
        stored_array_crc = u32le(block, hdr + 88);
        if (num_entries <= 0 || num_entries > 128 ||
            entry_size < 128 || entry_size > 4096)
            continue;
        if (entry_lba > (uint64_t)block_len / (uint64_t)sector) continue;
        array_off = entry_lba * (uint64_t)sector;
        array_len = (uint64_t)num_entries * (uint64_t)entry_size;
        if (array_off + array_len > (uint64_t)block_len) continue;
        if (crc32_ieee(block + array_off, (int)array_len) != stored_array_crc)
            continue;
        for (i = 0; i < num_entries; i++) {
            int e = (int)array_off + i * entry_size;
            int j, guid_zero = 1;
            int64_t start_lba, end_lba;
            for (j = 0; j < 16; j++)
                if (block[e + j] != 0) guid_zero = 0;
            if (guid_zero) continue;
            start_lba = (int64_t)u64le(block, e + 32);
            end_lba = (int64_t)u64le(block, e + 40);
            if (end_lba < start_lba) continue;
            utf16le_name(block, e + 56, 72, block_len,
                         entries[count].name, sizeof(entries[count].name));
            entries[count].address =
                (uint64_t)start_lba * (uint64_t)sector;
            entries[count].size =
                (uint64_t)(end_lba - start_lba + 1) * (uint64_t)sector;
            count++;
        }
        *sector_out = sector;
        *count_out = count;
        return 1;
    }
    return 0;
}
static int parse_active_slot(const uint8_t *misc, int len, char out[3]) {
    if (len < 0x802) return 0;
    if ((misc[0x800] == '_' && misc[0x801] == 'a') ||
        (misc[0x800] == '_' && misc[0x801] == 'b')) {
        out[0] = '_';
        out[1] = (char)misc[0x801];
        out[2] = '\0';
        return 1;
    }
    return 0;
}
static void format_size(uint64_t bytes, char *out, size_t out_len) {
    if (bytes >= 1024ull * 1024ull)
        snprintf(out, out_len, "%.1f MB", (double)bytes / 1048576.0);
    else if (bytes >= 1024)
        snprintf(out, out_len, "%.1f KB", (double)bytes / 1024.0);
    else
        snprintf(out, out_len, "%llu bytes", (unsigned long long)bytes);
}
/* Daftar PGPT yang di UI tampil sebagai teks kartu; di .exe
 * dicatat ke log dengan format yang sama. */
static void log_pgpt_entries(void) {
    int i;
    char size_text[32];
    if (pgpt_cata_valid)
        log_line("PGPT (category 0x%x): %d partitions", pgpt_cata, pgpt_count);
    else
        log_line("PGPT (category 0x?): %d partitions", pgpt_count);
    for (i = 0; i < pgpt_count; i++) {
        format_size(pgpt_entries[i].size, size_text, sizeof(size_text));
        log_line("%-16s @0x%08llX  %s", pgpt_entries[i].name,
                 (unsigned long long)pgpt_entries[i].address, size_text);
    }
}
static int pgpt_has_partition(const char *name) {
    int i;
    for (i = 0; i < pgpt_count; i++) {
        const char *a = pgpt_entries[i].name, *b = name;
        int equal = 1;
        while (*a && *b) {
            char ca = *a, cb = *b;
            if (ca >= 'A' && ca <= 'Z') ca = (char)(ca - 'A' + 'a');
            if (cb >= 'A' && cb <= 'Z') cb = (char)(cb - 'A' + 'a');
            if (ca != cb) { equal = 0; break; }
            a++; b++;
        }
        if (equal && *a == '\0' && *b == '\0') return 1;
    }
    return 0;
}

/* Set baca PGPT bersama 3b/probe: UPLOAD "PGPT", fallback
 * READ_DATA awal section user bila storage dikenal. */
static int read_pgpt_block(uint8_t **block, int *block_len,
                           int *unsupported_seen) {
    *block = NULL; *block_len = 0;
    if (upload_partition("PGPT", block, block_len)) return 1;
    if (unsupported_seen &&
        last_send_status == (int64_t)UNSUPPORTED_COMMAND)
        *unsupported_seen = 1;
    if (storage_info.valid) {
        log_line("DA Session: UPLOAD PGPT failed — trying READ_DATA from the start of the user section.");
        if (read_data(0, GPT_READ_SIZE, block, block_len)) return 1;
        if (unsupported_seen &&
            last_send_status == (int64_t)UNSUPPORTED_COMMAND)
            *unsupported_seen = 1;
    }
    return 0;
}

/* ---------- API tombol DA Session ---------- */

/* Sync + Storage Info (T3a). */
int da_sync_storage(void) {
    if (!da_session_attached) {
        log_line("DA Session: not connected — press Connect DA Session first.");
        return 0;
    }
    if (!da_session_synced && !sync_session()) {
        log_line("Stage 3a not passed yet — details in the DA session log.");
        return 0;
    }
    if (!read_storage_info()) {
        log_line("Stage 3a not passed yet — details in the DA session log.");
        return 0;
    }
    read_expire_date();
    t3a_passed = 1;
    log_line("Stage 3a PASSED: DA1 alive, storage info read.");
    return 1;
}

/* Upload DA2 + Partition Table (T3b). DA2 dari kontainer pasangan
 * tertanam lewat dapatch_pair_extract; byte upload = DA2 terpotong
 * sig (da2PatchedNoSig sumber) di alamat region 0x40000000, penanda
 * patch 0x10A4C diperiksa sebelum BOOT_TO (jalur Kamakiri2). */
int da_upload_da2_partition(void) {
    uint8_t *da1 = NULL, *da2 = NULL, *block = NULL, *misc = NULL;
    int da1_len = 0, da1_sig = 0, da2_len = 0, da2_sig = 0;
    int nosig_len, block_len = 0, misc_len = 0;
    uint32_t sla_value = 0, cata = 0;
    int cata_valid, sector = 0, count = 0;
    GptPartition entries[128];
    char slot[3];

    if (!da_session_attached || !da_session_synced || !t3a_passed) {
        log_line("Upload DA2 is locked until the DA session is synced (Sync + Storage Info passed).");
        return 0;
    }
    if (boot_to_rejected) {
        log_line("Stage 3b: DA session already rejected by BOOT_TO — disconnect the session, power the target off completely, then Send DA again for a new session.");
        return 0;
    }
    if (t3b_passed) {
        log_line("Stage 3b already passed in this DA session — PGPT already read from DA2.");
        return 0;
    }
    if (!dapatch_pair_extract(asset_da_pair, (int)asset_da_pair_len,
                              &da1, &da1_len, &da1_sig,
                              &da2, &da2_len, &da2_sig)) {
        free(da1);
        free(da2);
        log_line("Stage 3b: DA2 region cannot be extracted from the selected DA file — 3b needs a complete AllInOne container.");
        return 0;
    }
    free(da1);
    if (!da2 || da2_len <= 0 || da2_sig < 0 || da2_sig > da2_len ||
        da2_len - da2_sig <= 0) {
        free(da2);
        log_line("Stage 3b: DA2 region cannot be extracted from the selected DA file — 3b needs a complete AllInOne container.");
        return 0;
    }
    nosig_len = da2_len - da2_sig;
    if (nosig_len < DA2_PATCH_OFFSET + 4 ||
        da2[DA2_PATCH_OFFSET] != 0x00 || da2[DA2_PATCH_OFFSET + 1] != 0x20 ||
        da2[DA2_PATCH_OFFSET + 2] != 0x70 || da2[DA2_PATCH_OFFSET + 3] != 0x47) {
        free(da2);
        log_line("Stage 3b (Kamakiri2): marker 0x10A4C is not 00 20 70 47 — slot mismatch, BOOT_TO cancelled.");
        return 0;
    }
    log_line("Stage 3b (Kamakiri2): 0x10A4C = 00 20 70 47 verified before BOOT_TO.");
    log_line("Stage 3b: upload DA2 patched (Kamakiri2 pair) — %d bytes.",
             nosig_len);
    if (!boot_to_da2(DA2_LOAD_ADDR, da2, nosig_len)) {
        free(da2);
        log_line("Stage 3b: BOOT_TO DA2 failed — if the status is 0xC0070004 that is a slot/hash mismatch (pair DA2 does not match the running DA1); 3b cancelled, DA session dead for 3b.");
        return 0;
    }
    free(da2);
    /* Urutan DA2_POST_BOOT_STEPS sumber. */
    if (read_sla_enabled_status(&sla_value) && sla_value != 0)
        attempt_da2_sla_dummy_auth();
    refresh_packet_length();
    run_da2_reinit_reads();
    cata_valid = read_partition_tbl_cata(&cata);
    pgpt_cata_valid = cata_valid;
    pgpt_cata = cata;
    if (cata_valid && cata != PARTITION_TBL_CATA_GPT) {
        log_line("Stage 3b: Partition table category = 0x%02X (not GPT 0x64 — PMT is not parsed by this app). DA2 is alive, but PGPT is not promised for PMT tables.",
                 cata);
        return 0;
    }
    if (!read_pgpt_block(&block, &block_len, NULL)) {
        log_line("Stage 3b: PGPT could not be read via UPLOAD or READ_DATA.");
        return 0;
    }
    if (!parse_gpt(block, block_len, &sector, entries, &count)) {
        free(block);
        log_line("Stage 3b: PGPT block read but GPT parse failed (CRC/signature mismatch) — result not trusted.");
        return 0;
    }
    free(block);
    memcpy(pgpt_entries, entries, sizeof(GptPartition) * (size_t)count);
    pgpt_count = count;
    active_slot_valid = 0;
    active_slot[0] = '\0';
    if (upload_partition("misc", &misc, &misc_len)) {
        if (parse_active_slot(misc, misc_len, slot)) {
            strcpy(active_slot, slot);
            active_slot_valid = 1;
        }
        free(misc);
    }
    t3b_passed = 1;
    log_pgpt_entries();
    if (active_slot_valid)
        log_line("Active slot (from misc): %s", active_slot);
    log_line("Stage 3b: PGPT read: %d partitions (sector %d). Active slot from misc: %s.",
             count, sector,
             active_slot_valid ? active_slot
                 : "not read/no slot (mtkclient definition @0x800, not yet verified on P661N)");
    return 1;
}

/* Partition Table via DA1 (v2=0: CATA devctrl; v2=1: CATA mayor). */
int da_partition_da1(int v2) {
    int unsupported_seen = 0, cata_valid;
    uint32_t cata = 0;
    uint8_t *block = NULL;
    int block_len = 0, sector = 0, count = 0;
    GptPartition entries[128];

    if (!da_session_attached || !da_session_synced || da2_stage) {
        log_line("Partition Table via DA1 is locked until the DA session is synced and before DA2 is booted.");
        return 0;
    }
    if (v2)
        log_line("Probe DA1 v2: sending CATA as MAJOR command 0x00040009 + selector 0, then UPLOAD \"PGPT\" / READ_DATA at the DA1 stage.");
    else
        log_line("Probe DA1: sending GET_PARTITION_TBL_CATA + UPLOAD \"PGPT\" + READ_DATA at the DA1 stage (before BOOT_TO DA2).");
    cata_valid = v2 ? read_partition_tbl_cata_major(&cata)
                    : read_partition_tbl_cata(&cata);
    if (last_send_status == (int64_t)UNSUPPORTED_COMMAND)
        unsupported_seen = 1;
    pgpt_cata_valid = cata_valid;
    pgpt_cata = cata;
    if (cata_valid && cata != PARTITION_TBL_CATA_GPT) {
        if (v2)
            log_line("Probe DA1 v2: DA1 answered category (major) = 0x%02X (not GPT 0x64).", cata);
        else
            log_line("Probe DA1: DA1 answered partition table category = 0x%02X (not GPT 0x64 — PMT is not parsed by this app).", cata);
        return 0;
    }
    if (!read_pgpt_block(&block, &block_len, &unsupported_seen)) {
        if (unsupported_seen) {
            if (v2)
                log_line("Probe DA1 v2: Major CATA / read set answered UNSUPPORTED_COMMAND (0xC0010003) — major addressing is also rejected by the DA1 stage.");
            else
                log_line("Probe DA1: DA1-stage read commands answered UNSUPPORTED_COMMAND (0xC0010003) — the DA1 stage does not serve CATA/UPLOAD/READ_DATA; the read-partitions-via-DA1 hypothesis is dead.");
        } else if (v2) {
            log_line("Probe DA1 v2: transport stuck/timeout with no verdict status — disconnect the session, power the target off completely, then Send DA again.");
        } else {
            log_line("Probe DA1: transport stuck/timeout — no device status read as a verdict; the session may be dead. Disconnect the session, power the target off completely, then Send DA again for a new session.");
        }
        return 0;
    }
    if (!parse_gpt(block, block_len, &sector, entries, &count)) {
        free(block);
        if (v2)
            log_line("Probe DA1 v2: PGPT block read (major CATA) but GPT parse failed — result not trusted.");
        else
            log_line("Probe DA1: PGPT block read at the DA1 stage but GPT parse failed (CRC/signature mismatch) — result not trusted.");
        return 0;
    }
    free(block);
    memcpy(pgpt_entries, entries, sizeof(GptPartition) * (size_t)count);
    pgpt_count = count;
    log_pgpt_entries();
    if (v2)
        log_line("Probe DA1 v2: PASSED — PGPT read at the DA1 stage via major CATA: %d partitions (sector %d).",
                 count, sector);
    else
        log_line("Probe DA1: PASSED — PGPT read at the DA1 stage: %d partitions (sector %d); the DA1 stage serves partition table reads without BOOT_TO DA2.",
                 count, sector);
    return 1;
}

/* DA1 Devinfo Probe. Sukses = probe jalan dan minimal satu item
 * terbaca (sumber UI tidak punya vonis sukses/gagal tombol ini). */
int da_devinfo_probe(void) {
    if (!da_session_attached || !da_session_synced) {
        log_line("DA1 Devinfo Probe is locked until the DA session is synced.");
        return 0;
    }
    return run_da1_devinfo_probe() > 0;
}

/* Backup partisi (NVRAM/NVDATA): hanya sesudah T3b, nama wajib ada
 * di PGPT sesi ini, hasil ditulis ke out_path. */
int da_backup_partition(const char *name, const char *out_path) {
    uint8_t *bytes = NULL;
    int len = 0, i;
    char upper[64];
    FILE *f;
    char sha[65];

    if (!name || !name[0] || !out_path || !out_path[0]) return 0;
    for (i = 0; name[i] && i < (int)sizeof(upper) - 1; i++) {
        char c = name[i];
        upper[i] = (c >= 'a' && c <= 'z') ? (char)(c - 'a' + 'A') : c;
    }
    upper[i] = '\0';
    if (!t3b_passed) {
        log_line("Backup is locked until Stage 3b passes (PGPT read from DA2).");
        return 0;
    }
    if (!pgpt_has_partition(name)) {
        log_line("Backup %s REJECTED: partition '%s' is not in the PGPT read this session (%d partitions recorded) — the app does not read from guessed names/addresses.",
                 upper, name, pgpt_count);
        return 0;
    }
    if (!upload_partition(name, &bytes, &len)) {
        log_line("Backup %s: partition not read from the DA session.", name);
        return 0;
    }
    f = fopen(out_path, "wb");
    if (!f) {
        log_line("Backup %s: failed to write file: %s", name, out_path);
        free(bytes);
        return 0;
    }
    if (len > 0 && fwrite(bytes, 1, (size_t)len, f) != (size_t)len) {
        log_line("Backup %s: failed to write file: %s", name, out_path);
        fclose(f);
        free(bytes);
        return 0;
    }
    if (fclose(f) != 0) {
        log_line("Backup %s: failed to write file: %s", name, out_path);
        free(bytes);
        return 0;
    }
    sha256_hex(bytes, (size_t)len, sha);
    log_line("Backup %s saved (%d bytes), SHA-256: %s", name, len, sha);
    free(bytes);
    return 1;
}
