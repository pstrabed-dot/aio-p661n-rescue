// ui/screens/ForceScreen.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.screens

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khajat.p661nrescue.ACTION_USB_PERMISSION
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.data.SessionState
import com.khajat.p661nrescue.extractDevice
import com.khajat.p661nrescue.registerUsbReceiver
import com.khajat.p661nrescue.requestUsbPermission
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.ui.StatusBad
import com.khajat.p661nrescue.ui.StatusOk
import com.khajat.p661nrescue.ui.StatusWarn
import com.khajat.p661nrescue.ui.components.Anim
import com.khajat.p661nrescue.usb.AdbClient
import com.khajat.p661nrescue.usb.FastbootClient
import com.khajat.p661nrescue.usb.ForceFastbootLogic
import com.khajat.p661nrescue.usb.ForceStageLogic
import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.MtkDevices
import com.khajat.p661nrescue.usb.PreloaderBurst
import com.khajat.p661nrescue.usb.Sfx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v1.4.3: stepper tahapan Force Fastboot — enam tahap tetap
 * (ForceStageLogic), tahap aktif digambar sebagai titik besar
 * berwarna status (berdenyut ringan lewat animateFloatAsState
 * pada skala — transform saja, aman A37f), tahap selesai
 * CheckCircle, tahap belum titik abu kecil. Label di bawah
 * titik tahap aktif saja supaya barisnya muat di layar sempit.
 */
