/*
 * dapatch.c — port setia DaPatchLogic.kt (AIO v1.4.17 = v1.4.18)
 * untuk aplikasi Windows .exe AIO BROM PC.
 *
 * Yang diport:
 *  - dapatch_pair_extract()   = DaPatchLogic.verifyPair()
 *    (gerbang kontainer pasangan Kamakiri2; pin dari Kamakiri2Logic.kt)
 *  - dapatch_ladder_extract() = DaPatchLogic.prepareLadderPair()
 *    -> preparePatchedPair() (pasangan tangga Linecode dari
 *    MT6833_2.bin: DA2 ditambal anti-rollback, slot hash DA1 diikat
 *    ulang ke DA2 ter-patch)
 *  - Helper statis dari DaInspectorLogic.kt yang dipakai keduanya:
 *    parseContainer() + extractDa1() (extractDa2() dari
 *    DaPatchLogic sendiri).
 *
 * Semantik hasil (persis PatchedPair sumber):
 *  - *da1_out = DA1 utuh (pair: apa adanya; ladder: slot hash sudah
 *    diikat ulang), *da1_len = panjang region DA1, *da1_sig =
 *    sig_len region DA1 (PatchedPair.da1SigLen, untuk SEND_DA).
 *  - *da2_out = PatchedPair.da2PatchedNoSig: DA2 yang sig ekornya
 *    SUDAH dipotong (siap BOOT_TO), *da2_len = panjang tanpa sig,
 *    dan *da2_sig = 0 karena buffer hasil sudah tidak memuat sig —
 *    pemanggil JANGAN memotong sig lagi. (Sumber memang tidak
 *    membawa sig_len DA2 di PatchedPair; sig_len region asli hanya
 *    dipakai internal untuk memotong dan memeriksa pin.)
 *  - Sukses: buffer hasil malloc, pemanggil free(). Gagal: return 0,
 *    kedua buffer hasil = NULL, len/sig = 0, tidak ada buffer bocor.
 *    Alasan penolakan dicetak lewat log_line() dengan isi yang sama
 *    seperti daftar reasons / pesan penolakan di sumber Kotlin
 *    (di Kotlin daftar itu dikembalikan ke UI; di sini log adalah
 *    satu-satunya salurannya, urutannya dipertahankan).
 *
 * SHA-256 memakai sha256_hex() dari main.c (termasuk untuk digest
 * mode 2 pada ikatan hash: hasil hex di-decode kembali ke byte).
 * MD5/SHA-1 tidak disediakan main.c, padahal urutan calcDaHash
 * sumber mencobanya (mode 0, lalu 1, lalu 2); keduanya
 * diimplementasikan di bawah persis RFC 1321 / FIPS 180-1 supaya
 * urutan verifikasi tidak berubah.
 */
#include "aio.h"

#include <limits.h>
#include <stdlib.h>
#include <string.h>

/* ---- Konstanta DaPatchLogic.kt ---- */
#define ANTI_ROLLBACK_CONST 0xC0020053u
#define DA1_LOAD_ADDR 0x00200000u
#define DA2_LOAD_ADDR 0x40000000u
/* DaPatchLogic.EXPECTED_CONTAINER_SHA256 (spec §6, MT6833_2.bin). */
static const char EXPECTED_CONTAINER_SHA256[] =
    "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02";

/* ---- Pin Kamakiri2Logic.kt (dipakai verifyPair) ---- */
#define PAIR_SIZE 771152
static const char PAIR_SHA256[] =
    "ca053daf6c8bf899c2cc25d6b2c83b936d04605fd60381e12faae30048c2b208";
static const char PAIR_DA1_SHA256[] =
    "2e6406aa8586352111d4b14eec7bc1d071ba6eea65022a0cfd8a410aed99b25a";
#define PAIR_DA2_NOSIG_LENGTH 421724
static const char PAIR_DA2_NOSIG_SHA256[] =
    "c2d316853cc9ff1a4c3b31e85f42051946df3a564069293c27cd68536115f30c";
#define PAIR_DA2_SIG_LEN 256
#define PATCH_OFFSET 0x10A4C
static const uint8_t PATCH_BYTES[4] = {0x00, 0x20, 0x70, 0x47};
#define ANTI_ROLLBACK_OFF_1 0x9394
#define ANTI_ROLLBACK_OFF_2 0x48EBC

/* ------------------------------------------------------------------ */
/* Util byte (DaInspectorLogic: u16le/u32le/startsWith)                */
/* ------------------------------------------------------------------ */

static int u16le(const uint8_t *b, int off)
{
    return (int)b[off] | ((int)b[off + 1] << 8);
}

static uint32_t u32le(const uint8_t *b, int off)
{
    return (uint32_t)b[off] | ((uint32_t)b[off + 1] << 8) |
           ((uint32_t)b[off + 2] << 16) | ((uint32_t)b[off + 3] << 24);
}

/* Long.toInt() Kotlin: potong 32 bit, tafsir bertanda. */
static int to_int32(uint32_t v)
{
    if (v >= 0x80000000u) return (int)((int64_t)v - 0x100000000LL);
    return (int)v;
}

