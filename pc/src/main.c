/* AIO BROM PC - aplikasi Windows satu file.
   Port fitur BROM AIO P661N Rescue versi terbaru (mekanisme
   v1.4.17/v1.4.18) ke PC: Connection, Read-Only Test, Send DA,
   BROM Patch (Kamakiri2), Linecode Stage 1/2, DA Session,
   Check DA & Auth, How to Enter BROM, Brick Diagnosis,
   P661N Firmware Versions.
   Built by @Evenimaycry7 */
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <setupapi.h>
#include <winusb.h>
#include <commdlg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdarg.h>
#include <ctype.h>
#include "aio.h"

/* ================= SHA-256 ================= */
typedef struct { uint32_t h[8]; uint64_t len; uint8_t buf[64]; size_t n; } Sha256;
static const uint32_t K256[64] = {
0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,
0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,
0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,
0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,
0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};
#define ROR(x,n) (((x)>>(n))|((x)<<(32-(n))))
static void sha_block(Sha256 *s, const uint8_t *p) {
    uint32_t w[64]; int i;
    for (i = 0; i < 16; i++) w[i] = (p[i*4]<<24)|(p[i*4+1]<<16)|(p[i*4+2]<<8)|p[i*4+3];
    for (i = 16; i < 64; i++) {
        uint32_t s0 = ROR(w[i-15],7)^ROR(w[i-15],18)^(w[i-15]>>3);
        uint32_t s1 = ROR(w[i-2],17)^ROR(w[i-2],19)^(w[i-2]>>10);
        w[i] = w[i-16]+s0+w[i-7]+s1;
    }
    uint32_t a=s->h[0],b=s->h[1],c=s->h[2],d=s->h[3],e=s->h[4],f=s->h[5],g=s->h[6],h=s->h[7];
    for (i = 0; i < 64; i++) {
        uint32_t S1 = ROR(e,6)^ROR(e,11)^ROR(e,25);
        uint32_t ch = (e&f)^(~e&g);
        uint32_t t1 = h+S1+ch+K256[i]+w[i];
        uint32_t S0 = ROR(a,2)^ROR(a,13)^ROR(a,22);
        uint32_t mj = (a&b)^(a&c)^(b&c);
        uint32_t t2 = S0+mj;
        h=g;g=f;f=e;e=d+t1;d=c;c=b;b=a;a=t1+t2;
    }
    s->h[0]+=a;s->h[1]+=b;s->h[2]+=c;s->h[3]+=d;s->h[4]+=e;s->h[5]+=f;s->h[6]+=g;s->h[7]+=h;
}
void sha256_hex(const uint8_t *data, size_t len, char out[65]) {
    Sha256 s; size_t i = 0;
    s.h[0]=0x6a09e667;s.h[1]=0xbb67ae85;s.h[2]=0x3c6ef372;s.h[3]=0xa54ff53a;
    s.h[4]=0x510e527f;s.h[5]=0x9b05688c;s.h[6]=0x1f83d9ab;s.h[7]=0x5be0cd19;
    s.len = len; s.n = 0;
    while (i + 64 <= len) { sha_block(&s, data + i); i += 64; }
    uint8_t tail[128]; size_t rem = len - i;
    memcpy(tail, data + i, rem);
    tail[rem++] = 0x80;
    size_t total = (rem <= 56) ? 64 : 128;
    memset(tail + rem, 0, total - rem);
    uint64_t bits = (uint64_t)len * 8;
    for (int j = 0; j < 8; j++) tail[total-1-j] = (uint8_t)(bits >> (8*j));
    sha_block(&s, tail);
    if (total == 128) sha_block(&s, tail + 64);
    static const char *hexd = "0123456789abcdef";
    for (int j = 0; j < 8; j++)
        for (int k = 0; k < 8; k++)
            out[j*8+k] = hexd[(s.h[j] >> (28 - 4*k)) & 0xF];
    out[64] = 0;
}

/* ================= GUI + log ================= */
static HWND g_hwnd, g_log, g_status;
static FILE *g_logfile = NULL;
static char g_logpath[MAX_PATH] = "";
static CRITICAL_SECTION g_logcs;
#define WM_APP_LOG (WM_APP + 1)
#define WM_APP_STATUS (WM_APP + 2)

void log_line(const char *fmt, ...) {
    char buf[4096];
    va_list ap; va_start(ap, fmt);
    vsnprintf(buf, sizeof(buf), fmt, ap);
    va_end(ap);
    SYSTEMTIME st; GetLocalTime(&st);
    char *line = malloc(strlen(buf) + 32);
    sprintf(line, "[%02d:%02d:%02d] %s", st.wHour, st.wMinute, st.wSecond, buf);
    EnterCriticalSection(&g_logcs);
    if (g_logfile) {
        static int since_flush = 0;
        fprintf(g_logfile, "%s\n", line);
        if (++since_flush >= 10) { fflush(g_logfile); since_flush = 0; }
    }
    /* Baris paket per-langkah tetap lengkap di file log, tapi tidak
       digambar ke layar: itu yang bikin laptop kentang freeze. */
    LeaveCriticalSection(&g_logcs);
    if (strstr(line, "TX packet") || strstr(line, "RX packet")) {
        free(line);
        return;
    }
    if (g_hwnd) PostMessageA(g_hwnd, WM_APP_LOG, 0, (LPARAM)line);
    else free(line);
}
static void set_status(const char *fmt, ...) {
    char buf[512]; va_list ap; va_start(ap, fmt);
    vsnprintf(buf, sizeof(buf), fmt, ap); va_end(ap);
    char *s = _strdup(buf);
    if (g_hwnd) PostMessageA(g_hwnd, WM_APP_STATUS, 0, (LPARAM)s);
    else free(s);
}

/* ================= Transport =================
   Dua jalur, satu protokol byte yang sama:
   - COM (driver MediaTek USB VCOM): jalur klasik AUP/SPFT.
   - WinUSB (driver WinUSB via Zadig): satu-satunya jalur PC yang
     membuka transfer kontrol mentah untuk Linecode/Kamakiri2,
     sama seperti koneksi USB mentah AIO di Android. */
enum { TR_NONE = 0, TR_COM = 1, TR_WINUSB = 2 };
static int g_transport = TR_NONE;
static HANDLE g_com = INVALID_HANDLE_VALUE;
static HANDLE g_usbdev = INVALID_HANDLE_VALUE;
static WINUSB_INTERFACE_HANDLE g_winusb = NULL;
static UCHAR g_pipe_in = 0, g_pipe_out = 0;
static uint8_t g_rxbuf[65536];
static int g_rxlen = 0;

static int com_write(const uint8_t *buf, int len, int timeout_ms) {
    (void)timeout_ms;
    int sent = 0;
    while (sent < len) {
        DWORD n = 0;
        if (!WriteFile(g_com, buf + sent, len - sent, &n, NULL) || n == 0)
            return 0;
        sent += (int)n;
    }
    return 1;
}
static int com_read_some(uint8_t *buf, int max_len, int timeout_ms) {
    COMMTIMEOUTS to; memset(&to, 0, sizeof(to));
    to.ReadIntervalTimeout = 50;
    to.ReadTotalTimeoutConstant = timeout_ms > 0 ? timeout_ms : 1;
    to.ReadTotalTimeoutMultiplier = 0;
    to.WriteTotalTimeoutConstant = 2000;
    SetCommTimeouts(g_com, &to);
    DWORD n = 0;
    if (!ReadFile(g_com, buf, max_len, &n, NULL)) return -1;
    return (int)n;
}
static int winusb_write(const uint8_t *buf, int len, int timeout_ms) {
    ULONG to = timeout_ms > 0 ? timeout_ms : 2000;
    WinUsb_SetPipePolicy(g_winusb, g_pipe_out, PIPE_TRANSFER_TIMEOUT,
                         sizeof(to), &to);
    int sent = 0;
    while (sent < len) {
        ULONG n = 0;
        if (!WinUsb_WritePipe(g_winusb, g_pipe_out, (PUCHAR)buf + sent,
                              len - sent, &n, NULL) || n == 0)
            return 0;
        sent += (int)n;
    }
    return 1;
}
static int winusb_read_some(uint8_t *buf, int max_len, int timeout_ms) {
    ULONG to = timeout_ms > 0 ? timeout_ms : 2000;
    WinUsb_SetPipePolicy(g_winusb, g_pipe_in, PIPE_TRANSFER_TIMEOUT,
                         sizeof(to), &to);
    ULONG n = 0;
    if (!WinUsb_ReadPipe(g_winusb, g_pipe_in, buf, max_len, &n, NULL))
        return -1;
    return (int)n;
}
int io_write(const uint8_t *buf, int len, int timeout_ms) {
    if (g_transport == TR_COM) return com_write(buf, len, timeout_ms);
    if (g_transport == TR_WINUSB) return winusb_write(buf, len, timeout_ms);
    return 0;
}
int io_read_some(uint8_t *buf, int max_len, int timeout_ms) {
    if (g_rxlen > 0) {
        int n = g_rxlen < max_len ? g_rxlen : max_len;
        memcpy(buf, g_rxbuf, n);
        memmove(g_rxbuf, g_rxbuf + n, g_rxlen - n);
        g_rxlen -= n;
        return n;
    }
    if (g_transport == TR_COM) return com_read_some(buf, max_len, timeout_ms);
    if (g_transport == TR_WINUSB) return winusb_read_some(buf, max_len, timeout_ms);
    return -1;
}
int io_read(uint8_t *buf, int len, int timeout_ms) {
    int got = 0;
    DWORD deadline = GetTickCount() + (timeout_ms > 0 ? timeout_ms : 2000);
    while (got < len) {
        int remain = (int)(deadline - GetTickCount());
        if (remain <= 0) return 0;
        uint8_t tmp[4096];
        int want = len - got;
        int n = io_read_some(tmp, want < (int)sizeof(tmp) ? want : (int)sizeof(tmp),
                             remain);
        if (n < 0) return 0;
        if (n == 0) { Sleep(5); continue; }
        memcpy(buf + got, tmp, n);
        got += n;
    }
    return 1;
}
void io_flush_stale(void) {
    g_rxlen = 0;
    if (g_transport == TR_COM && g_com != INVALID_HANDLE_VALUE)
        PurgeComm(g_com, PURGE_RXCLEAR);
    uint8_t tmp[1024];
    for (;;) {
        int n = (g_transport == TR_COM) ? com_read_some(tmp, sizeof(tmp), 30)
              : (g_transport == TR_WINUSB) ? winusb_read_some(tmp, sizeof(tmp), 30)
              : -1;
        if (n <= 0) break;
        log_line("Handshake: discarding %d stale bytes from the receiver.", n);
    }
}
int io_ctrl(int req_type, int request, int value, int index,
            uint8_t *buf, int len, int timeout_ms) {
    if (g_transport != TR_WINUSB || !g_winusb) return -2;
    WINUSB_SETUP_PACKET pkt;
    pkt.RequestType = (UCHAR)req_type;
    pkt.Request = (UCHAR)request;
    pkt.Value = (USHORT)value;
    pkt.Index = (USHORT)index;
    pkt.Length = (USHORT)len;
    ULONG n = 0;
    /* WinUsb_ControlTransfer tidak punya timeout per panggilan;
       kebijakan pipe tidak berlaku ke endpoint kontrol. */
    (void)timeout_ms;
    if (!WinUsb_ControlTransfer(g_winusb, pkt, buf, len, &n, NULL))
        return -1;
    return (int)n;
}
static void transport_close(void) {
    if (g_winusb) { WinUsb_Free(g_winusb); g_winusb = NULL; }
    if (g_usbdev != INVALID_HANDLE_VALUE) {
        CloseHandle(g_usbdev); g_usbdev = INVALID_HANDLE_VALUE;
    }
    if (g_com != INVALID_HANDLE_VALUE) {
        CloseHandle(g_com); g_com = INVALID_HANDLE_VALUE;
    }
    g_transport = TR_NONE;
    g_rxlen = 0;
}

