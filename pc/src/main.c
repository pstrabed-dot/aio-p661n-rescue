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
static char g_da_name[260] = "MT6833_2.bin (tertanam di aplikasi)";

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
    if (!write_echo32(addr)) { log_line("READ32: alamat 0x%08X tidak digemakan.", addr); return 0; }
    if (!write_echo32(dwords)) { log_line("READ32: jumlah dword tidak digemakan."); return 0; }
    int status = read_word_be(3000);
    if (status < 0 || status > 0xFF) {
        log_line("READ32: status 0x%04X untuk 0x%08X ditolak (di luar whitelist).", status & 0xFFFF, addr);
        return 0;
    }
    int total = (int)(dwords * 4);
    if (!io_read(out, total, timeout_ms)) {
        log_line("READ32: data 0x%08X tidak terbaca (timeout).", addr);
        return 0;
    }
    int status2 = read_word_be(3000);
    if (status2 < 0 || status2 > 0xFF) {
        log_line("READ32: status penutup 0x%04X untuk 0x%08X.", status2 & 0xFFFF, addr);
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

static void save_buffer_with_sha(const char *path, const uint8_t *data, int len) {
    FILE *f = fopen(path, "wb");
    if (!f) { log_line("Tidak bisa menulis file: %s", path); return; }
    if (len > 0 && fwrite(data, 1, (size_t)len, f) != (size_t)len) {
        fclose(f);
        log_line("Gagal menulis utuh: %s", path);
        return;
    }
    fclose(f);
    char sha[65]; sha256_hex(data, (size_t)len, sha);
    log_line("Tersimpan: %s (%d byte)", path, len);
    log_line("SHA-256: %s", sha);
}

/* Dump preloader dari RAM. Algoritma yang dipakai mtkclient
   (mtk_da_handler.dump_preloader_ram): baca 64 KB di 0x00200000, cari
   pola 4D 4D 4D 01 38 00 00 00, panjang di +0x20, lalu baca sisanya.
   Ini BACA-SAJA: tidak ada SEND_DA, WRITE32, atau reset. */
static void dump_preloader(void) {
    if (!g_handshake_ok) {
        log_line("Dump Preloader: belum ada sesi. Mulai Pantau lalu colok HP dulu.");
        return;
    }
    if (g_stage != STAGE_PRELOADER && g_stage != STAGE_BROM) {
        log_line("Dump Preloader: sesi ini bukan preloader/BROM.");
        return;
    }
    uint8_t *head = malloc(0x10000);
    if (!head) { log_line("Dump Preloader: memori tidak cukup."); return; }
    log_line("Dump Preloader: membaca 64 KB di 0x00200000 (baca-saja)...");
    if (!read32_block(0x00200000, 0x10000 / 4, head, 15000)) {
        log_line("Dump Preloader: blok awal gagal dibaca. Tidak ada yang ditulis ke perangkat.");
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
        log_line("Dump Preloader: pola header tidak ditemukan di 0x00200000.");
        snprintf(outpath, sizeof(outpath), "%s\\preloader-ram-probe-%04d%02d%02d-%02d%02d%02d.bin",
                 base, st.wYear, st.wMonth, st.wDay, st.wHour, st.wMinute, st.wSecond);
        save_buffer_with_sha(outpath, head, 0x10000);
        log_line("64 KB probe disimpan untuk analisis offline. Kirim file ini + log.");
        free(head);
        return;
    }
    uint32_t length = le_u32(head + idx + 0x20);
    log_line("Dump Preloader: header ditemukan di offset 0x%X, field panjang 0x%X (%u byte).",
             idx, length, length);
    if (length < 0x1000 || length > 0x800000) {
        log_line("Dump Preloader: panjang tidak masuk akal - berhenti, tidak ada yang ditulis ke perangkat.");
        free(head);
        return;
    }
    uint8_t *data = malloc((size_t)length + 4);
    if (!data) { free(head); log_line("Dump Preloader: memori tidak cukup."); return; }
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
            log_line("Dump Preloader: berhenti di 0x%X dari 0x%X - hasil parsial.", pos, length);
            break;
        }
        int got = dwords * 4;
        if ((uint32_t)(pos + got) > length) got = (int)(length - (uint32_t)pos);
        pos += got;
        if (pos % (64 * 1024) < 512)
            log_line("Dump Preloader: %d / %u byte...", pos, length);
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
            if (n > 0) log_line("Nama di header preloader: %s", name);
            break;
        }
    }
    free(data);
    if ((uint32_t)pos < length)
        log_line("Dump Preloader: parsial %d dari %u byte. Kirim file + log; sisanya dicari offline.", pos, length);
    else
        log_line("Dump Preloader: selesai. Kirim file .bin + SHA-256 + log untuk analisis alamat BOOT_MISC0.");
}

