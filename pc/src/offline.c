/*
 * offline.c — port setia fitur offline AIO v1.4.17 (= v1.4.18):
 *   - "Check DA & Auth"      (DaInspectorLogic.kt + KnownDaDatabase)
 *   - "Brick Diagnosis"      (BrickDiagnosisLogic.kt)
 *   - "P661N Firmware Versions" (FirmwareInfoLogic.kt)
 *   - "How to Enter BROM"    (BromReadOnlyLogic.entryMethods)
 * Urutan tampil mengikuti bagian UI-nya di MainActivity.kt
 * (BromScreen). Semua teks/tabel disalin apa adanya dari sumber
 * Kotlin; output satu baris per panggilan log_line.
 *
 * C99 portabel, tanpa header Windows.
 */
#include "aio.h"
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#include <ctype.h>

/* ================================================================== */
/* Util string dinamis                                                */
/* ================================================================== */

static char *dup_n(const char *s, size_t n)
{
    char *out = (char *)malloc(n + 1);
    if (!out) return NULL;
    if (n) memcpy(out, s, n);
    out[n] = '\0';
    return out;
}

static char *dup_str(const char *s)
{
    return dup_n(s, strlen(s));
}

/* Gabung potongan-potongan menjadi satu string malloc. */
static char *concat_parts(const char **parts, int count)
{
    size_t total = 0;
    int i;
    char *out, *p;
    for (i = 0; i < count; i++) total += strlen(parts[i]);
    out = (char *)malloc(total + 1);
    if (!out) return NULL;
    p = out;
    for (i = 0; i < count; i++) {
        size_t n = strlen(parts[i]);
        memcpy(p, parts[i], n);
        p += n;
    }
    *p = '\0';
    return out;
}

typedef struct {
    char **items;
    int count;
    int cap;
} StrList;

/* Tambah salinan s; return 1 bila ditambahkan. */
static int list_add(StrList *list, const char *s)
{
    if (list->count == list->cap) {
        int ncap = list->cap ? list->cap * 2 : 8;
        char **nitems = (char **)realloc(list->items, (size_t)ncap * sizeof(char *));
        if (!nitems) return 0;
        list->items = nitems;
        list->cap = ncap;
    }
    list->items[list->count] = dup_str(s);
    if (!list->items[list->count]) return 0;
    list->count++;
    return 1;
}

/* Seperti LinkedHashSet Kotlin: tambah hanya bila belum ada. */
static void list_add_unique(StrList *list, const char *s)
{
    int i;
    for (i = 0; i < list->count; i++)
        if (strcmp(list->items[i], s) == 0) return;
    list_add(list, s);
}

static void list_add_unique_n(StrList *list, const char *s, size_t n)
{
    char *tmp = dup_n(s, n);
    if (!tmp) return;
    list_add_unique(list, tmp);
    free(tmp);
}

static void list_free(StrList *list)
{
    int i;
    for (i = 0; i < list->count; i++) free(list->items[i]);
    free(list->items);
    list->items = NULL;
    list->count = list->cap = 0;
}

/* joinToString(sep) Kotlin. Hasil malloc, "" bila daftar kosong. */
static char *list_join(const StrList *list, const char *sep)
{
    size_t total = 0, seplen = strlen(sep);
    int i;
    char *out, *p;
    for (i = 0; i < list->count; i++) total += strlen(list->items[i]);
    if (list->count > 1) total += seplen * (size_t)(list->count - 1);
    out = (char *)malloc(total + 1);
    if (!out) return NULL;
    p = out;
    for (i = 0; i < list->count; i++) {
        size_t n;
        if (i > 0) { memcpy(p, sep, seplen); p += seplen; }
        n = strlen(list->items[i]);
        memcpy(p, list->items[i], n);
        p += n;
    }
    *p = '\0';
    return out;
}

/* evidence += prefix + joined + suffix (bila joined ada). */
static void evidence_add_joined(StrList *evidence, const char *prefix,
                                const StrList *list, const char *sep,
                                const char *suffix)
{
    char *joined = list_join(list, sep);
    const char *parts[3];
    char *line;
    if (!joined) return;
    parts[0] = prefix; parts[1] = joined; parts[2] = suffix;
    line = concat_parts(parts, 3);
    free(joined);
    if (line) { list_add(evidence, line); free(line); }
}

/* ================================================================== */
/* Util byte (little-endian untuk format file MTK)                    */
/* ================================================================== */

static int u16le(const uint8_t *b, int off)
{
    return (int)b[off] | ((int)b[off + 1] << 8);
}

static uint32_t u32le(const uint8_t *b, int off)
{
    return (uint32_t)b[off] | ((uint32_t)b[off + 1] << 8) |
           ((uint32_t)b[off + 2] << 16) | ((uint32_t)b[off + 3] << 24);
}

static int starts_with(const uint8_t *b, int size, int off,
                       const uint8_t *magic, int magic_len)
{
    if (size < off + magic_len) return 0;
    return memcmp(b + off, magic, (size_t)magic_len) == 0;
}

/* indexOf Kotlin: cari needle di b[from..until). */
static int index_of(const uint8_t *b, int size, const char *needle,
                    int from, int until)
{
    int nlen = (int)strlen(needle);
    int last, i;
    if (nlen == 0 || size < nlen) return -1;
    last = (until < size ? until : size) - nlen;
    for (i = from; i <= last; i++)
        if (memcmp(b + i, needle, (size_t)nlen) == 0) return i;
    return -1;
}

/* Cari needle dalam run string s[0..len); -1 bila tidak ada. */
static int find_in_run(const char *s, int len, const char *needle)
{
    int nlen = (int)strlen(needle);
    int i;
    if (nlen > len) return -1;
    for (i = 0; i + nlen <= len; i++)
        if (memcmp(s + i, needle, (size_t)nlen) == 0) return i;
    return -1;
}

/* ================================================================== */
/* Pemindaian string ASCII terbatas (extractStrings + regex Kotlin)   */
/* ================================================================== */

static const char *const MONTHS[12] = {
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
};

/*
 * DATE_MONTH_REGEX: (Jan|...|Dec)\s+\d{1,2}\s+(19|20)\d{2}
 * Run hanya berisi ASCII tercetak, jadi \s di sini = spasi.
 * Semantik regex dipertahankan: \d{1,2} greedy dengan backtrack,
 * tahun tepat 4 digit (digit ke-5 sesudahnya tidak menghalangi).
 */