/* ---- enumerasi perangkat ---- */
typedef struct { char port[32]; int vid, pid; } ComPort;
static int parse_vid_pid(const char *s, int *vid, int *pid) {
    const char *v = strstr(s, "VID_");
    if (!v) v = strstr(s, "vid_");
    const char *p = strstr(s, "PID_");
    if (!p) p = strstr(s, "pid_");
    if (!v || !p) return 0;
    *vid = (int)strtol(v + 4, NULL, 16);
    *pid = (int)strtol(p + 4, NULL, 16);
    return 1;
}
static int list_com_ports(ComPort *out, int max_out) {
    static const GUID guid_comport =
        {0x86E0D1E0L,0x8089,0x11D0,{0x9C,0xE4,0x08,0x00,0x3E,0x30,0x1F,0x73}};
    HDEVINFO devs = SetupDiGetClassDevsA(&guid_comport, NULL, NULL,
                                         DIGCF_PRESENT | DIGCF_DEVICEINTERFACE);
    if (devs == INVALID_HANDLE_VALUE) return 0;
    int count = 0;
    SP_DEVICE_INTERFACE_DATA ifd; ifd.cbSize = sizeof(ifd);
    for (DWORD i = 0; count < max_out &&
         SetupDiEnumDeviceInterfaces(devs, NULL, &guid_comport, i, &ifd); i++) {
        DWORD need = 0;
        SetupDiGetDeviceInterfaceDetailA(devs, &ifd, NULL, 0, &need, NULL);
        if (!need) continue;
        SP_DEVICE_INTERFACE_DETAIL_DATA_A *detail = malloc(need);
        detail->cbSize = sizeof(SP_DEVICE_INTERFACE_DETAIL_DATA_A);
        SP_DEVINFO_DATA info; info.cbSize = sizeof(info);
        if (!SetupDiGetDeviceInterfaceDetailA(devs, &ifd, detail, need,
                                              NULL, &info)) {
            free(detail); continue;
        }
        char hw[512] = "";
        SetupDiGetDeviceRegistryPropertyA(devs, &info, SPDRP_HARDWAREID,
                                          NULL, (PBYTE)hw, sizeof(hw), NULL);
        HKEY key = SetupDiOpenDevRegKey(devs, &info, DICS_FLAG_GLOBAL, 0,
                                        DIREG_DEV, KEY_READ);
        char port[32] = "";
        if (key != INVALID_HANDLE_VALUE) {
            DWORD sz = sizeof(port);
            RegQueryValueExA(key, "PortName", NULL, NULL, (LPBYTE)port, &sz);
            RegCloseKey(key);
        }
        free(detail);
        if (!port[0]) continue;
        strcpy(out[count].port, port);
        out[count].vid = out[count].pid = 0;
        parse_vid_pid(hw, &out[count].vid, &out[count].pid);
        count++;
    }
    SetupDiDestroyDeviceInfoList(devs);
    return count;
}
typedef struct { char path[512]; int vid, pid; } UsbDev;
static int list_winusb_devices(UsbDev *out, int max_out) {
    static const GUID guid_usb =
        {0xA5DCBF10L,0x6530,0x11D2,{0x90,0x1F,0x00,0xC0,0x4F,0xB9,0x51,0xED}};
    HDEVINFO devs = SetupDiGetClassDevsA(&guid_usb, NULL, NULL,
                                         DIGCF_PRESENT | DIGCF_DEVICEINTERFACE);
    if (devs == INVALID_HANDLE_VALUE) return 0;
    int count = 0;
    SP_DEVICE_INTERFACE_DATA ifd; ifd.cbSize = sizeof(ifd);
    for (DWORD i = 0; count < max_out &&
         SetupDiEnumDeviceInterfaces(devs, NULL, &guid_usb, i, &ifd); i++) {
        DWORD need = 0;
        SetupDiGetDeviceInterfaceDetailA(devs, &ifd, NULL, 0, &need, NULL);
        if (!need || need > 1024) continue;
        SP_DEVICE_INTERFACE_DETAIL_DATA_A *detail = malloc(need);
        detail->cbSize = sizeof(SP_DEVICE_INTERFACE_DETAIL_DATA_A);
        SP_DEVINFO_DATA info; info.cbSize = sizeof(info);
        if (SetupDiGetDeviceInterfaceDetailA(devs, &ifd, detail, need,
                                             NULL, &info)) {
            /* GUID USB generik muncul untuk driver apa pun (termasuk VCOM).
               Hanya terima yang service drivernya benar-benar WinUSB,
               supaya jalur COM tidak pernah tertutup jalur WinUSB palsu. */
            char svc[128] = "";
            SetupDiGetDeviceRegistryPropertyA(devs, &info, SPDRP_SERVICE,
                                             NULL, (PBYTE)svc, sizeof(svc), NULL);
            int vid = 0, pid = 0;
            if (_stricmp(svc, "WinUSB") == 0 &&
                parse_vid_pid(detail->DevicePath, &vid, &pid) &&
                vid == 0x0E8D && (pid == 0x0003 || pid == 0x2000)) {
                strncpy(out[count].path, detail->DevicePath, 511);
                out[count].vid = vid; out[count].pid = pid;
                count++;
            }
        }
        free(detail);
    }
    SetupDiDestroyDeviceInfoList(devs);
    return count;
}
static int open_com(const char *port) {
    char path[64];
    snprintf(path, sizeof(path), "\\\\.\\%s", port);
    HANDLE h = CreateFileA(path, GENERIC_READ | GENERIC_WRITE, 0, NULL,
                           OPEN_EXISTING, 0, NULL);
    if (h == INVALID_HANDLE_VALUE) return 0;
    DCB dcb; memset(&dcb, 0, sizeof(dcb)); dcb.DCBlength = sizeof(dcb);
    GetCommState(h, &dcb);
    dcb.BaudRate = 921600;
    dcb.ByteSize = 8;
    dcb.Parity = NOPARITY;
    dcb.StopBits = ONESTOPBIT;
    dcb.fDtrControl = DTR_CONTROL_ENABLE;
    dcb.fRtsControl = RTS_CONTROL_ENABLE;
    dcb.fOutxCtsFlow = FALSE;
    dcb.fOutxDsrFlow = FALSE;
    dcb.fInX = FALSE; dcb.fOutX = FALSE;
    SetCommState(h, &dcb);
    SetupComm(h, 65536, 65536);
    PurgeComm(h, PURGE_RXCLEAR | PURGE_TXCLEAR);
    g_com = h;
    g_transport = TR_COM;
    g_rxlen = 0;
    return 1;
}
static int open_winusb(const char *path) {
    HANDLE h = CreateFileA(path, GENERIC_READ | GENERIC_WRITE,
                           FILE_SHARE_READ | FILE_SHARE_WRITE, NULL,
                           OPEN_EXISTING, FILE_FLAG_OVERLAPPED, NULL);
    if (h == INVALID_HANDLE_VALUE) return 0;
    WINUSB_INTERFACE_HANDLE w = NULL;
    if (!WinUsb_Initialize(h, &w)) { CloseHandle(h); return 0; }
    USB_INTERFACE_DESCRIPTOR iface;
    if (!WinUsb_QueryInterfaceSettings(w, 0, &iface)) {
        WinUsb_Free(w); CloseHandle(h); return 0;
    }
    UCHAR pin = 0, pout = 0;
    for (int i = 0; i < iface.bNumEndpoints; i++) {
        WINUSB_PIPE_INFORMATION pipe;
        if (!WinUsb_QueryPipe(w, 0, (UCHAR)i, &pipe)) continue;
        if (pipe.PipeType != UsbdPipeTypeBulk) continue;
        if (pipe.PipeId & 0x80) pin = pipe.PipeId;
        else pout = pipe.PipeId;
    }
    if (!pin || !pout) { WinUsb_Free(w); CloseHandle(h); return 0; }
    /* CDC SET_CONTROL_LINE_STATE (DTR+RTS) + SET_LINE_CODING 921600 8N1,
       urutan persiapan yang sama dengan AIO sebelum handshake. */
    uint8_t lc[7] = {0x00,0x10,0x0E,0x00,0,0,8}; /* 921600 LE, 1 stop, no parity, 8 bit */
    WINUSB_SETUP_PACKET pkt; ULONG n = 0;
    pkt.RequestType = 0x21; pkt.Request = 0x20; pkt.Value = 0;
    pkt.Index = 0; pkt.Length = 7;
    WinUsb_ControlTransfer(w, pkt, lc, 7, &n, NULL);
    pkt.Request = 0x22; pkt.Value = 0x0003; pkt.Length = 0;
    WinUsb_ControlTransfer(w, pkt, NULL, 0, &n, NULL);
    g_usbdev = h; g_winusb = w; g_pipe_in = pin; g_pipe_out = pout;
    g_transport = TR_WINUSB;
    g_rxlen = 0;
    return 1;
}

/* ================= State sesi (gerbang sama AIO) ================= */
enum { STAGE_NONE = 0, STAGE_BROM = 1, STAGE_PRELOADER = 2, STAGE_DA = 3 };
static int g_stage = STAGE_NONE;
static int g_handshake_ok = 0;
static int g_hw_code = -1;
static int g_config_raw = -1;
static int g_t1 = 0, g_t2 = 0, g_da_jumped = 0, g_classic_jumped = 0;
static int g_t3a = 0, g_t3b = 0;
static int g_t1_wvalue = 0x02FF;
static int g_busy = 0;
static int g_watching = 0;
static int g_brom_attempts = 0;
static uint8_t *g_da_file = NULL;
static int g_da_file_len = 0;
static char g_da_name[260] = "MT6833_2.bin (embedded)";

static const char *stage_name(int s) {
    return s == STAGE_BROM ? "BROM" : s == STAGE_PRELOADER ? "PRELOADER"
         : s == STAGE_DA ? "DA_MODE" : "NONE";
}
static void ladder_reset(void) {
    g_t1 = g_t2 = g_da_jumped = g_classic_jumped = g_t3a = g_t3b = 0;
    g_hw_code = -1; g_config_raw = -1; g_handshake_ok = 0;
    g_t1_wvalue = 0x02FF;
}