/* Probe register kandidat BROM. BACA-SAJA; tidak menulis register. */
static void probe_brom_registers(void) {
    if (!g_handshake_ok) {
        log_line("Probe Register: belum ada sesi. Mulai Pantau lalu colok HP dulu.");
        return;
    }
    static const uint32_t addrs[] = {
        0x1001A080, 0x1001A100, 0x1001A108,
        0x10000818, 0x10007000, 0x10007008
    };
    log_line("Probe Register BROM (baca-saja) - kandidat dari mtkclient/exploit_handler:");
    for (size_t i = 0; i < sizeof(addrs)/sizeof(addrs[0]); i++) {
        uint8_t b[4];
        if (read32_block(addrs[i], 1, b, 2500)) {
            uint32_t v = le_u32(b);
            log_line("  0x%08X = 0x%08X", addrs[i], v);
            if (addrs[i] == 0x1001A080 && (v & 0xFFFF0000u) == 0x444C0000u)
                log_line("    -> magic 0x444C0000 terlihat: kandidat BOOT_MISC0 kuat.");
            if (addrs[i] == 0x1001A100)
                log_line("    -> kandidat misc_lock (kunci 0xAD98 ditulis ke sini).");
        } else {
            log_line("  0x%08X = gagal dibaca/ditolak", addrs[i]);
        }
    }
    log_line("Probe selesai. Kirim log ini; JANGAN menulis register sebelum alamatnya terkonfirmasi.");
}

static DWORD WINAPI watch_thread(LPVOID unused);
static DWORD WINAPI watch_thread_after_crash(LPVOID unused) {
    /* Beri waktu USB melepas PID 0x2000 sebelum mencari PID 0x0003. */
    Sleep(1800);
    return watch_thread(unused);
}

/* Uji masuk BROM: kirim READ32 ke alamat 0 (crash mode 1 mtkclient),
   lalu tutup port dan biarkan Pantau menunggu PID 0x0003. Tidak menulis
   flash dan tidak mengubah partisi. */