static void scan_month_dates(const char *s, int len, StrList *out)
{
    int i;
    for (i = 0; i + 3 <= len; i++) {
        int m, pos, digits, year_start;
        for (m = 0; m < 12; m++)
            if (memcmp(s + i, MONTHS[m], 3) == 0) break;
        if (m == 12) continue;
        pos = i + 3;
        if (pos >= len || s[pos] != ' ') continue;
        while (pos < len && s[pos] == ' ') pos++;
        /* \d{1,2} lalu \s+ : coba 2 digit dulu, lalu 1. */
        year_start = -1;
        for (digits = 2; digits >= 1; digits--) {
            int p = pos, d;
            for (d = 0; d < digits; d++)
                if (p + d >= len || !isdigit((unsigned char)s[p + d])) break;
            if (d < digits) continue;
            p += digits;
            if (p >= len || s[p] != ' ') continue;
            while (p < len && s[p] == ' ') p++;
            year_start = p;
            break;
        }
        if (year_start < 0) continue;
        if (year_start + 4 > len) continue;
        if (!((s[year_start] == '1' && s[year_start + 1] == '9') ||
              (s[year_start] == '2' && s[year_start + 1] == '0'))) continue;
        if (!isdigit((unsigned char)s[year_start + 2]) ||
            !isdigit((unsigned char)s[year_start + 3])) continue;
        list_add_unique_n(out, s + i, (size_t)(year_start + 4 - i));
        i = year_start + 3; /* findAll: lanjut sesudah match */
    }
}

/* DATE_SLASH_REGEX: (19|20)\d{2}/\d{2}/\d{2} */
static void scan_slash_dates(const char *s, int len, StrList *out)
{
    int i;
    for (i = 0; i + 10 <= len; i++) {
        if (!((s[i] == '1' && s[i + 1] == '9') ||
              (s[i] == '2' && s[i + 1] == '0'))) continue;
        if (!isdigit((unsigned char)s[i + 2]) ||
            !isdigit((unsigned char)s[i + 3])) continue;
        if (s[i + 4] != '/' || s[i + 7] != '/') continue;
        if (!isdigit((unsigned char)s[i + 5]) ||
            !isdigit((unsigned char)s[i + 6]) ||
            !isdigit((unsigned char)s[i + 8]) ||
            !isdigit((unsigned char)s[i + 9])) continue;
        list_add_unique_n(out, s + i, 10);
        i += 9;
    }
}

/* CHIP_REGEX: MT\d{4} */
static void scan_chips(const char *s, int len, StrList *out)
{
    int i;
    for (i = 0; i + 6 <= len; i++) {
        if (s[i] != 'M' || s[i + 1] != 'T') continue;
        if (!isdigit((unsigned char)s[i + 2]) ||
            !isdigit((unsigned char)s[i + 3]) ||
            !isdigit((unsigned char)s[i + 4]) ||
            !isdigit((unsigned char)s[i + 5])) continue;
        list_add_unique_n(out, s + i, 6);
        i += 5;
    }
}

typedef struct {
    StrList build_dates;
    StrList mentioned_chips;
    StrList origin_markers;
    StrList notable_strings;
    int has_da_strings;
} StringScan;

/* Satu run ASCII tercetak (panjang >= minLen) diproses seperti
 * satu elemen extractStrings di inspect(). */
static void scan_one_string(const char *s, int len, StringScan *scan)
{
    int at;
    scan_month_dates(s, len, &scan->build_dates);
    scan_slash_dates(s, len, &scan->build_dates);
    scan_chips(s, len, &scan->mentioned_chips);
    if (find_in_run(s, len, "[oplus]") >= 0)
        list_add_unique(&scan->origin_markers,
                        "[oplus] — Oppo/OnePlus build marker (oplus)");
    if (find_in_run(s, len, "[OPPO]") >= 0)
        list_add_unique(&scan->origin_markers, "[OPPO] — Oppo build marker");
    if (find_in_run(s, len, "oppo_custom") >= 0)
        list_add_unique(&scan->origin_markers,
                        "oppo_custom — Oppo build marker");
    if (find_in_run(s, len, "DA SLA Customer Disabled") >= 0)
        list_add_unique(&scan->notable_strings, "DA SLA Customer Disabled.");
    at = find_in_run(s, len, "MTK_AllInOne_DA_v");
    if (at >= 0) {
        int take = len - at;
        if (take > 48) take = 48;
        list_add_unique_n(&scan->notable_strings, s + at, (size_t)take);
    }
    if (find_in_run(s, len, "DA build time") >= 0 ||
        find_in_run(s, len, "DA version is") >= 0 ||
        find_in_run(s, len, "DA version is invalid") >= 0)
        scan->has_da_strings = 1;
}

/* extractStrings(sample, minLen=5) + pemindaian inspect() sekaligus. */
static void scan_strings(const uint8_t *sample, int size, StringScan *scan)
{
    int i = 0;
    memset(scan, 0, sizeof(*scan));
    while (i < size) {
        int start;
        if (sample[i] < 0x20 || sample[i] > 0x7E) { i++; continue; }
        start = i;
        while (i < size && sample[i] >= 0x20 && sample[i] <= 0x7E) i++;
        if (i - start >= 5)
            scan_one_string((const char *)(sample + start), i - start, scan);
    }
}

/* ================================================================== */
/* Basis hash DA/auth yang dikenal (KnownDaDatabase)                  */
/* ================================================================== */

enum KnownKind { KNOWN_P661N_CANDIDATE, KNOWN_GENERIC, KNOWN_WRONG_VENDOR };

typedef struct {
    const char *sha256;
    const char *display_name;
    const char *identity;
    int kind;
} KnownFile;