/* ================= Protokol BROM (port BromClient.kt) ================= */
static int send_cmd(uint8_t cmd) {
    if (!io_write(&cmd, 1, 1000)) {
        log_line("Failed to send command 0x%02X.", cmd);
        return 0;
    }
    uint8_t echo;
    if (!io_read(&echo, 1, 2000)) {
        log_line("Command 0x%02X not echoed by BROM.", cmd);
        return 0;
    }
    if (echo != cmd) {
        log_line("Wrong command echo: sent 0x%02X, received 0x%02X.", cmd, echo);
        return 0;
    }
    return 1;
}
static int read_status_le(void) {
    uint8_t s[2];
    if (!io_read(s, 2, 2000)) return -1;
    return s[0] | (s[1] << 8);
}
static int read_word_be(int timeout_ms) {
    uint8_t s[2];
    if (!io_read(s, 2, timeout_ms)) return -1;
    return (s[0] << 8) | s[1];
}
static int write_echo32(uint32_t v) {
    uint8_t b[4] = {(uint8_t)(v>>24),(uint8_t)(v>>16),(uint8_t)(v>>8),(uint8_t)v};
    if (!io_write(b, 4, 1000)) return 0;
    uint8_t echo[4];
    if (!io_read(echo, 4, 2000)) return 0;
    return memcmp(b, echo, 4) == 0;
}
static const char *status_name(int code) {
    switch (code) {
        case 0x0000: return "OK";
        case 0x1D0D: return "SLA_ERROR";
        case 0x1D15: return "DA_SIG_LEN_IS_ZERO_AND_DAA_ACTIVE";
        case 0x1D17: return "DA_BLOCKS_INCONSISTENT_WITH_TOOL_AUTH";
        case 0x1000: return "CRYPTO_INIT_FAIL";
        case 0x7015: return "DAA_Security_Error_Signature";
        case 0x7017: return "DAA_Security_Error";
        case 0x7024: return "DAA_SIG_VERIFY_FAILED";
        default: return NULL;
    }
}
static int brom_handshake(int stage) {
    static const uint8_t bytes[4] = {0xA0, 0x0A, 0x50, 0x05};
    if (stage == STAGE_PRELOADER) {
        log_line("PRELOADER-variant handshake (non-BROM PID): byte 0xA0 sent separately first, following mtkclient Port.py.");
        uint8_t a0 = 0xA0;
        if (!io_write(&a0, 1, 1000)) {
            log_line("Handshake: failed to write preparation byte 0xA0.");
            return 0;
        }
    }
    io_flush_stale();
    char last_reason[256] = "";
    for (int attempt = 1; attempt <= 5; attempt++) {
        int ok = 1;
        for (int i = 0; i < 4; i++) {
            uint8_t expected = (uint8_t)(~bytes[i]);
            if (!io_write(&bytes[i], 1, 1000)) {
                snprintf(last_reason, sizeof(last_reason),
                         "write of byte 0x%02X rejected by transport", bytes[i]);
                ok = 0; break;
            }
            uint8_t echo;
            if (!io_read(&echo, 1, 2000)) {
                snprintf(last_reason, sizeof(last_reason),
                         "device did not answer byte 0x%02X (expected echo 0x%02X)",
                         bytes[i], expected);
                ok = 0; break;
            }
            if (echo != expected) {
                if (attempt == 1 && i == 0 && echo == bytes[i]) {
                    log_line("Handshake: echo NOT inverted on the first attempt (sent 0x%02X, received 0x%02X, expected 0x%02X) - stopping early.", bytes[i], echo, expected);
                    return 0;
                }
                snprintf(last_reason, sizeof(last_reason),
                         "wrong echo for 0x%02X - received 0x%02X, expected 0x%02X",
                         bytes[i], echo, expected);
                ok = 0; break;
            }
        }
        if (ok) {
            log_line("%s handshake succeeded (attempt %d/5) - session held.",
                     stage_name(stage), attempt);
            return 1;
        }
        log_line("Handshake: attempt %d/5 - %s, retrying...", attempt, last_reason);
        if (attempt < 5) { io_flush_stale(); Sleep(25); }
    }
    log_line("Handshake failed after 5 attempts - last reason: %s.", last_reason);
    return 0;
}
static int get_hw_code(void) {
    if (!send_cmd(0xFD)) return 0;
    uint8_t d[4];
    if (!io_read(d, 4, 2000)) { log_line("GET_HW_CODE: response could not be read."); return 0; }
    int hw = (d[0]<<8)|d[1], status = (d[2]<<8)|d[3];
    const char *sn = status_name(status);
    log_line("GET_HW_CODE raw: %02X %02X %02X %02X (hw=0x%04X, status=0x%04X%s%s)",
             d[0],d[1],d[2],d[3], hw, status, sn ? " - " : "", sn ? sn : "");
    if (status == 0) {
        g_hw_code = hw;
        log_line(hw == 0x0989 ? "HW code 0x0989 = MT6833 (Dimensity 6080 - SoC Itel P55 5G / P661N)."
                              : "HW code 0x%04X (not 0x0989/MT6833 - shown as-is).", hw);
    }
    return status == 0;
}
static int get_target_config(void) {
    if (!send_cmd(0xD8)) return 0;
    uint8_t d[6];
    if (!io_read(d, 6, 2000)) { log_line("GET_TARGET_CONFIG: response could not be read."); return 0; }
    uint32_t raw = (d[0]<<24)|(d[1]<<16)|(d[2]<<8)|d[3];
    int status = (d[4]<<8)|d[5];
    log_line("GET_TARGET_CONFIG raw: %02X %02X %02X %02X %02X %02X (config=0x%08X, status=0x%04X)",
             d[0],d[1],d[2],d[3],d[4],d[5], raw, status);
    if (status == 0) {
        g_config_raw = (int)raw;
        log_line("SBC: %s", (raw&1) ? "ACTIVE - Secure Boot Control is on; the DA signature is verified by the device."
                                     : "inactive");
        log_line("SLA: %s", (raw&2) ? "ACTIVE - sending a DA will demand auth (SLA challenge)."
                                     : "inactive - sending a DA does not demand an SLA challenge from this bit.");
        log_line("DAA: %s", (raw&4) ? "ACTIVE - BROM only accepts a DA1 that passes DAA signature verification."
                                     : "inactive");
    }
    return status == 0;
}
static void get_id(uint8_t cmd, const char *label) {
    if (!send_cmd(cmd)) return;
    uint8_t lb[4];
    if (!io_read(lb, 4, 2000)) { log_line("%s: response length could not be read.", label); return; }
    uint32_t len = (lb[0]<<24)|(lb[1]<<16)|(lb[2]<<8)|lb[3];
    if (len > 64) { log_line("%s: implausible response length (%u) - step stopped.", label, len); return; }
    uint8_t payload[64];
    if (len && !io_read(payload, len, 2000)) { log_line("%s: data could not be read.", label); return; }
    int status = read_status_le();
    char hex[256] = "";
    for (uint32_t i = 0; i < len; i++) {
        char t[8]; snprintf(t, sizeof(t), "%02X ", payload[i]); strcat(hex, t);
    }
    log_line("%s raw: %s(status=0x%04X)", label, hex, status & 0xFFFF);
}
static void read32_watchdog_probe(void) {
    uint32_t addr = 0x10007000;
    if (!send_cmd(0xD1)) {
        log_line("READ32 probe: command 0xD1 not echoed - probe stops (a finding, not a test failure).");
        return;
    }
    if (!write_echo32(addr)) { log_line("READ32 probe: watchdog address echo mismatch."); return; }
    if (!write_echo32(1)) { log_line("READ32 probe: dword count echo mismatch."); return; }
    int status = read_word_be(2000);
    if (status < 0 || status > 0xFF) {
        log_line("READ32 probe: status 0x%04X for watchdog 0x%08X - outside the whitelist / rejected by BROM (finding).",
                 status & 0xFFFF, addr);
        return;
    }
    uint8_t raw[4];
    if (!io_read(raw, 4, 2000)) { log_line("READ32 probe: watchdog data could not be read."); return; }
    uint32_t value = (raw[0]<<24)|(raw[1]<<16)|(raw[2]<<8)|raw[3];
    int status2 = read_word_be(2000);
    if (status2 < 0 || status2 > 0xFF) {
        log_line("READ32 probe: tail status 0x%04X - watchdog read not trusted.", status2 & 0xFFFF);
        return;
    }
    log_line("READ32 probe: watchdog @0x%08X = 0x%08X.", addr, value);
}
static void run_read_only(void) {
    get_hw_code();
    get_target_config();
    get_id(0xE7, "GET_SOC_ID");
    get_id(0xE1, "GET_ME_ID");
    if (g_hw_code == 0x0989) read32_watchdog_probe();
    if (g_stage == STAGE_PRELOADER && g_hw_code >= 0)
        log_line("BROM Test: HW code 0x%04X read from a PRELOADER session - does NOT open Linecode T1 (T1 only from a BROM 0x0003 session).", g_hw_code);
}

static uint32_t le_u32(const uint8_t *d);

/* READ32 satu blok. Protokol sama dengan mtkclient: 0xD1, alamat, jumlah
   dword, status, data, status penutup. Tidak ada perintah tulis. */
static int read32_block(uint32_t addr, uint32_t dwords, uint8_t *out, int timeout_ms) {
    if (dwords == 0 || dwords > 0x4000) return 0;
    if (!send_cmd(0xD1)) return 0;
    if (!write_echo32(addr)) { log_line("READ32: address 0x%08X was not echoed.", addr); return 0; }
    if (!write_echo32(dwords)) { log_line("READ32: dword count was not echoed."); return 0; }
    int status = read_word_be(3000);
    if (status < 0 || status > 0xFF) {
        const char *sn = status_name(status);
        log_line("READ32: status 0x%04X%s%s for 0x%08X was rejected (outside the whitelist).",
                 status & 0xFFFF, sn ? " - " : "", sn ? sn : "", addr);
        return 0;
    }
    int total = (int)(dwords * 4);
    if (!io_read(out, total, timeout_ms)) {
        log_line("READ32: data at 0x%08X could not be read (timeout).", addr);
        return 0;
    }
    int status2 = read_word_be(3000);
    if (status2 < 0 || status2 > 0xFF) {
        log_line("READ32: tail status 0x%04X for 0x%08X.", status2 & 0xFFFF, addr);
        return 0;
    }
    /* Wire: setiap dword big-endian (mtkclient rdword ">I"). Memori:
       little-endian. Balik per 4 byte supaya file/pola benar. */
    for (int i = 0; i + 3 < total; i += 4) {
        uint8_t t = out[i]; out[i] = out[i+3]; out[i+3] = t;
        t = out[i+1]; out[i+1] = out[i+2]; out[i+2] = t;
    }
    return 1;
}

/* WRITE32 satu dword. Protokol sama dengan mtkclient write():
   0xD4, alamat, jumlah (=1), status, nilai, status penutup.
   Dipakai HANYA oleh urutan Enter BROM (register volatil, bukan flash). */
static int write32_once(uint32_t addr, uint32_t value) {
    if (!send_cmd(0xD4)) { log_line("WRITE32: command 0xD4 was not echoed."); return 0; }
    if (!write_echo32(addr)) { log_line("WRITE32: address 0x%08X was not echoed.", addr); return 0; }
    int ack = write_echo32(1);
    int status = read_word_be(3000);
    if (status < 0 || status > 0xFF) {
        const char *sn = status_name(status);
        log_line("WRITE32: status 0x%04X%s%s for 0x%08X - write rejected, nothing written.",
                 status & 0xFFFF, sn ? " - " : "", sn ? sn : "", addr);
        return 0;
    }
    if (!ack || status > 3) {
        log_line("WRITE32: 0x%08X ack=%d status=0x%04X - refusing to send the value.", addr, ack, status);
        return 0;
    }
    if (!write_echo32(value)) { log_line("WRITE32: value for 0x%08X was not echoed.", addr); return 0; }
    int status2 = read_word_be(3000);
    if (status2 < 0 || status2 > 0xFF) {
        const char *sn = status_name(status2);
        log_line("WRITE32: tail status 0x%04X%s%s for 0x%08X.", status2 & 0xFFFF, sn ? " - " : "", sn ? sn : "", addr);
        return 0;
    }
    log_line("WRITE32: 0x%08X <- 0x%08X OK", addr, value);
    return 1;
}

static void save_buffer_with_sha(const char *path, const uint8_t *data, int len) {
    FILE *f = fopen(path, "wb");
    if (!f) { log_line("Cannot write file: %s", path); return; }
    if (len > 0 && fwrite(data, 1, (size_t)len, f) != (size_t)len) {
        fclose(f);
        log_line("Failed to write the full file: %s", path);
        return;
    }
    fclose(f);
    char sha[65]; sha256_hex(data, (size_t)len, sha);
    log_line("Saved: %s (%d bytes)", path, len);
    log_line("SHA-256: %s", sha);
}

/* Dump preloader dari RAM. Algoritma yang dipakai mtkclient
   (mtk_da_handler.dump_preloader_ram): baca 64 KB di 0x00200000, cari
   pola 4D 4D 4D 01 38 00 00 00, panjang di +0x20, lalu baca sisanya.
   Ini BACA-SAJA: tidak ada SEND_DA, WRITE32, atau reset. */
