"""AIO BROM PC - inti protokol.

Port persis dari AIO P661N Rescue terbaru (mekanisme v1.4.17/v1.4.18):
BromClient.kt, BromReadOnlyLogic.kt, DaInspectorLogic.kt, MtkDevices.kt.

Ruang lingkup versi PC ini: deteksi, handshake, tes read-only,
SEND_DA (DA terpin hash saja) + JUMP_DA + tunggu byte sinkron 0xC0.
TIDAK ADA perintah tulis flash di file ini.
"""
import hashlib
import struct
import time

VID_MEDIATEK = 0x0E8D
PID_BROM = 0x0003
PID_PRELOADER = 0x2000
PID_DA_MODE = 0x2001

HW_CODE_MT6833 = 0x0989
DA_LOAD_ADDR = 0x00200000
DA_SHA256_PIN = "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02"
WATCHDOG_ADDR_MT6833 = 0x10007000

HANDSHAKE_BYTES = bytes([0xA0, 0x0A, 0x50, 0x05])
HANDSHAKE_MAX_ATTEMPTS = 5
HANDSHAKE_RETRY_PAUSE_S = 0.025
JUMP_TRAILING_STATUS_TIMEOUT_S = 6.0

CMD_JUMP_DA = 0xD5
CMD_SEND_DA = 0xD7
CMD_GET_TARGET_CONFIG = 0xD8
CMD_GET_ME_ID = 0xE1
CMD_GET_SOC_ID = 0xE7
CMD_GET_HW_CODE = 0xFD
CMD_READ32 = 0xD1

STATUS_NAMES = {
    0x0000: "OK",
    0x1D0D: "SLA_ERROR - SLA demanded",
    0x1D15: "DA_SIG_LEN_IS_ZERO_AND_DAA_ACTIVE",
    0x1D17: "DA_BLOCKS_INCONSISTENT_WITH_TOOL_AUTH",
    0x7015: "DAA_Security_Error_Signature",
    0x7017: "DAA_Security_Error - auth/tool-auth not accepted",
    0x7024: "DAA_SIG_VERIFY_FAILED",
}


def classify(vid, pid):
    if vid == VID_MEDIATEK and pid == PID_BROM:
        return "BROM"
    if vid == VID_MEDIATEK and pid == PID_PRELOADER:
        return "PRELOADER"
    if vid == VID_MEDIATEK and pid == PID_DA_MODE:
        return "DA_MODE"
    return "UNKNOWN"


def status_label(code):
    name = STATUS_NAMES.get(code)
    return " - " + name if name else ""


# ---------------------------------------------------------------- DA file

def _u16le(b, off):
    return b[off] | (b[off + 1] << 8)


def _u32le(b, off):
    return struct.unpack_from("<I", b, off)[0]


def extract_da1(container, da1_load_addr=DA_LOAD_ADDR):
    """Ekstrak region DA1 dari kontainer AllInOne.

    Sama persis DaInspectorLogic.extractDa1: region yang alamat
    muatnya == 0x00200000 pada entri pertama yang memilikinya.
    Mengembalikan dict atau None.
    """
    if not container.startswith(b"MTK_DOWNLOAD_AGENT"):
        return None
    if len(container) < 0x6C + 0xD8:
        return None
    soc_count = _u32le(container, 0x68)
    if soc_count <= 0 or soc_count > 64:
        return None
    legacy = (len(container) >= 0x6C + 0xD8 + 2
              and container[0x6C + 0xD8] == 0xDA
              and container[0x6C + 0xD8 + 1] == 0xDA)
    entry_size = 0xD8 if legacy else 0xDC
    for i in range(soc_count):
        off = 0x6C + i * entry_size
        if off + entry_size > len(container):
            break
        if _u16le(container, off) != 0xDADA:
            break
        hw_code = _u16le(container, off + 2)
        region_count = _u16le(container, off + 0x12)
        ro = off + 0x14
        for _ in range(min(region_count, 8)):
            if ro + 20 > len(container):
                break
            offset = _u32le(container, ro)
            length = _u32le(container, ro + 4)
            addr = _u32le(container, ro + 8)
            sig_len = _u32le(container, ro + 16)
            ro += 20
            if addr != da1_load_addr:
                continue
            if length <= 0 or offset + length > len(container):
                return None
            return {
                "entry_hw_code": hw_code,
                "offset": offset,
                "length": length,
                "addr": addr,
                "sig_len": sig_len,
                "bytes": container[offset:offset + length],
            }
    return None


def check_da_file(data):
    """Gerbang PC v1: hanya DA terpin hash yang diterima."""
    sha = hashlib.sha256(data).hexdigest()
    return sha == DA_SHA256_PIN, sha


