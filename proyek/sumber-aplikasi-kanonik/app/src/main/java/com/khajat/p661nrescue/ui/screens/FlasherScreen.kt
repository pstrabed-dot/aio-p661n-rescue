// ui/screens/FlasherScreen.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.screens

import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.ACTION_USB_PERMISSION_ADB
import com.khajat.p661nrescue.ACTION_USB_PERMISSION_FLASH
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.data.ERASE_PARTITIONS
import com.khajat.p661nrescue.data.FLASH_PARTITIONS
import com.khajat.p661nrescue.data.FirmwareFile
import com.khajat.p661nrescue.data.FolderEntryWithUri
import com.khajat.p661nrescue.data.RecentFile
import com.khajat.p661nrescue.data.SLOTTED_PARTITIONS
import com.khajat.p661nrescue.data.formatSize
import com.khajat.p661nrescue.data.loadRecent
import com.khajat.p661nrescue.data.queryDisplayName
import com.khajat.p661nrescue.data.querySize
import com.khajat.p661nrescue.data.saveRecent
import com.khajat.p661nrescue.data.scanFirmwareFolder
import com.khajat.p661nrescue.data.scanFolderEntries
import com.khajat.p661nrescue.registerUsbReceiver
import com.khajat.p661nrescue.requestUsbPermission
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.ui.StatusBad
import com.khajat.p661nrescue.ui.StatusOk
import com.khajat.p661nrescue.ui.StatusWarn
import com.khajat.p661nrescue.ui.components.DangerCountdownButton
import com.khajat.p661nrescue.ui.components.EmptyState
import com.khajat.p661nrescue.ui.components.ExpandableSection
import com.khajat.p661nrescue.ui.components.GuardedCommandDialog
import com.khajat.p661nrescue.ui.components.InfoHint
import com.khajat.p661nrescue.ui.components.WizardStepChecklist
import com.khajat.p661nrescue.ui.statusBadText
import com.khajat.p661nrescue.ui.statusOkText
import com.khajat.p661nrescue.ui.statusWarnText
import com.khajat.p661nrescue.usb.AdbClient
import com.khajat.p661nrescue.usb.CommandGuardLogic
import com.khajat.p661nrescue.usb.FastbootClient
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.FolderEntry
import com.khajat.p661nrescue.usb.FullFlashMethod
import com.khajat.p661nrescue.usb.FullFlashMethods
import com.khajat.p661nrescue.usb.FullFlashStep
import com.khajat.p661nrescue.usb.FullFlashStepKind
import com.khajat.p661nrescue.usb.GROUP_SLOTTED_PARTITIONS
import com.khajat.p661nrescue.usb.GroupFolderScan
import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.ImageMagicLogic
import com.khajat.p661nrescue.usb.LockBlocker
import com.khajat.p661nrescue.usb.LockGateState
import com.khajat.p661nrescue.usb.MtkDevices
import com.khajat.p661nrescue.usb.PackageCheck
import com.khajat.p661nrescue.usb.PackageModelVerdict
import com.khajat.p661nrescue.usb.PreflightLogic
import com.khajat.p661nrescue.usb.SCATTER_DEFAULT_SLOTTED
import com.khajat.p661nrescue.usb.ScatterPlan
import com.khajat.p661nrescue.usb.ScatterStep
import com.khajat.p661nrescue.usb.Sfx
import com.khajat.p661nrescue.usb.SparseFlasher
import com.khajat.p661nrescue.usb.TargetCheckLogic
import com.khajat.p661nrescue.usb.buildScatterPlan
import com.khajat.p661nrescue.usb.classifyFirmwareFolder
import com.khajat.p661nrescue.usb.lockBlockers
import com.khajat.p661nrescue.usb.lockReady
import com.khajat.p661nrescue.usb.packageModelCheck
import com.khajat.p661nrescue.usb.parseScatter
import com.khajat.p661nrescue.usb.parseSparse
import com.khajat.p661nrescue.usb.peekIsSparse
import com.khajat.p661nrescue.usb.planFullFlash
import com.khajat.p661nrescue.usb.readSparseExpandedHead
import java.io.File
import java.io.InputStream
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FlashFileRow(
    headline: String,
    supporting: String,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    ListItem(
        headlineContent = {
            Text(
                headline,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = supportingColor,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FlasherScreen(
    usbManager: UsbManager,
    scope: CoroutineScope,
    addLog: (String) -> Unit,
    sfx: Sfx,
    detected: android.hardware.usb.UsbDevice? = null,
    detectedMode: MtkDevices.Mode = MtkDevices.Mode.UNKNOWN,
    // v1.4.10 (audit #2): laporan busy ke rangka + sinyal batal
    // kooperatif dari tombol kembali rangka.
    onBusyChanged: (Boolean) -> Unit = {},
    cancelSignal: Int = 0,
    // v1.3.1: deep link dari pencarian (id seksi tujuan).
) {
    val context = LocalContext.current
    var client by remember { mutableStateOf<FastbootClient?>(null) }
    var connection by remember { mutableStateOf<android.hardware.usb.UsbDeviceConnection?>(null) }
    // Nama bus USB perangkat yang sedang tersambung ("/dev/bus/usb/...").
    // Dipakai liveClient() untuk mendeteksi sesi basi: target keluar
    // fastboot / kabel lepas / enumerasi ulang sesudah connect.
    var connectedName by remember { mutableStateOf<String?>(null) }
    var vars by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    // v1.4.10 (audit #2): Job operasi Flasher + pembatalan kooperatif,
    // setara pola BROM launchBrom/cancelBromConnection (v1.3.5).
    // Operasi tulis/panjang diluncurkan lewat launchFlasher() supaya
    // ada pegangan Job. Tombol kembali saat busy TIDAK menutup layar
    // (DisposableEffect layar ini menutup koneksi USB — menutupnya di
    // bawah transfer hidup membuat hasil operasi tak tentu); rangka
    // mengirim sinyal batal lewat cancelSignal ke fungsi di bawah.
    var flasherJob by remember { mutableStateOf<Job?>(null) }
    fun launchFlasher(block: suspend CoroutineScope.() -> Unit) {
        flasherJob = scope.launch(block = block)
    }
    fun cancelFlasherOperation() {
        val job = flasherJob
        if (job == null || !job.isActive) return
        addLog("Pembatalan diminta — operasi Flasher dihentikan kooperatif: Job dibatalkan, koneksi TIDAK ditutup sebelum operasi benar-benar berhenti.")
        job.cancel()
        scope.launch {
            job.join()
            busy = false
            progress = null
            History.record(context, "Flasher", "Operasi dibatalkan pengguna saat busy (tombol kembali)", false)
            addLog("Operasi Flasher berhenti — aman untuk kembali / memutuskan koneksi sekarang.")
        }
    }
    LaunchedEffect(cancelSignal) {
        if (cancelSignal > 0) cancelFlasherOperation()
    }
    LaunchedEffect(busy) { onBusyChanged(busy) }
    // v1.4.10 (audit #7): layar ditahan menyala selama operasi busy
    // (flag window saja — tanpa wakelock, tanpa foreground service,
    // tanpa permission baru); flag lepas otomatis saat busy selesai.
    val flasherActivity = context as? android.app.Activity
    DisposableEffect(busy) {
        if (busy) flasherActivity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (busy) flasherActivity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    var partition by remember { mutableStateOf("vendor_boot") }
    var erasePartition by remember { mutableStateOf("userdata") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf("") }
    var pickedSize by remember { mutableStateOf(-1L) }
    var confirm by remember { mutableStateOf<String?>(null) } // "FLASH" / "ERASE"
    var pickError by remember { mutableStateOf<String?>(null) }
    // Cek ukuran sebelum flash (fitur 24 Nov 2026): ukuran partisi dari
    // getvar dibandingkan dengan ukuran file .img.
    var sizeError by remember { mutableStateOf<String?>(null) }
    var partSizeKnown by remember { mutableStateOf<Long?>(null) }
    // v1.4.3 (pre-flight, PreflightLogic): metadata file terpilih
    // (hash pendek + sparse/ekspansi) & ukuran partisi tujuan yang
    // dibaca segar untuk vonis pre-flight.
    var pickedHashShort by remember { mutableStateOf<String?>(null) }
    var pickedIsSparse by remember { mutableStateOf(false) }
    var pickedExpanded by remember { mutableStateOf<Long?>(null) }
    // v1.4.13: keluarga magic ISI file terpilih (peringatan isi
    // Flash Partition) — null selama kepala file belum selesai
    // dibaca; TIDAK pernah memblokir flash (peringatan saja).
    var pickedMagic by remember { mutableStateOf<ImageMagicLogic.Family?>(null) }
    var pfPartSize by remember { mutableStateOf<Long?>(null) }
    // File terakhir dipakai (fitur 24 Nov 2026).
    var recentImg by remember { mutableStateOf(loadRecent(context, "recent_img")) }
    // Pilihan slot di popup flash: "a" / "b" / "both".
    var flashSlot by remember { mutableStateOf("a") }
    // Hasil getvar has-slot:<partisi> dari perangkat ("yes"/"no"); kosong
    // berarti perangkat tidak menjawab — dipakai daftar cadangan dari fstab.
    var slotSupport by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var slotInfo by remember { mutableStateOf<String?>(null) }
    // Menu lipat Flasher (24 Nov 2026): satu dibuka, yang lain nutup.
    // "flash" terbuka pertama kali — itu fitur utamanya.
    var openSection by remember { mutableStateOf<String?>(null) }
    // v1.3.3: dump getvar mentah terlipat terpisah dari akordeon
    // seksi (detail teknis, bukan jalur utama).
    var varsOpen by remember { mutableStateOf(false) }
    // v1.3.4: mesin deep link pencarian (sectionRequesters +
    // LaunchedEffect requestedSection) PENSIUN bersama destinasi
    // Cari — seksi dibuka manual lewat judulnya.
    // Konsolidasi Full Flash (v0.30): tiga wizard full flash (Scatter,
    // Cara Grup, Upgrade Firmware) tinggal di satu seksi "Full Flash";
    // state ini metode yang sedang dipilih di kartu radio-nya. Bawaan
    // SCATTER (rekomendasi — ikut scatter paket, paling lengkap).
    var fullFlashMethod by remember { mutableStateOf(FullFlashMethods.DEFAULT) }
    // --- keadaan ADB sideload ---
    var adbClient by remember { mutableStateOf<AdbClient?>(null) }
    var adbConnection by remember { mutableStateOf<android.hardware.usb.UsbDeviceConnection?>(null) }
    // Reboot via ADB yang menunggu izin USB: (label, layanan, leaveAfter).
    var pendingAdbReboot by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var zipUri by remember { mutableStateOf<Uri?>(null) }
    var zipName by remember { mutableStateOf("") }
    var zipSize by remember { mutableStateOf(-1L) }
    var zipError by remember { mutableStateOf<String?>(null) }
    var recentZip by remember { mutableStateOf(loadRecent(context, "recent_zip")) }
    // Flash Full Firmware (24 Nov 2026): semua partisi stok dari folder.
    var firmwareFiles by remember { mutableStateOf<Map<String, FirmwareFile>>(emptyMap()) }
    var firmwareFolder by remember { mutableStateOf("") }
    // v1.0 (A): jalur lama "Flash Full Firmware" (v0.19) DIPENSIUNKAN —
    // toggle + runner-nya dihapus dari seksi Flash Partisi karena
    // tumpang tindih tanpa dry-run & tanpa sparse super khusus;
    // fungsinya tertutup Full Flash Scatter / Cara Grup. State
    // firmwareFiles/firmwareFolder DI ATAS tetap hidup karena dipakai
    // wizard Upgrade Firmware & catatan History metode lain. Entri
    // History lama berlabel "Flash Full Firmware" tetap terbaca —
    // format History memang teks bebas, tidak ada pemetaan label.
    // Up FW (v0.20): wizard upgrade firmware meniru metode TWRP grup
    // P661N (vbmeta disable -> firmware -> super -> format data).
    // Memakai folder firmware yang sama dengan Flash Full Firmware.
    var upFwStepStatus = remember { mutableStateListOf("Menunggu", "Menunggu", "Menunggu", "Menunggu") }
    var upFwProgress by remember { mutableStateOf<Float?>(null) }
    var upFwCurrent by remember { mutableStateOf<String?>(null) }
    var upFwConfirm by remember { mutableStateOf(false) }
    var upFwFormat by remember { mutableStateOf(false) }
    var upFwFormatConfirmed by remember { mutableStateOf(false) }
    var upFwFormatDialog by remember { mutableStateOf(false) }
    // Langkah yang menunggu sambungan ulang (sesudah reboot-fastboot
    // untuk masuk fastbootd): wizard berhenti sopan, user menekan
    // Hubungkan lagi lalu "Lanjutkan" — status langkah tidak hilang.
    var upFwResumeStep by remember { mutableStateOf(0) }
    // Full Flash FW + Lock BL "Cara Grup" (v0.22): hasil scan folder
    // diperluas (root + subfolder Global) dan klasifikasinya.
    var firmwareEntries by remember { mutableStateOf<List<FolderEntryWithUri>>(emptyList()) }
    var firmwareEntryUris by remember { mutableStateOf<Map<String, Uri>>(emptyMap()) }
    var groupScan by remember { mutableStateOf<GroupFolderScan?>(null) }
    var gfProgress by remember { mutableStateOf<Float?>(null) }
    var gfCurrent by remember { mutableStateOf<String?>(null) }
    var gfConfirm by remember { mutableStateOf(false) }
    // true hanya bila Full Flash (Cara Grup) SELESAI SUKSES di sesi
    // aplikasi ini — memenuhi gerbang 2 Lock BL secara otomatis.
    // Direset tiap folder firmware diganti; TIDAK direset saat putus/
    // sambung ulang, karena alur grup memang: flash -> reboot tes boot
    // -> masuk fastboot lagi -> lock.
    var gfDoneOk by remember { mutableStateOf(false) }
    // v0.27: true bila sesi Cara Grup yang selesai itu juga
    // mem-flash odm + odm_dlkm (paketnya memuat keduanya). Gerbang 2
    // Lock BL hanya lulus OTOMATIS bila ini juga true — prosedur
    // Rose mem-flash odm/odm_dlkm ke dua slot sebelum lock.
    var gfOdmComplete by remember { mutableStateOf(false) }
    // Langkah super yang tertunda karena target reboot ke fastbootd:
    // wizard berhenti sopan, user menyambung ulang lalu "Lanjutkan".
    var gfAwaitingSuper by remember { mutableStateOf(false) }
    var gfPendingSteps by remember { mutableStateOf<List<FullFlashStep>>(emptyList()) }
    var gfStepsDone by remember { mutableStateOf(0) }
    var gfStepsTotal by remember { mutableStateOf(0) }
    // Full Flash Scatter v0.25: teks scatter root &
    // Global dibaca saat folder dipilih; rencana kering (dry-run)
    // disusun logika murni ScatterLogic dari teks + peta file folder.
    var scRootScatterText by remember { mutableStateOf<String?>(null) }
    var scGlobalScatterText by remember { mutableStateOf<String?>(null) }
    var scPlan by remember { mutableStateOf<ScatterPlan?>(null) }
    // v1.0 (H): hasil pemeriksa kecocokan paket untuk dry-run.
    var scPackageCheck by remember { mutableStateOf<PackageCheck?>(null) }
    var scFormatData by remember { mutableStateOf(true) }
    var scIncludeTkv by remember { mutableStateOf(false) }
    var scIncludeTranfs by remember { mutableStateOf(false) }
    // v1.4.0 (F6): sakelar persist — bawaan mati (Persist Guard).
    var scIncludePersist by remember { mutableStateOf(false) }
    var scPlanDialog by remember { mutableStateOf(false) }
    var scRiskCheck by remember { mutableStateOf(false) }
    var scProgress by remember { mutableStateOf<Float?>(null) }
    var scCurrent by remember { mutableStateOf<String?>(null) }
    // Status per langkah rencana ("Menunggu"/"Berjalan"/"Selesai"/
    // "Gagal"/"Belum jalan"), indeks = ScatterStep.index.
    var scStepStatus = remember { mutableStateListOf<String>() }
    var scAwaitingSuper by remember { mutableStateOf(false) }
    var scPendingSteps by remember { mutableStateOf<List<ScatterStep>>(emptyList()) }
    var scStepsDone by remember { mutableStateOf(0) }
    var scStepsTotal by remember { mutableStateOf(0) }
    var scDoneOk by remember { mutableStateOf(false) }
    // --- keadaan Bootloader (UBL & Lock BL) ---
    var lockUnlocked by remember { mutableStateOf<String?>(null) } // getvar unlocked apa adanya
    var lockSlot by remember { mutableStateOf<String?>(null) }     // getvar current-slot apa adanya
    // v1.3.0 (audit B3): gerbang Lock BL kini TERIKAT IDENTITAS
    // perangkat. Dulu gfDoneOk/pernyataan/tes boot bertahan melewati
    // putus-sambung tanpa cek perangkat mana yang menyelesaikannya —
    // unit B bisa mewarisi gerbang unit A. Sekarang: kunci perangkat
    // yang tersambung dicatat saat connect(); gerbang 2/3 hanya
    // dihitung bila kunci pencatatnya == kunci perangkat yang
    // SEDANG tersambung (gagal-tutup bila beda / tidak diketahui).
    var connectedDeviceKey by remember { mutableStateOf<String?>(null) }
    var gfGateKey by remember { mutableStateOf<String?>(null) }
    var lockGateKey by remember { mutableStateOf<String?>(null) }
    var lockClaimFullFlash by remember { mutableStateOf(false) }   // pernyataan user, bukan verifikasi
    var lockBootTest by remember { mutableStateOf(false) }         // centang tes boot grup
    // Nilai gerbang EFEKTIF (v1.3.0 audit B3) — dihitung ulang tiap
    // komposisi dari kunci identitas; dipakai teks gerbang, pemilih
    // lockReady, dan catatan dialog Lock BL. (Dideklarasikan
    // sesudah semua state yang dibacanya.)
    val effGfDone = gfDoneOk && gfGateKey != null && gfGateKey == connectedDeviceKey
    val effGfOdm = effGfDone && gfOdmComplete
    val effClaim = lockClaimFullFlash && lockGateKey != null && lockGateKey == connectedDeviceKey
    val effBootTest = lockBootTest && lockGateKey != null && lockGateKey == connectedDeviceKey
    var lockConfirm by remember { mutableStateOf(false) }
    var lockSlotAConfirm by remember { mutableStateOf(false) }   // v1.2.1: set_active:a dari gerbang Lock BL kini lewat dialog CommandGuardLogic
    var ublOemCheck by remember { mutableStateOf(false) }          // checklist OEM unlock (pernyataan user)
    // v1.4.13: true sesudah UBL BERHASIL di sesi ini — memunculkan
    // tombol jembatan ke flash vbmeta disable (pola Lanjut Flash).
    var ublDone by remember { mutableStateOf(false) }
    var ublConfirm by remember { mutableStateOf(false) }
    var sideloadProgress by remember { mutableStateOf<Float?>(null) }
    var sideloadVerdict by remember { mutableStateOf<String?>(null) }
    // v1.4.3: fase install sesudah paket terkirim + persen dari
    // perangkat (bila teks statusnya menyertakan persen).
    var sideloadInstalling by remember { mutableStateOf(false) }
    var sideloadDevicePct by remember { mutableStateOf<Int?>(null) }
    var confirmSideload by remember { mutableStateOf(false) }
    // v0.27 (audit A2): set_active:a/b di menu Perintah tidak lagi
    // satu ketukan — "a"/"b" di sini berarti dialog konfirmasi untuk
    // slot itu sedang tampil.
    var setActiveConfirm by remember { mutableStateOf<String?>(null) }
    // v1.1.0: dialog penjelasan Matikan Daya saat target terhubung
    // sebagai fastboot (power-off lewat perintah tidak ada di mode
    // itu — lihat Perintah/Matikan Daya).
    var powerOffFastbootExplain by remember { mutableStateOf(false) }

    fun disconnect() {
        client?.close()
        connection?.close()
        client = null
        connection = null
        connectedName = null
        vars = emptyMap()
        // v1.3.0 (audit B3/B4): identitas + peta slot sesi ini gugur
        // bersama koneksinya — sesi berikutnya mulai bersih.
        connectedDeviceKey = null
        slotSupport = emptyMap()
    }

    // Ambil client HANYA bila sesinya masih hidup. Sebelumnya tombol
    // Perintah/Flash/Erase memakai client basi tanpa suara — target sudah
    // keluar fastboot / kabel lepas, perintah dikirim ke koneksi mati dan
    // cuma menghasilkan "GAGAL" tanpa penjelasan (insiden 24 Nov 07:47).
    fun liveClient(quiet: Boolean = false): FastbootClient? {
        val fb = client ?: run {
            if (!quiet) addLog("Belum terhubung ke fastboot — tekan 'Hubungkan ke Fastboot' dulu.")
            return null
        }
        val stillThere = connectedName != null && usbManager.deviceList.values.any {
            MtkDevices.classify(it) == MtkDevices.Mode.FASTBOOT &&
                it.deviceName == connectedName
        }
        if (!stillThere) {
            disconnect()
            if (!quiet) addLog("Perangkat sudah tidak terhubung (keluar fastboot / kabel lepas). Hubungkan ulang.")
            return null
        }
        return fb
    }

    fun connect() {
        // v1.3.0 (audit H5): connect saat sudah tersambung / sibuk
        // adalah no-op — dua sesi fastboot tidak boleh bertumpuk.
        if (client != null || busy) return
        val device = usbManager.deviceList.values.firstOrNull {
            MtkDevices.classify(it) == MtkDevices.Mode.FASTBOOT
        }
        if (device == null) {
            addLog("Flasher: tidak ada perangkat fastboot yang terhubung. Target masuk fastboot dulu (tab Force FB bisa membantu).")
            return
        }
        if (!usbManager.hasPermission(device)) {
            addLog("Flasher: meminta izin USB...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_FLASH)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("Flasher: gagal membuka koneksi fastboot.")
            sfx.error()
            return
        }
        val fb = FastbootClient(conn) { addLog(it) }
        if (fb.open(device)) {
            client = fb
            connection = conn
            connectedName = device.deviceName
            // v1.3.0 (audit B3): catat identitas perangkat sesi ini;
            // bacaan bootloader sesi sebelumnya TIDAK diwariskan.
            connectedDeviceKey = device.serialNumber ?: device.deviceName
            lockUnlocked = null
            lockSlot = null
            addLog("Flasher terhubung ke ${MtkDevices.idString(device)}.")
            sfx.success()
            scope.launch {
                val v = withContext(Dispatchers.IO) { fb.queryBasics() }
                // Tanyakan langsung ke perangkat partisi mana yang berslot —
                // jawaban has-slot perangkat yang berlaku, bukan tebakan.
                val support = withContext(Dispatchers.IO) {
                    FLASH_PARTITIONS.mapNotNull { p ->
                        fb.getVar("has-slot:$p")?.let { p to (it.trim().lowercase(Locale.US) == "yes") }
                    }.toMap()
                }
                // v1.3.0 (audit B4/B5): hasil async hanya dipasang
                // bila sesi ini MASIH sesi yang aktif (bukan sesi
                // lain yang sudah menggantikannya), dan peta slot
                // dipasang UTUH — perangkat yang tidak menjawab
                // has-slot tidak lagi mewarisi peta perangkat lama.
                if (client == fb) {
                    vars = v
                    slotSupport = support
                }
            }
        } else {
            conn.close()
            addLog("Flasher: interface fastboot tidak bisa dibuka.")
            sfx.error()
        }
    }

    /** File catatan sesi flash tahan-proses (v0.27, FlashSession). */
    fun fsFile(): File = File(context.filesDir, FlashSession.FILE_NAME)

    /**
     * Verifikasi identitas target (v0.27, perbaikan audit A4):
     * membaca getvar product SEKALI di awal sesi flash.
     * Keputusan (disengaja, sesuai TargetCheckLogic):
     *  - product terbaca & BUKAN P661N -> sesi DIBATALKAN sebelum
     *    apa pun ditulis (mengembalikan false).
     *  - product terbaca & P661N -> lanjut.
     *  - product TIDAK terbaca/kosong -> lanjut, tetapi dicatat di
     *    log sebagai tidak terverifikasi — TIDAK diblokir total,
     *    karena perilaku fastboot MTK tidak seragam: sebagian build
     *    tidak menjawab getvar product sama sekali, dan memblokir
     *    total akan mengunci perangkat yang sah.
     */
    suspend fun verifyTargetOrAbort(fb: FastbootClient): Boolean {
        val product = withContext(Dispatchers.IO) { fb.getVar("product") }
        addLog(TargetCheckLogic.productLogLine(product))
        return when (TargetCheckLogic.productVerdict(product)) {
            TargetCheckLogic.Verdict.MISMATCH -> {
                sfx.error()
                false
            }
            else -> true
        }
    }

    /**
     * Kirim satu super RAW dengan dua cek ukuran — fungsi BERSAMA
     * ketiga wizard + jalur manual (v0.27, perbaikan audit C3):
     * sebelumnya cabang raw ini tertulis tiga kali; sekarang satu.
     * Sparse tetap lewat SparseFlasher (juga satu kelas bersama).
     * Mengembalikan true hanya bila perangkat menjawab OKAY.
     */
    suspend fun flashRawSuperChecked(
        fb: FastbootClient,
        target: String,
        size: Long,
        openStream: () -> InputStream?,
        onSent: (Long) -> Unit = {},
    ): Boolean {
        val maxDl = withContext(Dispatchers.IO) { fb.maxDownloadSize() }
        if (maxDl != null && size > maxDl) {
            addLog("DIBATALKAN: super RAW ${formatSize(size)} melebihi max-download-size (${formatSize(maxDl)}). Tidak dikirim paksa.")
            return false
        }
        // v1.4.10 (audit #3): parse ukuran partisi lewat
        // PreflightLogic.parsePartitionSize (desimal + hex 0x..),
        // sama seperti jalur flash manual — bukan toLongOrNull polos.
        val partSize = withContext(Dispatchers.IO) { PreflightLogic.parsePartitionSize(fb.getVar("partition-size:$target")) }
        if (partSize != null && partSize > 0 && size > partSize) {
            addLog("DIBATALKAN: super (${formatSize(size)}) lebih besar dari partisi $target (${formatSize(partSize)}).")
            return false
        }
        return withContext(Dispatchers.IO) { fb.flash(target, size, openStream, onSent) }
    }

    /**
     * Flash super dari jalur Flash Partisi MANUAL (v0.27, perbaikan
     * audit #5): sebelumnya "super" manual memakai flash() biasa,
     * sehingga sparse besar gagal tanpa penjelasan. Sekarang pola
     * yang sama dengan wizard: pastikan fastbootd dulu (berhenti
     * sopan bila target baru reboot — user menyambung ulang lalu
     * mengulang flash super), sparse lewat SparseFlasher, raw lewat
     * flashRawSuperChecked.
     */
    suspend fun flashSuperFromUri(fb: FastbootClient, uri: Uri, size: Long, onPct: (Float) -> Unit): Boolean {
        val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
        if (userspace != "yes") {
            addLog("Super: perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
            val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
            if (rebootOk) {
                addLog("Super: target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu ulangi flash super — file TIDAK dikirim sekarang.")
                return false
            }
            addLog("Super: reboot-fastboot ditolak/gagal — mencoba kirim di mode fastboot sekarang (apa adanya).")
        }
        val isSparse = withContext(Dispatchers.IO) {
            peekIsSparse { context.contentResolver.openInputStream(uri) }
        }
        return if (isSparse) {
            val flasher = SparseFlasher(fb) { addLog(it) }
            val ok = withContext(Dispatchers.IO) {
                flasher.flashSparse("super", { context.contentResolver.openInputStream(uri) }) { sent, total ->
                    if (total > 0) onPct(sent.toFloat() / total)
                }
            }
            addLog(if (ok) "FLASH BERHASIL: super (sparse, semua potongan)" else "FLASH GAGAL: super (sparse)")
            ok
        } else {
            val ok = flashRawSuperChecked(fb, "super", size, { context.contentResolver.openInputStream(uri) }) { sent ->
                if (size > 0) onPct(sent.toFloat() / size)
            }
            addLog(if (ok) "FLASH BERHASIL: super (raw)" else "FLASH GAGAL: super (raw)")
            ok
        }
    }

    fun adbDisconnect() {
        adbClient?.close()
        adbConnection?.close()
        adbClient = null
        adbConnection = null
    }

    fun adbConnect() {
        val device = usbManager.deviceList.values.firstOrNull { AdbClient.hasAdbInterface(it) }
        if (device == null) {
            addLog("Sideload: tidak ada perangkat ADB yang terhubung. Target harus sudah masuk recovery, menu 'Apply update from ADB'.")
            return
        }
        if (!usbManager.hasPermission(device)) {
            addLog("Sideload: meminta izin USB...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_ADB)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("Sideload: gagal membuka koneksi ADB.")
            return
        }
        val adb = AdbClient(conn, { addLog(it) }, context)
        if (!adb.open(device)) {
            conn.close()
            return
        }
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { adb.connect() }
            busy = false
            if (ok) {
                adbClient = adb
                adbConnection = conn
                addLog("Sideload: siap. Pilih file .zip lalu kirim.")
                sfx.success()
            } else {
                adb.close()
                conn.close()
            }
        }
    }

    /**
     * Reboot target yang masih menyala normal lewat ADB. Syarat di target:
     * USB debugging aktif (Opsi developer) dan host ini sudah diizinkan
     * (dialog RSA di layar target). Tanpa itu, gagalnya dilaporkan apa adanya.
     */
    fun adbReboot(label: String, service: String, leaveAfter: Boolean) {
        val device = usbManager.deviceList.values.firstOrNull { AdbClient.hasAdbInterface(it) }
        if (device == null) {
            addLog("$label: tidak ada perangkat ADB yang terhubung. Aktifkan USB debugging di target, atau masuk fastboot manual (Vol Down + Power).")
            sfx.error()
            return
        }
        if (!usbManager.hasPermission(device)) {
            pendingAdbReboot = Triple(label, service, leaveAfter)
            addLog("$label: meminta izin USB...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_ADB)
            return
        }
        busy = true
        scope.launch {
            val conn = withContext(Dispatchers.IO) { usbManager.openDevice(device) }
            if (conn == null) {
                addLog("$label: gagal membuka koneksi ADB.")
                sfx.error()
                busy = false
                return@launch
            }
            val adb = AdbClient(conn, { addLog(it) }, context)
            val ok = withContext(Dispatchers.IO) {
                if (!adb.open(device)) {
                    false
                } else if (!adb.connect("Perangkat meminta izin debugging ADB (AUTH). Cek layar target dan izinkan perangkat ini, lalu tekan tombol lagi.")) {
                    adb.close()
                    false
                } else {
                    adb.reboot(service)
                }
            }
            adb.close()
            conn.close()
            addLog(if (ok) "$label: OK (via ADB)." else "$label: GAGAL (via ADB).")
            if (ok) sfx.success() else sfx.error()
            History.record(context, label, service, ok)
            if (ok && leaveAfter) disconnect()
            busy = false
        }
    }

    DisposableEffect(Unit) {
        val receiver = registerUsbReceiver(context, listOf(ACTION_USB_PERMISSION_FLASH)) { intent ->
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                addLog("Flasher: izin USB diberikan.")
                connect()
            } else {
                addLog("Flasher: izin USB ditolak.")
            }
        }
        val adbReceiver = registerUsbReceiver(context, listOf(ACTION_USB_PERMISSION_ADB)) { intent ->
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                val pending = pendingAdbReboot
                if (pending != null) {
                    pendingAdbReboot = null
                    addLog("Izin USB diberikan.")
                    adbReboot(pending.first, pending.second, pending.third)
                } else {
                    addLog("Sideload: izin USB diberikan.")
                    adbConnect()
                }
            } else {
                pendingAdbReboot = null
                addLog("Izin USB ditolak.")
            }
        }
        onDispose {
            context.unregisterReceiver(receiver)
            context.unregisterReceiver(adbReceiver)
            client?.close()
            connection?.close()
            adbClient?.close()
            adbConnection?.close()
        }
    }

    // Hubungkan OTOMATIS begitu perangkat fastboot terdeteksi (permintaan
    // user 24 Nov 2026): tidak perlu tap "Hubungkan ke Fastboot" manual.
    // Sekali per perangkat: kalau gagal atau izin ditolak, tidak diulang
    // terus-menerus — tombol manual tetap ada sebagai jalan keluar.
    // Putuskan manual dihormati: selama perangkat yang sama masih
    // tercolok, tidak disambung ulang sendiri.
    var autoTriedFor by remember { mutableStateOf<String?>(null) }
    // v1.3.0 (audit H1): busy ikut jadi kunci — dulu jendela
    // auto-connect bisa terlewat permanen bila perangkat terdeteksi
    // tepat saat busy (effect tidak jalan lagi sesudah busy lepas).
    LaunchedEffect(detected, detectedMode, client, busy) {
        val dev = detected
        if (dev == null) {
            autoTriedFor = null
        } else if (client == null && !busy && detectedMode == MtkDevices.Mode.FASTBOOT &&
            autoTriedFor != dev.deviceName
        ) {
            autoTriedFor = dev.deviceName
            connect()
        }
    }

    // v1.4.3: hitung hash pendek + deteksi sparse/ekspansi file
    // terpilih di latar (untuk kartu file & pre-flight).
    fun computePickedMeta(uri: Uri) {
        pickedHashShort = null
        pickedIsSparse = false
        pickedExpanded = null
        pickedMagic = null
        scope.launch {
            val hash = withContext(Dispatchers.IO) {
                try {
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            digest.update(buf, 0, n)
                        }
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                } catch (_: Exception) {
                    null
                }
            }
            val sparse = withContext(Dispatchers.IO) {
                peekIsSparse { context.contentResolver.openInputStream(uri) }
            }
            val expanded = if (sparse) {
                withContext(Dispatchers.IO) {
                    parseSparse { context.contentResolver.openInputStream(uri) }?.expandedSize
                }
            } else {
                null
            }
            // v1.4.13: kepala file untuk peringatan ISI — raw
            // dibaca langsung; sparse dibaca dari HASIL EKSPANSI
            // (dua lapis: magic bungkus tidak pernah jadi vonis).
            val magic = withContext(Dispatchers.IO) {
                try {
                    val head = if (sparse) {
                        readSparseExpandedHead(
                            { context.contentResolver.openInputStream(uri) },
                            ImageMagicLogic.HEAD_BYTES,
                        )
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val buf = ByteArray(ImageMagicLogic.HEAD_BYTES)
                            var got = 0
                            while (got < buf.size) {
                                val n = input.read(buf, got, buf.size - got)
                                if (n < 0) break
                                got += n
                            }
                            buf.copyOf(got)
                        }
                    }
                    head?.let { ImageMagicLogic.detect(it, sparse) }
                } catch (_: Exception) {
                    null
                }
            }
            if (pickedUri == uri) {
                pickedHashShort = hash?.let { PreflightLogic.shortHash(it) }
                pickedIsSparse = sparse
                pickedExpanded = expanded
                pickedMagic = magic
                if (sparse) addLog("File sparse terdeteksi (ekspansi ${expanded?.let { formatSize(it) } ?: "?"}). Pre-flight memakai ukuran ekspansi.")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            // Penegakan aturan user: flasher partisi KHUSUS file .img.
            // File lain ditolak di sini, sebelum sempat menyentuh perangkat.
            if (!name.lowercase(Locale.US).endsWith(".img")) {
                pickError = "Ditolak: \"$name\" bukan file .img. Flasher partisi hanya menerima image .img."
                pickedUri = null
                pickedName = ""
                pickedSize = -1L
                addLog("File ditolak (bukan .img): $name")
            } else {
                pickError = null
                sizeError = null
                pickedUri = uri
                pickedName = name
                pickedSize = querySize(context, uri)
                computePickedMeta(uri)
                saveRecent(context, "recent_img", uri, name, pickedSize)
                recentImg = RecentFile(uri, name, pickedSize)
                addLog("File dipilih: $pickedName (${formatSize(pickedSize)})")
            }
        }
    }

    // v1.4.3: ukuran partisi tujuan dibaca segar tiap koneksi /
    // partisi / file berubah — bahan vonis PreflightLogic.
    LaunchedEffect(client, partition, pickedUri) {
        pfPartSize = null
        val fb = client
        if (fb != null && pickedUri != null) {
            pfPartSize = PreflightLogic.parsePartitionSize(
                withContext(Dispatchers.IO) { fb.getVar("partition-size:$partition") },
            )
        }
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            // Sideload hanya bermakna untuk paket .zip bertanda tangan.
            if (!name.lowercase(Locale.US).endsWith(".zip")) {
                zipError = "Ditolak: \"$name\" bukan file .zip. Sideload hanya menerima paket pembaruan .zip."
                zipUri = null
                zipName = ""
                zipSize = -1L
                addLog("File sideload ditolak (bukan .zip): $name")
            } else {
                zipError = null
                zipUri = uri
                zipName = name
                zipSize = querySize(context, uri)
                saveRecent(context, "recent_zip", uri, name, zipSize)
                recentZip = RecentFile(uri, name, zipSize)
                addLog("File sideload dipilih: $zipName (${formatSize(zipSize)})")
            }
        }
    }

    /** Menyusun ulang rencana scatter dari teks scatter + peta file
     *  folder + sakelar UI + jawaban has-slot perangkat yang sudah
     *  diketahui. Dipanggil saat folder diganti, sakelar diubah, dan
     *  sesudah pemeriksaan slot dari perangkat. Dideklarasikan sebelum
     *  folderPicker karena callback picker memanggilnya. */
    fun rebuildScatterPlan() {
        val rootText = scRootScatterText
        if (rootText == null) {
            scPlan = null
            scPackageCheck = null
            return
        }
        // v1.0 (H): periksa petunjuk model yang benar-benar terbaca
        // dari paket (teks scatter + nama file) untuk dry-run.
        scPackageCheck = packageModelCheck(rootText, firmwareEntries.map { it.name })
        val all = firmwareEntries.map { FolderEntry(it.relPath, it.name, it.size) }
        val rootFiles = all.filter { !it.relPath.contains('/') }
            .associateBy { it.name.lowercase(Locale.US) }
        val globalFiles = all.filter { it.relPath.startsWith("Global/") }
            .associateBy { it.name.lowercase(Locale.US) }
        val slotted = SCATTER_DEFAULT_SLOTTED +
            slotSupport.filterValues { it }.keys.map { it.lowercase(Locale.US) }
        scPlan = buildScatterPlan(
            parseScatter(rootText),
            scGlobalScatterText?.let { parseScatter(it) },
            rootFiles, globalFiles, slotted,
            scIncludeTkv, scIncludeTranfs, scFormatData,
            includePersist = scIncludePersist,
        )
        // v1.3.0 (audit B6): reset status jalan HANYA bila tidak ada
        // wizard yang sedang berhenti sopan menunggu fastbootd —
        // dulu menyusun ulang rencana di tengah jeda menghapus
        // langkah tertunda + tombol Lanjutkan-nya.
        if (!busy && !scAwaitingSuper) {
            scStepStatus.clear()
            scDoneOk = false
            scAwaitingSuper = false
            scPendingSteps = emptyList()
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            firmwareFolder = Uri.decode(uri.lastPathSegment ?: "").substringAfter(":", uri.toString())
            firmwareFiles = scanFirmwareFolder(context, uri)
            addLog("Folder firmware dipilih: $firmwareFolder (${firmwareFiles.size} dari 10 file partisi ditemukan).")
            // Scan Cara Grup (v0.22): root + subfolder Global, lalu
            // diklasifikasikan logika murni. Folder baru = full flash
            // sesi ini gugur (gerbang Lock BL harus dari folder ini).
            val entries = scanFolderEntries(context, uri)
            firmwareEntries = entries
            firmwareEntryUris = entries.associate { it.relPath to it.uri }
            val scan = classifyFirmwareFolder(entries.map { FolderEntry(it.relPath, it.name, it.size) })
            groupScan = scan
            gfDoneOk = false
            gfOdmComplete = false
            gfAwaitingSuper = false
            gfPendingSteps = emptyList()
            gfProgress = null
            gfCurrent = null
            // v0.30: folder di seksi Full Flash dipakai bersama tiga
            // metode — ganti folder mereset status ketiganya. Status
            // Upgrade Firmware sebelumnya tidak direset di sini (tiap
            // wizard dulu seolah punya folder sendiri); sekarang
            // disamakan: langkah kembali "Menunggu", titik lanjut
            // fastbootd dibatalkan, progress dibersihkan. Status
            // Scatter direset rebuildScatterPlan() di akhir callback.
            for (i in upFwStepStatus.indices) upFwStepStatus[i] = "Menunggu"
            upFwProgress = null
            upFwCurrent = null
            upFwResumeStep = 0
            upFwConfirm = false
            scProgress = null
            scCurrent = null
            addLog(
                "Lock BL Prep: ${scan.slotted.size}/${GROUP_SLOTTED_PARTITIONS.size} partisi berslot ditemukan" +
                    (if (scan.missingOdm.isNotEmpty()) " (tanpa ${scan.missingOdm.joinToString(" & ")})" else "") +
                    ", super luar=${if (scan.superOuter != null) "ada" else "tidak ada"}, " +
                    "super dalam Global=${if (scan.superInner != null) "ada" else "tidak ada"}."
            )
            if (scan.skipped.isNotEmpty()) {
                addLog("Dilewati sesuai cara grup (tidak di-flash): ${scan.skipped.joinToString(", ") { it.relPath }}")
            }
            // Full Flash Scatter (v0.25): cari scatter di root (utama)
            // dan di subfolder Global (tahap kedua), baca teksnya
            // sekarang — rencana kering disusun dari teks + peta file.
            fun readDocText(e: FolderEntryWithUri?): String? = e?.let {
                try {
                    context.contentResolver.openInputStream(it.uri)?.use { s ->
                        s.readBytes().toString(Charsets.UTF_8)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            val rootScatterEntry = entries.firstOrNull {
                !it.relPath.contains('/') && it.name.lowercase(Locale.US).contains("scatter") &&
                    it.name.lowercase(Locale.US).endsWith(".txt")
            }
            val globalScatterEntry = entries.firstOrNull {
                it.relPath.startsWith("Global/") && it.name.lowercase(Locale.US).contains("scatter") &&
                    it.name.lowercase(Locale.US).endsWith(".txt")
            }
            scRootScatterText = readDocText(rootScatterEntry)
            scGlobalScatterText = readDocText(globalScatterEntry)
            if (rootScatterEntry != null) {
                addLog(
                    "Scatter: root=${rootScatterEntry.name}${if (scRootScatterText != null) "" else " (GAGAL dibaca)"}, " +
                        "Global=${globalScatterEntry?.name ?: "tidak ada"}."
                )
            } else {
                addLog("Scatter: tidak ada file scatter di root folder ini — fitur Full Flash Scatter tidak bisa dipakai untuk folder ini.")
            }
            rebuildScatterPlan()
        }
    }

    fun runFastbootCommand(label: String, command: String, leaveAfter: Boolean = false) {
        val fb = liveClient(quiet = true)
        if (fb != null) {
            busy = true
            launchFlasher {
                val ok = withContext(Dispatchers.IO) { fb.simpleCommand(command) }
                addLog(if (ok) "$label: OK (via fastboot)." else "$label: GAGAL.")
                if (ok) sfx.success() else sfx.error()
                History.record(context, label, command, ok)
                if (ok && leaveAfter) disconnect()
                busy = false
            }
            return
        }
        // Target belum di fastboot: tiga perintah reboot boleh lewat ADB
        // (HP masih menyala normal + USB debugging aktif). Perintah lain
        // (cek/set slot) memang hanya ada di fastboot — tetap ditolak jujur.
        when (command) {
            "reboot" -> adbReboot(label, "reboot", leaveAfter)
            "reboot-bootloader" -> adbReboot(label, "reboot:bootloader", leaveAfter)
            "reboot-recovery" -> adbReboot(label, "reboot:recovery", leaveAfter)
            else -> addLog("Belum terhubung ke fastboot — tekan 'Hubungkan ke Fastboot' dulu.")
        }
    }

    fun checkSlot() {
        val fb = liveClient() ?: return
        busy = true
        scope.launch {
            val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
            slotInfo = slot?.let { "Slot aktif sekarang: ${it.uppercase(Locale.US)}" }
                ?: "Slot aktif tidak terbaca (perangkat menjawab FAIL)."
            addLog(slotInfo ?: "")
            // v1.3.0 (audit H3): peta vars ikut disegarkan — wizard
            // yang membaca vars["current-slot"] tidak lagi memakai
            // nilai basi dari sebelum set_active.
            if (slot != null) vars = vars + ("current-slot" to slot)
            if (slot != null) sfx.success() else sfx.error()
            busy = false
        }
    }

    // ------------------------------------------------------------------
    // Up FW (v0.20): menjalankan wizard upgrade firmware dari langkah
    // [fromStep] (1..4). Berhenti total pada kegagalan pertama.
    // Mengembalikan lewat state; langkah 3 bisa berhenti sopan
    // (PAUSED) menunggu sambungan ulang sesudah reboot ke fastbootd.
    // BELUM PERNAH DIUJI DI HP — terutama langkah super (sparse).
    // ------------------------------------------------------------------
    fun startUpFw(fromStep: Int) {
        val fb = liveClient() ?: return
        if (fromStep <= 1) {
            for (i in upFwStepStatus.indices) upFwStepStatus[i] = "Menunggu"
            upFwResumeStep = 0
            // Catatan sesi tahan-proses (v0.27): sesi baru dimulai.
            FlashSession.start(fsFile(), "Up FW")
        }
        busy = true
        upFwProgress = 0f
        launchFlasher {
            // Verifikasi identitas target dulu (v0.27) — sebelum tulis apa pun.
            if (!verifyTargetOrAbort(fb)) {
                upFwProgress = null
                busy = false
                return@launchFlasher
            }
            // v1.3.0 (audit H3): slot dibaca SEGAR di awal wizard —
            // vars["current-slot"] bisa basi sesudah set_active
            // manual di sesi yang sama, dan target flash _a/_b
            // tidak boleh diputuskan dari bacaan basi.
            val slotFresh = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
            if (slotFresh != null) vars = vars + ("current-slot" to slotFresh)
            val slotNow = slotFresh ?: vars["current-slot"] ?: "a"
            fun targetsFor(partition: String): List<String> {
                val slotted = slotSupport[partition] ?: (partition in SLOTTED_PARTITIONS)
                return if (slotted) listOf("${partition}_$slotNow") else listOf(partition)
            }
            suspend fun sizeBlocked(base: String, size: Long): Boolean {
                // v1.4.10 (audit #3): parse hex-aware (PreflightLogic).
                val partSize = withContext(Dispatchers.IO) { PreflightLogic.parsePartitionSize(fb.getVar("partition-size:$base")) }
                if (partSize != null && partSize > 0 && size > partSize) {
                    addLog("DIBATALKAN: file ${formatSize(size)} lebih besar dari partisi $base (${formatSize(partSize)}).")
                    return true
                }
                if (partSize == null) addLog("Ukuran partisi $base tidak terbaca — lanjut tanpa cek ukuran untuk partisi ini.")
                return false
            }
            var allOk = true
            var paused = false

            // ---- Langkah 1: vbmeta disable ----
            if (fromStep <= 1) {
                upFwStepStatus[0] = "Berjalan"
                upFwCurrent = "Langkah 1/4: flash vbmeta (disable verity)..."
                addLog("UP FW langkah 1: vbmeta dengan verity+verification dinonaktifkan.")
                val vbmetaParts = listOf("vbmeta", "vbmeta_system", "vbmeta_vendor")
                    .filter { firmwareFiles.containsKey(it) }
                if (vbmetaParts.isEmpty()) {
                    addLog("BERHENTI: tidak ada vbmeta.img / vbmeta_system.img / vbmeta_vendor.img di folder firmware.")
                    upFwStepStatus[0] = "Gagal"
                    allOk = false
                } else {
                    for (part in vbmetaParts) {
                        if (!allOk) break
                        val file = firmwareFiles.getValue(part)
                        if (sizeBlocked(part, file.size)) { allOk = false; break }
                        for (target in targetsFor(part)) {
                            var lastPct = -1
                            val ok = withContext(Dispatchers.IO) {
                                fb.flashVbmetaDisable(target, file.size, { context.contentResolver.openInputStream(file.uri) }) { sent ->
                                    val pct = if (file.size > 0) (sent * 100 / file.size).toInt() else 0
                                    if (pct != lastPct) { lastPct = pct; upFwProgress = pct / 100f / 4f }
                                }
                            }
                            addLog(if (ok) "FLASH BERHASIL: $target ← ${file.name} (disable)" else "FLASH GAGAL: $target")
                            if (!ok) { allOk = false; break }
                        }
                    }
                    upFwStepStatus[0] = if (allOk) "Selesai" else "Gagal"
                }
                History.record(context, "Up FW langkah 1 vbmeta disable", vbmetaParts.joinToString(","), allOk)
                FlashSession.step(fsFile(), "Langkah 1 vbmeta disable", vbmetaParts.joinToString(","), allOk)
            }

            // ---- Langkah 2: partisi firmware lain ----
            if (allOk && fromStep <= 2) {
                upFwStepStatus[1] = "Berjalan"
                upFwCurrent = "Langkah 2/4: flash partisi firmware..."
                addLog("UP FW langkah 2: partisi firmware (preloader TIDAK pernah di-flash lewat jalur ini).")
                val fwParts = listOf("lk", "logo", "dtbo", "boot", "vendor_boot", "vendor")
                    .filter { firmwareFiles.containsKey(it) }
                if (fwParts.isEmpty()) {
                    addLog("Langkah 2 dilewati: tidak ada file partisi firmware lain di folder.")
                    upFwStepStatus[1] = "Dilewati"
                } else {
                    for (part in fwParts) {
                        if (!allOk) break
                        val file = firmwareFiles.getValue(part)
                        if (sizeBlocked(part, file.size)) { allOk = false; break }
                        for (target in targetsFor(part)) {
                            var lastPct = -1
                            val ok = withContext(Dispatchers.IO) {
                                fb.flash(target, file.size, { context.contentResolver.openInputStream(file.uri) }) { sent ->
                                    val pct = if (file.size > 0) (sent * 100 / file.size).toInt() else 0
                                    if (pct != lastPct) { lastPct = pct; upFwProgress = (1f + pct / 100f) / 4f }
                                }
                            }
                            addLog(if (ok) "FLASH BERHASIL: $target ← ${file.name}" else "FLASH GAGAL: $target")
                            if (!ok) { allOk = false; break }
                        }
                    }
                    upFwStepStatus[1] = if (allOk) "Selesai" else "Gagal"
                }
                History.record(context, "Up FW langkah 2 firmware", fwParts.joinToString(","), allOk)
                FlashSession.step(fsFile(), "Langkah 2 firmware", fwParts.joinToString(","), allOk)
            }

            // ---- Langkah 3: super (sparse) ----
            if (allOk && fromStep <= 3) {
                upFwStepStatus[2] = "Berjalan"
                upFwCurrent = "Langkah 3/4: flash super.img..."
                addLog("UP FW langkah 3: super.img — BELUM PERNAH DIUJI DI HP, ini langkah paling berisiko.")
                // Temuan grup (v0.22): paket stok punya super luar &
                // dalam Global; untuk target V612 super DALAM Global
                // adalah yang benar. Bila folder punya Global/super.img,
                // pakai itu; selain itu perilaku lama (super root).
                val innerSuper = groupScan?.superInner
                val innerUri = innerSuper?.let { firmwareEntryUris[it.relPath] }
                val superFile = if (innerSuper != null && innerUri != null) {
                    addLog("UP FW langkah 3: memakai super DALAM folder Global (${innerSuper.relPath}) — menurut grup, super dalam Global-lah super V612 yang benar. Super luar tidak dipakai di wizard ini.")
                    FirmwareFile("super", innerSuper.relPath, innerUri, innerSuper.size)
                } else {
                    firmwareFiles["super"]
                }
                if (superFile == null) {
                    addLog("BERHENTI: super.img tidak ditemukan di folder firmware — Up FW tidak lengkap, format data TIDAK dijalankan.")
                    upFwStepStatus[2] = "Gagal"
                    allOk = false
                } else {
                    // super sebaiknya ditulis dari fastbootd (userspace).
                    val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
                    if (userspace != "yes") {
                        addLog("Perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
                        val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                        if (rebootOk) {
                            upFwStepStatus[2] = "Menunggu sambungan ulang"
                            upFwResumeStep = 3
                            paused = true
                            addLog("Target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu 'Lanjutkan dari Langkah 3'.")
                            History.record(context, "Up FW langkah 3 super", "reboot-fastboot, menunggu sambung ulang", false)
                            FlashSession.step(fsFile(), "Langkah 3 super", "menunggu sambung ulang fastbootd", false)
                        } else {
                            addLog("reboot-fastboot ditolak/gagal — mencoba flash super di mode fastboot sekarang (apa adanya).")
                        }
                    }
                    if (!paused) {
                        val isSparse = withContext(Dispatchers.IO) {
                            peekIsSparse { context.contentResolver.openInputStream(superFile.uri) }
                        }
                        if (isSparse) {
                            val flasher = SparseFlasher(fb) { addLog(it) }
                            val ok = withContext(Dispatchers.IO) {
                                flasher.flashSparse("super", { context.contentResolver.openInputStream(superFile.uri) }) { sent, total ->
                                    upFwProgress = if (total > 0) (2f + sent.toFloat() / total) / 4f else upFwProgress
                                }
                            }
                            addLog(if (ok) "FLASH BERHASIL: super ← ${superFile.name} (sparse, semua potongan)" else "FLASH GAGAL: super (sparse)")
                            upFwStepStatus[2] = if (ok) "Selesai" else "Gagal"
                            if (!ok) allOk = false
                        } else {
                            // Raw: lewat fungsi bersama flashRawSuperChecked
                            // (cek max-download-size + ukuran partisi) — v0.27.
                            var lastPct = -1
                            val ok = flashRawSuperChecked(fb, "super", superFile.size, { context.contentResolver.openInputStream(superFile.uri) }) { sent ->
                                val pct = if (superFile.size > 0) (sent * 100 / superFile.size).toInt() else 0
                                if (pct != lastPct) { lastPct = pct; upFwProgress = (2f + pct / 100f) / 4f }
                            }
                            addLog(if (ok) "FLASH BERHASIL: super ← ${superFile.name} (raw)" else "FLASH GAGAL: super (raw)")
                            upFwStepStatus[2] = if (ok) "Selesai" else "Gagal"
                            if (!ok) allOk = false
                        }
                        History.record(context, "Up FW langkah 3 super", superFile.name, allOk)
                        FlashSession.step(fsFile(), "Langkah 3 super", superFile.name, allOk)
                    }
                }
            }

            // ---- Langkah 4: format data (opsional, opt-in ganda) ----
            if (allOk && !paused) {
                if (upFwFormat && upFwFormatConfirmed) {
                    upFwStepStatus[3] = "Berjalan"
                    upFwCurrent = "Langkah 4/4: format data..."
                    addLog("UP FW langkah 4: format data (erase userdata + metadata).")
                    val okUser = withContext(Dispatchers.IO) { fb.erase("userdata") }
                    addLog(if (okUser) "ERASE BERHASIL: userdata" else "ERASE GAGAL: userdata")
                    var okMeta = false
                    if (okUser) {
                        okMeta = withContext(Dispatchers.IO) { fb.erase("metadata") }
                        addLog(if (okMeta) "ERASE BERHASIL: metadata" else "ERASE GAGAL: metadata")
                    }
                    allOk = okUser && okMeta
                    upFwStepStatus[3] = if (allOk) "Selesai" else "Gagal"
                    History.record(context, "Up FW langkah 4 format data", "userdata+metadata", allOk)
                    FlashSession.step(fsFile(), "Langkah 4 format data", "userdata+metadata", allOk)
                } else {
                    upFwStepStatus[3] = "Dilewati"
                    addLog("Langkah 4 dilewati: format data tidak dipilih / tidak dikonfirmasi.")
                }
            }

            upFwProgress = null
            upFwCurrent = null
            busy = false
            // Sesi ditutup hanya bila tidak berhenti sopan menunggu
            // sambungan ulang — sesi yang "paused" tetap terbuka di
            // file, jadi bila aplikasi mati saat itu, Home jujur
            // menampilkan sesi terputus (v0.27).
            if (!paused) FlashSession.end(fsFile(), allOk)
            if (paused) {
            } else if (allOk) {
                upFwResumeStep = 0
                addLog("UP FW SELESAI (semua langkah yang dipilih). BELUM PERNAH DIUJI DI HP — periksa HP target sebelum reboot.")
                sfx.success()
                History.record(context, "Up FW", "dari langkah $fromStep, folder $firmwareFolder", true)
            } else {
                addLog("UP FW BERHENTI di langkah yang gagal — langkah berikutnya TIDAK dijalankan.")
                sfx.error()
                History.record(context, "Up FW", "dari langkah $fromStep, folder $firmwareFolder", false)
            }
        }
    }

    // ------------------------------------------------------------------
    // Full Flash (Cara Grup) v0.22 — urutan langkah dari
    // planFullFlash (logika murni): 7 partisi berslot ke _a DAN _b,
    // userdata, super luar lalu super dalam Global, erase userdata +
    // metadata. vbmeta di-flash APA ADANYA (stok bersih) — patch
    // disable hanya milik wizard Up FW. Preloader tidak pernah
    // di-flash. Berhenti total pada kegagalan pertama.
    // BELUM PERNAH DIUJI DI HP.
    // ------------------------------------------------------------------

    fun gfEntryFor(step: FullFlashStep): FolderEntryWithUri? =
        firmwareEntries.firstOrNull { it.relPath == step.relPath }

    /** Flash satu super (sparse dipotong / raw bila muat). Pola sama
     *  dengan langkah 3 Up FW. Mengembalikan true hanya bila OKAY. */
    suspend fun gfFlashSuper(fb: FastbootClient, step: FullFlashStep, entry: FolderEntryWithUri): Boolean {
        val isSparse = withContext(Dispatchers.IO) {
            peekIsSparse { context.contentResolver.openInputStream(entry.uri) }
        }
        return if (isSparse) {
            val flasher = SparseFlasher(fb) { addLog(it) }
            val ok = withContext(Dispatchers.IO) {
                flasher.flashSparse("super", { context.contentResolver.openInputStream(entry.uri) }) { _, _ -> }
            }
            addLog(if (ok) "FLASH BERHASIL: super ← ${step.label} (${entry.relPath}, sparse)" else "FLASH GAGAL: super (${step.label})")
            ok
        } else {
            // Raw lewat fungsi bersama flashRawSuperChecked (v0.27).
            val ok = flashRawSuperChecked(fb, "super", entry.size, { context.contentResolver.openInputStream(entry.uri) })
            addLog(if (ok) "FLASH BERHASIL: super ← ${step.label} (${entry.relPath}, raw)" else "FLASH GAGAL: super (${step.label})")
            ok
        }
    }

    /** Fase super + erase bersama untuk jalur langsung & jalur lanjut
     *  (sesudah sambung ulang dari fastbootd). */
    suspend fun gfRunSupersAndErase(
        fb: FastbootClient,
        superSteps: List<FullFlashStep>,
        doneBefore: Int,
        total: Int,
    ): Boolean {
        var done = doneBefore
        for (step in superSteps) {
            val entry = gfEntryFor(step) ?: run {
                addLog("BERHENTI: file untuk ${step.label} tidak ditemukan lagi di folder.")
                FlashSession.step(fsFile(), step.label, "super", false)
                return false
            }
            gfCurrent = "Flash ${step.label}..."
            if (!gfFlashSuper(fb, step, entry)) {
                FlashSession.step(fsFile(), step.label, "super", false)
                return false
            }
            FlashSession.step(fsFile(), step.label, "super", true)
            done++
            gfProgress = done.toFloat() / total
        }
        gfCurrent = "Erase userdata + metadata (= fastboot -w)..."
        val okUser = withContext(Dispatchers.IO) { fb.erase("userdata") }
        addLog(if (okUser) "ERASE BERHASIL: userdata" else "ERASE GAGAL: userdata")
        FlashSession.step(fsFile(), "erase userdata", "userdata", okUser)
        if (!okUser) return false
        done++
        gfProgress = done.toFloat() / total
        val okMeta = withContext(Dispatchers.IO) { fb.erase("metadata") }
        addLog(if (okMeta) "ERASE BERHASIL: metadata" else "ERASE GAGAL: metadata")
        FlashSession.step(fsFile(), "erase metadata", "metadata", okMeta)
        if (!okMeta) return false
        done++
        gfProgress = done.toFloat() / total
        return true
    }

    fun gfFinish(ok: Boolean) {
        gfProgress = null
        gfCurrent = null
        busy = false
        FlashSession.end(fsFile(), ok)
        if (ok) {
            gfDoneOk = true
            // v1.3.0 (audit B3): penyelesaian ini dicatat ATAS NAMA
            // perangkat yang sedang tersambung — gerbang Lock BL
            // hanya menghitungnya untuk perangkat yang sama.
            gfGateKey = connectedDeviceKey
            // v0.27: gerbang 2 Lock BL lulus otomatis HANYA bila paket
            // sesi ini juga memuat odm + odm_dlkm (prosedur Rose).
            gfOdmComplete = groupScan?.odmComplete == true
            if (gfOdmComplete) {
                addLog("FULL FLASH (CARA GRUP) SELESAI — kedua slot stok, termasuk odm + odm_dlkm. Gerbang 2 Lock BL sesi ini terpenuhi. Ingat aturan grup: REBOOT & TES BOOT ke sistem stok dulu, JANGAN langsung lock.")
            } else {
                addLog("FULL FLASH (CARA GRUP) SELESAI — kedua slot stok untuk partisi yang ada di paket. CATATAN: paket ini TIDAK memuat odm.img/odm_dlkm.img, jadi odm/odm_dlkm TIDAK ikut ter-flash — gerbang 2 Lock BL TIDAK lulus otomatis (lihat seksi Bootloader). Ingat aturan grup: REBOOT & TES BOOT ke sistem stok dulu, JANGAN langsung lock.")
            }
            sfx.success()
        } else {
            addLog("FULL FLASH (CARA GRUP) BERHENTI di langkah yang gagal — langkah berikutnya TIDAK dijalankan.")
            sfx.error()
        }
        History.record(context, "Full Flash (Lock BL Prep)", "folder $firmwareFolder", ok)
    }

    fun startGroupFullFlash() {
        val fb = liveClient() ?: return
        val scan = groupScan ?: run {
            addLog("Full Flash (Lock BL Prep): pilih folder firmware stok dulu.")
            return
        }
        val plan = planFullFlash(scan)
        if (plan.missingSlotted.isNotEmpty()) {
            addLog("DIBATALKAN: paket firmware tidak lengkap — partisi berslot hilang: ${plan.missingSlotted.joinToString(", ")}. Catatan grup: flash SEMUA, paket tak lengkap berisiko bootloop.")
            sfx.error()
            return
        }
        if (plan.supersFound == 0) {
            addLog("DIBATALKAN: tidak ada super.img (root maupun folder Global) di paket ini.")
            sfx.error()
            return
        }
        if (plan.supersFound == 1) {
            addLog("Catatan: hanya SATU super.img ditemukan di paket ini — hanya itu yang di-flash (cara grup memakai dua super bila paketnya punya dua).")
        }
        if (plan.missingOdm.isNotEmpty()) {
            addLog("Catatan: paket ini TIDAK memuat ${plan.missingOdm.joinToString(" & ") { "$it.img" }} — Lock BL Prep tetap jalan tanpanya, tapi partisi itu tidak ikut ter-flash dan gerbang Lock BL tidak lulus otomatis dari sesi ini (prosedur Rose mem-flash odm + odm_dlkm).")
        }
        if (scan.skipped.isNotEmpty()) {
            addLog("Dilewati sesuai cara grup (tidak di-flash): ${scan.skipped.joinToString(", ") { it.relPath }}")
        }
        val imageSteps = plan.steps.filter { it.kind == FullFlashStepKind.IMAGE }
        val superSteps = plan.steps.filter { it.kind == FullFlashStepKind.SUPER }
        val total = plan.steps.size
        // Catatan sesi tahan-proses (v0.27): sesi baru dimulai.
        FlashSession.start(fsFile(), "Full Flash (Lock BL Prep)")
        busy = true
        gfProgress = 0f
        launchFlasher {
            // Verifikasi identitas target dulu (v0.27) — sebelum tulis apa pun.
            if (!verifyTargetOrAbort(fb)) {
                gfProgress = null
                busy = false
                FlashSession.end(fsFile(), false)
                return@launchFlasher
            }
            var done = 0
            var ok = true
            // Fase 1: partisi image di fastboot bootloader.
            for (step in imageSteps) {
                val entry = gfEntryFor(step)
                if (entry == null) {
                    addLog("BERHENTI: file untuk ${step.label} tidak ditemukan lagi di folder.")
                    FlashSession.step(fsFile(), step.label, step.target, false)
                    ok = false
                    break
                }
                gfCurrent = "Flash ${step.target}..."
                val base = step.target.removeSuffix("_a").removeSuffix("_b")
                // v1.4.10 (audit #3): parse hex-aware (PreflightLogic).
                val partSize = withContext(Dispatchers.IO) { PreflightLogic.parsePartitionSize(fb.getVar("partition-size:$base")) }
                if (partSize != null && partSize > 0 && entry.size > partSize) {
                    addLog("DIBATALKAN: ${entry.relPath} (${formatSize(entry.size)}) lebih besar dari partisi $base (${formatSize(partSize)}).")
                    FlashSession.step(fsFile(), step.label, step.target, false)
                    ok = false
                    break
                }
                if (partSize == null) addLog("Ukuran partisi $base tidak terbaca — lanjut tanpa cek ukuran untuk partisi ini.")
                var lastPct = -1
                val stepOk = withContext(Dispatchers.IO) {
                    fb.flash(step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) }) { sent ->
                        val pct = if (entry.size > 0) (sent * 100 / entry.size).toInt() else 0
                        if (pct != lastPct) {
                            lastPct = pct
                            gfProgress = (done + pct / 100f) / total
                        }
                    }
                }
                addLog(if (stepOk) "FLASH BERHASIL: ${step.target} ← ${entry.relPath}" else "FLASH GAGAL: ${step.target}")
                FlashSession.step(fsFile(), step.label, step.target, stepOk)
                if (!stepOk) {
                    ok = false
                    break
                }
                done++
                gfProgress = done.toFloat() / total
            }
            if (!ok) {
                gfFinish(false)
                return@launchFlasher
            }
            // Fase 2: super sebaiknya dari fastbootd (userspace).
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    gfPendingSteps = superSteps
                    gfStepsDone = done
                    gfStepsTotal = total
                    gfAwaitingSuper = true
                    gfProgress = null
                    gfCurrent = null
                    busy = false
                    addLog("Target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu 'Lanjutkan Full Flash (Super + Erase)'. Langkah partisi TIDAK diulang.")
                    History.record(context, "Full Flash (Lock BL Prep)", "fase partisi selesai, menunggu sambung ulang fastbootd", false)
                    return@launchFlasher
                }
                addLog("reboot-fastboot ditolak/gagal — mencoba flash super di mode fastboot sekarang (apa adanya).")
            }
            val okAll = gfRunSupersAndErase(fb, superSteps, done, total)
            gfFinish(okAll)
        }
    }

    fun resumeGroupFullFlash() {
        val fb = liveClient() ?: return
        busy = true
        gfProgress = gfStepsDone.toFloat() / gfStepsTotal.coerceAtLeast(1)
        launchFlasher {
            // Sambungan baru = verifikasi identitas diulang (v0.27).
            if (!verifyTargetOrAbort(fb)) {
                gfProgress = null
                busy = false
                return@launchFlasher
            }
            // v1.3.0 (audit H2): sambungan ulang belum tentu sudah
            // di fastbootd — pola yang sama dengan langkah 3 Up FW:
            // cek is-userspace; belum = coba reboot-fastboot; target
            // reboot = wizard TETAP berhenti sopan dengan langkah
            // tertunda utuh (dulu resume buta langsung menembak
            // super ke fastboot bootloader).
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Lanjutkan Lock BL Prep: perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    gfProgress = null
                    busy = false
                    addLog("Target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu 'Lanjutkan Full Flash (Super + Erase)' lagi. Langkah tertunda TIDAK hilang.")
                    return@launchFlasher
                }
                addLog("reboot-fastboot ditolak/gagal — mencoba flash super di mode fastboot sekarang (apa adanya).")
            }
            val okAll = gfRunSupersAndErase(fb, gfPendingSteps, gfStepsDone, gfStepsTotal)
            gfAwaitingSuper = false
            gfPendingSteps = emptyList()
            gfFinish(okAll)
        }
    }

    // ------------------------------------------------------------------
    // Full Flash Scatter v0.25 — rencana kering dari
    // scatter paket (ScatterLogic, pola pawflash/fastboot-flasher):
    // partisi image di fastboot bootloader, super dari fastbootd
    // (berhenti sopan + Lanjutkan, pola wizard sebelumnya), erase
    // penutup. Berhenti total pada kegagalan pertama; langkah yang
    // belum sempat jalan ditandai "Belum jalan".
    // BELUM PERNAH DIUJI DI HP — terutama langkah super (sparse).
    // ------------------------------------------------------------------

    /** Tanyakan has-slot ke perangkat untuk base scatter yang belum
     *  diketahui status slotnya, lalu susun ulang rencana — jawaban
     *  perangkat yang berlaku, bukan tebakan daftar bawaan. */
    fun scRefreshSlots() {
        val fb = liveClient() ?: return
        val rootText = scRootScatterText ?: return
        busy = true
        scope.launch {
            val bases = parseScatter(rootText).map { it.baseName }.distinct()
                .filter { it !in slotSupport && it != "super" && it != "userdata" && it != "preloader" }
            if (bases.isEmpty()) {
                addLog("Scatter: status slot semua partisi sudah diketahui — rencana tidak berubah.")
            } else {
                val found = withContext(Dispatchers.IO) {
                    bases.mapNotNull { b ->
                        fb.getVar("has-slot:$b")?.let {
                            b to (it.trim().lowercase(Locale.US) == "yes")
                        }
                    }.toMap()
                }
                if (found.isNotEmpty()) {
                    slotSupport = slotSupport + found
                    addLog(
                        "Scatter: has-slot dari perangkat — " +
                            found.entries.joinToString(", ") { "${it.key}=${if (it.value) "berslot (x2)" else "tunggal"}" } +
                            ". Rencana disusun ulang."
                    )
                } else {
                    addLog("Scatter: perangkat tidak menjawab has-slot untuk partisi tambahan — rencana memakai daftar bawaan.")
                }
            }
            rebuildScatterPlan()
            busy = false
        }
    }

    fun scEntryFor(step: ScatterStep): FolderEntryWithUri? =
        step.fileRelPath?.let { rp -> firmwareEntries.firstOrNull { it.relPath == rp } }

    /** Flash satu super scatter (sparse dipotong / raw bila muat).
     *  Pola sama dengan gfFlashSuper wizard Cara Grup. */
    suspend fun scFlashSuper(fb: FastbootClient, step: ScatterStep, entry: FolderEntryWithUri): Boolean {
        val isSparse = withContext(Dispatchers.IO) {
            peekIsSparse { context.contentResolver.openInputStream(entry.uri) }
        }
        return if (isSparse) {
            val flasher = SparseFlasher(fb) { addLog(it) }
            val ok = withContext(Dispatchers.IO) {
                flasher.flashSparse(step.target, { context.contentResolver.openInputStream(entry.uri) }) { _, _ -> }
            }
            addLog(if (ok) "FLASH BERHASIL: ${step.target} ← ${step.label} (${entry.relPath}, sparse)" else "FLASH GAGAL: ${step.target} (${step.label})")
            ok
        } else {
            // Raw lewat fungsi bersama flashRawSuperChecked (v0.27).
            val ok = flashRawSuperChecked(fb, step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) })
            addLog(if (ok) "FLASH BERHASIL: ${step.target} ← ${step.label} (${entry.relPath}, raw)" else "FLASH GAGAL: ${step.target} (${step.label})")
            ok
        }
    }

    /**
     * Menjalankan daftar langkah (sisa) rencana scatter: semua IMAGE
     * sesuai urutan rencana, lalu SUPER, lalu erase penutup. Bila
     * [allowPause] dan target belum di fastbootd, fungsi berhenti
     * sopan: sisa langkah disimpan ke scPendingSteps, scAwaitingSuper
     * diset, busy dilepas — nilai kembali saat itu diabaikan pemanggil.
     */
    suspend fun scRunSteps(fb: FastbootClient, steps: List<ScatterStep>, allowPause: Boolean): Boolean {
        fun markUnrun() {
            for (i in scStepStatus.indices) {
                if (scStepStatus[i] == "Menunggu") scStepStatus[i] = "Belum jalan"
            }
        }
        fun failAt(step: ScatterStep): Boolean {
            scStepStatus[step.index] = "Gagal"
            // Catatan sesi tahan-proses (v0.27): kegagalan pun dicatat.
            FlashSession.step(fsFile(), step.label, step.target, false)
            markUnrun()
            return false
        }
        fun doneStep(step: ScatterStep) {
            scStepStatus[step.index] = "Selesai"
            FlashSession.step(fsFile(), step.label, step.target, true)
            scStepsDone++
            scProgress = scStepsDone.toFloat() / scStepsTotal.coerceAtLeast(1)
        }

        val images = steps.filter { it.kind == FullFlashStepKind.IMAGE }
        val supers = steps.filter { it.kind == FullFlashStepKind.SUPER }
        val erases = steps.filter {
            it.kind == FullFlashStepKind.ERASE_USERDATA || it.kind == FullFlashStepKind.ERASE_METADATA
        }

        for (step in images) {
            val entry = scEntryFor(step) ?: run {
                addLog("BERHENTI: file untuk ${step.label} tidak ditemukan lagi di folder.")
                return failAt(step)
            }
            scStepStatus[step.index] = "Berjalan"
            scCurrent = "Flash ${step.target}..."
            // v1.4.10 (audit #3): parse hex-aware (PreflightLogic).
            val partSize = withContext(Dispatchers.IO) {
                PreflightLogic.parsePartitionSize(fb.getVar("partition-size:${step.target}"))
                    ?: PreflightLogic.parsePartitionSize(fb.getVar("partition-size:${step.base}"))
            }
            if (partSize != null && partSize > 0 && entry.size > partSize) {
                addLog("DIBATALKAN: ${entry.relPath} (${formatSize(entry.size)}) lebih besar dari partisi ${step.target} (${formatSize(partSize)}).")
                return failAt(step)
            }
            if (partSize == null) addLog("Ukuran partisi ${step.target} tidak terbaca — lanjut tanpa cek ukuran untuk partisi ini.")
            var lastPct = -1
            val stepOk = withContext(Dispatchers.IO) {
                fb.flash(step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) }) { sent ->
                    val pct = if (entry.size > 0) (sent * 100 / entry.size).toInt() else 0
                    if (pct != lastPct) {
                        lastPct = pct
                        scProgress = (scStepsDone + pct / 100f) / scStepsTotal.coerceAtLeast(1)
                    }
                }
            }
            addLog(if (stepOk) "FLASH BERHASIL: ${step.target} ← ${entry.relPath}" else "FLASH GAGAL: ${step.target}")
            if (!stepOk) return failAt(step)
            doneStep(step)
        }

        if (supers.isNotEmpty() && allowPause) {
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    scPendingSteps = supers + erases
                    scAwaitingSuper = true
                    scProgress = null
                    scCurrent = null
                    busy = false
                    addLog("Target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu 'Lanjutkan Full Flash Scatter (Super + Erase)'. Langkah partisi TIDAK diulang.")
                    History.record(context, "Full Flash Scatter", "fase partisi selesai, menunggu sambung ulang fastbootd", false)
                    return true
                }
                addLog("reboot-fastboot ditolak/gagal — mencoba flash super di mode fastboot sekarang (apa adanya).")
            }
        }

        for (step in supers) {
            val entry = scEntryFor(step) ?: run {
                addLog("BERHENTI: file untuk ${step.label} tidak ditemukan lagi di folder.")
                return failAt(step)
            }
            scStepStatus[step.index] = "Berjalan"
            scCurrent = "Flash ${step.label}..."
            if (!scFlashSuper(fb, step, entry)) return failAt(step)
            doneStep(step)
        }

        for (step in erases) {
            scStepStatus[step.index] = "Berjalan"
            scCurrent = "Erase ${step.target}..."
            val ok = withContext(Dispatchers.IO) { fb.erase(step.target) }
            addLog(if (ok) "ERASE BERHASIL: ${step.target}" else "ERASE GAGAL: ${step.target}")
            if (!ok) return failAt(step)
            doneStep(step)
        }
        return true
    }

    fun scFinish(ok: Boolean) {
        scProgress = null
        scCurrent = null
        busy = false
        FlashSession.end(fsFile(), ok)
        if (ok) {
            scDoneOk = true
            addLog("FULL FLASH SCATTER SELESAI — firmware ditulis mengikuti scatter paket. Periksa HP target sebelum reboot; untuk Lock BL tetap wajib tes boot ke sistem stok dulu.")
            sfx.success()
        } else {
            addLog("FULL FLASH SCATTER BERHENTI di langkah yang gagal — langkah berikutnya TIDAK dijalankan (lihat status per langkah).")
            sfx.error()
        }
        History.record(context, "Full Flash Scatter", "folder $firmwareFolder", ok)
    }

    fun startScatterFlash() {
        val fb = liveClient() ?: return
        val plan = scPlan ?: run {
            addLog("Full Flash Scatter: pilih folder firmware berisi scatter dulu.")
            return
        }
        if (!plan.valid) {
            addLog("Full Flash Scatter: rencana TIDAK valid (paket tidak lengkap / slot pincang) — tidak ada yang dijalankan. Lihat rincian di seksi Full Flash, metode Full Flash Scatter.")
            sfx.error()
            return
        }
        // v1.4.10 (audit #1): cek ulang vonis paket TEPAT sebelum jalan
        // (pertahanan lapis kedua sesudah gerbang tombol Run Plan) —
        // paket terindikasi perangkat lain = ABORT, tidak ada satu
        // byte pun yang ditulis walau UI dilewati dengan cara apa pun.
        if (scPackageCheck?.verdict == PackageModelVerdict.MISMATCH_OTHER) {
            addLog("Full Flash Scatter DIBATALKAN: ${scPackageCheck?.line} Paket perangkat lain TIDAK akan di-flash ke P661N.")
            sfx.error()
            return
        }
        addLog(
            "FULL FLASH SCATTER dimulai: ${plan.steps.size} langkah (${plan.fileStepCount} flash), " +
                "${formatSize(plan.totalBytes)} data, scatter Global ${if (plan.globalScatterFound) "ikut sebagai tahap 2" else "tidak ada"}."
        )
        for (s in plan.skipped) addLog("Dilewati: ${s.name} — ${s.reason}")
        if (plan.globalMissing.isNotEmpty()) {
            addLog("Entri scatter Global tanpa file di folder Global (dilewati): ${plan.globalMissing.joinToString(", ")}")
        }
        History.record(
            context, "Full Flash Scatter (rencana)",
            "${plan.fileStepCount} flash, ${plan.steps.size} langkah, ${plan.totalBytes} byte, folder $firmwareFolder", true,
        )
        scStepStatus.clear()
        repeat(plan.steps.size) { scStepStatus.add("Menunggu") }
        scStepsTotal = plan.steps.size
        scStepsDone = 0
        scAwaitingSuper = false
        scPendingSteps = emptyList()
        scDoneOk = false
        // Catatan sesi tahan-proses (v0.27): sesi baru dimulai.
        FlashSession.start(fsFile(), "Full Flash Scatter")
        busy = true
        scProgress = 0f
        launchFlasher {
            // Verifikasi identitas target dulu (v0.27) — sebelum tulis apa pun.
            if (!verifyTargetOrAbort(fb)) {
                scProgress = null
                busy = false
                FlashSession.end(fsFile(), false)
                return@launchFlasher
            }
            val finished = scRunSteps(fb, plan.steps, allowPause = true)
            if (scAwaitingSuper) return@launchFlasher // berhenti sopan; Lanjutkan akan memanggil scFinish
            scFinish(finished)
        }
    }

    fun resumeScatterFlash() {
        val fb = liveClient() ?: return
        busy = true
        scProgress = scStepsDone.toFloat() / scStepsTotal.coerceAtLeast(1)
        launchFlasher {
            // Sambungan baru = verifikasi identitas diulang (v0.27).
            if (!verifyTargetOrAbort(fb)) {
                scProgress = null
                busy = false
                return@launchFlasher
            }
            // v1.3.0 (audit H2): cek fastbootd dulu, pola Up FW —
            // belum fastbootd + reboot diterima = tetap berhenti
            // sopan, langkah tertunda utuh, tombol Lanjutkan hidup.
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Lanjutkan Scatter: perangkat belum di fastbootd (is-userspace=$userspace). Mencoba reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    scProgress = null
                    busy = false
                    addLog("Target reboot ke fastbootd. Sesudah target menyala di fastbootd, tekan 'Hubungkan' lalu 'Lanjutkan Full Flash Scatter (Super + Erase)' lagi. Langkah tertunda TIDAK hilang.")
                    return@launchFlasher
                }
                addLog("reboot-fastboot ditolak/gagal — mencoba flash super di mode fastboot sekarang (apa adanya).")
            }
            val pending = scPendingSteps
            scAwaitingSuper = false
            scPendingSteps = emptyList()
            val ok = scRunSteps(fb, pending, allowPause = false)
            scFinish(ok)
        }
    }

    // ------------------------------------------------------------------
    // Bootloader (UBL & Lock BL) v0.22 — metode catatan Rose grup.
    // ------------------------------------------------------------------

    /** Membaca ulang getvar unlocked + current-slot untuk gerbang Lock BL. */
    fun checkBlStatus() {
        val fb = liveClient() ?: return
        busy = true
        scope.launch {
            val un = withContext(Dispatchers.IO) { fb.getVar("unlocked") }
            val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
            lockUnlocked = un?.trim()?.lowercase(Locale.US)
            lockSlot = slot?.trim()?.lowercase(Locale.US)
            addLog("Status bootloader: unlocked=${lockUnlocked ?: "tidak terbaca"}, slot aktif=${lockSlot ?: "tidak terbaca"}.")
            if (un != null && slot != null) sfx.success() else sfx.error()
            busy = false
        }
    }

    fun lockSetSlotA() {
        val fb = liveClient() ?: return
        busy = true
        launchFlasher {
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("set_active:a") }
            addLog(if (ok) "Set slot A: OK." else "Set slot A: GAGAL.")
            if (ok) {
                val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
                lockSlot = slot?.trim()?.lowercase(Locale.US)
                // v1.3.0 (audit H3): vars ikut disegarkan.
                if (slot != null) vars = vars + ("current-slot" to slot.trim().lowercase(Locale.US))
                addLog("Slot aktif sesudah set: ${lockSlot ?: "tidak terbaca"}.")
                sfx.success()
            } else {
                sfx.error()
            }
            History.record(context, "Lock BL set slot A", "set_active:a", ok)
            busy = false
        }
    }

    fun executeUbl() {
        val fb = liveClient() ?: return
        busy = true
        launchFlasher {
            // Verifikasi identitas target dulu (v0.27).
            if (!verifyTargetOrAbort(fb)) {
                busy = false
                return@launchFlasher
            }
            addLog("UBL: mengirim 'flashing unlock' — tekan VOLUME UP di HP target untuk konfirmasi. Proses UBL menghapus semua data target secara otomatis.")
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("flashing unlock", 120000) }
            addLog(if (ok) "UBL BERHASIL (perangkat menjawab OKAY). Menurut grup, langkah WAJIB berikutnya: flash vbmeta disable-verity SEBELUM root/oprek, supaya tidak bootloop. Tombol jembatan ke metodenya (Vbmeta Off) kini tampil di bawah tombol UBL — aplikasi TIDAK melakukannya otomatis." else "UBL GAGAL — lihat log. Penyebab umum: Buka Kunci OEM belum aktif di Opsi Developer target.")
            if (ok) sfx.success() else sfx.error()
            History.record(context, "Unlock Bootloader (UBL)", "flashing unlock", ok)
            if (ok) {
                lockUnlocked = "yes"
                ublDone = true
            }
            busy = false
        }
    }

    fun executeLock() {
        val fb = liveClient() ?: return
        busy = true
        launchFlasher {
            // Verifikasi identitas target dulu (v0.27) — sebelum erase apa pun.
            if (!verifyTargetOrAbort(fb)) {
                addLog("LOCK DIBATALKAN: identitas target bukan P661N terverifikasi.")
                busy = false
                return@launchFlasher
            }
            // Verifikasi SEGAR tepat sebelum eksekusi — status yang
            // tampil di layar bisa basi; yang berlaku jawaban perangkat
            // barusan. Gagal verifikasi = lock TIDAK dijalankan.
            val un = withContext(Dispatchers.IO) { fb.getVar("unlocked") }?.trim()?.lowercase(Locale.US)
            val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }?.trim()?.lowercase(Locale.US)
            lockUnlocked = un
            lockSlot = slot
            if (un != "yes" || slot != "a") {
                addLog("LOCK DIBATALKAN: verifikasi akhir gagal (unlocked=$un, slot=$slot). Syarat: unlocked=yes dan slot aktif=a. Tidak ada yang dijalankan.")
                sfx.error()
                busy = false
                return@launchFlasher
            }
            // v1.4.13 (keputusan user 3 Des 17:26 mengikuti panduan
            // relock grup yang teruji): langkah erase/-w SEBELUM lock
            // DIHAPUS — panduan teruji grup tidak memakainya, lock
            // itu sendiri yang me-wipe data. Urutan kini: verifikasi
            // segar (di atas) → langsung flashing lock.
            addLog("LOCK BL: mengirim 'flashing lock' — TEKAN VOLUME UP DI HP TARGET untuk konfirmasi. Sesudah lock, HP wipe & reboot ke setup awal. Tanda sukses menurut grup: tidak ada Orange State / Red State.")
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("flashing lock", 120000) }
            addLog(if (ok) "LOCK BL BERHASIL (perangkat menjawab OKAY). Periksa HP target: harus boot ke setup awal tanpa Orange/Red State." else "LOCK BL GAGAL — lihat log di atas. JANGAN cabut kabel; baca keadaan HP target dulu.")
            if (ok) {
                lockUnlocked = "no"
                sfx.success()
            } else {
                sfx.error()
            }
            History.record(context, "Lock BL", "flashing lock sesudah full flash + tes boot + slot A", ok)
            busy = false
        }
    }

    // Status koneksi (bukan menu): auto-connect sudah menyambung sendiri
    // begitu perangkat fastboot terdeteksi. Tombol Hubungkan cuma jalan
    // keluar kalau auto-connect gagal. (Judul layar di TopAppBar v1.3.0.)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (client != null) "Terhubung" else "Tidak terhubung",
            // v1.3.6 (D): belum terhubung = keadaan netral, bukan merah.
            color = if (client != null) StatusOk else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (client == null) {
            // v1.3.0 (audit B2/H5): Hubungkan nonaktif selama sibuk.
            OutlinedButton(onClick = { connect() }, enabled = !busy) { Text("Connect") }
        } else {
            // v1.3.0 (audit B2): Putuskan NONAKTIF selama operasi
            // berjalan — dulu bisa diketuk di tengah flash dan
            // menutup transport di bawah coroutine yang masih jalan.
            OutlinedButton(onClick = { disconnect() }, enabled = !busy) { Text("Disconnect") }
        }
    }
    if (client != null) {
        // v1.4.3 (poin 10): kartu identitas perangkat — product
        // besar + chip mode/unlocked/slot dari getvar yang sudah
        // dibaca sesi ini. Dump mentah tetap terlipat di bawah.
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
                Text(
                    vars["product"]?.takeIf { it.isNotBlank() } ?: "Unknown product",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                    AssistChip(
                        onClick = {},
                        label = { Text(if (vars["is-userspace"] == "true") "fastbootd" else "fastboot") },
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text("unlocked: ${vars["unlocked"] ?: "?"}") },
                        colors = AssistChipDefaults.assistChipColors(
                            labelColor = when (vars["unlocked"]) {
                                "yes" -> StatusOk
                                "no" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ),
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text("slot: ${vars["current-slot"] ?: "?"}") },
                    )
                }
            }
        }
        // v1.3.3 (penyederhanaan menu dalam): dump getvar kini
        // TERLIPAT — tampilan depan Flasher tinggal status koneksi
        // + jalur flash; detail teknis mentah satu ketuk di sini.
        // Isi & tombol Segarkan Info tidak berubah sama sekali.
        ExpandableSection("Device Info (getvar)", expanded = varsOpen, onToggle = { varsOpen = !varsOpen }) {
            if (vars.isEmpty()) {
                // v1.3.4: keadaan kosong berpola bersama (P5) —
                // teksnya tetap spesifik konteks ini.
                EmptyState("Belum ada data getvar — ketuk Refresh.")
            }
            vars.forEach { (k, v) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(k, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(v, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            OutlinedButton(onClick = {
                val fb = liveClient() ?: return@OutlinedButton
                scope.launch { vars = withContext(Dispatchers.IO) { fb.queryBasics() } }
            }) { Text("Refresh") }
        }
    }

    ExpandableSection("Flash Partition", expanded = openSection == "flash", onToggle = { openSection = if (openSection == "flash") null else "flash" },
        infoTitle = "About Flash Partition",
        infoText = "Flash satu file .img ke satu partisi via fastboot. Partisi berslot: slot A/B/keduanya dipilih di dialog konfirmasi. Ukuran file divalidasi ke perangkat sebelum kirim; oversize = batal. Hanya image stok P661N sesuai firmware target. Permanen.") {
        Text("Target partition:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FLASH_PARTITIONS.forEach { p ->
                FilterChip(
                    selected = partition == p,
                    onClick = { partition = p; sizeError = null },
                    label = { Text(p, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) },
                )
            }
        }
        OutlinedButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            Text(if (pickedUri == null) "Select Image File (.img)" else "Change Image File")
        }
        if (pickedUri != null) {
            // v1.4.3 (poin 11): kartu file terpilih — ikon, nama,
            // ukuran, hash pendek, jenis (raw/sparse), dan hasil
            // pre-flight (PreflightLogic) untuk partisi tujuan.
            val pfVerdict = PreflightLogic.evaluate(
                PreflightLogic.Input(
                    connected = client != null,
                    hasFile = true,
                    imageSize = pickedSize,
                    isSparse = pickedIsSparse,
                    sparseExpandedSize = pickedExpanded,
                    partitionSize = pfPartSize,
                    product = vars["product"],
                    unlocked = vars["unlocked"],
                    currentSlot = vars["current-slot"],
                ),
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.MD),
                    verticalArrangement = Arrangement.spacedBy(Spacing.XS),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                        Icon(Icons.Filled.List, contentDescription = "file", modifier = Modifier.size(20.dp))
                        Text(pickedName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    }
                    Text(
                        "${formatSize(pickedSize)} • ${if (pickedIsSparse) "sparse (expands ${pickedExpanded?.let { formatSize(it) } ?: "?"})" else "raw"} • sha256 ${pickedHashShort ?: "…"}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        when {
                            pfVerdict.blockers.any { it.startsWith("image") } ->
                                "Pre-flight: BLOCKED — image exceeds partition $partition (${pfPartSize?.let { formatSize(it) } ?: "?"})."
                            pfVerdict.canFlash -> "Pre-flight: OK for $partition."
                            else -> "Pre-flight: waiting for fastboot connection."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            pfVerdict.blockers.any { it.startsWith("image") } -> MaterialTheme.colorScheme.error
                            pfVerdict.canFlash -> StatusOk
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    pfVerdict.warnings.forEach { w ->
                        Text("Note: $w", style = MaterialTheme.typography.bodySmall, color = StatusWarn)
                    }
                    // v1.4.13: peringatan ISI file (magic) — SATU baris
                    // kuning di kartu file, di bawah baris pre-flight.
                    // Peringatan SAJA: tidak pernah menonaktifkan
                    // tombol Flash (keputusan user 3 Des 16:31).
                    pickedMagic?.let { fam ->
                        ImageMagicLogic.warningFor(fam, partition)?.let { warnText ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarn, modifier = Modifier.size(16.dp))
                                Text(warnText, style = MaterialTheme.typography.bodySmall, color = StatusWarn)
                            }
                        }
                    }
                }
            }
        }
        recentImg?.let { r ->
            if (pickedUri?.toString() != r.uri.toString()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        pickedUri = r.uri
                        pickedName = r.name
                        pickedSize = r.size
                        computePickedMeta(r.uri)
                        pickError = null
                        sizeError = null
                        addLog("File terakhir dipakai lagi: ${r.name} (${formatSize(r.size)})")
                    }) { Text(r.name, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
        }
        pickError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        sizeError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        progress?.let { p ->
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            Text("Mengirim data: ${(p * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        }
        // v1.4.3: vonis pre-flight dihitung SEKALI di sini dan
        // dipakai kartu file (di atas) + gerbang tombol ini.
        // SENGAJA DIBALIK dari pola lama (cek ukuran saat tombol
        // ditekan): kini image > partisi membuat tombol NONAKTIF
        // sebelum dialog — alasan tampil di kartu file. Ukuran
        // partisi tak terbaca = peringatan saja (tidak memblokir),
        // dicatat jujur di log saat dialog dibuka.
        val flashVerdict = PreflightLogic.evaluate(
            PreflightLogic.Input(
                connected = client != null,
                hasFile = pickedUri != null,
                imageSize = pickedSize,
                isSparse = pickedIsSparse,
                sparseExpandedSize = pickedExpanded,
                partitionSize = pfPartSize,
                product = vars["product"],
                unlocked = vars["unlocked"],
                currentSlot = vars["current-slot"],
            ),
        )
        Button(
            onClick = {
                liveClient() ?: return@Button
                sizeError = null
                partSizeKnown = pfPartSize
                if (pfPartSize == null) addLog("Ukuran partisi $partition tidak bisa dibaca — lanjut tanpa cek ukuran (pre-flight warning).")
                flashSlot = vars["current-slot"] ?: "a"
                confirm = "FLASH"
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = flashVerdict.canFlash && !busy,
        ) {
            Text("Flash $partition")
        }
    }

    ExpandableSection("Full Flash", expanded = openSection == "fullflash", onToggle = { openSection = if (openSection == "fullflash") null else "fullflash" },
        infoTitle = "About Full Flash",
        infoText = "Flash firmware stok utuh dari folder firmware, tiga metode:\n\n• Scatter — rencana dari file scatter paket; dry-run wajib sebelum eksekusi; partisi berslot ke kedua slot.\n\n• Lock BL Prep — resep grup P661N: 7 partisi inti + odm/odm_dlkm ke kedua slot, super luar & dalam, penutup fastboot -w; vbmeta stok (jalur persiapan Lock BL).\n\n• Vbmeta Off — vbmeta disable-verity → flash firmware → super → format data (opsional).\n\nSemua metode berhenti di kegagalan pertama; preloader tidak pernah di-flash. BELUM PERNAH DIUJI DI HP — siapkan jalur penyelamatan lain.") {
        OutlinedButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            Text(if (firmwareFolder.isEmpty()) "Select Firmware Folder" else "Change Folder ($firmwareFolder)")
        }
        // v1.3.0: pemilih metode = SegmentedButton Material 3
        // (satu pilihan). Judul + tagline lengkap metode terpilih
        // (termasuk penanda REKOMENDASI) tampil di bawahnya —
        // state & logika fullFlashMethod tidak berubah.
        val methodLabels = mapOf(
            FullFlashMethod.SCATTER to "Scatter",
            FullFlashMethod.GROUP to "Lock BL Prep",
            FullFlashMethod.UPGRADE to "Vbmeta Off",
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            FullFlashMethods.ALL.forEachIndexed { index, info ->
                SegmentedButton(
                    selected = fullFlashMethod == info.method,
                    onClick = { fullFlashMethod = info.method },
                    enabled = !busy,
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = FullFlashMethods.ALL.size),
                    label = { Text(methodLabels[info.method] ?: info.title, style = MaterialTheme.typography.bodySmall) },
                )
            }
        }
        val selectedInfo = FullFlashMethods.info(fullFlashMethod)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(selectedInfo.title, style = MaterialTheme.typography.titleSmall)
            if (selectedInfo.recommended) {
                Text("RECOMMENDED", style = MaterialTheme.typography.labelSmall, color = StatusOk)
            }
        }
        Text(selectedInfo.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (fullFlashMethod) {
            FullFlashMethod.SCATTER -> {
            if (firmwareFolder.isNotEmpty() && scRootScatterText == null) {
                Text(
                    "Folder ini tidak punya scatter yang terbaca — metode Scatter tidak bisa dipakai. Pakai Lock BL Prep (tidak butuh scatter).", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                )
            }
            val plan = scPlan
            if (plan != null) {
                // v1.4.4 (poin 3): ringkasan Scatter sebagai
                // ListItem — pola lama label↔nilai sejajar
                // bertabrakan ("total data17 flash" kehilangan
                // pemisah di layar sempit). Format nilai kini
                // memuat pemisahnya sendiri: "17 flash • total X".
                FlashFileRow(
                    headline = "Scatter Global (tahap 2)",
                    supporting = if (plan.globalScatterFound) "ada" else "tidak ada",
                    supportingColor = if (plan.globalScatterFound) statusOkText() else statusWarnText(),
                )
                FlashFileRow(
                    headline = "Langkah flash",
                    supporting = "${plan.fileStepCount} flash • total ${formatSize(plan.totalBytes)}",
                )
                FlashFileRow(
                    headline = "Dilewati dari scatter",
                    supporting = "${plan.skipped.size} entri" + if (plan.ignoredCount > 0) " (+${plan.ignoredCount} tanpa image)" else "",
                )

                val tkvPresent = plan.skipped.any { it.name.equals("tkv", ignoreCase = true) } ||
                    plan.steps.any { it.base == "tkv" }
                if (tkvPresent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = scIncludeTkv,
                            onCheckedChange = { scIncludeTkv = it; rebuildScatterPlan() },
                            // v1.3.0 (audit B6): mati juga selama wizard
                            // berhenti sopan menunggu fastbootd.
                            enabled = !busy && !scAwaitingSuper,
                        )
                        Text(
                            "Sertakan tkv (bawaan OFF — error verified-boot kecuali vbmeta disable)", style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                val tranfsPresent = plan.skipped.any { it.name.equals("tranfs", ignoreCase = true) } ||
                    plan.steps.any { it.base == "tranfs" }
                if (tranfsPresent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = scIncludeTranfs,
                            onCheckedChange = { scIncludeTranfs = it; rebuildScatterPlan() },
                            enabled = !busy && !scAwaitingSuper,
                        )
                        Text(
                            "Sertakan tranfs (bawaan OFF — error verified-boot kecuali vbmeta disable)", style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                // v1.4.0 (F6): centang persist — pola persis tkv/tranfs,
                // tampil hanya bila persist ada di rencana.
                val persistPresent = plan.skipped.any { it.name.equals("persist", ignoreCase = true) } ||
                    plan.steps.any { it.base == "persist" }
                if (persistPresent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = scIncludePersist,
                            onCheckedChange = { scIncludePersist = it; rebuildScatterPlan() },
                            enabled = !busy && !scAwaitingSuper,
                        )
                        Text(
                            "Sertakan persist (bawaan OFF — isinya data kalibrasi unik perangkat ini (sensor & sidik jari); image paket generik bisa mematikan kalibrasi permanen)", style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = scFormatData,
                        onCheckedChange = { scFormatData = it; rebuildScatterPlan() },
                        enabled = !busy && !scAwaitingSuper,
                    )
                    Text("Format data di akhir (erase userdata + metadata = fastboot -w)", style = MaterialTheme.typography.bodySmall)
                }
                if (scFormatData) {
                    Text(
                        "PERINGATAN: format data menghapus SEMUA data di HP target.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                    )
                }
                OutlinedButton(
                    onClick = { scRefreshSlots() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && !busy,
                ) {
                    Text("Check Slots from Device (has-slot)")
                }
                if (plan.missingFiles.isNotEmpty()) {
                    Text(
                        "PAKET TIDAK LENGKAP — file tahap root hilang: ${plan.missingFiles.joinToString(", ")}. Rencana DITOLAK (catatan grup: flash SEMUA; paket tak lengkap berisiko bootloop).", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                    )
                }
                if (plan.incompleteSlots.isNotEmpty()) {
                    Text(
                        "SLOT EKSPISIT TIDAK LENGKAP di scatter: ${plan.incompleteSlots.joinToString(", ")} (hanya satu dari pasangan _a/_b yang ikut). Rencana DITOLAK.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                    )
                }
                if (plan.fileStepCount == 0 && plan.missingFiles.isEmpty() && plan.incompleteSlots.isEmpty()) {
                    Text(
                        "Tidak ada langkah flash di rencana ini — scatter tidak menandai partisi apa pun untuk ditulis dengan file yang ada.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                    )
                }
                if (plan.globalMissing.isNotEmpty()) {
                    Text(
                        "Entri scatter Global tanpa file di folder Global (dilewati, tidak menggagalkan): ${plan.globalMissing.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                    )
                }
                if (scAwaitingSuper) {
                    Button(
                        onClick = { resumeScatterFlash() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = client != null && !busy,
                    ) {
                        Text("Resume Full Flash Scatter (Super + Erase)")
                    }
                    Text(
                        "Sesudah target reboot ke fastbootd, tekan Connect lagi untuk lanjut.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = { scRiskCheck = false; scPlanDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = client != null && plan.valid && !busy,
                    ) {
                        Text("View Plan (Dry-Run)")
                    }
                    if (client == null) {
                        Text(
                            "Connect ke fastboot dulu untuk menjalankan rencana.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                scProgress?.let { p ->
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    scCurrent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                if (scStepStatus.isNotEmpty() && plan.steps.size == scStepStatus.size) {
                    // v1.4.3: daftar status langkah Scatter digambar
                    // sebagai checklist M3 bersama (state sama).
                    WizardStepChecklist(
                        plan.steps.map { st -> "${st.index + 1}. ${st.label}" to (scStepStatus.getOrNull(st.index) ?: "") },
                    )
                }
                if (scDoneOk) {
                    Text(
                        "Full Flash Scatter sesi ini: SELESAI SUKSES. Periksa HP target sebelum reboot.", style = MaterialTheme.typography.labelMedium, color = StatusOk,
                    )
                }
            }
            }
            FullFlashMethod.GROUP -> {
            val scan = groupScan
            if (scan != null) {
                // v1.4.4 (poin 3): daftar file Cara Grup sebagai
                // ListItem — headline partisi, supporting
                // "file • ukuran" di bawahnya (pola lama sejajar
                // bertabrakan: "vendor_boot (slot a+b)vendor_boot.img").
                GROUP_SLOTTED_PARTITIONS.forEach { p ->
                    val f = scan.slotted[p]
                    val isOdm = p == "odm" || p == "odm_dlkm"
                    FlashFileRow(
                        headline = "$p (slot a+b)",
                        supporting = when {
                            f != null -> "${f.relPath} • ${formatSize(f.size)}"
                            // odm absen TIDAK menggagalkan paket (v0.27) —
                            // dicatat saja; 7 inti absen tetap merah.
                            isOdm -> "tidak ada di paket (dicatat)"
                            else -> "TIDAK DITEMUKAN"
                        },
                        supportingColor = when {
                            f != null -> statusOkText()
                            isOdm -> statusWarnText()
                            else -> statusBadText()
                        },
                    )
                }
                FlashFileRow(
                    headline = "userdata",
                    supporting = scan.userdata?.let { "${it.relPath} • ${formatSize(it.size)}" } ?: "tidak ada (erase di akhir tetap jalan)",
                    supportingColor = if (scan.userdata != null) statusOkText() else statusWarnText(),
                )
                FlashFileRow(
                    headline = "super luar (root)",
                    supporting = scan.superOuter?.let { "${it.relPath} • ${formatSize(it.size)}" } ?: "tidak ditemukan",
                    supportingColor = if (scan.superOuter != null) statusOkText() else statusWarnText(),
                )
                FlashFileRow(
                    headline = "super dalam (Global)",
                    supporting = scan.superInner?.let { "${it.relPath} • ${formatSize(it.size)}" } ?: "tidak ditemukan",
                    supportingColor = if (scan.superInner != null) statusOkText() else statusWarnText(),
                )

                val plan = planFullFlash(scan)
                if (plan.missingSlotted.isNotEmpty()) {
                    Text(
                        "PAKET TIDAK LENGKAP: partisi berslot hilang: ${plan.missingSlotted.joinToString(", ")}. Catatan grup: flash SEMUA — paket tak lengkap berisiko bootloop, wizard menolak mulai.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                    )
                }
                if (scan.supersFound == 1) {
                    Text(
                        "Hanya satu super.img ditemukan — hanya itu yang di-flash. Cara grup memakai dua super kalau paketnya memang punya dua (luar + dalam Global).", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                    )
                }
                if (scan.missingOdm.isNotEmpty()) {
                    Text(
                        "Catatan: paket ini TIDAK memuat ${scan.missingOdm.joinToString(" & ") { "$it.img" }} — Lock BL Prep tetap jalan tanpanya, tapi partisi itu tidak ikut ter-flash dan gerbang Lock BL tidak lulus otomatis dari sesi ini (prosedur Rose mem-flash odm + odm_dlkm ke kedua slot sebelum lock).", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                    )
                }
                if (scan.skipped.isNotEmpty()) {
                    Text(
                        "Tidak di-flash (sesuai cara grup): ${scan.skipped.joinToString(", ") { it.relPath }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Total ${plan.steps.size} langkah akan dijalankan berurutan; berhenti total pada kegagalan pertama.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            gfProgress?.let { p ->
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                gfCurrent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (gfStepsTotal > 0) {
                // v1.4.3: checklist langkah Cara Grup dari state
                // yang sudah ada (gfStepsDone/gfStepsTotal +
                // rencana planFullFlash) — urutan flash tidak berubah.
                val gfPlanSteps = planFullFlash(scan!!).steps
                WizardStepChecklist(
                    gfPlanSteps.mapIndexed { idx, st ->
                        st.label to when {
                            idx < gfStepsDone -> "Selesai"
                            idx == gfStepsDone && gfCurrent != null -> "Berjalan"
                            else -> "Menunggu"
                        }
                    },
                )
            }
            if (gfAwaitingSuper) {
                Button(
                    onClick = { resumeGroupFullFlash() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && !busy,
                ) {
                    Text("Resume Full Flash (Super + Erase)")
                }
                Text(
                    "Sesudah target reboot ke fastbootd, tekan Connect lagi untuk lanjut.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(
                    onClick = { gfConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && scan != null && !busy &&
                        planFullFlash(scan).missingSlotted.isEmpty() && scan.supersFound > 0,
                ) {
                    Text("Start Lock BL Prep")
                }
            }
            if (gfDoneOk) {
                Text(
                    "Full flash cara grup sesi ini: SELESAI SUKSES. Untuk Lock BL tetap wajib reboot & tes boot ke sistem stok dulu (gerbang di seksi Bootloader).", style = MaterialTheme.typography.labelMedium, color = StatusOk,
                )
            }
            }
            FullFlashMethod.UPGRADE -> {
            if (firmwareFiles.isNotEmpty()) {
                listOf("vbmeta", "vbmeta_system", "vbmeta_vendor", "lk", "logo", "dtbo", "boot", "vendor_boot", "vendor", "super").forEach { partition ->
                    val file = firmwareFiles[partition]
                    // v1.4.4 (poin 3): baris file Upgrade sebagai ListItem.
                    FlashFileRow(
                        headline = partition,
                        supporting = file?.let { "${it.name} • ${formatSize(it.size)}" } ?: "tidak ditemukan",
                        supportingColor = if (file != null) statusOkText() else statusBadText(),
                    )
                }
            }

            groupScan?.superInner?.let {
                Text(
                    "Folder ini punya super DALAM Global (${it.relPath}) — langkah 3 akan memakai super itu (super V612 yang benar menurut grup), bukan super luar.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                )
            }
            val upFwLabels = listOf(
                "1. Flash vbmeta (verity + verification OFF)",
                "2. Flash firmware partitions",
                "3. Flash super.img — BELUM PERNAH DIUJI DI HP",
                "4. Format data — hanya bila dicentang + dikonfirmasi",
            )
            // v1.4.3: status langkah Upgrade digambar sebagai
            // checklist M3 bersama (state upFwStepStatus sama).
            WizardStepChecklist(
                upFwLabels.mapIndexed { i, label -> label to upFwStepStatus.getOrElse(i) { "Menunggu" } },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = upFwFormat,
                    onCheckedChange = { checked ->
                        if (checked) {
                            upFwFormatDialog = true
                        } else {
                            upFwFormat = false
                            upFwFormatConfirmed = false
                        }
                    },
                )
                Text("Format data (step 4)", style = MaterialTheme.typography.bodyMedium)
            }
            upFwProgress?.let { p ->
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                upFwCurrent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (upFwResumeStep == 3) {
                Button(
                    onClick = { startUpFw(3) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && firmwareFiles.isNotEmpty() && !busy,
                ) {
                    Text("Resume from Step 3 (Super)")
                }
                Text(
                    "Sesudah target reboot ke fastbootd, tekan Connect lagi untuk lanjut.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(
                    onClick = { upFwConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && firmwareFiles.isNotEmpty() && !busy,
                ) {
                    Text("Start Vbmeta Off")
                }
            }
            Text(
                "Berhenti pada kegagalan pertama. Jangan cabut kabel; colok charger.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
        }
    }

    ExpandableSection("Bootloader (UBL & Lock BL)", expanded = openSection == "bootloader", onToggle = { openSection = if (openSection == "bootloader") null else "bootloader" },
        infoTitle = "About UBL & Lock BL",
        infoText = "Prosedur catatan Rose, grup P661N. Status bootloader dibaca via getvar.\n\nUBL (flashing unlock): syarat — Opsi Developer aktif, 'Buka Kunci OEM' aktif, USB debugging aktif. UBL menghapus SEMUA data target otomatis.\n\nLock BL (flashing lock): terkunci sampai 4 gate lulus — unlocked terbaca, full flash stok kedua slot, boot test sistem stok, slot aktif A. Urutan eksekusi: verifikasi getvar ulang → flashing lock → Volume Up di target (lock sendiri yang me-wipe data; tidak ada erase terpisah sebelumnya). Hasil akhir: wipe + reboot ke setup awal; sukses = tanpa Orange State / Red State.") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("unlocked", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Text(lockUnlocked ?: "not read", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("active slot", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Text(lockSlot ?: "not read", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
        OutlinedButton(
            onClick = { checkBlStatus() },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && !busy,
        ) {
            Text("Check Bootloader Status")
        }
        Text("Unlock Bootloader (UBL)", style = MaterialTheme.typography.titleSmall)
        Text(
            "Syarat: 'Buka Kunci OEM' + USB debugging aktif di target. UBL menghapus SEMUA data target.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // v1.4.6 (pengecualian teks bernama user 20:44 — seksi
        // Bootloader dinilai terlalu berantakan): pernyataan
        // checkbox dipadatkan ke intinya; rincian pindah ke balik
        // tombol info. Syarat & mekanisme centang TIDAK berubah.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ublOemCheck, onCheckedChange = { ublOemCheck = it })
            Text(
                "Buka Kunci OEM sudah AKTIF di Opsi Developer HP target", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            )
            InfoHint(
                "Buka Kunci OEM",
                "Aplikasi tidak bisa memeriksa ini — centang ini adalah pernyataan saya sendiri. UBL hanya bisa jalan bila 'Buka Kunci OEM' memang sudah aktif di Opsi Developer HP target.",
            )
        }
        Button(
            onClick = { ublConfirm = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && ublOemCheck && !busy,
        ) {
            Text("Unlock Bootloader (UBL)")
        }
        if (ublDone) {
            // v1.4.13 (keputusan user 3 Des 17:26): jembatan
            // sesudah UBL — grup mewajibkan flash vbmeta
            // disable-verity SEGERA sesudah UBL (anti-bootloop).
            // Tombol ini hanya MEMBAWA user ke metode Vbmeta Off
            // di Full Flash (pola Lanjut Flash di Force) — tidak
            // ada flash otomatis dari sini.
            OutlinedButton(
                onClick = {
                    fullFlashMethod = FullFlashMethod.UPGRADE
                    openSection = "fullflash"
                    addLog("Jembatan UBL: metode Vbmeta Off dipilih di Full Flash — pilih folder firmware, lalu jalankan langkah vbmeta disable-verity-nya.")
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text("Lanjut: Flash vbmeta (disable verity)")
            }
        }
        // v1.4.8 (perintah user 04:39): UBL dan Lock BL dipisah
        // PEMBATAS TEGAS — divider resmi Material 3 + jarak di
        // kedua sisi, dan blok Lock BL dibungkus wadah tonal
        // setingkat di atas kartu seksi (surfaceContainerHigh
        // di dalam surfaceContainer). Ini MENGGANTIKAN aturan
        // lama v1.4.3 (pemisah hanya spasi/tonal tanpa garis)
        // atas vonis user: tanpa pembatas, Lock BL terasa
        // menyatu dengan UBL dan berantakan. Isi teks &
        // mekanisme gerbang TIDAK berubah.
        Spacer(Modifier.height(Spacing.MD))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(Spacing.MD))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            Text("Lock BL", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
            Text(
                "PERINGATAN: Lock BL paling berisiko — partisi modifikasi / root / custom ROM saat lock = RED STATE. Terkunci sampai semua gerbang lulus. BELUM PERNAH DIUJI DI HP.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
            )
            // --- Gerbang 1: status perangkat (otomatis) ---
            // v1.4.3 (poin 8): empat gerbang digambar sebagai baris
            // checklist M3 — perilaku & syarat gerbang TIDAK berubah.
            WizardStepChecklist(
                listOf(
                    "Gate 1 — Connected & bootloader unlocked: " + when {
                        client == null -> "BELUM (tidak terhubung)"
                        lockUnlocked == "yes" -> "LULUS (unlocked=yes)"
                        lockUnlocked == "no" -> "SUDAH TERKUNCI — tidak ada yang perlu di-lock"
                        else -> "BELUM (tekan Check Bootloader Status)"
                    } to when {
                        lockUnlocked == "yes" -> "Selesai"
                        lockUnlocked == "no" -> "Dilewati"
                        else -> "Menunggu"
                    },
                ),
            )
            // --- Gerbang 2: full flash stok kedua slot ---
            // v0.27: sesi Cara Grup hanya meluluskan gerbang ini secara
            // OTOMATIS bila paketnya juga memuat odm + odm_dlkm (prosedur
            // Rose mem-flash keduanya). Bila tidak, gerbang menampilkan
            // catatan itu dan jalur pernyataan user yang memutuskan —
            // dengan peringatan tertulis odm belum terverifikasi stok.
            WizardStepChecklist(
                listOf(
                    "Gate 2 — Full stock flash BOTH slots: " + when {
                        effGfOdm -> "LULUS (Lock BL Prep sesi ini selesai, termasuk odm + odm_dlkm)"
                        effGfDone -> "BELUM LULUS OTOMATIS (lihat catatan odm di bawah)"
                        effClaim -> "LULUS (pernyataan user — bukan verifikasi aplikasi)"
                        else -> "BELUM"
                    } to if (effGfOdm || effClaim) "Selesai" else "Menunggu",
                ),
            )
            if (effGfDone && !gfOdmComplete) {
                // v1.4.6 (pengecualian 20:44): paragraf ODM dipadatkan
                // jadi satu baris mencolok; teks lengkapnya pindah ke
                // balik tombol info — isi peringatannya sama.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "CATATAN ODM: sesi ini tanpa odm/odm_dlkm — gerbang 2 tidak lulus otomatis.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                        modifier = Modifier.weight(1f),
                    )
                    InfoHint(
                        "Catatan ODM",
                        "Lock BL Prep sesi ini selesai TANPA odm.img/odm_dlkm.img — keduanya TIDAK ter-flash, padahal prosedur Rose mem-flash keduanya sebelum lock. Gerbang 2 tidak lulus otomatis: full flash ulang dengan paket berisi odm, atau pakai pernyataan di bawah (odm belum terverifikasi stok).",
                    )
                }
            }
            if (!effGfDone || !gfOdmComplete) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = lockClaimFullFlash,
                        onCheckedChange = { lockClaimFullFlash = it; if (it) lockGateKey = connectedDeviceKey },
                    )
                    // v1.4.6 (pengecualian 20:44): pernyataan 3-4 baris
                    // dipadatkan; kalimat pencatatan/verifikasi pindah
                    // ke balik tombol info. Pernyataan yang dicentang
                    // user maknanya sama persis.
                    Text(
                        if (effGfDone && !gfOdmComplete) {
                            "Full flash stok ke kedua slot SUDAH dilakukan, termasuk odm + odm_dlkm (sesi lain / alat lain)"
                        } else {
                            "Full flash stok ke kedua slot SUDAH dilakukan (sesi lain / alat lain)"
                        }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                    InfoHint(
                        "Pernyataan full flash",
                        "Pernyataan ini dicatat apa adanya di log & riwayat — aplikasi tidak memverifikasinya.",
                    )
                }
            }
            // --- Gerbang 3: tes boot (manual, aturan Arthur/Your My) ---
            WizardStepChecklist(
                listOf("Gate 3 — Boot test ke sistem stok" to if (effBootTest) "Selesai" else "Menunggu"),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = lockBootTest,
                    onCheckedChange = { lockBootTest = it; if (it) lockGateKey = connectedDeviceKey },
                )
                Text(
                    "HP target sudah direboot dan TERBUKTI boot normal ke sistem stok", style = MaterialTheme.typography.bodySmall,
                )
            }
            // --- Gerbang 4: slot aktif harus A (otomatis) ---
            WizardStepChecklist(
                listOf(
                    "Gate 4 — Active slot must be A: " + when (lockSlot) {
                        "a" -> "LULUS (slot a)"
                        "b" -> "BELUM (sekarang slot b)"
                        else -> "BELUM (tekan Check Bootloader Status)"
                    } to if (lockSlot == "a") "Selesai" else "Menunggu",
                ),
            )
            if (lockSlot == "b") {
                OutlinedButton(
                    // v1.2.1 (audit menu command): set_active:a di sini
                    // dulu SATU KETUKAN — sekarang lewat dialog
                    // konfirmasi yang sama dengan tombol Slot A.
                    onClick = { lockSlotAConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && !busy,
                ) {
                    Text("Set Slot A + Re-read")
                }
            }
            val gateState = LockGateState(
                connected = client != null,
                unlocked = lockUnlocked,
                // v1.3.0 (audit B3): gerbang memakai nilai EFEKTIF
                // terikat identitas perangkat yang sedang tersambung.
                fullFlashDoneThisSession = effGfDone,
                userClaimsFullFlash = effClaim,
                bootTestConfirmed = effBootTest,
                currentSlot = lockSlot,
                groupFlashOdmComplete = effGfOdm,
            )
            val blockers = lockBlockers(gateState)
            if (blockers.isNotEmpty()) {
                Text(
                    "Lock masih terkunci: " + blockers.joinToString("; ") { b ->
                        when (b) {
                            LockBlocker.NOT_CONNECTED -> "tidak terhubung ke fastboot"
                            LockBlocker.ALREADY_LOCKED -> "bootloader sudah terkunci"
                            LockBlocker.UNLOCKED_UNKNOWN -> "status unlocked belum terbaca"
                            LockBlocker.NO_FULL_FLASH -> "full flash stok belum terpenuhi"
                            LockBlocker.ODM_UNVERIFIED -> "odm/odm_dlkm belum ter-flash sesi ini — gerbang 2 tidak lulus otomatis"
                            LockBlocker.BOOT_TEST_UNCONFIRMED -> "tes boot belum dicentang"
                            LockBlocker.SLOT_NOT_A -> "slot aktif bukan a"
                        }
                    }, style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                )
            }
            Button(
                onClick = { lockConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = lockReady(gateState) && !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Execute Lock BL (flashing lock)")
            }
            }
        }
    }

    // v1.3.3 (penyederhanaan menu dalam): tiga entri jarang dipakai
    // dikelompokkan di bawah label Lanjutan — jalur utama Flasher
    // (Flash partisi, Full Flash, Bootloader) tampil di depan tanpa
    // saingan visual. Akordeon & deep link tidak berubah.
    Text(
        "Advanced",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )

    ExpandableSection("Erase Partition", expanded = openSection == "hapus", onToggle = { openSection = if (openSection == "hapus") null else "hapus" }) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ERASE_PARTITIONS.forEach { p ->
                FilterChip(
                    selected = erasePartition == p,
                    onClick = { erasePartition = p },
                    label = { Text(p, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) },
                )
            }
        }
        OutlinedButton(
            onClick = { confirm = "ERASE" },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && !busy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text("Erase $erasePartition")
        }
    }

    ExpandableSection("Command", expanded = openSection == "perintah", onToggle = { openSection = if (openSection == "perintah") null else "perintah" }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { runFastbootCommand("Reboot", "reboot", leaveAfter = true) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Reboot", style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            OutlinedButton(
                onClick = { runFastbootCommand("Reboot Bootloader", "reboot-bootloader") },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Bootloader", style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            OutlinedButton(
                onClick = { runFastbootCommand("Reboot Recovery", "reboot-recovery", leaveAfter = true) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Recovery", style = MaterialTheme.typography.bodySmall, maxLines = 1) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { checkSlot() },
                enabled = client != null && !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Check Slot", style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(
                // v0.27 (audit A2): set_active mengubah keadaan boot —
                // tidak lagi satu ketukan, lewat dialog konfirmasi.
                onClick = { setActiveConfirm = "a" },
                enabled = client != null && !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Slot A", style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(
                onClick = { setActiveConfirm = "b" },
                enabled = client != null && !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Slot B", style = MaterialTheme.typography.bodySmall) }
        }
        slotInfo?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            // Matikan daya target lewat ADB (perintah shell "reboot -p"):
            // target harus menyala normal + USB debugging aktif.
            // Dipakai untuk menyiapkan target sebelum tes BROM.
            // v1.1.0 (perbaikan konteks): bila target terhubung sebagai
            // fastboot dan TIDAK ada perangkat ADB, tombol ini TIDAK
            // lagi diam-diam gagal lewat jalur ADB — user diberi
            // penjelasan terus terang: fastboot tidak punya perintah
            // power-off dan LK P661N tidak menyediakan perintah OEM
            // untuk itu (terverifikasi dari dump LK perangkat ini,
            // 28 Nov 2026). Tidak ada perintah OEM tak-terbukti yang
            // dicoba. Bila perangkat ADB ada, perilaku lama persis.
            onClick = {
                val adbPresent = usbManager.deviceList.values.any { AdbClient.hasAdbInterface(it) }
                val fastbootPresent = client != null ||
                    usbManager.deviceList.values.any { MtkDevices.classify(it) == MtkDevices.Mode.FASTBOOT }
                if (!adbPresent && fastbootPresent) {
                    powerOffFastbootExplain = true
                    addLog("Matikan Daya: target terhubung sebagai fastboot — power-off lewat perintah tidak tersedia di mode ini; penjelasan ditampilkan.")
                } else {
                    adbReboot("Matikan Daya", "shell:reboot -p", false)
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Power Off", style = MaterialTheme.typography.bodySmall) }
    }

    ExpandableSection("ADB Sideload", expanded = openSection == "sideload", onToggle = { openSection = if (openSection == "sideload") null else "sideload" }) {
        if (adbClient == null) {
            FilledTonalButton(onClick = { adbConnect() }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                Text("Connect ADB (Recovery)")
            }
        } else {
            Text("ADB terhubung.", style = MaterialTheme.typography.titleSmall, color = StatusOk)
            OutlinedButton(onClick = { adbDisconnect() }) { Text("Disconnect ADB") }
        }
        OutlinedButton(
            onClick = { zipPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            Text(if (zipUri == null) "Select Package File (.zip)" else "Change Package File")
        }
        if (zipUri != null) {
            Text(
                "$zipName • ${formatSize(zipSize)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        recentZip?.let { r ->
            if (zipUri?.toString() != r.uri.toString()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        zipUri = r.uri
                        zipName = r.name
                        zipSize = r.size
                        zipError = null
                        addLog("Paket terakhir dipakai lagi: ${r.name} (${formatSize(r.size)})")
                    }) { Text(r.name, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
        }
        zipError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        sideloadProgress?.let { p ->
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            Text("Mengirim paket: ${(p * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        }
        if (sideloadInstalling) {
            // v1.4.3 (poin 9): fase pemasangan di perangkat —
            // persen HANYA dari teks status perangkat; tanpa
            // persen, indikator indeterminate + catatan jujur.
            val dpct = sideloadDevicePct
            if (dpct != null) {
                LinearProgressIndicator(progress = { dpct / 100f }, modifier = Modifier.fillMaxWidth())
                Text("Perangkat memasang: $dpct%", style = MaterialTheme.typography.bodySmall)
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Perangkat memasang — persen tidak dikirim perangkat, menunggu hasil akhir.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(
            onClick = { confirmSideload = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = adbClient != null && zipUri != null && zipSize > 0 && !busy,
        ) {
            Text("Send via Sideload")
        }
        sideloadVerdict?.let {
            Text("Status akhir dari perangkat: $it", style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (powerOffFastbootExplain) {
        AlertDialog(
            onDismissRequest = { powerOffFastbootExplain = false },
            title = { Text("Power Off tidak bisa dari fastboot") },
            text = {
                Text(
                    "Power Off hanya lewat ADB (target menyala normal, USB debugging aktif). Target sekarang fastboot — fastboot tidak punya perintah power-off, dan LK P661N tidak menyediakan perintah OEM untuk itu (terverifikasi dari dump LK).\n\n" +
                        "Satu-satunya cara: cabut kabel, tahan Power, lepas tepat saat layar mati.",
                )
            },
            confirmButton = {
                TextButton(onClick = { powerOffFastbootExplain = false }) { Text("OK") }
            },
        )
    }

    if (setActiveConfirm != null) {
        val slot = setActiveConfirm!!
        // v1.2.1: dialog bersama + teks peringatan dari
        // CommandGuardLogic (klasifikasi murni, teruji A5) —
        // command set_active hanya jalan lewat Lanjutkan.
        val cmdId = "set_active:$slot"
        GuardedCommandDialog(
            title = CommandGuardLogic.warningTitle(cmdId) ?: "Set slot aktif?",
            text = CommandGuardLogic.warningText(cmdId) ?: "",
            confirmLabel = "Yes, Set Slot ${slot.uppercase(Locale.US)}",
            onCancel = { setActiveConfirm = null },
            onContinue = {
                setActiveConfirm = null
                runFastbootCommand("Set slot ${slot.uppercase(Locale.US)}", "set_active:$slot")
            },
        )
    }

    if (confirmSideload) {
        AlertDialog(
            onDismissRequest = { confirmSideload = false },
            title = { Text("Send package via sideload?") },
            text = {
                Text("File: $zipName (${formatSize(zipSize)})\n\nRecovery memverifikasi tanda tangan paket sebelum memasang.")
            },
            confirmButton = {
                Button(onClick = {
                    confirmSideload = false
                    val adb = adbClient ?: return@Button
                    val uri = zipUri ?: return@Button
                    val size = zipSize
                    busy = true
                    sideloadProgress = 0f
                    sideloadVerdict = null
                    sideloadInstalling = false
                    sideloadDevicePct = null
                    launchFlasher {
                        var lastPct = -1
                        val verdict = withContext(Dispatchers.IO) {
                            adb.sideload(size, { context.contentResolver.openInputStream(uri) }, { sent ->
                                // v1.4.10 (audit #5): persen di-clamp
                                // maks 100 — byte terkirim tidak boleh
                                // menampilkan progres di atas ukuran file.
                                val pct = (sent * 100 / size).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    sideloadProgress = pct / 100f
                                    if (pct >= 100) sideloadInstalling = true
                                }
                            }, { devicePct ->
                                sideloadDevicePct = devicePct
                                sideloadInstalling = true
                            })
                        }
                        sideloadProgress = null
                        sideloadInstalling = false
                        busy = false
                        sideloadVerdict = verdict ?: "Pengiriman gagal di tengah jalan — lihat log."
                        addLog("Sideload selesai: $sideloadVerdict")
                        val v = sideloadVerdict ?: ""
                        if (verdict == null || v.contains("gagal", true) ||
                            v.contains("error", true) || v.contains("fail", true)
                        ) sfx.error() else sfx.success()
                        val sideloadOk = verdict != null && !v.contains("gagal", true) &&
                            !v.contains("error", true) && !v.contains("fail", true)
                        History.record(context, "Sideload", zipName, sideloadOk)
                    }
                }) { Text("Yes, Send") }
            },
            dismissButton = { TextButton(onClick = { confirmSideload = false }) { Text("Cancel") } },
        )
    }

    // v1.4.13: badan konfirmasi flash manual diekstrak jadi satu
    // lambda bersama — dialog lk (hitungan mundur) dan dialog
    // biasa menjalankan badan yang PERSIS sama.
    val flashAction: () -> Unit = flashAction@{
                confirm = null
                val fb = liveClient() ?: return@flashAction
                val uri = pickedUri ?: return@flashAction
                val size = pickedSize
                val slotted = slotSupport[partition] ?: (partition in SLOTTED_PARTITIONS)
                val targets = if (!slotted) {
                    listOf(partition)
                } else when (flashSlot) {
                    "b" -> listOf("${partition}_b")
                    "both" -> listOf("${partition}_a", "${partition}_b")
                    else -> listOf("${partition}_a")
                }
                busy = true
                progress = 0f
                launchFlasher {
                    // Verifikasi identitas target dulu (v0.27).
                    if (!verifyTargetOrAbort(fb)) {
                        progress = null
                        busy = false
                        return@launchFlasher
                    }
                    // v0.27: "super" manual lewat pengirim super
                    // bersama (fastbootd + SparseFlasher), bukan
                    // flash() biasa — sparse besar tidak lagi
                    // gagal tanpa penjelasan.
                    // v1.4.10 (audit #8): jalur manual ikut
                    // dicatat FlashSession (start sebelum byte
                    // pertama, step per target, end di akhir) —
                    // kartu "Sesi flash terputus" kini menutup
                    // jalur manual juga, bukan wizard saja.
                    FlashSession.start(fsFile(), "Flash Partition")
                    val allOk = if (partition == "super") {
                        val okSuper = flashSuperFromUri(fb, uri, size) { progress = it }
                        FlashSession.step(fsFile(), "Flash super", "super", okSuper)
                        okSuper
                    } else {
                        var okAll = true
                        for (target in targets) {
                            var lastPct = -1
                            val ok = withContext(Dispatchers.IO) {
                                fb.flash(target, size, { context.contentResolver.openInputStream(uri) }) { sent ->
                                    val pct = (sent * 100 / size).toInt()
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        progress = pct / 100f
                                    }
                                }
                            }
                            addLog(if (ok) "FLASH BERHASIL: $target ← $pickedName" else "FLASH GAGAL: $target (lihat log di atas).")
                            FlashSession.step(fsFile(), "Flash $target", target, ok)
                            if (!ok) {
                                okAll = false
                                break
                            }
                        }
                        okAll
                    }
                    FlashSession.end(fsFile(), allOk)
                    progress = null
                    busy = false
                    if (allOk) sfx.success() else sfx.error()
                    History.record(context, "Flash ${targets.joinToString(", ")}", pickedName, allOk)
                    if (targets.size > 1 && allOk) addLog("Flash ke kedua slot selesai.")
                }
    }

    when (confirm) {
        "FLASH" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Flash $partition?") },
            text = {
                val slotted = slotSupport[partition] ?: (partition in SLOTTED_PARTITIONS)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("File: $pickedName (${formatSize(pickedSize)})\nTarget partition: $partition${partSizeKnown?.let { " (ukuran: ${formatSize(it)})" } ?: ""}\n\nMenimpa partisi — tidak bisa dibatalkan.")
                    if (partition == "lk") {
                        // v1.4.13: lk = satu-satunya target yang tidak
                        // bisa diselamatkan Force Fastboot (fastboot
                        // tinggal di dalam lk) — akibatnya dinyatakan
                        // gamblang di badan dialog kelas bahaya ini.
                        Text(
                            "PERINGATAN: lk berisi fastboot itu sendiri. lk yang rusak TIDAK bisa diselamatkan Force Fastboot — fastboot-nya ikut mati; sisa jalurnya cuma BROM.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (slotted) {
                        Text("Flash to:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = flashSlot == "a",
                                onClick = { flashSlot = "a" },
                                label = { Text("Slot A") },
                            )
                            FilterChip(
                                selected = flashSlot == "b",
                                onClick = { flashSlot = "b" },
                                label = { Text("Slot B") },
                            )
                            FilterChip(
                                selected = flashSlot == "both",
                                onClick = { flashSlot = "both" },
                                label = { Text("Both") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                // v1.4.13: target lk = kelas bahaya (fastboot tinggal
                // di lk; lk rusak tidak bisa diselamatkan Force
                // Fastboot) — tombol konfirmasi memakai hitungan
                // mundur 5 detik. Target lain: tombol biasa.
                if (partition == "lk") {
                    DangerCountdownButton("Yes, Flash") { flashAction() }
                } else {
                    Button(onClick = { flashAction() }) { Text("Yes, Flash") }
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        "ERASE" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Erase $erasePartition?") },
            text = { Text("Seluruh isi partisi $erasePartition terhapus permanen. Untuk userdata = factory reset.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirm = null
                        val fb = liveClient() ?: return@Button
                        busy = true
                        launchFlasher {
                            // v1.4.10 (audit #4): verifikasi identitas
                            // target dulu — Erase dulu satu-satunya
                            // jalur destruktif fastboot TANPA cek ini.
                            if (!verifyTargetOrAbort(fb)) {
                                busy = false
                                return@launchFlasher
                            }
                            val ok = withContext(Dispatchers.IO) { fb.erase(erasePartition) }
                            addLog(if (ok) "ERASE BERHASIL: $erasePartition" else "ERASE GAGAL: $erasePartition")
                            if (ok) sfx.success() else sfx.error()
                            History.record(context, "Hapus $erasePartition", "", ok)
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Yes, Erase") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }

    if (upFwFormatDialog) {
        AlertDialog(
            onDismissRequest = { upFwFormatDialog = false },
            title = { Text("Enable format data?") },
            text = { Text("Langkah 4 menghapus SELURUH data target (erase userdata + metadata = factory reset). Tanpa konfirmasi ini, format data tidak jalan.") },
            confirmButton = {
                Button(
                    onClick = {
                        upFwFormatDialog = false
                        upFwFormat = true
                        upFwFormatConfirmed = true
                        addLog("Format data Up FW DIAKTIFKAN oleh user (sudah dikonfirmasi terpisah).")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Yes, Enable Format Data") }
            },
            dismissButton = { TextButton(onClick = { upFwFormatDialog = false }) { Text("Cancel") } },
        )
    }

    if (upFwConfirm) {
        AlertDialog(
            onDismissRequest = { upFwConfirm = false },
            title = { Text("Start Vbmeta Off?") },
            text = {
                Text(
                    "Folder: $firmwareFolder\n\n" +
                        "Urutan: 1) vbmeta disable, 2) partisi firmware, 3) super.img, " +
                        (if (upFwFormat && upFwFormatConfirmed) "4) format data (SUDAH dikonfirmasi — semua data terhapus)." else "4) format data DILEWATI.") +
                        "\n\nBELUM PERNAH DIUJI DI HP. Berhenti pada kegagalan pertama. Jangan cabut kabel."
                )
            },
            confirmButton = {
                Button(onClick = {
                    upFwConfirm = false
                    startUpFw(1)
                }) { Text("Yes, Start") }
            },
            dismissButton = { TextButton(onClick = { upFwConfirm = false }) { Text("Cancel") } },
        )
    }

    if (gfConfirm) {
        val scan = groupScan
        val plan = scan?.let { planFullFlash(it) }
        AlertDialog(
            onDismissRequest = { gfConfirm = false },
            title = { Text("Start Lock BL Prep?") },
            text = {
                Text(
                    if (plan == null) {
                        "Folder firmware belum dipilih."
                    } else {
                        val imageCount = plan.steps.count { it.kind == FullFlashStepKind.IMAGE }
                        val superCount = plan.steps.count { it.kind == FullFlashStepKind.SUPER }
                        "Folder: $firmwareFolder\n\n" +
                            "Total ${plan.steps.size} langkah: $imageCount flash partisi (partisi berslot x 2 slot + userdata), " +
                            "$superCount flash super, lalu erase userdata + metadata.\n\n" +
                            (if (plan.missingOdm.isNotEmpty()) "Catatan: paket ini tidak memuat ${plan.missingOdm.joinToString(" & ") { "$it.img" }} — partisi itu tidak di-flash dan gerbang Lock BL tidak lulus otomatis dari sesi ini.\n\n" else "") +
                            "vbmeta di-flash stok apa adanya (tanpa disable). Preloader tidak di-flash. " +
                            "Berhenti total pada kegagalan pertama.\n\n" +
                            "BELUM PERNAH DIUJI DI HP. Jangan cabut kabel; colok charger."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    gfConfirm = false
                    startGroupFullFlash()
                }) { Text("Yes, Flash All") }
            },
            dismissButton = { TextButton(onClick = { gfConfirm = false }) { Text("Cancel") } },
        )
    }

    if (scPlanDialog) {
        val p = scPlan
        AlertDialog(
            onDismissRequest = { scPlanDialog = false },
            title = { Text("Full Flash Scatter Plan (Dry-Run)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (p == null) {
                        Text("Rencana belum tersedia — pilih folder firmware berisi scatter dulu.")
                    } else {
                        Text(
                            "Folder: $firmwareFolder\n" +
                                "Scatter Global: ${if (p.globalScatterFound) "ada (tahap 2)" else "tidak ada"}\n" +
                                "Total ${p.steps.size} langkah • ${p.fileStepCount} flash • ${formatSize(p.totalBytes)} data akan dikirim.\n" +
                                "Urutan jalan: partisi image (fastboot) → super (fastbootd) → erase penutup. Berhenti total pada kegagalan pertama.", style = MaterialTheme.typography.bodySmall,
                        )
                        scPackageCheck?.let { chk ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                chk.line,
                                style = MaterialTheme.typography.labelMedium,
                                color = when (chk.verdict) {
                                    PackageModelVerdict.MISMATCH_OTHER -> StatusBad
                                    PackageModelVerdict.MATCH_P661N -> StatusOk
                                    PackageModelVerdict.UNREADABLE -> StatusWarn
                                },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        p.steps.forEach { s ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${s.index + 1}. ${s.label}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    if (s.fileName != null) "${s.fileName} • ${formatSize(s.size)}" else "erase", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (p.skipped.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Skipped:", style = MaterialTheme.typography.labelMedium)
                            p.skipped.forEach { s ->
                                Text("• ${s.name} — ${s.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (p.globalMissing.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Entri scatter Global tanpa file di folder Global (dilewati): ${p.globalMissing.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = scRiskCheck, onCheckedChange = { scRiskCheck = it })
                            Text(
                                "Saya paham: rencana ini menulis ulang firmware HP target persis daftar di atas; kabel tidak boleh dicabut selama proses; dan fitur ini BELUM PERNAH DIUJI DI HP.", style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scPlanDialog = false
                        startScatterFlash()
                    },
                    // v1.4.10 (audit #1): vonis paket MISMATCH_OTHER ikut
                    // memblokir — dulu cuma teks merah, tombol tetap aktif.
                    enabled = scRiskCheck && p?.valid == true && client != null &&
                        scPackageCheck?.verdict != PackageModelVerdict.MISMATCH_OTHER,
                ) { Text("Run Plan") }
            },
            dismissButton = { TextButton(onClick = { scPlanDialog = false }) { Text("Cancel") } },
        )
    }

    if (ublConfirm) {
        AlertDialog(
            onDismissRequest = { ublConfirm = false },
            title = { Text("Unlock Bootloader (UBL)?") },
            text = {
                Text(
                    "'flashing unlock' akan dikirim — tekan VOLUME UP di HP target untuk konfirmasi.\n\n" +
                        "UBL MENGHAPUS SEMUA DATA target otomatis. 'Buka Kunci OEM' harus aktif di Opsi Developer target."
                )
            },
            confirmButton = {
                Button(onClick = {
                    ublConfirm = false
                    executeUbl()
                }) { Text("Yes, Unlock") }
            },
            dismissButton = { TextButton(onClick = { ublConfirm = false }) { Text("Cancel") } },
        )
    }

    if (lockConfirm) {
        AlertDialog(
            onDismissRequest = { lockConfirm = false },
            title = { Text("EXECUTE LOCK BL?") },
            text = {
                Text(
                    "PERINGATAN TERAKHIR: partisi modifikasi / root / custom ROM saat lock = RED STATE; pemulihan bisa butuh tool berbayar. BELUM PERNAH DIUJI DI HP.\n\n" +
                        "Urutan:\n" +
                        "1. Verifikasi getvar (unlocked=yes, slot=a) — gagal = batal total.\n" +
                        "2. flashing lock — tekan VOLUME UP di target.\n\n" +
                        "Sesudah lock: wipe & reboot ke setup awal (lock sendiri yang menghapus data — tidak ada erase terpisah sebelumnya)."
                )
            },
            confirmButton = {
                // v1.4.13: dialog Lock BL = kelas bahaya — tombol
                // konfirmasi memakai hitungan mundur 5 detik
                // (keputusan user 3 Des 17:26).
                DangerCountdownButton("Yes, Lock Bootloader") {
                    lockConfirm = false
                    if (effClaim && !effGfDone) {
                        addLog("LOCK BL: gerbang 2 dipenuhi lewat PERNYATAAN USER (full flash stok kedua slot diklaim sudah dilakukan untuk perangkat ini) — bukan verifikasi aplikasi.")
                    }
                    if (effClaim && effGfDone && !gfOdmComplete) {
                        addLog("LOCK BL: gerbang 2 dipenuhi lewat PERNYATAAN USER untuk bagian ODM — sesi Lock BL Prep aplikasi ini TIDAK mem-flash odm/odm_dlkm (tidak ada di paket); user menyatakan keduanya sudah stok dari jalur lain. Bukan verifikasi aplikasi.")
                    }
                    executeLock()
                }
            },
            dismissButton = { TextButton(onClick = { lockConfirm = false }) { Text("Cancel") } },
        )
    }

    if (lockSlotAConfirm) {
        // v1.2.1: gerbang CommandGuardLogic untuk set_active:a
        // dari helper Lock BL (dulu satu ketukan).
        val cmdId = "set_active:a"
        GuardedCommandDialog(
            title = CommandGuardLogic.warningTitle(cmdId) ?: "Set slot aktif A?",
            text = CommandGuardLogic.warningText(cmdId) ?: "",
            confirmLabel = "Yes, Set Slot A",
            onCancel = { lockSlotAConfirm = false },
            onContinue = {
                lockSlotAConfirm = false
                lockSetSlotA()
            },
        )
    }
}