static void dump_preloader(void) {
    if (!g_handshake_ok) {
        log_line("Dump Preloader: no session. Click Start Monitor, then plug in the phone.");
        return;
    }
    if (g_stage != STAGE_PRELOADER && g_stage != STAGE_BROM) {
        log_line("Dump Preloader: this session is not preloader/BROM.");
        return;
    }
    uint8_t *head = malloc(0x10000);
    if (!head) { log_line("Dump Preloader: not enough memory."); return; }
    log_line("Dump Preloader: reading 64 KB at 0x00200000 (read-only)...");
    if (!read32_block(0x00200000, 0x10000 / 4, head, 15000)) {
        log_line("Dump Preloader: the first block could not be read. Nothing was written to the device.");
        free(head);
        return;
    }
    Sleep(150); /* jeda yang sama dengan mtkclient sebelum baca lanjutan */
    static const uint8_t sig[8] = {0x4D,0x4D,0x4D,0x01,0x38,0x00,0x00,0x00};
    int idx = -1;
    for (int i = 0; i + 8 <= 0x10000; i++) {
        if (memcmp(head + i, sig, 8) == 0 && i + 0x24 <= 0x10000) { idx = i; break; }
    }
    char base[MAX_PATH];
    GetModuleFileNameA(NULL, base, MAX_PATH);
    char *slash = strrchr(base, '\\');
    if (slash) *slash = 0;
    SYSTEMTIME st; GetLocalTime(&st);
    char outpath[MAX_PATH];
    if (idx < 0) {
        log_line("Dump Preloader: header pattern not found at 0x00200000.");
        snprintf(outpath, sizeof(outpath), "%s\\preloader-ram-probe-%04d%02d%02d-%02d%02d%02d.bin",
                 base, st.wYear, st.wMonth, st.wDay, st.wHour, st.wMinute, st.wSecond);
        save_buffer_with_sha(outpath, head, 0x10000);
        log_line("Saved a 64 KB probe for offline analysis. Send this file + the log.");
        free(head);
        return;
    }
    uint32_t length = le_u32(head + idx + 0x20);
    log_line("Dump Preloader: header found at offset 0x%X, length field 0x%X (%u bytes).",
             idx, length, length);
    if (length < 0x1000 || length > 0x800000) {
        log_line("Dump Preloader: implausible length - stopping. Nothing was written to the device.");
        free(head);
        return;
    }
    uint8_t *data = malloc((size_t)length + 4);
    if (!data) { free(head); log_line("Dump Preloader: not enough memory."); return; }
    int have = 0x10000 - idx;
    if ((uint32_t)have > length) have = (int)length;
    memcpy(data, head + idx, (size_t)have);
    free(head);
    int pos = have;
    while ((uint32_t)pos < length) {
        int want = (int)(length - (uint32_t)pos);
        if (want > 512) want = 512;
        int dwords = (want + 3) / 4;
        if (!read32_block(0x00200000 + (uint32_t)idx + (uint32_t)pos, (uint32_t)dwords,
                          data + pos, 6000)) {
            log_line("Dump Preloader: stopped at 0x%X of 0x%X - partial result.", pos, length);
            break;
        }
        int got = dwords * 4;
        if ((uint32_t)(pos + got) > length) got = (int)(length - (uint32_t)pos);
        pos += got;
        if (pos % (64 * 1024) < 512)
            log_line("Dump Preloader: %d / %u bytes...", pos, length);
    }
    if (pos <= 0) { free(data); return; }
    snprintf(outpath, sizeof(outpath), "%s\\preloader-p661n-%04d%02d%02d-%02d%02d%02d.bin",
             base, st.wYear, st.wMonth, st.wDay, st.wHour, st.wMinute, st.wSecond);
    save_buffer_with_sha(outpath, data, pos);
    for (int i = 0; i + 16 <= pos; i++) {
        if (memcmp(data + i, "MTK_BLOADER_INFO", 16) == 0) {
            char name[0x31];
            int n = 0;
            for (; n < 0x30 && i + 0x1B + n < pos; n++) {
                char c = (char)data[i + 0x1B + n];
                if (c < 32 || c > 126) break;
                name[n] = c;
            }
            name[n] = 0;
            if (n > 0) log_line("Preloader header name: %s", name);
            break;
        }
    }
    free(data);
    if ((uint32_t)pos < length)
        log_line("Dump Preloader: partial %d of %u bytes. Send the file + log; the rest will be found offline.", pos, length);
    else
        log_line("Dump Preloader: done. Send the .bin + SHA-256 + log for BOOT_MISC0 analysis.");
}

/* Baca satu register PMIC via cmd 0xC6 (handler preloader 0x209028):
   kirim index u16 BE (echo), terima word ack, status getter, lalu nilai
   bila status 0. Worker preloader 0x238F08 membaca lewat wrapper
   0x10026880/94. READ-ONLY: tidak ada jalur tulis di fungsi ini.
   Dipakai untuk observasi gerbang cmd 0x80: bit0 PMIC 0x0A88
   (analisis gelombang 11b). */
static int pmic_read16(uint16_t idx, uint16_t *out) {
    uint8_t b[2], e[2];
    int ack, st, v;
    if (!send_cmd(0xC6)) { log_line("PMIC read 0x%04X: cmd 0xC6 not echoed.", idx); return 0; }
    b[0] = (uint8_t)(idx >> 8); b[1] = (uint8_t)idx;
    if (!io_write(b, 2, 1000)) { log_line("PMIC read 0x%04X: index write failed.", idx); return 0; }
    if (!io_read(e, 2, 3000)) { log_line("PMIC read 0x%04X: index echo timeout.", idx); return 0; }
    if (e[0] != b[0] || e[1] != b[1]) {
        log_line("PMIC read 0x%04X: index echo mismatch (%02X %02X).", idx, e[0], e[1]);
        return 0;
    }
    ack = read_word_be(3000);
    st = read_word_be(3000);
    if (ack < 0 || st < 0) { log_line("PMIC read 0x%04X: status words timeout.", idx); return 0; }
    if (st != 0) {
        log_line("PMIC read 0x%04X: getter rejected, status 0x%04X (ack 0x%04X).", idx, st, ack);
        return 0;
    }
    v = read_word_be(3000);
    if (v < 0) { log_line("PMIC read 0x%04X: value word timeout.", idx); return 0; }
    *out = (uint16_t)v;
    log_line("PMIC reg 0x%04X = 0x%04X (bit0 = %d).", idx, (uint16_t)v, v & 1);
    return 1;
}

/* Probe register kandidat BROM. BACA-SAJA; tidak menulis register. */
static void probe_brom_registers(void) {
    if (!g_handshake_ok) {
        log_line("Register Probe: no session. Click Start Monitor, then plug in the phone.");
        return;
    }
    static const uint32_t addrs[] = {
        0x1001A080, 0x1001A100, 0x1001A108,
        0x10000818, 0x10007000, 0x10007008
    };
    log_line("BROM register probe (read-only) - candidates from mtkclient/exploit_handler:");
    for (size_t i = 0; i < sizeof(addrs)/sizeof(addrs[0]); i++) {
        uint8_t b[4];
        if (read32_block(addrs[i], 1, b, 2500)) {
            uint32_t v = le_u32(b);
            log_line("  0x%08X = 0x%08X", addrs[i], v);
            if (addrs[i] == 0x1001A080 && (v & 0xFFFF0000u) == 0x444C0000u)
                log_line("    -> magic 0x444C0000 seen: strong BOOT_MISC0 candidate.");
            if (addrs[i] == 0x1001A100)
                log_line("    -> misc_lock candidate (key 0xAD98 is written here).");
        } else {
            log_line("  0x%08X = read failed/rejected", addrs[i]);
        }
    }
    {
        uint16_t pmic_val = 0;
        log_line("PMIC register probe (read-only, cmd 0xC6):");
        if (pmic_read16(0x0A88u, &pmic_val))
            log_line("  -> PMIC 0x0A88 bit0 = %d (this bit gates the internal usbdl reset path; value recorded for analysis, nothing was written).", pmic_val & 1);
    }
    log_line("Probe done. BOOT_MISC0=0x1001A080 is confirmed from the preloader dump; register writes happen only via 'Enter BROM (Test)'.");
}

static DWORD WINAPI watch_thread(LPVOID unused);
/* Deklarasi maju untuk rantai DA di action_enter_brom (definisi di
   bawah seksi SEND_DA/JUMP_DA): */
enum { JUMP_PROVEN = 0, JUMP_STATUS_UNPROVEN = 1, JUMP_ECHO_MISMATCH = 2 };
static int send_da_classic(const uint8_t *bytes, int len);
static int jump_da(uint32_t addr);
static int consume_da_sync(void);
static int auto_da_chain(void);
static DWORD WINAPI watch_thread_after_crash(LPVOID unused) {
    /* Beri waktu USB melepas PID 0x2000 sebelum mencari PID 0x0003. */
    Sleep(1800);
    return watch_thread(unused);
}

/* Uji masuk BROM via DA session (Opsi 3, menggantikan Opsi 2):
   jalur register dari sesi preloader terbukti tertutup di unit
   D-DNI (WRITE32 langkah 1 ditolak status 0x1001, 14 Des 18:08),
   dan READ32 crash (Opsi 1) hanya me-reboot ke preloader. Jalur
   ini memakai sesi DA yang terbukti diterima unit (SEND_DA klasik
   + Stage 3a), lalu BOOT_TO DA2 STOK (digest cocok dengan slot
   DA1; DA2 ter-patch tidak bisa dari DA1 stok, dan DA1 ter-patch
   tidak lolos DAA), lalu perintah register bawaan DA2
   (SET_REGISTER_VALUE 0x020009 / DEVICE_CTRL_READ_REGISTER
   0x0E0003; bukti biner di dasession.c). Di DA2 stok whitelist
   register kosong, jadi tulis diperkirakan ditolak 0xC004000D
   tanpa menulis apa pun; aplikasi berhenti di penolakan pertama.
   Urutan tulisnya tetap yang terkonfirmasi dari dump preloader
   (file 0x359C4 / mtkclient reset_to_brom): 0xAD98 -> misc_lock,
   bit 0 -> rst_con, 0 -> misc_lock, 0x444CFFFD -> BOOT_MISC0.
   Tidak ada erase/format/tulis partisi; DA hanya di SRAM/DRAM. */
static void action_enter_brom(void) {
    static const uint32_t MISC_LOCK = 0x1001A100u;
    static const uint32_t RST_CON = 0x1001A108u;
    static const uint32_t BOOT_MISC0 = 0x1001A080u;
    uint32_t misc0_val = 0, rst_val_read = 0;
    int have_rst = 0, jump, sync, final_ok;
    uint32_t rst_val;

    if (!g_handshake_ok) {
        log_line("Enter BROM: no session. Click Start Monitor, then plug in the phone.");
        return;
    }
    if (g_stage == STAGE_BROM) {
        log_line("Enter BROM: this session is ALREADY BROM 0x0003. Click Run Kamakiri2.");
        return;
    }
    if (g_stage != STAGE_PRELOADER) {
        log_line("Enter BROM: needs a preloader 0x2000 session.");
        return;
    }
    if (g_brom_attempts >= 1) {
        log_line("Enter BROM: already tried once in this app. Do not write again; send the log.");
        return;
    }
    if (MessageBoxA(g_hwnd,
        "Enter BROM (Test) via DA session - one attempt\n\n"
        "The app uses the DA session (stock signed DA only; nothing patched):\n"
        "  1. Send the stock DA1 to RAM and jump (Stage 3a).\n"
        "  2. BOOT_TO the stock DA2 (unpatched; DA1 digest-checks it).\n"
        "  3. Read 0x1001A080 / 0x1001A100 / 0x1001A108 via DA2 (read-only).\n"
        "  4. Write the volatile sequence via the DA2 register command:\n"
        "     0xAD98 -> 0x1001A100, bit 0 -> 0x1001A108, 0 -> 0x1001A100,\n"
        "     0x444CFFFD -> 0x1001A080 (BOOT_MISC0).\n\n"
        "Honest expectation: in the stock DA2 the register whitelist is "
        "empty, so step 4 will probably be rejected (status 0xC004000D) "
        "and nothing will be written. The test then ends there.\n\n"
        "Keep the USB cable plugged in. Do not press any button.\n"
        "No erase, no format, no partition or preloader write. "
        "DA lives in RAM only; unplug the cable to end the session.\n"
        "One attempt per app run. Afterwards send the full log.\n\n"
        "Continue with one attempt?",
        "Enter BROM (Test)", MB_YESNO | MB_ICONWARNING) != IDYES)
        return;
    log_line("Enter BROM: attempt 1/1. DA-session chain: stock DA1 -> Stage 3a -> stock DA2 -> register read/write.");
    g_brom_attempts++;

    /* 1. SEND_DA klasik (aset tertanam terpin) + JUMP_DA + 0xC0 + 3a. */
    if (!send_da_classic(asset_da_classic, (int)asset_da_classic_len)) {
        log_line("Enter BROM: SEND_DA (stock DA1) was not accepted - chain stopped before any register access. Send the log.");
        set_status("DA1 was not accepted. Send the log; unplug the cable to end the session.");
        return;
    }
    jump = jump_da(0x00200000);
    if (jump == JUMP_ECHO_MISMATCH) {
        log_line("Enter BROM: JUMP_DA not OK - chain stopped before any register access. Send the log.");
        set_status("DA jump failed. Send the log; unplug the cable to end the session.");
        return;
    }
    sync = consume_da_sync();
    if (sync != 0xC0) {
        log_line("Enter BROM: DA sync byte 0xC0 not read - chain stopped before any register access. Send the log.");
        set_status("DA sync byte missing. Send the log; unplug the cable to end the session.");
        return;
    }
    g_classic_jumped = 1;
    log_line("Enter BROM: DA1 jumped, byte 0xC0 read - running Stage 3a auto chain.");
    if (!auto_da_chain()) {
        log_line("Enter BROM: Stage 3a did not pass - chain stopped before any register access. Send the log.");
        set_status("Stage 3a failed. Send the log; unplug the cable to end the session.");
        return;
    }

    /* 2. BOOT_TO DA2 stok. */
    if (!da_boot_stock_da2()) {
        log_line("Enter BROM: stock DA2 did not boot - no register command was sent. Send the log.");
        set_status("DA2 stage failed. Send the log; unplug the cable to end the session.");
        return;
    }

    /* 3. Baca register volatil via DA2 (read-only). */
    log_line("Enter BROM: reading registers via DA2 (read-only)...");
    da_read_register(BOOT_MISC0, &misc0_val);
    log_line("Enter BROM: BOOT_MISC0 readback above (rejected in stock DA2 is expected).");
    da_read_register(MISC_LOCK, NULL);
    have_rst = da_read_register(RST_CON, &rst_val_read);

    /* 4. Tulis urutan volatil; berhenti di penolakan pertama. */
    log_line("Enter BROM: writing volatile register sequence via DA2 (BOOT_MISC0=0x1001A080, from preloader dump).");
    if (!da_write_register(MISC_LOCK, 0xAD98u)) {
        log_line("Enter BROM: DA2 rejected step 1 - stopped, nothing was written. Send the log.");
        set_status("DA2 register write rejected - nothing written. Send the log; unplug the cable to end the session.");
        return;
    }
    /* rst_con: read-modify-write bit 0 bila baca DA2 berhasil; bila
       ditolak tulis literal 1 seperti mtkclient reset_to_brom(). */
    rst_val = have_rst ? (rst_val_read | 1u) : 1u;
    log_line(have_rst
        ? "Enter BROM: rst_con read via DA2, will write 0x%08X (bit 0 set)."
        : "Enter BROM: rst_con read via DA2 was rejected; writing literal 1 (mtkclient reset_to_brom).",
        rst_val);
    if (!da_write_register(RST_CON, rst_val)) {
        log_line("Enter BROM: step 2 failed - stopped. Send the log.");
        set_status("Step 2 write failed. Send the log; unplug the cable to end the session.");
        return;
    }
    if (!da_write_register(MISC_LOCK, 0u)) {
        log_line("Enter BROM: step 3 failed - stopped. Send the log.");
        set_status("Step 3 write failed. Send the log; unplug the cable to end the session.");
        return;
    }
    /* Langkah terakhir: setelah nilai ini ditulis unit bisa langsung
       reset, jadi status boleh saja hilang karena USB lepas. */
    final_ok = da_write_register(BOOT_MISC0, 0x444CFFFD);
    log_line(final_ok
        ? "Enter BROM: BOOT_MISC0 written via DA2 (0x444CFFFD). Waiting for BROM 0x0003."
        : "Enter BROM: final write did not confirm (unit may have reset mid-write). Waiting for BROM 0x0003.");
    transport_close();
    g_stage = STAGE_NONE;
    ladder_reset();
    g_handshake_ok = 0;
    set_status("Waiting for BROM 0x0003... keep USB plugged in, do not press buttons.");
    g_watching = 1;
    CreateThread(NULL, 0, watch_thread_after_crash, NULL, 0, NULL);
    log_line("Enter BROM: monitoring re-armed automatically. If preloader 0x2000 appears again, do not try again in this app - unplug, wait 10 seconds, restart the app, send the log.");
}