static int starts_with(const uint8_t *b, int len, int off,
                       const uint8_t *magic, int magic_len)
{
    int i;
    if (len < off + magic_len) return 0;
    for (i = 0; i < magic_len; i++) {
        if (b[off + i] != magic[i]) return 0;
    }
    return 1;
}

/* DaPatchLogic.indexOf: kemunculan pertama, -1 bila tidak ada. */
static int index_of_bytes(const uint8_t *haystack, int haystack_len,
                          const uint8_t *needle, int needle_len)
{
    int i, j, last;
    if (needle_len <= 0 || haystack_len < needle_len) return -1;
    last = haystack_len - needle_len;
    for (i = 0; i <= last; i++) {
        int match = 1;
        for (j = 0; j < needle_len; j++) {
            if (haystack[i + j] != needle[j]) { match = 0; break; }
        }
        if (match) return i;
    }
    return -1;
}

static uint8_t *dup_bytes(const uint8_t *src, int len)
{
    uint8_t *out = (uint8_t *)malloc(len > 0 ? (size_t)len : 1);
    if (out == NULL) return NULL;
    if (len > 0) memcpy(out, src, (size_t)len);
    return out;
}

/* ------------------------------------------------------------------ */
/* MD5 (RFC 1321) + SHA-1 (FIPS 180-1): mode 0/1 calcDaHash sumber.   */
/* ------------------------------------------------------------------ */

static uint32_t rotl32(uint32_t x, int n)
{
    return (x << n) | (x >> (32 - n));
}

static void md5_digest(const uint8_t *data, size_t len, uint8_t out[16])
{
    static const uint32_t k[64] = {
        0xd76aa478u, 0xe8c7b756u, 0x242070dbu, 0xc1bdceeeu,
        0xf57c0fafu, 0x4787c62au, 0xa8304613u, 0xfd469501u,
        0x698098d8u, 0x8b44f7afu, 0xffff5bb1u, 0x895cd7beu,
        0x6b901122u, 0xfd987193u, 0xa679438eu, 0x49b40821u,
        0xf61e2562u, 0xc040b340u, 0x265e5a51u, 0xe9b6c7aau,
        0xd62f105du, 0x02441453u, 0xd8a1e681u, 0xe7d3fbc8u,
        0x21e1cde6u, 0xc33707d6u, 0xf4d50d87u, 0x455a14edu,
        0xa9e3e905u, 0xfcefa3f8u, 0x676f02d9u, 0x8d2a4c8au,
        0xfffa3942u, 0x8771f681u, 0x6d9d6122u, 0xfde5380cu,
        0xa4beea44u, 0x4bdecfa9u, 0xf6bb4b60u, 0xbebfbc70u,
        0x289b7ec6u, 0xeaa127fau, 0xd4ef3085u, 0x04881d05u,
        0xd9d4d039u, 0xe6db99e5u, 0x1fa27cf8u, 0xc4ac5665u,
        0xf4292244u, 0x432aff97u, 0xab9423a7u, 0xfc93a039u,
        0x655b59c3u, 0x8f0ccc92u, 0xffeff47du, 0x85845dd1u,
        0x6fa87e4fu, 0xfe2ce6e0u, 0xa3014314u, 0x4e0811a1u,
        0xf7537e82u, 0xbd3af235u, 0x2ad7d2bbu, 0xeb86d391u
    };
    static const int s[64] = {
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21
    };
    uint32_t a0 = 0x67452301u, b0 = 0xefcdab89u;
    uint32_t c0 = 0x98badcfeu, d0 = 0x10325476u;
    uint64_t bit_len = (uint64_t)len * 8u;
    size_t total = ((len + 9 + 63) / 64) * 64;
    size_t off;
    int i;

    for (off = 0; off < total; off += 64) {
        uint32_t w[16];
        uint32_t a = a0, b = b0, c = c0, d = d0;
        for (i = 0; i < 16; i++) {
            uint32_t v = 0;
            int j;
            for (j = 0; j < 4; j++) {
                size_t p = off + (size_t)i * 4 + (size_t)j;
                uint8_t byte;
                if (p < len) byte = data[p];
                else if (p == len) byte = 0x80;
                else if (p >= total - 8)
                    byte = (uint8_t)(bit_len >> (8 * (p - (total - 8))));
                else byte = 0;
                v |= (uint32_t)byte << (8 * j);
            }
            w[i] = v;
        }
        for (i = 0; i < 64; i++) {
            uint32_t f;
            int g;
            if (i < 16)      { f = (b & c) | (~b & d);          g = i; }
            else if (i < 32) { f = (d & b) | (~d & c);          g = (5 * i + 1) % 16; }
            else if (i < 48) { f = b ^ c ^ d;                   g = (3 * i + 5) % 16; }
            else             { f = c ^ (b | ~d);                g = (7 * i) % 16; }
            f = f + a + k[i] + w[g];
            a = d; d = c; c = b;
            b = b + rotl32(f, s[i]);
        }
        a0 += a; b0 += b; c0 += c; d0 += d;
    }
    {
        uint32_t h[4];
        h[0] = a0; h[1] = b0; h[2] = c0; h[3] = d0;
        for (i = 0; i < 4; i++) {
            out[i * 4]     = (uint8_t)(h[i] & 0xFFu);
            out[i * 4 + 1] = (uint8_t)((h[i] >> 8) & 0xFFu);
            out[i * 4 + 2] = (uint8_t)((h[i] >> 16) & 0xFFu);
            out[i * 4 + 3] = (uint8_t)((h[i] >> 24) & 0xFFu);
        }
    }
}