static const KnownFile KNOWN_FILES[] = {
    { "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02", "MT6833_2.bin", "DA AllInOne 'Transsion Customized. 2025-01-16', build 2025/02/11 — the NEWEST verified public Transsion MT6833 DA (diablosat/mtkescape mirror; its project index pairs this file with the 'P55 5G - AUTH' entry). This is the candidate test pair for the P661N; whether it passes is still decided by the unit's SLA/DAA gate.", KNOWN_P661N_CANDIDATE },
    { "3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91", "MT6833_1.bin", "DA AllInOne 'Transsion Customized. 2023-12-11', build 2023/12/19 — an older Transsion pair than MT6833_2.bin, from the same mirror source.", KNOWN_P661N_CANDIDATE },
    { "29ecf8e115cf0984e8b363b9b7418b7d0d089cbfc44d4999f19ddded1a985f5a", "tecno.auth", "Transsion sv5 auth file (GFH FILE_INFO + TOOL_AUTH, 2,256 bytes) — the auth pair circulating with the Transsion DA on the diablosat mirror. Auth carries only the PUBLIC key; whether it passes on the P661N is still a matter of testing on the phone.", KNOWN_P661N_CANDIDATE },
    { "c59b5d096ffc5465ab092ca58574836a126dd0dc23444c104c102f5871be6f28", "MTK_AllInOne_DA_1_33jr.bin", "GENERIC MediaTek DA AllInOne, build 2021 (many SoCs, including an MT6833 entry) — a generic collection file, NOT Transsion/P661N-specific. Byte-for-byte identical to the copy in the group DA zip.", KNOWN_GENERIC },
    { "4e5a6ff51d131ab7cf1020751633b77d964110179fcba8b1f36703b5618356e6", "auth_sv5_0_m4wa.auth", "GENERIC sv5 auth file (2,256 bytes) from the group collection — its format is genuinely sv5, but there is no evidence it is an official pair for any Transsion DA.", KNOWN_GENERIC },
    { "722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9", "MT6833_15_2025_DA1.bin (misleading file name)", "LYING LABEL WARNING: its file name suggests '2025', but its contents are PROVEN to be an Oppo/Realme/OnePlus DA (build 9 May 2021) — byte-for-byte identical to the file 'Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA1.bin' from the DA mirror. DO NOT use it for the P661N.", KNOWN_WRONG_VENDOR },
    { "2e6baf9685be3a5a57075cccc835f0ab6c27d3a3d3afcb55452be10de450231c", "DA_PL_M6833_HONOR.bin", "DA AllInOne build 2025/01/01 for Huawei/Honor phones (11 models) — with NO Transsion strings at all. Comparison evidence that the 'Transsion Customized' label in MT6833_1/2.bin is a real vendor customization. Not for the P661N.", KNOWN_WRONG_VENDOR },
    { "21ef28d3e389bee8458d2a744c3507618e31ddd08e00d1991cf2e535c6f40e0e", "MT6833_DA2.bin (payload only)", "RAW generic DA2 payload (416,092 bytes) with no container header, no real build date (dummy 2099.12.30), no Transsion markers. Just a stage-2 fragment — not a complete DA file that can be sent on its own.", KNOWN_GENERIC },
};
#define KNOWN_FILES_COUNT ((int)(sizeof(KNOWN_FILES) / sizeof(KNOWN_FILES[0])))

/* lookup(): huruf besar/kecil diterima; NULL = tidak ada di basis. */
static const KnownFile *known_lookup(const char *sha256_hex)
{
    int i;
    for (i = 0; i < KNOWN_FILES_COUNT; i++) {
        const char *a = KNOWN_FILES[i].sha256;
        const char *b = sha256_hex;
        int same = 1;
        while (*a && *b) {
            if (tolower((unsigned char)*a) != tolower((unsigned char)*b)) {
                same = 0;
                break;
            }
            a++; b++;
        }
        if (same && *a == '\0' && *b == '\0') return &KNOWN_FILES[i];
    }
    return NULL;
}

/* ================================================================== */
/* Parser kontainer DA + blok GFH (parseContainer / parseGfhBlocks)   */
/* ================================================================== */

typedef struct {
    unsigned long offset;
    unsigned long length;
    unsigned long addr;
    unsigned long sig_len;
} DaRegion;

typedef struct {
    int hw_code;
    int hw_sub_code;
    DaRegion regions[8];
    int region_count;
} DaEntry;

typedef struct {
    int version;
    char *name; /* malloc, boleh NULL */
    DaEntry entries[64];
    int entry_count;
} Container;

/* parseContainer(): return 1 bila struktur masuk akal. */
static int parse_container(const uint8_t *sample, int size, Container *out)
{
    int soc_count, legacy, entry_size, i;
    memset(out, 0, sizeof(*out));
    if (size < 0x6C + 0xD8) return 0;
    out->version = (int)(int32_t)u32le(sample, 0x60);
    soc_count = (int)(int32_t)u32le(sample, 0x68);
    if (soc_count <= 0 || soc_count > 64) return 0;
    /* Nama kontainer: string ASCII tercetak pertama sesudah magic
     * (extractStrings 0x6C byte pertama, minLen 4, != magic). */
    {
        int limit = size < 0x6C ? size : 0x6C;
        int pos = 0;
        while (pos < limit && !out->name) {
            int start;
            if (sample[pos] < 0x20 || sample[pos] > 0x7E) { pos++; continue; }
            start = pos;
            while (pos < limit && sample[pos] >= 0x20 && sample[pos] <= 0x7E)
                pos++;
            if (pos - start >= 4 &&
                !(pos - start == 18 &&
                  memcmp(sample + start, "MTK_DOWNLOAD_AGENT", 18) == 0))
                out->name = dup_n((const char *)(sample + start),
                                  (size_t)(pos - start));
        }
    }
    legacy = size >= 0x6C + 0xD8 + 2 &&
             sample[0x6C + 0xD8] == 0xDA && sample[0x6C + 0xD8 + 1] == 0xDA;
    entry_size = legacy ? 0xD8 : 0xDC;
    for (i = 0; i < soc_count; i++) {
        int off = 0x6C + i * entry_size;
        int region_count, r, ro;
        DaEntry *entry;
        if (off + entry_size > size) break;
        if (u16le(sample, off) != 0xDADA) break;
        entry = &out->entries[out->entry_count];
        entry->hw_code = u16le(sample, off + 2);
        entry->hw_sub_code = u16le(sample, off + 4);
        region_count = u16le(sample, off + 0x12);
        entry->region_count = 0;
        ro = off + 0x14;
        for (r = 0; r < region_count && r < 8; r++) {
            DaRegion *reg;
            if (ro + 20 > size) break;
            reg = &entry->regions[entry->region_count++];
            reg->offset = (unsigned long)u32le(sample, ro);
            reg->length = (unsigned long)u32le(sample, ro + 4);
            reg->addr = (unsigned long)u32le(sample, ro + 8);
            reg->sig_len = (unsigned long)u32le(sample, ro + 16);
            ro += 20;
        }
        out->entry_count++;
    }
    if (out->entry_count == 0) {
        free(out->name);
        out->name = NULL;
        return 0;
    }
    return 1;
}

typedef struct {
    int offset;
    int size;
    int type;
} GfhBlock;

/* parseGfhBlocks(): jalan dari offset 0 selama magic "MMM\x01" cocok.
 * blocks menampung maks 33 (Kotlin berhenti sesudah > 32). */
static int parse_gfh_blocks(const uint8_t *sample, int size, GfhBlock *blocks)
{
    static const uint8_t GFH_MAGIC[4] = { 0x4D, 0x4D, 0x4D, 0x01 };
    int count = 0, off = 0;
    while (off + 8 <= size && starts_with(sample, size, off, GFH_MAGIC, 4)) {
        int block_size = u16le(sample, off + 4);
        int type = u16le(sample, off + 6);
        if (block_size < 8) break;
        blocks[count].offset = off;
        blocks[count].size = block_size;
        blocks[count].type = type;
        count++;
        off += block_size;
        if (count > 32) break;
    }
    return count;
}