/* ---- ekstrak DA1 kontainer AllInOne (DaInspectorLogic.extractDa1) ---- */
static uint16_t u16le(const uint8_t *b, int off) { return b[off] | (b[off+1]<<8); }
static uint32_t u32le(const uint8_t *b, int off) {
    return b[off] | (b[off+1]<<8) | (b[off+2]<<16) | ((uint32_t)b[off+3]<<24);
}
static int extract_da1(const uint8_t *c, int len, const uint8_t **out,
                       int *out_len, int *sig_len, int *entry_hw) {
    if (len < 18 || memcmp(c, "MTK_DOWNLOAD_AGENT", 18) != 0) return 0;
    if (len < 0x6C + 0xD8) return 0;
    uint32_t soc = u32le(c, 0x68);
    if (soc == 0 || soc > 64) return 0;
    int legacy = (len >= 0x6C + 0xD8 + 2 &&
                  c[0x6C+0xD8] == 0xDA && c[0x6C+0xD8+1] == 0xDA);
    int entry_size = legacy ? 0xD8 : 0xDC;
    for (uint32_t i = 0; i < soc; i++) {
        int off = 0x6C + (int)i * entry_size;
        if (off + entry_size > len) break;
        if (u16le(c, off) != 0xDADA) break;
        int hw = u16le(c, off + 2);
        int regions = u16le(c, off + 0x12);
        int ro = off + 0x14;
        for (int r = 0; r < regions && r < 8; r++) {
            if (ro + 20 > len) break;
            uint32_t offset = u32le(c, ro), length = u32le(c, ro+4);
            uint32_t addr = u32le(c, ro+8), sig = u32le(c, ro+16);
            ro += 20;
            if (addr != 0x00200000) continue;
            if (length == 0 || offset + length > (uint32_t)len) return 0;
            *out = c + offset; *out_len = (int)length;
            *sig_len = (int)sig; *entry_hw = hw;
            return 1;
        }
    }
    return 0;
}
static int send_da_image(const uint8_t *payload, int len, int sig_len, uint32_t addr) {
    if (!send_cmd(0xD7)) return 0;
    if (!write_echo32(addr)) { log_line("SEND_DA: load address echo mismatch - cancelled."); return 0; }
    if (!write_echo32((uint32_t)len)) { log_line("SEND_DA: length echo mismatch - cancelled."); return 0; }
    if (!write_echo32((uint32_t)sig_len)) { log_line("SEND_DA: sig_len echo mismatch - cancelled."); return 0; }
    int status = read_status_le();
    const char *sn = status_name(status);
    log_line("SEND_DA: parameters sent, status=0x%04X%s%s", status & 0xFFFF,
             sn ? " - " : "", sn ? sn : "");
    if (status != 0) {
        log_line("SEND_DA rejected by BROM at the parameter stage - the DA gate is probably closed.");
        return 0;
    }
    int sent = 0;
    while (sent < len) {
        int n = len - sent > 1024 ? 1024 : len - sent;
        if (!io_write(payload + sent, n, 2000)) {
            log_line("SEND_DA: data transfer failed at byte %d.", sent);
            return 0;
        }
        sent += n;
    }
    uint8_t tail[4];
    if (!io_read(tail, 4, 3000)) {
        log_line("SEND_DA: no final answer read after the data was sent - the send is NOT counted as successful.");
        return 0;
    }
    int checksum = tail[0] | (tail[1]<<8);
    int final_status = tail[2] | (tail[3]<<8);
    sn = status_name(final_status);
    log_line("SEND_DA: BROM final answer: checksum=0x%04X, status=0x%04X%s%s",
             checksum, final_status, sn ? " - " : "", sn ? sn : "");
    if (final_status != 0) {
        log_line("SEND_DA REJECTED by BROM at the final stage (status 0x%04X) - DA not accepted, not running.", final_status);
        return 0;
    }
    log_line("SEND_DA: BROM final status OK - DA accepted in SRAM.");
    return 1;
}
static int send_da_classic(const uint8_t *bytes, int len) {
    const uint8_t *payload; int plen, sig, hw;
    if (extract_da1(bytes, len, &payload, &plen, &sig, &hw)) {
        log_line("SEND_DA: AllInOne container detected - DA1 region of HW entry 0x%04X extracted: %d bytes @0x00200000 (sig %d bytes) from a %d-byte file.",
                 hw, plen, sig, len);
        return send_da_image(payload, plen, sig, 0x00200000);
    }
    log_line("SEND_DA: file is not a recognized AllInOne container - sent as-is as a raw DA image (%d bytes, sig 0).", len);
    return send_da_image(bytes, len, 0, 0x00200000);
}
/* enum JUMP_* dideklarasikan di atas action_enter_brom. */
static int jump_da(uint32_t addr) {
    if (!send_cmd(0xD5)) return JUMP_ECHO_MISMATCH;
    uint8_t b[4] = {(uint8_t)(addr>>24),(uint8_t)(addr>>16),(uint8_t)(addr>>8),(uint8_t)addr};
    if (!io_write(b, 4, 1000)) return JUMP_ECHO_MISMATCH;
    uint8_t raw[4];
    if (!io_read(raw, 4, 2000)) {
        log_line("JUMP_DA to 0x%08X: 4-byte reply not read in full - the jump is NOT counted as successful.", addr);
        return JUMP_ECHO_MISMATCH;
    }
    log_line("JUMP_DA to 0x%08X: raw reply bytes: %02X %02X %02X %02X",
             addr, raw[0], raw[1], raw[2], raw[3]);
    uint32_t dword = (raw[0]<<24)|(raw[1]<<16)|(raw[2]<<8)|raw[3];
    int matches = dword == addr;
    log_line("JUMP_DA to 0x%08X: address echo (BE) = 0x%08X - %s.", addr, dword,
             matches ? "matches the target address" : "does NOT match the target address");
    int status = read_word_be(6000);
    const char *sn = status_name(status);
    log_line("JUMP_DA to 0x%08X: tail status (BE) = 0x%04X%s%s.", addr,
             status & 0xFFFF, sn ? " - " : "", sn ? sn : "");
    if (!matches) return JUMP_ECHO_MISMATCH;
    if (status == 0) {
        log_line("JUMP_DA to 0x%08X: echo matches & tail status 0 - jump proven.", addr);
        return JUMP_PROVEN;
    }
    log_line("JUMP_DA to 0x%08X: echo matches, tail status inconclusive - continuing to wait for sync byte 0xC0 as the decider.", addr);
    return JUMP_STATUS_UNPROVEN;
}
static int consume_da_sync(void) {
    uint8_t b;
    if (!io_read(&b, 1, 4000)) {
        log_line("DA sync: no sync byte read within 4000 ms after JUMP_DA.");
        return -1;
    }
    log_line("DA sync: byte 0x%02X read on the same connection after JUMP_DA.", b);
    return b;
}

