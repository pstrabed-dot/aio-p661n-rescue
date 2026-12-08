// ui/AppRoot.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui

import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.extractDevice
import com.khajat.p661nrescue.registerUsbReceiver
import com.khajat.p661nrescue.ui.AioP661NTheme
import com.khajat.p661nrescue.ui.components.Anim
import com.khajat.p661nrescue.ui.components.FloatingNav
import com.khajat.p661nrescue.ui.components.LogPanel
import com.khajat.p661nrescue.ui.screens.AboutScreen
import com.khajat.p661nrescue.ui.screens.BromScreen
import com.khajat.p661nrescue.ui.screens.FlasherScreen
import com.khajat.p661nrescue.ui.screens.ForceScreen
import com.khajat.p661nrescue.ui.screens.HomeScreen
import com.khajat.p661nrescue.usb.AppNavLogic
import com.khajat.p661nrescue.usb.BromLogStore
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.LogMaskLogic
import com.khajat.p661nrescue.usb.MtkDevices
import com.khajat.p661nrescue.usb.Sfx
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AioApp(bannerRes: Int) {
    val context = LocalContext.current
    // Efek suara: sukses / gagal saja. v1.4.6 (perintah user
    // 20:32): suara TAP/KETUKAN DIHAPUS TOTAL dari aplikasi —
    // tidak ada bunyi apa pun saat tap tombol/kartu/navigasi.
    val sfx = remember { Sfx(context) }
    // v1.4.6: banner video pembuka diputar SEKALI per proses.
    // v1.4.8 (perintah user 04:40 — banner dibuka lagi khusus
    // perilaku putar; dilunakkan 04:42): bendera ini sekarang
    // berarti SUDAH SELESAI DITONTON, bukan sekadar sudah mulai.
    // Bug v1.4.6/v1.4.7: bendera lama ter-set saat video MULAI,
    // jadi user yang pindah tab di tengah putaran tidak pernah
    // melihat video lagi. Aturan final: penanda ter-set oleh
    // (a) SATU putaran utuh sampai akhir (onCompleted), ATAU
    // (b) 2 kali putaran TERPUTUS (user pergi sebelum selesai)
    // — sesudah itu banner menyerah ke foto statis. Angka 2 =
    // angka FINAL dari user (04:42) atas frasanya "kalo ga di
    // tonton full berapa kali gitu boleh lah foto statis".
    // Putaran terputus di antaranya -> video mulai lagi dari
    // awal saat user kembali ke Beranda.
    var bannerVideoCompleted by remember { mutableStateOf(false) }
    var bannerVideoInterruptions by remember { mutableIntStateOf(0) }
    // v1.3.0: tema Material 3 penuh — mode tema (Sistem/Terang/Gelap)
    // dipilih user di Tentang dan disimpan di SharedPreferences.
    // v1.3.1 (spec user): bawaan = GELAP bila belum ada pilihan
    // tersimpan (AppNavLogic.themeModeFromStored); pilihan
    // eksplisit user tetap dihormati.
    val themePrefs = remember { context.getSharedPreferences("aio_prefs", Context.MODE_PRIVATE) }
    var themeMode by remember {
        mutableStateOf(AppNavLogic.themeModeFromStored(themePrefs.getString("theme_mode", null)))
    }
    val darkTheme = AppNavLogic.isDark(themeMode, isSystemInDarkTheme())
    // v1.3.0: destinasi + alat terbuka (arsitektur AppNavLogic).
    var destination by remember { mutableStateOf(AppNavLogic.Destination.BERANDA) }
    var openTool by remember { mutableStateOf<AppNavLogic.Tool?>(null) }
    // v1.4.10 (audit #2): busy Flasher diangkat ke rangka — kembali
    // saat busy mengirim sinyal batal kooperatif ke Flasher, BUKAN
    // menutup layarnya (koneksi USB tidak ditutup di bawah transfer).
    var flasherBusy by remember { mutableStateOf(false) }
    var flasherCancelSignal by remember { mutableIntStateOf(0) }
    var logExpanded by remember { mutableStateOf(false) }
    // v1.3.4: pendingSection (deep link pencarian) PENSIUN
    // bersama destinasi Cari — lihat AppNavLogic.

    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as UsbManager }
    val scope = rememberCoroutineScope()
    val logs = remember { mutableStateListOf<String>() }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    // v1.3.0 (audit C): addLog dulu meluncurkan SATU coroutine per
    // baris dari thread mana pun — urutan baris dari callback IO
    // tidak terjamin dan daftar snapshot dimutasi bersamaan tanpa
    // kunci. Sekarang: tulis langsung di bawah kunci (state snapshot
    // Compose aman ditulis dari thread mana pun), urutan = urutan
    // panggil. Log dibatasi 400 baris terakhir (v0.24).
    val logsLock = remember { Any() }
    fun addLog(message: String) {
        val line = "${timeFmt.format(Date())}  $message"
        synchronized(logsLock) {
            logs.add(line)
            while (logs.size > 400) logs.removeAt(0)
        }
    }

    // v1.3.5: baris PROGRES berkunci — pembaruan berikutnya dengan
    // kunci yang sama MENGGANTI baris sebelumnya di tempatnya,
    // bukan menumpuk baris baru (keluhan perangkat 29 Nov: badai
    // baris retry membanjiri panel sampai vonis tenggelam).
    // Indeks per kunci dirawat di bawah kunci yang sama dengan
    // addLog; pemangkasan 400 baris menggeser / membuangnya.
    val progressIndex = remember { HashMap<String, Int>() }
    fun addLogProgress(key: String, message: String) {
        val line = "${timeFmt.format(Date())}  $message"
        synchronized(logsLock) {
            val idx = progressIndex[key]
            if (idx != null && idx in logs.indices) {
                logs[idx] = line
            } else {
                logs.add(line)
                progressIndex[key] = logs.size - 1
            }
            while (logs.size > 400) {
                logs.removeAt(0)
                val iter = progressIndex.entries.iterator()
                while (iter.hasNext()) {
                    val e = iter.next()
                    if (e.value <= 0) iter.remove() else e.setValue(e.value - 1)
                }
            }
        }
    }

    // v1.0 (F): ekspor log sesi — flash-session.jsonl + log panel
    // digabung jadi satu file teks dengan identitas ter-mask
    // (LogMaskLogic), siap dibagikan saat minta bantuan di grup.
    val exportLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val sessionFile = File(context.filesDir, FlashSession.FILE_NAME)
                        val sessionText = if (sessionFile.exists()) sessionFile.readText() else null
                        val header = "AIO P661N — Ekspor Log Sesi\n" +
                            "Waktu ekspor: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n" +
                            "Identitas perangkat (IMEI/MEID/SOC ID) sudah di-mask otomatis."
                        val content = LogMaskLogic.buildExport(header, sessionText, logs.toList())
                        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                        true
                    } catch (e: Exception) {
                        addLog("Ekspor log gagal: ${e.message}")
                        false
                    }
                }
                if (ok) {
                    addLog("Log sesi diekspor (identitas ter-mask).")
                    sfx.success()
                } else {
                    sfx.error()
                }
            }
        }
    }

    // v1.3.4 (Prinsip AI — panel R2: P8 otomatis MATI sebagai
    // perilaku kejutan; selamat sebagai aksi MANUAL): bagikan isi
    // log yang SAMA dengan ekspor (ter-mask via LogMaskLogic —
    // bukan log mentah di memori) lewat share sheet sistem, hanya
    // bila user mengetuk "Bagikan" sendiri. Ini memotong langkah
    // alur nyatanya: ekspor -> buka pengelola file -> cari file
    // -> bagikan, menjadi: Bagikan -> pilih aplikasi.
    fun shareLog() {
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    val sessionFile = File(context.filesDir, FlashSession.FILE_NAME)
                    val sessionText = if (sessionFile.exists()) sessionFile.readText() else null
                    val header = "AIO P661N — Ekspor Log Sesi\n" +
                        "Waktu ekspor: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n" +
                        "Identitas perangkat (IMEI/MEID/SOC ID) sudah di-mask otomatis."
                    LogMaskLogic.buildExport(header, sessionText, logs.toList())
                } catch (e: Exception) {
                    null
                }
            }
            if (content != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Log AIO P661N Rescue")
                    putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan log"))
            } else {
                addLog("Bagikan log gagal: isi log tidak bisa disiapkan.")
                sfx.error()
            }
        }
    }

    var detected by remember { mutableStateOf<UsbDevice?>(null) }
    var detectedMode by remember { mutableStateOf(MtkDevices.Mode.UNKNOWN) }

    fun refreshDetected() {
        val known = usbManager.deviceList.values.firstOrNull { MtkDevices.isKnown(it) }
        detected = known
        detectedMode = known?.let { MtkDevices.classify(it) } ?: MtkDevices.Mode.UNKNOWN
    }

    // Penerima pasif: hanya mencatat perangkat MTK yang terpasang/lepas untuk
    // tab Status & Panduan. Sesi aktif (izin, burst, flash) diatur layar masing-masing.
    DisposableEffect(Unit) {
        val receiver = registerUsbReceiver(
            context,
            listOf(UsbManager.ACTION_USB_DEVICE_ATTACHED, UsbManager.ACTION_USB_DEVICE_DETACHED),
        ) { intent ->
            val device = extractDevice(intent)
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    device?.let { addLog("USB terhubung: ${MtkDevices.idString(it)} (${MtkDevices.classify(it)})") }
                    sfx.usbConnect() // v1.4.12: bunyi sambung USB (stream ALARM statis, debounce di Sfx)
                    refreshDetected()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    device?.let { addLog("USB terputus: ${MtkDevices.idString(it)}") }
                    sfx.usbDisconnect() // v1.4.12: bunyi lepas USB (stream ALARM statis, debounce di Sfx)
                    refreshDetected()
                }
            }
        }
        refreshDetected()
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Panel log sepenuhnya manual (permintaan user 24 Nov 2026):
    // tidak otomatis terbuka saat ada aktivitas, tidak otomatis tertutup.
    // User membuka/menutupnya sendiri dengan tap pada header LOG.

    AioP661NTheme(darkTheme = darkTheme) {
        // v1.3.1: tombol Back sistem mengikuti keputusan murni
        // AppNavLogic.backAction — meniru panah kembali TopAppBar
        // (alat -> Beranda) dan melipat lapisan penutup lebih dulu
        // (panel log). Di akar Beranda handler NONAKTIF sehingga
        // Back keluar aplikasi seperti biasa. (Bug v1.3.0: tanpa
        // handler ini Back keluar dari mana pun.)
        val backAction = AppNavLogic.backAction(destination, openTool != null, logExpanded)
        BackHandler(enabled = backAction != AppNavLogic.BackAction.EXIT) {
            when (backAction) {
                AppNavLogic.BackAction.COLLAPSE_LOG -> logExpanded = false
                AppNavLogic.BackAction.CLOSE_TOOL -> {
                    if (openTool == AppNavLogic.Tool.FLASHER && flasherBusy) {
                        flasherCancelSignal++
                        addLog("Operasi Flasher sedang berjalan — kembali diblokir; operasi dibatalkan kooperatif dulu. Tunggu sampai berhenti, lalu kembali lagi.")
                    } else {
                        openTool = null
                    }
                }
                AppNavLogic.BackAction.GO_BERANDA -> {
                    destination = AppNavLogic.Destination.BERANDA
                }
                AppNavLogic.BackAction.EXIT -> Unit
            }
        }
        // Scroll dipakai bareng semua destinasi; posisi direset tiap
        // ganti destinasi / buka-tutup alat.
        val scrollState = rememberScrollState()
        LaunchedEffect(destination, openTool) { scrollState.scrollTo(0) }
        // v1.3.0: header = TopAppBar Material 3 (judul mengikuti
        // konteks: nama destinasi, atau nama alat + tombol kembali
        // saat alat terbuka). Gradien melayang lama DIHAPUS — spec
        // Material 3 user melarang gradien.
        val topTitle = when {
            openTool != null -> openTool!!.title
            destination == AppNavLogic.Destination.BERANDA -> "AIO P661N Rescue"
            else -> "About"
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    // v1.4.9 (vonis user 3 Des 06:09 "font nya jelek" —
                    // khusus Force Fastboot): judul layar Force kembali
                    // ke bentuk v1.4.3 harfiah (fontWeight Bold di atas
                    // gaya ambient titleLarge TopAppBar). Destinasi &
                    // alat lain mempertahankan pemetaan v1.4.8.
                    title = {
                        if (openTool == AppNavLogic.Tool.FORCE) {
                            Text(topTitle, fontWeight = FontWeight.Bold)
                        } else {
                            Text(topTitle, style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    navigationIcon = {
                        if (openTool != null) {
                            IconButton(onClick = {
                                if (openTool == AppNavLogic.Tool.FLASHER && flasherBusy) {
                                    flasherCancelSignal++
                                    addLog("Operasi Flasher sedang berjalan — kembali diblokir; operasi dibatalkan kooperatif dulu. Tunggu sampai berhenti, lalu kembali lagi.")
                                } else {
                                    openTool = null
                                }
                            }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Kembali")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                // v1.4.7 (bug screenshot user 3 Des 03:26): bar
                // LOG melayang + nav bawah MENUTUPI konten Beranda
                // (baris "Device Info" kepotong di balik pill LOG)
                // karena daerah gulir membentang sampai dasar
                // layar, di bawah lapisan melayang — konten yang
                // lebih pendek dari layar tidak bisa digulir
                // menjauh. Obat struktural: daerah gulir DIBATASI
                // berhenti di atas strip melayang, bukan sekadar
                // padding bawah di dalam guliran. Tinggi strip =
                // pill LOG terlipat 48 dp + strip nav (padding
                // atas 8 + tombol 52 + padding bawah 18 = 78 dp)
                // = 126 dp. Di dalam daerah aman itu konten dapat
                // margin bawah 24 dp untuk napas di gulir mentok.
                // Berlaku untuk SEMUA layar (Force/Flasher/BROM/
                // Tentang berbagi rangka yang sama di sini).
                Column(
                    modifier = Modifier.fillMaxSize().padding(bottom = 126.dp).verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // v1.3.3: transisi destinasi = fade + naik tipis
                    // (24 px) — SATU keluarga gerak untuk ganti
                    // destinasi, membuka alat, dan jalur Back (kunci
                    // transisi tetap pasangan (destinasi, alat
                    // terbuka)). Masuk 240 ms melandai; keluar lebih
                    // singkat (160 ms) sambil bergeser naik 12 px —
                    // ada kedalaman, bukan crossfade datar. Yang
                    // bergerak hanya alpha + offset (transform).
                    AnimatedContent(
                        targetState = destination to openTool,
                        transitionSpec = {
                            (fadeIn(tween(250, easing = Anim.Ease)) +
                                slideInVertically(tween(250, easing = Anim.Ease)) { 24 }) togetherWith
                                (fadeOut(tween(150, easing = Anim.Ease)) +
                                    slideOutVertically(tween(150, easing = Anim.Ease)) { -12 })
                        },
                        label = "destinationContent",
                    ) { (dest, tool) ->
                        // PENTING: isi HARUS dibungkus Column sendiri
                        // (AnimatedContent menumpuk anak seperti Box;
                        // tanpa Column isi bertumpuk — bug v0.10).
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            when {
                                tool == AppNavLogic.Tool.FORCE -> ForceScreen(usbManager, scope, addLog = ::addLog, sfx = sfx,
                                    onOpenFlasher = {
                                        destination = AppNavLogic.Destination.BERANDA
                                        openTool = AppNavLogic.Tool.FLASHER
                                    })
                                tool == AppNavLogic.Tool.FLASHER -> FlasherScreen(
                                    usbManager, scope, addLog = ::addLog, sfx = sfx,
                                    detected = detected, detectedMode = detectedMode,
                                    onBusyChanged = { flasherBusy = it },
                                    cancelSignal = flasherCancelSignal,
                                )
                                tool == AppNavLogic.Tool.BROM -> BromScreen(
                                    usbManager, scope, panelLog = ::addLog, panelProgress = ::addLogProgress, sfx = sfx,
                                    onOpenFlasher = {
                                        destination = AppNavLogic.Destination.BERANDA
                                        openTool = AppNavLogic.Tool.FLASHER
                                    },
                                )
                                dest == AppNavLogic.Destination.BERANDA -> HomeScreen(
                                    detectedMode, detected, bannerRes,
                                    onOpenTool = { t -> openTool = t },
                                    bannerVideoCompleted = bannerVideoCompleted,
                                    onBannerVideoCompleted = { bannerVideoCompleted = true },
                                    onBannerVideoInterrupted = {
                                        bannerVideoInterruptions += 1
                                        if (bannerVideoInterruptions >= BANNER_VIDEO_MAX_INTERRUPTIONS) {
                                            bannerVideoCompleted = true
                                        }
                                    },
                                )
                                else -> AboutScreen(
                                    themeMode = themeMode,
                                    onThemeModeChange = { mode ->
                                        themeMode = mode
                                        themePrefs.edit().putString("theme_mode", mode.stored).apply()
                                    },
                                    onExportLog = {
                                        exportLogLauncher.launch(
                                            "aio-p661n-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.txt",
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                // Bar bawah melayang: log + tombol navigasi
                // berdiri sendiri (v1.3.2 — bukan pill bersama).
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LogPanel(
                        logs, logExpanded, onExpandedChange = { logExpanded = it }, sfx = sfx,
                        onShareLog = { shareLog() },
                        onExportLog = {
                            exportLogLauncher.launch(
                                "aio-p661n-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.txt",
                            )
                        },
                        // v1.1.1: Bersihkan juga mengosongkan berkas log
                        // BROM persisten (BromLogStore) — panel dan berkas
                        // tidak boleh bercerai isinya.
                        // v1.3.5: indeks baris progres ikut direset —
                        // panel yang dikosongkan tidak boleh menyisakan
                        // penunjuk progres ke baris yang sudah hilang.
                        onClearLog = {
                            synchronized(logsLock) { progressIndex.clear() }
                            BromLogStore.clear(context)
                        },
                    )
                    FloatingNav(destination, darkTheme) { selected ->
                        destination = selected
                        openTool = null
                    }
                }
            }
        }
    }
}