static void sha1_digest(const uint8_t *data, size_t len, uint8_t out[20])
{
    uint32_t h[5];
    uint64_t bit_len = (uint64_t)len * 8u;
    size_t total = ((len + 9 + 63) / 64) * 64;
    size_t off;
    int i;

    h[0] = 0x67452301u; h[1] = 0xEFCDAB89u; h[2] = 0x98BADCFEu;
    h[3] = 0x10325476u; h[4] = 0xC3D2E1F0u;

    for (off = 0; off < total; off += 64) {
        uint32_t w[80];
        uint32_t a, b, c, d, e;
        for (i = 0; i < 16; i++) {
            uint32_t v = 0;
            int j;
            for (j = 0; j < 4; j++) {
                size_t p = off + (size_t)i * 4 + (size_t)j;
                uint8_t byte;
                if (p < len) byte = data[p];
                else if (p == len) byte = 0x80;
                else if (p >= total - 8)
                    byte = (uint8_t)(bit_len >> (8 * (7 - (p - (total - 8)))));
                else byte = 0;
                v = (v << 8) | (uint32_t)byte;
            }
            w[i] = v;
        }
        for (i = 16; i < 80; i++)
            w[i] = rotl32(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);
        a = h[0]; b = h[1]; c = h[2]; d = h[3]; e = h[4];
        for (i = 0; i < 80; i++) {
            uint32_t f, kk, tmp;
            if (i < 20)      { f = (b & c) | (~b & d);          kk = 0x5A827999u; }
            else if (i < 40) { f = b ^ c ^ d;                   kk = 0x6ED9EBA1u; }
            else if (i < 60) { f = (b & c) | (b & d) | (c & d); kk = 0x8F1BBCDCu; }
            else             { f = b ^ c ^ d;                   kk = 0xCA62C1D6u; }
            tmp = rotl32(a, 5) + f + e + kk + w[i];
            e = d; d = c; c = rotl32(b, 30); b = a; a = tmp;
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e;
    }
    for (i = 0; i < 5; i++) {
        out[i * 4]     = (uint8_t)((h[i] >> 24) & 0xFFu);
        out[i * 4 + 1] = (uint8_t)((h[i] >> 16) & 0xFFu);
        out[i * 4 + 2] = (uint8_t)((h[i] >> 8) & 0xFFu);
        out[i * 4 + 3] = (uint8_t)(h[i] & 0xFFu);
    }
}

/* DaPatchLogic.digestSize: 0=MD5, 1=SHA1, selain itu SHA256. */
static int digest_size(int mode)
{
    if (mode == 0) return 16;
    if (mode == 1) return 20;
    return 32;
}

static int hex_val(char ch)
{
    if (ch >= '0' && ch <= '9') return ch - '0';
    if (ch >= 'a' && ch <= 'f') return ch - 'a' + 10;
    if (ch >= 'A' && ch <= 'F') return ch - 'A' + 10;
    return -1;
}

/*
 * DaPatchLogic.digest(mode, data, length): digest atas
 * data.copyOf(length) — terpotong bila length < ukuran data,
 * terisi nol di ekor bila length > ukuran data. Return 0 hanya
 * bila alokasi salinan padding gagal (di Kotlin: OutOfMemory).
 */
static int digest_bytes(int mode, const uint8_t *data, int data_len,
                        int input_len, uint8_t out[32], int *out_len)
{
    static const uint8_t empty = 0;
    const uint8_t *src = data;
    uint8_t *padded = NULL;

    if (input_len < 0) return 0;
    if (src == NULL) { src = &empty; data_len = 0; }
    if (input_len > data_len) {
        padded = (uint8_t *)calloc(1, (size_t)input_len);
        if (padded == NULL) return 0;
        if (data_len > 0) memcpy(padded, src, (size_t)data_len);
        src = padded;
    }
    *out_len = digest_size(mode);
    if (mode == 0) {
        md5_digest(src, (size_t)input_len, out);
    } else if (mode == 1) {
        sha1_digest(src, (size_t)input_len, out);
    } else {
        char hex[65];
        int i;
        sha256_hex(src, (size_t)input_len, hex);
        for (i = 0; i < 32; i++) {
            int hi = hex_val(hex[i * 2]);
            int lo = hex_val(hex[i * 2 + 1]);
            if (hi < 0 || lo < 0) { free(padded); return 0; }
            out[i] = (uint8_t)((hi << 4) | lo);
        }
    }
    free(padded);
    return 1;
}

/* ------------------------------------------------------------------ */
/* Parser kontainer (DaInspectorLogic.parseContainer)                  */
/* ------------------------------------------------------------------ */

typedef struct {
    uint32_t offset;
    uint32_t length;
    uint32_t addr;
    uint32_t sig_len;
} DaRegion;

typedef struct {
    int hw_code;
    int hw_sub_code;
    int region_count;
    DaRegion regions[8];
} DaEntry;

typedef struct {
    int hw_code;
    DaRegion region;
    const uint8_t *bytes; /* menunjuk ke dalam kontainer */
    int len;
} DaExtraction;

/*
 * parseContainer: (versi, nama, entri) atau null. Versi dan nama
 * tidak dipakai extractDa1/extractDa2/verifyPair (sumber membuang
 * keduanya), jadi di sini hanya entri + berhasil/gagal yang
 * dikembalikan; validasi strukturnya persis sumber.
 */
static int parse_container(const uint8_t *sample, int len,
                           DaEntry *entries, int *entry_count)
{
    int soc_count, legacy, entry_size, i, count;

    *entry_count = 0;
    if (len < 0x6C + 0xD8) return 0;
    soc_count = to_int32(u32le(sample, 0x68));
    if (soc_count <= 0 || soc_count > 64) return 0;
    legacy = len >= 0x6C + 0xD8 + 2 &&
             sample[0x6C + 0xD8] == 0xDA && sample[0x6C + 0xD8 + 1] == 0xDA;
    entry_size = legacy ? 0xD8 : 0xDC;
    count = 0;
    for (i = 0; i < soc_count; i++) {
        int off = 0x6C + i * entry_size;
        int region_count, r, ro;
        DaEntry *entry;
        if (off + entry_size > len) break;
        if (u16le(sample, off) != 0xDADA) break;
        entry = &entries[count];
        entry->hw_code = u16le(sample, off + 2);
        entry->hw_sub_code = u16le(sample, off + 4);
        region_count = u16le(sample, off + 0x12);
        entry->region_count = 0;
        ro = off + 0x14;
        for (r = 0; r < region_count && r < 8; r++) {
            DaRegion *region;
            if (ro + 20 > len) break;
            region = &entry->regions[entry->region_count++];
            region->offset = u32le(sample, ro);
            region->length = u32le(sample, ro + 4);
            region->addr = u32le(sample, ro + 8);
            region->sig_len = u32le(sample, ro + 16);
            ro += 20;
        }
        count++;
    }
    if (count == 0) return 0;
    *entry_count = count;
    return 1;
}

/* Cek batas region yang sama di extractDa1/extractDa2 sumber. */
static int region_bytes_ok(const DaRegion *region, int container_len)
{
    if (region->length == 0 || region->length > (uint32_t)INT_MAX) return 0;
    if ((uint64_t)region->offset + (uint64_t)region->length >
        (uint64_t)container_len)
        return 0;
    return 1;
}

/* DaInspectorLogic.extractDa1 (alamat muat bawaan 0x00200000). */
static int extract_da1(const uint8_t *container, int len, DaExtraction *out)
{
    static const uint8_t magic[] = "MTK_DOWNLOAD_AGENT";
    DaEntry entries[64];
    int entry_count, i, r;

    if (!starts_with(container, len, 0, magic, (int)sizeof(magic) - 1))
        return 0;
    if (!parse_container(container, len, entries, &entry_count)) return 0;
    for (i = 0; i < entry_count; i++) {
        for (r = 0; r < entries[i].region_count; r++) {
            const DaRegion *region = &entries[i].regions[r];
            if (region->addr != DA1_LOAD_ADDR) continue;
            if (!region_bytes_ok(region, len)) return 0;
            out->hw_code = entries[i].hw_code;
            out->region = *region;
            out->bytes = container + region->offset;
            out->len = (int)region->length;
            return 1;
        }
    }
    return 0;
}

/*
 * DaPatchLogic.extractDa2: region beralamat muat 0x40000000 pada
 * entri yang punya DA1 (0x200000). Perhatian: startsWithMagic()
 * sumber HANYA memeriksa ukuran minimal header, bukan magic —
 * dipertahankan apa adanya.
 */
static int extract_da2(const uint8_t *container, int len, DaExtraction *out)
{
    DaEntry entries[64];
    int entry_count, i, r;

    if (len < 0x6C + 0xD8) return 0;
    if (!parse_container(container, len, entries, &entry_count)) return 0;
    for (i = 0; i < entry_count; i++) {
        int has_da1 = 0;
        for (r = 0; r < entries[i].region_count; r++) {
            if (entries[i].regions[r].addr == DA1_LOAD_ADDR) has_da1 = 1;
        }
        if (!has_da1) continue;
        for (r = 0; r < entries[i].region_count; r++) {
            const DaRegion *region = &entries[i].regions[r];
            if (region->addr != DA2_LOAD_ADDR) continue;
            if (!region_bytes_ok(region, len)) return 0;
            out->hw_code = entries[i].hw_code;
            out->region = *region;
            out->bytes = container + region->offset;
            out->len = (int)region->length;
            return 1;
        }
    }
    return 0;
}

/* ------------------------------------------------------------------ */
/* Ikat hash DA1 <-> DA2 (computeHashBinding/calcDaHash/verifyBinding) */
/* ------------------------------------------------------------------ */

typedef struct {
    int pos;
    int mode;
    int hash_len_input;
} HashBinding;

/* calcDaHash: cari digest DA2 (sepanjang input_len) di DA1, mode 0..2. */
static int calc_da_hash(const uint8_t *da1, int da1_len,
                        const uint8_t *da2, int da2_len, int input_len,
                        int *mode_out, int *idx_out)
{
    int mode;
    for (mode = 0; mode <= 2; mode++) {
        uint8_t d[32];
        int d_len, idx;
        if (!digest_bytes(mode, da2, da2_len, input_len, d, &d_len))
            return 0;
        idx = index_of_bytes(da1, da1_len, d, d_len);
        if (idx >= 0) {
            *mode_out = mode;
            *idx_out = idx;
            return 1;
        }
    }
    return 0;
}

static int compute_hash_binding(const uint8_t *da1, int da1_len,
                                const uint8_t *da2, int da2_len,
                                int da2_sig_len, HashBinding *out)
{
    int truncated = da2_len - da2_sig_len;
    int mode, idx;

    if (truncated < 0) truncated = 0;
    if (truncated > da2_len) truncated = da2_len;

    if (calc_da_hash(da1, da1_len, da2, da2_len, truncated, &mode, &idx)) {
        out->pos = idx;
        out->mode = mode;
        out->hash_len_input = truncated;
        return 1;
    }
    if (truncated != da2_len &&
        calc_da_hash(da1, da1_len, da2, da2_len, da2_len, &mode, &idx)) {
        out->pos = idx;
        out->mode = mode;
        out->hash_len_input = da2_len;
        return 1;
    }
    /* find_da_hash_v5 */
    {
        static const uint8_t marker[] = "MMU MAP: VA";
        int idx1 = index_of_bytes(da1, da1_len, marker,
                                  (int)sizeof(marker) - 1);
        if (idx1 >= 0x30) {
            int last_four_zero =
                da1[idx1 - 4] == 0 && da1[idx1 - 3] == 0 &&
                da1[idx1 - 2] == 0 && da1[idx1 - 1] == 0;
            if (last_four_zero) {
                out->pos = idx1 - 0x30;
                out->mode = 2;
            } else {
                out->pos = idx1 - 0x14;
                out->mode = 1;
            }
            out->hash_len_input = truncated;
            return 1;
        }
    }
    return 0;
}

static int verify_binding(const uint8_t *da1, int da1_len,
                          const uint8_t *da2, int da2_len,
                          const HashBinding *binding)
{
    uint8_t d[32];
    int d_len, i;
    if (!digest_bytes(binding->mode, da2, da2_len,
                      binding->hash_len_input, d, &d_len))
        return 0;
    if (binding->pos < 0 || binding->pos + d_len > da1_len) return 0;
    for (i = 0; i < d_len; i++) {
        if (da1[binding->pos + i] != d[i]) return 0;
    }
    return 1;
}

/* ------------------------------------------------------------------ */
/* Patch anti-rollback (patchAntiRollbackAll)                          */
/* ------------------------------------------------------------------ */

/*
 * Timpa SEMUA kemunculan konstanta LE 0xC0020053 dengan 0
 * (findAllOccurrences sumber: sesudah cocok, langkah maju
 * sepanjang pola). Mengembalikan salinan malloc + jumlah ditambal.
 */
static uint8_t *patch_anti_rollback_all(const uint8_t *da2, int da2_len,
                                        int *patched_count)
{
    uint8_t pattern[4];
    uint8_t *out;
    int i, last, count;

    pattern[0] = (uint8_t)(ANTI_ROLLBACK_CONST & 0xFFu);
    pattern[1] = (uint8_t)((ANTI_ROLLBACK_CONST >> 8) & 0xFFu);
    pattern[2] = (uint8_t)((ANTI_ROLLBACK_CONST >> 16) & 0xFFu);
    pattern[3] = (uint8_t)((ANTI_ROLLBACK_CONST >> 24) & 0xFFu);

    out = dup_bytes(da2, da2_len);
    *patched_count = 0;
    if (out == NULL) return NULL;
    if (da2_len < 4) return out;
    count = 0;
    last = da2_len - 4;
    i = 0;
    while (i <= last) {
        if (memcmp(da2 + i, pattern, 4) == 0) {
            memset(out + i, 0, 4);
            count++;
            i += 4;
        } else {
            i++;
        }
    }
    *patched_count = count;
    return out;
}

/* ------------------------------------------------------------------ */
/* Pasangan ter-patch utuh (preparePatchedPair)                        */
/* ------------------------------------------------------------------ */

/*
 * Susun (DA1 ter-ikat, DA2 ter-patch tanpa sig) dari kontainer.
 * Return 0 bila struktur/hash tidak ketemu. Buffer hasil malloc.
 * Field PatchedPair lain (da2Addr, antiRollbackPatched, hashMode,
 * hashPos) tidak dibawa API C ini; nilainya tetap dihitung persis
 * sumber selama penyusunan.
 */
static int prepare_patched_pair(const uint8_t *container, int len,
                                uint8_t **da1_out, int *da1_len,
                                int *da1_sig,
                                uint8_t **da2_out, int *da2_len)
{
    DaExtraction da1_ext, da2_ext;
    HashBinding binding;
    uint8_t *da2_patched_full, *da2_nosig, *da1_patched;
    uint8_t new_hash[32];
    int da2_sig_len, da2_nosig_len, patched_count, new_hash_len;

    if (!extract_da1(container, len, &da1_ext)) return 0;
    if (!extract_da2(container, len, &da2_ext)) return 0;
    da2_sig_len = to_int32(da2_ext.region.sig_len);
    if (!compute_hash_binding(da1_ext.bytes, da1_ext.len,
                              da2_ext.bytes, da2_ext.len,
                              da2_sig_len, &binding))
        return 0;

    da2_patched_full = patch_anti_rollback_all(da2_ext.bytes, da2_ext.len,
                                               &patched_count);
    if (da2_patched_full == NULL) return 0;
    (void)patched_count;

    da2_nosig_len = da2_ext.len - da2_sig_len;
    if (da2_nosig_len < 0) da2_nosig_len = 0;
    if (da2_nosig_len > da2_ext.len) da2_nosig_len = da2_ext.len;
    da2_nosig = dup_bytes(da2_patched_full, da2_nosig_len);
    free(da2_patched_full);
    if (da2_nosig == NULL) return 0;

    /*
     * Hash dihitung atas DA2 ter-patch sepanjang hashLenInput
     * relatif ke DA2 ASLI; untuk mode hash atas DA2 utuh
     * (hashLenInput == da2.size) data sig sudah tidak ada — kasus
     * itu dinyatakan gagal daripada mengikat hash yang salah.
     */
    if (binding.hash_len_input > da2_nosig_len) {
        free(da2_nosig);
        return 0;
    }
    if (!digest_bytes(binding.mode, da2_nosig, da2_nosig_len,
                      binding.hash_len_input, new_hash, &new_hash_len)) {
        free(da2_nosig);
        return 0;
    }
    if (binding.pos < 0 || binding.pos + new_hash_len > da1_ext.len) {
        free(da2_nosig);
        return 0;
    }
    da1_patched = dup_bytes(da1_ext.bytes, da1_ext.len);
    if (da1_patched == NULL) {
        free(da2_nosig);
        return 0;
    }
    memcpy(da1_patched + binding.pos, new_hash, (size_t)new_hash_len);

    *da1_out = da1_patched;
    *da1_len = da1_ext.len;
    *da1_sig = to_int32(da1_ext.region.sig_len);
    *da2_out = da2_nosig;
    *da2_len = da2_nosig_len;
    return 1;
}

/* ------------------------------------------------------------------ */
/* API publik                                                          */
/* ------------------------------------------------------------------ */

static int init_outputs(uint8_t **da1_out, int *da1_len, int *da1_sig,
                        uint8_t **da2_out, int *da2_len, int *da2_sig)
{
    if (da1_out == NULL || da1_len == NULL || da1_sig == NULL ||
        da2_out == NULL || da2_len == NULL || da2_sig == NULL)
        return 0;
    *da1_out = NULL;
    *da1_len = 0;
    *da1_sig = 0;
    *da2_out = NULL;
    *da2_len = 0;
    *da2_sig = 0;
    return 1;
}

/* Kontainer NULL/panjang negatif tidak ada di Kotlin; perlakukan
 * sebagai kontainer kosong supaya pin menolaknya dengan alasan
 * yang sama seperti file kosong. */
static const uint8_t *normalize_container(const uint8_t *container, int *len)
{
    static const uint8_t empty = 0;
    if (container == NULL || *len < 0) {
        *len = 0;
        return &empty;
    }
    return container;
}

/*
 * dapatch_pair_extract = DaPatchLogic.verifyPair().
 *
 * Kontainer pasangan SUDAH ter-patch di luar aplikasi; fungsi ini
 * TIDAK menambal ulang — hanya membuktikan identitas dan geometri:
 *  1. ukuran + SHA-256 kontainer == pin,
 *  2. header AllInOne terparse,
 *  3. region DA1 == DA1-spliced (SHA-256),
 *  4. region DA2 dipotong sig == DA2-patched-nosig (panjang/SHA-256),
 *  5. 4 byte di DA2 offset 0x10A4C == 00 20 70 47,
 *  6. dua konstanta anti-rollback == 0,
 *  7. verifyBinding DA1<->DA2 == true.
 * Setiap kegagalan dicatat sebagai alasan bernama (log_line),
 * persis urutan dan isi daftar reasons sumber.
 */
int dapatch_pair_extract(const uint8_t *container, int len,
                         uint8_t **da1_out, int *da1_len, int *da1_sig,
                         uint8_t **da2_out, int *da2_len, int *da2_sig)
{
    DaEntry entries[64];
    DaExtraction da1_ext, da2_ext;
    HashBinding binding;
    uint8_t *nosig = NULL;
    char container_sha[65], da1_sha[65], nosig_sha[65];
    int entry_count, reasons = 0;
    int have_da1, have_da2, sig_len, nosig_len = 0, have_binding;

    if (!init_outputs(da1_out, da1_len, da1_sig,
                      da2_out, da2_len, da2_sig))
        return 0;
    container = normalize_container(container, &len);

    sha256_hex(container, (size_t)len, container_sha);
    if (len != PAIR_SIZE) {
        log_line("Container size %d bytes, not %d bytes.", len, PAIR_SIZE);
        reasons++;
    }
    if (strcmp(container_sha, PAIR_SHA256) != 0) {
        log_line("Container SHA-256 %s is not the pin %s.",
                 container_sha, PAIR_SHA256);
        reasons++;
    }
    if (!parse_container(container, len, entries, &entry_count)) {
        log_line("MTK_DOWNLOAD_AGENT header did not parse "
                 "\xe2\x80\x94 not an AllInOne container.");
        return 0;
    }

    have_da1 = extract_da1(container, len, &da1_ext);
    if (!have_da1) {
        log_line("DA1 region (addr 0x200000) not found in the container.");
        reasons++;
    }
    have_da2 = extract_da2(container, len, &da2_ext);
    if (!have_da2) {
        log_line("DA2 region (addr 0x40000000) not found in the container.");
        reasons++;
    }
    if (!have_da1 || !have_da2) return 0;

    sha256_hex(da1_ext.bytes, (size_t)da1_ext.len, da1_sha);
    if (strcmp(da1_sha, PAIR_DA1_SHA256) != 0) {
        log_line("DA1 region SHA-256 %s is not the pin %s.",
                 da1_sha, PAIR_DA1_SHA256);
        reasons++;
    }
    sig_len = to_int32(da2_ext.region.sig_len);
    if (sig_len != PAIR_DA2_SIG_LEN) {
        log_line("DA2 sig_len %d bytes, not %d bytes.",
                 sig_len, PAIR_DA2_SIG_LEN);
        reasons++;
    }
    if (sig_len >= 0 && sig_len <= da2_ext.len) {
        nosig_len = da2_ext.len - sig_len;
        nosig = dup_bytes(da2_ext.bytes, nosig_len);
        if (nosig == NULL) {
            log_line("Out of memory copying the DA2 region.");
            return 0;
        }
    }
    nosig_sha[0] = '\0';
    if (nosig != NULL) sha256_hex(nosig, (size_t)nosig_len, nosig_sha);
    if (nosig == NULL || nosig_len != PAIR_DA2_NOSIG_LENGTH) {
        log_line("DA2 length without sig %d bytes, not %d bytes.",
                 nosig != NULL ? nosig_len : 0, PAIR_DA2_NOSIG_LENGTH);
        reasons++;
    } else if (strcmp(nosig_sha, PAIR_DA2_NOSIG_SHA256) != 0) {
        log_line("DA2-patched-nosig SHA-256 %s is not the pin %s.",
                 nosig_sha, PAIR_DA2_NOSIG_SHA256);
        reasons++;
    }

    /* Kamakiri2Logic.patchMarkerIn + patchBytesHex + isPatchMarker. */
    {
        const uint8_t *marker = NULL;
        char marker_hex[32]; /* "XX XX XX XX" atau "could not be read" */
        if (nosig != NULL && PATCH_OFFSET + 4 <= nosig_len)
            marker = nosig + PATCH_OFFSET;
        if (marker != NULL) {
            static const char hexd[] = "0123456789ABCDEF";
            int i;
            for (i = 0; i < 4; i++) {
                marker_hex[i * 3] = hexd[(marker[i] >> 4) & 0xF];
                marker_hex[i * 3 + 1] = hexd[marker[i] & 0xF];
                marker_hex[i * 3 + 2] = (i < 3) ? ' ' : '\0';
            }
        } else {
            strcpy(marker_hex, "could not be read");
        }
        if (marker == NULL || memcmp(marker, PATCH_BYTES, 4) != 0) {
            log_line("Patch marker in DA2 at 0x10A4C = %s, "
                     "must be 00 20 70 47.", marker_hex);
            reasons++;
        }
    }

    {
        int anti_rollback_zeroed =
            nosig != NULL &&
            nosig_len > ANTI_ROLLBACK_OFF_2 + 4 &&
            nosig[ANTI_ROLLBACK_OFF_1] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_1 + 1] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_1 + 2] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_1 + 3] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_2] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_2 + 1] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_2 + 2] == 0 &&
            nosig[ANTI_ROLLBACK_OFF_2 + 3] == 0;
        if (!anti_rollback_zeroed) {
            log_line("Anti-rollback constants in DA2 "
                     "(0x9394 / 0x48EBC) are not zero yet.");
            reasons++;
        }
    }

    have_binding = compute_hash_binding(da1_ext.bytes, da1_ext.len,
                                        da2_ext.bytes, da2_ext.len,
                                        sig_len, &binding);
    if (!have_binding ||
        !verify_binding(da1_ext.bytes, da1_ext.len,
                        da2_ext.bytes, da2_ext.len, &binding)) {
        log_line("DA1<->DA2 hash binding not verified "
                 "(verifyBinding failed).");
        reasons++;
    }

    if (reasons != 0 || !have_binding || nosig == NULL) {
        free(nosig);
        return 0;
    }

    *da1_out = dup_bytes(da1_ext.bytes, da1_ext.len);
    if (*da1_out == NULL) {
        log_line("Out of memory copying the DA1 region.");
        free(nosig);
        return 0;
    }
    *da1_len = da1_ext.len;
    *da1_sig = to_int32(da1_ext.region.sig_len);
    *da2_out = nosig; /* da2PatchedNoSig: sig sudah dipotong */
    *da2_len = nosig_len;
    *da2_sig = 0;
    return 1;
}

