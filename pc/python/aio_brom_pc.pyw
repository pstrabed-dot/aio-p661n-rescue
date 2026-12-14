"""AIO BROM PC - aplikasi Windows untuk tes BROM P661N lewat PC.

Alur: tekan Mulai Pantau -> colok HP mati/donor -> aplikasi menangkap
port MediaTek, handshake, tes read-only otomatis. Tombol Kirim DA
hanya aktif bila HW code terbukti MT6833 dan file DA lolos pin hash.
Tidak ada perintah tulis flash di aplikasi ini.
"""
import os
import queue
import sys
import threading
import time
import tkinter as tk
from tkinter import filedialog, messagebox, scrolledtext, ttk

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from brom_core import (BromClient, classify, check_da_file,
                       HW_CODE_MT6833, PID_BROM, PID_PRELOADER, VID_MEDIATEK)

try:
    import serial
    from serial.tools import list_ports
except ImportError:
    serial = None

BASE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_DA = os.path.join(BASE, "MT6833_2.bin")


class App:
    def __init__(self, root):
        self.root = root
        root.title("AIO BROM PC - P661N")
        root.geometry("760x560")
        root.minsize(640, 460)
        self.q = queue.Queue()
        self.ser = None
        self.client = None
        self.stage = None
        self.watching = False
        self.busy = False
        self.da_path = tk.StringVar(value=DEFAULT_DA)
        self.manual_port = tk.StringVar()
        self.manual_stage = tk.StringVar(value="BROM")

        os.makedirs(os.path.join(BASE, "logs"), exist_ok=True)
        self.log_path = os.path.join(
            BASE, "logs",
            "aio-brom-pc-%s.txt" % time.strftime("%Y%m%d-%H%M%S"))
        self.log_file = open(self.log_path, "a", encoding="utf-8")

        self.status = tk.Label(root, text="Siap. Tekan Mulai Pantau, lalu colok HP.",
                               font=("Segoe UI", 12, "bold"), anchor="w")
        self.status.pack(fill="x", padx=12, pady=(12, 4))
        tk.Label(root, text="Read-only + Kirim DA ke SRAM saja. "
                            "Tidak ada tulis flash di aplikasi ini.",
                 anchor="w", fg="#555555").pack(fill="x", padx=12)

        row = tk.Frame(root)
        row.pack(fill="x", padx=12, pady=10)
        self.btn_watch = tk.Button(row, text="1. Mulai Pantau", width=18,
                                   command=self.toggle_watch)
        self.btn_watch.pack(side="left")
        self.btn_da = tk.Button(row, text="2. Kirim DA + Jump", width=20,
                                state="disabled", command=self.send_da)
        self.btn_da.pack(side="left", padx=8)
        self.btn_stop = tk.Button(row, text="Putuskan", width=14,
                                  state="disabled", command=self.disconnect)
        self.btn_stop.pack(side="left")

        row2 = tk.Frame(root)
        row2.pack(fill="x", padx=12)
        tk.Label(row2, text="File DA:").pack(side="left")
        tk.Entry(row2, textvariable=self.da_path).pack(
            side="left", fill="x", expand=True, padx=6)
        tk.Button(row2, text="Pilih", command=self.pick_da).pack(side="left")

        row3 = tk.Frame(root)
        row3.pack(fill="x", padx=12, pady=(8, 0))
        tk.Label(row3, text="Manual (kalau port tidak kedetek otomatis):"
                 ).pack(side="left")
        self.combo = ttk.Combobox(row3, textvariable=self.manual_port,
                                  width=14, state="readonly")
        self.combo.pack(side="left", padx=6)
        tk.Button(row3, text="Segarkan", command=self.refresh_ports
                  ).pack(side="left")
        tk.Radiobutton(row3, text="BROM", variable=self.manual_stage,
                       value="BROM").pack(side="left", padx=(10, 0))
        tk.Radiobutton(row3, text="Preloader", variable=self.manual_stage,
                       value="PRELOADER").pack(side="left")
        tk.Button(row3, text="Hubungkan Manual",
                  command=self.connect_manual).pack(side="left", padx=6)

        self.text = scrolledtext.ScrolledText(
            root, font=("Consolas", 10), state="disabled", wrap="word")
        self.text.pack(fill="both", expand=True, padx=12, pady=12)
        tk.Label(root, text="Log tersimpan: " + self.log_path, anchor="w",
                 fg="#555555").pack(fill="x", padx=12, pady=(0, 10))

        self.refresh_ports()
        if serial is None:
            self.log("pyserial belum terpasang. Jalankan lewat MULAI.bat "
                     "(ia memasangnya otomatis), atau: pip install pyserial")
        self.root.after(100, self.pump)
        self.root.protocol("WM_DELETE_WINDOW", self.on_close)

    # ------------------------------------------------------------ log
    def log(self, msg):
        self.q.put(msg)

    def pump(self):
        try:
            while True:
                msg = self.q.get_nowait()
                line = "[%s] %s" % (time.strftime("%H:%M:%S"), msg)
                self.log_file.write(line + "\n")
                self.log_file.flush()
                self.text.configure(state="normal")
                self.text.insert("end", line + "\n")
                self.text.see("end")
                self.text.configure(state="disabled")
        except queue.Empty:
            pass
        self.root.after(100, self.pump)

    def set_status(self, msg):
        self.root.after(0, lambda: self.status.configure(text=msg))

    # ------------------------------------------------------------ ports
    def refresh_ports(self):
        if serial is None:
            return
        names = []
        for p in list_ports.comports():
            label = p.device
            if p.vid is not None:
                label += "  (%04X:%04X %s)" % (
                    p.vid, p.pid or 0, classify(p.vid, p.pid or 0))
            names.append(label)
            self.log("Port terlihat: %s - %s" % (label, p.description))
        self.combo["values"] = names
        if names and not self.manual_port.get():
            self.manual_port.set(names[0])

    def find_mtk_port(self):
        for p in list_ports.comports():
            if p.vid == VID_MEDIATEK and p.pid in (PID_BROM, PID_PRELOADER):
                return p.device, classify(p.vid, p.pid)
        return None, None

    # ------------------------------------------------------------ flow
    def toggle_watch(self):
        if self.watching:
            self.watching = False
            self.btn_watch.configure(text="1. Mulai Pantau")
            self.set_status("Pantauan berhenti.")
            return
        if serial is None:
            messagebox.showerror("pyserial belum ada",
                                 "Jalankan lewat MULAI.bat dulu.")
            return
        self.watching = True
        self.btn_watch.configure(text="Berhenti Pantau")
        self.set_status("Memantau port MediaTek... colok HP sekarang.")
        self.log("Pantauan dimulai. Colok HP mati/donor lewat kabel data. "
                 "Donor parkir BROM akan muncul sebagai 0E8D:0003; HP "
                 "sehat muncul sebentar sebagai 0E8D:2000 (preloader).")
        threading.Thread(target=self.watch_loop, daemon=True).start()

    def watch_loop(self):
        while self.watching and self.ser is None:
            port, stage = self.find_mtk_port()
            if port:
                self.watching = False
                self.root.after(0, lambda: self.btn_watch.configure(
                    text="1. Mulai Pantau"))
                self.log("Port MediaTek tertangkap: %s tahap %s. "
                         "Menghubungkan sekarang." % (port, stage))
                self.connect(port, stage)
                return
            time.sleep(0.2)

    def connect_manual(self):
        if serial is None or self.busy or self.ser is not None:
            return
        label = self.manual_port.get()
        if not label:
            messagebox.showinfo("Pilih port", "Tidak ada port COM dipilih.")
            return
        port = label.split()[0]
        stage = self.manual_stage.get()
        self.log("Hubungkan manual: %s sebagai %s." % (port, stage))
        threading.Thread(target=self.connect, args=(port, stage),
                         daemon=True).start()

    def connect(self, port, stage):
        self.busy = True
        try:
            ser = serial.Serial()
            ser.port = port
            ser.baudrate = 921600
            ser.bytesize = serial.EIGHTBITS
            ser.parity = serial.PARITY_NONE
            ser.stopbits = serial.STOPBITS_ONE
            ser.timeout = 2
            ser.write_timeout = 2
            ser.dtr = True
            ser.rts = True
            ser.open()
        except Exception as e:
            self.log("Gagal buka %s: %s" % (port, e))
            self.log("Kalau port tidak muncul sama sekali, driver MediaTek "
                     "USB VCOM belum terpasang di PC ini.")
            self.set_status("Gagal buka port. Lihat log.")
            self.busy = False
            return
        self.ser = ser
        self.stage = stage
        self.client = BromClient(ser, self.log)
        self.root.after(0, lambda: self.btn_stop.configure(state="normal"))
        self.set_status("Terhubung %s (%s). Handshake..." % (port, stage))
        if not self.client.handshake(stage):
            self.set_status("Handshake gagal. Cabut kabel, coba sesi baru.")
            self.busy = False
            return
        self.set_status("Handshake OK. Tes read-only jalan otomatis...")
        hw, cfg = self.client.run_read_only()
        if hw and hw[1] == 0 and hw[0] == HW_CODE_MT6833:
            self.set_status("MT6833 terbukti. Kirim DA boleh ditekan.")
            self.root.after(0, lambda: self.btn_da.configure(state="normal"))
        else:
            self.set_status("HW code bukan/belum terbukti MT6833. "
                            "Kirim DA tetap terkunci.")
        self.busy = False

    def pick_da(self):
        path = filedialog.askopenfilename(
            title="Pilih file DA", filetypes=[("DA bin", "*.bin"),
                                              ("Semua file", "*.*")])
        if path:
            self.da_path.set(path)

    def send_da(self):
        if self.busy or self.client is None:
            return
        if not messagebox.askyesno(
                "Kirim DA",
                "Kirim DA ke SRAM lalu Jump?\n\n"
                "Ini tidak menulis flash. Satu sesi hanya satu percobaan. "
                "Keluar dari sesi DA: cabut kabel."):
            return
        threading.Thread(target=self.send_da_worker, daemon=True).start()

    def send_da_worker(self):
        self.busy = True
        self.root.after(0, lambda: self.btn_da.configure(state="disabled"))
        try:
            with open(self.da_path.get(), "rb") as f:
                data = f.read()
        except Exception as e:
            self.log("File DA tidak terbaca: %s" % e)
            self.busy = False
            return
        ok, sha = check_da_file(data)
        self.log("File DA: %s (%d byte) SHA-256 %s - %s"
                 % (self.da_path.get(), len(data), sha,
                    "LOLOS pin" if ok else "DITOLAK, bukan DA terpin"))
        if not ok:
            self.set_status("File DA ditolak pin hash. Lihat log.")
            self.busy = False
            return
        self.set_status("Mengirim DA...")
        if not self.client.send_da(data):
            self.set_status("SEND_DA gagal/ditolak. Sesi selesai, "
                            "cabut kabel untuk sesi baru.")
            self.busy = False
            return
        outcome = self.client.jump_da()
        if outcome == "ECHO_MISMATCH":
            self.set_status("JUMP_DA tidak terbukti. Lihat log.")
            self.busy = False
            return
        sync = self.client.consume_da_sync(4.0)
        if sync == 0xC0:
            self.log("HASIL: DA1 hidup dan menjawab sinkron 0xC0. Rantai "
                     "BROM -> DA terbukti di unit ini sampai tahap ini.")
            self.set_status("BERHASIL: DA menjawab 0xC0. Kirim file log "
                            "ke Muse untuk tahap berikutnya.")
        else:
            self.log("HASIL: DA terkirim + jump %s, tapi byte sinkron 0xC0 "
                     "tidak datang (dapat: %s). Catat apa adanya dari log."
                     % (outcome, "tidak ada" if sync is None
                        else "0x%02X" % sync))
            self.set_status("DA terkirim, sinkron 0xC0 belum datang. "
                            "Kirim file log ke Muse.")
        self.busy = False

    def disconnect(self):
        try:
            if self.ser is not None:
                self.ser.close()
        except Exception:
            pass
        self.ser = None
        self.client = None
        self.stage = None
        self.btn_stop.configure(state="disabled")
        self.btn_da.configure(state="disabled")
        self.set_status("Terputus. Tekan Mulai Pantau untuk sesi baru.")
        self.log("Sesi diputus dari aplikasi.")

    def on_close(self):
        self.watching = False
        try:
            if self.ser is not None:
                self.ser.close()
        except Exception:
            pass
        self.log_file.close()
        self.root.destroy()


if __name__ == "__main__":
    root = tk.Tk()
    App(root)
    root.mainloop()