# ---------------------------------------------------------------- client

class BromClient:
    """ser: objek mirip pyserial Serial (write/read/reset_input_buffer)."""

    def __init__(self, ser, log):
        self.ser = ser
        self.log = log
        self.hw_code = None
        self.config_raw = None
        self.send_da_attempted = False

    # --- transport helpers (semantik sama BromClient.kt) ---
    def _write(self, data):
        try:
            n = self.ser.write(data)
            return n == len(data)
        except Exception as e:
            self.log("Tulis gagal: %s" % e)
            return False

    def _read(self, count, timeout_s=2.0):
        """Baca tepat count byte atau None. Byte lebih tidak dibuang:
        pyserial menyimpan sisanya di buffer OS/driver."""
        deadline = time.time() + timeout_s
        buf = bytearray()
        while len(buf) < count:
            remaining = deadline - time.time()
            if remaining <= 0:
                return None
            self.ser.timeout = remaining
            try:
                chunk = self.ser.read(count - len(buf))
            except Exception as e:
                self.log("Baca gagal: %s" % e)
                return None
            if chunk:
                buf += chunk
        return bytes(buf)

    def _flush_stale(self):
        try:
            waiting = self.ser.in_waiting
            if waiting:
                stale = self.ser.read(waiting)
                self.log("Handshake: membuang %d byte basi: %s"
                         % (len(stale), stale.hex(" ").upper()))
            else:
                self.ser.reset_input_buffer()
        except Exception:
            pass

    def _send_cmd(self, cmd):
        if not self._write(bytes([cmd])):
            self.log("Gagal kirim perintah 0x%02X." % cmd)
            return False
        echo = self._read(1)
        if echo is None:
            self.log("Perintah 0x%02X tidak digemakan perangkat." % cmd)
            return False
        if echo[0] != cmd:
            self.log("Gema perintah salah: kirim 0x%02X, terima 0x%02X."
                     % (cmd, echo[0]))
            return False
        return True

    def _read_status_le(self, timeout_s=2.0):
        s = self._read(2, timeout_s)
        if s is None:
            return -1
        return s[0] | (s[1] << 8)

    def _read_word_be(self, timeout_s=2.0):
        s = self._read(2, timeout_s)
        if s is None:
            return -1
        return (s[0] << 8) | s[1]

    def _write_echo32(self, value):
        data = struct.pack(">I", value & 0xFFFFFFFF)
        if not self._write(data):
            return False
        echo = self._read(4)
        return echo == data

    # --- handshake: gema TERBALIK, retry 5x (v1.1.1) ---
    def handshake(self, stage):
        if stage == "PRELOADER":
            self.log("Handshake varian PRELOADER: byte 0xA0 dikirim "
                     "terpisah dulu, mengikuti AIO terbaru.")
            if not self._write(bytes([0xA0])):
                self.log("Handshake: gagal tulis byte persiapan 0xA0.")
                return False
        self._flush_stale()
        last_reason = ""
        for attempt in range(1, HANDSHAKE_MAX_ATTEMPTS + 1):
            ok = True
            for idx, byte in enumerate(HANDSHAKE_BYTES):
                expected = (~byte) & 0xFF
                if not self._write(bytes([byte])):
                    last_reason = "tulis byte 0x%02X ditolak transport" % byte
                    ok = False
                    break
                echo = self._read(1)
                if echo is None:
                    last_reason = ("perangkat tidak menjawab byte 0x%02X "
                                   "(gema diharapkan 0x%02X)" % (byte, expected))
                    ok = False
                    break
                if echo[0] != expected:
                    if attempt == 1 and idx == 0 and echo[0] == byte:
                        self.log("Handshake: gema TIDAK terbalik di "
                                 "percobaan pertama (kirim 0x%02X, terima "
                                 "0x%02X, diharapkan 0x%02X) - berhenti "
                                 "lebih awal, sama seperti AIO."
                                 % (byte, echo[0], expected))
                        return False
                    last_reason = ("gema salah untuk 0x%02X - terima 0x%02X, "
                                   "diharapkan 0x%02X"
                                   % (byte, echo[0], expected))
                    ok = False
                    break
            if ok:
                self.log("Handshake %s BERHASIL (percobaan %d/%d) - sesi "
                         "tertahan." % (stage, attempt, HANDSHAKE_MAX_ATTEMPTS))
                return True
            self.log("Handshake: percobaan %d/%d belum cocok - %s"
                     % (attempt, HANDSHAKE_MAX_ATTEMPTS, last_reason))
            if attempt < HANDSHAKE_MAX_ATTEMPTS:
                self._flush_stale()
                time.sleep(HANDSHAKE_RETRY_PAUSE_S)
        self.log("Handshake GAGAL sesudah %d percobaan - alasan terakhir: %s"
                 % (HANDSHAKE_MAX_ATTEMPTS, last_reason))
        return False

    # --- read-only (urutan sama runReadOnlyTest AIO) ---
    def get_hw_code(self):
        if not self._send_cmd(CMD_GET_HW_CODE):
            return None
        data = self._read(4)
        if data is None:
            self.log("GET_HW_CODE: respons tidak terbaca.")
            return None
        hw, status = struct.unpack(">HH", data)
        self.log("GET_HW_CODE mentah: %s (hw=0x%04X, status=0x%04X%s)"
                 % (data.hex(" ").upper(), hw, status, status_label(status)))
        if status == 0:
            self.hw_code = hw
        return hw, status

    def get_target_config(self):
        if not self._send_cmd(CMD_GET_TARGET_CONFIG):
            return None
        data = self._read(6)
        if data is None:
            self.log("GET_TARGET_CONFIG: respons tidak terbaca.")
            return None
        raw, status = struct.unpack(">IH", data)
        self.log("GET_TARGET_CONFIG mentah: %s (config=0x%08X, status=0x%04X)"
                 % (data.hex(" ").upper(), raw, status))
        if status == 0:
            self.config_raw = raw
            self.log("SBC: %s | SLA: %s | DAA: %s"
                     % ("AKTIF" if raw & 1 else "nonaktif",
                        "AKTIF" if raw & 2 else "nonaktif",
                        "AKTIF" if raw & 4 else "nonaktif"))
        return raw, status

    def _get_id(self, cmd, label):
        if not self._send_cmd(cmd):
            return None
        len_bytes = self._read(4)
        if len_bytes is None:
            self.log("%s: panjang respons tidak terbaca." % label)
            return None
        length = struct.unpack(">I", len_bytes)[0]
        if length > 64:
            self.log("%s: panjang respons tidak masuk akal (%d) - berhenti."
                     % (label, length))
            return None
        payload = self._read(length) if length else b""
        if payload is None:
            self.log("%s: data tidak terbaca." % label)
            return None
        status = self._read_status_le()
        self.log("%s: %s (status=0x%04X)"
                 % (label, payload.hex(" ").upper() or "-", status & 0xFFFF))
        return payload, status

    def read32_watchdog_probe(self):
        addr = WATCHDOG_ADDR_MT6833
        if not self._send_cmd(CMD_READ32):
            self.log("Probe READ32: perintah 0xD1 tidak digemakan - "
                     "probe berhenti (temuan, bukan kegagalan tes).")
            return None
        if not self._write_echo32(addr):
            self.log("Probe READ32: gema alamat watchdog tidak cocok.")
            return None
        if not self._write_echo32(1):
            self.log("Probe READ32: gema jumlah dword tidak cocok.")
            return None
        status = self._read_word_be()
        if status < 0 or status > 0xFF:
            self.log("Probe READ32: status 0x%04X untuk watchdog 0x%08X - "
                     "ditolak/di luar whitelist (temuan)."
                     % (status & 0xFFFF, addr))
            return None
        raw = self._read(4)
        if raw is None:
            self.log("Probe READ32: data watchdog tidak terbaca.")
            return None
        value = struct.unpack(">I", raw)[0]
        status2 = self._read_word_be()
        if status2 < 0 or status2 > 0xFF:
            self.log("Probe READ32: status ekor 0x%04X - bacaan tidak "
                     "dipercaya." % (status2 & 0xFFFF))
            return None
        self.log("Probe READ32: watchdog @0x%08X = 0x%08X." % (addr, value))
        return value

    def run_read_only(self):
        hw = self.get_hw_code()
        cfg = self.get_target_config()
        self._get_id(CMD_GET_SOC_ID, "GET_SOC_ID")
        self._get_id(CMD_GET_ME_ID, "GET_ME_ID")
        if hw and hw[1] == 0 and hw[0] == HW_CODE_MT6833:
            self.read32_watchdog_probe()
        return hw, cfg

    # --- SEND_DA + JUMP_DA (DA di SRAM saja, tidak menulis flash) ---
    def send_da(self, container):
        if self.send_da_attempted:
            self.log("SEND_DA sudah dicoba di sesi ini - satu sesi satu "
                     "percobaan. Cabut kabel, mulai sesi baru.")
            return False
        if self.hw_code != HW_CODE_MT6833:
            self.log("SEND_DA DITOLAK: HW code belum terbukti 0x0989 "
                     "(MT6833). Jalankan tes read-only dulu.")
            return False
        ok, sha = check_da_file(container)
        if not ok:
            self.log("SEND_DA DITOLAK: SHA-256 file %s bukan DA terpin "
                     "%s..." % (sha, DA_SHA256_PIN[:12]))
            return False
        ext = extract_da1(container)
        if ext is None:
            self.log("SEND_DA DITOLAK: region DA1 tidak ditemukan di file.")
            return False
        payload, sig_len, addr = ext["bytes"], ext["sig_len"], ext["addr"]
        self.log("SEND_DA: region DA1 entri HW 0x%04X: %d byte @0x%08X "
                 "(sig %d byte) dari file %d byte."
                 % (ext["entry_hw_code"], len(payload), addr, sig_len,
                    len(container)))
        self.send_da_attempted = True
        if not self._send_cmd(CMD_SEND_DA):
            return False
        if not self._write_echo32(addr):
            self.log("SEND_DA: gema alamat muat tidak cocok - batal.")
            return False
        if not self._write_echo32(len(payload)):
            self.log("SEND_DA: gema panjang tidak cocok - batal.")
            return False
        if not self._write_echo32(sig_len):
            self.log("SEND_DA: gema sig_len tidak cocok - batal.")
            return False
        status = self._read_status_le()
        self.log("SEND_DA: parameter terkirim, status=0x%04X%s"
                 % (status & 0xFFFF, status_label(status)))
        if status != 0:
            self.log("SEND_DA ditolak perangkat di tahap parameter.")
            return False
        sent = 0
        while sent < len(payload):
            chunk = payload[sent:sent + 1024]
            if not self._write(chunk):
                self.log("SEND_DA: transfer data gagal di byte %d." % sent)
                return False
            sent += len(chunk)
        tail = self._read(4, timeout_s=3.0)
        if tail is None:
            self.log("SEND_DA: jawaban akhir tidak terbaca - TIDAK "
                     "dianggap berhasil.")
            return False
        checksum = tail[0] | (tail[1] << 8)
        final = tail[2] | (tail[3] << 8)
        self.log("SEND_DA: jawaban akhir: checksum=0x%04X, status=0x%04X%s"
                 % (checksum, final, status_label(final)))
        if final != 0:
            self.log("SEND_DA DITOLAK di tahap akhir - DA tidak diterima.")
            return False
        self.log("SEND_DA: status akhir OK - DA diterima di SRAM.")
        return True

    def jump_da(self, addr=DA_LOAD_ADDR):
        """Mengembalikan 'PROVEN', 'STATUS_UNPROVEN', atau 'ECHO_MISMATCH'
        (vonis bertingkat v1.3.6 AIO)."""
        if not self._send_cmd(CMD_JUMP_DA):
            return "ECHO_MISMATCH"
        if not self._write(struct.pack(">I", addr)):
            return "ECHO_MISMATCH"
        raw = self._read(4)
        if raw is None:
            self.log("JUMP_DA ke 0x%08X: balasan 4 byte tidak terbaca "
                     "utuh - lompatan TIDAK dihitung berhasil." % addr)
            return "ECHO_MISMATCH"
        self.log("JUMP_DA ke 0x%08X: byte balasan mentah: %s"
                 % (addr, raw.hex(" ").upper()))
        dword = struct.unpack(">I", raw)[0]
        matches = dword == addr
        self.log("JUMP_DA: gema alamat (BE) = 0x%08X - %s."
                 % (dword, "cocok" if matches else "TIDAK cocok"))
        status = self._read_word_be(JUMP_TRAILING_STATUS_TIMEOUT_S)
        self.log("JUMP_DA: status ekor (BE) = 0x%04X%s."
                 % (status & 0xFFFF, status_label(status)))
        if not matches:
            return "ECHO_MISMATCH"
        if status == 0:
            self.log("JUMP_DA: gema cocok + status ekor 0 - lompatan "
                     "terbukti.")
            return "PROVEN"
        self.log("JUMP_DA: gema cocok, status ekor belum menentukan - "
                 "lanjut tunggu byte sinkron 0xC0 sebagai penentu.")
        return "STATUS_UNPROVEN"

    def consume_da_sync(self, timeout_s=4.0):
        b = self._read(1, timeout_s)
        if b is None:
            self.log("Sinkron DA: tidak ada byte sinkron dalam %.0f detik "
                     "sesudah JUMP_DA." % timeout_s)
            return None
        self.log("Sinkron DA: byte 0x%02X terbaca sesudah JUMP_DA." % b[0])
        return b[0]