/* ---- primitif 0xDA + Linecode/Kamakiri2 (port BromClient.kt) ---- */
static uint8_t g_linecode[8];
static int g_linecode_ok = 0;
static int fetch_line_coding(void) {
    if (g_linecode_ok) return 1;
    uint8_t buf[8]; memset(buf, 0, sizeof(buf));
    int n = io_ctrl(0xA1, 0x21, 0, 0, buf, 7, 1000);
    if (n == -2) {
        log_line("Linecode: this path needs raw USB control transfers. On a PC that only works when the device is bound to the WinUSB driver (Zadig), not the VCOM/COM driver. Switch the BROM device to WinUSB for Linecode/Kamakiri2, or use the classic Send DA path over COM.");
        return 0;
    }
    if (n < 0) {
        log_line("Linecode: GET_LINE_CODING failed - the primitive cannot run.");
        return 0;
    }
    memcpy(g_linecode, buf, 8);
    g_linecode[7] = 0;
    g_linecode_ok = 1;
    return 1;
}
static void ctrl_sequence(uint32_t value, int wvalue) {
    if (!fetch_line_coding()) return;
    uint8_t data[12];
    memcpy(data, g_linecode, 8);
    data[8] = value; data[9] = value>>8; data[10] = value>>16; data[11] = value>>24;
    io_ctrl(0x21, 0x20, 0, 0, data, 12, 500);
    uint8_t scratch[9];
    io_ctrl(0x80, 0x06, wvalue, 0, scratch, 9, 500);
}
static int brom_register_access(int mode, uint32_t address, int length,
                                uint8_t *data, int check_status) {
    if (!send_cmd(0xDA)) return -1;
    if (!write_echo32((uint32_t)mode)) { log_line("0xDA: mode echo failed."); return -1; }
    if (!write_echo32(address)) { log_line("0xDA: address echo failed."); return -1; }
    if (!write_echo32((uint32_t)length)) { log_line("0xDA: length echo failed."); return -1; }
    int status = read_status_le();
    if (status != 0) {
        if (status == 0x1A1D)
            log_line("0xDA: status 0x1A1D - Kamakiri2 failed, cache issue (repeat from a fresh BROM session).");
        else
            log_line("0xDA: status 0x%04X at address 0x%08X.", status & 0xFFFF, address);
        return status;
    }
    if (mode == 0 || mode == 2) {
        if (!io_read(data, length, 3000)) {
            log_line("0xDA: read data of %d bytes could not be read.", length);
            return -1;
        }
    } else {
        if (!io_write(data, length, 2000)) {
            log_line("0xDA: failed to write data.");
            return -1;
        }
    }
    if (check_status) {
        int final_status = read_status_le();
        if (final_status != 0) {
            log_line("0xDA: final status 0x%04X.", final_status & 0xFFFF);
            return final_status;
        }
    }
    return 0;
}
static int da_read_write(uint32_t address, int length, uint8_t *data,
                         int is_write, int check_status, int wvalue) {
    uint8_t tmp[4];
    brom_register_access(0, 0, 1, tmp, 1);
    brom_register_access(0, 0x10007000 + 0x50, 4, tmp, 1);
    /* ctrlValsForOp: ptr_da+5,+6,+7 lalu turun; alamat <0x40 satu ekstra */
    ctrl_sequence(0xE4A0 + 5, wvalue);
    ctrl_sequence(0xE4A0 + 6, wvalue);
    ctrl_sequence(0xE4A0 + 7, wvalue);
    if (address < 0x40) {
        ctrl_sequence(0xE4A0 - 2, wvalue);
        ctrl_sequence(0xE4A0 - 3, wvalue);
        ctrl_sequence(0xE4A0 - 4, wvalue);
        ctrl_sequence(0xE4A0 - 5, wvalue);
    } else {
        ctrl_sequence(0xE4A0 - 2, wvalue);
        ctrl_sequence(0xE4A0 - 3, wvalue);
        ctrl_sequence(0xE4A0 - 4, wvalue);
    }
    uint32_t eff = address < 0x40 ? address : address - 0x40;
    return brom_register_access(is_write ? 1 : 0, eff, length, data, check_status);
}
static int da_read(uint32_t addr, int len, uint8_t *out, int wvalue) {
    return da_read_write(addr, len, out, 0, 1, wvalue);
}
static int da_write(uint32_t addr, uint8_t *data, int len, int check, int wvalue) {
    return da_read_write(addr, len, data, 1, check, wvalue);
}
static uint32_t le_u32(const uint8_t *d) {
    return d[0] | (d[1]<<8) | (d[2]<<16) | ((uint32_t)d[3]<<24);
}
/* T1: 0=ALIVE 1=DEAD 2=INCONCLUSIVE */
static int linecode_t1(int wvalue) {
    uint32_t values[2]; int have[2] = {0, 0};
    for (int i = 0; i < 2; i++) {
        uint8_t d[4];
        int st = da_read(0xDFE0, 4, d, wvalue);
        if (st == 0) { values[i] = le_u32(d); have[i] = 1; }
        if (have[i]) log_line("Linecode T1: read 0xDFE0 #%d = 0x%08X", i+1, values[i]);
        else log_line("Linecode T1: read 0xDFE0 #%d = failed", i+1);
    }
    int verdict;
    if (!have[0] || !have[1]) verdict = 2;
    else if (values[0] == 0 && values[1] == 0) verdict = 1;
    else if (values[0] == values[1]) verdict = 0;
    else verdict = 2;
    log_line("Linecode T1: %s",
        verdict == 0 ? "The CDC bug is ALIVE on this unit - the ptr_usbdl value reads consistently. Stage 2 is open."
      : verdict == 1 ? "The CDC bug is NOT alive on this unit (0xDFE0 read = 0) - the Linecode path is dead for this unit."
                     : "Reads inconsistent/failed - no verdict yet. Replug into a fresh BROM session and repeat Stage 1.");
    return verdict;
}
static int linecode_t2(int wvalue) {
    if (!fetch_line_coding()) return 0;
    uint8_t d[4];
    if (da_read(0xDFE0, 4, d, wvalue) != 0) {
        log_line("Linecode T2: ptr_send could not be read - trigger cancelled.");
        return 0;
    }
    uint32_t ptr_send = le_u32(d) + 8;
    log_line("Linecode T2: ptr_send = 0x%08X (+8).", ptr_send);
    uint8_t payload[612];
    memcpy(payload, asset_payload, 612);
    if (da_write(0x100A00, payload, 612, 1, wvalue) != 0) {
        log_line("Linecode T2: payload write to 0x100A00 failed.");
        return 0;
    }
    log_line("Linecode T2: payload of 612 bytes written at 0x100A00.");
    uint8_t addr_bytes[4] = {0x00, 0x0A, 0x10, 0x00};
    da_write(ptr_send, addr_bytes, 4, 0, wvalue);
    log_line("Linecode T2: ptr_send written - BROM should now jump to the payload (defuse).");
    uint8_t pattern[4] = {0xA5, 0x5A, 0xA5, 0x5A};
    if (da_write(0x100A00 + 0x300, pattern, 4, 1, wvalue) != 0) {
        log_line("Linecode T2: SRAM write test failed - defuse not yet proven.");
        return 0;
    }
    uint8_t back[4];
    int ok = da_read(0x100A00 + 0x300, 4, back, wvalue) == 0 &&
             memcmp(back, pattern, 4) == 0;
    log_line(ok ? "Linecode T2: SRAM write-read test PASSED - BROM defused, register access fully alive."
                : "Linecode T2: SRAM write-read test FAILED - trigger not yet proven; the device may be hung (power cycle) or defuse is not active.");
    return ok;
}
/* Kamakiri2: 0=OK 1=GAGAL 2=TRANSPORT */
static int kamakiri_run(int wvalue) {
    char sha[65];
    sha256_hex(asset_payload, asset_payload_len, sha);
    if (asset_payload_len != 612 ||
        strcmp(sha, "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03") != 0) {
        log_line("Kamakiri2 FAILED: payload %u bytes SHA-256 %s is not pinned.",
                 asset_payload_len, sha);
        return 1;
    }
    log_line("Kamakiri2: progress - payload verified (612 bytes), loading to 0x00100A00.");
    if (!fetch_line_coding()) {
        log_line("Kamakiri2 FAILED: line coding could not be read - transport not ready.");
        return 2;
    }
    uint8_t d[4];
    if (da_read(0xDFE0, 4, d, wvalue) != 0) {
        log_line("Kamakiri2 FAILED: ptr_send (0xDFE0) could not be read - transport not answering.");
        return 2;
    }
    uint32_t ptr_send = le_u32(d) + 8;
    log_line("Kamakiri2: progress - ptr_send = 0x%08X (+8).", ptr_send);
    uint8_t payload[612];
    memcpy(payload, asset_payload, 612);
    if (da_write(0x100A00, payload, 612, 1, wvalue) != 0) {
        log_line("Kamakiri2 FAILED: payload write to 0x00100A00 failed.");
        return 1;
    }
    log_line("Kamakiri2: progress - payload written, pointing ptr_send.");
    uint8_t addr_bytes[4] = {0x00, 0x0A, 0x10, 0x00};
    da_write(ptr_send, addr_bytes, 4, 0, wvalue);
    static const uint8_t hs[4] = {0xA0, 0x0A, 0x50, 0x05};
    static const uint8_t hs_echo[4] = {0x5F, 0xF5, 0xAF, 0xFA};
    static const uint8_t ack_wire[4] = {0xA1, 0xA2, 0xA3, 0xA4};
    if (!io_write(hs, 4, 2000)) {
        log_line("Kamakiri2 FAILED: payload handshake could not be sent (transport).");
        return 2;
    }
    uint8_t echo[4];
    if (!io_read(echo, 4, 3000)) {
        log_line("Kamakiri2: handshake echo could not be read (TRANSPORT).");
        return 2;
    }
    log_line("Kamakiri2: progress - handshake echo %02X %02X %02X %02X.",
             echo[0], echo[1], echo[2], echo[3]);
    if (memcmp(echo, hs_echo, 4) != 0) return 1;
    uint8_t ack[4];
    if (!io_read(ack, 4, 3000)) return 2;
    log_line("Kamakiri2: progress - payload ACK %02X %02X %02X %02X.",
             ack[0], ack[1], ack[2], ack[3]);
    return memcmp(ack, ack_wire, 4) == 0 ? 0 : 1;
}