/* GfhBlock.typeName */
static void gfh_type_name(int type, char *buf, size_t buf_size)
{
    if (type == 0)
        snprintf(buf, buf_size, "FILE_INFO");
    else if (type == 5)
        snprintf(buf, buf_size, "TOOL_AUTH (SLA public key)");
    else
        snprintf(buf, buf_size, "type %d", type);
}

/* gfhDeclaredFileSize(): u32 LE @0x20, hanya bila > 0. -1 = null. */
static long gfh_declared_file_size(const uint8_t *sample, int size)
{
    uint32_t v;
    if (size < 0x24) return -1;
    v = u32le(sample, 0x20);
    return v > 0 ? (long)v : -1;
}

/* ================================================================== */
/* Inspeksi utama (inspect)                                           */
/* ================================================================== */

enum FileKind {
    KIND_DA_CONTAINER, KIND_AUTH_SV5, KIND_GFH_FILE,
    KIND_DA_RAW_IMAGE, KIND_UNKNOWN
};

typedef struct {
    int kind;
    const char *kind_label;
    Container container;      /* sah bila kind == KIND_DA_CONTAINER */
    GfhBlock gfh_blocks[33];
    int gfh_count;
    StrList evidence;
    char *verdict;            /* malloc */
} Inspection;

static void inspect_file(const uint8_t *sample, int sample_size,
                         int file_size, int complete, Inspection *insp)
{
    static const uint8_t DA_HEADER_MAGIC[] = "MTK_DOWNLOAD_AGENT";
    static const uint8_t GFH_MAGIC[4] = { 0x4D, 0x4D, 0x4D, 0x01 };
    StringScan scan;
    char buf[512];

    memset(insp, 0, sizeof(*insp));
    scan_strings(sample, sample_size, &scan);

    if (scan.has_da_strings)
        list_add(&insp->evidence,
                 "Contains characteristic DA program strings "
                 "(\"DA build time\" / \"DA version is\").");
    if (scan.build_dates.count > 0)
        evidence_add_joined(&insp->evidence, "Embedded build date (raw): ",
                            &scan.build_dates, ", ", ".");
    if (scan.mentioned_chips.count > 0)
        evidence_add_joined(&insp->evidence, "SoC name strings mentioned: ",
                            &scan.mentioned_chips, ", ", ".");
    if (scan.origin_markers.count > 0)
        evidence_add_joined(&insp->evidence, "Origin markers: ",
                            &scan.origin_markers, "; ", ".");
    if (scan.notable_strings.count > 0)
        evidence_add_joined(&insp->evidence, "Notable strings: ",
                            &scan.notable_strings, "; ", ".");
    if (!complete) {
        snprintf(buf, sizeof(buf),
                 "Large file: only part was scanned (%d bytes of %d) "
                 "— conclusions are limited to that sample.",
                 sample_size, file_size);
        list_add(&insp->evidence, buf);
    }

    /* --- 1. Kontainer DA multi-entri --- */
    if (starts_with(sample, sample_size, 0, DA_HEADER_MAGIC, 18) &&
        parse_container(sample, sample_size, &insp->container)) {
        Container *c = &insp->container;
        StrList hw_codes = { NULL, 0, 0 };
        StrList generic_reasons = { NULL, 0, 0 };
        char *hw_list;
        int i, distinct = 0;

        snprintf(buf, sizeof(buf),
                 "\"MTK_DOWNLOAD_AGENT\" header read; container version %d; "
                 "%d SoC entries.", c->version, c->entry_count);
        list_add(&insp->evidence, buf);
        for (i = 0; i < c->entry_count; i++) {
            char hw[16];
            int j, seen = 0;
            snprintf(hw, sizeof(hw), "0x%04X", c->entries[i].hw_code);
            list_add(&hw_codes, hw);
            for (j = 0; j < i; j++)
                if (c->entries[j].hw_code == c->entries[i].hw_code) seen = 1;
            if (!seen) distinct++;
        }
        hw_list = list_join(&hw_codes, ", ");
        if (hw_list) {
            const char *parts[3];
            char *line;
            parts[0] = "Entry HW codes: ";
            parts[1] = hw_list;
            parts[2] = ".";
            line = concat_parts(parts, 3);
            if (line) { list_add(&insp->evidence, line); free(line); }
        }
        if (c->name && strstr(c->name, "AllInOne"))
            list_add(&generic_reasons,
                     "the container's own name is \"AllInOne\" "
                     "(a generic multi-SoC MediaTek package)");
        if (distinct > 1 && hw_list) {
            const char *parts[5];
            char head[64];
            char *reason;
            snprintf(head, sizeof(head), "contains %d different SoC entries (",
                     c->entry_count);
            parts[0] = head;
            parts[1] = hw_list;
            parts[2] = "), not a file specific to one device";
            reason = concat_parts(parts, 3);
            if (reason) { list_add(&generic_reasons, reason); free(reason); }
        }
        insp->kind = KIND_DA_CONTAINER;
        insp->kind_label = "Multi-entry DA container (MTK_DOWNLOAD_AGENT)";
        if (generic_reasons.count > 0) {
            char *reasons = list_join(&generic_reasons, "; ");
            if (reasons) {
                const char *parts[3];
                parts[0] = "Very likely a GENERIC DA (not P661N-specific): ";
                parts[1] = reasons;
                parts[2] = ". Matches the dissection of the group DA zip "
                           "(generic collection 2020-2023).";
                insp->verdict = concat_parts(parts, 3);
                free(reasons);
            }
        } else {
            insp->verdict = dup_str(
                "DA container structure is valid, but there is not enough "
                "evidence to call it P661N-specific or generic.");
        }
        free(hw_list);
        list_free(&hw_codes);
        list_free(&generic_reasons);
        goto done;
    }

    /* --- 2. File GFH (auth sv5 & keluarga GFH) --- */
    if (starts_with(sample, sample_size, 0, GFH_MAGIC, 4)) {
        GfhBlock blocks[33];
        int count = parse_gfh_blocks(sample, sample_size, blocks);
        int has_file_info_block = 0, has_tool_auth = 0, i;
        int limit = sample_size < 64 ? sample_size : 64;
        for (i = 0; i < count; i++) {
            if (blocks[i].type == 0) has_file_info_block = 1;
            if (blocks[i].type == 5) has_tool_auth = 1;
        }
        if (has_file_info_block &&
            index_of(sample, sample_size, "FILE_INFO", 0, limit) >= 0) {
            StrList block_labels = { NULL, 0, 0 };
            long declared;
            memcpy(insp->gfh_blocks, blocks, sizeof(GfhBlock) * (size_t)count);
            insp->gfh_count = count;
            for (i = 0; i < count; i++) {
                char type_name[48], label[96];
                gfh_type_name(blocks[i].type, type_name, sizeof(type_name));
                snprintf(label, sizeof(label), "%s (%d bytes)",
                         type_name, blocks[i].size);
                list_add(&block_labels, label);
            }
            {
                char *joined = list_join(&block_labels, ", ");
                if (joined) {
                    char head[96];
                    const char *parts[3];
                    char *line;
                    snprintf(head, sizeof(head),
                             "GFH header \"MMM\" + FILE_INFO read; %d GFH blocks: ",
                             count);
                    parts[0] = head; parts[1] = joined; parts[2] = ".";
                    line = concat_parts(parts, 3);
                    if (line) { list_add(&insp->evidence, line); free(line); }
                    free(joined);
                }
            }
            list_free(&block_labels);
            declared = gfh_declared_file_size(sample, sample_size);
            if (declared >= 0) {
                snprintf(buf, sizeof(buf),
                         "FILE_INFO states a file size of %ld bytes.", declared);
                list_add(&insp->evidence, buf);
            }
            if (has_tool_auth) {
                insp->kind = KIND_AUTH_SV5;
                insp->kind_label = "sv5-format auth file (GFH + TOOL_AUTH)";
                insp->verdict = dup_str(
                    "Its structure is a valid sv5 auth format: GFH FILE_INFO + "
                    "a TOOL_AUTH block holding the SLA PUBLIC key. "
                    "An auth file carries no private key — "
                    "whether it passes on the P661N can only be proven by "
                    "testing on the phone, not from this file.");
            } else {
                insp->kind = KIND_GFH_FILE;
                insp->kind_label = "GFH file (no TOOL_AUTH block)";
                insp->verdict = dup_str(
                    "GFH structure read, but there is no TOOL_AUTH block — "
                    "not enough evidence to call it an sv5 auth file.");
            }
            goto done;
        }
    }

    /* --- 3. Image DA mentah satu region --- */
    if (scan.has_da_strings) {
        insp->kind = KIND_DA_RAW_IMAGE;
        insp->kind_label = "Raw DA image (single region, no container header)";
        if (scan.origin_markers.count > 0) {
            char *markers = list_join(&scan.origin_markers, "; ");
            if (markers) {
                const char *parts[3];
                parts[0] = "NOT a P661N-specific DA: this raw DA image "
                           "carries Oppo/oplus origin markers (";
                parts[1] = markers;
                parts[2] = ") — a build for another phone, even though "
                           "the SoC is also MT6833.";
                insp->verdict = concat_parts(parts, 3);
                free(markers);
            }
        } else {
            insp->verdict = dup_str(
                "Raw DA image detected, but not enough evidence for a "
                "P661N-specific or generic verdict — "
                "all that could be read: DA strings, build date, and the "
                "SoC names above. An origin verdict needs a comparison "
                "against its container/source.");
        }
        goto done;
    }

    /* --- 4. Tidak dikenali --- */
    insp->kind = KIND_UNKNOWN;
    insp->kind_label = "Not recognized";
    insp->verdict = dup_str(
        "Not enough evidence: the file start matches neither the DA "
        "container header (MTK_DOWNLOAD_AGENT), "
        "the GFH/sv5 auth header (MMM + FILE_INFO), and no characteristic "
        "DA strings were found. No verdict is given for this file.");

done:
    if (!insp->verdict) insp->verdict = dup_str("");
    list_free(&scan.build_dates);
    list_free(&scan.mentioned_chips);
    list_free(&scan.origin_markers);
    list_free(&scan.notable_strings);
}