/*
 * dapatch_ladder_extract = DaPatchLogic.prepareLadderPair().
 *
 * Gerbang pasangan tangga: SHA-256 kontainer diverifikasi ke pin
 * spec §6 DULU; hanya bila cocok pasangan disusun via
 * preparePatchedPair(). Penolakan hash dicetak persis
 * ladderHashRejectionMessage() sumber.
 */
int dapatch_ladder_extract(const uint8_t *container, int len,
                           uint8_t **da1_out, int *da1_len, int *da1_sig,
                           uint8_t **da2_out, int *da2_len, int *da2_sig)
{
    char actual_sha[65];

    if (!init_outputs(da1_out, da1_len, da1_sig,
                      da2_out, da2_len, da2_sig))
        return 0;
    container = normalize_container(container, &len);

    sha256_hex(container, (size_t)len, actual_sha);
    if (strcmp(actual_sha, EXPECTED_CONTAINER_SHA256) != 0) {
        log_line("DA file REJECTED for the Linecode ladder. "
                 "This file's SHA-256: %s. "
                 "Required by spec \xc2\xa7" "6: MT6833_2.bin with "
                 "SHA-256 %s. "
                 "The patched pair is NOT built from this file and "
                 "Stage 3b cannot run from this file "
                 "\xe2\x80\x94 select the verified MT6833_2.bin. "
                 "(Classic Send DA outside the ladder is unaffected.)",
                 actual_sha, EXPECTED_CONTAINER_SHA256);
        return 0;
    }
    if (!prepare_patched_pair(container, len, da1_out, da1_len, da1_sig,
                              da2_out, da2_len)) {
        /* LadderPairResult.StructureInvalid: hash cocok tetapi
         * struktur/hash internal tidak bisa disusun. */
        log_line("DA container hash matches spec \xc2\xa7" "6, but the "
                 "patched pair could not be assembled "
                 "(structure/hash invalid).");
        *da1_out = NULL;
        *da1_len = 0;
        *da1_sig = 0;
        *da2_out = NULL;
        *da2_len = 0;
        *da2_sig = 0;
        return 0;
    }
    *da2_sig = 0; /* da2PatchedNoSig: sig sudah dipotong */
    return 1;
}

