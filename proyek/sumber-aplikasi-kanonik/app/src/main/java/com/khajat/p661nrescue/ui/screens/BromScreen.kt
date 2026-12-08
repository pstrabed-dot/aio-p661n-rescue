// ui/screens/BromScreen.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.screens

import android.hardware.usb.UsbManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.ACTION_USB_PERMISSION_BROM
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.data.formatSize
import com.khajat.p661nrescue.data.loadRecent
import com.khajat.p661nrescue.data.queryDisplayName
import com.khajat.p661nrescue.data.querySize
import com.khajat.p661nrescue.data.saveRecent
import com.khajat.p661nrescue.registerUsbReceiver
import com.khajat.p661nrescue.requestUsbPermission
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.ui.StatusOk
import com.khajat.p661nrescue.ui.StatusWarn
import com.khajat.p661nrescue.ui.components.ExpandableSection
import com.khajat.p661nrescue.ui.components.ExperimentalBadge
import com.khajat.p661nrescue.ui.components.SectionCard
import com.khajat.p661nrescue.usb.BrickDiagnosisLogic
import com.khajat.p661nrescue.usb.BromClient
import com.khajat.p661nrescue.usb.BromLogStore
import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.CatchLogic
import com.khajat.p661nrescue.usb.DaChainLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.DaSessionClient
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.FirmwareInfoLogic
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.Kamakiri2Logic
import com.khajat.p661nrescue.usb.KnownDaDatabase
import com.khajat.p661nrescue.usb.LinecodeLogic
import com.khajat.p661nrescue.usb.MtkDevices
import com.khajat.p661nrescue.usb.ProbeV142Logic
import com.khajat.p661nrescue.usb.Sfx
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BromScreen(
    usbManager: UsbManager,
    scope: CoroutineScope,
    panelLog: (String) -> Unit,
    // v1.3.5: saluran baris progres panel (saling menggantikan,
    // tidak masuk berkas persisten) — untuk badai retry.
    panelProgress: (String, String) -> Unit,
    sfx: Sfx,
    onOpenFlasher: () -> Unit = {},
    // v1.3.1: deep link dari pencarian (id seksi tujuan).
) {
    val context = LocalContext.current
    // v1.1.1 — log persisten tab BROM: `addLog` lokal ini membayangi
    // jalur log panel untuk SELURUH isi BromScreen — setiap baris
    // tampil di panel seperti biasa DAN ditambahkan ke berkas
    // internal BromLogStore, supaya bukti sesi bertahan walau
    // aplikasi ditutup (bukti tes v1.1.0 hilang persis karena itu).
    val bromTimeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val addLog: (String) -> Unit = { msg ->
        panelLog(msg)
        BromLogStore.append(context, "${bromTimeFmt.format(Date())}  $msg")
    }
    // v1.3.5: baris progres BROM — HANYA panel, saling menggantikan
    // per kunci; berkas persisten hanya menerima baris final lewat
    // addLog di atas, jadi ekspor log tidak lagi berisi badai retry.
    val addLogProgress: (String, String) -> Unit = { key, msg -> panelProgress(key, msg) }
    // Muat log sesi sebelumnya dari berkas persisten, sekali per
    // proses. Baris lama ditampilkan lewat panelLog (bukan addLog
    // lokal) supaya tidak ditulis ulang ke berkas.
    LaunchedEffect(Unit) {
        val loaded = BromLogStore.preloadOnce(context) { panelLog(it) }
        if (loaded > 0) {
            panelLog("Log BROM persisten: $loaded baris dari sesi sebelumnya dimuat dari penyimpanan internal.")
        }
    }
    var client by remember { mutableStateOf<BromClient?>(null) }
    var connection by remember { mutableStateOf<android.hardware.usb.UsbDeviceConnection?>(null) }
    var handshakeOk by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // v1.3.5 (C1): Job operasi BROM yang sedang jalan — pegangan
    // pembatalan kooperatif untuk tombol Putuskan yang kini SELALU
    // bisa diketuk (keluhan perangkat 29 Nov: tombol mati saat busy
    // mengurung pengguna di dalam loop yang gagal). Semua operasi
    // panjang layar ini diluncurkan lewat launchBrom().
    var bromJob by remember { mutableStateOf<Job?>(null) }
    // v1.4.10 (audit #7): layar ditahan menyala selama operasi BROM
    // busy (flag window saja — tanpa wakelock / foreground service);
    // flag lepas otomatis saat busy selesai.
    val bromActivity = context as? android.app.Activity
    DisposableEffect(busy) {
        if (busy) bromActivity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (busy) bromActivity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    // v1.3.5 (B): status tenang "target belum siap ditangkap" —
    // ditampilkan kartu Koneksi sesudah handshake berhenti karena
    // tanda tangan gema-tidak-terbalik; teksnya panduan saja,
    // tanpa menebak mekanisme (mekanismenya UNSETTLED).
    var catchCalmHint by remember { mutableStateOf(false) }
    // v1.3.5 (B): kunci anti-tangkap-ulang Auto-Detect — PID
    // perangkat yang baru saja memberi tanda tangan
    // gema-tidak-terbalik tidak ditangkap ulang selama ia terus
    // terlihat; kunci lepas begitu perangkat hilang dari daftar
    // (colok ulang = kesempatan baru yang sah).
    var uninvertedLatchPid by remember { mutableStateOf<Int?>(null) }
    // v1.3.7 (B3): kunci anti-tangkap-ulang sesudah Putuskan oleh
    // pengguna — PID sesi yang baru diputus tidak ditangkap ulang
    // loop Auto-Detect selama terus terlihat (badai sambung-ulang
    // 29 Nov 10:37:12); lepas begitu PID hilang dari daftar USB.
    // Keputusan murninya di CatchLogic.disconnectLatch*.
    var disconnectLatchPid by remember { mutableStateOf<Int?>(null) }
    var verdict by remember { mutableStateOf<String?>(null) }
    // v0.26: laporan Tes BROM Read-Only + hasil Cek DA & Auth.
    var bromReport by remember { mutableStateOf<List<String>?>(null) }
    // v0.27: konfigurasi gerbang (SBC/SLA/DAA) terakhir yang terbaca
    // Tes Read-Only sesi ini — ditampilkan di dialog Kirim DA supaya
    // keputusan kirim tidak buta. Null = belum pernah dibaca sesi ini.
    var lastGate by remember { mutableStateOf<BromReadOnlyLogic.BromTargetConfig?>(null) }
    var stageInfo by remember { mutableStateOf<String?>(null) }
    // v0.28 fitur 1: penjelasan + langkah berikutnya per tahap hasil
    // deteksi terakhir (BromReadOnlyLogic.stageExplanation).
    var stageAdvice by remember { mutableStateOf<List<String>>(emptyList()) }
    // v0.28 fitur 4: SHA-256 utuh file inspeksi + identitas dari
    // basis hash dikenal (null = tidak ada di basis, BUKAN vonis).
    var inspectSha256 by remember { mutableStateOf<String?>(null) }
    var inspectKnown by remember { mutableStateOf<KnownDaDatabase.KnownFile?>(null) }
    // v0.28 fitur 2 & 3: seksi Panduan Masuk BROM + Diagnosis Brick.
    var guideOpen by remember { mutableStateOf(false) }
    var diagOpen by remember { mutableStateOf(false) }
    var diagClassId by remember { mutableStateOf<String?>(null) }
    var inspectResult by remember { mutableStateOf<DaInspectorLogic.Inspection?>(null) }
    var inspectName by remember { mutableStateOf("") }
    var daBytes by remember { mutableStateOf<ByteArray?>(null) }
    var daName by remember { mutableStateOf("") }
    // v1.3.4 (proses simple & cepat): file DA terakhir diingat
    // (mekanisme recent yang sama dengan .img/.zip Flasher) —
    // uji ulang tidak perlu berburu file yang sama di pengelola
    // berkas; satu ketuk "Pakai DA terakhir" memuatnya lagi.
    // Hash terpin tetap diperiksa persis seperti file baru.
    var recentDa by remember { mutableStateOf(loadRecent(context, "recent_da")) }
    var confirmDa by remember { mutableStateOf(false) }
    // v1.0 — tangga Linecode (SPEC-LINECODE-IMPLEMENTASI §6):
    // Tes Read-Only -> T1 primitif read-only -> T2 trigger ->
    // Kirim DA -> T3a info storage DA1 -> T3b DA2 + PGPT.
    var hwCodeRead by remember { mutableStateOf<Int?>(null) }
    var ladder by remember { mutableStateOf(LinecodeLogic.LadderState()) }
    var t1VerdictText by remember { mutableStateOf<String?>(null) }
    var t1WValue by remember { mutableStateOf(LinecodeLogic.WVALUE_PRIMARY) }
    var confirmT2 by remember { mutableStateOf(false) }
    var t2DoneText by remember { mutableStateOf<String?>(null) }
    // Sesi DA (Tahap 3): jalur utama = menempel ke koneksi BROM
    // yang sama (DA1 tidak re-enumerasi; v1.2.2 bedah JUMP_DA J5);
    // jalur fallback = koneksi terpisah ke perangkat PID 0x2001.
    var daSession by remember { mutableStateOf<DaSessionClient?>(null) }
    var daConnection by remember { mutableStateOf<android.hardware.usb.UsbDeviceConnection?>(null) }
    // v1.2.2 (J4): true bila byte sinkron DA (0xC0) sudah terbaca
    // OTOMATIS di koneksi BROM sesi ini tepat sesudah JUMP_DA
    // berhasil — penanda bahwa "Hubungkan Sesi DA" harus menempel
    // ke koneksi BROM (handoff transport), bukan memindai 0x2001.
    // Gugurnya: koneksi BROM diputus atau sesi DA diputus.
    var daSyncedOnBrom by remember { mutableStateOf(false) }
    // v1.3.7 (A): true bila DA1 yang dikirim sesi DA aktif adalah
    // DA1 TER-PATCH tangga (bukan DA1 stok klasik). Dicatat rantai
    // Send DA saat sesi dipasang dan menjadi dasar pemilihan byte
    // upload 3b (DaPatchLogic.da2UploadFor): DA1 stok + DA2
    // ter-patch = DA_HASH_MISMATCH deterministik (bukti perangkat
    // v1.3.6). Gugur bersama sesi DA (disconnectDaSession).
    var daSentPatched by remember { mutableStateOf(false) }
    // v1.3.7 (A): identitas DA1 lompatan terakhir di sesi BROM ini
    // (tingkat sesi BROM, bukan sesi DA) — jalur "Connect DA
    // Session" manual menempel ke DA1 yang sama, jadi ia menyalin
    // nilai ini ke daSentPatched saat sesi dibuat. Gugur saat
    // koneksi BROM diputus (disconnect).
    var lastJumpDa1Patched by remember { mutableStateOf(false) }
    // v1.4.14 — BROM Patch (Kamakiri2): kontainer pasangan yang
    // SUDAH lolos verifyPair sesi ini, plus status satu baris untuk
    // seksi UI. Hanya jalur ini yang mengisi; 3b memakai pasangan
    // ini (bukan prepareLadderPair yang menolak kontainer pasangan).
    var kamakiriPair by remember { mutableStateOf<DaPatchLogic.PairVerdict.Ok?>(null) }
    var confirmKamakiri by remember { mutableStateOf(false) }
    var kamakiriStatus by remember { mutableStateOf<String?>(null) }
    // v1.2.4: BromClient PEMILIK sesi DA mode attach yang aktif.
    // Sesi attach hanya sah selama pemiliknya masih koneksi BROM
    // yang aktif (DaSessionLogic.attachSessionIsStale) — tanpa
    // ikatan ini, sesi attach larian lama bertahan melewati putus/
    // sambung BROM dan Tahap 3a menulis SYNC_SIGNAL ke koneksi
    // mati (kegagalan perangkat 28 Nov 14:42:59).
    var daSessionBromOwner by remember { mutableStateOf<BromClient?>(null) }
    var daStorage by remember { mutableStateOf<DaSessionLogic.StorageInfo?>(null) }
    var pgptEntries by remember { mutableStateOf<List<DaSessionLogic.GptPartition>>(emptyList()) }
    var pgptCata by remember { mutableStateOf<Long?>(null) }
    var activeSlotText by remember { mutableStateOf<String?>(null) }
    // Backup NVRAM/NVDATA (hanya baca, hanya sesudah T3b): bytes
    // dibaca dulu dari DA, baru user memilih tempat simpan (SAF).
    var backupData by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    var backupResultText by remember { mutableStateOf<String?>(null) }
    var fwInfoOpen by remember { mutableStateOf(false) }
    // v1.3.2: akordeon grup "Lanjutan" BROM (tahap1/tahap2/cekda) —
    // satu terbuka pada satu waktu, semua mulai terlipat.
    var advOpen by remember { mutableStateOf<String?>(null) }
    // Payload Linecode dari aset aplikasi (mt6833_payload.bin
    // mtkclient, 612 byte) — integritasnya diverifikasi SHA-256
    // terhadap nilai spec SEBELUM Tahap 2 boleh jalan. Hash tidak
    // cocok = payload dianggap rusak, T2 terkunci.
    val payloadBytes = remember {
        try {
            context.assets.open("mt6833_payload.bin").use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }
    val payloadVerified = remember(payloadBytes) {
        payloadBytes != null &&
            payloadBytes.size == LinecodeLogic.PAYLOAD_SIZE &&
            DaInspectorLogic.sha256Hex(payloadBytes) == LinecodeLogic.PAYLOAD_SHA256
    }
    // Pasangan DA ter-patch untuk tangga (DA1 ter-ikat-hash + DA2
    // ter-patch anti-rollback). v1.0.1 (audit total #2 lubang #1):
    // gerbangnya sekarang prepareLadderPair yang MENGIKAT hash —
    // pasangan hanya tersusun bila SHA-256 file PERSIS MT6833_2.bin
    // terverifikasi spec §6 (fd05df0a…); file lain DITOLAK bernama
    // untuk tangga (HashRejected), dan daPair menjadi null sehingga
    // tangga tidak bisa lanjut ke T3b dari file itu. Kirim DA
    // klasik di luar tangga tidak terpengaruh (tetap ekstrak DA1
    // apa adanya dari file mana pun).
    val ladderPairResult = remember(daBytes) { daBytes?.let { DaPatchLogic.prepareLadderPair(it) } }
    val daPair = (ladderPairResult as? DaPatchLogic.LadderPairResult.Ready)?.pair
    // v1.4.14 — gerbang kontainer pasangan Kamakiri2. Berbeda dari
    // ladderPairResult: kontainer pasangan MEMANG bukan MT6833_2.bin
    // stok, jadi ia diverifikasi oleh pin-nya sendiri (verifyPair).
    val kamakiriCheck = remember(daBytes) { daBytes?.let { DaPatchLogic.verifyPair(it) } }
    val kamakiriOk = kamakiriCheck as? DaPatchLogic.PairVerdict.Ok
    val kamakiriRejectText = (kamakiriCheck as? DaPatchLogic.PairVerdict.Rejected)
        ?.reasons?.joinToString(" ") { it.trim() }
    var standby by remember { mutableStateOf(false) }
    var permRequested by remember { mutableStateOf(false) }
    // v1.3.0 (audit C-B4): cap waktu penolakan izin terakhir —
    // Auto-Detect boleh meminta lagi sesudah jeda, tidak diam
    // selamanya sesudah satu penolakan.
    var permDeniedAtMs by remember { mutableStateOf(0L) }
    // v1.1.0: tahap sesi yang sedang terhubung — BROM (0x0003) atau
    // PRELOADER (0x2000) yang ditahan. Menentukan varian handshake,
    // label tahap laporan Tes Read-Only, dan gerbang tangga: sesi
    // PRELOADER sah untuk Tes Read-Only; T1/T2 tetap menuntut sesi
    // BROM murni (LinecodeLogic.unlockHwCodeForT1). v1.2.0: Kirim DA
    // klasik juga sah dari PRELOADER, hanya dengan DA terpin hash
    // (LinecodeLogic.classicDaVerdict).
    var sessionStage by remember { mutableStateOf<BromReadOnlyLogic.MtkStage?>(null) }
    var sessionPid by remember { mutableStateOf<Int?>(null) }
    // v1.1.0: watch mode "Deteksi Perangkat MediaTek" — pengamatan
    // kontinu 15 detik (akumulator murni BromReadOnlyLogic).
    var watching by remember { mutableStateOf(false) }
    var watchSightings by remember { mutableStateOf<List<BromReadOnlyLogic.Sighting>>(emptyList()) }
    var watchElapsedMs by remember { mutableStateOf(0L) }

    // v1.0.1: berkas catatan sesi flash bersama — tangga Linecode
    // mencatat langkahnya ke sini juga (audit total #2 lubang #4),
    // supaya sesi tangga yang terputus muncul di kartu Home
    // "Sesi flash terputus" seperti wizard fastboot.
    fun fsFile(): File = File(context.filesDir, FlashSession.FILE_NAME)

    fun disconnectDaSession() {
        daSession?.close()
        // Dalam mode attach (v1.2.2) daConnection null: koneksi
        // milik BromClient dan TIDAK ditutup di sini.
        daConnection?.close()
        daSession = null
        daConnection = null
        daSessionBromOwner = null
        // Handoff attach bersifat sekali pakai per lompatan —
        // penanda sinkron ikut gugur saat sesi DA diputus.
        daSyncedOnBrom = false
        // v1.3.7 (A): identitas DA1 pengirim sesi ikut gugur —
        // sesi berikutnya mencatat ulang dari rantainya sendiri.
        daSentPatched = false
        // v1.4.14: pasangan Kamakiri2 milik sesi ini ikut gugur.
        kamakiriPair = null
        daStorage = null
        pgptEntries = emptyList()
        pgptCata = null
        activeSlotText = null
        // v1.0.1 (audit total #2 lubang #2): gerbang tahap sesi DA
        // ikut gugur saat sesi DA diputus — sama seperti disconnect
        // BROM menggugurkan tangga. Tanpa ini Backup tetap terbuka
        // di sesi DA BARU (bahkan perangkat lain) hanya karena T3b
        // pernah lolos di sesi lama. Byte backup yang belum
        // tersimpan dari sesi lama juga dibuang.
        ladder = LinecodeLogic.onDaSessionDisconnect(ladder)
        backupData = null
    }

    /**
     * v1.2.4: buang sesi DA attach yang BASI — pemilik BromClient
     * yang tercatat sudah bukan koneksi BROM aktif. Dipanggil di
     * titik-titik pergantian koneksi (putus BROM, sambung BROM
     * baru) dan sebelum penulisan sesi apa pun (Tahap 3a/3b).
     * Sesi mode buka-sendiri (0x2001) tidak terikat BromClient
     * dan tidak dibuang di sini.
     */
    fun invalidateStaleDaSession(reason: String) {
        val session = daSession ?: return
        val stale = DaSessionLogic.attachSessionIsStale(
            sessionExists = true,
            sessionIsAttachMode = session.isAttachedToBrom,
            ownerIsCurrentBrom = daSessionBromOwner === client && client != null,
        )
        if (stale) {
            addLog("Sesi DA: sesi attach lama menempel ke koneksi BROM yang sudah gugur — dibuang ($reason). Menulis lewatnya pasti gagal; jalankan Kirim DA di sesi BROM yang hidup untuk membuka sesi DA baru.")
            disconnectDaSession()
        }
    }

    fun disconnect() {
        // v1.2.4: sesi DA yang menempel ke koneksi BROM ini gugur
        // BERSAMA koneksinya — tanpa ini ia bertahan sebagai sesi
        // basi dan penulisan berikutnya (SYNC_SIGNAL) jatuh ke
        // koneksi mati (log perangkat 28 Nov 14:42:59).
        if (daSession?.isAttachedToBrom == true) {
            addLog("Sesi DA: koneksi BROM pemilik sesi attach diputus — sesi DA ikut gugur.")
            disconnectDaSession()
        }
        client?.close()
        connection?.close()
        client = null
        connection = null
        handshakeOk = false
        permRequested = false
        sessionStage = null
        sessionPid = null
        // Bacaan gerbang milik sesi/perangkat yang baru diputus —
        // jangan tampilkan sebagai bacaan perangkat berikutnya.
        lastGate = null
        // v1.0.1: sesi tangga yang sedang terbuka (T1 pernah jalan,
        // belum tuntas di T3b) ditutup TERCATAT saat koneksi BROM
        // diputus — berhenti tercatat, bukan hilang tanpa jejak.
        if (ladder.t1Passed && !ladder.t3bPassed) FlashSession.end(fsFile(), false)
        // v1.0: gerbang tangga Linecode milik sesi BROM ini — putus
        // koneksi menggugurkan semuanya (spec §6: per sesi).
        hwCodeRead = null
        ladder = LinecodeLogic.onDisconnect(ladder)
        t1VerdictText = null
        t2DoneText = null
        // v1.2.2: penanda sinkron koneksi BROM gugur bersama
        // koneksinya — attach sesi DA tidak lagi ditawarkan.
        daSyncedOnBrom = false
        // v1.3.7 (A): catatan DA1 lompatan milik sesi BROM ini.
        lastJumpDa1Patched = false
        // v1.4.14: pasangan + status Kamakiri2 milik sesi BROM ini.
        kamakiriPair = null
        kamakiriStatus = null
    }

    // v1.3.5 (C1): luncurkan operasi BROM/DA panjang sambil
    // mencatat Job-nya ke bromJob — satu-satunya pegangan
    // pembatalan kooperatif tombol Putuskan.
    fun launchBrom(block: suspend CoroutineScope.() -> Unit) {
        bromJob = scope.launch(block = block)
    }

    // v1.3.5 (C1): Putuskan yang SELALU bisa diketuk (membalik
    // gerbang busy v1.3.0 C-B5 untuk dua tombol putus ini —
    // keluhan perangkat 29 Nov: tombol mati saat busy mengurung
    // pengguna di loop yang gagal). Mekanismenya kooperatif:
    // Job dibatalkan, lalu koneksi ditutup — transfer bulk yang
    // sedang memblokir di thread IO gagal seketika saat koneksi
    // mati, dan penjaga isActive di titik lanjut tiap operasi
    // mencegah ekor coroutine menulis state basi sesudah putus.
    // busy dipaksa false di sini: status sibuk tidak boleh
    // pernah mengurung pengguna. Bila tidak ada operasi yang
    // jalan, kedua fungsi ini berperilaku persis putus biasa.
    fun cancelBromConnection() {
        bromJob?.cancel()
        bromJob = null
        // v1.3.7 (B3): kunci PID sesi ini SEBELUM disconnect()
        // mengosongkan sessionPid — loop Auto-Detect tidak boleh
        // menangkap ulang perangkat yang sama selama ia terus
        // tercolok (badai 29 Nov 10:37:12). Hanya jalur Putuskan
        // pengguna yang memasang kunci ini; putus programatik
        // (pembersihan sesi basi dsb.) tidak.
        disconnectLatchPid = sessionPid ?: disconnectLatchPid
        disconnect()
        busy = false
        addLog("Dihentikan pengguna — sesi BROM diputus.")
        // v1.3.7 (B2): satu baris keadaan target sesudah Putuskan.
        addLog("Target mungkin masih hidup di mode DA/preloader — matikan total sebelum tangkapan berikutnya.")
    }

    fun cancelDaSession() {
        bromJob?.cancel()
        bromJob = null
        disconnectDaSession()
        busy = false
        addLog("Dihentikan pengguna — sesi DA diputus.")
        // v1.3.7 (B2): satu baris keadaan target sesudah Putuskan.
        addLog("Target mungkin masih hidup di mode DA/preloader — matikan total sebelum tangkapan berikutnya.")
    }

    // v1.1.1 — Urutan Tes BROM Read-Only sebagai fungsi lokal, dipakai
    // tombol manual DAN jalur otomatis. Auto-run sesudah handshake
    // berhasil (dari Auto-Detect maupun tombol Hubungkan) adalah
    // perbaikan dari bukti perangkat v1.1.0: jendela preloader cuma
    // beberapa detik dan jeda manusia antara "sesi tertahan" dan
    // menekan tombol membunuh sesinya sebelum tes sempat jalan —
    // model SP Flash Tool: alat yang dipersenjatai menembak sendiri.
    // Tombol manual tetap bekerja untuk menjalankan ulang.
    fun runReadOnlyTest(auto: Boolean) {
        val brom = client ?: return
        if (busy) return
        busy = true
        bromReport = null
        verdict = null
        if (auto) {
            addLog("Tes BROM Read-Only OTOMATIS — dijalankan segera sesudah handshake berhasil, tanpa menunggu tombol.")
        }
        launchBrom {
            // v1.1.0: tahap laporan = tahap SESI yang terhubung
            // (sessionStage), bukan tebakan dari daftar USB —
            // sesi preloader yang ditahan dilaporkan PRELOADER
            // apa adanya, tidak pernah diklaim BROM.
            val stage = sessionStage
                ?: usbManager.deviceList.values
                    .firstOrNull {
                        val m = MtkDevices.classify(it)
                        m == MtkDevices.Mode.BROM || m == MtkDevices.Mode.PRELOADER
                    }
                    ?.let { BromReadOnlyLogic.detectStage(it.vendorId, it.productId) }
                ?: BromReadOnlyLogic.MtkStage.BROM
            val (report, gateCfg, hwCode) = withContext(Dispatchers.IO) {
                val hw = brom.getHwCodeFull()
                val cfg = brom.getTargetConfigFull()
                val soc = brom.getSocId()
                val me = brom.getMeId()
                Triple(
                    BromReadOnlyLogic.buildReport(stage, hw, cfg, soc, me),
                    cfg?.takeIf { it.ok }?.config,
                    hw?.takeIf { it.ok }?.hwCode,
                )
            }
            // v1.4.2 (item 5): probe READ32 whitelist — hanya untuk
            // hwcode 0x989 (MT6833) yang alamat watchdog-nya
            // bersumber persis (0x10007000, brom_config.py mtkclient);
            // hwcode lain dilewati tanpa menebak alamat. Hasilnya
            // dicatat BromClient ke log; penolakan = temuan.
            withContext(Dispatchers.IO) {
                if (ProbeV142Logic.read32Applies(hwCode)) {
                    brom.read32WatchdogProbe()
                }
            }
            // v1.3.5 (C1): dibatalkan pengguna di tengah jalan ->
            // jangan tulis state apa pun dari sesi yang sudah
            // diputus (Putuskan menutup koneksi; bacaan di atas
            // milik sesi mati).
            if (!isActive) return@launchBrom
            lastGate = gateCfg
            // v1.0: hw code terbaca = syarat masuk Linecode T1.
            // v1.1.0: HANYA bila sesi ini tahap BROM — gerbangnya
            // struktural di LinecodeLogic.unlockHwCodeForT1;
            // bacaan dari sesi preloader mengembalikan null di
            // sana sehingga T1/T2/Kirim DA tetap terkunci.
            hwCodeRead = LinecodeLogic.unlockHwCodeForT1(stage, hwCode)
            if (stage == BromReadOnlyLogic.MtkStage.PRELOADER && hwCode != null) {
                addLog("Tes BROM: HW code 0x%04X terbaca dari sesi PRELOADER — TIDAK membuka Linecode T1 (T1 hanya dari sesi BROM 0x0003).".format(hwCode))
            }
            busy = false
            bromReport = report
            report.forEach { addLog("Tes BROM: $it") }
            val cfgLine = report.firstOrNull { it.startsWith("Vonis terbaca:") }
            History.record(
                context, "Tes BROM Read-Only",
                cfgLine ?: "target config tidak terbaca",
                cfgLine != null,
            )
            if (cfgLine != null && !cfgLine.contains("tertutup")) sfx.success() else sfx.error()
        }
    }

    /**
     * v1.2.4: satu percobaan tangkapan + titik masuk retry-nya.
     * Kegagalan di titik mana pun (buka koneksi, buka interface,
     * handshake) mengulang SELURUH sambung+handshake di jendela
     * penampakan yang sama selama perangkatnya masih
     * ter-enumerasi — model loop connect mtkclient
     * (`while not self.cdc.connected`), bukan menunggu colok
     * ulang. Keputusan murninya di [CatchLogic.shouldRetryCatch]
     * (teruji offline, harness v124), diterapkan inline di tiap
     * titik gagal karena fungsi lokal Kotlin tidak mengenal
     * referensi-maju/saling-rekursi antar-fungsi lokal —
     * connectAttempt hanya merekursi DIRINYA. Bukti yang
     * menuntut ini: jendela preloader cuma ±2,5–3 detik dan
     * kegagalan satu percobaan (mis. blokir SET_LINE_CODING
     * 14:39:50) tidak boleh lagi berarti menunggu penampakan
     * berikutnya. Pembungkus connect() ada SESUDAH fungsi ini
     * (aturan deklarasi-sebelum-pakai yang sama).
     */
    fun connectAttempt(attempt: Int, windowStartMs: Long) {
        // v1.3.5 (B): percobaan baru menyembunyikan panduan tenang
        // tangkapan sebelumnya; cabang tenang memasangnya lagi
        // bila tanda tangannya muncul lagi.
        catchCalmHint = false
        // v1.1.0: yang boleh disambung = tahap BROM (0x0003, diprioritaskan)
        // ATAU preloader (0x2000) — sesi preloader ditahan untuk Tes
        // Read-Only saja. Di HP sehat yang tercolok cuma preloader yang
        // pernah muncul (terbukti di unit user 28 Nov 2026); menolaknya
        // membuat tes buta total, padahal mtkclient memulai sesinya
        // justru dari port preloader itu.
        val devices = usbManager.deviceList.values
        val device = devices.firstOrNull { MtkDevices.classify(it) == MtkDevices.Mode.BROM }
            ?: devices.firstOrNull { MtkDevices.classify(it) == MtkDevices.Mode.PRELOADER }
        if (device == null) {
            addLog("BROM: tidak ada perangkat BROM/preloader yang terhubung. Untuk memancingnya: lihat 'Panduan Masuk BROM' di tab ini — kandidat pertama Vol Down SAJA sambil colok, sesudah itu Vol Up+Down tekan-lalu-colok. Jendela preloader cuma beberapa detik: nyalakan Auto-Detect DULU, baru colok.")
            return
        }
        val stage = BromReadOnlyLogic.detectStage(device.vendorId, device.productId)
        if (!usbManager.hasPermission(device)) {
            addLog("BROM: meminta izin USB...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_BROM)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("BROM: gagal membuka koneksi.")
            // v1.2.4: retry dalam jendela yang sama bila perangkat
            // masih ter-enumerasi (CatchLogic.shouldRetryCatch).
            val presentNow = usbManager.deviceList.values.any {
                it.vendorId == device.vendorId && it.productId == device.productId
            }
            if (CatchLogic.shouldRetryCatch(attempt, presentNow, System.currentTimeMillis() - windowStartMs)) {
                addLogProgress("catch", "Tangkapan: mencoba lagi di jendela yang sama (percobaan ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                connectAttempt(attempt + 1, windowStartMs)
            }
            return
        }
        val brom = BromClient(conn, { addLog(it) }, { key, msg -> addLogProgress(key, msg) })
        if (!brom.open(device)) {
            conn.close()
            addLog("BROM: interface tidak bisa dibuka.")
            // v1.2.4: retry dalam jendela yang sama — pola yang
            // sama seperti kegagalan openDevice di atas.
            val presentNow = usbManager.deviceList.values.any {
                it.vendorId == device.vendorId && it.productId == device.productId
            }
            if (CatchLogic.shouldRetryCatch(attempt, presentNow, System.currentTimeMillis() - windowStartMs)) {
                addLogProgress("catch", "Tangkapan: mencoba lagi di jendela yang sama (percobaan ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                connectAttempt(attempt + 1, windowStartMs)
            }
            return
        }
        client = brom
        connection = conn
        // v1.2.4: koneksi BROM BARU menggugurkan sesi DA attach
        // milik koneksi sebelumnya (bila ada) — sesi basi tidak
        // boleh menulis ke DA yang hidup di koneksi baru ini.
        invalidateStaleDaSession("koneksi BROM baru tersambung")
        sessionStage = stage
        sessionPid = device.productId
        val variant = BromReadOnlyLogic.handshakeVariantForPid(device.productId)
        addLog(
            "BROM: tersambung ke ${MtkDevices.idString(device)} — tahap ${stage.name}, handshake varian ${variant.name}."
        )
        busy = true
        launchBrom {
            val ok = withContext(Dispatchers.IO) { brom.handshake(variant) }
            // v1.3.5 (C1): dibatalkan pengguna -> jangan sentuh
            // state sesi yang sudah diputus paksa.
            if (!isActive) return@launchBrom
            handshakeOk = ok
            busy = false
            if (!ok) {
                // v1.2.4: retry tangkapan dalam jendela yang sama
                // (keputusan murni CatchLogic) — sesi gagal dibuang
                // dulu, lalu sambung+handshake diulang utuh selama
                // perangkatnya masih ter-enumerasi.
                // v1.3.5 (B): keputusan kini lewat gerbang
                // shouldRetryCatchAfterFailure — tanda tangan
                // gema-tidak-terbalik TIDAK PERNAH di-retry di
                // jendela yang sama.
                val present = usbManager.deviceList.values.any {
                    it.vendorId == device.vendorId && it.productId == device.productId
                }
                val elapsed = System.currentTimeMillis() - windowStartMs
                if (brom.lastHandshakeUninvertedEcho) {
                    // v1.3.5 (B): berhenti total di jendela ini —
                    // sesi dilepas, kunci Auto-Detect dipasang
                    // untuk penampakan yang sama, dan pengguna
                    // menerima SATU baris panduan tenang (tanpa
                    // menebak mekanisme; mekanismenya UNSETTLED).
                    catchCalmHint = true
                    uninvertedLatchPid = device.productId
                    addLog("HP target belum siap ditangkap. Cabut kabel, pastikan HP target benar-benar mati, lalu colok lagi.")
                    disconnect()
                } else if (CatchLogic.shouldRetryCatchAfterFailure(attempt, present, elapsed, uninvertedEcho = false)) {
                    addLogProgress("catch", "Tangkapan: mencoba lagi di jendela yang sama (percobaan ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                    disconnect()
                    connectAttempt(attempt + 1, windowStartMs)
                } else {
                    if (attempt > 1) addLog("Tangkapan: $attempt percobaan dalam satu jendela, semua gagal.")
                    addLog("BROM: handshake gagal — lihat log. Coba cabut-colok dan ulangi dengan cepat.")
                    sfx.error()
                    // v1.3.0 (audit C-B3): selama Auto-Detect
                    // bersenjata, sesi gagal-handshake DILEPAS —
                    // dulu client mayat tetap dipegang dan loop
                    // Auto-Detect (yang hanya menyambung saat
                    // client == null) buntu permanen selama
                    // perangkatnya masih tercolok.
                    if (standby) {
                        addLog("Auto-Detect: sesi gagal-handshake dilepas otomatis supaya tangkapan berikutnya tidak terhalang sesi mayat.")
                        disconnect()
                    }
                }
            } else {
                if (stage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                    addLog("Sesi PRELOADER tertahan. Linecode terkunci di sesi ini; Kirim DA bisa dengan MT6833_2.bin terverifikasi.")
                }
                sfx.success()
                // v1.1.1: AUTO-RUN Tes Read-Only — tanpa jeda manusia
                // di antara handshake dan tes (jendela preloader
                // terlalu sempit untuk menunggu tombol ditekan).
                runReadOnlyTest(auto = true)
            }
        }
    }

    /** Titik masuk tangkapan (tombol Hubungkan, Auto-Detect, izin USB). */
    fun connect() {
        connectAttempt(1, System.currentTimeMillis())
    }

    // Auto-Detect BROM (permintaan user 24 Nov 2026): pantau terus perangkat
    // BROM dan sambung sendiri begitu muncul — jendela BROM cuma
    // sepersekian detik sebelum preloader mengambil alih, jadi balapan
    // pencet tombol manual hampir selalu kalah.
    // v1.1.0: dua perubahan dari bukti perangkat 28 Nov 2026 —
    //  (1) preloader (0x2000) yang muncul ikut ditangkap & DITAHAN
    //      (connect + handshake segera, model SP Flash Tool yang
    //      dipersenjatai sebelum colok) karena di HP sehat hanya itu
    //      yang pernah muncul, dan Tes Read-Only sah dari sesi itu;
    //  (2) SELAMA standby, setiap penampakan MediaTek (VID 0x0E8D,
    //      PID apa pun) dicatat attach/detach-nya dengan cap waktu
    //      berlalu — percobaan gagal menghasilkan data, bukan senyap.
    LaunchedEffect(standby) {
        if (standby) {
            val acc = BromReadOnlyLogic.SightingAccumulator()
            val startMs = System.currentTimeMillis()
            // v1.2.4: penghitung debounce pembersihan sesi basi —
            // sesi tertahan baru dibersihkan sesudah perangkatnya
            // absen di 3 polling berurutan (±300 ms), bukan satu
            // kedipan daftar USB.
            var heldAbsentPolls = 0
            addLog("Auto-Detect aktif — semua penampakan MediaTek dicatat. Colok target sekarang.")
            while (standby) {
                val elapsedMs = System.currentTimeMillis() - startMs
                val present = usbManager.deviceList.values
                    .filter { it.vendorId == BromReadOnlyLogic.VID_MEDIATEK }
                    .map { BromReadOnlyLogic.UsbDeviceKey(it.vendorId, it.productId) }
                acc.observe(present, elapsedMs).forEach { ev ->
                    val secs = "%.1f".format(ev.atMs / 1000.0)
                    when (ev) {
                        is BromReadOnlyLogic.SightingEvent.Attached -> {
                            addLog("Auto-Detect: terlihat ${ev.key.label()} (+$secs dtk)")
                            if (ev.key.productId == BromReadOnlyLogic.PID_PRELOADER) {
                                addLog("Auto-Detect: PRELOADER tertangkap — menyambung untuk menahan sesinya; Tes BROM Read-Only bisa jalan dari sesi preloader ini.")
                            }
                            if (ev.key.productId == BromReadOnlyLogic.PID_DA_MODE) {
                                // v1.3.7 (B1): 0x2001 dijelaskan,
                                // bukan diam — target masih hidup di
                                // mode DA dan TIDAK akan di-handshake
                                // sebagai preloader oleh loop ini.
                                addLog("Auto-Detect: target masih di mode DA (PID 0x2001, DA1 aktif di RAM) — bukan preloader; matikan total lalu colok lagi untuk tangkapan baru.")
                            }
                        }
                        is BromReadOnlyLogic.SightingEvent.Detached ->
                            addLog("Auto-Detect: lepas ${ev.key.label()} (+$secs dtk)")
                    }
                }
                // v1.2.4: bersihkan sesi tertahan yang BASI
                // (keputusan murni CatchLogic.heldSessionIsStale).
                // Sebelumnya receiver lepas USB hanya mencatat
                // log; sesi mayat tetap dipegang dan gerbang
                // client == null di bawah menghalangi SEMUA
                // tangkapan berikutnya tanpa jejak — 9 jendela
                // gagal senyap di log perangkat 28 Nov (mis.
                // 12:43:17, 14:41:24: "tertangkap" tercatat,
                // lalu tidak ada aktivitas sambung sama sekali).
                if (client != null) {
                    val heldPresent = present.any { it.productId == sessionPid }
                    heldAbsentPolls = if (heldPresent) 0 else heldAbsentPolls + 1
                    if (heldAbsentPolls >= 3 && CatchLogic.heldSessionIsStale(true, heldPresent)) {
                        heldAbsentPolls = 0
                        addLog("Auto-Detect: sesi tertahan sebelumnya sudah lepas dari USB — dibersihkan supaya penampakan berikutnya bisa ditangkap.")
                        disconnect()
                    }
                } else {
                    heldAbsentPolls = 0
                }
                // v1.3.5 (B): kunci anti-tangkap-ulang — perangkat
                // yang baru saja memberi tanda tangan
                // gema-tidak-terbalik tidak ditangkap ulang selama
                // ia terus terlihat (badai tangkapan 29 Nov 07:43
                // tidak boleh berulang); kunci lepas begitu ia
                // hilang dari daftar USB — colok ulang adalah
                // kesempatan baru yang sah.
                val latchPid = uninvertedLatchPid
                if (latchPid != null && usbManager.deviceList.values.none { it.productId == latchPid }) {
                    uninvertedLatchPid = null
                }
                // v1.3.7 (B3): kunci Putuskan pengguna — pola lepas
                // yang sama: PID hilang dari daftar USB = kunci
                // gugur, colok berikutnya ditangkap normal.
                if (CatchLogic.disconnectLatchClears(disconnectLatchPid, present.map { it.productId }.toSet())) {
                    disconnectLatchPid = null
                }
                if (client == null) {
                    val devices = usbManager.deviceList.values
                    val device = devices.firstOrNull { MtkDevices.classify(it) == MtkDevices.Mode.BROM }
                        ?: devices.firstOrNull { MtkDevices.classify(it) == MtkDevices.Mode.PRELOADER }
                    if (device == null) {
                        permRequested = false
                    } else if (device.productId == uninvertedLatchPid ||
                        CatchLogic.disconnectLatchBlocks(disconnectLatchPid, device.productId)
                    ) {
                        // Terkunci: jangan sambung, jangan minta
                        // izin — tunggu perangkat dicabut. (Dua kunci:
                        // gema-tidak-terbalik v1.3.5 dan Putuskan
                        // pengguna v1.3.7.)
                    } else if (usbManager.hasPermission(device)) {
                        permRequested = false
                        connect()
                    } else if (!permRequested && System.currentTimeMillis() - permDeniedAtMs >= 10_000) {
                        // v1.3.0 (audit C-B4): jeda 10 dtk sesudah
                        // penolakan terakhir — tidak spam dialog,
                        // tidak diam selamanya.
                        permRequested = true
                        addLog("Auto-Detect: perangkat ${MtkDevices.classify(device).name} terdeteksi, meminta izin USB...")
                        requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_BROM)
                    }
                }
                // v1.2.4: polling 100 ms (CatchLogic) — nilai lama
                // 500 ms bisa membuang sampai setengah detik dari
                // jendela tangkapan ±2,5–3 detik sebelum connect()
                // bahkan dimulai.
                delay(CatchLogic.AUTO_DETECT_POLL_MS)
            }
        }
    }

    DisposableEffect(Unit) {
        val receiver = registerUsbReceiver(context, listOf(ACTION_USB_PERMISSION_BROM)) { intent ->
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                addLog("BROM: izin USB diberikan.")
                connect()
            } else {
                // v1.3.0 (audit C-B4): penolakan dicatat waktunya;
                // Auto-Detect meminta lagi sesudah jeda 10 detik
                // selama perangkat masih tercolok (dulu: tidak
                // pernah meminta lagi, tanpa penjelasan di log).
                permRequested = false
                permDeniedAtMs = System.currentTimeMillis()
                addLog("BROM: izin USB ditolak. Auto-Detect akan meminta lagi sesudah jeda 10 detik selama perangkat masih tercolok.")
            }
        }
        onDispose {
            context.unregisterReceiver(receiver)
            client?.close()
            connection?.close()
        }
    }

    val daPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            daName = queryDisplayName(context, uri)
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                daBytes = bytes
                if (bytes != null) {
                    saveRecent(context, "recent_da", uri, daName, bytes.size.toLong())
                    recentDa = loadRecent(context, "recent_da")
                }
                addLog("File DA dipilih: $daName (${formatSize(bytes?.size?.toLong() ?: -1)})")
            }
        }
    }

    // v1.0 (E): simpan hasil Backup NVRAM/NVDATA ke file pilihan user.
    val backupSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val pending = backupData
        backupData = null
        if (uri != null && pending != null) {
            val (partition, bytes) = pending
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        true
                    } catch (e: Exception) {
                        addLog("Backup $partition: gagal menulis file: ${e.message}")
                        false
                    }
                }
                if (ok) {
                    val sha = DaInspectorLogic.sha256Hex(bytes)
                    backupResultText = "Backup $partition tersimpan: ${formatSize(bytes.size.toLong())}, SHA-256 $sha"
                    addLog("Backup $partition tersimpan (${bytes.size} byte), SHA-256: $sha")
                    History.record(context, "Backup ${partition.uppercase()}", "SHA-256 $sha", true)
                    sfx.success()
                } else {
                    sfx.error()
                }
            }
        }
    }

    // v0.26 — Cek DA & Auth: file dibaca sebagai DATA (header +
    // string), tidak pernah dikirim ke mana pun. File besar dibaca
    // sebagian (4 MB pertama) dan keterbatasannya dinyatakan di hasil.
    val inspectorPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            inspectName = name
            inspectResult = null
            inspectSha256 = null
            inspectKnown = null
            scope.launch {
                var scannerLines: List<String> = emptyList()
                val outcome = withContext(Dispatchers.IO) {
                    val declaredSize = querySize(context, uri)
                    var sample = ByteArray(0)
                    var totalRead = 0L
                    // v0.28 fitur 4: SHA-256 dihitung STREAMING satu
                    // lintasan penuh (file sebesar apa pun aman —
                    // yang disimpan tetap hanya sampel 4 MB pertama
                    // untuk parse), lalu dicocokkan ke basis dikenal.
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val cap = 4 * 1024 * 1024
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                digest.update(buf, 0, n)
                                totalRead += n
                                if (out.size() < cap) {
                                    out.write(buf, 0, minOf(n, cap - out.size()))
                                }
                            }
                            sample = out.toByteArray()
                        }
                    } catch (e: Exception) {
                        addLog("Gagal membaca file: ${e.message}")
                    }
                    val complete = totalRead <= sample.size.toLong()
                    // v1.4.2 (item 4): pemindai DA offline atas sampel
                    // UTUH (file <= 4 MB) yang terparse sebagai
                    // kontainer AllInOne; file lebih besar / bukan
                    // kontainer = tidak ada laporan (dinyatakan lewat
                    // ketiadaannya, bukan ditebak).
                    if (complete && sample.isNotEmpty()) {
                        val da1Ext = DaInspectorLogic.extractDa1(sample, 0x200000)
                        val da2Ext = DaPatchLogic.extractDa2(sample)
                        if (da1Ext != null && da2Ext != null) {
                            val binding = DaPatchLogic.computeHashBinding(da1Ext.bytes, da2Ext.bytes, da2Ext.region.sigLen.toInt())
                            val bindingOk = binding?.let { DaPatchLogic.verifyBinding(da1Ext.bytes, da2Ext.bytes, it) }
                            scannerLines = listOf(
                                "Pemindai DA offline: ikat hash DA1<->DA2 ${if (bindingOk == true) "COCOK (pos ${binding!!.pos}, mode ${binding.mode})" else "tidak terverifikasi"}.",
                            ) + ProbeV142Logic.scannerReportLines(
                                ProbeV142Logic.scanCarbonaraMarkers(da1Ext.bytes),
                                ProbeV142Logic.tecnoModulusPresent(sample),
                                ProbeV142Logic.slaModulusPresent(sample),
                            )
                        }
                    }
                    val fileSize = if (declaredSize >= 0) declaredSize else totalRead
                    val shaHex = if (totalRead > 0) {
                        digest.digest().joinToString("") { "%02x".format(it) }
                    } else {
                        null
                    }
                    Triple(
                        DaInspectorLogic.inspect(name, fileSize, sample, complete),
                        shaHex,
                        shaHex?.let { KnownDaDatabase.lookup(it) },
                    )
                }
                val (result, shaHex, known) = outcome
                inspectResult = result
                inspectSha256 = shaHex
                inspectKnown = known
                addLog("Cek DA & Auth: $name -> ${result.kindLabel}")
                if (shaHex != null) addLog("SHA-256: $shaHex")
                if (known != null) {
                    addLog("Basis dikenal: COCOK — ${known.displayName}")
                } else if (shaHex != null) {
                    addLog("Basis dikenal: tidak ada di basis dikenal (bukan vonis buruk).")
                }
                addLog("Vonis: ${result.verdict}")
                // v1.4.2 (item 4): laporan pemindai DA offline —
                // dihitung di dalam withContext di atas (sampel utuh
                // <= 4 MB + kontainer terparse). Isinya: verifikasi
                // ikat hash DA1<->DA2, pindai 5 marker Carbonara di
                // region DA1, kehadiran modulus tecno.auth + blob
                // modulus SLA DA2 di kontainer. Murni baca file.
                scannerLines.forEach { addLog(it) }
                History.record(context, "Cek DA & Auth", "$name: ${result.kindLabel}", true)
                sfx.success()
            }
        }
    }

    // (Judul layar di TopAppBar v1.3.0.)
    // v1.3.4: mesin deep link pencarian PENSIUN bersama destinasi
    // Cari — seksi lipat (advOpen/guideOpen/diagOpen/fwInfoOpen)
    // dibuka manual lewat judulnya, seperti sebelumnya lewat ketuk.

    SectionCard("Connection",
        infoTitle = "About Connection",
        infoText = "Terbukti di P661N (firmware V660): Read-Only Test, Send DA diterima + DAA lolos, JUMP_DA, sesi DA tersinkron, info storage terbaca. Belum terbukti: Upload DA2 + Partition Table, Backup NVRAM. Sesi PRELOADER tertahan: cukup untuk Read-Only Test & Send DA. Linecode: hanya dari BROM murni (0x0003).") {
        // v1.4.3 (perintah user 18:06): label Experimental —
        // UI saja, perilaku BROM tidak berubah.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
            ExperimentalBadge()
            Text(
                "Belum tuntas — sebagian jalur belum terbukti di perangkat.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v1.3.5 (B): panduan tenang sesudah tangkapan berhenti
        // karena gema-tidak-terbalik — satu baris, warna netral,
        // tanpa menebak sebab. Tampil juga saat sesi sudah dilepas
        // (client == null), karena di situlah pengguna membacanya.
        if (catchCalmHint) {
            Text(
                "HP target belum siap ditangkap. Cabut kabel, pastikan HP target benar-benar mati, lalu colok lagi.",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (client == null) {
            // v1.3.4 (panel P7 selamat DIMODIFIKASI — statis, bukan
            // tukar gaya dinamis): Hubungkan turun permanen ke
            // tonal, supaya satu-satunya fill kuat di layar BROM
            // adalah "Kirim DA + Lompat" (error = penanda bahaya).
            FilledTonalButton(onClick = { connect() }, modifier = Modifier.fillMaxWidth()) {
                Text("Connect")
            }
        } else {
            Text(
                when {
                    sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER && handshakeOk ->
                        "Terhubung ke PRELOADER — sesi tertahan, siap dipakai."
                    sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER ->
                        "Terhubung ke PRELOADER — handshake belum berhasil."
                    handshakeOk -> "Terhubung ke BROM — siap dipakai."
                    else -> "Terhubung — handshake belum berhasil."
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (handshakeOk) StatusOk else StatusWarn,
            )
            if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                // v1.3.5 (C3): pendek & polos — detail PID/gerbang
                // teknis tinggal di log & laporan tes.
                Text(
                    "Sesi PRELOADER, bukan BROM. Linecode tidak bisa dari sini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // v1.3.5 (C1): Putuskan SELALU bisa diketuk — gerbang
            // busy v1.3.0 (audit C-B5) DIBALIK untuk tombol ini:
            // pembatalan kini kooperatif (Job dibatalkan + koneksi
            // ditutup + penjaga isActive), jadi completion handler
            // tidak lagi bisa kalah balapan dari reset disconnect().
            OutlinedButton(onClick = { cancelBromConnection() }) { Text("Disconnect") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Auto-Detect",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = standby, onCheckedChange = { standby = it })
        }
        if (standby) {
            Text(
                "Auto-Detect aktif: colok HP target yang mati.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // v1.1.0 — Watch mode Deteksi: akumulator hidup di level
    // komposable supaya tombol Berhenti bisa menerbitkan hasil dari
    // keadaan terakhir walau effect-nya dibatalkan.
    val watchAcc = remember { BromReadOnlyLogic.SightingAccumulator() }

    fun publishWatchResults() {
        val sightings = watchAcc.snapshot()
        if (sightings.isEmpty()) {
            stageInfo = "Pengamatan selesai: tidak ada perangkat USB yang terlihat sama sekali selama jendela pengamatan."
            stageAdvice = emptyList()
            addLog("Deteksi (watch): tidak ada perangkat USB terlihat selama pengamatan.")
        } else {
            val lines = sightings.map { s ->
                val stage = BromReadOnlyLogic.detectStage(s.key.vendorId, s.key.productId)
                "${s.key.label()} — ${BromReadOnlyLogic.stageLabel(stage)} " +
                    "[pertama terlihat +${"%.1f".format(s.firstSeenMs / 1000.0)} dtk, ${if (s.presentNow) "masih terhubung" else "sudah lepas"}]"
            }
            stageInfo = lines.joinToString("\n")
            lines.forEach { addLog("Deteksi (watch): $it") }
            stageAdvice = sightings
                .map { BromReadOnlyLogic.detectStage(it.key.vendorId, it.key.productId) }
                .distinct()
                .flatMap { BromReadOnlyLogic.stageExplanation(it) }
                .distinct()
            stageAdvice.forEach { addLog("Deteksi (watch) tahap: $it") }
        }
    }

    LaunchedEffect(watching) {
        if (watching) {
            val startMs = System.currentTimeMillis()
            while (watching) {
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed >= 15_000) break
                val present = usbManager.deviceList.values.map {
                    BromReadOnlyLogic.UsbDeviceKey(it.vendorId, it.productId)
                }
                watchAcc.observe(present, elapsed).forEach { ev ->
                    val secs = "%.1f".format(ev.atMs / 1000.0)
                    when (ev) {
                        is BromReadOnlyLogic.SightingEvent.Attached ->
                            addLog("Deteksi (watch): terlihat ${ev.key.label()} (+$secs dtk)")
                        is BromReadOnlyLogic.SightingEvent.Detached ->
                            addLog("Deteksi (watch): lepas ${ev.key.label()} (+$secs dtk)")
                    }
                }
                watchSightings = watchAcc.snapshot()
                watchElapsedMs = elapsed
                delay(200)
            }
            if (watching) {
                // Berakhir karena 15 detik habis (bukan distop user).
                watching = false
                publishWatchResults()
            }
        }
    }

    // ------------------------------------------------------------------
    // v0.26 — Tes BROM Read-Only: deteksi tahap USB,
    // lalu handshake + GET_HW_CODE + GET_TARGET_CONFIG + GET_SOC_ID
    // + GET_ME_ID, lalu BERHENTI. Tidak ada SEND_AUTH / SEND_DA.
    // ------------------------------------------------------------------
    SectionCard("Send DA",
        infoTitle = "About Send DA",
        infoText = "Upload DA1 ke SRAM target + eksekusi via JUMP_DA (SEND_DA + JUMP_DA).\n\n• Linecode — syarat: Stage 2 lolos + MT6833_2.bin terverifikasi hash. DA1 terikat hash; DA2 pasangan ter-patch anti-rollback untuk Upload DA2.\n\n• Klasik — ekstrak region DA1 dari kontainer AllInOne; sesi PRELOADER hanya menerima MT6833_2.bin terpin hash (fd05df0a…).\n\nDA hanya di SRAM — tanpa tulis flash. Keluar sesi DA: cabut kabel, nyalakan target normal. Dialog konfirmasi menampilkan gate keamanan (SBC/SLA/DAA) dari Read-Only Test terakhir.") {
        OutlinedButton(
            onClick = { daPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            Text(if (daBytes == null) "Select DA File (.bin)" else "Change DA File")
        }
        if (daBytes == null && recentDa != null) {
            // v1.3.4: jalan pintas satu ketuk untuk file DA yang
            // sama dengan sesi sebelumnya (diingat via saveRecent).
            val rec = recentDa!!
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            try {
                                context.contentResolver.openInputStream(rec.uri)?.use { it.readBytes() }
                            } catch (e: Exception) {
                                null
                            }
                        }
                        if (bytes != null) {
                            daBytes = bytes
                            daName = rec.name
                            addLog("File DA terakhir dipakai lagi: ${rec.name} (${formatSize(bytes.size.toLong())})")
                        } else {
                            addLog("File DA terakhir tidak bisa dibaca lagi \u2014 pilih ulang file DA.")
                            recentDa = null
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text("Use Last DA: ${rec.name}")
            }
        }
        if (daBytes != null) {
            Text(
                "$daName • ${formatSize(daBytes!!.size.toLong())}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v0.27: nyatakan dari awal apa yang AKAN dikirim — region DA1
        // hasil ekstrak (dengan sig-nya) atau file mentah apa adanya.
        val daExtraction = remember(daBytes) { daBytes?.let { DaInspectorLogic.extractDa1(it) } }
        if (daBytes != null) {
            Text(
                if (daExtraction != null) {
                    "Kontainer AllInOne terdeteksi: yang dikirim = region DA1 ${formatSize(daExtraction.bytes.size.toLong())} @0x%08X (sig ${daExtraction.region.sigLen} byte) — BUKAN file utuh.".format(daExtraction.region.addr)
                } else {
                    "Bukan kontainer AllInOne yang dikenali: file dikirim apa adanya sebagai image DA mentah."
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v1.0.1: penolakan hash tangga dinyatakan di tempat file
        // dipilih — file ini tetap boleh untuk Kirim DA klasik,
        // tetapi TIDAK akan pernah jadi pasangan ter-patch tangga.
        (ladderPairResult as? DaPatchLogic.LadderPairResult.HashRejected)?.let { rej ->
            Text(
                DaPatchLogic.ladderHashRejectionMessage(rej.actualSha256),
                // v1.3.6 (D): vonis file (belum ada aksi yang gagal) = peringatan abu, bukan merah.
                style = MaterialTheme.typography.labelMedium, color = StatusWarn,
            )
        }
        if (ladderPairResult is DaPatchLogic.LadderPairResult.StructureInvalid) {
            Text(
                "Hash file cocok dengan MT6833_2.bin terverifikasi, tetapi pasangan ter-patch tidak bisa disusun dari strukturnya — tangga berhenti di sini; Send DA klasik tetap tersedia.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
            )
        }
        // v1.2.0: kecocokan hash terpin file pilihan — gerbang Kirim DA
        // klasik dari sesi PRELOADER (LinecodeLogic.classicDaVerdict).
        // Pemeriksaannya SHA-256 UTUH kontainer, fungsi yang sama
        // dengan gerbang tangga (DaPatchLogic.containerMatchesSpec).
        val daPinned = daBytes?.let { DaPatchLogic.containerMatchesSpec(it) } == true
        if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) {
            if (daPinned) {
                Text(
                    "Sesi PRELOADER: file cocok dengan MT6833_2.bin terverifikasi — Send DA bisa dari sini. DA hanya di SRAM, tidak menulis flash.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                )
            } else {
                Text(
                    "Sesi PRELOADER: Send DA hanya menerima MT6833_2.bin terverifikasi. File ini tidak cocok.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                )
            }
        }
        Button(
            onClick = { confirmDa = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && !busy &&
                LinecodeLogic.canSendClassicDa(sessionStage, handshakeOk, daBytes != null, daPinned),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
            Text("Send DA")
        }
    }

    // ------------------------------------------------------------------
    // v1.4.14 — BROM Patch (Kamakiri2).
    //
    // Mode ini HANYA untuk unit yang sudah parkir di BROM karena
    // jalannya sendiri (PID 0x0003). Ia memuat payload Kamakiri2 ke
    // SRAM, menjalankan payload, lalu mengirim DA1 dari kontainer
    // pasangan yang SUDAH ter-patch — tanpa menambal apa pun dan
    // tanpa menyentuh preloader. Sesi preloader (0x2000) ditolak
    // bernama di gerbang, bukan di tengah jalan.
    // ------------------------------------------------------------------
    val kamakiriGate = Kamakiri2Logic.gate(
        hasSession = client != null,
        handshakeOk = handshakeOk,
        stage = sessionStage,
        hwCode = hwCodeRead,
        payloadVerified = payloadVerified,
        pairOk = kamakiriOk != null,
        pairText = kamakiriRejectText,
        busy = busy,
    )
    SectionCard("BROM Patch (Kamakiri2)",
        infoTitle = "About BROM Patch (Kamakiri2)",
        infoText = "Eksperimental. Jalur ini memuat payload Kamakiri2 (612 byte, SHA-256 terpin) ke SRAM BROM lewat primitif 0xDA, menjalankan payload, lalu mengirim DA1 dari kontainer pasangan yang SUDAH ter-patch (MT6833_2-PAIR-KAMAKIRI.bin, SHA-256 ca053daf…). DA2 pasangan yang sama dipakai Tahap 3b — 0x10A4C diperiksa 00 20 70 47 sebelum BOOT_TO.\n\nGerbang: sesi aktif + tahap BROM murni (PID 0x0003) + handshake + kontainer pasangan lolos verifyPair + tidak sibuk. Sesi PRELOADER (0x2000) TIDAK PERNAH membuka mode ini.\n\nTidak ada perintah crash preloader. Tidak ada penambalan DA di aplikasi. Tidak ada DA2 stok di jalur ini. Preloader tidak disentuh sama sekali. Semua klaim perangkat: UNSETTLED — belum pernah dijalankan ke unit mana pun.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
            ExperimentalBadge()
            Text(
                "Eksperimental — jalur ini belum pernah dijalankan ke perangkat.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Parameter 0x0989: WDT 0x%08X • PTR_USBDL 0x%04X • PTR_DA 0x%04X • payload @0x%08X • DA1 @0x%08X".format(
                Kamakiri2Logic.WDT, Kamakiri2Logic.PTR_USBDL, Kamakiri2Logic.PTR_DA,
                Kamakiri2Logic.PAYLOAD_ADDR, Kamakiri2Logic.DA_LOAD_ADDR,
            ),
            style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (val check = kamakiriCheck) {
            is DaPatchLogic.PairVerdict.Ok -> {
                Text(
                    "Pasangan terverifikasi: DA1 ${check.evidence.da1Sha256.take(12)}… • DA2 ${check.evidence.da2NoSigSha256.take(12)}… • 0x10A4C = ${check.evidence.patchAt10A4C} • ikatan ${if (check.evidence.bindingOk) "COCOK" else "GAGAL"}.",
                    style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = StatusOk,
                )
            }
            is DaPatchLogic.PairVerdict.Rejected -> {
                check.reasons.forEach { reason ->
                    Text("Tolak: $reason", style = MaterialTheme.typography.labelMedium, color = StatusWarn)
                }
            }
            null -> {
                Text(
                    "Pilih MT6833_2-PAIR-KAMAKIRI.bin di seksi Send DA dulu. File DA lain tidak membuka mode ini.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            kamakiriGate.text,
            style = MaterialTheme.typography.labelMedium,
            color = if (kamakiriGate.open) StatusOk else StatusWarn,
        )
        kamakiriStatus?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
            onClick = { confirmKamakiri = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = kamakiriGate.open,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
            Text("Run BROM Patch (Kamakiri2) — Experimental")
        }
        Text(
            "DA1 hanya dimuat ke SRAM. Tidak ada tulis flash di mode ini; Tahap 3b sesudahnya tetap read-only (PGPT).",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // ------------------------------------------------------------------
    // v1.0 — Sesi DA (Tahap 3). 3a = sinkronisasi DA1 + info
    // storage. 3b = BOOT_TO DA2 ter-patch -> PGPT + slot aktif
    // dari misc. Sesudah 3b: backup NVRAM/NVDATA read-only. Semua
    // opcode sesi adalah konstanta enum allowlist DaSessionLogic
    // (tervalidasi di sendCmd; dua perintah setup syncSession
    // divalidasi eksplisit) — tidak ada perintah tulis DA di
    // jalur ini.
    // v1.2.2 (bedah JUMP_DA, J5): DA1 TIDAK re-enumerasi ke PID
    // 0x2001 — ia tinggal di koneksi BROM yang sama dan mengirim
    // byte sinkron 0xC0 di sana (sudah dikonsumsi otomatis oleh
    // jalur Kirim DA). Tombol di bawah MENEMPEL ke koneksi itu
    // (handoff transport) bila sinkron terbukti; pemindaian
    // perangkat 0x2001 hanya fallback berlabel jujur.
    // v1.2.4: rantai pasca-lompatan kini OTOMATIS (attach + sinkron
    // + info storage di alur Kirim DA yang sama); tombol di bawah
    // adalah jalur ULANG bila rantai otomatis berhenti di tengah.
    // v1.3.3 (hierarki tombol, acuan Wear Buttons + M3): tombol
    // seksi ini TURUN satu tingkat jadi FilledTonalButton — aksi
    // dominan tunggal layar BROM tetap "Kirim DA + Lompat" (fill
    // error, penanda bahaya sadar); Hubungkan Sesi DA / Tahap 3a /
    // Tahap 3b adalah langkah sesi, bukan saingannya. Pola yang
    // sama: "Jalankan Tes BROM Read-Only" & "Jalankan Tahap 1"
    // tonal; "Jalankan Tahap 2" TETAP error (aksi bahaya).
    // ------------------------------------------------------------------
    SectionCard("DA Session",
        infoTitle = "About DA Session",
        infoText = "Sync + Storage Info: otomatis pasca-JUMP_DA di koneksi yang sama (DA1 tidak re-enumerasi; byte sinkron 0xC0; umur DA1 pra-sinkron ±20 detik). Scan PID 0x2001 = fallback.\n\nUpload DA2: upload DA2 ter-patch anti-rollback, baca PGPT + slot aktif dari partisi misc. Backup NVRAM/NVDATA (read-only) terbuka sesudahnya.\n\nPerintah tulis DA (WRITE_DATA / FORMAT): terbangun di lapisan protokol, terbukti offline, SENGAJA belum terhubung ke tombol — sesi DA2 belum terbukti di perangkat. DOWNLOAD / FORMAT_PARTITION tidak dibangun.\n\nTombol seksi ini = jalur ulang manual bila rantai otomatis berhenti.") {
        if (daSyncedOnBrom && daSession == null) {
            Text(
                "DA hidup di koneksi BROM — tekan Connect DA Session sekarang, DA hanya hidup ±20 detik.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
            )
        }
        if (daSession == null) {
            FilledTonalButton(
                onClick = {
                    // v1.2.2 (J5): dahulukan handoff transport ke
                    // koneksi BROM bila byte sinkron sudah terbaca
                    // di sana (keputusan murni DaSessionLogic).
                    val brom = client
                    val route = DaSessionLogic.t3aAttachRoute(daSyncedOnBrom && brom != null)
                    if (route == DaSessionLogic.DaAttachRoute.ATTACH_BROM_CONNECTION && brom != null) {
                        val inEp = brom.daInEndpoint()
                        val outEp = brom.daOutEndpoint()
                        if (inEp == null || outEp == null) {
                            addLog("Sesi DA: endpoint koneksi BROM tidak tersedia — handoff transport batal, coba Putuskan lalu sambung ulang BROM.")
                            return@FilledTonalButton
                        }
                        val session = DaSessionClient(brom.daConnection()) { addLog(it) }
                        val initial = brom.drainRx()
                        if (!session.attach(inEp, outEp, initial, syncBytePreConsumed = true, iface = brom.daInterface())) {
                            addLog("Sesi DA: handoff transport ke koneksi BROM gagal.")
                            return@FilledTonalButton
                        }
                        daSession = session
                        // v1.3.7 (A): sesi tempel manual mewarisi
                        // identitas DA1 lompatan sesi BROM ini.
                        daSentPatched = lastJumpDa1Patched
                        // Koneksi milik BromClient — daConnection
                        // SENGAJA null supaya tidak ditutup di sini.
                        daConnection = null
                        // v1.2.4: catat pemilik attach — sesi ini
                        // gugur begitu BromClient ini bukan lagi
                        // koneksi BROM yang aktif.
                        daSessionBromOwner = brom
                        addLog("Sesi DA: terhubung lewat koneksi BROM yang sama. Lanjut Tahap 3a segera — DA1 tidak menunggu lama.")
                        sfx.success()
                        return@FilledTonalButton
                    }
                    // Fallback jujur: pindai perangkat yang sungguh
                    // re-enumerasi sebagai DA mode (PID 0x2001).
                    addLog("Sesi DA (fallback): tidak ada sinkron DA di koneksi BROM sesi ini — memindai perangkat DA mode (0x0E8D:0x2001).")
                    val device = usbManager.deviceList.values.firstOrNull {
                        it.vendorId == BromReadOnlyLogic.VID_MEDIATEK && it.productId == 0x2001
                    }
                    if (device == null) {
                        addLog("Sesi DA: tidak ada perangkat DA mode (0x0E8D:0x2001). DA harus sudah melompat & re-enumerasi dulu.")
                        return@FilledTonalButton
                    }
                    if (!usbManager.hasPermission(device)) {
                        addLog("Sesi DA: meminta izin USB — sesudah diberikan, tekan tombol ini lagi.")
                        requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_BROM)
                        return@FilledTonalButton
                    }
                    val conn = usbManager.openDevice(device)
                    if (conn == null) {
                        addLog("Sesi DA: gagal membuka koneksi.")
                        return@FilledTonalButton
                    }
                    val session = DaSessionClient(conn) { addLog(it) }
                    if (!session.open(device)) {
                        conn.close()
                        addLog("Sesi DA: interface tidak bisa dibuka.")
                        return@FilledTonalButton
                    }
                    daSession = session
                    daConnection = conn
                    // v1.3.7 (A): pengetahuan terbaik yang ada
                    // tentang DA1 residen perangkat ini adalah
                    // lompatan terakhir aplikasi ini sendiri.
                    daSentPatched = lastJumpDa1Patched
                    // Sesi buka-sendiri: tidak terikat BromClient.
                    daSessionBromOwner = null
                    addLog("Sesi DA: terhubung ke perangkat DA mode.")
                    sfx.success()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text("Connect DA Session")
            }
        } else {
            Text(
                if (daSession!!.sessionSynced) "Sesi DA tersinkron (agent: ${daSession!!.connectionAgent ?: "?"})." else "Sesi DA terhubung — belum sinkronisasi.",
                style = MaterialTheme.typography.titleSmall,
                color = if (daSession!!.sessionSynced) StatusOk else StatusWarn,
            )
            // v1.3.5 (C1): selalu bisa diketuk — pembatalan
            // kooperatif yang sama seperti Putuskan BROM.
            OutlinedButton(onClick = { cancelDaSession() }) { Text("Disconnect") }
        }
        FilledTonalButton(
            onClick = {
                // v1.2.4: sesi attach yang pemilik BROM-nya sudah
                // gugur dibuang SEBELUM penulisan apa pun — menulis
                // SYNC_SIGNAL lewat koneksi mati adalah kegagalan
                // perangkat 28 Nov 14:42:59.
                invalidateStaleDaSession("sebelum Tahap 3a")
                val session = daSession ?: run { sfx.error(); return@FilledTonalButton }
                busy = true
                launchBrom {
                    val info = withContext(Dispatchers.IO) {
                        if (!session.sessionSynced && !session.syncSession()) {
                            null
                        } else {
                            val storage = session.readStorageInfo()
                            if (storage != null) session.readExpireDate()
                            storage
                        }
                    }
                    // v1.3.5 (C1): dibatalkan pengguna -> hasil sesi
                    // yang sudah diputus tidak ditulis ke tangga.
                    if (!isActive) return@launchBrom
                    busy = false
                    FlashSession.step(
                        fsFile(), "Tahap 3a sinkron + info storage",
                        info?.kindLabel ?: "tidak terbaca", info != null,
                    )
                    if (info != null) {
                        daStorage = info
                        ladder = LinecodeLogic.onT3aPassed(ladder)
                        addLog("Tahap 3a LOLOS: DA1 hidup, info storage terbaca.")
                        History.record(context, "Linecode Tahap 3a", "storage ${info.kindLabel} total ${info.totalSize}", true)
                        sfx.success()
                    } else {
                        addLog("Tahap 3a belum lolos — detail di log sesi DA.")
                        History.record(context, "Linecode Tahap 3a", "info storage tidak terbaca", false)
                        sfx.error()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && LinecodeLogic.canRunT3a(ladder) && !busy,
        ) {
            Text("Sync + Storage Info")
        }
        if (!ladder.daJumped && !ladder.classicDaJumped) {
            Text(
                "Sync terkunci sampai DA melompat di sesi ini (Send DA).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        daStorage?.let { info ->
            Text(
                "Storage terbaca (3a): ${info.kindLabel}, block ${info.blockSize} byte, total ${formatSize(info.totalSize)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = StatusOk,
            )
            info.sections.forEach { (label, size) ->
                Text("  $label = ${formatSize(size)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
            Text(
                "  CID = ${info.cidHex}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            )
        }
        FilledTonalButton(
            onClick = {
                // v1.2.4: penjaga basi yang sama seperti Tahap 3a.
                invalidateStaleDaSession("sebelum Tahap 3b")
                val session = daSession ?: run { sfx.error(); return@FilledTonalButton }
                // v1.3.7 (A): sesi yang sudah ditolak BOOT_TO mati
                // untuk 3b — satu baris vonis netral, tanpa spam
                // ERROR generik 0xC0010001 seperti log v1.3.6.
                if (session.bootToRejected) {
                    addLog("Tahap 3b: sesi DA sudah ditolak BOOT_TO — putuskan sesi, matikan target total, lalu Send DA ulang untuk sesi baru.")
                    sfx.error()
                    return@FilledTonalButton
                }
                val pair = kamakiriPair?.pair ?: daPair
                val bytes = daBytes
                val kPair = kamakiriPair
                if (kPair == null && bytes == null) {
                    addLog("Tahap 3b: file DA tidak termuat — pilih file DA di seksi Send DA dulu.")
                    sfx.error()
                    return@FilledTonalButton
                }
                // v1.3.7 (A): byte upload dipilih menurut DA1 yang
                // BENAR-BENAR dikirim sesi ini (daSentPatched),
                // BUKAN selalu pasangan ter-patch tangga — itulah
                // akar DA_HASH_MISMATCH v1.3.6: sesi klasik DA1 stok
                // di-upload-i DA2 ter-patch yang hash-nya tidak
                // disimpan DA1 stok. Pasangan ter-patch kini hanya
                // dipakai bila DA1 ter-patch yang dikirim.
                // v1.4.14: jalur Kamakiri2 memakai pasangannya
                // SENDIRI (kamakiriPair) — tidak menyusun ulang dan
                // tidak menyentuh prepareLadderPair.
                val da2 = if (kPair != null) kPair.pair.da2PatchedNoSig
                else DaPatchLogic.da2UploadFor(bytes!!, pair, daSentPatched)
                val da2Addr = kPair?.pair?.da2Addr ?: pair?.da2Addr
                    ?: DaPatchLogic.extractDa2(bytes!!)?.region?.addr
                if (da2 == null || da2Addr == null) {
                    addLog("Tahap 3b: region DA2 tidak bisa diekstrak dari file DA pilihan — 3b butuh kontainer AllInOne yang utuh.")
                    sfx.error()
                    return@FilledTonalButton
                }
                if (kPair != null) {
                    // v1.4.14: penanda patch diperiksa SEBELUM BOOT_TO.
                    // Salah penanda = slot mismatch; jangan kirim.
                    if (!Kamakiri2Logic.hasPatchMarker(da2)) {
                        addLog("Tahap 3b (Kamakiri2): penanda 0x10A4C bukan 00 20 70 47 — slot mismatch, BOOT_TO dibatalkan.")
                        sfx.error()
                        return@FilledTonalButton
                    }
                    addLog("Tahap 3b (Kamakiri2): 0x10A4C = 00 20 70 47 terverifikasi sebelum BOOT_TO.")
                }
                addLog("Tahap 3b: upload DA2 ${if (kPair != null) "ter-patch (pasangan Kamakiri2)" else if (daSentPatched) "ter-patch (pasangan DA1 ter-patch tangga)" else "stok tanpa patch (pasangan DA1 stok sesi ini)"} — ${da2.size} byte.")
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        if (!session.bootToDa2(da2Addr, da2)) {
                            return@withContext if (kPair != null) {
                                "BOOT_TO DA2 gagal — bila status 0xC0070004 itu slot/hash mismatch (DA2 pasangan tidak cocok dengan DA1 yang berjalan); 3b dibatalkan, sesi DA mati untuk 3b."
                            } else {
                                "BOOT_TO DA2 gagal — status perangkat di log. Sesi DA mati untuk 3b; putuskan sesi lalu Send DA ulang untuk sesi baru."
                            }
                        }
                        // v1.3.9: percakapan DA2 sesudah BOOT_TO
                        // (bedah di STATUS.md + DaSessionLogic).
                        // Urutan DA2_POST_BOOT_STEPS: pembuka
                        // kedua acuan murni — status SLA, lalu
                        // otentikasi SLA dummy HANYA bila SLA
                        // aktif di DA2, lalu packet length, lalu
                        // bacaan partisi read-only. Probe sinkron
                        // v1.3.8 sudah divonis perangkat (DA2
                        // menolak percakapan sinkron gaya DA1)
                        // dan DICABUT. Hasil otentikasi tidak
                        // menggugurkan alur — vonisnya terbaca
                        // dari status bacaan partisi di log.
                        val slaValue = session.readSlaEnabledStatus()
                        if (slaValue != null && slaValue != 0L) {
                            session.attemptDa2SlaDummyAuth()
                        }
                        session.refreshPacketLength()
                        // v1.4.2 (item 3): set baca reinit DA2 ala
                        // mtkclient reinit (xflash_lib.py:1002-1024)
                        // — murni GET, toleran per item, SEBELUM
                        // bacaan partisi. Inilah pembuka yang
                        // dilompati v1.3.7/v1.3.9 (keduanya langsung
                        // ke CATA/UPLOAD). Tanpa auth SLA baru,
                        // tanpa probe sinkron.
                        session.runDa2ReinitReads()
                        val cata = session.readPartitionTblCata()
                        pgptCata = cata
                        if (cata != null && cata != 0x64L) {
                            return@withContext "Kategori tabel partisi = 0x%02X (bukan GPT 0x64 — PMT tidak diparse aplikasi ini). DA2 hidup, tapi PGPT tidak dijanjikan untuk tabel PMT.".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("Sesi DA: UPLOAD PGPT gagal — coba READ_DATA dari awal section user.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                            }
                        }
                        if (block == null) {
                            return@withContext "PGPT tidak terbaca lewat UPLOAD maupun READ_DATA."
                        }
                        val gpt = DaSessionLogic.parseGpt(block)
                            ?: return@withContext "Blok PGPT terbaca tapi parse GPT gagal (CRC/signature tidak cocok) — hasil tidak dipercaya."
                        pgptEntries = gpt.partitions
                        val misc = session.uploadPartition("misc")
                        activeSlotText = misc?.let { DaSessionLogic.parseActiveSlot(it) }
                        "PGPT terbaca: ${gpt.partitions.size} partisi (sektor ${gpt.sectorSize}). Slot aktif dari misc: ${activeSlotText ?: "tidak terbaca/tanpa slot (definisi mtkclient @0x800, belum terverifikasi di P661N)"}."
                    }
                    // v1.3.5 (C1): penjaga pembatalan — sama seperti
                    // Tahap 3a di atas.
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Tahap 3b: $outcome")
                    FlashSession.step(
                        fsFile(), "Tahap 3b upload DA2 + baca PGPT",
                        if (outcome.startsWith("PGPT terbaca")) "PGPT terbaca" else "gagal",
                        outcome.startsWith("PGPT terbaca"),
                    )
                    if (outcome.startsWith("PGPT terbaca")) {
                        // Tangga tuntas — sesi flash ditutup berhasil.
                        FlashSession.end(fsFile(), true)
                        ladder = LinecodeLogic.onT3bPassed(ladder)
                        History.record(context, "Linecode Tahap 3b", outcome, true)
                        sfx.success()
                    } else {
                        History.record(context, "Linecode Tahap 3b", outcome, false)
                        sfx.error()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && LinecodeLogic.canRunT3b(ladder) && !busy && !daSession!!.bootToRejected,
        ) {
            Text("Upload DA2 + Partition Table")
        }
        // v1.3.7 (A): sesi tertolak BOOT_TO dinyatakan di baris
        // status — tombol gugur dengan penjelasan, bukan diam.
        if (daSession?.bootToRejected == true) {
            Text(
                "Sesi DA ditolak BOOT_TO — putuskan sesi, matikan target total, lalu Send DA ulang.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v1.3.6 (A): syarat 3b dinyatakan di baris status —
        // tombol tidak lagi abu-abu tanpa penjelasan. 3b terbuka
        // di sesi tersinkron mana pun (klasik atau Linecode).
        if (!LinecodeLogic.canRunT3b(ladder) && !ladder.t3bPassed) {
            Text(
                "Upload DA2 terkunci sampai sesi DA tersinkron (Sync + Storage Info lolos).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v1.3.10: probe diskriminator tahap DA1 — eksperimen
        // read-only yang dipilih user (diskriminator bernama
        // dari BEDAH PASCA-v1.3.9 di STATUS.md: string log
        // cmd_upload/cmd_read_data ada di biner DA1, tapi kedua
        // acuan menerbitkan operasi flash hanya sesudah
        // BOOT_TO, dan UPLOAD tahap DA1 belum pernah dicoba di
        // perangkat). Set bacanya PERSIS anak tangga baca 3b —
        // CATA -> UPLOAD "PGPT" -> fallback READ_DATA — dengan
        // konstruksi paket produksi yang sama, dijalankan di
        // sesi DA1 tersinkron SEBELUM BOOT_TO apa pun. Vonis
        // murni: DaSessionLogic.da1ProbeVerdict dari nilai
        // CATA, keberhasilan blok, dan sampel status kirim
        // terakhir per percobaan (penolakan UNSUPPORTED_COMMAND
        // vs transport macet dibedakan dari status perangkat,
        // bukan dari tebakan). Penempatan sesudah tombol 3b:
        // aksi sekunder di kartu yang sama; tahapnya
        // ditegakkan gerbang (sesi tersinkron DAN belum tahap
        // DA2). Tangga TIDAK disentuh oleh probe; hasil READ
        // mengisi pgptEntries yang sama dengan jalur 3b supaya
        // tampilannya identik (Backup tetap tergerbang tangga
        // lewat LinecodeLogic.canBackup, bukan daftar ini).
        // Sesi yang ditolak di tengah probe ditangani pola
        // yang sudah ada — tidak ada mesin pemulihan baru.
        FilledTonalButton(
            onClick = {
                // Penjaga basi yang sama seperti Tahap 3a/3b.
                invalidateStaleDaSession("sebelum Probe DA1")
                val session = daSession ?: run { sfx.error(); return@FilledTonalButton }
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        addLog("Probe DA1: mengirim GET_PARTITION_TBL_CATA + UPLOAD \"PGPT\" + READ_DATA di tahap DA1 (sebelum BOOT_TO DA2).")
                        var unsupportedSeen = false
                        val cata = session.readPartitionTblCata()
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        pgptCata = cata
                        if (cata != null && cata != DaSessionLogic.PARTITION_TBL_CATA_GPT) {
                            return@withContext "DA1 menjawab kategori tabel partisi = 0x%02X (bukan GPT 0x64 — PMT tidak diparse aplikasi ini).".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("Sesi DA: UPLOAD PGPT gagal — coba READ_DATA dari awal section user.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                                if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                            }
                        }
                        when (DaSessionLogic.da1ProbeVerdict(cata, block != null, unsupportedSeen)) {
                            DaSessionLogic.Da1ProbeVerdict.READ -> {
                                val gpt = DaSessionLogic.parseGpt(block!!)
                                if (gpt == null) {
                                    "blok PGPT terbaca di tahap DA1 tapi parse GPT gagal (CRC/signature tidak cocok) — hasil tidak dipercaya."
                                } else {
                                    pgptEntries = gpt.partitions
                                    "LOLOS — PGPT terbaca di tahap DA1: ${gpt.partitions.size} partisi (sektor ${gpt.sectorSize}); tahap DA1 melayani baca tabel partisi tanpa BOOT_TO DA2."
                                }
                            }
                            DaSessionLogic.Da1ProbeVerdict.REJECTED ->
                                "perintah baca tahap DA1 dijawab UNSUPPORTED_COMMAND (0xC0010003) — tahap DA1 tidak melayani CATA/UPLOAD/READ_DATA; hipotesis baca partisi via DA1 gugur."
                            DaSessionLogic.Da1ProbeVerdict.TRANSPORT_FAILED ->
                                "transport macet/timeout — tidak ada status perangkat yang terbaca sebagai vonis; sesi mungkin mati. Putuskan sesi, matikan target total, lalu Send DA ulang untuk sesi baru."
                            DaSessionLogic.Da1ProbeVerdict.CATEGORY_NOT_GPT ->
                                // Sudah ditangani cabang kategori di atas.
                                "kategori tabel partisi bukan GPT."
                        }
                    }
                    // Penjaga pembatalan yang sama seperti Tahap 3a/3b.
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Probe DA1: $outcome")
                    val probeOk = outcome.startsWith("LOLOS")
                    FlashSession.step(
                        fsFile(), "Probe DA1 baca tabel partisi",
                        if (probeOk) "PGPT terbaca di tahap DA1" else "gagal",
                        probeOk,
                    )
                    if (probeOk) {
                        History.record(context, "Probe DA1", outcome, true)
                        sfx.success()
                    } else {
                        History.record(context, "Probe DA1", outcome, false)
                        sfx.error()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !daSession!!.da2Stage && !busy,
        ) {
            Text("Partition Table via DA1")
        }
        Text(
            "Baca tabel partisi di tahap DA1: GET_PARTITION_TBL_CATA, UPLOAD PGPT, READ_DATA. Tanpa BOOT_TO DA2, read-only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (pgptEntries.isNotEmpty()) {
            Text(
                "PGPT (kategori 0x${pgptCata?.toString(16) ?: "?"}): ${pgptEntries.size} partisi", style = MaterialTheme.typography.titleSmall, color = StatusOk,
            )
            pgptEntries.forEach { p ->
                Text(
                    "%-16s @0x%08X  %s".format(p.name, p.address, formatSize(p.size)), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                )
            }
            activeSlotText?.let {
                Text("Slot aktif (dari misc): $it", style = MaterialTheme.typography.labelMedium)
            }
        }
        // v1.4.2 (item 1): probe DA1 v2 — CATA dialamatkan sebagai
        // perintah MAYOR penuh 0x00040009 (bentuk terdaftarnya di
        // tabel perintah statis DA1 menurut audit penutup
        // STATUS.md), bukan sub-perintah DEVICE_CTRL seperti v1
        // di atas yang dijawab 0xC0010003 di perangkat. Sesudah
        // CATA mayor, set bacanya sama (UPLOAD PGPT -> READ_DATA).
        FilledTonalButton(
            onClick = {
                invalidateStaleDaSession("sebelum Probe DA1 v2")
                val session = daSession ?: run { sfx.error(); return@FilledTonalButton }
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        addLog("Probe DA1 v2: mengirim CATA sebagai perintah MAYOR 0x00040009 + selektor 0, lalu UPLOAD \"PGPT\" / READ_DATA di tahap DA1.")
                        var unsupportedSeen = false
                        val cata = session.readPartitionTblCataMajor()
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        pgptCata = cata
                        if (cata != null && cata != DaSessionLogic.PARTITION_TBL_CATA_GPT) {
                            return@withContext "DA1 menjawab kategori (mayor) = 0x%02X (bukan GPT 0x64).".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("Sesi DA: UPLOAD PGPT gagal — coba READ_DATA dari awal section user.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                                if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                            }
                        }
                        when (ProbeV142Logic.cataMajorVerdict(-1, cata, block != null, unsupportedSeen)) {
                            ProbeV142Logic.CataMajorVerdict.READ -> {
                                val gpt = DaSessionLogic.parseGpt(block!!)
                                if (gpt == null) {
                                    "blok PGPT terbaca (CATA mayor) tapi parse GPT gagal — hasil tidak dipercaya."
                                } else {
                                    pgptEntries = gpt.partitions
                                    "LOLOS — PGPT terbaca di tahap DA1 lewat CATA mayor: ${gpt.partitions.size} partisi (sektor ${gpt.sectorSize})."
                                }
                            }
                            ProbeV142Logic.CataMajorVerdict.REJECTED ->
                                "CATA mayor / set baca dijawab UNSUPPORTED_COMMAND (0xC0010003) — pengalamatan mayor pun ditolak tahap DA1."
                            ProbeV142Logic.CataMajorVerdict.TRANSPORT_FAILED ->
                                "transport macet/timeout tanpa status vonis — putuskan sesi, matikan target total, lalu Send DA ulang."
                            ProbeV142Logic.CataMajorVerdict.CATEGORY_NOT_GPT ->
                                "kategori tabel partisi bukan GPT."
                        }
                    }
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Probe DA1 v2: $outcome")
                    if (outcome.startsWith("LOLOS")) sfx.success() else sfx.error()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !daSession!!.da2Stage && !busy,
        ) {
            Text("Partition Table via DA1 v2")
        }
        Text(
            "CATA sebagai perintah mayor 0x00040009 (bukan DEVICE_CTRL), lalu UPLOAD PGPT / READ_DATA. Tanpa BOOT_TO DA2, read-only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // v1.4.2 (item 2): probe devinfo DA1 — devctrl GET yang
        // belum pernah dipakai aplikasi (RAM/USB speed/chip id/
        // random id/HRID/storage life cycle), berurutan, toleran
        // per item. Tanpa perintah SET.
        FilledTonalButton(
            onClick = {
                invalidateStaleDaSession("sebelum Probe Devinfo DA1")
                val session = daSession ?: run { sfx.error(); return@FilledTonalButton }
                busy = true
                launchBrom {
                    withContext(Dispatchers.IO) { session.runDa1DevinfoProbe() }
                    if (!isActive) return@launchBrom
                    busy = false
                    sfx.success()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !busy,
        ) {
            Text("DA1 Devinfo Probe")
        }
        // ---- Backup NVRAM/NVDATA (E): read-only, hanya sesudah 3b ----
        Text(
            "Backup partisi via sesi DA (read-only). Tanpa restore, tanpa tulis IMEI.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("nvram", "nvdata").forEach { partition ->
                OutlinedButton(
                    onClick = {
                        val session = daSession ?: return@OutlinedButton
                        // v1.0.1 (audit total #2 lubang #7): nama
                        // partisi WAJIB ada di PGPT yang terbaca
                        // sesi ini — nama yang tidak ada di tabel
                        // ditolak di sini, bukan dipercaya buta ke DA.
                        if (!DaSessionLogic.pgptHasPartition(pgptEntries, partition)) {
                            addLog("Backup ${partition.uppercase()} DITOLAK: partisi '$partition' tidak ada di PGPT yang terbaca sesi ini (${pgptEntries.size} partisi tercatat) — aplikasi tidak membaca dari nama/alamat tebakan.")
                            sfx.error()
                            return@OutlinedButton
                        }
                        busy = true
                        launchBrom {
                            val bytes = withContext(Dispatchers.IO) { session.uploadPartition(partition) }
                            // v1.3.5 (C1): penjaga pembatalan.
                            if (!isActive) return@launchBrom
                            busy = false
                            if (bytes != null) {
                                backupData = partition to bytes
                                backupSaver.launch("${partition}_backup_p661n.bin")
                            } else {
                                addLog("Backup $partition: partisi tidak terbaca dari sesi DA.")
                                sfx.error()
                            }
                        }
                    },
                    enabled = daSession != null && LinecodeLogic.canBackup(ladder) && !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Backup ${partition.uppercase()}")
                }
            }
        }
        if (!LinecodeLogic.canBackup(ladder)) {
            Text(
                "Backup terkunci sampai Tahap 3b lolos (PGPT terbaca dari DA2).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        backupResultText?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = StatusOk)
        }
    }

    // v1.3.3: grup Lanjutan — Tes Read-Only, tangga Linecode,
    // pemeriksa file, dan referensi terlipat di bawah label
    // ini; tetap terjangkau langsung & tetap jadi sasaran
    // deep link pencarian (deep link mendarat TERBUKA).
    Text(
        "Advanced",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )

    // v1.3.3 (penyederhanaan menu dalam): Tes Read-Only bukan lagi
    // kartu penuh — ia entri TERLIPAT pertama grup Lanjutan.
    // Alur utama BROM di depan tinggal Koneksi -> Kirim DA ->
    // Sesi DA. Isi tes tidak berubah; deep link "tes" kini
    // membukanya lewat advOpen (lihat LaunchedEffect di atas).
    ExpandableSection("Read-Only Test", expanded = advOpen == "tes", onToggle = { advOpen = if (advOpen == "tes") null else "tes" },
        infoTitle = "About Read-Only Test",
        infoText = "Read-only dari sesi BROM (0x0003) / preloader (0x2000) tertahan: HW code, target config (bit SBC/SLA/DAA), SOC ID, ME ID. Tanpa SEND_AUTH, tanpa SEND_DA, tanpa jawab tantangan auth. Laporan menyebut tahap apa adanya — sesi preloader tidak pernah dilaporkan sebagai BROM.\n\nWatch 15 detik: pantau enumerasi USB, catat setiap penampakan MediaTek + cap waktu relatif.") {
        OutlinedButton(
            onClick = {
                if (watching) {
                    watching = false
                    publishWatchResults()
                } else {
                    watchAcc.reset()
                    watchSightings = emptyList()
                    watchElapsedMs = 0L
                    stageInfo = null
                    stageAdvice = emptyList()
                    watching = true
                    addLog("Deteksi (watch): mengamati USB selama 15 detik — colok target SEKARANG (Auto-Detect tidak perlu untuk ini).")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy || watching,
        ) {
            Text(
                if (watching) {
                    "Stop & View Results (${15 - (watchElapsedMs / 1000).toInt()} dtk tersisa)"
                } else {
                    "Detect MediaTek Device (Watch 15 s)"
                }
            )
        }
        if (watching) {
            Text(
                "Mengamati… ${(watchElapsedMs / 1000).toInt()} / 15 dtk — ${watchSightings.size} perangkat distinct terlihat sejauh ini.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
            )
            watchSightings.forEach { s ->
                Text(
                    "${s.key.label()} — pertama +${"%.1f".format(s.firstSeenMs / 1000.0)} dtk${if (s.presentNow) "" else " (sudah lepas)"}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            }
        }
        stageInfo?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
        if (stageAdvice.isNotEmpty()) {
            stageAdvice.forEach { line ->
                Text(
                    "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (line.startsWith("Preloader HIDUP")) StatusWarn else Color.Unspecified,
                )
            }
        }
        FilledTonalButton(
            onClick = {
                // v1.1.1: badan tes sekarang fungsi bersama
                // runReadOnlyTest — tombol ini jalur manualnya
                // (menjalankan ulang); jalur otomatis menembak dari
                // connect() sesudah handshake berhasil.
                runReadOnlyTest(auto = false)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && handshakeOk && !busy,
        ) {
            Text("Run Read-Only Test")
        }
        bromReport?.let { lines ->
            lines.forEach { line ->
                // v1.3.6 (D): baris "Vonis terbaca:" = FAKTA gerbang
                // chip (SLA/DAA aktif dsb.), bukan kegagalan aksi —
                // netral. Dulu varian yang memuat kata "tertutup"
                // dicat merah. SLA/DAA AKTIF tetap abu penanda.
                val lineColor = when {
                    line.startsWith("SLA: AKTIF") || line.startsWith("DAA: AKTIF") -> StatusWarn
                    else -> Color.Unspecified
                }
                Text(line, style = MaterialTheme.typography.bodySmall, color = lineColor)
            }
        }
    }

    // ------------------------------------------------------------------
    // v1.0 — Linecode Tahap 1: primitif read-only (SPEC-LINECODE §6).
    // Yang dijalankan hanya da_read(0xDFE0) dua kali lewat tarian
    // line-coding — kode tahap ini TIDAK memanggil daWrite sama
    // sekali. Vonisnya: bug CDC hidup / mati / belum menentu.
    // ------------------------------------------------------------------
    ExpandableSection("Linecode Stage 1 — Read-Only Primitive", expanded = advOpen == "tahap1", onToggle = { advOpen = if (advOpen == "tahap1") null else "tahap1" }) {
        Text(
            when {
                sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER && hwCodeRead == null ->
                    "Sesi sekarang PRELOADER — Tahap 1 hanya terbuka dari sesi BROM murni (0x0003), walau Tes Read-Only terbaca bagus dari sesi preloader."
                hwCodeRead == null -> "Syarat: jalankan Tes BROM Read-Only dulu sampai HW code terbaca."
                hwCodeRead != LinecodeLogic.HW_CODE -> "HW code terbaca 0x%04X — Linecode di aplikasi ini hanya untuk MT6833 (0x989). Tahap 1 terkunci.".format(hwCodeRead)
                ladder.t1Passed -> "Tahap 1 LOLOS sesi ini — bug CDC hidup. Tahap 2 terbuka."
                else -> "HW code 0x989 cocok. Tahap 1 siap jalan."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (ladder.t1Passed) StatusOk else Color.Unspecified,
        )
        FilledTonalButton(
            onClick = {
                val brom = client ?: return@FilledTonalButton
                busy = true
                // v1.0.1: tangga dicatat sebagai sesi flash bernama
                // "Linecode" (audit total #2 lubang #4).
                FlashSession.start(fsFile(), "Linecode")
                launchBrom {
                    var verdict = withContext(Dispatchers.IO) { brom.linecodeT1(LinecodeLogic.WVALUE_PRIMARY) }
                    var usedWValue = LinecodeLogic.WVALUE_PRIMARY
                    if (verdict.first == LinecodeLogic.T1Verdict.INCONCLUSIVE) {
                        // LUBANG-1 spec: wValue pemicu punya dua varian
                        // antar-tool — coba fallback 0x0200 satu kali.
                        addLog("Linecode T1: varian wValue 0x02FF belum menentu — coba fallback 0x0200 (LUBANG-1 spec).")
                        verdict = withContext(Dispatchers.IO) { brom.linecodeT1(LinecodeLogic.WVALUE_FALLBACK) }
                        usedWValue = LinecodeLogic.WVALUE_FALLBACK
                    }
                    // v1.3.5 (C1): penjaga pembatalan — vonis sesi
                    // yang sudah diputus tidak boleh menandai tangga.
                    if (!isActive) return@launchBrom
                    busy = false
                    t1WValue = usedWValue
                    t1VerdictText = LinecodeLogic.verdictT1Label(verdict.first)
                    FlashSession.step(
                        fsFile(), "Tahap 1 primitif read-only",
                        "wValue 0x%04X — vonis %s".format(usedWValue, verdict.first.name),
                        verdict.first == LinecodeLogic.T1Verdict.ALIVE,
                    )
                    if (verdict.first == LinecodeLogic.T1Verdict.ALIVE) {
                        ladder = LinecodeLogic.onT1Passed(ladder)
                        sfx.success()
                    } else {
                        // Vonis DEAD = tangga terbukti mati untuk unit
                        // ini — sesi ditutup tercatat. INCONCLUSIVE
                        // dibiarkan terbuka (boleh diulang; start T1
                        // berikutnya menimpa catatan dengan bersih).
                        if (verdict.first == LinecodeLogic.T1Verdict.DEAD) FlashSession.end(fsFile(), false)
                        sfx.error()
                    }
                    History.record(context, "Linecode Tahap 1", verdict.first.name, verdict.first == LinecodeLogic.T1Verdict.ALIVE)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && LinecodeLogic.canRunT1(handshakeOk, hwCodeRead) && !busy,
        ) {
            Text("Run Stage 1")
        }
        t1VerdictText?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelMedium,
                color = if (ladder.t1Passed) StatusOk else StatusWarn,
            )
        }
    }

    // ------------------------------------------------------------------
    // v1.0 — Linecode Tahap 2: trigger payload (SPEC-LINECODE §3).
    // TERKUNCI sampai Tahap 1 sukses di sesi yang sama; dialog
    // peringatan eksplisit sebelum jalan.
    // ------------------------------------------------------------------
    ExpandableSection("Linecode Stage 2 — Trigger Payload", expanded = advOpen == "tahap2", onToggle = { advOpen = if (advOpen == "tahap2") null else "tahap2" }) {
        if (!payloadVerified) {
            Text(
                "Payload aset tidak lolos verifikasi SHA-256 terhadap nilai spec — Stage 2 terkunci demi keamanan.",
                // v1.3.6 (D): keadaan gerbang keamanan = abu penanda, bukan merah.
                style = MaterialTheme.typography.labelMedium, color = StatusWarn,
            )
        }
        when {
            ladder.t2Passed -> Text(
                "Tahap 2 LOLOS sesi ini — BROM ter-defuse. Anak tangga berikutnya: Kirim DA.", style = MaterialTheme.typography.labelMedium, color = StatusOk,
            )
            !ladder.t1Passed -> Text(
                "TERKUNCI — Tahap 1 harus sukses dulu di sesi BROM yang sama.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = { confirmT2 = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && handshakeOk && LinecodeLogic.canRunT2(ladder) && payloadVerified && !busy,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
            Text("Run Stage 2")
        }
        t2DoneText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }

    // ------------------------------------------------------------------
    // v0.26 — Cek DA & Auth (offline, baca file sebagai data)
    // ------------------------------------------------------------------
    ExpandableSection("Check DA & Auth", expanded = advOpen == "cekda", onToggle = { advOpen = if (advOpen == "cekda") null else "cekda" }) {
        OutlinedButton(
            onClick = { inspectorPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            Text(if (inspectResult == null) "Select File" else "Select Another File")
        }
        inspectResult?.let { r ->
            Text(
                "$inspectName • ${formatSize(r.fileSize)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // v0.28 fitur 4: identitas dari basis hash dikenal tampil
            // DI ATAS hasil parse biasa — hash adalah bukti terkuat
            // yang dimiliki inspektur (byte-per-byte, bukan tebakan
            // dari string). Tidak cocok != vonis buruk.
            inspectSha256?.let { sha ->
                Text(
                    "SHA-256: $sha", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val known = inspectKnown
            if (known != null) {
                val knownColor = when (known.kind) {
                    KnownDaDatabase.KnownKind.P661N_CANDIDATE -> StatusOk
                    KnownDaDatabase.KnownKind.KNOWN_GENERIC -> StatusWarn
                    KnownDaDatabase.KnownKind.WRONG_VENDOR -> StatusWarn
                }
                Text(
                    "Basis dikenal: COCOK — ${known.displayName}", style = MaterialTheme.typography.titleSmall, color = knownColor,
                )
                Text(known.identity, style = MaterialTheme.typography.bodySmall)
            } else if (inspectSha256 != null) {
                Text(
                    "Tidak ada di basis hash dikenal (basis kecil — hanya file yang sudah dibedah). Bukan vonis buruk; lihat hasil parse di bawah.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Type: ${r.kindLabel}", style = MaterialTheme.typography.titleSmall,
            )
            if (r.kind == DaInspectorLogic.FileKind.DA_CONTAINER) {
                r.containerName?.let { Text("Container name: $it", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                Text("Container version: ${r.containerVersion}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                r.entries.forEach { e ->
                    Text(
                        "Entri HW 0x%04X (sub 0x%04X): ${e.regions.size} region — ".format(e.hwCode, e.hwSubCode) +
                            e.regions.joinToString("; ") { reg ->
                                "@0x%X panjang %d (sig %d)".format(reg.addr, reg.length, reg.sigLen)
                            }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    )
                }
            }
            if (r.gfhBlocks.isNotEmpty()) {
                Text(
                    "Blok GFH: " + r.gfhBlocks.joinToString(", ") { "${it.typeName} @0x%X (${it.size} B)".format(it.offset) }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            }
            r.evidence.forEach { ev ->
                Text("• $ev", style = MaterialTheme.typography.bodySmall)
            }
            val verdictColor = when (r.verdictKind) {
                DaInspectorLogic.VerdictKind.GENERIC_INDICATED -> StatusWarn
                DaInspectorLogic.VerdictKind.INFO -> StatusOk
                DaInspectorLogic.VerdictKind.NO_EVIDENCE -> Color.Unspecified
            }
            Text(
                "Verdict: ${r.verdict}", style = MaterialTheme.typography.titleSmall, color = verdictColor,
            )
        }
    }

    // ------------------------------------------------------------------
    // v0.28 fitur 2 — Panduan Masuk BROM (teks statis dari dossier
    // gel5-A, terurut peluang). Metode destruktif hanya disebut
    // sebagai informasi — tanpa tombol, tanpa langkah operasional.
    // ------------------------------------------------------------------
    ExpandableSection(
        title = "How to Enter BROM",
        expanded = guideOpen,
        onToggle = { guideOpen = !guideOpen },
    ) {
        BromReadOnlyLogic.entryMethods.forEach { m ->
            Text(
                m.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (m.infoOnly) StatusWarn else Color.Unspecified,
            )
            m.steps.forEach { step ->
                Text("• $step", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                m.evidence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Test point P661N tidak pernah dipublikasikan — jangan percaya foto test point model lain.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // ------------------------------------------------------------------
    // v0.28 fitur 3 — Diagnosis Brick (logika murni
    // BrickDiagnosisLogic; data statis peta gelombang 5 §1).
    // Tidak menyentuh perangkat sama sekali.
    // ------------------------------------------------------------------
    ExpandableSection(
        title = "Brick Diagnosis",
        expanded = diagOpen,
        onToggle = { diagOpen = !diagOpen },
    ) {
        BrickDiagnosisLogic.classes.forEach { bc ->
            val selected = diagClassId == bc.id
            OutlinedButton(
                onClick = { diagClassId = bc.id },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    bc.symptom, style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        val diag = diagClassId?.let { BrickDiagnosisLogic.byId(it) }
        if (diag != null) {
            Text(
                "Penyebab paling mungkin: ${diag.cause}", style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Jalan keluar yang terbukti: ${diag.provenExit}", style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Kelas bukti: ${diag.sourceClass}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                diag.appNote,
                style = MaterialTheme.typography.bodySmall,
                color = if (diag.appTarget == BrickDiagnosisLogic.AppTarget.NONE) StatusWarn else Color.Unspecified,
            )
            when (diag.appTarget) {
                BrickDiagnosisLogic.AppTarget.FASTBOOT_WIZARD -> {
                    Button(
                        onClick = { onOpenFlasher() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open Flasher") }
                }
                BrickDiagnosisLogic.AppTarget.BROM_TEST -> {
                    OutlinedButton(
                        onClick = { diagOpen = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Go to Read-Only Test") }
                }
                BrickDiagnosisLogic.AppTarget.BROM_GUIDE -> {
                    OutlinedButton(
                        onClick = { guideOpen = true; diagOpen = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open How to Enter BROM") }
                }
                BrickDiagnosisLogic.AppTarget.NONE -> {
                    // Tidak ada tombol lompat — kelas ini memang di
                    // luar jangkauan aplikasi; teks appNote di atas
                    // sudah menyatakan jalur yang terbukti.
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // v1.0 (G) — Info rantai versi firmware P661N-GL (data statis
    // FirmwareInfoLogic; ujung rantai dikoreksi ke V660 dari kanal
    // @TranssionUpdatesTracker, dicek 27 Nov 2026).
    // ------------------------------------------------------------------
    ExpandableSection(
        title = "P661N Firmware Versions",
        expanded = fwInfoOpen,
        onToggle = { fwInfoOpen = !fwInfoOpen },
    ) {
        Text(
            "Rantai OTA resmi P661N-GL (dicek 27 Nov 2026):", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FirmwareInfoLogic.chain.forEach { step ->
            Text(
                "${step.from} → ${step.to}  •  ${step.sizeLabel}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            )
        }
        Text(
            "Fingerprint build V660:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            FirmwareInfoLogic.FINGERPRINT, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
        )
        Text(FirmwareInfoLogic.NOTE, style = MaterialTheme.typography.bodySmall)
        Text(
            FirmwareInfoLogic.KERNEL_NOTE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirmDa) {
        AlertDialog(
            onDismissRequest = { confirmDa = false },
            title = { Text("Send DA sekarang?") },
            text = {
                // v0.27: dialog menampilkan ringkasan gerbang keamanan
                // dari bacaan terakhir sesi ini sebelum user menekan
                // kirim — keputusan tidak buta.
                val gate = lastGate
                // v1.0: cabang tangga — sesudah Tahap 2 lolos, DA1
                // yang dikirim adalah DA1 ter-ikat-hash untuk DA2
                // ter-patch (Tahap 3b); DA1 modifikasi TIDAK boleh
                // dikirim ke BROM yang belum ter-defuse (pasti gagal
                // cek tanda tangan DAA), jadi cabangnya digerbang
                // t2Passed.
                val ladderNote = when {
                    ladder.t2Passed && daPair != null ->
                        "\n\nTANGGA LINECODE AKTIF: yang dikirim = DA1 ter-ikat-hash ke DA2 ter-patch (anti-rollback ditambal ${daPair!!.antiRollbackPatched} titik di DA2)."
                    ladder.t2Passed && ladderPairResult is DaPatchLogic.LadderPairResult.HashRejected ->
                        "\n\nTANGGA LINECODE: file ini DITOLAK untuk tangga — SHA-256-nya ${(ladderPairResult as DaPatchLogic.LadderPairResult.HashRejected).actualSha256} bukan MT6833_2.bin terverifikasi (fd05df0a…). Yang dikirim DA1 klasik; Upload DA2 tidak bisa dari file ini."
                    ladder.t2Passed ->
                        "\n\nTANGGA LINECODE: file ini bukan kontainer ter-patch — dikirim DA1 klasik. Upload DA2 butuh MT6833_2.bin."
                    else -> ""
                }
                // v1.2.0: dari sesi PRELOADER, dialog menyatakan jalur
                // & sifat SRAM-nya secara eksplisit — DA dimuat ke
                // SRAM, bukan ditulis ke flash, dan keluarnya cabut +
                // nyalakan normal.
                val preloaderNote = if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                    "\n\nJALUR PRELOADER: MT6833_2.bin terpin hash — DA bertanda tangan, dimuat ke SRAM saja, TIDAK menulis flash. Keluar sesi: cabut kabel, nyalakan target seperti biasa."
                } else {
                    ""
                }
                Text(
                    "File: $daName\nTujuan: RAM target via ${if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) "preloader" else "BROM"}." + ladderNote + preloaderNote + "\n\n" +
                        if (gate != null) {
                            "Gate terakhir (Read-Only Test): " +
                                "SBC=${if (gate.sbc) "AKTIF" else "mati"}, SLA=${if (gate.sla) "AKTIF" else "mati"}, DAA=${if (gate.daa) "AKTIF" else "mati"}." +
                                (if (gate.sla || gate.daa) {
                                    "\n\nPERINGATAN: SLA/DAA aktif — DA generik hampir pasti ditolak BROM."
                                } else {
                                    "\n\nSLA & DAA mati — gerbang tanda tangan DA terbuka."
                                }) +
                                "\n\nYang dikirim: region DA1 hasil ekstrak. 'Terkirim' hanya berhasil kalau BROM menjawab OK."
                        } else {
                            "Gate keamanan belum dibaca sesi ini — jalankan Read-Only Test dulu. Kirim tetap bisa dicoba."
                        }
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmDa = false
                    val brom = client ?: return@Button
                    val bytes = daBytes ?: return@Button
                    busy = true
                    launchBrom {
                        var jumpedOk = false
                        var syncOk = false
                        // v1.2.4: hasil rantai otomatis pasca-lompatan
                        // (attach + syncSession + info storage di alur
                        // yang sama) — diisi di dalam blok IO, dipasang
                        // ke state sesudahnya.
                        var autoSession: DaSessionClient? = null
                        var autoStorage: DaSessionLogic.StorageInfo? = null
                        var autoChainTried = false
                        // v1.3.7 (A): identitas DA1 yang dikirim
                        // rantai ini (ter-patch tangga vs stok
                        // klasik) — dipasang ke daSentPatched saat
                        // sesi dipasang; dasar pemilihan byte 3b.
                        var autoDa1Patched = false
                        // v1.3.6 (B): rantai MENYEMBUHKAN DIRI — satu
                        // ketukan Send DA menjalankan sampai
                        // DaChainLogic.MAX_CHAIN_ATTEMPTS percobaan
                        // SEND_DA -> JUMP -> byte sinkron di sesi
                        // preloader yang sama (keputusan murni +
                        // alasan keamanan masuk-ulang SEND_DA: lihat
                        // DaChainLogic). Kegagalan SEBELUM byte
                        // sinkron terkonfirmasi boleh diulang;
                        // sesudah 0xC0 terbaca rantai SELESAI apa pun
                        // hasil percakapan sinkronnya — DA sudah
                        // hidup, mengulang SEND_DA ke DA hidup tidak
                        // bermakna. Percobaan gagal tidak menerbitkan
                        // baris hasil sendiri; hanya SATU baris
                        // progres kunci yang diperbarui di tempat
                        // (mekanisme v1.3.5 C2) + vonis akhir sekali.
                        var attemptsUsed = 0
                        var outcome = ""
                        var chainFailedPreSync = false
                        var chainSettled = false
                        while (!chainSettled) {
                            attemptsUsed++
                            if (attemptsUsed > 1) {
                                panelProgress("da-chain", "Rantai DA: mengulang SEND_DA — percobaan $attemptsUsed/${DaChainLogic.MAX_CHAIN_ATTEMPTS}…")
                                addLog("Rantai DA: mengulang SEND_DA — percobaan $attemptsUsed/${DaChainLogic.MAX_CHAIN_ATTEMPTS}…")
                            }
                            var attJumped = false
                            var attSync = false
                            var attSession: DaSessionClient? = null
                            var attStorage: DaSessionLogic.StorageInfo? = null
                            var attChainTried = false
                            var attFailedStep: DaChainLogic.ChainStep? = null
                            var attDa1Patched = false
                            val attOutcome = withContext(Dispatchers.IO) {
                                val pair = daPair
                                // v1.3.7 (A): cabang yang sama yang
                                // memutuskan byte SEND_DA mencatat
                                // identitas DA1-nya untuk 3b.
                                attDa1Patched = ladder.t2Passed && pair != null
                                val sent = if (ladder.t2Passed && pair != null) {
                                    brom.sendDaImage(pair.da1Patched, pair.da1SigLen.toInt(), 0x200000)
                                } else {
                                    brom.sendDa(bytes)
                                }
                                if (!sent) {
                                    attFailedStep = DaChainLogic.ChainStep.SEND_DA
                                    "SEND_DA tidak diterima — detail di log."
                                } else {
                                    // v1.3.6 (B1): vonis JUMP bertingkat
                                    // (BromReadOnlyLogic.jumpOutcome) —
                                    // status ekor yang tidak
                                    // membuktikan TIDAK menggagalkan
                                    // percobaan; byte sinkron 0xC0 dari
                                    // DA1 sendiri yang memutuskan.
                                    val jumpOutcome = brom.jumpDa()
                                    if (!DaChainLogic.jumpProceedsToSyncWait(jumpOutcome)) {
                                        attFailedStep = DaChainLogic.ChainStep.JUMP
                                        "DA terkirim, JUMP_DA tidak berstatus OK — lihat log."
                                    } else {
                                        // v1.2.2 (bedah JUMP_DA, J4): byte
                                        // sinkron DA dikonsumsi OTOMATIS di
                                        // koneksi yang sama, tanpa menunggu
                                        // ketukan user — DA1 hanya hidup
                                        // ±20 detik sesudah lompatan, dan
                                        // byte 0xC0 yang tidak dikonsumsi
                                        // meracuni bacaan berikutnya.
                                        val syncByte = brom.consumeDaSyncByte()
                                        when {
                                            syncByte == null -> {
                                                attFailedStep = DaChainLogic.ChainStep.SYNC_BYTE
                                                "DA terkirim, tapi tanda hidup DA (byte 0xC0) tidak terbaca. Detail di log."
                                            }
                                            DaSessionLogic.isDaSyncByte(syncByte) -> {
                                                attJumped = true
                                                attSync = true
                                                // v1.2.4: RANTAI OTOMATIS
                                                // pasca-lompatan — attach +
                                                // syncSession + info storage
                                                // (isi Tahap 3a) berjalan
                                                // SEKARANG, di alur yang sama,
                                                // tanpa tombol: DA1 hanya
                                                // hidup ±20 detik dan jeda
                                                // manusia membunuhnya (bukti
                                                // perangkat 28 Nov 14:41–14:42).
                                                // Keluarga DA ini XFlash:
                                                // sesudah 0xC0 DA1 menunggu
                                                // SYNC_SIGNAL host — tidak
                                                // ada DA2 yang di-upload di
                                                // titik ini; DA2 adalah isi
                                                // Upload DA2 lewat DA1 yang
                                                // sudah tersinkron.
                                                if (!DaSessionLogic.shouldAutoRunDaChain(true, true)) {
                                                    "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup. Tekan Connect DA Session, lalu Sync + Storage Info."
                                                } else {
                                                    attChainTried = true
                                                    val inEp = brom.daInEndpoint()
                                                    val outEp = brom.daOutEndpoint()
                                                    if (inEp == null || outEp == null) {
                                                        addLog("Rantai DA otomatis: endpoint koneksi BROM tidak tersedia — rantai berhenti sebelum attach. Tombol 'Connect DA Session' tetap bisa dicoba selama DA masih hidup.")
                                                        "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup, tapi sesi DA tidak bisa ditempelkan (endpoint tidak tersedia). Detail di log."
                                                    } else {
                                                        val session = DaSessionClient(brom.daConnection()) { addLog(it) }
                                                        attSession = session
                                                        when {
                                                            !session.attach(inEp, outEp, brom.drainRx(), syncBytePreConsumed = true, iface = brom.daInterface()) ->
                                                                "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup, tapi sesi DA tidak bisa ditempelkan. Detail di log."
                                                            !session.syncSession() ->
                                                                "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup, tapi sesi DA belum tersinkron. Tekan Sync + Storage Info untuk mencoba lagi — DA hanya hidup ±20 detik."
                                                            else -> {
                                                                val info = session.readStorageInfo()
                                                                attStorage = info
                                                                if (info != null) {
                                                                    session.readExpireDate()
                                                                    "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup, Tahap 3a lolos otomatis (info storage terbaca)."
                                                                } else {
                                                                    "DA MELOMPAT dan byte sinkron 0xC0 terbaca di koneksi yang sama — DA hidup dan tersinkron, tapi info storage tidak terbaca. Detail di log."
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            else -> {
                                                attFailedStep = DaChainLogic.ChainStep.SYNC_BYTE
                                                "DA terkirim, tapi byte pertama sesudah lompatan 0x%02X — bukan tanda hidup DA (0xC0). Detail di log.".format(syncByte)
                                            }
                                        }
                                    }
                                }
                            }
                            // v1.3.5 (C1): penjaga pembatalan per
                            // percobaan — hasil percobaan dari sesi
                            // yang sudah diputus tidak dipasang.
                            if (!isActive) return@launchBrom
                            outcome = attOutcome
                            when {
                                attSync -> {
                                    jumpedOk = attJumped
                                    syncOk = true
                                    autoSession = attSession
                                    autoStorage = attStorage
                                    autoChainTried = attChainTried
                                    autoDa1Patched = attDa1Patched
                                    chainSettled = true
                                }
                                attFailedStep != null && DaChainLogic.shouldRetryChain(attemptsUsed, cancelled = false) -> {
                                    // Ulang otomatis — outcome percobaan
                                    // ini tidak diterbitkan (hanya baris
                                    // progres di atas); vonis akhir
                                    // terbit sekali sesudah kuota habis.
                                }
                                else -> {
                                    chainFailedPreSync = attFailedStep != null
                                    chainSettled = true
                                }
                            }
                        }
                        if (chainFailedPreSync) {
                            // v1.3.6 (D): SATU-SATUNYA baris merah
                            // rantai — vonis akhir sesudah semua
                            // percobaan ulang habis.
                            addLog("Rantai DA GAGAL sesudah $attemptsUsed percobaan — cabut-colok target, lalu tekan Send DA lagi.")
                        }
                        // v1.3.5 (C1): dibatalkan pengguna di tengah
                        // rantai -> jangan pasang hasil rantai ke
                        // state sesi yang sudah diputus.
                        if (!isActive) return@launchBrom
                        busy = false
                        // v1.0.1: pengiriman yang merupakan anak tangga
                        // (Tahap 2 sudah lolos) ikut dicatat ke sesi
                        // flash "Linecode"; Kirim DA klasik di luar
                        // tangga tidak dicatat di sini.
                        if (ladder.t2Passed) {
                            FlashSession.step(fsFile(), "Kirim DA (tangga)", daName, jumpedOk)
                        }
                        // v1.0: lompatan DA yang OK membuka gerbang
                        // Tahap 3 (sesi DA) di tangga sesi ini.
                        if (jumpedOk && ladder.t2Passed) {
                            ladder = LinecodeLogic.onDaJumped(ladder)
                            addLog("Tangga: DA melompat sesudah Tahap 2 — Tahap 3 (Sesi DA) terbuka.")
                        } else if (jumpedOk) {
                            // v1.2.0: lompatan KLASIK (sesi BROM tanpa
                            // Tahap 2, atau sesi PRELOADER dengan DA
                            // terpin hash). v1.3.6 (A): membuka 3a DAN
                            // — sesudah sesi tersinkron — 3b; gerbang
                            // khusus-tangga lama dicabut (canRunT3b).
                            ladder = LinecodeLogic.onClassicDaJumped(ladder)
                            addLog("Kirim DA klasik: DA melompat — Sync + Storage Info terbuka dari lompatan klasik ini; Upload DA2 ikut terbuka sesudah sesi tersinkron (v1.3.6).")
                        }
                        // v1.2.2 (J4/J5): byte sinkron terbaca di
                        // koneksi BROM -> "Hubungkan Sesi DA" wajib
                        // menempel ke koneksi ini (handoff
                        // transport), bukan memindai 0x2001.
                        if (syncOk) daSyncedOnBrom = true
                        // v1.3.7 (A): catat identitas DA1 lompatan
                        // ini di tingkat sesi BROM untuk jalur
                        // tempel manual.
                        if (syncOk) lastJumpDa1Patched = autoDa1Patched
                        // v1.2.4: pasang hasil rantai otomatis —
                        // sesi attach BARU milik koneksi BROM yang
                        // hidup ini menggantikan sesi lama mana pun
                        // (sesi lama dibuang dulu supaya gerbang
                        // tahapnya tidak bocor ke sesi baru).
                        val chainSession = autoSession
                        if (chainSession != null) {
                            if (daSession != null && daSession !== chainSession) disconnectDaSession()
                            daSession = chainSession
                            daSessionBromOwner = brom
                            daConnection = null
                            // v1.3.7 (A): pasang identitas DA1
                            // sesudah disconnectDaSession() di atas
                            // (ia mengosongkan penanda ini) — urutan
                            // ini disengaja.
                            daSentPatched = autoDa1Patched
                        }
                        val chainInfo = autoStorage
                        if (chainInfo != null) {
                            daStorage = chainInfo
                            ladder = LinecodeLogic.onT3aPassed(ladder)
                            FlashSession.step(fsFile(), "Tahap 3a sinkron + info storage (otomatis)", chainInfo.kindLabel, true)
                            addLog("Tahap 3a LOLOS (rantai otomatis pasca-lompatan): DA hidup, info storage terbaca.")
                            History.record(context, "Linecode Tahap 3a", "storage ${chainInfo.kindLabel} total ${chainInfo.totalSize} (otomatis)", true)
                        } else if (autoChainTried) {
                            FlashSession.step(fsFile(), "Tahap 3a sinkron + info storage (otomatis)", "tidak terbaca", false)
                            addLog("Tahap 3a (rantai otomatis) belum lolos — lihat log sesi DA untuk anak tangga yang menolak.")
                            History.record(context, "Linecode Tahap 3a", "rantai otomatis: info storage tidak terbaca", false)
                        }
                        addLog(outcome)
                        if (outcome.contains("MELOMPAT dan byte sinkron 0xC0 terbaca")) sfx.success() else sfx.error()
                    }
                }) { Text("Yes, Send DA") }
            },
            dismissButton = { TextButton(onClick = { confirmDa = false }) { Text("Cancel") } },
        )
    }

    // v1.4.14 — Dialog konfirmasi BROM Patch (Kamakiri2). Menyebut
    // batasnya secara eksplisit: hanya unit yang sudah di BROM,
    // tidak menyentuh preloader, hanya SRAM untuk DA1.
    if (confirmKamakiri) {
        AlertDialog(
            onDismissRequest = { confirmKamakiri = false },
            title = { Text("BROM Patch (Kamakiri2) — Experimental") },
            text = {
                Text(
                    "Mode ini hanya untuk unit yang SUDAH parkir di BROM (PID 0x0003) karena jalannya sendiri. Sesi preloader tidak cukup dan tidak akan membuka mode ini.\n\n" +
                        "Urutan yang dijalankan: muat payload Kamakiri2 612 byte (SHA-256 terpin) ke SRAM lewat primitif 0xDA → handshake payload (A0 0A 50 05) + ACK (A1 A2 A3 A4) → SEND_DA dengan DA1 dari kontainer pasangan yang sudah ter-patch → JUMP_DA → rantai Tahap 3a otomatis.\n\n" +
                        "Preloader TIDAK disentuh. Tidak ada perintah crash. Tidak ada penambalan DA di aplikasi. DA1 hanya di SRAM, bukan tulis flash. Sesudahnya Tahap 3b memakai DA2 pasangan dan memeriksa 0x10A4C = 00 20 70 47 sebelum BOOT_TO.\n\n" +
                        "Jalur ini belum pernah dijalankan ke perangkat mana pun. Lanjutkan?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmKamakiri = false
                        val brom = client ?: return@Button
                        val payload = payloadBytes ?: return@Button
                        val verified = kamakiriOk ?: return@Button
                        if (!kamakiriGate.open) {
                            addLog("Kamakiri2: gerbang menolak — ${kamakiriGate.text}")
                            return@Button
                        }
                        busy = true
                        launchBrom {
                            addLog("Kamakiri2: mulai — sesi BROM 0x0003, pasangan terverifikasi, payload terpin.")
                            val patch = withContext(Dispatchers.IO) { brom.kamakiri(payload, t1WValue) }
                            if (!isActive) return@launchBrom
                            if (patch.verdict != Kamakiri2Logic.StepVerdict.OK) {
                                val label = if (patch.verdict == Kamakiri2Logic.StepVerdict.TRANSPORT) "TRANSPORT" else "GAGAL"
                                busy = false
                                kamakiriStatus = "Kamakiri2 GAGAL ($label): ${patch.detail}."
                                addLog("Kamakiri2 GAGAL ($label): ${patch.detail}.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "payload $label", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "payload $label", false)
                                sfx.error()
                                return@launchBrom
                            }
                            addLog("Kamakiri2 LOLOS: payload menjawab — handshake + ACK cocok.")
                            val pair = verified.pair
                            val da1Sent = withContext(Dispatchers.IO) {
                                brom.sendDa(pair.da1Patched, pair.da1SigLen.toInt(), Kamakiri2Logic.DA_LOAD_ADDR)
                            }
                            if (!isActive) return@launchBrom
                            if (!da1Sent) {
                                busy = false
                                kamakiriStatus = "Kamakiri2 GAGAL: SEND_DA pasangan ditolak BROM."
                                addLog("Kamakiri2 GAGAL: SEND_DA pasangan ditolak BROM — DA1 tidak diterima.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "SEND_DA ditolak", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "SEND_DA ditolak", false)
                                sfx.error()
                                return@launchBrom
                            }
                            // Jalur ini mengirim DA1 ter-patch pasangan:
                            // identitas sesi dicatat sekarang, sebelum
                            // lompatan, supaya Tahap 3b tidak pernah
                            // memilih DA2 stok.
                            daSentPatched = true
                            lastJumpDa1Patched = true
                            kamakiriPair = verified
                            val jump = withContext(Dispatchers.IO) { brom.jumpDa(Kamakiri2Logic.DA_LOAD_ADDR) }
                            if (!isActive) return@launchBrom
                            if (!DaChainLogic.jumpProceedsToSyncWait(jump)) {
                                busy = false
                                kamakiriStatus = "Kamakiri2 GAGAL: JUMP_DA tidak berstatus OK."
                                addLog("Kamakiri2 GAGAL: DA1 terkirim, JUMP_DA tidak berstatus OK — lihat log.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "JUMP_DA gagal", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "JUMP_DA gagal", false)
                                sfx.error()
                                return@launchBrom
                            }
                            val syncByte = withContext(Dispatchers.IO) { brom.consumeDaSyncByte() }
                            if (!isActive) return@launchBrom
                            if (syncByte == null || !DaSessionLogic.isDaSyncByte(syncByte)) {
                                busy = false
                                kamakiriStatus = "Kamakiri2 GAGAL: tanda hidup DA (byte 0xC0) tidak terbaca."
                                addLog("Kamakiri2 GAGAL: DA1 terkirim dan dilompatkan, tetapi byte 0xC0 tidak terbaca.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "0xC0 tidak terbaca", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "0xC0 tidak terbaca", false)
                                sfx.error()
                                return@launchBrom
                            }
                            ladder = LinecodeLogic.onClassicDaJumped(ladder)
                            addLog("Kamakiri2: DA1 melompat dan byte 0xC0 terbaca — menempelkan sesi DA otomatis.")
                            val chain = withContext(Dispatchers.IO) {
                                val inEp = brom.daInEndpoint()
                                val outEp = brom.daOutEndpoint()
                                if (inEp == null || outEp == null) {
                                    Triple<Int, DaSessionClient?, DaSessionLogic.StorageInfo?>(1, null, null)
                                } else {
                                    val session = DaSessionClient(brom.daConnection()) { addLog(it) }
                                    if (!session.attach(inEp, outEp, brom.drainRx(), syncBytePreConsumed = true, iface = brom.daInterface())) {
                                        Triple(2, session, null)
                                    } else if (!session.syncSession()) {
                                        Triple(3, session, null)
                                    } else {
                                        val info = session.readStorageInfo()
                                        if (info == null) {
                                            Triple(4, session, null)
                                        } else {
                                            session.readExpireDate()
                                            Triple(0, session, info)
                                        }
                                    }
                                }
                            }
                            if (!isActive) return@launchBrom
                            busy = false
                            val code = chain.first
                            val session = chain.second
                            val info = chain.third
                            if (code == 0 && session != null && info != null) {
                                if (daSession != null && daSession !== session) disconnectDaSession()
                                daSession = session
                                daSessionBromOwner = brom
                                daConnection = null
                                daStorage = info
                                // disconnectDaSession() di atas mengosongkan
                                // penanda — pasang ulang SESUDAHNYA.
                                daSentPatched = true
                                lastJumpDa1Patched = true
                                kamakiriPair = verified
                                ladder = LinecodeLogic.onT3aPassed(ladder)
                                kamakiriStatus = "Kamakiri2 LOLOS: payload + DA1 + JUMP + Tahap 3a otomatis (storage ${info.kindLabel})."
                                addLog("Kamakiri2 LOLOS: payload, SEND_DA, JUMP_DA, 0xC0, sesi DA tersinkron, info storage terbaca.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "3a ${info.kindLabel}", true)
                                History.record(context, "BROM Patch (Kamakiri2)", "3a ${info.kindLabel}", true)
                                sfx.success()
                            } else {
                                val why = when (code) {
                                    1 -> "endpoint koneksi BROM tidak tersedia"
                                    2 -> "sesi DA tidak bisa ditempelkan"
                                    3 -> "sesi DA belum tersinkron"
                                    else -> "info storage tidak terbaca"
                                }
                                kamakiriStatus = "Kamakiri2: DA1 melompat, tetapi Tahap 3a belum lolos ($why). Tekan Connect DA Session selama DA masih hidup."
                                addLog("Kamakiri2: DA1 melompat, tetapi Tahap 3a belum lolos — $why.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "3a gagal: $why", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "3a gagal: $why", false)
                                sfx.error()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Yes, Run Kamakiri2") }
            },
            dismissButton = { TextButton(onClick = { confirmKamakiri = false }) { Text("Cancel") } },
        )
    }

    // v1.0 — Dialog peringatan EKSPLISIT Tahap 2 (syarat spec §6):
    // menyebut penulisan memori sesi BROM, sifat tidak permanen
    // yang terbukti dari kode referensi, dan gagal = power cycle.
    if (confirmT2) {
        AlertDialog(
            onDismissRequest = { confirmT2 = false },
            title = { Text("Linecode Tahap 2 — peringatan") },
            text = {
                Text(
                    "Tahap ini MENULIS memori sesi BROM (SRAM) di HP target: payload Linecode ditulis ke 0x100A00 dan pointer eksekusi diarahkan ke sana.\n\n" +
                        "Yang terbukti dari kode dua implementasi referensi (mtkclient + Penumbra): tulisan ini hanya hidup di sesi BROM berjalan — TIDAK menulis flash, TIDAK permanen, dan hilang total saat daya dicabut. Gagal di tengah = HP target hang di BROM; pulihnya dengan power cycle (tahan tombol power / cabut-pasang kabel), bukan brick permanen.\n\n" +
                        "Tetap saja: ini tahap menulis pertama di jalur BROM aplikasi ini dan BELUM pernah teruji di HP mana pun. Lanjutkan?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmT2 = false
                        val brom = client ?: return@Button
                        val payload = payloadBytes ?: return@Button
                        busy = true
                        launchBrom {
                            val ok = withContext(Dispatchers.IO) { brom.linecodeT2(payload, t1WValue) }
                            // v1.3.5 (C1): penjaga pembatalan.
                            if (!isActive) return@launchBrom
                            busy = false
                            FlashSession.step(fsFile(), "Tahap 2 trigger payload", "SRAM 0x100A00", ok)
                            if (ok) {
                                ladder = LinecodeLogic.onT2Passed(ladder)
                                t2DoneText = "Tahap 2 LOLOS — uji tulis-baca SRAM membuktikan BROM ter-defuse (detail di log)."
                                History.record(context, "Linecode Tahap 2", "uji tulis-baca SRAM lolos", true)
                                sfx.success()
                            } else {
                                t2DoneText = "Tahap 2 GAGAL — defuse belum terbukti (detail di log). Bila HP target hang di BROM: power cycle."
                                History.record(context, "Linecode Tahap 2", "uji tulis-baca SRAM gagal", false)
                                sfx.error()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Yes, Run Stage 2") }
            },
            dismissButton = { TextButton(onClick = { confirmT2 = false }) { Text("Cancel") } },
        )
    }
    if (busy) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