/* formatSize() MainActivity. */
static void format_size(int bytes, char *buf, size_t buf_size)
{
    if (bytes < 0)
        snprintf(buf, buf_size, "unknown size");
    else if (bytes >= 1024 * 1024)
        snprintf(buf, buf_size, "%.1f MB", bytes / 1048576.0);
    else if (bytes >= 1024)
        snprintf(buf, buf_size, "%.1f KB", bytes / 1024.0);
    else
        snprintf(buf, buf_size, "%d bytes", bytes);
}

/*
 * "Check DA & Auth": sha256 file utuh, cocokkan basis dikenal,
 * parse sampel (4 MB pertama, seperti AIO), tampilkan hasil
 * persis urutan UI BromScreen.
 */
void offline_check_da(const uint8_t *data, int len, const char *name)
{
    const int cap = 4 * 1024 * 1024;
    int file_size = (data && len > 0) ? len : 0;
    int sample_size = file_size < cap ? file_size : cap;
    int complete = file_size <= sample_size;
    static const uint8_t empty_sample = 0;
    const uint8_t *sample = data ? data : &empty_sample;
    Inspection insp;
    char size_label[32];
    int i;

    inspect_file(sample, sample_size, file_size, complete, &insp);

    log_line("Check DA & Auth");
    format_size(file_size, size_label, sizeof(size_label));
    log_line("%s • %s", name ? name : "", size_label);
    if (file_size > 0) {
        char sha[65];
        const KnownFile *known;
        sha256_hex(data, (size_t)file_size, sha);
        sha[64] = '\0';
        log_line("SHA-256: %s", sha);
        known = known_lookup(sha);
        if (known) {
            log_line("Known database: MATCH — %s", known->display_name);
            log_line("%s", known->identity);
        } else {
            log_line("Not in the known hash database (small database — only "
                     "files already dissected). Not a bad verdict; see the "
                     "parse results below.");
        }
    }
    log_line("Type: %s", insp.kind_label);
    if (insp.kind == KIND_DA_CONTAINER) {
        Container *c = &insp.container;
        if (c->name) log_line("Container name: %s", c->name);
        log_line("Container version: %d", c->version);
        for (i = 0; i < c->entry_count; i++) {
            DaEntry *e = &c->entries[i];
            StrList region_labels = { NULL, 0, 0 };
            char head[96];
            char *joined, *line;
            const char *parts[2];
            int r;
            for (r = 0; r < e->region_count; r++) {
                char label[96];
                snprintf(label, sizeof(label),
                         "@0x%lX length %lu (sig %lu)",
                         e->regions[r].addr, e->regions[r].length,
                         e->regions[r].sig_len);
                list_add(&region_labels, label);
            }
            snprintf(head, sizeof(head),
                     "HW entry 0x%04X (sub 0x%04X): %d regions — ",
                     e->hw_code, e->hw_sub_code, e->region_count);
            joined = list_join(&region_labels, "; ");
            parts[0] = head;
            parts[1] = joined ? joined : "";
            line = concat_parts(parts, 2);
            if (line) { log_line("%s", line); free(line); }
            free(joined);
            list_free(&region_labels);
        }
    }
    if (insp.gfh_count > 0) {
        StrList block_labels = { NULL, 0, 0 };
        char *joined, *line;
        const char *parts[2];
        for (i = 0; i < insp.gfh_count; i++) {
            char type_name[48], label[96];
            gfh_type_name(insp.gfh_blocks[i].type, type_name, sizeof(type_name));
            snprintf(label, sizeof(label), "%s @0x%X (%d B)",
                     type_name, insp.gfh_blocks[i].offset,
                     insp.gfh_blocks[i].size);
            list_add(&block_labels, label);
        }
        joined = list_join(&block_labels, ", ");
        parts[0] = "GFH blocks: ";
        parts[1] = joined ? joined : "";
        line = concat_parts(parts, 2);
        if (line) { log_line("%s", line); free(line); }
        free(joined);
        list_free(&block_labels);
    }
    for (i = 0; i < insp.evidence.count; i++)
        log_line("• %s", insp.evidence.items[i]);
    log_line("Verdict: %s", insp.verdict);

    free(insp.container.name);
    free(insp.verdict);
    list_free(&insp.evidence);
}