/*
 * dapatch_stock_da2: DA2 STOK apa adanya (region beralamat muat
 * 0x40000000, sig ekor dipotong), TANPA patch apa pun.
 *
 * Dipakai jalur "Enter BROM via DA session": DA1 stok memverifikasi
 * digest DA2 terhadap slot tertanamnya sebelum lompat (terbaca di
 * handler BOOT_TO DA1: hitung hash atas data yang diterima, banding
 * byte per byte dengan 0x0023B740, mismatch -> 0xC0070004). Karena
 * itu hanya DA2 stok persis yang bisa di-BOOT_TO dari DA1 stok yang
 * lolos DAA dari sesi preloader. Buffer hasil malloc; pemanggil
 * free(). Gagal parsing -> NULL/0.
 */
int dapatch_stock_da2(const uint8_t *container, int len,
                      uint8_t **da2_out, int *da2_len)
{
    DaExtraction da2_ext;
    int sig_len, nosig_len;

    if (da2_out == NULL || da2_len == NULL) return 0;
    *da2_out = NULL;
    *da2_len = 0;
    container = normalize_container(container, &len);
    if (!extract_da2(container, len, &da2_ext)) return 0;
    sig_len = to_int32(da2_ext.region.sig_len);
    nosig_len = da2_ext.len - sig_len;
    if (nosig_len <= 0 || nosig_len > da2_ext.len) return 0;
    *da2_out = dup_bytes(da2_ext.bytes, nosig_len);
    if (*da2_out == NULL) return 0;
    *da2_len = nosig_len;
    return 1;
}