@Composable
internal fun ForceStageStepper(state: SessionState, readyCaught: Boolean, switchSent: Boolean) {
    val active = ForceStageLogic.activeStageIndex(state.name, readyCaught, switchSent)
    val success = state == SessionState.SUCCESS
    val pulse by animateFloatAsState(
        if (state == SessionState.LISTENING || state == SessionState.BURSTING || state == SessionState.WAITING_FASTBOOT) 1.25f else 1f,
        animationSpec = tween(450, easing = Anim.Ease), label = "forceStagePulse",
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ForceStageLogic.STAGE_LABELS.indices.forEach { i ->
                val done = ForceStageLogic.stageDone(i, active, success)
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        done -> Icon(
                            Icons.Filled.CheckCircle, contentDescription = "done",
                            tint = StatusOk, modifier = Modifier.size(18.dp),
                        )
                        i == active -> Box(
                            modifier = Modifier
                                .size(12.dp)
                                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                                .clip(CircleShape)
                                .background(
                                    if (state == SessionState.FAILED) StatusBad
                                    else if (success) StatusOk else StatusWarn
                                ),
                        )
                        else -> Box(
                            modifier = Modifier.size(8.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                }
                if (i < ForceStageLogic.STAGE_LABELS.lastIndex) {
                    Box(
                        modifier = Modifier.weight(1f).height(2.dp)
                            .background(
                                if (ForceStageLogic.stageDone(i, active, success) || (success && i < active))
                                    StatusOk else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            ),
                    )
                }
            }
        }
        Text(
            "Stage: ${ForceStageLogic.STAGE_LABELS[active]}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ForceScreen(
    usbManager: UsbManager,
    scope: CoroutineScope,
    addLog: (String) -> Unit,
    sfx: Sfx,
    // v1.4.3: jembatan ke Flasher sesudah Force Fastboot sukses.
    onOpenFlasher: () -> Unit = {},
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(SessionState.IDLE) }
    var statusDetail by remember { mutableStateOf("Tekan Start, lalu colok HP target yang bootloop lewat OTG.") }
    var deviceInfo by remember { mutableStateOf<String?>(null) }
    var fastbootVars by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // v1.3.0 (audit B1): penjaga sinkron anti-dobel — ATTACHED dan
    // izin-diberikan bisa menembak handleDevice beruntun sebelum
    // coroutine sempat menyetel state; tanpa ini dua sesi
    // openDevice/burst bisa jalan bersamaan ke satu perangkat.
    val handlingDevice = remember { booleanArrayOf(false) }
    // v1.3.0 (audit H4): generasi sesi — Berhenti/Mulai menaikkannya;
    // handler & timer 45 dtk yang lahir di generasi lama tidak boleh
    // menulis state sesi baru.
    var sessionGen by remember { mutableStateOf(0) }
    // v1.4.0 (upgrade Force Fastboot): penghitung sesi satu baris —
    // siklus preloader yang tertangkap, tembakan burst terakhir,
    // dan waktu mulai sesi (ringkasan ForceFastbootLogic.
    // sessionSummary di kartu status).
    var cycles by remember { mutableStateOf(0) }
    var lastShots by remember { mutableStateOf(0) }
    // v1.4.3: penanda tahap untuk stepper — diisi dari baris log
    // burst (READY tertangkap / urutan switch lengkap terkirim),
    // direset tiap siklus preloader baru & tiap sesi baru.
    var readyCaught by remember { mutableStateOf(false) }
    var switchSent by remember { mutableStateOf(false) }
    var sessionStartMs by remember { mutableStateOf(0L) }
    // v1.4.0: buku izin per perangkat — penolakan dicatat (jumlah +
    // waktu) supaya bisa diminta ulang otomatis terbatas
    // (ForceFastbootLogic.shouldReRequestPermission), dan waktu
    // permintaan terakhir supaya loop polling tidak membanjiri
    // dialog izin. Kunci perangkat = nama USB + VID/PID.
    val permissionAttempts = remember { mutableMapOf<String, Int>() }
    val permissionDeniedAt = remember { mutableMapOf<String, Long>() }
    val permissionRequestedAt = remember { mutableMapOf<String, Long>() }
    // v1.4.0: perangkat ADB yang sudah dicoba reboot ke bootloader
    // di sesi ini — jalur ADB hanya sekali per perangkat per sesi.
    val adbTriedDevices = remember { mutableSetOf<String>() }

    fun forceDeviceKey(device: UsbDevice): String =
        "${device.deviceName}:${device.vendorId}:${device.productId}"

    // Timer tunggu-fastboot 45 dtk (pola yang sama untuk jalur
    // burst DeviceGone dan jalur ADB): hanya menulis bila keadaan
    // dan generasinya masih hidup saat waktu habis.
    fun armWaitFastbootTimer(gen: Int) {
        scope.launch {
            delay(ForceFastbootLogic.WAIT_FASTBOOT_MS)
            if (state == SessionState.WAITING_FASTBOOT && gen == sessionGen) {
                state = SessionState.LISTENING
                statusDetail = "Belum tertangkap di siklus ini. Tetap memantau — bootloop memberi kesempatan lagi."
                addLog("Fastboot belum muncul dalam 45 detik. Kembali memantau.")
            }
        }
    }

    suspend fun handleFastboot(device: UsbDevice, gen: Int) {
        deviceInfo = "${MtkDevices.idString(device)} • FASTBOOT"
        addLog("Perangkat fastboot terdeteksi. Membuka koneksi...")
        val connection = usbManager.openDevice(device)
        if (connection == null) {
            addLog("Gagal membuka perangkat fastboot.")
            sfx.error()
            state = SessionState.FAILED
            statusDetail = "Koneksi fastboot gagal dibuka. Coba cabut-colok kabelnya."
            return
        }
        val client = FastbootClient(connection) { addLog(it) }
        try {
            if (client.open(device)) {
                // Perangkat ini baru beralih dari preloader: bersihkan state
                // endpoint (data toggle basi) sebelum getvar pertama,
                // mengikuti implementasi referensi force-fastboot.
                withContext(Dispatchers.IO) { client.resetEndpointsAfterForceFastboot() }
                addLog("Menanyakan version-bootloader, current-slot, max-download-size...")
                val vars = withContext(Dispatchers.IO) { client.queryBasics() }
                // v1.3.0 (audit H4): sesi sudah diganti user
                // (Berhenti/Mulai) selagi getvar berjalan — hasil
                // generasi lama tidak menulis state sesi baru.
                if (gen != sessionGen) {
                    addLog("Force Fastboot: hasil getvar dari sesi sebelumnya dibuang (sesi sudah diganti).")
                    return
                }
                if (vars.isNotEmpty()) {
                    fastbootVars = vars
                    state = SessionState.SUCCESS
                    statusDetail = "Perangkat target berhasil masuk fastboot dan menjawab perintah."
                    addLog("SUKSES: perangkat menjawab getvar.")
                    History.record(context, "Force Fastboot", MtkDevices.idString(device), true)
                    sfx.success()
                } else {
                    state = SessionState.FAILED
                    statusDetail = "Perangkat masuk fastboot tapi tidak menjawab getvar."
                    addLog("Perangkat tidak menjawab satu pun getvar.")
                    sfx.error()
                }
            } else {
                if (gen == sessionGen) {
                    state = SessionState.FAILED
                    statusDetail = "Interface fastboot tidak bisa dibuka."
                }
                sfx.error()
            }
        } finally {
            client.close()
            connection.close()
        }
    }

    suspend fun handlePreloader(device: UsbDevice, gen: Int) {
        cycles++
        readyCaught = false
        switchSent = false
        deviceInfo = "${MtkDevices.idString(device)} • PRELOADER"
        state = SessionState.BURSTING
        statusDetail = "Membalap jendela preloader. Jangan cabut kabel."
        addLog("Preloader MediaTek muncul (${MtkDevices.idString(device)}). Memulai burst FASTBOOT...")
        sfx.usbConnect() // v1.4.12: bunyi preloader tertangkap di Force Fastboot (debounce di Sfx — attach yang sama tidak bunyi dua kali)
        val connection = usbManager.openDevice(device)
        if (connection == null) {
            addLog("Gagal membuka koneksi preloader.")
            state = SessionState.LISTENING
            statusDetail = "Koneksi preloader gagal; tetap memantau siklus berikutnya."
            return
        }
        val burst = PreloaderBurst { msg ->
            if (msg.contains("READY tertangkap pada")) readyCaught = true
            if (msg.contains("urutan switch lengkap terkirim")) switchSent = true
            addLog(msg)
        }
        val startedAt = System.currentTimeMillis()
        try {
            val result = withContext(Dispatchers.IO) {
                burst.burst(connection, device) {
                    state == SessionState.BURSTING && gen == sessionGen &&
                        System.currentTimeMillis() - startedAt < ForceFastbootLogic.BURST_TOTAL_MS
                }
            }
            lastShots = when (result) {
                is PreloaderBurst.Result.DeviceGone -> result.sentCount
                is PreloaderBurst.Result.Cancelled -> result.sentCount
                is PreloaderBurst.Result.NoWritableInterface -> lastShots
            }
            when (result) {
                is PreloaderBurst.Result.DeviceGone -> {
                    addLog("Perangkat lepas setelah ${result.sentCount} tembakan — indikasi ia me-reboot dirinya.")
                    if (state == SessionState.BURSTING && gen == sessionGen) {
                        state = SessionState.WAITING_FASTBOOT
                        statusDetail = "Menunggu perangkat muncul kembali sebagai fastboot."
                        // v1.3.0 (audit H4): timer hanya boleh
                        // menulis bila generasinya masih hidup —
                        // kini di armWaitFastbootTimer bersama.
                        armWaitFastbootTimer(gen)
                    }
                }
                is PreloaderBurst.Result.NoWritableInterface -> {
                    addLog("Gagal: ${result.reason}")
                    state = SessionState.FAILED
                    statusDetail = "Preloader terdeteksi tapi tidak ada interface yang bisa dipakai."
                }
                is PreloaderBurst.Result.Cancelled -> {
                    addLog("Burst berhenti setelah ${result.sentCount} tembakan.")
                    if (state == SessionState.BURSTING) {
                        state = SessionState.FAILED
                        statusDetail = "Waktu burst habis (120 detik) tanpa hasil."
                    }
                }
            }
        } finally {
            connection.close()
        }
    }

    // v1.4.0: jalur ADB — target yang masih menyala normal (USB
    // debugging aktif) tidak punya jendela preloader untuk dibalap,
    // tetapi bisa disuruh reboot ke bootloader lewat ADB. Sekali
    // per perangkat per sesi (adbTriedDevices; direset saat Start
    // ditekan), penjaga anti-dobel yang sama dengan jalur lain.
    fun handleAdbDevice(device: UsbDevice) {
        if (state == SessionState.IDLE || state == SessionState.SUCCESS) return
        val key = forceDeviceKey(device)
        if (key in adbTriedDevices) return
        if (!usbManager.hasPermission(device)) {
            val now = System.currentTimeMillis()
            if (now - (permissionRequestedAt[key] ?: 0L) < ForceFastbootLogic.PERMISSION_COOLDOWN_MS) return
            permissionRequestedAt[key] = now
            addLog("Meminta izin USB untuk perangkat ADB ${MtkDevices.idString(device)}...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION)
            return
        }
        if (handlingDevice[0]) return
        adbTriedDevices.add(key)
        handlingDevice[0] = true
        val gen = sessionGen
        scope.launch {
            try {
                deviceInfo = "${MtkDevices.idString(device)} • ADB"
                addLog("Perangkat ADB terdeteksi (${MtkDevices.idString(device)}). Mencoba reboot ke bootloader lewat ADB...")
                val connection = usbManager.openDevice(device)
                if (connection == null) {
                    addLog("Koneksi ADB gagal dibuka; perangkat ini dilewati untuk sesi ini.")
                    return@launch
                }
                val client = AdbClient(connection, { addLog(it) }, context)
                try {
                    val opened = withContext(Dispatchers.IO) { client.open(device) }
                    if (!opened) {
                        addLog("Interface ADB tidak bisa dibuka; perangkat ini dilewati untuk sesi ini.")
                        return@launch
                    }
                    val connected = withContext(Dispatchers.IO) { client.connect() }
                    if (!connected) {
                        addLog("ADB tidak terhubung (izin debugging di layar target mungkin belum diberikan); perangkat ini dilewati untuk sesi ini.")
                        return@launch
                    }
                    val ok = withContext(Dispatchers.IO) { client.reboot("reboot:bootloader") }
                    if (ok) {
                        addLog("Perintah reboot:bootloader terkirim lewat ADB.")
                        if (gen == sessionGen) {
                            state = SessionState.WAITING_FASTBOOT
                            statusDetail = "Menunggu perangkat muncul kembali sebagai fastboot."
                            armWaitFastbootTimer(gen)
                        }
                    } else {
                        addLog("Perangkat tidak menerima reboot:bootloader lewat ADB.")
                    }
                } finally {
                    client.close()
                    connection.close()
                }
            } finally {
                handlingDevice[0] = false
            }
        }
    }

    fun handleDevice(device: UsbDevice) {
        if (state == SessionState.IDLE || state == SessionState.SUCCESS) return
        val mode = MtkDevices.classify(device)
        // v1.3.7 (B1): DA_MODE keluar dini di sini juga — Force
        // Fastboot tidak meminta izin / tidak menyentuh perangkat
        // mode DA, persis perilaku lama saat 0x2001 terbaca UNKNOWN.
        if (mode == MtkDevices.Mode.UNKNOWN || mode == MtkDevices.Mode.DA_MODE) return
        if (!usbManager.hasPermission(device)) {
            // v1.4.0: loop polling memanggil handleDevice tiap
            // 100 ms — permintaan izin diberi jeda cooldown supaya
            // dialog tidak dibanjiri; penolakan formal ditangani
            // receiver (minta ulang terbatas).
            val key = forceDeviceKey(device)
            val now = System.currentTimeMillis()
            if (now - (permissionRequestedAt[key] ?: 0L) < ForceFastbootLogic.PERMISSION_COOLDOWN_MS) return
            permissionRequestedAt[key] = now
            addLog("Meminta izin USB untuk ${MtkDevices.idString(device)}...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION)
            return
        }
        // v1.3.0 (audit B1): kunci sinkron SEBELUM launch — panggilan
        // kedua yang menumpuk langsung ditolak di sini.
        if (handlingDevice[0]) return
        handlingDevice[0] = true
        val gen = sessionGen
        scope.launch {
            try {
                when (mode) {
                    MtkDevices.Mode.PRELOADER -> handlePreloader(device, gen)
                    MtkDevices.Mode.FASTBOOT -> handleFastboot(device, gen)
                    MtkDevices.Mode.BROM -> {
                        deviceInfo = "${MtkDevices.idString(device)} • BROM"
                        addLog("Perangkat BROM terdeteksi di Force Fastboot. Jalur matot ada di alat BROM.")
                    }
                    // v1.3.7 (B1): mode DA bukan urusan Force
                    // Fastboot — abaikan eksplisit (dulu jatuh ke
                    // UNKNOWN dan kembali dini; hasil akhirnya sama).
                    MtkDevices.Mode.DA_MODE -> Unit
                    MtkDevices.Mode.UNKNOWN -> Unit
                }
            } finally {
                handlingDevice[0] = false
            }
        }
    }

    DisposableEffect(Unit) {
        val receiver = registerUsbReceiver(
            context,
            listOf(
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                ACTION_USB_PERMISSION,
            ),
        ) { intent ->
            val device = extractDevice(intent)
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> device?.let { handleDevice(it) }
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        addLog("Izin USB diberikan.")
                        val key = forceDeviceKey(device)
                        permissionAttempts.remove(key)
                        permissionDeniedAt.remove(key)
                        if (AdbClient.hasAdbInterface(device) && !MtkDevices.isKnown(device)) {
                            handleAdbDevice(device)
                        } else {
                            handleDevice(device)
                        }
                    } else if (device != null) {
                        // v1.4.0: penolakan dicatat; izin diminta
                        // ulang OTOMATIS sesudah cooldown selama
                        // batas percobaan belum habis
                        // (ForceFastbootLogic.shouldReRequestPermission),
                        // lalu berhenti jujur — tidak mengemis selamanya.
                        val key = forceDeviceKey(device)
                        val attempts = (permissionAttempts[key] ?: 0) + 1
                        permissionAttempts[key] = attempts
                        val deniedAt = System.currentTimeMillis()
                        permissionDeniedAt[key] = deniedAt
                        addLog("Izin USB ditolak (percobaan $attempts/${ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS}).")
                        if (attempts < ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS) {
                            scope.launch {
                                delay(ForceFastbootLogic.PERMISSION_COOLDOWN_MS)
                                val now = System.currentTimeMillis()
                                if (state != SessionState.IDLE &&
                                    ForceFastbootLogic.shouldReRequestPermission(attempts, deniedAt, now)
                                ) {
                                    addLog("Meminta ulang izin USB untuk ${MtkDevices.idString(device)}...")
                                    permissionRequestedAt[key] = now
                                    requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION)
                                }
                            }
                        } else {
                            addLog("Izin USB ditolak ${ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS}x — berhenti meminta. Berikan izin USB agar Force Fastboot bisa bekerja.")
                        }
                    } else {
                        addLog("Izin USB ditolak.")
                    }
                }
            }
        }
        onDispose { context.unregisterReceiver(receiver) }
    }

    // v1.4.0: POLLING sesi — broadcast ATTACHED bisa terlewat
    // (perangkat sudah tercolok sebelum layar dibuka, enumerasi
    // ulang cepat sesudah burst, izin sudah pernah diberikan).
    // Selama LISTENING / WAITING_FASTBOOT, daftar USB dipindai
    // tiap POLL_INTERVAL_MS: perangkat MTK dikenal -> handleDevice;
    // perangkat ber-interface ADB -> jalur ADB. Saat BURSTING
    // loop ini berhenti (burst memegang perangkatnya sendiri).
    LaunchedEffect(state) {
        while (state == SessionState.LISTENING || state == SessionState.WAITING_FASTBOOT) {
            usbManager.deviceList.values.forEach { dev ->
                when {
                    AdbClient.hasAdbInterface(dev) && !MtkDevices.isKnown(dev) -> handleAdbDevice(dev)
                    MtkDevices.isKnown(dev) -> handleDevice(dev)
                }
            }
            delay(ForceFastbootLogic.POLL_INTERVAL_MS)
        }
    }

    val statusTitle = when (state) {
        SessionState.IDLE -> "Standby"
        SessionState.LISTENING -> "Memantau…"
        SessionState.BURSTING -> "Mengirim FASTBOOT…"
        SessionState.WAITING_FASTBOOT -> "Menunggu fastboot…"
        SessionState.SUCCESS -> "FASTBOOT AKTIF"
        SessionState.FAILED -> "Belum berhasil"
    }
    // v1.4.13 (planning user 3 Des 17:32–17:33): warna status per
    // fase — Memantau & memburu READY (LISTENING) KUNING sesuai
    // permintaan inti user; Mengirim switch & menunggu fastboot
    // (BURSTING/WAITING_FASTBOOT) biru aksen M3 (kerja berjalan);
    // Standby abu netral; sukses hijau; gagal merah. Yang berubah
    // hanya warna teks judul status + titiknya.
    val statusColor = when (state) {
        SessionState.IDLE -> Color(0xFFA6A6A6)
        SessionState.LISTENING -> StatusWarn
        SessionState.BURSTING, SessionState.WAITING_FASTBOOT -> MaterialTheme.colorScheme.primary
        SessionState.SUCCESS -> StatusOk
        SessionState.FAILED -> StatusBad
    }
    val listening = state != SessionState.IDLE

    // Kartu status hero: satu kartu tonal, titik status berwarna +
    // judul besar (v1.3.0: tanpa border, judul layar di TopAppBar).
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.CARD_INNER),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                Box(
                    modifier = Modifier.size(12.dp).clip(CircleShape).background(statusColor),
                )
                // v1.4.9: tipografi kartu status Force dikembalikan
                // PERSIS ke v1.4.3 (nilai literal snapshot
                // src-backup-20261202-v144-pre) — pemetaan type scale
                // v1.4.8 DIBALIK khusus layar ini atas vonis user
                // 3 Des 06:09 ("font nya jelek yg di forcefasboot").
                Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = statusColor)
            }
            Text(statusDetail, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            deviceInfo?.let {
                Text(it, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ForceStageStepper(state, readyCaught, switchSent)
            if (cycles > 0) {
                // v1.4.3: angka sesi sebagai Chip M3 sejajar
                // (dulu satu baris teks monospace kecil).
                val elapsedSec = if (sessionStartMs > 0L) (System.currentTimeMillis() - sessionStartMs) / 1000 else 0L
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                    AssistChip(onClick = {}, label = { Text("Cycles $cycles") })
                    AssistChip(onClick = {}, label = { Text("Shots $lastShots") })
                    AssistChip(onClick = {}, label = { Text("Session ${elapsedSec}s") })
                }
            }
        }
    }
    if (fastbootVars.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // v1.4.9: gaya teks Device Response = v1.4.3 harfiah.
                Text("Device Response", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                fastbootVars.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
    Button(
        onClick = {
            // v1.3.0 (audit H4): Mulai maupun Berhenti membuka
            // generasi sesi baru — pekerjaan generasi lama gugur.
            sessionGen++
            if (state == SessionState.IDLE || state == SessionState.FAILED || state == SessionState.SUCCESS) {
                state = SessionState.LISTENING
                fastbootVars = emptyMap()
                // v1.4.0: sesi baru — penghitung, buku izin, dan
                // daftar perangkat ADB yang sudah dicoba direset.
                cycles = 0
                lastShots = 0
                readyCaught = false
                switchSent = false
                sessionStartMs = System.currentTimeMillis()
                adbTriedDevices.clear()
                permissionAttempts.clear()
                permissionDeniedAt.clear()
                permissionRequestedAt.clear()
                statusDetail = "Menunggu preloader MediaTek muncul. Colok HP target yang bootloop."
                addLog("Sesi Force Fastboot dimulai. Memantau perangkat MTK bootloop...")
                usbManager.deviceList.values.filter { MtkDevices.isKnown(it) }.forEach { handleDevice(it) }
            } else {
                state = SessionState.IDLE
                statusDetail = "Tekan Start, lalu colok HP target yang bootloop lewat OTG."
                addLog("Sesi Force Fastboot dihentikan.")
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.large,
        colors = if (listening) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.buttonColors()
        },
    ) {
        // v1.4.9: teks tombol Start/Stop = v1.4.3 harfiah.
        Text(if (listening) "Stop" else "Start", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
    if (state == SessionState.SUCCESS) {
        // v1.4.3: jembatan ke Flasher — vonis sukses di sini
        // HANYA dari jawaban getvar (handleFastboot), bukan dari
        // terkirimnya burst/switch; tombol ini tinggal membuka
        // Flasher, auto-connect Flasher menyambung perangkat
        // fastboot yang sama sendiri.
        FilledTonalButton(
            onClick = { onOpenFlasher() },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            // v1.4.9: teks tombol Lanjut Flash = v1.4.3 harfiah.
            Text("Lanjut Flash", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    // v1.3.1 (diet teks): teks penjelasan di bawah tombol DIPOTONG —
    // statusDetail di kartu status sudah menyatakan hal yang sama
    // sesuai keadaan sesi.
}