/* ================================================================== */
/* Brick Diagnosis (BrickDiagnosisLogic)                              */
/* ================================================================== */

enum AppTarget {
    TARGET_NONE, TARGET_FASTBOOT_WIZARD, TARGET_BROM_TEST, TARGET_BROM_GUIDE
};

typedef struct {
    const char *id;
    const char *symptom;
    const char *cause;
    const char *proven_exit;
    const char *source_class;
    int app_target;
    const char *app_note;
} BrickClass;

static const BrickClass BRICK_CLASSES[] = {
    { "bootloop_fastboot", "Bootloop — fastboot still accessible", "Boot/system/vendor partition damaged or mismatched (interrupted flash, failed OTA, or wrong-version image). The bootloader itself is still alive.", "Full flash of stock firmware. Four routes: Vbmeta Off, Lock BL Prep, Full Flash Scatter, or manual per-partition flashing (disable vbmeta if the phone refuses to boot).", "P661N community (proven method); execution from this app has never been tested on a real phone", TARGET_FASTBOOT_WIZARD, "This is the Flasher tab's main territory — all the full-flash wizards live there." },
    { "bootloop_fastbootd_only", "Bootloader fastboot dead — only fastbootd (from recovery) is alive", "lk (bootloader) damaged/failed, while recovery can still start fastbootd for logical partitions.", "Flash the logical partitions (super etc.) via fastbootd and restore boot/vendor_boot from stock. The hard limit: if lk is what is damaged, fastbootd is NOT enough — the rest is BROM/auth territory.", "Generic MTK/Android; zero indexed P661N-specific cases", TARGET_FASTBOOT_WIZARD, "This app's super sender (SparseFlasher) does work from fastbootd — relevant to the first half of the exit route above." },
    { "recovery_only", "Only recovery is accessible", "The system cannot boot but recovery (stock/custom) is still alive — usually damaged data/system, bootloader intact.", "Wipe from recovery; or from fastboot: erase userdata → flash super (Global package) → fastboot -w. The V612 TWRP build can decrypt data to flash super.", "Partially proven on P661N (community recipe + Hovatek thread-49411)", TARGET_FASTBOOT_WIZARD, "Half of that recipe's fastboot steps are in the Flasher tab (flash super + erase userdata)." },
    { "red_state", "Red State — 'device has failed verification' / red warning, refuses to boot", "lk (bootloader) judges the boot as FAILED verification on that very boot — Red State is not a flag stored somewhere, but a conclusion redrawn every time the phone powers on from two ingredients: the lock status in the seccfg partition and the vbmeta verification result + partition contents. That is why there are TWO different classes with different cures: (1) the LOCK class — appears after a lock/relock while the partition contents no longer match; the enemy is the lock status itself. (2) the VBMETA class on a phone that is STILL UNLOCKED — vbmeta/partitions mismatched while the bootloader stays open.", "LOCK class: only two proven named routes — auth-based AMT (Infinix Note 30 5G X6711, MT6833, recovered via an AMT technician) and re-unlocking via force-fastboot Android Utility on a PC (one X6711 case, medium confidence — reporter's claim). A fastboot full flash CANNOT cure this class: fastboot refuses writes while locked, so the flash itself never runs. VBMETA class (still unlocked): a two-slot stock full flash + super + stock vbmeta makes sense by AVB mechanism and is what this app's wizards contain — BUT for the P661N there is not a single named case proving it; its status is strong theory, NOT proven. The DA (Download Agent) route: by mechanism there IS a candidate path — DA writes flash below lk, is not held back by lock status like fastboot, and PC tools (mtkclient/Penumbra) have seccfg write code to flip the lock status — but for the P661N/Transsion MT6833 that candidate has NEVER been proven in a single named case; its historical failure is precisely at the DA gate (SP Flash/mtkclient rejected by the device). An UNRESOLVED class is also real: the P661N case of Harold M. Serrano — Auth Bypass/SP Flash/Bypass Utility/MTKClient all failed, never recovered.", "Cross-verified in Research Wave 6 §3: only 4 named Transsion MT6833 cases, all self-reported on XDA without logs/video; ZERO recovered via a fastboot full flash. seccfg/DA mechanism: dissection of mtkclient source (seccfg.py) + Penumbra (Seccfg.md, protocol.rs) in this project's rea-cases", TARGET_NONE, "Honestly: this app does NOT promise a Red State cure. DA has indeed been proven accepted by this phone (passed DAA on firmware V660) — but this app's DA session is read-only BY DESIGN: DA write/format commands are deliberately disabled in its general command path, so the DA route above is NOT a feature of this app and nobody has ever tried it on a P661N. If your phone is still UNLOCKED, a stock full flash in the Flasher tool is the route that makes sense (strong theory, not yet proven on the P661N). If Red State appeared AFTER a lock/relock, the app cannot help — the only proven routes are AMT / re-unlock via PC. The app's real role for this class is PREVENTION: the gated Lock BL wizard prevents lock-class Red State from happening." },
    { "orange_state", "Orange State — 'bootloader unlocked' warning at power-on, but the phone still boots normally", "This is NOT a brick. Orange State is a normal, permanent marker while the bootloader is open (UBL).", "No exit needed — the phone is healthy. The warning only disappears if the bootloader is locked again, and locking without full stock is exactly what triggers post-lock Red State/bootloop.", "Proven on P661N (community)", TARGET_NONE, "Do not 'fix' it. The app shows this class purely as education so nobody treats a healthy phone." },
    { "dm_verity", "'Your device is corrupt' — dm-verity corruption", "Verity/vbmeta metadata does not match the partition contents (common after system modification or a partial flash), while lk is still intact, so fastboot is still there.", "Flash STOCK vbmeta with verity disabled: fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img. Success reports on other MT6833 devices also mention fastboot oem cdms. The limit: the P661N case that lost fastboot (Hovatek 46669) is stuck without a solution — that is already hard-brick class.", "Proven on MT6833; P661N cases split (those that still have fastboot were helped, those that do not are stuck)", TARGET_FASTBOOT_WIZARD, "Flashing vbmeta with the disable flags exactly as above is available in the Up FW wizard (vbmeta flags patched) and manual flashing in the Flasher tab." },
    { "bootloop_after_lock", "Bootloop AFTER locking the bootloader (flashing lock)", "When the lock was pressed, there was still a non-stock partition/slot (most often a leftover slot B or odm/odm_dlkm not yet stock). The locked bootloader rejects that image and re-unlocking is refused.", "Proven recovery: only auth-based AMT/service. Proven prevention: the community safe-lock protocol — stock on ALL slots + normal boot test + lock from slot A. The Alif case (P661N, AUP auto-lock): no public follow-up was found — the fate of his phone is unknown; do not trust free recovery claims for this class.", "Proven P661N incident; free solution NOT verified anywhere", TARGET_FASTBOOT_WIZARD, "What the app provides for this class is its PREVENTION: the gated Lock BL wizard in the Flasher tab (stock check on all slots + odm + boot test + slot A). For a unit already stuck in a post-lock bootloop, the app has no proven route yet." },
    { "dead_brom_only", "Completely dead — only detected as BROM (0x0003) over USB", "The preloader cannot run at all (damaged/erased/wrongly flashed), so the Boot ROM stops in USB listening mode. This is the definition of an MTK hard brick.", "Proven today: paid AMT (Transsion server auth). Free: NOTHING proven yet for the P661N — the 2025 Transsion DA pair is in hand, but whether it passes is decided by that unit's own SLA/DAA configuration.", "Proven for AMT; free route not yet proven (active research gate)", TARGET_BROM_TEST, "The app's contribution here: the Read-Only BROM Test reads this unit's SLA/DAA gate — the only way to know whether the DA door has a chance of opening, before paying for anything or trying anything." },
    { "dead_no_usb", "Completely dead — not detected over USB at all", "No USB stage powers on: suspects in order are battery/board, connector, storage path (UFS), or PMIC — hardware territory, not software.", "Technician: board inspection and, as the last resort proven on the P661N, UFS chip-off (Alifa Flasher — there is video evidence of a unit coming back to life). Paid service, needs physical tools & skill.", "Technician (chip-off proven on P661N); the app cannot reach this class", TARGET_NONE, "Honestly: the app can do nothing for this class — there is no phone to talk to. The proven route is the technician/chip-off above." },
    { "system_destroyed", "'System has been destroyed' (this exact text)", "Important note: the text 'System has been destroyed' is a XIAOMI term. Not a single P661N case with this exact text was found — on the P661N its equivalent appears as Red State / dm-verity corruption.", "Treat it as the Red State or dm-verity class in this list (pick the symptom closest to what your screen shows), not as a class of its own.", "Generic MTK — deliberately NOT mapped 1:1 to the P661N", TARGET_NONE, "The app does not invent an equivalent: read the two classes referenced above, then decide from your phone's actual display." },
    { "nvram_imei", "IMEI lost / baseband unknown (phone powers on normally)", "NVRAM/NVDATA partition damaged or erased (often after a careless format/flash). Documented P661N case: IMEI read as FFFFFFFFFFFFFFF.", "Restore the NVRAM/NVDATA backup OF THAT UNIT ITSELF (a backup from another unit is not valid & does not match); baseband unknown → flash stock (secro) first; rewrite only the unit's OWN ORIGINAL IMEI via Modem META/SN Writer. The P661N case recovered via Android Utility v168 + stock flash via UAT Pro (paid).", "Proven on P661N (Martview — paid route); restoring your own backup = the legitimate generic MTK route", TARGET_NONE, "This app does not write IMEIs and does not provide NVRAM restore — the only legitimate and safe thing stressed here is: your own unit's backup is the only correct restore source. Make that backup WHILE the unit is healthy." },
    { "frp", "FRP locked — asks for the old Google account after a reset", "Factory Reset Protection: after a reset, Android demands the Google account previously synced on that unit.", "Legitimate route: sign in with the OWNER'S OWN Google account, or official service with proof of ownership. Paid technician routes exist (TSM Tool Pro logs a P661N 'Removing frp lock [META-TRN]: OK'); 'free' FRP bypass claims for the P661N are unverified.", "Proven on P661N for the paid technician route; legitimate route = the owner's own account", TARGET_NONE, "This app does NOT build an FRP bypass — deliberately. Only the legitimate guidance above is shown." },
    { "dead_wrong_preloader", "Dead after WRONGLY flashing the preloader", "The flashed preloader is not for this board/version (or was interrupted midway), so the boot chain breaks before any stage can power on normally.", "Hovatek's repair ladder for this class is blocked by the same DA wall as an ordinary hard brick. The last resort PROVEN on the P661N: UFS chip-off by a technician (Alifa Flasher, video evidence of a unit coming back to life).", "Generic MTK + chip-off proven on P661N", TARGET_BROM_TEST, "If the unit is still briefly detected as BROM, the Read-Only BROM Test can read its gate — but the complete solution for this class, by the available evidence, is a technician/chip-off, not the app." },
};
#define BRICK_CLASSES_COUNT \
    ((int)(sizeof(BRICK_CLASSES) / sizeof(BRICK_CLASSES[0])))