/* ================= Aksi ================= */
static void disconnect_all(void) {
    da_detach();
    transport_close();
    g_stage = STAGE_NONE;
    ladder_reset();
    g_linecode_ok = 0;
    log_line("Session closed. Ladder reset to zero.");
    set_status("Disconnected. Click Start Monitor, then plug in the phone.");
}
static int connect_found(int transport_kind, const char *id, int pid) {
    int stage = pid == 0x0003 ? STAGE_BROM : STAGE_PRELOADER;
    int ok = transport_kind == TR_COM ? open_com(id) : open_winusb(id);
    if (!ok) {
        static char last_fail[512] = "";
        if (strcmp(last_fail, id) != 0) {
            strncpy(last_fail, id, sizeof(last_fail) - 1);
            log_line("Could not open %s (Windows error %lu). Still watching; replug or check the driver.",
                     id, GetLastError());
        }
        return 0;
    }
    g_stage = stage;
    g_linecode_ok = 0;
    ladder_reset();
    log_line("Connected: %s stage %s via %s.", id, stage_name(stage),
             transport_kind == TR_COM ? "COM port (VCOM driver)" : "WinUSB");
    set_status("Connected %s (%s). Handshake...", id, stage_name(stage));
    if (!brom_handshake(stage)) {
        set_status("Handshake failed. Unplug the cable and start a new session.");
        return 0;
    }
    g_handshake_ok = 1;
    set_status("Handshake OK (%s). Running the read-only test...", stage_name(stage));
    run_read_only();
    if (g_stage == STAGE_BROM)
        set_status("BROM 0x0003 is active. Click Run Kamakiri2.");
    else
        set_status(g_hw_code == 0x0989
            ? "MT6833 preloader 0x2000. For BROM: click Enter BROM (Test), keep USB plugged in."
            : "Connected. HW code is not proven MT6833; see the log.");
    return 1;
}
static DWORD WINAPI watch_thread(LPVOID unused) {
    (void)unused;
    static char last_seen[512] = "";
    while (g_watching && g_transport == TR_NONE) {
        /* WinUSB diutamakan (jalur Kamakiri/Linecode), tapi hanya perangkat
           yang drivernya benar-benar WinUSB. Kalau tidak ada, jalur COM. */
        UsbDev usb[8];
        int nu = list_winusb_devices(usb, 8);
        if (nu > 0) {
            if (strcmp(last_seen, usb[0].path) != 0) {
                strncpy(last_seen, usb[0].path, sizeof(last_seen) - 1);
                log_line("MediaTek device caught (WinUSB): VID 0x0E8D PID 0x%04X.", usb[0].pid);
            }
            g_busy = 1;
            int ok = connect_found(TR_WINUSB, usb[0].path, usb[0].pid);
            g_busy = 0;
            if (ok || g_transport != TR_NONE) { g_watching = 0; return 0; }
            Sleep(400);
            continue;
        }
        ComPort ports[32];
        int np = list_com_ports(ports, 32);
        for (int i = 0; i < np; i++) {
            if (ports[i].vid == 0x0E8D &&
                (ports[i].pid == 0x0003 || ports[i].pid == 0x2000)) {
                if (strcmp(last_seen, ports[i].port) != 0) {
                    strncpy(last_seen, ports[i].port, sizeof(last_seen) - 1);
                    log_line("MediaTek port caught: %s VID 0x0E8D PID 0x%04X (COM driver).",
                             ports[i].port, ports[i].pid);
                }
                g_busy = 1;
                int ok = connect_found(TR_COM, ports[i].port, ports[i].pid);
                g_busy = 0;
                if (ok || g_transport != TR_NONE) { g_watching = 0; return 0; }
                break;
            }
        }
        Sleep(400);
    }
    return 0;
}
/* Rantai otomatis sesudah 0xC0: attach + sync + storage (T3a). */
static int auto_da_chain(void) {
    if (!da_attach(1)) {
        log_line("Auto chain: the DA session could not be attached.");
        return 0;
    }
    if (!da_sync_storage()) {
        log_line("Stage 3a (auto chain) did not pass - see the DA session log.");
        return 0;
    }
    g_t3a = 1;
    log_line("Stage 3a PASSED (auto chain after jump): DA is alive, storage info read.");
    return 1;
}
static const uint8_t *current_da(int *len) {
    if (g_da_file) { *len = g_da_file_len; return g_da_file; }
    *len = (int)asset_da_classic_len;
    return asset_da_classic;
}
static void action_send_da(void) {
    if (!g_handshake_ok) { log_line("Send DA: no session. Click Start Monitor, then plug in the phone."); return; }
    int len; const uint8_t *bytes = current_da(&len);
    char sha[65]; sha256_hex(bytes, len, sha);
    int pinned = strcmp(sha, "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02") == 0;
    /* classicDaVerdict AIO */
    if (g_stage != STAGE_BROM && g_stage != STAGE_PRELOADER) {
        log_line("Send DA rejected: this session is not BROM/preloader.");
        return;
    }
    if (g_stage == STAGE_PRELOADER && !pinned && !g_t2) {
        log_line("Send DA rejected: from a PRELOADER session only the pinned MT6833_2.bin hash (fd05df0a...) is accepted. Current file SHA-256 %s.", sha);
        return;
    }
    char msg[1024];
    snprintf(msg, sizeof(msg),
        "Send DA now?\n\nFile: %s\nDestination: target RAM via %s.\n%s\n\n"
        "Last gate (Read-Only Test): %s\n\n"
        "DA is only loaded into SRAM; no flash write. To end the session: unplug the cable.",
        g_da_name, g_stage == STAGE_PRELOADER ? "preloader" : "BROM",
        g_t2 ? "LINECODE LADDER ACTIVE: the DA1 sent is hash-bound to the patched DA2."
             : "",
        g_config_raw >= 0 ? "already read, see the log" : "not read in this session");
    if (MessageBoxA(g_hwnd, msg, "Send DA now?", MB_YESNO | MB_ICONWARNING) != IDYES)
        return;
    /* Rantai menyembuhkan diri: maks 3 percobaan sebelum 0xC0. */
    for (int attempt = 1; attempt <= 3; attempt++) {
        if (attempt > 1)
            log_line("DA Chain: retrying SEND_DA - attempt %d/3...", attempt);
        int sent;
        if (g_t2) {
            uint8_t *da1 = NULL, *da2 = NULL;
            int da1_len = 0, da1_sig = 0, da2_len = 0, da2_sig = 0;
            if (dapatch_ladder_extract(bytes, len, &da1, &da1_len, &da1_sig,
                                       &da2, &da2_len, &da2_sig)) {
                log_line("SEND_DA (Linecode ladder): hash-bound DA1 %d bytes @0x00200000, sig %d bytes.", da1_len, da1_sig);
                sent = send_da_image(da1, da1_len, da1_sig, 0x00200000);
                free(da1); free(da2);
            } else {
                log_line("LINECODE LADDER: this file was rejected for the ladder - sending the classic DA1. DA2 upload needs MT6833_2.bin.");
                sent = send_da_classic(bytes, len);
            }
        } else {
            sent = send_da_classic(bytes, len);
        }
        if (!sent) {
            log_line("SEND_DA not accepted - details in the log.");
            continue;
        }
        int jump = jump_da(0x00200000);
        if (jump == JUMP_ECHO_MISMATCH) {
            log_line("DA sent, JUMP_DA not OK - see the log.");
            continue;
        }
        int sync = consume_da_sync();
        if (sync != 0xC0) {
            log_line("DA sent, but the DA alive sign (byte 0xC0) could not be read. Details in the log.");
            continue;
        }
        if (g_t2) g_da_jumped = 1; else g_classic_jumped = 1;
        log_line("DA JUMPED and sync byte 0xC0 read on the same connection - DA is alive.");
        if (auto_da_chain())
            set_status("DA is alive; Stage 3a passed automatically. Send the log.");
        else
            set_status("DA is alive (0xC0), but Stage 3a did not pass. Send the log.");
        return;
    }
    set_status("DA chain failed after 3 attempts. See the log; unplug the cable for a new session.");
}
static void action_kamakiri(void) {
    if (!g_handshake_ok || g_stage != STAGE_BROM) {
        log_line("Kamakiri2 gate rejected: %s",
            g_stage == STAGE_PRELOADER
            ? "Needs BROM (0x0003). A preloader session is not enough - use a unit that dropped into BROM on its own."
            : "No live BROM session yet - connect the target in BROM mode first.");
        return;
    }
    if (g_hw_code >= 0 && g_hw_code != 0x0989) {
        log_line("Kamakiri2 gate rejected: HW code 0x%04X, not 0x0989.", g_hw_code);
        return;
    }
    uint8_t *da1 = NULL, *da2 = NULL;
    int da1_len = 0, da1_sig = 0, da2_len = 0, da2_sig = 0;
    if (!dapatch_pair_extract(asset_da_pair, (int)asset_da_pair_len,
                              &da1, &da1_len, &da1_sig, &da2, &da2_len, &da2_sig)) {
        log_line("Kamakiri2 gate rejected: the embedded pair container did not pass verification.");
        return;
    }
    free(da2);
    if (MessageBoxA(g_hwnd,
        "BROM Patch (Kamakiri2) - Experimental\n\n"
        "Only for a unit that is ALREADY in BROM (0x0003). "
        "A preloader session is not enough.\n\n"
        "Order: 612-byte payload to SRAM -> handshake + ACK -> SEND_DA with the paired DA1 -> "
        "JUMP_DA -> automatic Stage 3a chain.\n\n"
        "The preloader is not touched. No crash command. DA1 stays in SRAM.\n"
        "This path has never been run on any device. Continue?",
        "BROM Patch (Kamakiri2)", MB_YESNO | MB_ICONWARNING) != IDYES) {
        free(da1);
        return;
    }
    log_line("Kamakiri2: starting - BROM 0x0003 session, pair verified, payload pinned.");
    int verdict = kamakiri_run(g_t1_wvalue);
    if (verdict != 0) {
        log_line("Kamakiri2 FAILED (%s).", verdict == 2 ? "TRANSPORT" : "FAILED");
        set_status("Kamakiri2 failed. See the log.");
        free(da1);
        return;
    }
    log_line("Kamakiri2 PASSED: payload answered - handshake + ACK match.");
    log_line("SEND_DA (Kamakiri2 pair): DA1 region of %d bytes @0x00200000, sig %d bytes - sent as-is.", da1_len, da1_sig);
    int sent = send_da_image(da1, da1_len, da1_sig, 0x00200000);
    free(da1);
    if (!sent) {
        log_line("Kamakiri2 FAILED: pair SEND_DA rejected by BROM - DA1 not accepted.");
        return;
    }
    int jump = jump_da(0x00200000);
    if (jump == JUMP_ECHO_MISMATCH) {
        log_line("Kamakiri2 FAILED: DA1 sent, JUMP_DA not OK.");
        return;
    }
    int sync = consume_da_sync();
    if (sync != 0xC0) {
        log_line("Kamakiri2 FAILED: DA1 sent and jumped, but byte 0xC0 could not be read.");
        return;
    }
    g_classic_jumped = 1;
    log_line("Kamakiri2: DA1 jumped and byte 0xC0 read - attaching the DA session automatically.");
    if (auto_da_chain())
        set_status("Kamakiri2 passed + automatic Stage 3a. DA is alive; send the log.");
    else
        set_status("Kamakiri2: DA1 jumped, but Stage 3a did not pass. See the log.");
}
static void action_t1(void) {
    if (!g_handshake_ok || g_stage != STAGE_BROM || g_hw_code != 0x0989) {
        log_line("Linecode Stage 1 locked: needs a BROM 0x0003 session + handshake + HW code 0x0989 read from the BROM session.");
        return;
    }
    int verdict = linecode_t1(0x02FF);
    g_t1_wvalue = 0x02FF;
    if (verdict == 2) {
        log_line("Linecode T1 inconclusive with wValue 0x02FF - trying fallback 0x0200.");
        verdict = linecode_t1(0x0200);
        if (verdict == 0) g_t1_wvalue = 0x0200;
    }
    if (verdict == 0) {
        g_t1 = 1;
        set_status("Stage 1 passed. Stage 2 is open.");
    }
}
static void action_t2(void) {
    if (!g_t1 || g_t2) {
        log_line("Linecode Stage 2 is locked until Stage 1 passes in the same session.");
        return;
    }
    if (MessageBoxA(g_hwnd,
        "Linecode Stage 2 - warning\n\n"
        "This stage WRITES to the running BROM session memory (SRAM): payload to 0x100A00 "
        "and the execution pointer is redirected there.\n\n"
        "This write only lives in the current BROM session; it does not write flash, "
        "is not permanent, and disappears when power is removed. A failure in the middle "
        "leaves the phone hanging in BROM; power-cycle to recover.\n\n"
        "This stage has never been tested on any phone. Continue?",
        "Linecode Stage 2", MB_YESNO | MB_ICONWARNING) != IDYES)
        return;
    if (linecode_t2(g_t1_wvalue)) {
        g_t2 = 1;
        set_status("Stage 2 passed. The Send DA ladder is open.");
    } else {
        set_status("Stage 2 is not proven. See the log.");
    }
}

/* ================= GUI ================= */
enum {
    ID_WATCH = 101, ID_DISCONNECT, ID_READONLY, ID_SELECT_DA, ID_SEND_DA,
    ID_KAMAKIRI, ID_T1, ID_T2, ID_DA_CONNECT, ID_DA_SYNC, ID_DA2,
    ID_PART_DA1, ID_PART_DA1_V2, ID_DEVINFO, ID_BACKUP_NVRAM,
    ID_BACKUP_NVDATA, ID_CHECK_DA, ID_HOWTO, ID_DIAGNOSIS, ID_FIRMWARE,
    ID_LOG_FOLDER, ID_ENTER_BROM, ID_DUMP_PRELOADER, ID_PROBE_BROM
};
typedef struct { int id; const char *label; } Btn;
static const Btn g_buttons[] = {
    {ID_WATCH, "Start Monitor"},
    {ID_DUMP_PRELOADER, "Dump Preloader"},
    {ID_ENTER_BROM, "Enter BROM (Test)"},

    {ID_KAMAKIRI, "Run Kamakiri2"},
    {ID_PROBE_BROM, "Read BROM Registers"},
    {ID_DISCONNECT, "Disconnect"},

    {ID_HOWTO, "Guide"},
};
#define N_BUTTONS (sizeof(g_buttons)/sizeof(g_buttons[0]))
static HWND g_btnwnd[N_BUTTONS];