static void action_enter_brom(void) {
    if (!g_handshake_ok) {
        log_line("Masuk BROM: belum ada sesi. Mulai Pantau lalu colok HP dulu.");
        return;
    }
    if (g_stage == STAGE_BROM) {
        log_line("Masuk BROM: sesi ini SUDAH BROM 0x0003. Tekan Run BROM Patch (Kamakiri2).");
        return;
    }
    if (g_stage != STAGE_PRELOADER) {
        log_line("Masuk BROM: butuh sesi preloader 0x2000.");
        return;
    }
    if (g_brom_attempts >= 1) {
        log_line("Masuk BROM: sudah dicoba sekali di aplikasi ini. Jangan ulangi crash; kirim log + hasil Dump Preloader.");
        return;
    }
    if (MessageBoxA(g_hwnd,
        "Masuk BROM (uji) - satu percobaan\n\n"
        "Aplikasi mengirim READ32 ke alamat 0 (perintah baca, bukan tulis flash). "
        "Preloader bisa crash dan unit reboot.\n\n"
        "Siapkan: TAHAN tombol Volume Up sekarang, lalu klik Yes. "
        "Tetap tahan sekitar 5 detik setelah unit reboot. Jika BROM 0x0003 muncul, "
        "aplikasi akan menyambung sendiri dan tombol Kamakiri2 terbuka.\n\n"
        "Tidak ada erase, tidak ada tulis partisi, tidak ada preloader yang dihapus.\n"
        "Kalau yang muncul preloader 0x2000 lagi, berhenti dan kirim log.\n\n"
        "Lanjut satu percobaan?",
        "Masuk BROM (uji)", MB_YESNO | MB_ICONWARNING) != IDYES)
        return;
    log_line("Masuk BROM: percobaan 1/1. Mengirim crash probe READ32 0x00000000, 0x100 dword (baca-saja).");
    g_brom_attempts++;
    if (!send_cmd(0xD1)) { log_line("Masuk BROM: perintah 0xD1 tidak digemakan."); return; }
    if (!write_echo32(0x00000000)) { log_line("Masuk BROM: alamat 0 tidak digemakan."); return; }
    if (!write_echo32(0x00000100)) { log_line("Masuk BROM: jumlah dword tidak digemakan."); return; }
    log_line("Masuk BROM: probe terkirim. Menutup port; tahan Vol Up.");
    transport_close();
    g_stage = STAGE_NONE;
    ladder_reset();
    g_handshake_ok = 0;
    set_status("Menunggu BROM 0x0003... tahan Vol Up, lepas setelah ±5 detik.");
    g_watching = 1;
    CreateThread(NULL, 0, watch_thread_after_crash, NULL, 0, NULL);
    log_line("Masuk BROM: Pantauan di-arm ulang otomatis. Jika yang muncul preloader 0x2000 lagi, jangan ulangi crash - kirim log.");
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
enum { JUMP_PROVEN = 0, JUMP_STATUS_UNPROVEN = 1, JUMP_ECHO_MISMATCH = 2 };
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
        log_line("Linecode: jalur ini butuh transfer kontrol USB mentah. Di PC itu hanya terbuka bila perangkat terikat driver WinUSB (Zadig), bukan driver VCOM/COM. Ganti driver perangkat BROM ke WinUSB untuk Linecode/Kamakiri2, atau pakai jalur klasik Send DA lewat COM.");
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
        if (have[i]) log_line("Linecode T1: bacaan 0xDFE0 #%d = 0x%08X", i+1, values[i]);
        else log_line("Linecode T1: bacaan 0xDFE0 #%d = failed", i+1);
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
        log_line("Kamakiri2 FAILED: payload %u bytes SHA-256 %s bukan pin.",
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
    log_line("Sesi diputus. Tangga mulai dari nol.");
    set_status("Terputus. Tekan Mulai Pantau, lalu colok HP.");
}
static int connect_found(int transport_kind, const char *id, int pid) {
    int stage = pid == 0x0003 ? STAGE_BROM : STAGE_PRELOADER;
    int ok = transport_kind == TR_COM ? open_com(id) : open_winusb(id);
    if (!ok) {
        static char last_fail[512] = "";
        if (strcmp(last_fail, id) != 0) {
            strncpy(last_fail, id, sizeof(last_fail) - 1);
            log_line("Gagal membuka %s (error Windows %lu). Pantauan lanjut, cabut-colok lagi atau cek driver.",
                     id, GetLastError());
        }
        return 0;
    }
    g_stage = stage;
    g_linecode_ok = 0;
    ladder_reset();
    log_line("Terhubung: %s tahap %s lewat %s.", id, stage_name(stage),
             transport_kind == TR_COM ? "port COM (driver VCOM)" : "WinUSB");
    set_status("Terhubung %s (%s). Handshake...", id, stage_name(stage));
    if (!brom_handshake(stage)) {
        set_status("Handshake gagal. Cabut kabel, sesi baru.");
        return 0;
    }
    g_handshake_ok = 1;
    set_status("Handshake OK (%s). Tes read-only otomatis...", stage_name(stage));
    run_read_only();
    if (g_stage == STAGE_BROM)
        set_status("BROM 0x0003 aktif. Klik Run BROM Patch (Kamakiri2).");
    else
        set_status(g_hw_code == 0x0989
            ? "MT6833 preloader 0x2000. Untuk BROM: tahan Vol Up + klik Masuk BROM (uji)."
            : "Terhubung. HW code belum terbukti MT6833, lihat log.");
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
                log_line("Perangkat MediaTek tertangkap (WinUSB): VID 0x0E8D PID 0x%04X.", usb[0].pid);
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
                    log_line("Port MediaTek tertangkap: %s VID 0x0E8D PID 0x%04X (driver COM).",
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
        log_line("Rantai otomatis: sesi DA tidak bisa ditempel. Tombol Connect DA Session masih bisa dicoba selagi DA hidup.");
        return 0;
    }
    if (!da_sync_storage()) {
        log_line("Stage 3a (rantai otomatis) belum lolos - lihat log sesi DA.");
        return 0;
    }
    g_t3a = 1;
    log_line("Stage 3a PASSED (rantai otomatis sesudah lompatan): DA hidup, info storage terbaca.");
    return 1;
}
static const uint8_t *current_da(int *len) {
    if (g_da_file) { *len = g_da_file_len; return g_da_file; }
    *len = (int)asset_da_classic_len;
    return asset_da_classic;
}
static void action_send_da(void) {
    if (!g_handshake_ok) { log_line("Send DA: belum ada sesi. Mulai Pantau lalu colok HP dulu."); return; }
    int len; const uint8_t *bytes = current_da(&len);
    char sha[65]; sha256_hex(bytes, len, sha);
    int pinned = strcmp(sha, "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02") == 0;
    /* classicDaVerdict AIO */
    if (g_stage != STAGE_BROM && g_stage != STAGE_PRELOADER) {
        log_line("Send DA ditolak: tahap sesi ini bukan BROM/preloader.");
        return;
    }
    if (g_stage == STAGE_PRELOADER && !pinned && !g_t2) {
        log_line("Send DA ditolak: dari sesi PRELOADER hanya MT6833_2.bin terpin hash (fd05df0a...) yang diterima. File sekarang SHA-256 %s.", sha);
        return;
    }
    char msg[1024];
    snprintf(msg, sizeof(msg),
        "Send DA now?\n\nFile: %s\nDestination: target RAM via %s.\n%s\n\n"
        "Last gate (Read-Only Test): %s\n\n"
        "DA hanya dimuat ke SRAM, tidak menulis flash. Keluar sesi: cabut kabel.",
        g_da_name, g_stage == STAGE_PRELOADER ? "preloader" : "BROM",
        g_t2 ? "LINECODE LADDER ACTIVE: yang dikirim DA1 ter-ikat-hash untuk DA2 ter-patch."
             : "",
        g_config_raw >= 0 ? "sudah terbaca, lihat log" : "belum terbaca sesi ini");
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
                log_line("SEND_DA (tangga Linecode): DA1 ter-ikat-hash %d byte @0x00200000, sig %d byte.", da1_len, da1_sig);
                sent = send_da_image(da1, da1_len, da1_sig, 0x00200000);
                free(da1); free(da2);
            } else {
                log_line("LINECODE LADDER: file ini ditolak untuk tangga - DA1 klasik yang dikirim. Upload DA2 butuh MT6833_2.bin.");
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
            set_status("DA hidup, Stage 3a lolos otomatis. Lanjut Upload DA2 + Partition Table.");
        else
            set_status("DA hidup (0xC0). Tekan Connect DA Session / Sync + Storage Info.");
        return;
    }
    set_status("Rantai DA gagal sesudah 3 percobaan. Lihat log, cabut kabel untuk sesi baru.");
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
        log_line("Kamakiri2 gate rejected: kontainer pasangan tertanam tidak lolos verifikasi.");
        return;
    }
    free(da2);
    if (MessageBoxA(g_hwnd,
        "BROM Patch (Kamakiri2) - Experimental\n\n"
        "Hanya untuk unit yang SUDAH parkir di BROM (0x0003) sendiri. "
        "Sesi preloader tidak cukup.\n\n"
        "Urutan: payload 612 byte ke SRAM -> handshake + ACK -> SEND_DA DA1 "
        "kontainer pasangan -> JUMP_DA -> rantai Stage 3a otomatis.\n\n"
        "Preloader tidak disentuh. Tidak ada perintah crash. DA1 hanya di SRAM.\n"
        "Jalur ini belum pernah dijalankan ke perangkat mana pun. Lanjut?",
        "BROM Patch (Kamakiri2)", MB_YESNO | MB_ICONWARNING) != IDYES) {
        free(da1);
        return;
    }
    log_line("Kamakiri2: starting - BROM 0x0003 session, pair verified, payload pinned.");
    int verdict = kamakiri_run(g_t1_wvalue);
    if (verdict != 0) {
        log_line("Kamakiri2 FAILED (%s).", verdict == 2 ? "TRANSPORT" : "FAILED");
        set_status("Kamakiri2 gagal. Lihat log.");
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
        set_status("Kamakiri2 lolos + Stage 3a otomatis. Lanjut Upload DA2 (pasangan).");
    else
        set_status("Kamakiri2: DA1 lompat, Stage 3a belum lolos. Tekan Connect DA Session.");
}
static void action_t1(void) {
    if (!g_handshake_ok || g_stage != STAGE_BROM || g_hw_code != 0x0989) {
        log_line("Linecode Stage 1 terkunci: butuh sesi BROM 0x0003 + handshake + HW code 0x0989 terbaca dari sesi BROM.");
        return;
    }
    int verdict = linecode_t1(0x02FF);
    g_t1_wvalue = 0x02FF;
    if (verdict == 2) {
        log_line("Linecode T1 belum menentukan dengan wValue 0x02FF - mencoba fallback 0x0200.");
        verdict = linecode_t1(0x0200);
        if (verdict == 0) g_t1_wvalue = 0x0200;
    }
    if (verdict == 0) {
        g_t1 = 1;
        set_status("Stage 1 lolos. Stage 2 terbuka.");
    }
}
static void action_t2(void) {
    if (!g_t1 || g_t2) {
        log_line("Linecode Stage 2 terkunci sampai Stage 1 lolos di sesi yang sama.");
        return;
    }
    if (MessageBoxA(g_hwnd,
        "Linecode Stage 2 - warning\n\n"
        "Tahap ini MENULIS memori sesi BROM target (SRAM): payload ke 0x100A00 "
        "dan pointer eksekusi diarahkan ke sana.\n\n"
        "Tulisan ini hanya hidup di sesi BROM yang berjalan, tidak menulis "
        "flash, tidak permanen, hilang saat daya dicabut. Gagal di tengah = "
        "HP hang di BROM, pulih dengan power cycle.\n\n"
        "Tahap ini belum pernah dites ke HP mana pun. Lanjut?",
        "Linecode Stage 2", MB_YESNO | MB_ICONWARNING) != IDYES)
        return;
    if (linecode_t2(g_t1_wvalue)) {
        g_t2 = 1;
        set_status("Stage 2 lolos. Send DA tangga terbuka.");
    } else {
        set_status("Stage 2 belum terbukti. Lihat log.");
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
    {ID_WATCH, "Mulai Pantau"},
    {ID_READONLY, "Tes Read-Only"},
    {ID_ENTER_BROM, "Masuk BROM (uji)"},
    {ID_KAMAKIRI, "Run BROM Patch (Kamakiri2)"},

    {ID_SEND_DA, "Send DA"},
    {ID_SELECT_DA, "Pilih DA"},
    {ID_DUMP_PRELOADER, "Dump Preloader"},
    {ID_DISCONNECT, "Disconnect"},

    {ID_DA_CONNECT, "Connect DA Session"},
    {ID_DA_SYNC, "Sync + Storage"},
    {ID_DA2, "Upload DA2"},
    {ID_DEVINFO, "DevInfo"},

    {ID_BACKUP_NVRAM, "Backup NVRAM"},
    {ID_BACKUP_NVDATA, "Backup NVDATA"},
    {ID_PART_DA1, "Baca Partisi DA1"},
    {ID_CHECK_DA, "Periksa DA"},

    {ID_HOWTO, "Panduan Masuk BROM"},
    {ID_DIAGNOSIS, "Diagnosis Brick"},
    {ID_FIRMWARE, "Versi Firmware"},
    {ID_PROBE_BROM, "Probe Register BROM"},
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
    ofn.lpstrFilter = "DA bin (*.bin)\0*.bin\0Semua file\0*.*\0";
    ofn.lpstrFile = path_out;
    ofn.nMaxFile = path_size;
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST;
    return GetOpenFileNameA(&ofn);
}
static void save_backup(const char *partition) {
    if (!g_t3b) {
        log_line("Backup terkunci: butuh Stage 3b lolos di sesi DA ini (PGPT terbaca dari DA2).");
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
        log_line("Backup %s tersimpan: %s", partition, path);
    else
        log_line("Backup %s gagal - lihat log sesi DA.", partition);
}
static DWORD WINAPI action_thread(LPVOID arg) {
    int id = (int)(INT_PTR)arg;
    switch (id) {
        case ID_DISCONNECT: disconnect_all(); break;
        case ID_READONLY:
            if (!g_handshake_ok) log_line("Read-Only Test: belum ada sesi. Mulai Pantau lalu colok HP dulu.");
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
            if (da_attach(0)) log_line("DA Session: tertempel. Lanjut Sync + Storage Info.");
            else log_line("DA Session: tidak bisa ditempel - DA harus sudah lompat dan menjawab 0xC0 di koneksi ini.");
            break;
        case ID_DA_SYNC:
            if (!(g_da_jumped || g_classic_jumped))
                log_line("Sync + Storage Info terkunci: butuh lompatan DA di sesi ini dulu.");
            else if (da_sync_storage()) {
                g_t3a = 1;
                set_status("Stage 3a lolos. Upload DA2 terbuka.");
            }
            break;
        case ID_DA2:
            if (!g_t3a) log_line("Upload DA2 terkunci: butuh Stage 3a lolos dulu.");
            else if (da_upload_da2_partition()) {
                g_t3b = 1;
                set_status("Stage 3b lolos. Backup NVRAM/NVDATA terbuka.");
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
    int cols = 4, bw = (w - 24 - (cols - 1) * 8) / cols, bh = 44;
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
                "Siap. Tekan Mulai Pantau, lalu colok HP mati/donor.",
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
                    log_line("Sudah terhubung. Disconnect dulu untuk sesi baru.");
                    return 0;
                }
                if (g_watching) { g_watching = 0; set_status("Pantauan berhenti."); return 0; }
                g_watching = 1;
                set_status("Memantau perangkat MediaTek... colok HP sekarang.");
                log_line("Pantauan dimulai. Donor parkir BROM muncul 0E8D:0003; HP sehat muncul sebentar 0E8D:2000 (preloader) dan ditahan sesinya.");
                log_line("Jalur COM = driver VCOM (klasik). Jalur WinUSB = driver WinUSB/Zadig (wajib untuk Linecode/Kamakiri2).");
                CreateThread(NULL, 0, watch_thread, NULL, 0, NULL);
                return 0;
            }
            if (id == ID_SELECT_DA || id == ID_CHECK_DA) {
                char path[MAX_PATH] = "";
                if (!pick_file(path, MAX_PATH)) return 0;
                int len = 0;
                uint8_t *data = read_whole_file(path, &len);
                if (!data) { log_line("File tidak terbaca: %s", path); return 0; }
                if (id == ID_SELECT_DA) {
                    free(g_da_file);
                    g_da_file = data; g_da_file_len = len;
                    const char *base = strrchr(path, '\\');
                    strncpy(g_da_name, base ? base + 1 : path, sizeof(g_da_name) - 1);
                    char sha[65]; sha256_hex(data, len, sha);
                    log_line("File DA dipilih: %s (%d byte) SHA-256 %s", g_da_name, len, sha);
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
    g_hwnd = CreateWindowA("AioBromPc", "AIO BROM PC - P661N",
        WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, 1000, 700,
        NULL, NULL, inst, NULL);
    ShowWindow(g_hwnd, show);
    UpdateWindow(g_hwnd);
    log_line("AIO BROM PC - P661N. Port fitur BROM AIO versi terbaru. Built by @Evenimaycry7");
    log_line("DA klasik, kontainer pasangan, dan payload sudah tertanam di aplikasi ini.");
    log_line("Log sesi: %s", g_logpath);
    log_line("Tekan Mulai Pantau SEBELUM mencolok HP.");
    log_line("Fitur baru: Masuk BROM (uji crash READ32 + tahan Vol Up), Dump Preloader (baca RAM 0x00200000), Probe Register BROM (baca-saja).");
    log_line("Batas: tidak ada erase/tulis partisi. Dump & probe tidak menulis apa pun.");
    MSG m;
    while (GetMessageA(&m, NULL, 0, 0) > 0) {
        TranslateMessage(&m);
        DispatchMessageA(&m);
    }
    return 0;
}