/*
 * Seluruh kelas diagnosis berurutan seperti daftar gejala di UI,
 * masing-masing diikuti penjelasan yang di AIO tampil saat gejala
 * dipilih (cause / proven exit / evidence class / app note /
 * tombol lompat).
 */
void offline_brick_diagnosis_text(void)
{
    int i;
    log_line("Brick Diagnosis");
    for (i = 0; i < BRICK_CLASSES_COUNT; i++) {
        const BrickClass *bc = &BRICK_CLASSES[i];
        log_line("%s", bc->symptom);
        log_line("Most likely cause: %s", bc->cause);
        log_line("Proven way out: %s", bc->proven_exit);
        log_line("Evidence class: %s.", bc->source_class);
        log_line("%s", bc->app_note);
        switch (bc->app_target) {
        case TARGET_FASTBOOT_WIZARD:
            log_line("Open Flasher");
            break;
        case TARGET_BROM_TEST:
            log_line("Go to Read-Only Test");
            break;
        case TARGET_BROM_GUIDE:
            log_line("Open How to Enter BROM");
            break;
        default:
            break;
        }
    }
}

/* ================================================================== */
/* P661N Firmware Versions (FirmwareInfoLogic)                        */
/* ================================================================== */

typedef struct {
    const char *from;
    const char *to;
    const char *size_label;
} OtaStep;