static uint8_t *read_whole_file(const char *path, int *len_out) {
    FILE *f = fopen(path, "rb");
    if (!f) return NULL;
    fseek(f, 0, SEEK_END);
    long n = ftell(f);
    fseek(f, 0, SEEK_SET);
    uint8_t *buf = malloc(n > 0 ? n : 1);
    if (n > 0 && fread(buf, 1, n, f) != (size_t)n) { fclose(f); free(buf); return NULL; }
    fclose(f);
    *len_out = (int)n;
    return buf;
}
static int pick_file(char *path_out, int path_size) {
    OPENFILENAMEA ofn; memset(&ofn, 0, sizeof(ofn));
    ofn.lStructSize = sizeof(ofn);
    ofn.hwndOwner = g_hwnd;
    ofn.lpstrFilter = "DA bin (*.bin)\0*.bin\0All files\0*.*\0";
    ofn.lpstrFile = path_out;
    ofn.nMaxFile = path_size;
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST;
    return GetOpenFileNameA(&ofn);
}
static void save_backup(const char *partition) {
    if (!g_t3b) {
        log_line("Backup locked: needs Stage 3b in this DA session (PGPT read from DA2).");
        return;
    }
    char dir[MAX_PATH];
    GetModuleFileNameA(NULL, dir, MAX_PATH);
    char *slash = strrchr(dir, '\\');
    if (slash) *slash = 0;
    char path[MAX_PATH];
    SYSTEMTIME st; GetLocalTime(&st);
    snprintf(path, sizeof(path), "%s\\backup-%s-%04d%02d%02d-%02d%02d%02d.bin",
             dir, partition, st.wYear, st.wMonth, st.wDay,
             st.wHour, st.wMinute, st.wSecond);
    if (da_backup_partition(partition, path))
        log_line("Backup %s saved: %s", partition, path);
    else
        log_line("Backup %s failed - see the DA session log.", partition);
}
static DWORD WINAPI action_thread(LPVOID arg) {
    int id = (int)(INT_PTR)arg;
    switch (id) {
        case ID_DISCONNECT: disconnect_all(); break;
        case ID_READONLY:
            if (!g_handshake_ok) log_line("Read-Only Test: no session. Click Start Monitor, then plug in the phone.");
            else run_read_only();
            break;
        case ID_ENTER_BROM: action_enter_brom(); break;
        case ID_DUMP_PRELOADER: dump_preloader(); break;
        case ID_PROBE_BROM: probe_brom_registers(); break;
        case ID_SEND_DA: action_send_da(); break;
        case ID_KAMAKIRI: action_kamakiri(); break;
        case ID_T1: action_t1(); break;
        case ID_T2: action_t2(); break;
        case ID_DA_CONNECT:
            if (da_attach(0)) log_line("DA Session: attached. Next: Sync + Storage Info.");
            else log_line("DA Session: could not attach - DA must have jumped and answered 0xC0 on this connection.");
            break;
        case ID_DA_SYNC:
            if (!(g_da_jumped || g_classic_jumped))
                log_line("Sync + Storage Info locked: needs a DA jump in this session first.");
            else if (da_sync_storage()) {
                g_t3a = 1;
                set_status("Stage 3a passed. Upload DA2 is open.");
            }
            break;
        case ID_DA2:
            if (!g_t3a) log_line("Upload DA2 locked: needs Stage 3a first.");
            else if (da_upload_da2_partition()) {
                g_t3b = 1;
                set_status("Stage 3b passed. Backup NVRAM/NVDATA is open.");
            }
            break;
        case ID_PART_DA1: da_partition_da1(0); break;
        case ID_PART_DA1_V2: da_partition_da1(1); break;
        case ID_DEVINFO: da_devinfo_probe(); break;
        case ID_BACKUP_NVRAM: save_backup("nvram"); break;
        case ID_BACKUP_NVDATA: save_backup("nvdata"); break;
        case ID_HOWTO: offline_how_to_enter_brom_text(); break;
        case ID_DIAGNOSIS: offline_brick_diagnosis_text(); break;
        case ID_FIRMWARE: offline_firmware_versions_text(); break;
    }
    g_busy = 0;
    return 0;
}
static void layout(HWND hwnd) {
    RECT rc; GetClientRect(hwnd, &rc);
    int w = rc.right, h = rc.bottom;
    MoveWindow(g_status, 12, 10, w - 24, 24, TRUE);
    int cols = 3, bw = (w - 24 - (cols - 1) * 8) / cols, bh = 48;
    int rows = (N_BUTTONS + cols - 1) / cols;
    for (size_t i = 0; i < N_BUTTONS; i++) {
        int x = 12 + (i % cols) * (bw + 8);
        int y = 42 + (i / cols) * (bh + 8);
        MoveWindow(g_btnwnd[i], x, y, bw, bh, TRUE);
    }
    int log_y = 42 + rows * (bh + 8) + 4;
    MoveWindow(g_log, 12, log_y, w - 24, h - log_y - 12, TRUE);
}
static LRESULT CALLBACK wnd_proc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
        case WM_CREATE: {
            g_status = CreateWindowA("STATIC",
                "Ready. Click Start Monitor, then plug in the dead phone.",
                WS_CHILD | WS_VISIBLE, 12, 10, 800, 24,
                hwnd, NULL, NULL, NULL);
            for (size_t i = 0; i < N_BUTTONS; i++)
                g_btnwnd[i] = CreateWindowA("BUTTON", g_buttons[i].label,
                    WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 0, 0, 100, 46,
                    hwnd, (HMENU)(INT_PTR)g_buttons[i].id, NULL, NULL);
            g_log = CreateWindowA("EDIT", "",
                WS_CHILD | WS_VISIBLE | WS_VSCROLL | ES_MULTILINE |
                ES_READONLY | ES_AUTOVSCROLL,
                12, 300, 800, 300, hwnd, NULL, NULL, NULL);
            HFONT font = CreateFontA(-15, 0, 0, 0, FW_NORMAL, 0, 0, 0,
                DEFAULT_CHARSET, 0, 0, DEFAULT_QUALITY,
                FF_DONTCARE, "Consolas");
            SendMessageA(g_log, WM_SETFONT, (WPARAM)font, TRUE);
            HFONT sfont = CreateFontA(-17, 0, 0, 0, FW_BOLD, 0, 0, 0,
                DEFAULT_CHARSET, 0, 0, DEFAULT_QUALITY,
                FF_DONTCARE, "Segoe UI");
            SendMessageA(g_status, WM_SETFONT, (WPARAM)sfont, TRUE);
            layout(hwnd);
            return 0;
        }
        case WM_SIZE: layout(hwnd); return 0;
        case WM_CTLCOLORSTATIC: {
            SetBkColor((HDC)wp, RGB(18, 18, 18));
            SetTextColor((HDC)wp, RGB(240, 240, 240));
            static HBRUSH bg;
            if (!bg) bg = CreateSolidBrush(RGB(18, 18, 18));
            return (LRESULT)bg;
        }
        case WM_CTLCOLOREDIT: {
            SetBkColor((HDC)wp, RGB(26, 26, 26));
            SetTextColor((HDC)wp, RGB(220, 220, 220));
            static HBRUSH bg;
            if (!bg) bg = CreateSolidBrush(RGB(26, 26, 26));
            return (LRESULT)bg;
        }
        case WM_DRAWITEM: {
            DRAWITEMSTRUCT *di = (DRAWITEMSTRUCT *)lp;
            int pressed = (di->itemState & ODS_SELECTED) != 0;
            HBRUSH fill = CreateSolidBrush(pressed ? RGB(58, 58, 58) : RGB(38, 38, 38));
            FillRect(di->hDC, &di->rcItem, fill);
            DeleteObject(fill);
            HPEN pen = CreatePen(PS_SOLID, 1, RGB(70, 70, 70));
            HPEN oldpen = (HPEN)SelectObject(di->hDC, pen);
            HBRUSH oldbr = (HBRUSH)SelectObject(di->hDC, GetStockObject(NULL_BRUSH));
            Rectangle(di->hDC, di->rcItem.left, di->rcItem.top,
                      di->rcItem.right, di->rcItem.bottom);
            SelectObject(di->hDC, oldpen);
            SelectObject(di->hDC, oldbr);
            DeleteObject(pen);
            char text[128];
            GetWindowTextA(di->hwndItem, text, sizeof(text));
            SetBkMode(di->hDC, TRANSPARENT);
            SetTextColor(di->hDC, RGB(240, 240, 240));
            HFONT bf = CreateFontA(-16, 0, 0, 0, FW_BOLD, 0, 0, 0,
                DEFAULT_CHARSET, 0, 0, DEFAULT_QUALITY, FF_DONTCARE, "Segoe UI");
            HFONT oldf = (HFONT)SelectObject(di->hDC, bf);
            DrawTextA(di->hDC, text, -1, &di->rcItem,
                      DT_CENTER | DT_VCENTER | DT_SINGLELINE);
            SelectObject(di->hDC, oldf);
            DeleteObject(bf);
            return TRUE;
        }

        case WM_APP_LOG: {
            char *line = (char *)lp;
            SendMessageA(g_log, WM_SETREDRAW, FALSE, 0);
            int len = GetWindowTextLengthA(g_log);
            if (len > 60000) { /* buang separuh awal, file log tetap utuh */
                SendMessageA(g_log, EM_SETSEL, 0, len / 2);
                SendMessageA(g_log, EM_REPLACESEL, FALSE, (LPARAM)"");
                len = GetWindowTextLengthA(g_log);
            }
            SendMessageA(g_log, EM_SETSEL, len, len);
            SendMessageA(g_log, EM_REPLACESEL, FALSE, (LPARAM)line);
            SendMessageA(g_log, EM_REPLACESEL, FALSE, (LPARAM)"\r\n");
            SendMessageA(g_log, WM_SETREDRAW, TRUE, 0);
            InvalidateRect(g_log, NULL, FALSE);
            SendMessageA(g_log, WM_VSCROLL, SB_BOTTOM, 0);
            free(line);
            return 0;
        }
        case WM_APP_STATUS: {
            char *s = (char *)lp;
            SetWindowTextA(g_status, s);
            free(s);
            return 0;
        }
        case WM_COMMAND: {
            int id = LOWORD(wp);
            if (id == ID_WATCH) {
                if (g_transport != TR_NONE) {
                    log_line("Already connected. Disconnect first for a new session.");
                    return 0;
                }
                if (g_watching) { g_watching = 0; set_status("Monitoring stopped."); return 0; }
                g_watching = 1;
                set_status("Watching for a MediaTek device... plug in the phone now.");
                log_line("Monitor started. A BROM donor shows 0E8D:0003; a healthy phone shows 0E8D:2000 (preloader) briefly and the session is held.");
                log_line("COM path = VCOM driver. WinUSB path = WinUSB/Zadig driver.");
                CreateThread(NULL, 0, watch_thread, NULL, 0, NULL);
                return 0;
            }
            if (id == ID_SELECT_DA || id == ID_CHECK_DA) {
                char path[MAX_PATH] = "";
                if (!pick_file(path, MAX_PATH)) return 0;
                int len = 0;
                uint8_t *data = read_whole_file(path, &len);
                if (!data) { log_line("File could not be read: %s", path); return 0; }
                if (id == ID_SELECT_DA) {
                    free(g_da_file);
                    g_da_file = data; g_da_file_len = len;
                    const char *base = strrchr(path, '\\');
                    strncpy(g_da_name, base ? base + 1 : path, sizeof(g_da_name) - 1);
                    char sha[65]; sha256_hex(data, len, sha);
                    log_line("DA file selected: %s (%d bytes) SHA-256 %s", g_da_name, len, sha);
                } else {
                    const char *base = strrchr(path, '\\');
                    offline_check_da(data, len, base ? base + 1 : path);
                    free(data);
                }
                return 0;
            }
            if (g_busy) return 0;
            g_busy = 1;
            CreateThread(NULL, 0, action_thread, (LPVOID)(INT_PTR)id, 0, NULL);
            return 0;
        }
        case WM_DESTROY:
            g_watching = 0;
            transport_close();
            if (g_logfile) fclose(g_logfile);
            PostQuitMessage(0);
            return 0;
    }
    return DefWindowProcA(hwnd, msg, wp, lp);
}
int WINAPI WinMain(HINSTANCE inst, HINSTANCE prev, LPSTR cmd, int show) {
    (void)prev; (void)cmd;
    InitializeCriticalSection(&g_logcs);
    char dir[MAX_PATH];
    GetModuleFileNameA(NULL, dir, MAX_PATH);
    char *slash = strrchr(dir, '\\');
    if (slash) *slash = 0;
    char logdir[MAX_PATH];
    snprintf(logdir, sizeof(logdir), "%s\\logs", dir);
    CreateDirectoryA(logdir, NULL);
    SYSTEMTIME st; GetLocalTime(&st);
    snprintf(g_logpath, sizeof(g_logpath),
             "%s\\aio-brom-pc-%04d%02d%02d-%02d%02d%02d.txt",
             logdir, st.wYear, st.wMonth, st.wDay, st.wHour, st.wMinute, st.wSecond);
    g_logfile = fopen(g_logpath, "a");

    WNDCLASSA wc; memset(&wc, 0, sizeof(wc));
    wc.lpfnWndProc = wnd_proc;
    wc.hInstance = inst;
    wc.lpszClassName = "AioBromPc";
    wc.hbrBackground = CreateSolidBrush(RGB(18, 18, 18));
    wc.hCursor = LoadCursor(NULL, IDC_ARROW);
    RegisterClassA(&wc);
    g_hwnd = CreateWindowA("AioBromPc", "AIO BROM PC - P661N (Simple)",
        WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, 1000, 700,
        NULL, NULL, inst, NULL);
    ShowWindow(g_hwnd, show);
    UpdateWindow(g_hwnd);
    log_line("AIO BROM PC - P661N (Simple). Built by @Evenimaycry7");
    log_line("Embedded: classic DA, paired DA container, Kamakiri2 payload.");
    log_line("Log file: %s", g_logpath);
    log_line("Click Start Monitor BEFORE plugging in the phone.");
    log_line("Buttons: Start Monitor, Dump Preloader, Enter BROM (Test), Run Kamakiri2, Read BROM Registers, Disconnect, Guide.");
    log_line("Safety: no erase, no partition write. Dump and register read are read-only.");
    MSG m;
    while (GetMessageA(&m, NULL, 0, 0) > 0) {
        TranslateMessage(&m);
        DispatchMessageA(&m);
    }
    return 0;
}
