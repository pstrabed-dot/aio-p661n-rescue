#ifndef AIO_H
#define AIO_H
#include <stdint.h>
#include <stddef.h>

/* Transport + log, diimplementasikan main.c.
   io_read membaca TEPAT len byte (1=sukses, 0=gagal/timeout).
   io_ctrl: transfer kontrol USB mentah; -2 bila transport aktif
   adalah port COM (driver VCOM tidak membuka jalur kontrol). */
void log_line(const char *fmt, ...);
int io_write(const uint8_t *buf, int len, int timeout_ms);
int io_read(uint8_t *buf, int len, int timeout_ms);
int io_read_some(uint8_t *buf, int max_len, int timeout_ms);
void io_flush_stale(void);
int io_ctrl(int req_type, int request, int value, int index,
            uint8_t *buf, int len, int timeout_ms);
void sha256_hex(const uint8_t *data, size_t len, char out[65]);

/* Aset tertanam (assets.c, dihasilkan dari file asli AIO). */
extern const unsigned char asset_da_classic[];
extern const unsigned int asset_da_classic_len;
extern const unsigned char asset_da_pair[];
extern const unsigned int asset_da_pair_len;
extern const unsigned char asset_payload[];
extern const unsigned int asset_payload_len;

/* ---- dasession.c : port DaSessionClient.kt + DaSessionLogic.kt ---- */
extern int da_session_synced;
extern int da_session_attached;
int da_attach(int sync_byte_preconsumed);
void da_detach(void);
int da_sync_storage(void);                 /* Sync + Storage Info (T3a) */
int da_upload_da2_partition(void);         /* Upload DA2 + Partition Table (T3b), DA2 dari aset pasangan */
int da_partition_da1(int v2);              /* Partition Table via DA1 / v2 */
int da_devinfo_probe(void);                /* DA1 Devinfo Probe */
int da_backup_partition(const char *name, const char *out_path);
/* Enter BROM via DA session (dasession.c): BOOT_TO DA2 stok + perintah
   register bawaan DA2 (SET_REGISTER_VALUE / DEVICE_CTRL_READ_REGISTER). */
int da_boot_stock_da2(void);
int da_read_register(uint32_t addr, uint32_t *val_out);
int da_write_register(uint32_t addr, uint32_t value);

/* ---- dapatch.c : port DaPatchLogic.kt ---- */
/* Verifikasi kontainer pasangan Kamakiri2 + ekstrak DA1/DA2 apa adanya.
   Return 1 bila lolos pin; buffer hasil malloc, pemanggil free(). */
int dapatch_pair_extract(const uint8_t *container, int len,
                         uint8_t **da1_out, int *da1_len, int *da1_sig,
                         uint8_t **da2_out, int *da2_len, int *da2_sig);
/* Pasangan tangga Linecode: DA1 ter-ikat-hash + DA2 ter-patch dari
   kontainer MT6833_2.bin (DaPatchLogic). Return 1 bila lolos. */
int dapatch_ladder_extract(const uint8_t *container, int len,
                           uint8_t **da1_out, int *da1_len, int *da1_sig,
                           uint8_t **da2_out, int *da2_len, int *da2_sig);
/* DA2 stok apa adanya (sig dipotong, TANPA patch) dari kontainer klasik.
   Buffer hasil malloc, pemanggil free(). */
int dapatch_stock_da2(const uint8_t *container, int len,
                      uint8_t **da2_out, int *da2_len);

/* ---- offline.c : Check DA & Auth, Brick Diagnosis, Firmware ---- */
void offline_check_da(const uint8_t *data, int len, const char *name);
void offline_brick_diagnosis_text(void);
void offline_firmware_versions_text(void);
void offline_how_to_enter_brom_text(void);

#endif