static const OtaStep FIRMWARE_CHAIN[] = {
    { "V80", "V87", "423.8 MB" },
    { "V87", "V124", "1,479 MB" },
    { "V124", "V437", "326.8 MB" },
    { "V437", "V612", "582.6 MB" },
    { "V612", "V631", "88.5 MB" },
    { "V631", "V641", "99.6 MB" },
    { "V641", "V660", "99.9 MB (Aug 2025)" },
};
#define FIRMWARE_CHAIN_COUNT \
    ((int)(sizeof(FIRMWARE_CHAIN) / sizeof(FIRMWARE_CHAIN[0])))

static const char *const FIRMWARE_FINGERPRINT = "Itel/P661N-GL/itel-P661N:13/TP1A.220624.014/250723V660:user/release-keys";
static const char *const FIRMWARE_NOTE = "The official P661N-GL OTA chain ends at V660 — its last step is V641 -> V660 (incremental, recorded on the @TranssionUpdatesTracker channel, 4 Aug 2025). After V660 there is no recorded continuation of any kind: no \"from V660\" package, no V7xx series, no full OTA on the official channel (checked 27 Nov 2026). The stock full-flash (scatter) package remains the verifiable version source for recovery.";
static const char *const FIRMWARE_KERNEL_NOTE = "Important per-version difference: V124 = kernel 4.19 (recovery inside boot); V612 and above = kernel 5.10 (recovery in vendor_boot). Mismatching the package version with the phone's version is the most common cause of bricks — match them first.";

void offline_firmware_versions_text(void)
{
    int i;
    log_line("P661N Firmware Versions");
    log_line("Official P661N-GL OTA chain (checked 27 Nov 2026):");
    for (i = 0; i < FIRMWARE_CHAIN_COUNT; i++)
        log_line("%s → %s  •  %s", FIRMWARE_CHAIN[i].from,
                 FIRMWARE_CHAIN[i].to, FIRMWARE_CHAIN[i].size_label);
    log_line("Build fingerprint V660:");
    log_line("%s", FIRMWARE_FINGERPRINT);
    log_line("%s", FIRMWARE_NOTE);
    log_line("%s", FIRMWARE_KERNEL_NOTE);
}

/* ================================================================== */
/* How to Enter BROM (BromReadOnlyLogic.entryMethods)                 */
/* ================================================================== */

typedef struct {
    const char *title;
    const char *steps[3];
    int step_count;
    const char *evidence;
    int info_only;
} BromEntryMethod;

static const BromEntryMethod BROM_ENTRY_METHODS[] = {
    { "① Vol Down only while plugging in", { "Click Start Monitor.", "Power the target phone fully off.", "Hold Vol Down only, plug in the USB cable." }, 3, "Evidence: P661N owner reports (Hovatek) — what shows up is the preloader, not pure BROM. Not yet tested on the user's unit.", 1 },
    { "② Vol Up + Vol Down while plugging in (official boot key)", { "Click Start Monitor.", "Power the target phone fully off.", "Hold Vol Up + Vol Down, plug in the USB cable; release when detected." }, 3, "Evidence: official P661N boot key (ROMProvider, RepairMyMobile). OTG capture has failed twice on the user's unit.", 1 },
    { "③ Erase preloader — destructive, not provided", { "No steps — on purpose. This method damages the preloader partition so the Boot ROM falls into BROM; it is one-way, and P661N BROM still demands DA/auth. The app does not provide it." }, 1, "Evidence: mechanism confirmed (DeepWiki BROM + Hovatek Transsion); not proven on P661N.", 1 },
    { "④ Crash preloader alone — proven failed", { "An old mtkclient/AUP method to force BROM from the preloader. History only: the unit reloads the preloader, no 0x0003." }, 1, "Evidence: PROVEN FAILED on MT6833 Transsion patch 2023+ (Pova 5 Pro; XDA Note 30 5G).", 0 },
    { "⑤ Enter BROM (Test) via DA session — one-shot test", { "Start Monitor, connect the preloader 0x2000, keep the USB cable plugged in.", "Click 'Enter BROM (Test)': the app sends the stock DA1 (Stage 3a), BOOT_TO the stock DA2, reads 0x1001A080/0x1001A100/0x1001A108 via DA2, then writes 0xAD98 -> 0x1001A100, bit 0 -> 0x1001A108, 0 -> 0x1001A100, 0x444CFFFD -> 0x1001A080 (BOOT_MISC0). No button holding needed.", "Watch the log: PID 0x0003 = BROM; a DA2 rejection (0xC004000D) or preloader 0x2000 again = stop after one attempt, unplug, wait 10 seconds, restart the app, send the log." }, 3, "Not yet proven on a device. Register write from the preloader session is PROVEN REJECTED on the D-DNI unit (WRITE32 step 1, status 0x1001, 14 Dec 18:08); READ32 crash is PROVEN FAILED (back to preloader). This DA path uses the stock DA2's own register commands (found in its dispatch table) behind an empty stock whitelist, so rejection with nothing written is the expected outcome. Address + sequence confirmed from the preloader dump (file offset 0x359C4) and mtkclient reset_to_brom(). Volatile registers only: no flash write, no erase, no patched DA.", 0 },
    { "⑥ Dump preloader — read-only", { "Connect the preloader, click 'Dump Preloader'.", "The app reads RAM at 0x00200000 with the mtkclient header/pattern method.", "Send the .bin + SHA-256 + log for offline BOOT_MISC0 analysis." }, 3, "Read-only: no SEND_DA, no WRITE32, no reset. This is the cleanest way to find the real register address instead of guessing.", 0 },
    { "⑦ Probe BROM registers — read-only", { "Connect the preloader, click 'Read BROM Registers'.", "The app reads 0x1001A080, 0x1001A100, 0x1001A108, 0x10000818, 0x10007000/08 via READ32, and PMIC register 0x0A88 via cmd 0xC6 (read-only observation for the usbdl gate bit).", "Send the log. Register writes happen only via 'Enter BROM (Test)'." }, 3, "BOOT_MISC0=0x1001A080 confirmed from the preloader dump (not a guess); still read-only in this probe.", 0 },
};
#define BROM_ENTRY_METHODS_COUNT \
    ((int)(sizeof(BROM_ENTRY_METHODS) / sizeof(BROM_ENTRY_METHODS[0])))

void offline_how_to_enter_brom_text(void)
{
    int i, s;
    log_line("How to Enter BROM");
    for (i = 0; i < BROM_ENTRY_METHODS_COUNT; i++) {
        const BromEntryMethod *m = &BROM_ENTRY_METHODS[i];
        log_line("%s", m->title);
        for (s = 0; s < m->step_count; s++)
            log_line("• %s", m->steps[s]);
        log_line("%s", m->evidence);
    }
    log_line("The P661N test point has never been published — do not trust "
             "test point photos of other models.");
}
