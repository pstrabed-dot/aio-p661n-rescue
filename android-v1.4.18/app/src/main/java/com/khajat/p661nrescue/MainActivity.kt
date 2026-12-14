package com.khajat.p661nrescue

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.isSystemInDarkTheme
import com.khajat.p661nrescue.ui.BannerVideo
import com.khajat.p661nrescue.ui.StaticBanner
import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.Sfx
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khajat.p661nrescue.R
import com.khajat.p661nrescue.ui.AioP661NTheme
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.usb.AdbClient
import com.khajat.p661nrescue.usb.AppNavLogic
import com.khajat.p661nrescue.usb.BromClient
import com.khajat.p661nrescue.usb.BromLogStore
import com.khajat.p661nrescue.usb.BrickDiagnosisLogic
import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.CatchLogic
import com.khajat.p661nrescue.usb.CommandGuardLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.DaSessionClient
import com.khajat.p661nrescue.usb.DaChainLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.Kamakiri2Logic
import com.khajat.p661nrescue.usb.FirmwareInfoLogic
import com.khajat.p661nrescue.usb.LinecodeLogic
import com.khajat.p661nrescue.usb.LogMaskLogic
import com.khajat.p661nrescue.usb.LogSeverityLogic
import com.khajat.p661nrescue.usb.KnownDaDatabase
import com.khajat.p661nrescue.usb.FastbootClient
import com.khajat.p661nrescue.usb.ForceFastbootLogic
import com.khajat.p661nrescue.usb.ForceStageLogic
import com.khajat.p661nrescue.usb.PreflightLogic
import com.khajat.p661nrescue.usb.parseSparse
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.MtkDevices
import com.khajat.p661nrescue.usb.TargetCheckLogic
import com.khajat.p661nrescue.usb.SparseFlasher
import com.khajat.p661nrescue.usb.peekIsSparse
import com.khajat.p661nrescue.usb.ImageMagicLogic
import com.khajat.p661nrescue.usb.readSparseExpandedHead
import com.khajat.p661nrescue.usb.FolderEntry
import com.khajat.p661nrescue.usb.GROUP_SLOTTED_PARTITIONS
import com.khajat.p661nrescue.usb.FullFlashStep
import com.khajat.p661nrescue.usb.FullFlashStepKind
import com.khajat.p661nrescue.usb.GroupFolderScan
import com.khajat.p661nrescue.usb.LockBlocker
import com.khajat.p661nrescue.usb.LockGateState
import com.khajat.p661nrescue.usb.classifyFirmwareFolder
import com.khajat.p661nrescue.usb.lockBlockers
import com.khajat.p661nrescue.usb.lockReady
import com.khajat.p661nrescue.usb.scatterGate2SessionValid
import com.khajat.p661nrescue.usb.planFullFlash
import com.khajat.p661nrescue.usb.ScatterChecklistRow
import com.khajat.p661nrescue.usb.ScatterPlan
import com.khajat.p661nrescue.usb.ScatterRowKind
import com.khajat.p661nrescue.usb.ScatterStep
import com.khajat.p661nrescue.usb.ScatterSkipKind
import com.khajat.p661nrescue.usb.SCATTER_DEFAULT_SLOTTED
import com.khajat.p661nrescue.usb.buildScatterChecklist
import com.khajat.p661nrescue.usb.buildScatterPlan
import com.khajat.p661nrescue.usb.formatAupSize
import com.khajat.p661nrescue.usb.formatScatterOffset
import com.khajat.p661nrescue.usb.BatAction
import com.khajat.p661nrescue.usb.BatChecklistRow
import com.khajat.p661nrescue.usb.BatRowKind
import com.khajat.p661nrescue.usb.BatStep
import com.khajat.p661nrescue.usb.buildBatChecklist
import com.khajat.p661nrescue.usb.buildBatSteps
import com.khajat.p661nrescue.usb.defaultBatSelection
import com.khajat.p661nrescue.usb.parseFlashAllBat
import com.khajat.p661nrescue.usb.defaultScatterSelection
import com.khajat.p661nrescue.usb.parseScatter
import com.khajat.p661nrescue.usb.PackageCheck
import com.khajat.p661nrescue.usb.PackageModelVerdict
import com.khajat.p661nrescue.usb.packageModelCheck
import com.khajat.p661nrescue.usb.PreloaderBurst
import com.khajat.p661nrescue.usb.ProbeV142Logic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// v1.4.8: batas putaran banner TERPUTUS sebelum banner
// menyerah ke foto statis — angka FINAL dari user (04:42).
private const val BANNER_VIDEO_MAX_INTERRUPTIONS = 2
private const val ACTION_USB_PERMISSION = "com.khajat.p661nrescue.USB_PERMISSION"
private const val ACTION_USB_PERMISSION_FLASH = "com.khajat.p661nrescue.USB_PERMISSION_FLASH"
private const val ACTION_USB_PERMISSION_BROM = "com.khajat.p661nrescue.USB_PERMISSION_BROM"
private const val ACTION_USB_PERMISSION_ADB = "com.khajat.p661nrescue.USB_PERMISSION_ADB"

// v1.3.0: enum Tab lama (HOME/FORCE/FLASHER/BROM) digantikan
// arsitektur informasi AppNavLogic — 3 destinasi (Beranda / Cari /
// Tentang) dan 3 alat yang dibuka dari Beranda. Lihat usb/AppNavLogic.kt.

// v1.3.6 (G): banner Home = 3 foto statis PILIHAN USER (perintah
// 29 Nov 2026: semua GIF dihapus, "3 foto itu aja"). Aset di
// drawable-nodpi, diturunkan ke lebar 1280 px (kotak banner
// 170 dp penuh lebar) — total 437.739 byte menggantikan
// 9.655.937 byte GIF. Rotasi cold-start yang sama seperti dulu.
private val BANNER_PHOTOS = listOf(
    R.drawable.banner_photo_1, R.drawable.banner_photo_2, R.drawable.banner_photo_3,
)

// Warna semantik. v1.3.6 (H — monokrom charcoal): yang berwarna
// tinggal dua makna yang disetujui user — hijau = berhasil,
// merah = gagal akhir (Hukum Warna D). Amber lama PENSIUN:
// "peringatan / proses" kini abu terang monokrom (StatusWarn
// dipertahankan namanya supaya semua titik pakai tidak berubah,
// nilainya yang diganti).
private val StatusOk = Color(0xFF66BB6A)
private val StatusBad = Color(0xFFE57373)
private val StatusWarn = Color(0xFFC6C6C6)

// v1.4.4 (poin 8 — audit kontras dua tema, komplain screenshot
// mode terang user 19:07): tiga nilai di atas disetel untuk
// latar GELAP — di latar terang abu C6C6C6 & merah muda E57373
// tenggelam total. Akses TEKS bertema ini memilih pasangan
// dua tema dari luminansi skema aktif: tema gelap = nilai
// lama persis (semantik Hukum Warna v1.3.6 utuh), tema terang
// = varian terbaca (hijau 2E7D32; merah BA1A1A = error skema
// terang; abu 5C5C5C = tertiary skema terang). Dipakai semua
// teks status di permukaan yang diaudit: panel log, kartu
// status & stepper Force, checklist langkah, baris Flasher.
@Composable
private fun statusOkText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusOk else Color(0xFF2E7D32)

@Composable
private fun statusBadText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusBad else Color(0xFFBA1A1A)

@Composable
private fun statusWarnText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusWarn else Color(0xFF5C5C5C)

// v1.4.17: ikon fullscreen lokal (jalur Material "fullscreen"
// standar) — material-icons-core yang ter-bundle TIDAK memuat
// FullscreenIcon, jadi ikon digambar sebagai vector
// sendiri di sini, tanpa dependensi baru.
private val FullscreenIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    materialIcon(name = "Filled.Fullscreen") {
        materialPath {
            moveTo(7f, 14f)
            horizontalLineTo(5f)
            verticalLineTo(19f)
            horizontalLineTo(10f)
            verticalLineTo(17f)
            horizontalLineTo(7f)
            verticalLineTo(14f)
            close()
            moveTo(5f, 10f)
            horizontalLineTo(7f)
            verticalLineTo(7f)
            horizontalLineTo(10f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            verticalLineTo(10f)
            close()
            moveTo(17f, 17f)
            horizontalLineTo(14f)
            verticalLineTo(19f)
            horizontalLineTo(19f)
            verticalLineTo(14f)
            horizontalLineTo(17f)
            verticalLineTo(17f)
            close()
            moveTo(14f, 5f)
            verticalLineTo(7f)
            horizontalLineTo(17f)
            verticalLineTo(10f)
            horizontalLineTo(19f)
            verticalLineTo(5f)
            horizontalLineTo(14f)
            close()
        }
    }
}

// v1.4.17 (planning user 6 Des — item warna warning): AMBER untuk
// warning BENERAN (user harus berhenti & cek dulu): warning magic
// file, Note: pre-flight, catatan gerbang/odm, folder tak terbaca.
// TERPISAH dari StatusWarn abu yang tetap untuk status proses /
// menunggu. Pasangan dua tema: gelap amber terang #FFB020,
// terang amber gelap #8A5A00 (terbaca di latar terang).
@Composable
private fun warningAmberText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFFFB020) else Color(0xFF8A5A00)

// v1.4.17 (item tema terang): biru "kerja berjalan" bertema
// eksplisit — gelap #8AB4F8 / terang #3367D6 (pasangan biru log
// STAGE). Menggantikan colorScheme.primary untuk state kerja
// Force, yang di tema terang = nyaris hitam (maksud birunya
// tidak pernah muncul). Nilai GELAP persis nilai lama STAGE.
@Composable
private fun workBlueText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF8AB4F8) else Color(0xFF3367D6)

@Composable
private fun isDarkScheme(): Boolean =
    MaterialTheme.colorScheme.surface.luminance() < 0.5f

// v1.4.17 (item chip tema terang — HANYA warna, HANYA cabang
// terang): FilterChip TERPILIH di tema terang dulu menyatu
// (secondaryContainer #E8E8E8 di atas kartu #ECECEC, beda 4
// angka). Kini terang: isi nyaris hitam #131313 + teks putih
// (monokrom, selaras tombol Start terang). Cabang GELAP =
// warna bawaan FilterChip persis seperti sebelumnya.
@Composable
private fun themedFilterChipColors(): SelectableChipColors =
    if (isDarkScheme()) {
        FilterChipDefaults.filterChipColors()
    } else {
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = Color(0xFF131313),
            selectedLabelColor = Color(0xFFFFFFFF),
            selectedLeadingIconColor = Color(0xFFFFFFFF),
        )
    }

// v1.4.4 (poin 8): modeColor jadi komposabel bertema — dulu
// StatusWarn/A6A6A6 hardcode latar-gelap untuk teks chip mode.
@Composable
private fun modeColor(mode: MtkDevices.Mode): Color = when (mode) {
    MtkDevices.Mode.FASTBOOT -> statusOkText()
    MtkDevices.Mode.PRELOADER -> statusWarnText()
    MtkDevices.Mode.BROM -> statusBadText()
    MtkDevices.Mode.DA_MODE -> statusWarnText()
    MtkDevices.Mode.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Warna satu baris log. v1.3.6 (D — Hukum Warna user): klasifikasi
 *  diserahkan ke tabel aturan murni [LogSeverityLogic] — MERAH
 *  hanya vonis akhir GAGAL sesudah percobaan ulang habis; kata
 *  kegagalan generik di tengah alur yang berlanjut tampil netral.
 *  [defaultColor] mengikuti tema untuk baris netral. */
private fun logLineColor(line: String, defaultColor: Color = Color(0xFFD8D8DC)): Color {
    return when (LogSeverityLogic.classify(line)) {
        LogSeverityLogic.Level.ERROR -> StatusBad
        LogSeverityLogic.Level.OK -> StatusOk
        LogSeverityLogic.Level.WARN -> StatusWarn
        // v1.4.13: baris tahap & progres = biru lembut.
        LogSeverityLogic.Level.STAGE -> Color(0xFF8AB4F8)
        // v1.4.17: kelompok baru — event ungu, query oranye,
        // detail abu redup (pewarisan blok di panel bertema).
        LogSeverityLogic.Level.EVENT -> Color(0xFFCE93D8)
        LogSeverityLogic.Level.QUERY -> Color(0xFFFFB74D)
        LogSeverityLogic.Level.DETAIL -> Color(0xFF9E9E9E)
        LogSeverityLogic.Level.NEUTRAL -> defaultColor
    }
}

// v1.4.6 (perintah user 20:45 — pengecualian baru dari kunci
// "log jangan diubah"): teks baris log BERWARNA sesuai jenisnya
// (bukan hitam-putih polos), tapi warnanya LEMBUT — "kalo merah
// itu merahnya jangan merah banget". Pasangan dua tema di bawah
// ini HANYA dipakai panel log (statusOkText/statusBadText/
// statusWarnText untuk elemen UI lain tidak berubah):
//   gelap : sukses #81C784 (hijau 300 pastel), peringatan
//           #FFD54F (amber 300 lembut), error #E57373 (merah 300
//           muda-terang, nilai lama yang memang sudah lembut).
//   terang: sukses #43A047 (hijau medium lembut), peringatan
//           #B26A00 (amber terbaca di latar terang), error
//           #EF5350 (merah 400 koral lembut — menggantikan
//           BA1A1A yang terlalu tua/jenuh).
// Baris netral/info tetap onSurface skema. Keterbacaan utama:
// semua nilai terang dipilih tetap terbaca di permukaan terang.
@Composable
private fun logOkText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF81C784) else Color(0xFF43A047)

// v1.4.13: biru lembut baris tahap & progres panel log — gelap
// #8AB4F8 (biru 300 pastel), terang #3367D6 (terbaca di latar
// terang). Font panel TIDAK berubah (perintah user).
@Composable
private fun logStageText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF8AB4F8) else Color(0xFF3367D6)

@Composable
private fun logBadText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFE57373) else Color(0xFFEF5350)

@Composable
private fun logWarnText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFFFD54F) else Color(0xFFB26A00)

// v1.4.17 (warna log berkelompok, referensi AUP user): event
// perangkat = ungu lembut; query & hasil bacaan = oranye;
// detail mentah lepas = abu redup. Pasangan dua tema, tetap
// lembut seperti keluarga warna log yang user setujui.
@Composable
private fun logEventText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFCE93D8) else Color(0xFF7B1FA2)

@Composable
private fun logQueryText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFFFB74D) else Color(0xFFE65100)

@Composable
private fun logDetailText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF9E9E9E) else Color(0xFF757575)

/** v1.4.4 (poin 8): varian logLineColor yang DIPAKAI panel log —
 *  klasifikasi sama persis (LogSeverityLogic), warna severity =
 *  pasangan dua tema dan baris netral = onSurface skema, jadi
 *  kontrasnya benar di mode terang maupun gelap.
 *  v1.4.6: warna severity diganti pasangan LEMBUT khusus log
 *  (logOkText/logBadText/logWarnText, perintah user 20:45). */
@Composable
private fun logLineColorThemed(line: String): Color {
    return when (LogSeverityLogic.classify(line)) {
        LogSeverityLogic.Level.ERROR -> logBadText()
        LogSeverityLogic.Level.OK -> logOkText()
        LogSeverityLogic.Level.WARN -> logWarnText()
        // v1.4.13: baris tahap & progres = biru lembut dua tema.
        LogSeverityLogic.Level.STAGE -> logStageText()
        // v1.4.17: kelompok baru referensi AUP.
        LogSeverityLogic.Level.EVENT -> logEventText()
        LogSeverityLogic.Level.QUERY -> logQueryText()
        LogSeverityLogic.Level.DETAIL -> logDetailText()
        LogSeverityLogic.Level.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
}

/**
 * v1.4.17: warna SATU BLOK log sekaligus — baris DETAIL
 * mewarisi warna baris EVENT/QUERY terakhir tepat di atasnya
 * (pola referensi AUP user: detail di bawah satu event ikut
 * warna event induknya). Baris non-EVENT/QUERY memutus rantai
 * warisan; DETAIL tanpa induk tampil abu redup. Font & teks
 * baris tidak disentuh sama sekali — ini murni daftar warna
 * sejajar dengan daftar baris.
 */
@Composable
private fun logLineColorsThemed(lines: List<String>): List<Color> {
    val out = ArrayList<Color>(lines.size)
    var anchor: Color? = null
    for (line in lines) {
        val level = LogSeverityLogic.classify(line)
        if (level == LogSeverityLogic.Level.DETAIL) {
            out.add(anchor ?: logDetailText())
        } else {
            val c = logLineColorThemed(line)
            out.add(c)
            anchor = if (level == LogSeverityLogic.Level.EVENT ||
                level == LogSeverityLogic.Level.QUERY
            ) c else null
        }
    }
    return out
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rotasi banner: tiap cold start aplikasi maju 1 dari 7.
        // Rotasi layar (recreate) TIDAK memajukan — tampilkan yang sedang jalan.
        val prefs = getSharedPreferences("aio_prefs", MODE_PRIVATE)
        val idx = prefs.getInt("banner_idx", 0)
        if (savedInstanceState == null) {
            prefs.edit().putInt("banner_idx", (idx + 1) % BANNER_PHOTOS.size).apply()
        }
        val shown = if (savedInstanceState == null) idx
        else (idx + BANNER_PHOTOS.size - 1) % BANNER_PHOTOS.size
        setContent { AioApp(BANNER_PHOTOS[shown]) }
    }
}

private fun extractDevice(intent: Intent): UsbDevice? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
    } else {
        @Suppress("DEPRECATION") intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
    }

private fun requestUsbPermission(context: Context, usbManager: UsbManager, device: UsbDevice, action: String) {
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    val intent = PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), flags)
    usbManager.requestPermission(device, intent)
}

private fun registerUsbReceiver(
    context: Context,
    actions: List<String>,
    onEvent: (Intent) -> Unit,
): BroadcastReceiver {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = onEvent(intent)
    }
    val filter = IntentFilter()
    actions.forEach { filter.addAction(it) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
        @Suppress("UnspecifiedRegisterExportedReceiver")
        context.registerReceiver(receiver, filter)
    }
    return receiver
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AioApp(bannerRes: Int) {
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
                        val header = "AIO P661N — Session Log Export\n" +
                            "Export time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n" +
                            "Device identity (IMEI/MEID/SOC ID) is masked automatically."
                        val content = LogMaskLogic.buildExport(header, sessionText, logs.toList())
                        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                        true
                    } catch (e: Exception) {
                        addLog("Log export failed: ${e.message}")
                        false
                    }
                }
                if (ok) {
                    addLog("Session log exported (identity masked).")
                } else {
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
                    val header = "AIO P661N — Session Log Export\n" +
                        "Export time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n" +
                        "Device identity (IMEI/MEID/SOC ID) is masked automatically."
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
                context.startActivity(Intent.createChooser(intent, "Share log"))
            } else {
                addLog("Share log failed: the log content could not be prepared.")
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
                    device?.let { addLog("USB connected: ${MtkDevices.idString(it)} (${MtkDevices.classify(it)})") }
                    sfx.usbConnect() // v1.4.12: bunyi sambung USB (stream ALARM statis, debounce di Sfx)
                    refreshDetected()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    device?.let { addLog("USB disconnected: ${MtkDevices.idString(it)}") }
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
                        addLog("A Flasher operation is running — going back is blocked; the operation is being cancelled cooperatively first. Wait until it stops, then go back.")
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
                                    addLog("A Flasher operation is running — going back is blocked; the operation is being cancelled cooperatively first. Wait until it stops, then go back.")
                                } else {
                                    openTool = null
                                }
                            }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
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
                // atas 8 + tombol 52 + padding bawah 16 = 76 dp)
                // = 124 dp. Di dalam daerah aman itu konten dapat
                // margin bawah 24 dp untuk napas di gulir mentok.
                // Berlaku untuk SEMUA layar (Force/Flasher/BROM/
                // Tentang berbagi rangka yang sama di sini).
                Column(
                    modifier = Modifier.fillMaxSize().padding(bottom = 124.dp).verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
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
                            verticalArrangement = Arrangement.spacedBy(16.dp),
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

/**
 * Destinasi Tentang: info aplikasi + versi, pengaturan tema,
 * ekspor log sesi, dan "Sumber & kredit".
 *
 * CATATAN v1.3.4 (Prinsip Mutlak): fungsi ini ikut terhapus oleh
 * rentang hapus yang terlalu lebar saat destinasi Cari dicabut,
 * dan TIDAK ada salinan cadangannya di mesin. Dibangun ulang di
 * sini mengikuti substansi yang terdokumentasi di STATUS
 * (v1.3.0: isi Tentang = info aplikasi + versi, Pengaturan tema,
 * ekspor log sesi, Sumber & kredit; v1.3.1: deskripsi 1 baris,
 * teks Log sesi 1 baris, kredit dipadatkan tanpa kalimat
 * penutup). Kata-per-kata aslinya tidak bisa dipulihkan —
 * dinyatakan apa adanya; perilaku & isi pokoknya sama.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScreen(
    themeMode: AppNavLogic.ThemeMode,
    onThemeModeChange: (AppNavLogic.ThemeMode) -> Unit,
    onExportLog: () -> Unit,
) {
    val context = LocalContext.current
    val appVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
        } catch (e: Exception) {
            "—"
        }
    }
    SectionCard("About") {
        Text(
            "Rescue Itel P55 5G (P661N) via USB OTG from a second phone, no PC needed.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // v1.4.6: baris kredit pembuat DIPERTAHANKAN dari v1.4.4+
        // (perintah user — basis v1.4.3 belum punya baris ini).
        Text(
            "Built by @Evenimaycry7", style = MaterialTheme.typography.titleSmall,
        )
        InfoRow("App Version", appVersion)
    }
    SectionCard("Settings") {
        Text("Theme", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AppNavLogic.ThemeMode.values().forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = AppNavLogic.ThemeMode.values().size),
                ) {
                    Text(mode.label)
                }
            }
        }
    }
    SectionCard("Session Log") {
        OutlinedButton(onClick = onExportLog, modifier = Modifier.fillMaxWidth()) {
            Text("Export Session Log")
        }
    }
    SectionCard("Sources & Credits") {
        // v1.4.5 (pengecualian bernama user 2 Des 19:51 dari
        // pembekuan teks): seksi ini DITULIS ULANG atas perintah
        // user — diksi lama dinilai kekanak-kanakan. Atribusi
        // hanya sumber teknis yang benar-benar dipakai proyek;
        // TANPA sebutan grup/komunitas (perintah user 19:51).
        // Teks lama -> baru tercatat di STATUS v1.4.5.
        // v1.4.6: teks hasil tulis-ulang ini DIPERTAHANKAN di atas
        // basis tampilan v1.4.3 (tidak ikut mundur ke teks lama).
        listOf(
            "Penumbra" to "Reference for the Linecode path (WRITE32 and SRAM payload) and the anti-rollback DA patch.",
            "mtkclient" to "Reference for the BROM/DA protocol, XFlash conversation, and DA session handling.",
            "R0rt1z2" to "Reference for the Force Fastboot mechanism.",
            "USB CDC ACM" to "Serial implementation based on the ardiandideyashidiq fork, licensed under GPL-3.0.",
            "MT6833_2.bin" to "DA file from the mtkescape index (diablosat); hash verified and DAA passed on P661N (V660).",
        ).forEach { (name, desc) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * v1.3.3 — Konstanta gerak BERSAMA (satu tempat tuning): easing
 * semua tween = FastOutSlowInEasing (kurva emphasis Material 3);
 * spring Press untuk umpan balik tekan (overshoot kecil, berhenti
 * cepat), Pop untuk ikon aktif, Chevron nyaris tanpa overshoot.
 * Semua animasi di aplikasi mengambil dari sini — tidak ada
 * animasi tak berujung, tidak ada blur, tidak ada bayangan
 * beranimasi (anggaran host low-end A37f).
 *
 * CATATAN v1.3.4 (Prinsip Mutlak — dinyatakan apa adanya): berkas
 * ini (Anim, pressShrink, ExpandableSection, FloatingNav,
 * NavButton) REKONSTRUKSI. Saat penghapusan layar Cari, rentang
 * hapus yang terlalu lebar ikut menghapus kelima definisi ini;
 * tidak ada salinan cadangan di mesin. ExpandableSection dipulihkan
 * kata-per-kata dari bacaan source persis sebelum edit; sisanya
 * dibangun ulang ke konstanta persis yang dipin STATUS v1.3.2/
 * v1.3.3 + harness (0,90 / 1,12 / #27252B / #2E3135 / #3B3844 /
 * #494D54 / 22 dp / 64 dp / 16 dp / 18 dp / 6 dp / spring
 * 0,55-900, 0,5-620, 0,7-800 / crossfade 180 ms / tween warna
 * 260 ms) dan dibuktikan oleh suite penuh + build rilis.
 */
private object Anim {
    // v1.4.8 (penyelarasan motion Material 3, perintah user
    // 04:59): easing bersama diganti dari FastOutSlowInEasing
    // (kurva standar Material 2) ke kurva EMPHASIZED resmi
    // Material 3, cubic-bezier(0.2, 0, 0, 1) — semua tween di
    // aplikasi mewarisi token ini. Durasi transisi layar &
    // ExpandableSection diselaraskan ke tangga durasi M3
    // (250/150/200); durasi komponen terkunci (nav, panel log)
    // TIDAK diubah. Spring tekan/ikon/chevron tetap.
    val Ease: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val Press: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 900f)
    val Pop: SpringSpec<Float> = spring(dampingRatio = 0.5f, stiffness = 620f)
    val Chevron: SpringSpec<Float> = spring(dampingRatio = 0.7f, stiffness = 800f)
}

/**
 * v1.3.3 — Umpan balik tekan bersama: komponen mengecil halus ke
 * [pressedScale] selama dipencet, memantul balik saat dilepas
 * (spring Anim.Press via graphicsLayer — transform murni, nol
 * relayout). Dipakai kartu alat Beranda (0,97) — rasa tekan yang
 * sama dengan tombol navigasi (0,90), versi lebih lembut.
 */
@Composable
private fun Modifier.pressShrink(
    interactionSource: MutableInteractionSource,
    pressedScale: Float,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val shrink by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        animationSpec = Anim.Press,
        label = "pressShrink",
    )
    return this.graphicsLayer {
        scaleX = shrink
        scaleY = shrink
    }
}

@Composable
private fun ExpandableSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    // v1.3.1: penjelasan di balik tombol info (opsional).
    infoTitle: String? = null,
    infoText: String? = null,
    body: @Composable () -> Unit,
) {
    // v1.3.0: kartu tonal Material 3 — surfaceContainer, TANPA
    // border (kedalaman dari hierarki tonal, bukan garis).
    // v1.3.4 (panel P3 selamat dimodifikasi): radius kartu
    // disatukan ke 20 dp — keluarga radius lembut yang sama
    // dengan SectionCard & panel log (bukan 24 dp: di layar
    // 720p A37f radius sebesar itu memakan isi).
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        // v1.4.18 (unslop, pass spacing): padding kartu diselaraskan
        // ke token bersama (CARD_INNER 16 / MD 12 / SM 8) — dulu
        // literal 14/10/10 sendirian di luar skala 4 & token kartu
        // lain. Isi & tinggi baris judul 36.dp tidak berubah.
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.CARD_INNER, vertical = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM),
        ) {
            Row(
                // v1.4.17 (planning ukuran kartu konsisten 6 Des):
                // baris judul dipatok SATU tinggi tetap SEDANG
                // (36.dp) untuk semua seksi — dulu seksi ber-ⓘ
                // 40.dp dan seksi tanpa ⓘ ±24.dp sehingga kartu
                // tertutup beda-beda tinggi. Tampilan ⓘ sendiri
                // TIDAK diubah; wadah barisnya yang diseragamkan.
                modifier = Modifier.fillMaxWidth().height(36.dp).clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (infoText != null) {
                    InfoHint(infoTitle ?: title, infoText)
                }
                // v1.3.3: chevron SATU ikon yang BERPUTAR 180° (rotasi
                // = transform, murah) — bukan tukar ikon mendadak.
                val chevronTurn by animateFloatAsState(
                    if (expanded) 180f else 0f,
                    animationSpec = Anim.Chevron,
                    label = "sectionChevron",
                )
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Close" else "Open",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronTurn },
                )
            }
            // v1.3.3: buka/tutup sekarang fade + tinggi halus.
            // (v0.24 dulu SENGAJA tanpa animasi tinggi karena isi
            // bisa sangat panjang; keputusan itu dibalik sadar di
            // sini atas permintaan user — biayanya dijaga: durasi
            // PENDEK <= 260 ms dan expandVertically mengukur isi
            // SEKALI lalu menganimasikan klip tingginya, bukan
            // mengukur ulang isi di setiap frame.)
            // Panel R2 (P4): AnimatedVisibility berarti isi TIDAK
            // dikomposisi selama seksi tertutup — layar alat
            // membangun & menggulir murah di A37f (teraudit v1.3.4).
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(200, easing = Anim.Ease)) +
                    expandVertically(tween(250, easing = Anim.Ease)),
                exit = fadeOut(tween(150, easing = Anim.Ease)) +
                    shrinkVertically(tween(200, easing = Anim.Ease)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    body()
                }
            }
        }
    }
}

/**
 * v1.3.2 — Navigasi bawah: TOMBOL BERDIRI SENDIRI (spec user
 * 28 Nov 2026, acuan KernelSU-Next + crop Pinterest-nya): TIDAK
 * ada bar/pill penghubung — tiap destinasi tombolnya sendiri,
 * rounded-square radius besar (22 dp), 64 dp, berjarak 16 dp,
 * berkelompok TERPUSAT di bawah (di atas panel log), melayang
 * dengan margin bawah 18 dp + bayangan 6 dp per tombol.
 * Kontainer charcoal #27252B (tema gelap — bawaan aplikasi);
 * tema terang memakai padanan tonal charcoal tetap #2E3135
 * (nilai inverseSurface palet terang cadangan) supaya ikon
 * putih tetap terbaca sebagai komponen terdesain.
 * Ikon PUTIH outline tipis (Icons.Outlined); destinasi AKTIF:
 * ikon FILLED putih + kontainer sedikit lebih terang + ikon
 * sedikit lebih besar — perbedaan halus saja, TANPA indikator
 * pill M3 dan TANPA label teks (contentDescription tetap ada
 * untuk aksesibilitas). Gerak (v1.3.3): tombol MENGECIL ke 0,90
 * selama dipencet lalu memantul balik (spring Anim.Press);
 * filled/outline ber-crossfade (alpha) sambil ikon aktif tumbuh
 * ke 1,12 (spring Anim.Pop); warna kontainer tween 260 ms
 * melandai. Semua transform/alpha — ringan untuk host low-end.
 * (v1.3.0/v1.3.1 memakai SATU pill bersama berisi 3 item —
 * interpretasi itu SALAH menurut klarifikasi user; diganti
 * total di v1.3.2.)
 * v1.3.4: DUA tombol (Beranda + Tentang) — destinasi Cari
 * dihapus atas perintah user; panel AI ronde debat menolak
 * penggantinya (destinasi Log / ikon+sheet pencarian) sebagai
 * kompleksitas tersembunyi. Geometri & warna tombol tidak
 * berubah dari v1.3.2/v1.3.3.
 */
@Composable
private fun FloatingNav(
    current: AppNavLogic.Destination,
    darkTheme: Boolean,
    onSelect: (AppNavLogic.Destination) -> Unit,
) {
    val items = listOf(
        Triple(AppNavLogic.Destination.BERANDA, Icons.Outlined.Home, Icons.Filled.Home),
        Triple(AppNavLogic.Destination.TENTANG, Icons.Outlined.Person, Icons.Filled.Person),
    )
    Row(
        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (item, outlined, filled) ->
            NavButton(item, outlined, filled, current == item, darkTheme) { onSelect(item) }
        }
    }
}

@Composable
private fun NavButton(
    item: AppNavLogic.Destination,
    outlined: ImageVector,
    filled: ImageVector,
    selected: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // v1.3.3: tekan = mengecil ke 0,90, memantul balik (spring).
    val pressScale by animateFloatAsState(
        if (pressed) 0.90f else 1f,
        animationSpec = Anim.Press,
        label = "navPress",
    )
    // Warna kontainer: charcoal spec; aktif sedikit lebih terang.
    val targetColor = when {
        darkTheme && selected -> Color(0xFF3B3844)
        darkTheme -> Color(0xFF27252B)
        selected -> Color(0xFF494D54)
        else -> Color(0xFF2E3135)
    }
    val containerColor by animateColorAsState(
        targetColor,
        animationSpec = tween(260, easing = Anim.Ease),
        label = "navColor",
    )
    // v1.3.3: filled/outline ber-CROSSFADE alpha (bukan tukar
    // mendadak); ikon filled tumbuh tipis dari 0,88; skala ikon
    // aktif 1,12 dengan spring Pop.
    val fillMix by animateFloatAsState(
        if (selected) 1f else 0f,
        animationSpec = tween(180, easing = Anim.Ease),
        label = "navFillMix",
    )
    val iconPop by animateFloatAsState(
        if (selected) 1.12f else 1f,
        animationSpec = Anim.Pop,
        label = "navIconPop",
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.size(52.dp).graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                outlined,
                contentDescription = item.label,
                tint = Color.White,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconPop
                    scaleY = iconPop
                }.alpha(1f - fillMix),
            )
            Icon(
                filled,
                contentDescription = item.label,
                tint = Color.White,
                modifier = Modifier.graphicsLayer {
                    val grow = 0.88f + 0.12f * fillMix
                    scaleX = iconPop * grow
                    scaleY = iconPop * grow
                }.alpha(fillMix),
            )
        }
    }
}

@Composable
private fun LogPanel(
    logs: MutableList<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    sfx: Sfx? = null,
    onExportLog: (() -> Unit)? = null,
    onClearLog: (() -> Unit)? = null,
    // v1.3.4: bagikan log ter-mask (aksi manual user).
    onShareLog: (() -> Unit)? = null,
) {
    // v1.4.17 (planning log 6 Des): Copy DIHAPUS dari panel
    // (user: tidak penting, sudah ada Export & Share) — jalur
    // clipboard-nya ikut dibuang dari komponen ini.
    var logFullScreen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val fsListState = rememberLazyListState()
    // v1.4.17: warna per baris dihitung SEKALI per perubahan log
    // (termasuk pewarisan warna blok EVENT/QUERY ke baris
    // DETAIL di bawahnya) dan dipakai panel biasa + fullscreen.
    val lineColors = logLineColorsThemed(logs)
    LaunchedEffect(logs.size, logFullScreen) {
        if (logFullScreen && logs.isNotEmpty()) fsListState.scrollToItem(logs.size - 1)
    }
    LaunchedEffect(logs.size, expanded) {
        // Lompat langsung ke baris terakhir (tanpa animasi): saat log
        // membanjir (mis. burst Force Fastboot), animasi per baris
        // menumpuk dan bikin UI tersendat.
        if (expanded && logs.isNotEmpty()) listState.scrollToItem(logs.size - 1)
    }
    // Panel bisa dilipat: default tertutup (bar tipis), dibuka/ditutup
    // manual dengan tap atau swipe — tidak ada buka/tutup otomatis.
    // v1.3.3: tween tingginya diperhalus (220 ms, easing bersama
    // Anim.Ease) — tetap tween, BUKAN spring: tinggi adalah relayout
    // dan spring di sini hanya menambah ekor ukur-ulang (keluarga
    // alasan v0.24), tanpa memberi rasa yang lebih baik.
    val panelHeight by animateDpAsState(
        if (expanded) 190.dp else 48.dp,
        animationSpec = tween(220, easing = Anim.Ease),
        label = "logHeight",
    )
    // v1.3.3: chevron berputar (keluarga gerak ExpandableSection).
    val logChevronTurn by animateFloatAsState(
        if (expanded) 180f else 0f,
        animationSpec = Anim.Chevron,
        label = "logChevron",
    )
    Card(
        modifier = Modifier.fillMaxWidth().height(panelHeight).padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        // v1.4.4 (poin 6 — komplain screenshot user 19:03): panel
        // log WAJIB terpisah tegas dari konten di belakangnya.
        // v1.3.0 memakai surfaceContainerHigh rata 0dp — di
        // perangkat panel menyatu dengan kartu di belakangnya &
        // teks tenggelam. Kini: surfaceContainerHighest (tonal
        // paling kontras terhadap surface kartu di belakang) +
        // elevasi 3dp supaya terasa melayang sebagai lapisan
        // sendiri. Tetap solid opak — tidak ada alpha/transparan.
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        // v1.4.4 (poin 9): inset horizontal token MD (dulu 14 liar).
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.MD, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { onExpandedChange(!expanded) }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -6) onExpandedChange(true)
                            if (dragAmount > 6) onExpandedChange(false)
                        }
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    // v1.4.18 (unslop, pass copy): label panel kini sentence
                    // case "Log" tanpa tracking lebar 1,4.sp — dulu "LOG",
                    // tanda uppercase-tracked terakhir di aplikasi.
                    "Log", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!expanded) {
                    val lastLine = logs.lastOrNull() ?: "No activity yet"
                    Text(
                        lastLine.substringAfter("  "), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                        color = if (logs.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else lineColors.lastOrNull() ?: logLineColorThemed(lastLine),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                }
                if (expanded) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onExportLog != null) {
                            TextButton(onClick = { onExportLog() }) {
                                Text("Export", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (onShareLog != null) {
                            TextButton(onClick = { onShareLog() }) {
                                Text("Share", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton(onClick = { logs.clear(); onClearLog?.invoke() }) {
                            Text("Clear", style = MaterialTheme.typography.bodySmall)
                        }
                        // v1.4.17: fullscreen = tombol IKON saja
                        // (perintah user: bukan menu teks).
                        IconButton(onClick = { logFullScreen = true }) {
                            Icon(
                                FullscreenIcon,
                                contentDescription = "Full screen log",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = if (expanded) "Collapse log" else "Expand log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = logChevronTurn },
                )
            }
            if (expanded) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(logs) { idx, line ->
                        Text(
                            line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                            color = lineColors.getOrNull(idx) ?: logLineColorThemed(line),
                        )
                    }
                }
            }
        }
    }
    // v1.4.17: tampilan log BESAR — kartu Dialog ±90% layar
    // dengan margin di semua sisi & sudut rounded 28.dp
    // (shapes.extraLarge), BUKAN fullscreen menutupi semua:
    // scrim + tepi aplikasi asal tetap terlihat. Tutup via X,
    // Back, atau ketuk scrim (onDismissRequest). Font log
    // PERSIS panel biasa — yang berubah hanya wadahnya.
    if (logFullScreen) {
        Dialog(
            onDismissRequest = { logFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.88f),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.MD, vertical = Spacing.MD)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Log", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onExportLog != null) {
                                TextButton(onClick = { onExportLog() }) {
                                    Text("Export", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (onShareLog != null) {
                                TextButton(onClick = { onShareLog() }) {
                                    Text("Share", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            TextButton(onClick = { logs.clear(); onClearLog?.invoke() }) {
                                Text("Clear", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { logFullScreen = false }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Close full screen log",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    LazyColumn(state = fsListState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(logs) { idx, line ->
                            Text(
                                line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                                color = lineColors.getOrNull(idx) ?: logLineColorThemed(line),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * v1.4.13 (planning user 3 Des 2026 16:40 + 17:26): tombol
 * konfirmasi kelas BAHAYA dengan hitungan mundur 5 detik —
 * dipakai dialog flash lk dan dialog Execute Lock BL. Tombol
 * NONAKTIF selama hitungan berjalan (label "Wait Ns…"), aktif
 * sesudahnya dengan label aslinya; hitungan MULAI ULANG tiap
 * kali komponen ini tampil (tiap dialog dibuka). Cancel di
 * dialog induk selalu bisa diketuk sejak detik pertama —
 * komponen ini hanya mengatur tombol konfirmasinya sendiri.
 * Kelas dialog biasa TIDAK memakai komponen ini.
 */
@Composable
private fun DangerCountdownButton(
    label: String,
    onClick: () -> Unit,
    // v1.4.17 (planning Command 6 Des): durasi kini parameter —
    // default 5 detik (lk & Lock BL TIDAK berubah); dialog
    // Slot A/B memakai 3 detik.
    seconds: Int = 5,
) {
    var remaining by remember { mutableStateOf(seconds) }
    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000)
            remaining -= 1
        }
    }
    Button(
        onClick = onClick,
        enabled = remaining == 0,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
    ) {
        Text(if (remaining > 0) "Wait ${remaining}s…" else label)
    }
}

// Dialog konfirmasi bersama untuk command yang digerbang
// CommandGuardLogic (v1.2.1): satu komponen dipakai semua
// titik panggil — command hanya jalan lewat onContinue.
@Composable
private fun GuardedCommandDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
    // v1.4.17: hitungan mundur opsional di tombol konfirmasi
    // (dipakai dialog Slot A/B = 3 detik). Null = perilaku lama
    // persis (tombol biasa, langsung aktif).
    countdownSeconds: Int? = null,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            if (countdownSeconds != null) {
                DangerCountdownButton(label = confirmLabel, onClick = onContinue, seconds = countdownSeconds)
            } else {
                Button(onClick = onContinue) { Text(confirmLabel) }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/**
 * v1.3.1 — Tombol penjelasan bersama (pola spec user): ikon
 * lingkaran bertanda seru KECIL di samping judul fitur/seksi;
 * mengetuknya membuka penjelasan lengkap di ModalBottomSheet
 * Material 3 (bisa ditutup Back / ketuk di luar / geser turun).
 * Warna SENGAJA netral (onSurfaceVariant) — ini info, BUKAN
 * peringatan/error. Teks panjang hasil diet layar tinggal di
 * balik tombol ini; baris keselamatan satu baris tetap tampil
 * langsung di layar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoHint(title: String, text: String) {
    var showSheet by remember { mutableStateOf(false) }
    IconButton(
        onClick = { showSheet = true },
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            Icons.Filled.Info,
            contentDescription = "Info: $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// v1.3.0: ScreenTitle DIHAPUS — judul layar sekarang dibawa
// TopAppBar Material 3 di AioApp.

@Composable
private fun SectionCard(
    title: String,
    // v1.3.1: penjelasan di balik tombol info (opsional).
    infoTitle: String? = null,
    infoText: String? = null,
    body: @Composable () -> Unit,
) {
    // Judul grup polos di LUAR kartu; isi di kartu tonal
    // surfaceContainerLow (v1.3.0: hierarki tonal Material 3).
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 4.dp).weight(1f),
            )
            if (infoText != null) {
                InfoHint(infoTitle ?: title, infoText)
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                body()
            }
        }
    }
}

/**
 * v1.3.4 (panel P5 selamat DIMODIFIKASI): pola keadaan kosong
 * BERSAMA — lingkaran tonal kecil + ikon info netral + SATU baris
 * teks. Teksnya tetap spesifik per konteks (vonis panel: teks
 * generik tunggal menyembunyikan petunjuk diagnosis), yang
 * diseragamkan hanya rupa visualnya supaya layar terasa konsisten
 * dan tidak kaku.
 */
@Composable
private fun EmptyState(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Tab Force Fastboot — menyergap jendela preloader HP yang bootloop dan
// menembakkan string "FASTBOOT", lalu membuktikan hasilnya dengan getvar.
// Mekanisme force-fastboot dari R0rt1z2; penanganan serial CDC ACM dan
// pembersihan endpoint-nya diselaraskan dengan implementasi referensi
// sumber-terbuka github.com/ardiandideyashidiq/force-fastboot-android
// (GPL-3.0) — lihat usb/CdcAcm.kt dan usb/PreloaderBurst.kt.
// ---------------------------------------------------------------------------

private enum class SessionState { IDLE, LISTENING, BURSTING, WAITING_FASTBOOT, SUCCESS, FAILED }

/**
 * v1.4.3: checklist langkah wizard bersama (Full Flash + tahapan
 * lain) — status langkah yang SUDAH ada digambar sebagai baris
 * checklist Material 3: selesai = CheckCircle hijau, berjalan =
 * CircularProgressIndicator kecil, gagal = Close merah, belum =
 * lingkaran abu (border). Murni gambar; state & urutan langkah
 * pemanggil tidak berubah.
 */
@Composable
private fun WizardStepChecklist(
    steps: List<Pair<String, String>>,
    // v1.4.17 (Bootloader rapi): pemanggil boleh menyembunyikan
    // kata status di kanan bila vonisnya sudah tertulis di dalam
    // label — tidak ada lagi info dobel "BELUM" + "Menunggu".
    showStatusText: Boolean = true,
) {
    steps.forEach { (label, status) ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.SM),
        ) {
            when (status) {
                "Done", "Skipped" -> Icon(
                    Icons.Filled.CheckCircle, contentDescription = status,
                    tint = if (status == "Done") StatusOk else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                "Running" -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                "Failed" -> Icon(
                    Icons.Filled.Close, contentDescription = status,
                    tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp),
                )
                else -> Box(
                    modifier = Modifier.size(15.dp).border(
                        2.dp, MaterialTheme.colorScheme.onSurfaceVariant,
                        androidx.compose.foundation.shape.CircleShape,
                    ),
                )
            }
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            if (showStatusText) Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                color = when (status) {
                    "Done" -> StatusOk
                    "Failed" -> StatusBad
                    "Running" -> StatusWarn
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun FlashFileRow(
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

/**
 * Badge "Experimental" (perintah user 2 Des 18:06) — label UI
 * SAJA untuk bagian yang belum tuntas: chip tonal peringatan
 * M3 (tertiaryContainer) + ikon Info. Dipakai di kartu alat
 * BROM di Beranda dan di atas layar BROM. Tidak mengubah
 * logika/perilaku apa pun di tempat pemakaiannya.
 */
@Composable
private fun ExperimentalBadge(compact: Boolean = false) {
    // v1.4.10 (perintah user 3 Des 09:19): varian compact KHUSUS
    // kartu BROM di Beranda — tulisan "Experimental" dinilai
    // kegedean di sana. Teks TIDAK berubah; yang mengecil cuma
    // font (labelSmall), ikon, dan tinggi/padding pill. Pemakaian
    // lain (layar BROM) tetap ukuran standar.
    AssistChip(
        onClick = {},
        modifier = if (compact) Modifier.height(28.dp) else Modifier,
        label = {
            Text(
                "Experimental",
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = {
            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(if (compact) 14.dp else 16.dp))
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
            leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    )
}

/**
 * v1.4.3: stepper tahapan Force Fastboot — enam tahap tetap
 * (ForceStageLogic), tahap aktif digambar sebagai titik besar
 * berwarna status (berdenyut ringan lewat animateFloatAsState
 * pada skala — transform saja, aman A37f), tahap selesai
 * CheckCircle, tahap belum titik abu kecil. Label di bawah
 * titik tahap aktif saja supaya barisnya muat di layar sempit.
 */
@Composable
private fun ForceStageStepper(state: SessionState, readyCaught: Boolean, switchSent: Boolean) {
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
                                .background(
                                    // v1.4.17: nonaktif di terang
                                    // pakai outline #747474 (bukan
                                    // alpha pucat); gelap persis lama.
                                    if (isDarkScheme()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outline
                                ),
                        )
                    }
                }
                if (i < ForceStageLogic.STAGE_LABELS.lastIndex) {
                    Box(
                        modifier = Modifier.weight(1f).height(2.dp)
                            .background(
                                if (ForceStageLogic.stageDone(i, active, success) || (success && i < active))
                                    StatusOk
                                else if (isDarkScheme()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                else MaterialTheme.colorScheme.outline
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
private fun ForceScreen(
    usbManager: UsbManager,
    scope: CoroutineScope,
    addLog: (String) -> Unit,
    sfx: Sfx,
    // v1.4.3: jembatan ke Flasher sesudah Force Fastboot sukses.
    onOpenFlasher: () -> Unit = {},
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(SessionState.IDLE) }
    var statusDetail by remember { mutableStateOf("Press Start, then plug in the bootlooping target phone via OTG.") }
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
                statusDetail = "Not caught in this cycle. Still listening — the bootloop gives another chance."
                addLog("Fastboot did not appear within 45 seconds. Back to listening.")
            }
        }
    }

    suspend fun handleFastboot(device: UsbDevice, gen: Int) {
        deviceInfo = "${MtkDevices.idString(device)} • FASTBOOT"
        addLog("Fastboot device detected. Opening connection...")
        val connection = usbManager.openDevice(device)
        if (connection == null) {
            addLog("Failed to open the fastboot device.")
            state = SessionState.FAILED
            statusDetail = "Fastboot connection failed to open. Try unplugging and replugging the cable."
            return
        }
        val client = FastbootClient(connection) { addLog(it) }
        try {
            if (client.open(device)) {
                // Perangkat ini baru beralih dari preloader: bersihkan state
                // endpoint (data toggle basi) sebelum getvar pertama,
                // mengikuti implementasi referensi force-fastboot.
                withContext(Dispatchers.IO) { client.resetEndpointsAfterForceFastboot() }
                addLog("Asking for version-bootloader, current-slot, max-download-size...")
                val vars = withContext(Dispatchers.IO) { client.queryBasics() }
                // v1.3.0 (audit H4): sesi sudah diganti user
                // (Berhenti/Mulai) selagi getvar berjalan — hasil
                // generasi lama tidak menulis state sesi baru.
                if (gen != sessionGen) {
                    addLog("Force Fastboot: getvar results from the previous session discarded (session replaced).")
                    return
                }
                if (vars.isNotEmpty()) {
                    fastbootVars = vars
                    state = SessionState.SUCCESS
                    statusDetail = "The target device entered fastboot and answers commands."
                    addLog("SUCCESS: device answered getvar.")
                    History.record(context, "Force Fastboot", MtkDevices.idString(device), true)
                } else {
                    state = SessionState.FAILED
                    statusDetail = "Device entered fastboot but does not answer getvar."
                    addLog("Device did not answer any getvar.")
                }
            } else {
                if (gen == sessionGen) {
                    state = SessionState.FAILED
                    statusDetail = "Fastboot interface could not be opened."
                }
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
        statusDetail = "Racing the preloader window. Do not unplug the cable."
        addLog("MediaTek preloader appeared (${MtkDevices.idString(device)}). Starting FASTBOOT burst...")
        sfx.usbConnect() // v1.4.12: bunyi preloader tertangkap di Force Fastboot (debounce di Sfx — attach yang sama tidak bunyi dua kali)
        val connection = usbManager.openDevice(device)
        if (connection == null) {
            addLog("Failed to open the preloader connection.")
            state = SessionState.LISTENING
            statusDetail = "Preloader connection failed; still listening for the next cycle."
            return
        }
        val burst = PreloaderBurst { msg ->
            if (msg.contains("READY caught at")) readyCaught = true
            if (msg.contains("full switch sequence sent")) switchSent = true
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
                    addLog("Device dropped after ${result.sentCount} shots — an indication it rebooted itself.")
                    if (state == SessionState.BURSTING && gen == sessionGen) {
                        state = SessionState.WAITING_FASTBOOT
                        statusDetail = "Waiting for the device to reappear as fastboot."
                        // v1.3.0 (audit H4): timer hanya boleh
                        // menulis bila generasinya masih hidup —
                        // kini di armWaitFastbootTimer bersama.
                        armWaitFastbootTimer(gen)
                    }
                }
                is PreloaderBurst.Result.NoWritableInterface -> {
                    addLog("Failed: ${result.reason}")
                    state = SessionState.FAILED
                    statusDetail = "Preloader detected but no usable interface."
                }
                is PreloaderBurst.Result.Cancelled -> {
                    addLog("Burst stopped after ${result.sentCount} shots.")
                    if (state == SessionState.BURSTING) {
                        state = SessionState.FAILED
                        statusDetail = "Burst time ran out (120 seconds) with no result."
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
            addLog("Requesting USB permission for ADB device ${MtkDevices.idString(device)}...")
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
                addLog("ADB device detected (${MtkDevices.idString(device)}). Trying to reboot to bootloader via ADB...")
                val connection = usbManager.openDevice(device)
                if (connection == null) {
                    addLog("ADB connection failed to open; this device is skipped for this session.")
                    return@launch
                }
                val client = AdbClient(connection, { addLog(it) }, context)
                try {
                    val opened = withContext(Dispatchers.IO) { client.open(device) }
                    if (!opened) {
                        addLog("ADB interface could not be opened; this device is skipped for this session.")
                        return@launch
                    }
                    val connected = withContext(Dispatchers.IO) { client.connect() }
                    if (!connected) {
                        addLog("ADB not connected (debugging permission on the target screen may not have been granted yet); this device is skipped for this session.")
                        return@launch
                    }
                    val ok = withContext(Dispatchers.IO) { client.reboot("reboot:bootloader") }
                    if (ok) {
                        addLog("reboot:bootloader command sent via ADB.")
                        if (gen == sessionGen) {
                            state = SessionState.WAITING_FASTBOOT
                            statusDetail = "Waiting for the device to reappear as fastboot."
                            armWaitFastbootTimer(gen)
                        }
                    } else {
                        addLog("Device did not accept reboot:bootloader via ADB.")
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
            addLog("Requesting USB permission for ${MtkDevices.idString(device)}...")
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
                        addLog("BROM device detected in Force Fastboot. The hard-brick path is in the BROM tools.")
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
                        addLog("USB permission granted.")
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
                        addLog("USB permission denied (attempt $attempts/${ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS}).")
                        if (attempts < ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS) {
                            scope.launch {
                                delay(ForceFastbootLogic.PERMISSION_COOLDOWN_MS)
                                val now = System.currentTimeMillis()
                                if (state != SessionState.IDLE &&
                                    ForceFastbootLogic.shouldReRequestPermission(attempts, deniedAt, now)
                                ) {
                                    addLog("Re-requesting USB permission for ${MtkDevices.idString(device)}...")
                                    permissionRequestedAt[key] = now
                                    requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION)
                                }
                            }
                        } else {
                            addLog("USB permission denied ${ForceFastbootLogic.MAX_PERMISSION_ATTEMPTS}x — stopped asking. Grant USB permission so Force Fastboot can work.")
                        }
                    } else {
                        addLog("USB permission denied.")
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
        SessionState.LISTENING -> "Listening…"
        SessionState.BURSTING -> "Sending FASTBOOT…"
        SessionState.WAITING_FASTBOOT -> "Waiting for fastboot…"
        SessionState.SUCCESS -> "FASTBOOT ACTIVE"
        SessionState.FAILED -> "Not successful yet"
    }
    // v1.4.13 (planning user 3 Des 17:32–17:33): warna status per
    // fase — Memantau & memburu READY (LISTENING) KUNING sesuai
    // permintaan inti user; Mengirim switch & menunggu fastboot
    // (BURSTING/WAITING_FASTBOOT) biru aksen M3 (kerja berjalan);
    // Standby abu netral; sukses hijau; gagal merah. Yang berubah
    // hanya warna teks judul status + titiknya.
    // v1.4.17 (planning tema terang 6 Des — HANYA cabang terang
    // yang berubah; nilai GELAP persis sebelumnya): semua warna
    // status kini lewat akses bertema — IDLE terang =
    // onSurfaceVariant, LISTENING terang = amber gelap warning,
    // SUCCESS/FAILED = pasangan statusOkText/statusBadText,
    // BURSTING/WAITING = biru kerja bertema eksplisit (bukan
    // primary monokrom yang di terang jadi nyaris hitam).
    val statusColor = when (state) {
        SessionState.IDLE -> if (isDarkScheme()) Color(0xFFA6A6A6) else MaterialTheme.colorScheme.onSurfaceVariant
        SessionState.LISTENING -> if (isDarkScheme()) StatusWarn else warningAmberText()
        SessionState.BURSTING, SessionState.WAITING_FASTBOOT -> workBlueText()
        SessionState.SUCCESS -> statusOkText()
        SessionState.FAILED -> statusBadText()
    }
    val listening = state != SessionState.IDLE

    // Kartu status hero: satu kartu tonal, titik status berwarna +
    // judul besar (v1.3.0: tanpa border, judul layar di TopAppBar).
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (isDarkScheme()) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer),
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
            colors = CardDefaults.cardColors(containerColor = if (isDarkScheme()) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer),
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
                statusDetail = "Waiting for the MediaTek preloader to appear. Plug in the bootlooping target phone."
                addLog("Force Fastboot session started. Listening for a bootlooping MTK device...")
                usbManager.deviceList.values.filter { MtkDevices.isKnown(it) }.forEach { handleDevice(it) }
            } else {
                state = SessionState.IDLE
                statusDetail = "Press Start, then plug in the bootlooping target phone via OTG."
                addLog("Force Fastboot session stopped.")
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
            Text("Continue to Flash", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    // v1.3.1 (diet teks): teks penjelasan di bawah tombol DIPOTONG —
    // statusDetail di kartu status sudah menyatakan hal yang sama
    // sesuai keadaan sesi.
}

// ---------------------------------------------------------------------------
// Tab Flasher — menulis partisi lewat protokol fastboot standar.
// Untuk memulihkan P661N yang stuck logo / recovery mati: flash vendor_boot
// dan boot bawaan stok, atau vendor bila perlu.
// ---------------------------------------------------------------------------

// Partisi fisik yang benar-benar ada di firmware stok P661N (MT6833) dan bisa
// ditulis bootloader fastboot. Partisi logis di dalam super (system/product)
// tidak dimasukkan: itu wilayah fastbootd, bukan fastboot bootloader —
// memasukkannya ke daftar hanya akan jadi fitur bohong.
private val FLASH_PARTITIONS = listOf(
    "vendor_boot", "boot", "vendor", "super", "dtbo",
    "vbmeta", "vbmeta_system", "vbmeta_vendor", "logo", "lk",
)

// Partisi berslot A/B. Bukti dari fstab perangkat sendiri
// (fstab.mt6833 di device tree P661N): boot, vbmeta_system, vbmeta_vendor
// berflag slotselect; vendor_boot, dtbo, vbmeta, vendor mengikuti skema A/B
// yang sama. super, logo, lk TIDAK berslot (lk pasangannya lk2, bukan lk_b).
// Daftar ini hanya cadangan: bila perangkat menjawab getvar has-slot,
// jawaban perangkat yang dipakai.
private val SLOTTED_PARTITIONS = setOf(
    "boot", "vendor_boot", "dtbo", "vbmeta", "vbmeta_system", "vbmeta_vendor", "vendor",
)
private val ERASE_PARTITIONS = listOf("userdata", "cache", "metadata")

private fun queryDisplayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx) ?: "image.img"
        }
    }
    return uri.lastPathSegment ?: "image.img"
}

private fun querySize(context: Context, uri: Uri): Long {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && !c.isNull(idx)) return c.getLong(idx)
        }
    }
    return context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
}

private fun formatSize(bytes: Long): String = when {
    bytes < 0 -> "unknown size"
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1048576.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes bytes"
}

// File terakhir dipakai (fitur 24 Nov 2026): URI + nama + ukuran disimpan
// di SharedPreferences, izin baca dipertahankan (takePersistableUriPermission)
// supaya bisa dipakai lagi tanpa memilih ulang di file manager.
private fun saveRecent(context: Context, key: String, uri: Uri, name: String, size: Long) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: Exception) {
    }
    context.getSharedPreferences("aio_prefs", Context.MODE_PRIVATE).edit()
        .putString("${key}_uri", uri.toString())
        .putString("${key}_name", name)
        .putLong("${key}_size", size)
        .apply()
}

private data class RecentFile(val uri: Uri, val name: String, val size: Long)

private fun loadRecent(context: Context, key: String): RecentFile? {
    val prefs = context.getSharedPreferences("aio_prefs", Context.MODE_PRIVATE)
    val uriStr = prefs.getString("${key}_uri", null) ?: return null
    val name = prefs.getString("${key}_name", null) ?: return null
    val size = prefs.getLong("${key}_size", -1L)
    if (size < 0) return null
    val uri = Uri.parse(uriStr)
    return try {
        context.contentResolver.openInputStream(uri)?.close()
        RecentFile(uri, name, size)
    } catch (_: Exception) {
        null
    }
}

// Pemetaan file firmware (fitur 24 Nov 2026): memetakan file .img di
// satu folder firmware stok ke 10 partisi fisik P661N. Awalnya ini
// mesin jalur "Flash Full Firmware" (v0.19); jalur itu DIPENSIUNKAN
// di v1.0 (lihat catatan di FlasherScreen), tetapi pemetaan + hasil
// scan foldernya tetap dipakai wizard Upgrade Firmware. JUJUR
// BATASNYA: preloader TIDAK masuk daftar — bootloader fastboot
// tidak bisa menimpa preloader (itu wilayah BROM+DA).
private data class FirmwareFile(val partition: String, val name: String, val uri: Uri, val size: Long)

private val FIRMWARE_FILES: List<Pair<String, List<String>>> = listOf(
    "lk" to listOf("lk.img", "lk.bin"),
    "logo" to listOf("logo.img", "logo.bin"),
    "dtbo" to listOf("dtbo.img"),
    "boot" to listOf("boot.img"),
    "vendor_boot" to listOf("vendor_boot.img"),
    "vendor" to listOf("vendor.img"),
    "super" to listOf("super.img"),
    "vbmeta" to listOf("vbmeta.img"),
    "vbmeta_system" to listOf("vbmeta_system.img"),
    "vbmeta_vendor" to listOf("vbmeta_vendor.img"),
)

private fun scanFirmwareFolder(context: Context, treeUri: Uri): Map<String, FirmwareFile> {
    val found = mutableMapOf<String, FirmwareFile>()
    try {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri)
        )
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
            ),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val byName = mutableMapOf<String, Pair<Uri, Long>>()
            while (c.moveToNext()) {
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                byName[name.lowercase(Locale.US)] = docUri to size
            }
            for ((partition, names) in FIRMWARE_FILES) {
                for (n in names) {
                    val hit = byName[n.lowercase(Locale.US)] ?: continue
                    found[partition] = FirmwareFile(partition, n, hit.first, hit.second)
                    break
                }
            }
        }
    } catch (_: Exception) {
    }
    return found
}

// ---------------------------------------------------------------------------
// Scan folder firmware diperluas (v0.22, Cara Grup): daftar SEMUA file
// di root folder + isi subfolder "Global" (di sanalah super.img kedua
// paket stok P661N tinggal). Klasifikasinya logika murni di
// GroupMethodLogic (classifyFirmwareFolder) supaya bisa diuji offline.
// ---------------------------------------------------------------------------

private data class FolderEntryWithUri(val relPath: String, val name: String, val uri: Uri, val size: Long)

private data class ChildDoc(val docId: String, val name: String, val size: Long, val isDir: Boolean)

private fun listChildDocs(context: Context, treeUri: Uri, parentDocId: String): List<ChildDoc> {
    val out = mutableListOf<ChildDoc>()
    try {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
                val mime = if (mimeIdx >= 0 && !c.isNull(mimeIdx)) c.getString(mimeIdx) else null
                out.add(ChildDoc(docId, name, size, mime == DocumentsContract.Document.MIME_TYPE_DIR))
            }
        }
    } catch (_: Exception) {
    }
    return out
}

private fun scanFolderEntries(context: Context, treeUri: Uri): List<FolderEntryWithUri> {
    val out = mutableListOf<FolderEntryWithUri>()
    val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    for (child in listChildDocs(context, treeUri, rootId)) {
        if (child.isDir) {
            // Hanya subfolder Global yang dibaca isinya (super kedua).
            if (child.name.equals("global", ignoreCase = true)) {
                for (sub in listChildDocs(context, treeUri, child.docId)) {
                    if (sub.isDir) continue
                    out.add(
                        FolderEntryWithUri(
                            "Global/${sub.name}", sub.name,
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, sub.docId),
                            sub.size,
                        )
                    )
                }
            }
        } else {
            out.add(
                FolderEntryWithUri(
                    child.name, child.name,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId),
                    child.size,
                )
            )
        }
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlasherScreen(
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
        addLog("Cancellation requested — Flasher operation stopped cooperatively: job cancelled, connection NOT closed until the operation has fully stopped.")
        job.cancel()
        scope.launch {
            job.join()
            busy = false
            progress = null
            History.record(context, "Flasher", "Operation cancelled by user while busy (back button)", false)
            addLog("Flasher operation stopped — safe to go back / disconnect now.")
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
    // v1.4.15 (keputusan user 6 Des 2026): Full Flash jadi SATU alur
    // Scatter ala AUP — pemilih tiga metode (Scatter / Lock BL Prep /
    // Vbmeta Off) DIPENSIUNKAN dari seksi ini. Mesin GroupMethodLogic
    // & UpFwLogic tetap hidup (gerbang Lock BL & riwayat sesi
    // memakainya); yang hilang hanya pintunya dari seksi Full Flash.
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
    var upFwStepStatus = remember { mutableStateListOf("Waiting", "Waiting", "Waiting", "Waiting") }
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
    // v1.4.16 (revisi arah user): state centang format data
    // DIHAPUS — Full Flash tidak lagi punya centang format sama
    // sekali (99% AUP; userdata = entri scatter biasa).
    // v1.4.15: daftar centang ala AUP menggantikan tiga sakelar
    // bawaan-OFF lama (tkv/tranfs/persist). scChecklist = baris per
    // entri scatter; scSelectedKeys = kunci baris yang tercenang.
    // Seleksi di-reset ke bawaan (semua FLASHABLE tercenang) hanya
    // bila scatter/folder berganti — dilacak scSelectionKey.
    var scChecklist by remember { mutableStateOf<List<ScatterChecklistRow>>(emptyList()) }
    var scSelectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var scSelectionKey by remember { mutableStateOf<String?>(null) }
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
    // v1.4.16: gerbang 2 Lock BL dari sesi Scatter — meniru pola
    // gfDoneOk/gfGateKey v1.3.0 (audit B3): kunci perangkat dicatat
    // saat sesi Scatter selesai sukses; scOdmComplete true hanya
    // bila langkah yang selesai benar-benar mem-flash odm +
    // odm_dlkm (syarat v0.27 Cara Grup).
    var scGateKey by remember { mutableStateOf<String?>(null) }
    var scOdmComplete by remember { mutableStateOf(false) }
    // v1.4.16 (kelengkapan AUP — flash_all.bat): sumber daftar
    // Full Flash bisa scatter (bawaan) atau flash_all.bat bila
    // paket memuatnya; pemilih sumber tampil hanya bila keduanya
    // ada. Ini pemilih SUMBER file, bukan pemilih metode.
    var ffUseBat by remember { mutableStateOf(false) }
    var batText by remember { mutableStateOf<String?>(null) }
    // v1.4.16 (screenshot AUP): nama file firmware termuat
    // (scatter / flash_all.bat) + opsi Auto Reboot (radio AUP di
    // bawah tabel; tafsir: selesai sukses → fastboot reboot).
    var scScatterFileName by remember { mutableStateOf<String?>(null) }
    var batFileName by remember { mutableStateOf<String?>(null) }
    var ffAutoReboot by remember { mutableStateOf(false) }
    var batRows by remember { mutableStateOf<List<BatChecklistRow>>(emptyList()) }
    var batSelectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batSelectionKey by remember { mutableStateOf<String?>(null) }
    var batPlanDialog by remember { mutableStateOf(false) }
    var batRiskCheck by remember { mutableStateOf(false) }
    var batStepStatus = remember { mutableStateListOf<String>() }
    var batAwaitingSuper by remember { mutableStateOf(false) }
    var batPendingSteps by remember { mutableStateOf<List<BatStep>>(emptyList()) }
    var batStepsDone by remember { mutableStateOf(0) }
    var batStepsTotal by remember { mutableStateOf(0) }
    var batProgress by remember { mutableStateOf<Float?>(null) }
    var batCurrent by remember { mutableStateOf<String?>(null) }
    var batDoneOk by remember { mutableStateOf(false) }
    // v1.4.16 (kelengkapan AUP — pilih ulang file per baris):
    // override file per baris daftar centang scatter, dikunci oleh
    // kunci baris; entri pengganti hidup di scExtraEntries supaya
    // bisa dialirkan scEntryFor.
    var scFileOverrides by remember { mutableStateOf<Map<String, FolderEntryWithUri>>(emptyMap()) }
    var scExtraEntries by remember { mutableStateOf<List<FolderEntryWithUri>>(emptyList()) }
    var scRepickKey by remember { mutableStateOf<String?>(null) }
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
    // v1.4.16: padanan Scatter untuk gerbang 2 (fungsi murni
    // scatterGate2SessionValid di GroupMethodLogic — terikat kunci
    // perangkat persis pola effGfDone).
    val effScDone = scatterGate2SessionValid(scDoneOk, scGateKey, connectedDeviceKey)
    val effScOdm = effScDone && scOdmComplete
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
            if (!quiet) addLog("Not connected to fastboot yet — press 'Connect to Fastboot' first.")
            return null
        }
        val stillThere = connectedName != null && usbManager.deviceList.values.any {
            MtkDevices.classify(it) == MtkDevices.Mode.FASTBOOT &&
                it.deviceName == connectedName
        }
        if (!stillThere) {
            disconnect()
            if (!quiet) addLog("Device is no longer connected (left fastboot / cable unplugged). Reconnect.")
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
            addLog("Flasher: no fastboot device connected. Get the target into fastboot first (the Force FB tab can help).")
            return
        }
        if (!usbManager.hasPermission(device)) {
            addLog("Flasher: requesting USB permission...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_FLASH)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("Flasher: failed to open the fastboot connection.")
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
            addLog("Flasher connected to ${MtkDevices.idString(device)}.")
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
            addLog("Flasher: fastboot interface could not be opened.")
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
            addLog("CANCELLED: super RAW ${formatSize(size)} exceeds max-download-size (${formatSize(maxDl)}). Not force-sent.")
            return false
        }
        // v1.4.10 (audit #3): parse ukuran partisi lewat
        // PreflightLogic.parsePartitionSize (desimal + hex 0x..),
        // sama seperti jalur flash manual — bukan toLongOrNull polos.
        val partSize = withContext(Dispatchers.IO) { PreflightLogic.parsePartitionSize(fb.getVar("partition-size:$target")) }
        if (partSize != null && partSize > 0 && size > partSize) {
            addLog("CANCELLED: super (${formatSize(size)}) is larger than partition $target (${formatSize(partSize)}).")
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
            addLog("Super: device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
            val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
            if (rebootOk) {
                addLog("Super: target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then repeat the super flash — the file is NOT sent now.")
                return false
            }
            addLog("Super: reboot-fastboot rejected/failed — trying to send in fastboot mode now (as-is).")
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
            addLog(if (ok) "FLASH SUCCESSFUL: super (sparse, all chunks)" else "FLASH FAILED: super (sparse)")
            ok
        } else {
            val ok = flashRawSuperChecked(fb, "super", size, { context.contentResolver.openInputStream(uri) }) { sent ->
                if (size > 0) onPct(sent.toFloat() / size)
            }
            addLog(if (ok) "FLASH SUCCESSFUL: super (raw)" else "FLASH FAILED: super (raw)")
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
            addLog("Sideload: no ADB device connected. The target must already be in recovery, menu 'Apply update from ADB'.")
            return
        }
        if (!usbManager.hasPermission(device)) {
            addLog("Sideload: requesting USB permission...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_ADB)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("Sideload: failed to open the ADB connection.")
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
                addLog("Sideload: ready. Select a .zip file then send.")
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
            addLog("$label: no ADB device connected. Enable USB debugging on the target, or enter fastboot manually (Vol Down + Power).")
            return
        }
        if (!usbManager.hasPermission(device)) {
            pendingAdbReboot = Triple(label, service, leaveAfter)
            addLog("$label: requesting USB permission...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_ADB)
            return
        }
        busy = true
        scope.launch {
            val conn = withContext(Dispatchers.IO) { usbManager.openDevice(device) }
            if (conn == null) {
                addLog("$label: failed to open the ADB connection.")
                busy = false
                return@launch
            }
            val adb = AdbClient(conn, { addLog(it) }, context)
            val ok = withContext(Dispatchers.IO) {
                if (!adb.open(device)) {
                    false
                } else if (!adb.connect("Device is asking for ADB debugging permission (AUTH). Check the target screen and allow this device, then press the button again.")) {
                    adb.close()
                    false
                } else {
                    adb.reboot(service)
                }
            }
            adb.close()
            conn.close()
            addLog(if (ok) "$label: OK (via ADB)." else "$label: FAILED (via ADB).")
            History.record(context, label, service, ok)
            if (ok && leaveAfter) disconnect()
            busy = false
        }
    }

    DisposableEffect(Unit) {
        val receiver = registerUsbReceiver(context, listOf(ACTION_USB_PERMISSION_FLASH)) { intent ->
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                addLog("Flasher: USB permission granted.")
                connect()
            } else {
                addLog("Flasher: USB permission denied.")
            }
        }
        val adbReceiver = registerUsbReceiver(context, listOf(ACTION_USB_PERMISSION_ADB)) { intent ->
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                val pending = pendingAdbReboot
                if (pending != null) {
                    pendingAdbReboot = null
                    addLog("USB permission granted.")
                    adbReboot(pending.first, pending.second, pending.third)
                } else {
                    addLog("Sideload: USB permission granted.")
                    adbConnect()
                }
            } else {
                pendingAdbReboot = null
                addLog("USB permission denied.")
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
                if (sparse) addLog("Sparse file detected (expansion ${expanded?.let { formatSize(it) } ?: "?"}). Pre-flight uses the expanded size.")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            // Penegakan aturan user: flasher partisi KHUSUS file .img.
            // File lain ditolak di sini, sebelum sempat menyentuh perangkat.
            if (!name.lowercase(Locale.US).endsWith(".img")) {
                pickError = "Rejected: \"$name\" is not an .img file. The partition flasher only accepts .img images."
                pickedUri = null
                pickedName = ""
                pickedSize = -1L
                addLog("File rejected (not .img): $name")
            } else {
                pickError = null
                sizeError = null
                pickedUri = uri
                pickedName = name
                pickedSize = querySize(context, uri)
                computePickedMeta(uri)
                saveRecent(context, "recent_img", uri, name, pickedSize)
                recentImg = RecentFile(uri, name, pickedSize)
                addLog("File selected: $pickedName (${formatSize(pickedSize)})")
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
                zipError = "Rejected: \"$name\" is not a .zip file. Sideload only accepts .zip update packages."
                zipUri = null
                zipName = ""
                zipSize = -1L
                addLog("Sideload file rejected (not .zip): $name")
            } else {
                zipError = null
                zipUri = uri
                zipName = name
                zipSize = querySize(context, uri)
                saveRecent(context, "recent_zip", uri, name, zipSize)
                recentZip = RecentFile(uri, name, zipSize)
                addLog("Sideload file selected: $zipName (${formatSize(zipSize)})")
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
            scChecklist = emptyList()
            return
        }
        // v1.0 (H): periksa petunjuk model yang benar-benar terbaca
        // dari paket (teks scatter + nama file) untuk dry-run.
        scPackageCheck = packageModelCheck(rootText, firmwareEntries.map { it.name })
        val all = firmwareEntries.map { FolderEntry(it.relPath, it.name, it.size) }
        val rootFiles = all.filter { !it.relPath.contains('/') }
            .associateBy { it.name.lowercase(Locale.US) }.toMutableMap()
        val globalFiles = all.filter { it.relPath.startsWith("Global/") }
            .associateBy { it.name.lowercase(Locale.US) }.toMutableMap()
        // v1.4.16: terapkan override pilih-ulang-file per baris
        // (baris dari rebuild sebelumnya memberi tahap + nama file
        // asal baris itu) ke peta file SEBELUM daftar centang &
        // rencana disusun — ukuran & langkah baris itu mengikuti
        // file pengganti, partisi tujuan tidak berubah.
        if (scFileOverrides.isNotEmpty()) {
            val prevRows = scChecklist.associateBy { it.key }
            for ((rowKey, ov) in scFileOverrides) {
                val row = prevRows[rowKey] ?: continue
                val base = row.fileName?.substringAfterLast('/')?.lowercase(Locale.US) ?: continue
                val fe = FolderEntry(ov.relPath, ov.name, ov.size)
                if (row.stage == 2) globalFiles[base] = fe else rootFiles[base] = fe
            }
        }
        val slotted = SCATTER_DEFAULT_SLOTTED +
            slotSupport.filterValues { it }.keys.map { it.lowercase(Locale.US) }
        val rootEntries = parseScatter(rootText)
        val globalEntries = scGlobalScatterText?.let { parseScatter(it) }
        // v1.4.15: daftar centang ala AUP dari entri scatter yang
        // sama. Seleksi user dipertahankan selama scatter & isi
        // folder tidak berubah (rebuild dari centang / cek slot /
        // format data tidak meresetnya); folder/scatter baru =
        // seleksi kembali ke bawaan AUP (semua yang bisa di-flash
        // tercenang, preloader tidak pernah).
        scChecklist = buildScatterChecklist(rootEntries, globalEntries, rootFiles, globalFiles)
        val selKey = "${rootText.hashCode()}:${scGlobalScatterText.hashCode()}:" +
            firmwareEntries.joinToString("|") { "${it.relPath}:${it.size}" }
        if (selKey != scSelectionKey) {
            scSelectionKey = selKey
            scSelectedKeys = defaultScatterSelection(scChecklist)
        }
        scPlan = buildScatterPlan(
            rootEntries,
            globalEntries,
            rootFiles, globalFiles, slotted,
            // v1.4.16: formatData selalu false dari seksi Full
            // Flash — tidak ada erase userdata/metadata yang jalan
            // dari sini; userdata hanya ter-flash sebagai entri
            // scatter tercenang biasa.
            includeTkv = false, includeTranfs = false, false,
            selectedKeys = scSelectedKeys,
        )
        // v1.3.0 (audit B6): reset status jalan HANYA bila tidak ada
        // wizard yang sedang berhenti sopan menunggu fastbootd —
        // dulu menyusun ulang rencana di tengah jeda menghapus
        // langkah tertunda + tombol Lanjutkan-nya.
        if (!busy && !scAwaitingSuper) {
            scStepStatus.clear()
            scDoneOk = false
            scGateKey = null
            scOdmComplete = false
            scAwaitingSuper = false
            scPendingSteps = emptyList()
        }
    }

    /** Menyusun daftar centang flash_all.bat dari teks bat + peta
     *  file folder. Seleksi dipertahankan selama isi folder sama;
     *  folder baru = kembali ke bawaan (semua yang bisa di-flash
     *  tercenang, preloader tidak pernah). */
    fun rebuildBatChecklist() {
        val text = batText
        if (text == null) {
            batRows = emptyList()
            return
        }
        val all = firmwareEntries.map { FolderEntry(it.relPath, it.name, it.size) }
        val byRel = all.associateBy { it.relPath.lowercase(Locale.US) }
        val byName = all.associateBy { it.name.lowercase(Locale.US) }
        batRows = buildBatChecklist(parseFlashAllBat(text), byRel, byName)
        val selKey = "${text.hashCode()}:" + firmwareEntries.joinToString("|") { "${it.relPath}:${it.size}" }
        if (selKey != batSelectionKey) {
            batSelectionKey = selKey
            batSelectedKeys = defaultBatSelection(batRows)
        }
        if (!busy && !batAwaitingSuper) {
            batStepStatus.clear()
            batDoneOk = false
            batAwaitingSuper = false
            batPendingSteps = emptyList()
        }
    }

    /** Pemilih file tunggal untuk pilih-ulang file per baris
     *  daftar centang scatter (fitur AUP: klik baris → pilih file
     *  lokal). Baris preloader tidak pernah membuka pemilih ini. */
    val scFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rowKey = scRepickKey
        scRepickKey = null
        if (uri != null && rowKey != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            var pickedName = "file.img"
            var pickedSize = -1L
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val nameIdx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (c.moveToFirst()) {
                        if (nameIdx >= 0) pickedName = c.getString(nameIdx) ?: pickedName
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) pickedSize = c.getLong(sizeIdx)
                    }
                }
            } catch (_: Exception) {
            }
            if (pickedSize < 0) {
                pickedSize = try {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().size.toLong() } ?: -1L
                } catch (_: Exception) {
                    -1L
                }
            }
            if (pickedSize >= 0) {
                val entry = FolderEntryWithUri(
                    relPath = "repick/${rowKey.hashCode()}/$pickedName",
                    name = pickedName, uri = uri, size = pickedSize,
                )
                scFileOverrides = scFileOverrides + (rowKey to entry)
                scExtraEntries = scExtraEntries.filter { it.relPath != entry.relPath } + entry
                addLog("Full Flash: row file replaced → $pickedName (${formatSize(pickedSize)}). Destination partition unchanged.")
                rebuildScatterPlan()
            } else {
                addLog("Full Flash: replacement file size could not be read — row unchanged.")
            }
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
            addLog("Firmware folder selected: $firmwareFolder (${firmwareFiles.size} of 10 partition files found).")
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
            scGateKey = null
            scOdmComplete = false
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
            for (i in upFwStepStatus.indices) upFwStepStatus[i] = "Waiting"
            upFwProgress = null
            upFwCurrent = null
            upFwResumeStep = 0
            upFwConfirm = false
            scProgress = null
            scCurrent = null
            addLog(
                "Lock BL Prep: ${scan.slotted.size}/${GROUP_SLOTTED_PARTITIONS.size} slotted partitions found" +
                    (if (scan.missingOdm.isNotEmpty()) " (without ${scan.missingOdm.joinToString(" & ")})" else "") +
                    ", outer super=${if (scan.superOuter != null) "present" else "absent"}, " +
                    "inner super in Global=${if (scan.superInner != null) "present" else "absent"}."
            )
            if (scan.skipped.isNotEmpty()) {
                addLog("Skipped per group method (not flashed): ${scan.skipped.joinToString(", ") { it.relPath }}")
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
                    "Scatter: root=${rootScatterEntry.name}${if (scRootScatterText != null) "" else " (FAILED to read)"}, " +
                        "Global=${globalScatterEntry?.name ?: "absent"}."
                )
            } else {
                addLog("Scatter: no scatter file in this folder's root — the Full Flash Scatter feature cannot be used for this folder.")
            }
            // v1.4.16: flash_all.bat di root folder = sumber daftar
            // alternatif (pola AUP). Folder baru: override file per
            // baris gugur, sumber kembali ke bawaan (scatter bila
            // ada, selain itu bat).
            scFileOverrides = emptyMap()
            scExtraEntries = emptyList()
            val batEntry = entries.firstOrNull {
                !it.relPath.contains('/') && it.name.equals("flash_all.bat", ignoreCase = true)
            }
            batText = readDocText(batEntry)
            batFileName = batEntry?.name
            scScatterFileName = rootScatterEntry?.name
            if (batEntry != null) {
                addLog("flash_all.bat: ${batEntry.name} ${if (batText != null) "read — used as the alternative list source." else "FAILED to read."}")
            }
            ffUseBat = scRootScatterText == null && batText != null
            rebuildBatChecklist()
            rebuildScatterPlan()
        }
    }

    fun runFastbootCommand(label: String, command: String, leaveAfter: Boolean = false) {
        val fb = liveClient(quiet = true)
        if (fb != null) {
            busy = true
            launchFlasher {
                val ok = withContext(Dispatchers.IO) { fb.simpleCommand(command) }
                addLog(if (ok) "$label: OK (via fastboot)." else "$label: FAILED.")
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
            else -> addLog("Not connected to fastboot yet — press 'Connect to Fastboot' first.")
        }
    }

    fun checkSlot() {
        val fb = liveClient() ?: return
        busy = true
        scope.launch {
            val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
            slotInfo = slot?.let { "Current active slot: ${it.uppercase(Locale.US)}" }
                ?: "Active slot could not be read (device answered FAIL)."
            addLog(slotInfo ?: "")
            // v1.3.0 (audit H3): peta vars ikut disegarkan — wizard
            // yang membaca vars["current-slot"] tidak lagi memakai
            // nilai basi dari sebelum set_active.
            if (slot != null) vars = vars + ("current-slot" to slot)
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
            for (i in upFwStepStatus.indices) upFwStepStatus[i] = "Waiting"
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
                    addLog("CANCELLED: file ${formatSize(size)} is larger than partition $base (${formatSize(partSize)}).")
                    return true
                }
                if (partSize == null) addLog("Partition size $base could not be read — continuing without a size check for this partition.")
                return false
            }
            var allOk = true
            var paused = false

            // ---- Langkah 1: vbmeta disable ----
            if (fromStep <= 1) {
                upFwStepStatus[0] = "Running"
                upFwCurrent = "Step 1/4: flash vbmeta (disable verity)..."
                addLog("UP FW step 1: vbmeta with verity+verification disabled.")
                val vbmetaParts = listOf("vbmeta", "vbmeta_system", "vbmeta_vendor")
                    .filter { firmwareFiles.containsKey(it) }
                if (vbmetaParts.isEmpty()) {
                    addLog("STOPPED: no vbmeta.img / vbmeta_system.img / vbmeta_vendor.img in the firmware folder.")
                    upFwStepStatus[0] = "Failed"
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
                            addLog(if (ok) "FLASH SUCCESSFUL: $target ← ${file.name} (disable)" else "FLASH FAILED: $target")
                            if (!ok) { allOk = false; break }
                        }
                    }
                    upFwStepStatus[0] = if (allOk) "Done" else "Failed"
                }
                History.record(context, "Up FW step 1 vbmeta disable", vbmetaParts.joinToString(","), allOk)
                FlashSession.step(fsFile(), "Step 1 vbmeta disable", vbmetaParts.joinToString(","), allOk)
            }

            // ---- Langkah 2: partisi firmware lain ----
            if (allOk && fromStep <= 2) {
                upFwStepStatus[1] = "Running"
                upFwCurrent = "Step 2/4: flash firmware partitions..."
                addLog("UP FW step 2: firmware partitions (preloader is NEVER flashed through this path).")
                val fwParts = listOf("lk", "logo", "dtbo", "boot", "vendor_boot", "vendor")
                    .filter { firmwareFiles.containsKey(it) }
                if (fwParts.isEmpty()) {
                    addLog("Step 2 skipped: no other firmware partition files in the folder.")
                    upFwStepStatus[1] = "Skipped"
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
                            addLog(if (ok) "FLASH SUCCESSFUL: $target ← ${file.name}" else "FLASH FAILED: $target")
                            if (!ok) { allOk = false; break }
                        }
                    }
                    upFwStepStatus[1] = if (allOk) "Done" else "Failed"
                }
                History.record(context, "Up FW step 2 firmware", fwParts.joinToString(","), allOk)
                FlashSession.step(fsFile(), "Step 2 firmware", fwParts.joinToString(","), allOk)
            }

            // ---- Langkah 3: super (sparse) ----
            if (allOk && fromStep <= 3) {
                upFwStepStatus[2] = "Running"
                upFwCurrent = "Step 3/4: flash super.img..."
                addLog("UP FW step 3: super.img — NEVER TESTED ON A REAL PHONE, this is the riskiest step.")
                // Temuan grup (v0.22): paket stok punya super luar &
                // dalam Global; untuk target V612 super DALAM Global
                // adalah yang benar. Bila folder punya Global/super.img,
                // pakai itu; selain itu perilaku lama (super root).
                val innerSuper = groupScan?.superInner
                val innerUri = innerSuper?.let { firmwareEntryUris[it.relPath] }
                val superFile = if (innerSuper != null && innerUri != null) {
                    addLog("UP FW step 3: using the super INSIDE the Global folder (${innerSuper.relPath}) — according to the group, the super inside Global is the correct V612 super. The outer super is not used in this wizard.")
                    FirmwareFile("super", innerSuper.relPath, innerUri, innerSuper.size)
                } else {
                    firmwareFiles["super"]
                }
                if (superFile == null) {
                    addLog("STOPPED: super.img not found in the firmware folder — Up FW incomplete, format data NOT run.")
                    upFwStepStatus[2] = "Failed"
                    allOk = false
                } else {
                    // super sebaiknya ditulis dari fastbootd (userspace).
                    val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
                    if (userspace != "yes") {
                        addLog("Device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                        val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                        if (rebootOk) {
                            upFwStepStatus[2] = "Waiting for reconnect"
                            upFwResumeStep = 3
                            paused = true
                            addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Continue from Step 3'.")
                            History.record(context, "Up FW step 3 super", "reboot-fastboot, waiting for reconnect", false)
                            FlashSession.step(fsFile(), "Step 3 super", "waiting for fastbootd reconnect", false)
                        } else {
                            addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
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
                            addLog(if (ok) "FLASH SUCCESSFUL: super ← ${superFile.name} (sparse, all chunks)" else "FLASH FAILED: super (sparse)")
                            upFwStepStatus[2] = if (ok) "Done" else "Failed"
                            if (!ok) allOk = false
                        } else {
                            // Raw: lewat fungsi bersama flashRawSuperChecked
                            // (cek max-download-size + ukuran partisi) — v0.27.
                            var lastPct = -1
                            val ok = flashRawSuperChecked(fb, "super", superFile.size, { context.contentResolver.openInputStream(superFile.uri) }) { sent ->
                                val pct = if (superFile.size > 0) (sent * 100 / superFile.size).toInt() else 0
                                if (pct != lastPct) { lastPct = pct; upFwProgress = (2f + pct / 100f) / 4f }
                            }
                            addLog(if (ok) "FLASH SUCCESSFUL: super ← ${superFile.name} (raw)" else "FLASH FAILED: super (raw)")
                            upFwStepStatus[2] = if (ok) "Done" else "Failed"
                            if (!ok) allOk = false
                        }
                        History.record(context, "Up FW step 3 super", superFile.name, allOk)
                        FlashSession.step(fsFile(), "Step 3 super", superFile.name, allOk)
                    }
                }
            }

            // ---- Langkah 4: format data (opsional, opt-in ganda) ----
            if (allOk && !paused) {
                if (upFwFormat && upFwFormatConfirmed) {
                    upFwStepStatus[3] = "Running"
                    upFwCurrent = "Step 4/4: format data..."
                    addLog("UP FW step 4: format data (erase userdata + metadata).")
                    val okUser = withContext(Dispatchers.IO) { fb.erase("userdata") }
                    addLog(if (okUser) "ERASE SUCCESSFUL: userdata" else "ERASE FAILED: userdata")
                    var okMeta = false
                    if (okUser) {
                        okMeta = withContext(Dispatchers.IO) { fb.erase("metadata") }
                        addLog(if (okMeta) "ERASE SUCCESSFUL: metadata" else "ERASE FAILED: metadata")
                    }
                    allOk = okUser && okMeta
                    upFwStepStatus[3] = if (allOk) "Done" else "Failed"
                    History.record(context, "Up FW step 4 format data", "userdata+metadata", allOk)
                    FlashSession.step(fsFile(), "Step 4 format data", "userdata+metadata", allOk)
                } else {
                    upFwStepStatus[3] = "Skipped"
                    addLog("Step 4 skipped: format data not selected / not confirmed.")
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
                addLog("UP FW DONE (all selected steps). NEVER TESTED ON A REAL PHONE — check the target phone before rebooting.")
                History.record(context, "Up FW", "from step $fromStep, folder $firmwareFolder", true)
            } else {
                addLog("UP FW STOPPED at the failed step — the next steps were NOT run.")
                History.record(context, "Up FW", "from step $fromStep, folder $firmwareFolder", false)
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
            addLog(if (ok) "FLASH SUCCESSFUL: super ← ${step.label} (${entry.relPath}, sparse)" else "FLASH FAILED: super (${step.label})")
            ok
        } else {
            // Raw lewat fungsi bersama flashRawSuperChecked (v0.27).
            val ok = flashRawSuperChecked(fb, "super", entry.size, { context.contentResolver.openInputStream(entry.uri) })
            addLog(if (ok) "FLASH SUCCESSFUL: super ← ${step.label} (${entry.relPath}, raw)" else "FLASH FAILED: super (${step.label})")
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
                addLog("STOPPED: file for ${step.label} no longer found in the folder.")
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
        addLog(if (okUser) "ERASE SUCCESSFUL: userdata" else "ERASE FAILED: userdata")
        FlashSession.step(fsFile(), "erase userdata", "userdata", okUser)
        if (!okUser) return false
        done++
        gfProgress = done.toFloat() / total
        val okMeta = withContext(Dispatchers.IO) { fb.erase("metadata") }
        addLog(if (okMeta) "ERASE SUCCESSFUL: metadata" else "ERASE FAILED: metadata")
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
                addLog("FULL FLASH (GROUP METHOD) DONE — both slots stock, including odm + odm_dlkm. Gate 2 of Lock BL for this session is satisfied. Remember the group rule: REBOOT & BOOT-TEST to the stock system first, do NOT lock right away.")
            } else {
                addLog("FULL FLASH (GROUP METHOD) DONE — both slots stock for the partitions present in the package. NOTE: this package does NOT contain odm.img/odm_dlkm.img, so odm/odm_dlkm were NOT flashed — Gate 2 of Lock BL does NOT pass automatically (see the Bootloader section). Remember the group rule: REBOOT & BOOT-TEST to the stock system first, do NOT lock right away.")
            }
        } else {
            addLog("FULL FLASH (GROUP METHOD) STOPPED at the failed step — the next steps were NOT run.")
        }
        History.record(context, "Full Flash (Lock BL Prep)", "folder $firmwareFolder", ok)
    }

    fun startGroupFullFlash() {
        val fb = liveClient() ?: return
        val scan = groupScan ?: run {
            addLog("Full Flash (Lock BL Prep): select a stock firmware folder first.")
            return
        }
        val plan = planFullFlash(scan)
        if (plan.missingSlotted.isNotEmpty()) {
            addLog("CANCELLED: firmware package incomplete — slotted partitions missing: ${plan.missingSlotted.joinToString(", ")}. Group note: flash EVERYTHING, an incomplete package risks a bootloop.")
            return
        }
        if (plan.supersFound == 0) {
            addLog("CANCELLED: no super.img (root or Global folder) in this package.")
            return
        }
        if (plan.supersFound == 1) {
            addLog("Note: only ONE super.img found in this package — only that one is flashed (the group method uses two supers when the package has two).")
        }
        if (plan.missingOdm.isNotEmpty()) {
            addLog("Note: this package does NOT contain ${plan.missingOdm.joinToString(" & ") { "$it.img" }} — Lock BL Prep still runs without them, but those partitions are not flashed and the Lock BL gate does not pass automatically from this session (Rose's procedure flashes odm + odm_dlkm).")
        }
        if (scan.skipped.isNotEmpty()) {
            addLog("Skipped per group method (not flashed): ${scan.skipped.joinToString(", ") { it.relPath }}")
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
                    addLog("STOPPED: file for ${step.label} no longer found in the folder.")
                    FlashSession.step(fsFile(), step.label, step.target, false)
                    ok = false
                    break
                }
                gfCurrent = "Flash ${step.target}..."
                val base = step.target.removeSuffix("_a").removeSuffix("_b")
                // v1.4.10 (audit #3): parse hex-aware (PreflightLogic).
                val partSize = withContext(Dispatchers.IO) { PreflightLogic.parsePartitionSize(fb.getVar("partition-size:$base")) }
                if (partSize != null && partSize > 0 && entry.size > partSize) {
                    addLog("CANCELLED: ${entry.relPath} (${formatSize(entry.size)}) is larger than partition $base (${formatSize(partSize)}).")
                    FlashSession.step(fsFile(), step.label, step.target, false)
                    ok = false
                    break
                }
                if (partSize == null) addLog("Partition size $base could not be read — continuing without a size check for this partition.")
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
                addLog(if (stepOk) "FLASH SUCCESSFUL: ${step.target} ← ${entry.relPath}" else "FLASH FAILED: ${step.target}")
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
                addLog("Device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    gfPendingSteps = superSteps
                    gfStepsDone = done
                    gfStepsTotal = total
                    gfAwaitingSuper = true
                    gfProgress = null
                    gfCurrent = null
                    busy = false
                    addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Continue Full Flash (Super + Erase)'. Partition steps are NOT repeated.")
                    History.record(context, "Full Flash (Lock BL Prep)", "partition phase done, waiting for fastbootd reconnect", false)
                    return@launchFlasher
                }
                addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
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
                addLog("Continue Lock BL Prep: device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    gfProgress = null
                    busy = false
                    addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Continue Full Flash (Super + Erase)' again. Pending steps are NOT lost.")
                    return@launchFlasher
                }
                addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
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
                addLog("Scatter: slot status of all partitions already known — plan unchanged.")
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
                        "Scatter: has-slot from device — " +
                            found.entries.joinToString(", ") { "${it.key}=${if (it.value) "slotted (x2)" else "single"}" } +
                            ". Plan rebuilt."
                    )
                } else {
                    addLog("Scatter: device did not answer has-slot for extra partitions — plan uses the built-in list.")
                }
            }
            rebuildScatterPlan()
            busy = false
        }
    }

    fun scEntryFor(step: ScatterStep): FolderEntryWithUri? =
        step.fileRelPath?.let { rp ->
            firmwareEntries.firstOrNull { it.relPath == rp }
                ?: scExtraEntries.firstOrNull { it.relPath == rp }
        }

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
            addLog(if (ok) "FLASH SUCCESSFUL: ${step.target} ← ${step.label} (${entry.relPath}, sparse)" else "FLASH FAILED: ${step.target} (${step.label})")
            ok
        } else {
            // Raw lewat fungsi bersama flashRawSuperChecked (v0.27).
            val ok = flashRawSuperChecked(fb, step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) })
            addLog(if (ok) "FLASH SUCCESSFUL: ${step.target} ← ${step.label} (${entry.relPath}, raw)" else "FLASH FAILED: ${step.target} (${step.label})")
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
                if (scStepStatus[i] == "Waiting") scStepStatus[i] = "Not started"
            }
        }
        fun failAt(step: ScatterStep): Boolean {
            scStepStatus[step.index] = "Failed"
            // Catatan sesi tahan-proses (v0.27): kegagalan pun dicatat.
            FlashSession.step(fsFile(), step.label, step.target, false)
            markUnrun()
            return false
        }
        fun doneStep(step: ScatterStep) {
            scStepStatus[step.index] = "Done"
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
                addLog("STOPPED: file for ${step.label} no longer found in the folder.")
                return failAt(step)
            }
            scStepStatus[step.index] = "Running"
            scCurrent = "Flash ${step.target}..."
            // v1.4.10 (audit #3): parse hex-aware (PreflightLogic).
            val partSize = withContext(Dispatchers.IO) {
                PreflightLogic.parsePartitionSize(fb.getVar("partition-size:${step.target}"))
                    ?: PreflightLogic.parsePartitionSize(fb.getVar("partition-size:${step.base}"))
            }
            if (partSize != null && partSize > 0 && entry.size > partSize) {
                addLog("CANCELLED: ${entry.relPath} (${formatSize(entry.size)}) is larger than partition ${step.target} (${formatSize(partSize)}).")
                return failAt(step)
            }
            if (partSize == null) addLog("Partition size ${step.target} could not be read — continuing without a size check for this partition.")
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
            addLog(if (stepOk) "FLASH SUCCESSFUL: ${step.target} ← ${entry.relPath}" else "FLASH FAILED: ${step.target}")
            if (!stepOk) return failAt(step)
            doneStep(step)
        }

        if (supers.isNotEmpty() && allowPause) {
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    scPendingSteps = supers + erases
                    scAwaitingSuper = true
                    scProgress = null
                    scCurrent = null
                    busy = false
                    addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Continue Full Flash Scatter (Super + Erase)'. Partition steps are NOT repeated.")
                    History.record(context, "Full Flash Scatter", "partition phase done, waiting for fastbootd reconnect", false)
                    return true
                }
                addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
            }
        }

        for (step in supers) {
            val entry = scEntryFor(step) ?: run {
                addLog("STOPPED: file for ${step.label} no longer found in the folder.")
                return failAt(step)
            }
            scStepStatus[step.index] = "Running"
            scCurrent = "Flash ${step.label}..."
            if (!scFlashSuper(fb, step, entry)) return failAt(step)
            doneStep(step)
        }

        for (step in erases) {
            scStepStatus[step.index] = "Running"
            scCurrent = "Erase ${step.target}..."
            val ok = withContext(Dispatchers.IO) { fb.erase(step.target) }
            addLog(if (ok) "ERASE SUCCESSFUL: ${step.target}" else "ERASE FAILED: ${step.target}")
            if (!ok) return failAt(step)
            doneStep(step)
        }
        return true
    }

    /** v1.4.16 (opsi Auto Reboot AUP): hanya jalan sesudah Full
     *  Flash SELESAI SUKSES dan centangnya menyala — mengirim
     *  fastboot reboot, tercatat di log. Bawaan mati. */
    fun autoRebootIfEnabled() {
        if (!ffAutoReboot) return
        val fb = liveClient(quiet = true)
        if (fb == null) {
            addLog("Auto Reboot: checkbox is on but the fastboot connection is no longer active — reboot NOT sent.")
            return
        }
        scope.launch {
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("reboot") }
            addLog(if (ok) "Auto Reboot: fastboot reboot sent — target reboots to system." else "Auto Reboot: fastboot reboot FAILED to send.")
        }
    }

    fun scFinish(ok: Boolean) {
        scProgress = null
        scCurrent = null
        busy = false
        FlashSession.end(fsFile(), ok)
        if (ok) {
            scDoneOk = true
            // v1.4.16: penyelesaian dicatat ATAS NAMA perangkat yang
            // sedang tersambung (pola gfGateKey audit B3) + syarat
            // odm v0.27: gerbang 2 hanya lulus otomatis bila langkah
            // sesi ini benar-benar mem-flash odm DAN odm_dlkm.
            scGateKey = connectedDeviceKey
            val doneBases = (scPlan?.steps ?: emptyList())
                .filter { it.kind == FullFlashStepKind.IMAGE }
                .map { it.base.lowercase(Locale.US) }.toSet()
            scOdmComplete = "odm" in doneBases && "odm_dlkm" in doneBases
            addLog("FULL FLASH SCATTER DONE — firmware written following the package scatter. Check the target phone before rebooting; for Lock BL a boot test to the stock system is still required first.")
            if (scOdmComplete) {
                addLog("Lock BL Gate 2: this Scatter session flashed odm + odm_dlkm — Gate 2 is satisfied for this device.")
            } else {
                addLog("Lock BL Gate 2: this Scatter session did NOT flash odm + odm_dlkm (unchecked / not in the package) — Gate 2 does NOT pass automatically from this session.")
            }
            autoRebootIfEnabled()
        } else {
            addLog("FULL FLASH SCATTER STOPPED at the failed step — the next steps were NOT run (see per-step status).")
        }
        History.record(context, "Full Flash Scatter", "folder $firmwareFolder", ok)
    }

    fun startScatterFlash() {
        val fb = liveClient() ?: return
        val plan = scPlan ?: run {
            addLog("Full Flash Scatter: select a firmware folder containing a scatter first.")
            return
        }
        if (!plan.valid) {
            addLog("Full Flash Scatter: plan NOT valid (no checked step has its file present) — nothing was run. See details in the Full Flash section.")
            return
        }
        // v1.4.15 (arahan final user 6 Des 2026, pola AUP): vonis
        // paket yang dulu ABORT di sini (v1.4.10 audit #1) kini
        // hanya PERINGATAN tercatat di log — user sudah melihatnya
        // merah di dry-run dan tetap memilih Run Plan; keputusan
        // ada di user, aplikasi tidak membatalkan sepihak.
        if (scPackageCheck?.verdict == PackageModelVerdict.MISMATCH_OTHER) {
            addLog("PACKAGE WARNING (still running per user's decision): ${scPackageCheck?.line}")
        }
        addLog(
            "FULL FLASH SCATTER started: ${plan.steps.size} steps (${plan.fileStepCount} flashes), " +
                "${formatSize(plan.totalBytes)} of data, Global scatter ${if (plan.globalScatterFound) "included as stage 2" else "absent"}."
        )
        for (s in plan.skipped) addLog("Skipped: ${s.name} — ${s.reason}")
        if (plan.globalMissing.isNotEmpty()) {
            addLog("Global scatter entries with no file in the Global folder (skipped): ${plan.globalMissing.joinToString(", ")}")
        }
        History.record(
            context, "Full Flash Scatter (plan)",
            "${plan.fileStepCount} flashes, ${plan.steps.size} steps, ${plan.totalBytes} bytes, folder $firmwareFolder", true,
        )
        scStepStatus.clear()
        repeat(plan.steps.size) { scStepStatus.add("Waiting") }
        scStepsTotal = plan.steps.size
        scStepsDone = 0
        scAwaitingSuper = false
        scPendingSteps = emptyList()
        scDoneOk = false
        scGateKey = null
        scOdmComplete = false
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
                addLog("Continue Scatter: device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    scProgress = null
                    busy = false
                    addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Continue Full Flash Scatter (Super + Erase)' again. Pending steps are NOT lost.")
                    return@launchFlasher
                }
                addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
            }
            val pending = scPendingSteps
            scAwaitingSuper = false
            scPendingSteps = emptyList()
            val ok = scRunSteps(fb, pending, allowPause = false)
            scFinish(ok)
        }
    }

    // ------------------------------------------------------------------
    // Full Flash flash_all.bat (v1.4.16) — eksekusi baris bat
    // VERBATIM sesuai urutan file: flash ke nama partisi persis
    // seperti tertulis (tanpa sintesis slot), erase, set_active.
    // Super lewat fastbootd/SparseFlasher seperti jalur scatter,
    // dengan jeda sambung-ulang yang sama.
    // ------------------------------------------------------------------

    fun batEntryFor(step: BatStep): FolderEntryWithUri? =
        step.fileRelPath?.let { rp -> firmwareEntries.firstOrNull { it.relPath == rp } }

    suspend fun batFlashSuper(fb: FastbootClient, step: BatStep, entry: FolderEntryWithUri): Boolean {
        val isSparse = withContext(Dispatchers.IO) {
            peekIsSparse { context.contentResolver.openInputStream(entry.uri) }
        }
        return if (isSparse) {
            val flasher = SparseFlasher(fb) { addLog(it) }
            val ok = withContext(Dispatchers.IO) {
                flasher.flashSparse(step.target, { context.contentResolver.openInputStream(entry.uri) }) { _, _ -> }
            }
            addLog(if (ok) "FLASH SUCCESSFUL: ${step.target} ← ${entry.relPath} (sparse)" else "FLASH FAILED: ${step.target}")
            ok
        } else {
            val ok = flashRawSuperChecked(fb, step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) })
            addLog(if (ok) "FLASH SUCCESSFUL: ${step.target} ← ${entry.relPath} (raw)" else "FLASH FAILED: ${step.target}")
            ok
        }
    }

    suspend fun batRunSteps(fb: FastbootClient, steps: List<BatStep>, allowPause: Boolean): Boolean {
        fun markUnrun() {
            for (i in batStepStatus.indices) {
                if (batStepStatus[i] == "Waiting") batStepStatus[i] = "Not started"
            }
        }
        fun failAt(step: BatStep): Boolean {
            batStepStatus[step.index] = "Failed"
            FlashSession.step(fsFile(), step.label, step.target, false)
            markUnrun()
            return false
        }
        fun doneStep(step: BatStep) {
            batStepStatus[step.index] = "Done"
            FlashSession.step(fsFile(), step.label, step.target, true)
            batStepsDone++
            batProgress = batStepsDone.toFloat() / batStepsTotal.coerceAtLeast(1)
        }
        var i = 0
        while (i < steps.size) {
            val step = steps[i]
            if (step.isSuper && allowPause) {
                val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
                if (userspace != "yes") {
                    addLog("Device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                    val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                    if (rebootOk) {
                        batPendingSteps = steps.subList(i, steps.size)
                        batAwaitingSuper = true
                        batProgress = null
                        batCurrent = null
                        busy = false
                        addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Resume Full Flash'. Previous steps are NOT repeated.")
                        History.record(context, "Full Flash (flash_all.bat)", "pre-super phase done, waiting for fastbootd reconnect", false)
                        return true
                    }
                    addLog("reboot-fastboot rejected/failed — trying to flash super in fastboot mode now (as-is).")
                }
            }
            batStepStatus[step.index] = "Running"
            when (step.action) {
                BatAction.FLASH -> {
                    val entry = batEntryFor(step) ?: run {
                        addLog("STOPPED: file for ${step.label} no longer found in the folder.")
                        return failAt(step)
                    }
                    batCurrent = "Flash ${step.target}..."
                    val partSize = withContext(Dispatchers.IO) {
                        PreflightLogic.parsePartitionSize(fb.getVar("partition-size:${step.target}"))
                    }
                    if (partSize != null && partSize > 0 && entry.size > partSize) {
                        addLog("CANCELLED: ${entry.relPath} (${formatSize(entry.size)}) is larger than partition ${step.target} (${formatSize(partSize)}).")
                        return failAt(step)
                    }
                    val stepOk = if (step.isSuper) {
                        batFlashSuper(fb, step, entry)
                    } else {
                        var lastPct = -1
                        withContext(Dispatchers.IO) {
                            fb.flash(step.target, entry.size, { context.contentResolver.openInputStream(entry.uri) }) { sent ->
                                val pct = if (entry.size > 0) (sent * 100 / entry.size).toInt() else 0
                                if (pct != lastPct) {
                                    lastPct = pct
                                    batProgress = (batStepsDone + pct / 100f) / batStepsTotal.coerceAtLeast(1)
                                }
                            }
                        }
                    }
                    if (step.action == BatAction.FLASH && !step.isSuper) {
                        addLog(if (stepOk) "FLASH SUCCESSFUL: ${step.target} ← ${entry.relPath}" else "FLASH FAILED: ${step.target}")
                    }
                    if (!stepOk) return failAt(step)
                }
                BatAction.ERASE -> {
                    batCurrent = "Erase ${step.target}..."
                    val ok = withContext(Dispatchers.IO) { fb.erase(step.target) }
                    addLog(if (ok) "ERASE SUCCESSFUL: ${step.target}" else "ERASE FAILED: ${step.target}")
                    if (!ok) return failAt(step)
                }
                BatAction.SET_ACTIVE -> {
                    batCurrent = "set_active ${step.target}..."
                    val ok = withContext(Dispatchers.IO) { fb.simpleCommand("set_active:${step.target}") }
                    addLog(if (ok) "SET_ACTIVE SUCCESSFUL: ${step.target}" else "SET_ACTIVE FAILED: ${step.target}")
                    if (!ok) return failAt(step)
                }
            }
            doneStep(step)
            i++
        }
        return true
    }

    fun batFinish(ok: Boolean) {
        batProgress = null
        batCurrent = null
        busy = false
        FlashSession.end(fsFile(), ok)
        if (ok) {
            batDoneOk = true
            addLog("FULL FLASH (flash_all.bat) DONE — bat lines executed verbatim in file order. Check the target phone before rebooting.")
            autoRebootIfEnabled()
        } else {
            addLog("FULL FLASH (flash_all.bat) STOPPED at the failed step — the next steps were NOT run.")
        }
        History.record(context, "Full Flash (flash_all.bat)", "folder $firmwareFolder", ok)
    }

    fun startBatFlash() {
        val fb = liveClient() ?: return
        val steps = buildBatSteps(batRows, batSelectedKeys)
        if (steps.isEmpty()) {
            addLog("Full Flash (flash_all.bat): no checked line can be run — nothing was run.")
            return
        }
        addLog("FULL FLASH (flash_all.bat) started: ${steps.size} steps verbatim from the bat.")
        batStepStatus.clear()
        repeat(steps.size) { batStepStatus.add("Waiting") }
        batStepsTotal = steps.size
        batStepsDone = 0
        batAwaitingSuper = false
        batPendingSteps = emptyList()
        batDoneOk = false
        FlashSession.start(fsFile(), "Full Flash (flash_all.bat)")
        busy = true
        batProgress = 0f
        launchFlasher {
            if (!verifyTargetOrAbort(fb)) {
                batProgress = null
                busy = false
                FlashSession.end(fsFile(), false)
                return@launchFlasher
            }
            val finished = batRunSteps(fb, steps, allowPause = true)
            if (batAwaitingSuper) return@launchFlasher
            batFinish(finished)
        }
    }

    fun resumeBatFlash() {
        val fb = liveClient() ?: return
        busy = true
        batProgress = batStepsDone.toFloat() / batStepsTotal.coerceAtLeast(1)
        launchFlasher {
            if (!verifyTargetOrAbort(fb)) {
                batProgress = null
                busy = false
                return@launchFlasher
            }
            val userspace = withContext(Dispatchers.IO) { fb.getVar("is-userspace") }
            if (userspace != "yes") {
                addLog("Resume bat: device not in fastbootd yet (is-userspace=$userspace). Trying reboot-fastboot...")
                val rebootOk = withContext(Dispatchers.IO) { fb.simpleCommand("reboot-fastboot") }
                if (rebootOk) {
                    batProgress = null
                    busy = false
                    addLog("Target rebooted to fastbootd. After the target is up in fastbootd, press 'Connect' then 'Resume Full Flash' again. Pending steps are NOT lost.")
                    return@launchFlasher
                }
                addLog("reboot-fastboot rejected/failed — trying to continue in fastboot mode now (as-is).")
            }
            val pending = batPendingSteps
            batAwaitingSuper = false
            batPendingSteps = emptyList()
            val ok = batRunSteps(fb, pending, allowPause = false)
            batFinish(ok)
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
            addLog("Bootloader status: unlocked=${lockUnlocked ?: "not read"}, active slot=${lockSlot ?: "not read"}.")
            busy = false
        }
    }

    fun lockSetSlotA() {
        val fb = liveClient() ?: return
        busy = true
        launchFlasher {
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("set_active:a") }
            addLog(if (ok) "Set slot A: OK." else "Set slot A: FAILED.")
            if (ok) {
                val slot = withContext(Dispatchers.IO) { fb.getVar("current-slot") }
                lockSlot = slot?.trim()?.lowercase(Locale.US)
                // v1.3.0 (audit H3): vars ikut disegarkan.
                if (slot != null) vars = vars + ("current-slot" to slot.trim().lowercase(Locale.US))
                addLog("Active slot after set: ${lockSlot ?: "not read"}.")
            } else {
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
            addLog("UBL: sending 'flashing unlock' — press VOLUME UP on the target phone to confirm. The UBL process erases all target data automatically.")
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("flashing unlock", 120000) }
            addLog(if (ok) "UBL SUCCESSFUL (device answered OKAY). According to the group, the next REQUIRED step: flash vbmeta disable-verity BEFORE root/modding, to avoid a bootloop. The bridge button to that method (Vbmeta Off) now appears below the UBL button — the app does NOT do it automatically." else "UBL FAILED — see the log. Common cause: OEM Unlocking not yet enabled in the target's Developer Options.")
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
                addLog("LOCK CANCELLED: target identity is not a verified P661N.")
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
                addLog("LOCK CANCELLED: final verification failed (unlocked=$un, slot=$slot). Requirement: unlocked=yes and active slot=a. Nothing was run.")
                busy = false
                return@launchFlasher
            }
            // v1.4.13 (keputusan user 3 Des 17:26 mengikuti panduan
            // relock grup yang teruji): langkah erase/-w SEBELUM lock
            // DIHAPUS — panduan teruji grup tidak memakainya, lock
            // itu sendiri yang me-wipe data. Urutan kini: verifikasi
            // segar (di atas) → langsung flashing lock.
            addLog("LOCK BL: sending 'flashing lock' — PRESS VOLUME UP ON THE TARGET PHONE to confirm. After locking, the phone wipes & reboots to initial setup. Success sign per the group: no Orange State / Red State.")
            val ok = withContext(Dispatchers.IO) { fb.simpleCommand("flashing lock", 120000) }
            addLog(if (ok) "LOCK BL SUCCESSFUL (device answered OKAY). Check the target phone: it must boot to initial setup with no Orange/Red State." else "LOCK BL FAILED — see the log above. Do NOT unplug the cable; read the target phone's state first.")
            if (ok) {
                lockUnlocked = "no"
            } else {
            }
            History.record(context, "Lock BL", "flashing lock after full flash + boot test + slot A", ok)
            busy = false
        }
    }

    // Status koneksi (bukan menu): auto-connect sudah menyambung sendiri
    // begitu perangkat fastboot terdeteksi. Tombol Hubungkan cuma jalan
    // keluar kalau auto-connect gagal. (Judul layar di TopAppBar v1.3.0.)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (client != null) "Connected" else "Not connected",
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
                EmptyState("No getvar data yet — tap Refresh.")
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
        infoText = "Flash one .img file to one partition via fastboot. Slotted partitions: slot A/B/both is chosen in the confirmation dialog. File size is validated against the device before sending; oversize = cancelled. Only stock P661N images matching the target firmware. Permanent.") {
        Text("Target partition:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FLASH_PARTITIONS.forEach { p ->
                FilterChip(
                    selected = partition == p,
                    onClick = { partition = p; sizeError = null },
                    colors = themedFilterChipColors(),
                    leadingIcon = if (partition == p) {
                        {
                            Icon(
                                Icons.Filled.Check, contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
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
                colors = CardDefaults.cardColors(containerColor = if (isDarkScheme()) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest),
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
                        Text("Note: $w", style = MaterialTheme.typography.bodySmall, color = warningAmberText())
                    }
                    // v1.4.13: peringatan ISI file (magic) — SATU baris
                    // kuning di kartu file, di bawah baris pre-flight.
                    // Peringatan SAJA: tidak pernah menonaktifkan
                    // tombol Flash (keputusan user 3 Des 16:31).
                    pickedMagic?.let { fam ->
                        ImageMagicLogic.warningFor(fam, partition)?.let { warnText ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = warningAmberText(), modifier = Modifier.size(16.dp))
                                Text(warnText, style = MaterialTheme.typography.bodySmall, color = warningAmberText())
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
                        addLog("Last file used again: ${r.name} (${formatSize(r.size)})")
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
            Text("Sending data: ${(p * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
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
                if (pfPartSize == null) addLog("Partition size $partition could not be read — continuing without a size check (pre-flight warning).")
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
        infoText = "Flash firmware from a firmware folder — ONE method, the AUP (Android Utility Pro) pattern:\n\n• Select a firmware folder → the package scatter is read (or flash_all.bat, if the package contains it — a source picker appears when both exist) → all entries appear as a checklist (partition, file, size). Tap a file name on a scatter row to re-select that row's local file. Bat lines run verbatim as written in the bat.\n\n• All entries are checked by default. Uncheck any partition you don't want flashed — only checked ones are executed, in scatter order. Slotted partitions are flashed to both slots.\n\n• The only difference from AUP: preloader. Its row is shown, but its checkbox is LOCKED — fastboot cannot write preloader, and checking it has been proven to hardbrick in the group.\n\n• Super is flashed via fastbootd. No extra checkboxes of any kind: userdata is a regular scatter entry in the list — flashed only when checked, exactly like AUP. Click Full Flash → confirmation dialog with the step list → execute; stops at the first failure.\n\nNEVER TESTED ON A REAL PHONE — have another rescue path ready.") {
        OutlinedButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        ) {
            // v1.4.17 (planning Change Folder rapi 6 Des): teks
            // tombol tetap pendek — path folder pindah ke baris
            // info sendiri di bawah tombol (pola Flash Partition).
            Text(if (firmwareFolder.isEmpty()) "Select Firmware Folder" else "Change Folder")
        }
        if (firmwareFolder.isNotEmpty()) {
            // Path folder terpilih: SATU baris penuh, potong
            // ellipsis di TENGAH supaya awal & nama folder akhir
            // tetap kelihatan (TextOverflow Compose tidak punya
            // mode tengah — pemotongan string manual di sini).
            val folderDisplay = if (firmwareFolder.length > 44) {
                firmwareFolder.take(18) + "…" + firmwareFolder.takeLast(24)
            } else {
                firmwareFolder
            }
            Text(
                folderDisplay, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // v1.4.15: tidak ada lagi pemilih metode — satu alur Scatter
        // ala AUP dengan daftar centang per entri scatter.
        // v1.4.16: bila paket memuat flash_all.bat juga, tampil
        // pemilih SUMBER daftar (Scatter / flash_all.bat) — bukan
        // pemilih metode; mesin & daftar centangnya satu pola.
        val useBat = ffUseBat && batText != null
        if (scRootScatterText != null && batText != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = !ffUseBat,
                    onClick = { ffUseBat = false },
                    enabled = !busy,
                )
                Text("Scatter", style = MaterialTheme.typography.bodyMedium)
                RadioButton(
                    selected = ffUseBat,
                    onClick = { ffUseBat = true },
                    enabled = !busy,
                )
                Text("flash_all.bat", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (firmwareFolder.isNotEmpty() && scRootScatterText == null && batText == null) {
            Text(
                "This folder has no readable scatter / flash_all.bat — Full Flash needs one of them in the firmware folder root.", style = MaterialTheme.typography.labelMedium, color = warningAmberText(),
            )
        }
        // v1.4.16 (screenshot AUP): nama file firmware yang termuat
        // tampil kecil di atas daftar (padanan field load AUP).
        if (useBat) {
            batFileName?.let {
                Text("Loaded file: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (scRootScatterText != null) {
            scScatterFileName?.let {
                Text("Loaded file: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // v1.4.16: tombol Stop selama Full Flash jalan — memakai
        // batal aman kooperatif yang sudah ada (v1.4.10), tampil di
        // seksi ini (padanan tombol Stop AUP), bukan cuma lewat Back.
        if (busy && (scProgress != null || batProgress != null)) {
            OutlinedButton(
                onClick = { cancelFlasherOperation() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Stop")
            }
        }
        // v1.4.16: opsi Auto Reboot (radio di bawah tabel AUP) —
        // bawaan MATI; menyala = sesudah selesai SUKSES dikirim
        // fastboot reboot.
        if (scRootScatterText != null || batText != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = ffAutoReboot,
                    onCheckedChange = { ffAutoReboot = it },
                    enabled = !busy,
                )
                Text("Auto Reboot (after Full Flash finishes successfully)", style = MaterialTheme.typography.bodySmall)
            }
        }
        val plan = scPlan
        if (!useBat && plan != null) {
            // v1.4.16 (revisi arah user — Full Flash 99% AUP):
            // tiga baris ringkasan di atas daftar (Scatter Global /
            // Langkah flash / Dilewati) DIHAPUS — tampil minimal:
            // pemilih folder → daftar centang → tombol.
            // Daftar centang per entri scatter (root lalu Global),
            // persis pengalaman AUP: user yang memutuskan partisi
            // mana yang ditulis. Baris nonaktif hanya untuk entri
            // yang memang tidak bisa ditulis (preloader terkunci,
            // is_download=false, tanpa image, file tidak ada).
            Text(
                "Partitions from scatter — check the ones to flash:", style = MaterialTheme.typography.titleSmall,
            )
            scChecklist.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = row.key in scSelectedKeys,
                        onCheckedChange = { checked ->
                            scSelectedKeys = if (checked) scSelectedKeys + row.key else scSelectedKeys - row.key
                            rebuildScatterPlan()
                        },
                        // v1.3.0 (audit B6): mati juga selama wizard
                        // berhenti sopan menunggu fastbootd.
                        enabled = row.selectable && !busy && !scAwaitingSuper,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            (if (row.stage == 2) "Global: " else "") + row.name, style = MaterialTheme.typography.bodyMedium,
                        )
                        // v1.4.16 (AUP): ketuk nama file = pilih
                        // ulang file lokal untuk baris ini. Baris
                        // preloader terkunci total — tidak bisa
                        // diganti file-nya.
                        val ov = scFileOverrides[row.key]
                        Text(
                            when {
                                ov != null -> "${ov.name} \u2022 ${formatSize(ov.size)} (replacement file — tap to change again)"
                                // v1.4.16 (screenshot AUP asli): isi
                                // informasi baris disamakan tabel
                                // AUP — file • Offset • Length • Type
                                // (Part = nama baris di atasnya,
                                // verbatim termasuk _a/_b).
                                row.fileName != null -> "${row.fileName} \u2022 ${formatScatterOffset(row.linearStart)} \u2022 ${formatAupSize(row.partitionSize)}" +
                                    (row.scatterType?.let { " \u2022 $it" } ?: "")
                                else -> "no image file"
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = if (row.kind != ScatterRowKind.PRELOADER_LOCKED && row.fileName != null) {
                                Modifier.clickable(enabled = !busy && !scAwaitingSuper) {
                                    scRepickKey = row.key
                                    scFilePicker.launch(arrayOf("*/*"))
                                }
                            } else {
                                Modifier
                            },
                        )
                        row.note?.let { note ->
                            Text(
                                note, style = MaterialTheme.typography.labelSmall,
                                color = if (row.kind == ScatterRowKind.PRELOADER_LOCKED) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            // v1.4.16 (revisi arah user — Full Flash 99% AUP):
            // centang format data DIHAPUS total (AUP tidak punya
            // centang format; userdata = entri scatter biasa) dan
            // tombol cek slot dari perangkat DIHAPUS dari seksi
            // ini (penanganan slot tetap internal di mesin
            // Scatter).
            if (plan.missingFiles.isNotEmpty()) {
                Text(
                    "Info: checked entries with no file in the folder (not flashed): ${plan.missingFiles.joinToString(", ")}.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                )
            }
            if (plan.fileStepCount == 0) {
                Text(
                    "No flash steps — check at least one partition whose file exists.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                )
            }
            if (plan.globalMissing.isNotEmpty()) {
                Text(
                    "Global scatter entries with no file in the Global folder (skipped, not fatal): ${plan.globalMissing.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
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
                    "After the target reboots to fastbootd, press Connect again to continue.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(
                    onClick = { scRiskCheck = false; scPlanDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && plan.valid && !busy,
                ) {
                    Text("Full Flash")
                }
                if (client == null) {
                    Text(
                        "Connect to fastboot first to run Full Flash.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            scProgress?.let { p ->
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                scCurrent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (scStepStatus.isNotEmpty() && plan.steps.size == scStepStatus.size) {
                WizardStepChecklist(
                    plan.steps.map { st -> "${st.index + 1}. ${st.label}" to (scStepStatus.getOrNull(st.index) ?: "") },
                )
            }
            if (scDoneOk) {
                Text(
                    "This Full Flash Scatter session: FINISHED SUCCESSFULLY. Check the target phone before rebooting.", style = MaterialTheme.typography.labelMedium, color = StatusOk,
                )
            }
        }
        if (useBat) {
            // Daftar centang flash_all.bat — pola yang sama dengan
            // scatter: baris per baris bat (flash verbatim / erase /
            // set_active), bawaan semua tercenang kecuali flash
            // preloader yang terkunci.
            Text(
                "Lines from flash_all.bat — check the ones to run:", style = MaterialTheme.typography.titleSmall,
            )
            if (batRows.isEmpty()) {
                Text(
                    "flash_all.bat contains no recognized flash/erase/set_active lines.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                )
            }
            batRows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = row.key in batSelectedKeys,
                        onCheckedChange = { checked ->
                            batSelectedKeys = if (checked) batSelectedKeys + row.key else batSelectedKeys - row.key
                        },
                        enabled = row.selectable && !busy && !batAwaitingSuper,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            when (row.line.action) {
                                BatAction.FLASH -> when (row.kind) {
                                    BatRowKind.FILE_MISSING -> "${row.line.fileRelPath} \u2022 file not in this folder — row inactive"
                                    else -> "${row.matchedRelPath ?: row.line.fileRelPath} \u2022 ${formatSize(row.fileSize)}"
                                }
                                else -> "flash_all.bat line ${row.line.lineNo}"
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val batStepsPreview = buildBatSteps(batRows, batSelectedKeys)
            if (batRows.isNotEmpty() && batStepsPreview.isEmpty()) {
                Text(
                    "No steps — check at least one runnable line.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                )
            }
            if (batAwaitingSuper) {
                Button(
                    onClick = { resumeBatFlash() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && !busy,
                ) {
                    Text("Resume Full Flash")
                }
                Text(
                    "After the target reboots to fastbootd, press Connect again to continue.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(
                    onClick = { batRiskCheck = false; batPlanDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = client != null && batStepsPreview.isNotEmpty() && !busy,
                ) {
                    Text("Full Flash")
                }
                if (client == null) {
                    Text(
                        "Connect to fastboot first to run Full Flash.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            batProgress?.let { p ->
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                batCurrent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (batStepStatus.isNotEmpty()) {
                val preview = buildBatSteps(batRows, batSelectedKeys)
                if (preview.size == batStepStatus.size) {
                    WizardStepChecklist(
                        preview.map { st -> "${st.index + 1}. ${st.label}" to (batStepStatus.getOrNull(st.index) ?: "") },
                    )
                }
            }
            if (batDoneOk) {
                Text(
                    "This Full Flash (flash_all.bat) session: FINISHED SUCCESSFULLY. Check the target phone before rebooting.", style = MaterialTheme.typography.labelMedium, color = StatusOk,
                )
            }
        }
    }

    ExpandableSection("Bootloader (UBL & Lock BL)", expanded = openSection == "bootloader", onToggle = { openSection = if (openSection == "bootloader") null else "bootloader" },
        infoTitle = "About UBL & Lock BL",
        infoText = "Rose's procedure notes, P661N group. Bootloader status is read via getvar.\n\nUBL (flashing unlock): requirements — Developer Options on, 'OEM Unlocking' on, USB debugging on. UBL erases ALL target data automatically.\n\nLock BL (flashing lock): locked until all 4 gates pass — unlocked read, full stock flash to both slots, stock system boot test, active slot A. Execution order: re-verify getvar → flashing lock → Volume Up on the target (the lock itself wipes data; no separate erase beforehand). Final result: wipe + reboot to initial setup; success = no Orange State / Red State.") {
        // v1.4.17 (planning Bootloader rapi 6 Des): status atas
        // SATU baris ringkas + tombol Check di baris yang sama.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
            Text(
                "unlocked: ${lockUnlocked ?: "not read"} \u2022 active slot: ${lockSlot ?: "not read"}",
                style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { checkBlStatus() },
                enabled = client != null && !busy,
            ) {
                Text("Check")
            }
        }
        // UBL datar: judul tampil SEKALI (di header seksi) —
        // tidak ada subjudul & teks tombol dobel lagi.
        Text(
            "Requirement: 'Unlock OEM' + USB debugging ON on the target. UBL erases ALL data on the target.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ublOemCheck, onCheckedChange = { ublOemCheck = it })
            Text(
                "Unlock OEM is ON in the target's Developer Options", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            )
            InfoHint(
                "Unlock OEM",
                "The app cannot check this — this checkbox is my own statement. UBL only works if 'Unlock OEM' is really ON in the target's Developer Options.",
            )
        }
        Button(
            onClick = { ublConfirm = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && ublOemCheck && !busy,
        ) {
            Text("Unlock Bootloader")
        }
        if (ublDone) {
            // Jembatan sesudah UBL (v1.4.13, tidak berubah):
            // grup mewajibkan flash vbmeta disable-verity SEGERA
            // sesudah UBL — tombol ini hanya MEMBAWA user ke
            // Full Flash, tidak ada flash otomatis dari sini.
            OutlinedButton(
                onClick = {
                    openSection = "fullflash"
                    addLog("UBL bridge: Full Flash section opened — pick the firmware folder, then flash from the Full Flash checklist.")
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text("Continue: Flash vbmeta (disable verity)")
            }
        }
        // Pemisah UBL / Lock BL tetap divider tegas (v1.4.8),
        // tapi blok Lock BL kini DATAR — kartu bersarang di
        // dalam kartu seksi DIHAPUS (planning 6 Des).
        Spacer(Modifier.height(Spacing.MD))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(Spacing.MD))
        Text("Lock BL", style = MaterialTheme.typography.titleSmall)
        // Peringatan Lock BL dipadatkan: SATU baris berikon
        // amber (warning beneran), kata RED STATE tetap tampil;
        // teks lengkapnya ada di \u24d8 + dialog Execute Lock BL.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = warningAmberText(), modifier = Modifier.size(16.dp))
            Text(
                "Lock BL is the riskiest step — modified partitions / root / custom ROM at lock = RED STATE. Locked until all gates pass. NEVER TESTED ON A REAL PHONE.", style = MaterialTheme.typography.labelMedium, color = warningAmberText(),
                modifier = Modifier.weight(1f),
            )
            InfoHint(
                "Lock BL warning",
                "Lock BL (flashing lock) is the riskiest operation in this app: locking with modified partitions, root, or a custom ROM on the target causes a RED STATE. The Execute button stays locked until all 4 gates pass, and its confirmation dialog (5-second countdown) remains the final guard.",
            )
        }
        // --- Gate 1: device status (automatic) ---
        // v1.4.17: gerbang = checklist TUNGGAL seragam — ikon
        // status kiri + teks 1 baris berisi vonisnya; kata
        // status dobel di kanan dihapus (showStatusText=false).
        // Syarat lulus & urutan gerbang TIDAK berubah.
        WizardStepChecklist(
            listOf(
                "Gate 1 \u2014 Connected & bootloader unlocked: " + when {
                    client == null -> "NOT YET (not connected)"
                    lockUnlocked == "yes" -> "PASSED (unlocked=yes)"
                    lockUnlocked == "no" -> "ALREADY LOCKED \u2014 nothing to lock"
                    else -> "NOT YET (tap Check)"
                } to when {
                    lockUnlocked == "yes" -> "Done"
                    lockUnlocked == "no" -> "Skipped"
                    else -> "Waiting"
                },
            ),
            showStatusText = false,
        )
        // --- Gate 2: full stock flash BOTH slots ---
        WizardStepChecklist(
            listOf(
                "Gate 2 \u2014 Full stock flash BOTH slots: " + when {
                    effGfOdm -> "PASSED (this session's Lock BL Prep, incl. odm + odm_dlkm)"
                    effScOdm -> "PASSED (this session's Full Flash Scatter, incl. odm + odm_dlkm)"
                    effGfDone || effScDone -> "NOT PASSED AUTOMATICALLY (see the ODM note below)"
                    effClaim -> "PASSED (user statement \u2014 not verified by the app)"
                    else -> "NOT YET"
                } to if (effGfOdm || effScOdm || effClaim) "Done" else "Waiting",
            ),
            showStatusText = false,
        )
        if ((effGfDone && !gfOdmComplete) || (effScDone && !scOdmComplete)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "ODM NOTE: this session had no odm/odm_dlkm \u2014 Gate 2 does not pass automatically.", style = MaterialTheme.typography.labelMedium, color = warningAmberText(),
                    modifier = Modifier.weight(1f),
                )
                InfoHint(
                    "ODM note",
                    if (effScDone && !scOdmComplete) {
                        "This Full Flash Scatter session finished WITHOUT odm.img/odm_dlkm.img \u2014 they were NOT flashed (unchecked / not in the package), while Rose's procedure flashes both before locking. Gate 2 does not pass automatically: re-run the full flash with odm + odm_dlkm included, or use the statement below (odm not verified stock)."
                    } else {
                        "This Lock BL Prep session finished WITHOUT odm.img/odm_dlkm.img \u2014 they were NOT flashed (not in the package), while Rose's procedure flashes both before locking. Gate 2 does not pass automatically: re-run the full flash with a package containing odm, or use the statement below (odm not verified stock)."
                    },
                )
            }
        }
        if (!effGfOdm && !effScOdm) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 26.dp),
            ) {
                Checkbox(
                    checked = lockClaimFullFlash,
                    onCheckedChange = { lockClaimFullFlash = it; if (it) lockGateKey = connectedDeviceKey },
                )
                Text(
                    if ((effGfDone && !gfOdmComplete) || (effScDone && !scOdmComplete)) {
                        "Full stock flash to BOTH slots is DONE, incl. odm + odm_dlkm (another session / another tool)"
                    } else {
                        "Full stock flash to BOTH slots is DONE (another session / another tool)"
                    }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                )
                InfoHint(
                    "Full flash statement",
                    "This statement is recorded as-is in the log & history \u2014 the app does not verify it.",
                )
            }
        }
        // --- Gate 3: boot test (manual) ---
        WizardStepChecklist(
            listOf("Gate 3 \u2014 Boot test to stock system" to if (effBootTest) "Done" else "Waiting"),
            showStatusText = false,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 26.dp),
        ) {
            Checkbox(
                checked = lockBootTest,
                onCheckedChange = { lockBootTest = it; if (it) lockGateKey = connectedDeviceKey },
            )
            Text(
                "The target was rebooted and PROVEN to boot normally to the stock system", style = MaterialTheme.typography.bodySmall,
            )
        }
        // --- Gate 4: active slot must be A (automatic) ---
        WizardStepChecklist(
            listOf(
                "Gate 4 \u2014 Active slot must be A: " + when (lockSlot) {
                    "a" -> "PASSED (slot a)"
                    "b" -> "NOT YET (currently slot b)"
                    else -> "NOT YET (tap Check)"
                } to if (lockSlot == "a") "Done" else "Waiting",
            ),
            showStatusText = false,
        )
        if (lockSlot == "b") {
            OutlinedButton(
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
            fullFlashDoneThisSession = effGfDone || effScDone,
            userClaimsFullFlash = effClaim,
            bootTestConfirmed = effBootTest,
            currentSlot = lockSlot,
            groupFlashOdmComplete = effGfOdm || effScOdm,
        )
        val blockers = lockBlockers(gateState)
        if (blockers.isNotEmpty()) {
            Text(
                "Lock is still locked: " + blockers.joinToString("; ") { b ->
                    when (b) {
                        LockBlocker.NOT_CONNECTED -> "not connected to fastboot"
                        LockBlocker.ALREADY_LOCKED -> "bootloader already locked"
                        LockBlocker.UNLOCKED_UNKNOWN -> "unlocked status not read yet"
                        LockBlocker.NO_FULL_FLASH -> "full stock flash not satisfied"
                        LockBlocker.ODM_UNVERIFIED -> "odm/odm_dlkm not flashed this session \u2014 Gate 2 does not pass automatically"
                        LockBlocker.BOOT_TEST_UNCONFIRMED -> "boot test not checked"
                        LockBlocker.SLOT_NOT_A -> "active slot is not a"
                    }
                }, style = MaterialTheme.typography.bodySmall, color = warningAmberText(),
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

    // v1.3.3 (penyederhanaan menu dalam): tiga entri jarang dipakai
    // dikelompokkan di bawah label Lanjutan — jalur utama Flasher
    // (Flash partisi, Full Flash, Bootloader) tampil di depan tanpa
    // saingan visual. Akordeon & deep link tidak berubah.
    Text(
        "Advanced",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )

    ExpandableSection("Erase Partition", expanded = openSection == "hapus", onToggle = { openSection = if (openSection == "hapus") null else "hapus" },
        infoTitle = "About Erase Partition",
        infoText = "Erase ONE partition via fastboot erase. userdata = ALL user data on the target (equivalent to a format data). cache = cache only, data untouched. metadata = the metadata partition. A red 'Yes, Erase' confirmation dialog always appears first; the target is verified before sending.") {
        // v1.4.17 (planning Erase rapi 6 Des — pola Flash
        // Partition): label target, chip SATU baris penuh lebar
        // sama (tanpa scroll horizontal), terpilih jelas dengan
        // tanda ✓ bawaan FilterChip, satu baris keterangan
        // akibat yang berganti per pilihan. Pilihan partisi,
        // dialog konfirmasi & verifyTargetOrAbort TIDAK berubah.
        Text("Target partition:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ERASE_PARTITIONS.forEach { p ->
                FilterChip(
                    selected = erasePartition == p,
                    onClick = { erasePartition = p },
                    modifier = Modifier.weight(1f),
                    colors = themedFilterChipColors(),
                    leadingIcon = if (erasePartition == p) {
                        {
                            Icon(
                                Icons.Filled.Check, contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    label = { Text(p, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) },
                )
            }
        }
        Text(
            when (erasePartition) {
                "userdata" -> "Erases ALL data on the target — equivalent to a format data."
                "cache" -> "Erases the cache partition only — user data untouched."
                else -> "Erases the metadata partition."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (erasePartition == "userdata") warningAmberText() else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { confirm = "ERASE" },
            modifier = Modifier.fillMaxWidth(),
            enabled = client != null && !busy,
            // v1.4.17: kontras disabled diperjelas — tombol tetap
            // terbaca sebagai tombol saat nonaktif, bukan bayangan.
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
                disabledContentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
            ),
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
                    addLog("Power Off: target connected as fastboot — power-off by command is not available in this mode; an explanation is shown.")
                } else {
                    adbReboot("Power Off", "shell:reboot -p", false)
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Power Off", style = MaterialTheme.typography.bodySmall) }
        // v1.4.17 (planning Command 6 Des): urutan baru — grup
        // reboot di atas, Power Off di TENGAH, semua urusan slot
        // PALING BAWAH (user takut kepencet). Label kecil "Slot"
        // menandai kelompok terakhir ini.
        Text("Slot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    }

    ExpandableSection("ADB Sideload", expanded = openSection == "sideload", onToggle = { openSection = if (openSection == "sideload") null else "sideload" }) {
        if (adbClient == null) {
            FilledTonalButton(onClick = { adbConnect() }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                Text("Connect ADB (Recovery)")
            }
        } else {
            Text("ADB connected", style = MaterialTheme.typography.titleSmall, color = StatusOk)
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
                        addLog("Last package used again: ${r.name} (${formatSize(r.size)})")
                    }) { Text(r.name, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
        }
        zipError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        sideloadProgress?.let { p ->
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            Text("Sending packet: ${(p * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        }
        if (sideloadInstalling) {
            // v1.4.3 (poin 9): fase pemasangan di perangkat —
            // persen HANYA dari teks status perangkat; tanpa
            // persen, indikator indeterminate + catatan jujur.
            val dpct = sideloadDevicePct
            if (dpct != null) {
                LinearProgressIndicator(progress = { dpct / 100f }, modifier = Modifier.fillMaxWidth())
                Text("Device installing: $dpct%", style = MaterialTheme.typography.bodySmall)
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Device installing — no percentage sent by the device, waiting for the final result.", style = MaterialTheme.typography.bodySmall)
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
            Text("Final status from device: $it", style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (powerOffFastbootExplain) {
        AlertDialog(
            onDismissRequest = { powerOffFastbootExplain = false },
            title = { Text("Power Off is not possible from fastboot") },
            text = {
                Text(
                    "Power Off is only possible via ADB (target on normally, USB debugging active). The target is now in fastboot — fastboot has no power-off command, and the P661N LK provides no OEM command for it (verified from the LK dump).\n\n" +
                        "The only way: unplug the cable, hold Power, release exactly when the screen turns off.",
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
            title = CommandGuardLogic.warningTitle(cmdId) ?: "Set active slot?",
            text = CommandGuardLogic.warningText(cmdId) ?: "",
            confirmLabel = "Yes, Set Slot ${slot.uppercase(Locale.US)}",
            // v1.4.17: tombol konfirmasi Slot A/B kini hitungan
            // mundur 3 detik (user takut kepencet) — teks dialog
            // & mekanisme command TIDAK berubah.
            countdownSeconds = 3,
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
                Text("File: $zipName (${formatSize(zipSize)})\n\nRecovery verifies the package signature before installing.")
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
                        sideloadVerdict = verdict ?: "Sending failed midway — see the log."
                        addLog("Sideload finished: $sideloadVerdict")
                        val v = sideloadVerdict ?: ""
                        val sideloadOk = verdict != null && !v.contains("failed", true) &&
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
                            addLog(if (ok) "FLASH SUCCESSFUL: $target ← $pickedName" else "FLASH FAILED: $target (see the log above).")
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
                    History.record(context, "Flash ${targets.joinToString(", ")}", pickedName, allOk)
                    if (targets.size > 1 && allOk) addLog("Flash to both slots finished.")
                }
    }

    when (confirm) {
        "FLASH" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Flash $partition?") },
            text = {
                val slotted = slotSupport[partition] ?: (partition in SLOTTED_PARTITIONS)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File: $pickedName (${formatSize(pickedSize)})\nTarget partition: $partition${partSizeKnown?.let { " (size: ${formatSize(it)})" } ?: ""}\n\nOverwrites the partition — cannot be undone.")
                    if (partition == "lk") {
                        // v1.4.13: lk = satu-satunya target yang tidak
                        // bisa diselamatkan Force Fastboot (fastboot
                        // tinggal di dalam lk) — akibatnya dinyatakan
                        // gamblang di badan dialog kelas bahaya ini.
                        Text(
                            "WARNING: lk contains fastboot itself. A damaged lk CANNOT be rescued by Force Fastboot — its fastboot dies with it; the only remaining path is BROM.",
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
                    DangerCountdownButton(label = "Yes, Flash", onClick = { flashAction() })
                } else {
                    Button(onClick = { flashAction() }) { Text("Yes, Flash") }
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        "ERASE" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Erase $erasePartition?") },
            text = { Text("The entire contents of partition $erasePartition will be permanently erased. For userdata = factory reset.") },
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
                            addLog(if (ok) "ERASE SUCCESSFUL: $erasePartition" else "ERASE FAILED: $erasePartition")
                            History.record(context, "Erase $erasePartition", "", ok)
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Yes, Erase") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }

    // v1.4.15: dialog konfirmasi metode Lock BL Prep (gfConfirm),
    // Vbmeta Off (upFwConfirm), dan format data Up FW
    // (upFwFormatDialog) DIPENSIUNKAN bersama pintunya di seksi
    // Full Flash — ketiganya hanya pernah dipicu dari blok metode
    // yang sudah dihapus. Mesin startGroupFullFlash / startUpFw /
    // resumeGroupFullFlash TIDAK dihapus (state sesi & gerbang
    // Lock BL masih mereferensikannya).

    if (scPlanDialog) {
        val p = scPlan
        AlertDialog(
            onDismissRequest = { scPlanDialog = false },
            title = { Text("Full Flash Confirmation") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (p == null) {
                        Text("Plan not available yet — select a firmware folder containing a scatter first.")
                    } else {
                        // v1.4.16 (revisi arah user): vonis paket
                        // TIDAK lagi tampil sebagai blok teks di
                        // dialog/UI — cukup tercatat di log saat
                        // eksekusi mulai (startScatterFlash).
                        Text(
                            "Folder: $firmwareFolder\n" +
                                "Global Scatter: ${if (p.globalScatterFound) "present (stage 2)" else "absent"}\n" +
                                "Total ${p.steps.size} steps • ${p.fileStepCount} flashes • ${formatSize(p.totalBytes)} of data will be sent.\n" +
                                "Run order: image partitions (fastboot) → super (fastbootd). Stops completely at the first failure.", style = MaterialTheme.typography.bodySmall,
                        )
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
                                "Global scatter entries with no file in the Global folder (skipped): ${p.globalMissing.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = scRiskCheck, onCheckedChange = { scRiskCheck = it })
                            Text(
                                "I understand: this plan rewrites the target phone's firmware exactly as listed above; the cable must not be unplugged during the process; and this feature has NEVER BEEN TESTED ON A REAL PHONE.", style = MaterialTheme.typography.bodySmall,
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
                    // v1.4.15 (arahan final user 6 Des 2026, pola
                    // AUP): vonis paket TIDAK lagi memblokir tombol —
                    // ia tampil sebagai peringatan berwarna di atas;
                    // keputusan flash ada di user. (Menggantikan
                    // gerbang blokir v1.4.10 audit #1 khusus mode
                    // Full Flash tunggal ini.)
                    enabled = scRiskCheck && p?.valid == true && client != null,
                ) { Text("Full Flash") }
            },
            dismissButton = { TextButton(onClick = { scPlanDialog = false }) { Text("Cancel") } },
        )
    }

    if (batPlanDialog) {
        val steps = buildBatSteps(batRows, batSelectedKeys)
        AlertDialog(
            onDismissRequest = { batPlanDialog = false },
            title = { Text("Full Flash Confirmation") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Source: flash_all.bat — ${steps.size} steps run VERBATIM in bat order (partition names exactly as written, no slot synthesis). Stops completely at the first failure.", style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    steps.forEach { s ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${s.index + 1}. ${s.label}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (s.fileRelPath != null) "${s.fileRelPath} \u2022 ${formatSize(s.size)}" else s.action.name.lowercase(Locale.US), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = batRiskCheck, onCheckedChange = { batRiskCheck = it })
                        Text(
                            "I understand: these steps rewrite the target phone's firmware exactly as listed above; the cable must not be unplugged during the process; and this feature has NEVER BEEN TESTED ON A REAL PHONE.", style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        batPlanDialog = false
                        startBatFlash()
                    },
                    enabled = batRiskCheck && steps.isNotEmpty() && client != null,
                ) { Text("Full Flash") }
            },
            dismissButton = { TextButton(onClick = { batPlanDialog = false }) { Text("Cancel") } },
        )
    }

    if (ublConfirm) {
        AlertDialog(
            onDismissRequest = { ublConfirm = false },
            title = { Text("Unlock Bootloader (UBL)?") },
            text = {
                Text(
                    "'flashing unlock' will be sent — press VOLUME UP on the target phone to confirm.\n\n" +
                        "UBL ERASES ALL target data automatically. 'OEM Unlocking' must be on in the target's Developer Options."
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
                    "FINAL WARNING: modified partitions / root / custom ROM at lock = RED STATE; recovery may need a paid tool. NEVER TESTED ON A REAL PHONE.\n\n" +
                        "Sequence:\n" +
                        "1. Verify getvar (unlocked=yes, slot=a) — failure = total cancellation.\n" +
                        "2. flashing lock — press VOLUME UP on the target.\n\n" +
                        "After locking: wipe & reboot to initial setup (the lock itself erases the data — no separate erase beforehand)."
                )
            },
            confirmButton = {
                // v1.4.13: dialog Lock BL = kelas bahaya — tombol
                // konfirmasi memakai hitungan mundur 5 detik
                // (keputusan user 3 Des 17:26).
                DangerCountdownButton(label = "Yes, Lock Bootloader", onClick = {
                    lockConfirm = false
                    if (effClaim && !effGfDone && !effScDone) {
                        addLog("LOCK BL: Gate 2 satisfied via USER STATEMENT (full stock flash to both slots claimed already done for this device) — not an app verification.")
                    }
                    if (effClaim && effGfDone && !gfOdmComplete) {
                        addLog("LOCK BL: Gate 2 satisfied via USER STATEMENT for the ODM part — this app's Lock BL Prep session did NOT flash odm/odm_dlkm (not in the package); the user states both are already stock from another path. Not an app verification.")
                    }
                    if (effClaim && effScDone && !scOdmComplete) {
                        addLog("LOCK BL: Gate 2 satisfied via USER STATEMENT for the ODM part — this app's Full Flash Scatter session did NOT flash odm/odm_dlkm (unchecked / not in the package); the user states both are already stock from another path. Not an app verification.")
                    }
                    executeLock()
                })
            },
            dismissButton = { TextButton(onClick = { lockConfirm = false }) { Text("Cancel") } },
        )
    }

    if (lockSlotAConfirm) {
        // v1.2.1: gerbang CommandGuardLogic untuk set_active:a
        // dari helper Lock BL (dulu satu ketukan).
        val cmdId = "set_active:a"
        GuardedCommandDialog(
            title = CommandGuardLogic.warningTitle(cmdId) ?: "Set active slot A?",
            text = CommandGuardLogic.warningText(cmdId) ?: "",
            confirmLabel = "Yes, Set Slot A",
            // v1.4.17: dialog Slot A yang sama dengan seksi
            // Command — ikut hitungan mundur 3 detik.
            countdownSeconds = 3,
            onCancel = { lockSlotAConfirm = false },
            onContinue = {
                lockSlotAConfirm = false
                lockSetSlotA()
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Tab Home — satu kartu status koneksi OTG, tidak ada isi lain.
// ---------------------------------------------------------------------------

@Composable
private fun HomeScreen(
    mode: MtkDevices.Mode,
    device: UsbDevice?,
    bannerRes: Int,
    onOpenTool: (AppNavLogic.Tool) -> Unit = {},
    bannerVideoCompleted: Boolean = false,
    onBannerVideoCompleted: () -> Unit = {},
    onBannerVideoInterrupted: () -> Unit = {},
) {
    // Tata letak Home meniru AZenith (referensi user 24 Nov 2026): banner
    // besar berisi identitas + chip status. Semua isinya data nyata,
    // tanpa teks hiasan.
    // v1.3.2 (penyederhanaan — logika kenyamanan user): Beranda kini
    // ringkas: banner status -> kartu Alat (aksi utama) -> detail
    // (Info perangkat, Riwayat) TERLIPAT, satu ketuk untuk membuka.
    // Dua tile ringkasan lama dibuang: isinya duplikat persis chip
    // status di banner. Kartu "Sesi flash terputus" tetap tampil
    // penuh bila ada — itu peringatan keselamatan, bukan detail.
    val context = LocalContext.current
    var infoOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    val connected = mode != MtkDevices.Mode.UNKNOWN
    val modeLabel = when (mode) {
        MtkDevices.Mode.PRELOADER -> "Preloader"
        MtkDevices.Mode.FASTBOOT -> "Fastboot"
        MtkDevices.Mode.BROM -> "BROM"
        MtkDevices.Mode.DA_MODE -> "DA Mode"
        MtkDevices.Mode.UNKNOWN -> "—"
    }
    val appVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
        } catch (e: Exception) {
            "—"
        }
    }

    // v1.3.6 (G): banner = foto statis (3 foto pilihan user),
    // berganti tiap cold start (rotasi indeks prefs yang sama).
    // Chip status tetap di atas banner, meniru banner AZenith.
    // v1.4.6 (konsep final user 20:35): pas aplikasi dibuka,
    // di atas foto ini diputar SEKALI video banner (file video
    // original yang teksnya diganti + audio original); sesudah
    // selesai, lapisan video memudar (crossfade 500 ms, perintah
    // user 19:55) balik ke foto statis ini — foto TIDAK dibuang.
    // v1.4.8 (aturan user 04:40, dilunakkan 04:42): lapisan
    // video hanya absen permanen bila bannerVideoCompleted —
    // ter-set oleh satu putaran PENUH, atau oleh 2 kali putaran
    // terputus (BANNER_VIDEO_MAX_INTERRUPTIONS). Bila user
    // meninggalkan Beranda di tengah putaran, HomeScreen keluar
    // komposisi & player dilepas; BannerVideo melaporkan
    // onInterrupted, dan saat user kembali lapisan ini terbentuk
    // lagi dari awal (videoLayer=true karena penanda belum
    // ter-set) — video mulai dari detik 0. Error putar
    // (onFailed) hanya memudarkan lapisan pada kunjungan ini —
    // penanda TIDAK ter-set, kunjungan berikut mencoba lagi.
    var videoLayer by remember { mutableStateOf(!bannerVideoCompleted) }
    // v1.4.17 (bug kedip foto statis 6 Des): selama fase video,
    // foto Rei TIDAK digambar di bawah video. Yang tampil
    // menunggu frame pertama = POSTER frame pertama video itu
    // sendiri (banner_poster, ekstrak ffmpeg dari
    // banner_intro.mp4); video live menutupinya tepat saat
    // frame pertamanya ter-render (onFirstFrame). Foto Rei
    // hanya muncul lewat crossfade 500 ms sesudah video
    // selesai/menyerah, atau sebagai fallback bila video gagal.
    var videoFirstFrame by remember { mutableStateOf(false) }
    var videoFailed by remember { mutableStateOf(false) }
    // Selama crossfade keluar, foto Rei digambar di BAWAH video
    // yang memudar — itulah jalur resminya tampil (bukan kedip
    // di awal): video memudar MENUJU foto, persis perilaku lama.
    var fadingOut by remember { mutableStateOf(false) }
    val videoFade = remember { Animatable(1f) }
    val videoScope = rememberCoroutineScope()
    fun fadeVideoLayerOut() {
        fadingOut = true
        videoScope.launch {
            videoFade.animateTo(0f, tween(500, easing = Anim.Ease))
            videoLayer = false
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
            if (videoLayer && !videoFailed) {
                if (fadingOut) {
                    StaticBanner(resId = bannerRes, modifier = Modifier.fillMaxSize())
                }
                // Fase video: poster frame-pertama video (BUKAN
                // foto Rei) selama frame pertama belum tampil.
                if (!videoFirstFrame && !fadingOut) {
                    Image(
                        painter = painterResource(R.drawable.banner_poster),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                BannerVideo(
                    modifier = Modifier.fillMaxSize().alpha(videoFade.value),
                    onCompleted = {
                        onBannerVideoCompleted()
                        fadeVideoLayerOut()
                    },
                    onFailed = {
                        videoFailed = true
                        fadeVideoLayerOut()
                    },
                    onInterrupted = onBannerVideoInterrupted,
                    onFirstFrame = { videoFirstFrame = true },
                )
            } else {
                // Jalur foto statis yang benar: video sudah
                // selesai/menyerah (crossfade membawanya masuk),
                // video gagal (fallback), atau putaran memang
                // sudah tuntas dari sesi sebelumnya.
                StaticBanner(resId = bannerRes, modifier = Modifier.fillMaxSize())
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(
                    if (connected) "Connected" else "Not connected",
                    // v1.3.6 (D): "tidak terhubung" adalah KEADAAN,
                    // bukan kegagalan — chip netral (putih), bukan merah.
                    if (connected) StatusOk else Color(0xFFFFFFFF),
                )
                if (connected) StatusChip(modeLabel, modeColor(mode))
            }
        }
    }

    // v1.3.0: kartu alat — tiga alat dibuka dari sini.
    // Satu alat terbuka pada satu waktu di Beranda.
    SectionCard("Tools") {
        AppNavLogic.Tool.values().forEach { tool ->
            // v1.3.3: kartu alat mengecil halus ke 0,97 saat dipencet
            // (spring bersama pressShrink) — umpan balik tekan yang
            // sama dengan tombol navigasi, versi lebih lembut.
            val toolInteraction = remember { MutableInteractionSource() }
            Card(
                modifier = Modifier.fillMaxWidth()
                    .pressShrink(toolInteraction, 0.97f)
                    .clickable(interactionSource = toolInteraction, indication = ripple()) { onOpenTool(tool) },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                if (tool == AppNavLogic.Tool.BROM) {
                    // v1.4.7 (perintah user 3 Des 03:29): badge
                    // Experimental PINDAH ke baris judul — di
                    // v1.4.3 badge ini nyelep di samping kolom
                    // tagline sampai kalimat BROM patah ("…Send
                    // DA, sesi [badge] DA XFlash…") dan user
                    // menilainya "Jelek" (kedua kalinya, sesudah
                    // 2 Des 18:56). Kini: baris judul = judul +
                    // badge + chevron; tagline SATU teks utuh
                    // selebar kartu di bawahnya. Teks badge &
                    // tagline TIDAK berubah (kunci user 19:49).
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tool.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            ExperimentalBadge(compact = true)
                            Icon(
                                Icons.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            tool.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tool.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                tool.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    // Info perangkat target (v1.3.2: terlipat — detail satu ketuk).
    ExpandableSection("Device Info", expanded = infoOpen, onToggle = { infoOpen = !infoOpen }) {
        InfoRow("Mode", modeLabel, modeColor(mode))
        InfoRow("Vendor ID", device?.let { "0x%04X".format(it.vendorId) } ?: "—")
        InfoRow("Product ID", device?.let { "0x%04X".format(it.productId) } ?: "—")
        InfoRow("USB Name", device?.productName ?: device?.deviceName ?: "—")
        InfoRow("App Version", appVersion)
    }

    // v0.27: kartu sesi flash terputus. Sesi terakhir di file
    // FlashSession yang tidak punya baris END berarti aplikasi mati
    // di tengah sesi flash (proses mati / OOM / host reboot).
    // Kartu ini HANYA informasi — tidak ada resume otomatis menulis.
    var interruptedSession by remember {
        mutableStateOf(FlashSession.read(File(context.filesDir, FlashSession.FILE_NAME)))
    }
    val isess = interruptedSession
    if (isess != null && !isess.finished) {
        SectionCard("Interrupted Flash Session") {
            Text(
                "Wizard ${isess.wizard} (started ${History.timeLabel(isess.startedAt)}) was not recorded as finished — the app was likely closed / its process died mid-session.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
            )
            if (isess.steps.isEmpty()) {
                Text(
                    "No step recorded as finished yet.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            } else {
                Text(
                    "Recorded steps: ${isess.steps.count { it.ok }} done, ${isess.steps.count { !it.ok }} failed/pending.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
                val last = isess.steps.last()
                Text(
                    "Last recorded step: ${last.step} (${last.target}) — ${if (last.ok) "done" else "FAILED/pending"}.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                "WARNING: do not repeat the flash blindly — first check how far the target phone got. This session is NOT resumed automatically.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = {
                FlashSession.clear(File(context.filesDir, FlashSession.FILE_NAME))
                interruptedSession = null
            }) { Text("Checked — Clear Record") }
        }
    }

    // Riwayat aksi (fitur 24 Nov 2026): 10 aksi terakhir, terbaru dulu.
    // Dibaca tiap kali Home dibuka, jadi selalu mengikuti aksi terakhir.
    val history = remember { History.read(context) }
    if (history.isNotEmpty()) {
        ExpandableSection("History", expanded = historyOpen, onToggle = { historyOpen = !historyOpen }) {
            history.take(10).forEach { e ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${History.timeLabel(e.time)}  ${e.action}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                            color = if (e.ok) StatusOk else StatusBad,
                        )
                        Text(
                            if (e.ok) "OK" else "FAILED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (e.ok) StatusOk else StatusBad,
                        )
                    }
                    if (e.detail.isNotEmpty()) {
                        Text(
                            e.detail, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    // v1.3.0: "Sumber & kredit" PINDAH ke destinasi Tentang
    // (tetap SATU tempat, sesuai aturan bahasa user).
}

@Composable
private fun StatusChip(text: String, textColor: Color = Color(0xFFFFFFFF)) {
    Box(
        modifier = Modifier.clip(CircleShape)
            .background(Color(0xFF000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = textColor)
    }
}

@Composable
private fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = valueColor)
    }
}

// ---------------------------------------------------------------------------
// Tab BROM — jalur mati total. Uji read-only membuktikan gerbang DA;
// kirim DA berstatus eksperimental sampai terbukti di perangkat.
// ---------------------------------------------------------------------------

@Composable
private fun BromScreen(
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
            panelLog("Persistent BROM log: $loaded lines from the previous session loaded from internal storage.")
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
            addLog("DA Session: an old attach session clings to a dead BROM connection — discarded ($reason). Writing through it would surely fail; run Send DA in a live BROM session to open a new DA session.")
            disconnectDaSession()
        }
    }

    fun disconnect() {
        // v1.2.4: sesi DA yang menempel ke koneksi BROM ini gugur
        // BERSAMA koneksinya — tanpa ini ia bertahan sebagai sesi
        // basi dan penulisan berikutnya (SYNC_SIGNAL) jatuh ke
        // koneksi mati (log perangkat 28 Nov 14:42:59).
        if (daSession?.isAttachedToBrom == true) {
            addLog("DA Session: the BROM connection owning the attach session was disconnected — the DA session died with it.")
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
        addLog("Stopped by user — BROM session disconnected.")
        // v1.3.7 (B2): satu baris keadaan target sesudah Putuskan.
        addLog("Target may still be alive in DA/preloader mode — power it off completely before the next catch.")
    }

    fun cancelDaSession() {
        bromJob?.cancel()
        bromJob = null
        disconnectDaSession()
        busy = false
        addLog("Stopped by user — DA session disconnected.")
        // v1.3.7 (B2): satu baris keadaan target sesudah Putuskan.
        addLog("Target may still be alive in DA/preloader mode — power it off completely before the next catch.")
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
            addLog("BROM Read-Only Test AUTOMATIC — run immediately after a successful handshake, without waiting for a button.")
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
                addLog("BROM Test: HW code 0x%04X read from a PRELOADER session — does NOT open Linecode T1 (T1 only from a BROM 0x0003 session).".format(hwCode))
            }
            busy = false
            bromReport = report
            report.forEach { addLog("BROM Test: $it") }
            val cfgLine = report.firstOrNull { it.startsWith("Verdict read:") }
            History.record(
                context, "BROM Read-Only Test",
                cfgLine ?: "target config not read",
                cfgLine != null,
            )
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
            addLog("BROM: no BROM/preloader device connected. To trigger it: see 'How to Enter BROM' on this tab — first candidate Vol Down ONLY while plugging in, after that Vol Up+Down press-then-plug. The preloader window is only a few seconds: turn Auto-Detect ON FIRST, then plug in.")
            return
        }
        val stage = BromReadOnlyLogic.detectStage(device.vendorId, device.productId)
        if (!usbManager.hasPermission(device)) {
            addLog("BROM: requesting USB permission...")
            requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_BROM)
            return
        }
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            addLog("BROM: failed to open the connection.")
            // v1.2.4: retry dalam jendela yang sama bila perangkat
            // masih ter-enumerasi (CatchLogic.shouldRetryCatch).
            val presentNow = usbManager.deviceList.values.any {
                it.vendorId == device.vendorId && it.productId == device.productId
            }
            if (CatchLogic.shouldRetryCatch(attempt, presentNow, System.currentTimeMillis() - windowStartMs)) {
                addLogProgress("catch", "Catch: retrying in the same window (attempt ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                connectAttempt(attempt + 1, windowStartMs)
            }
            return
        }
        val brom = BromClient(conn, { addLog(it) }, { key, msg -> addLogProgress(key, msg) })
        if (!brom.open(device)) {
            conn.close()
            addLog("BROM: interface could not be opened.")
            // v1.2.4: retry dalam jendela yang sama — pola yang
            // sama seperti kegagalan openDevice di atas.
            val presentNow = usbManager.deviceList.values.any {
                it.vendorId == device.vendorId && it.productId == device.productId
            }
            if (CatchLogic.shouldRetryCatch(attempt, presentNow, System.currentTimeMillis() - windowStartMs)) {
                addLogProgress("catch", "Catch: retrying in the same window (attempt ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                connectAttempt(attempt + 1, windowStartMs)
            }
            return
        }
        client = brom
        connection = conn
        // v1.2.4: koneksi BROM BARU menggugurkan sesi DA attach
        // milik koneksi sebelumnya (bila ada) — sesi basi tidak
        // boleh menulis ke DA yang hidup di koneksi baru ini.
        invalidateStaleDaSession("new BROM connection attached")
        sessionStage = stage
        sessionPid = device.productId
        val variant = BromReadOnlyLogic.handshakeVariantForPid(device.productId)
        addLog(
            "BROM: connected to ${MtkDevices.idString(device)} — stage ${stage.name}, handshake variant ${variant.name}."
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
                    addLog("Target phone not ready to be caught yet. Unplug the cable, make sure the target phone is fully off, then plug in again.")
                    disconnect()
                } else if (CatchLogic.shouldRetryCatchAfterFailure(attempt, present, elapsed, uninvertedEcho = false)) {
                    addLogProgress("catch", "Catch: retrying in the same window (attempt ${attempt + 1}/${CatchLogic.MAX_CATCH_ATTEMPTS})…")
                    disconnect()
                    connectAttempt(attempt + 1, windowStartMs)
                } else {
                    if (attempt > 1) addLog("Catch: $attempt attempts in one window, all failed.")
                    addLog("BROM: handshake failed — see the log. Try unplug-replug and repeat quickly.")
                    // v1.3.0 (audit C-B3): selama Auto-Detect
                    // bersenjata, sesi gagal-handshake DILEPAS —
                    // dulu client mayat tetap dipegang dan loop
                    // Auto-Detect (yang hanya menyambung saat
                    // client == null) buntu permanen selama
                    // perangkatnya masih tercolok.
                    if (standby) {
                        addLog("Auto-Detect: failed-handshake session released automatically so the next catch is not blocked by a dead session.")
                        disconnect()
                    }
                }
            } else {
                if (stage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                    addLog("PRELOADER session held. Linecode is locked in this session; Send DA is possible with a verified MT6833_2.bin.")
                }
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
            addLog("Auto-Detect active — all MediaTek sightings are recorded. Plug in the target now.")
            while (standby) {
                val elapsedMs = System.currentTimeMillis() - startMs
                val present = usbManager.deviceList.values
                    .filter { it.vendorId == BromReadOnlyLogic.VID_MEDIATEK }
                    .map { BromReadOnlyLogic.UsbDeviceKey(it.vendorId, it.productId) }
                acc.observe(present, elapsedMs).forEach { ev ->
                    val secs = "%.1f".format(ev.atMs / 1000.0)
                    when (ev) {
                        is BromReadOnlyLogic.SightingEvent.Attached -> {
                            addLog("Auto-Detect: seen ${ev.key.label()} (+$secs s)")
                            if (ev.key.productId == BromReadOnlyLogic.PID_PRELOADER) {
                                addLog("Auto-Detect: PRELOADER caught — connecting to hold its session; the BROM Read-Only Test can run from this preloader session.")
                            }
                            if (ev.key.productId == BromReadOnlyLogic.PID_DA_MODE) {
                                // v1.3.7 (B1): 0x2001 dijelaskan,
                                // bukan diam — target masih hidup di
                                // mode DA dan TIDAK akan di-handshake
                                // sebagai preloader oleh loop ini.
                                addLog("Auto-Detect: target still in DA mode (PID 0x2001, DA1 active in RAM) — not preloader; power off completely then plug in again for a new catch.")
                            }
                        }
                        is BromReadOnlyLogic.SightingEvent.Detached ->
                            addLog("Auto-Detect: gone ${ev.key.label()} (+$secs s)")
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
                        addLog("Auto-Detect: the previously held session has left USB — cleaned up so the next sighting can be caught.")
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
                        addLog("Auto-Detect: device ${MtkDevices.classify(device).name} detected, requesting USB permission...")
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
                addLog("BROM: USB permission granted.")
                connect()
            } else {
                // v1.3.0 (audit C-B4): penolakan dicatat waktunya;
                // Auto-Detect meminta lagi sesudah jeda 10 detik
                // selama perangkat masih tercolok (dulu: tidak
                // pernah meminta lagi, tanpa penjelasan di log).
                permRequested = false
                permDeniedAtMs = System.currentTimeMillis()
                addLog("BROM: USB permission denied. Auto-Detect will ask again after a 10-second pause while the device stays plugged in.")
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
                addLog("DA file selected: $daName (${formatSize(bytes?.size?.toLong() ?: -1)})")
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
                        addLog("Backup $partition: failed to write file: ${e.message}")
                        false
                    }
                }
                if (ok) {
                    val sha = DaInspectorLogic.sha256Hex(bytes)
                    backupResultText = "Backup $partition saved: ${formatSize(bytes.size.toLong())}, SHA-256 $sha"
                    addLog("Backup $partition saved (${bytes.size} bytes), SHA-256: $sha")
                    History.record(context, "Backup ${partition.uppercase()}", "SHA-256 $sha", true)
                } else {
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
                        addLog("Failed to read file: ${e.message}")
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
                                "Offline DA scanner: DA1<->DA2 hash binding ${if (bindingOk == true) "MATCH (pos ${binding!!.pos}, mode ${binding.mode})" else "not verified"}.",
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
                addLog("DA & Auth Check: $name -> ${result.kindLabel}")
                if (shaHex != null) addLog("SHA-256: $shaHex")
                if (known != null) {
                    addLog("Known database: MATCH — ${known.displayName}")
                } else if (shaHex != null) {
                    addLog("Known database: not in the known database (not a bad verdict).")
                }
                addLog("Verdict: ${result.verdict}")
                // v1.4.2 (item 4): laporan pemindai DA offline —
                // dihitung di dalam withContext di atas (sampel utuh
                // <= 4 MB + kontainer terparse). Isinya: verifikasi
                // ikat hash DA1<->DA2, pindai 5 marker Carbonara di
                // region DA1, kehadiran modulus tecno.auth + blob
                // modulus SLA DA2 di kontainer. Murni baca file.
                scannerLines.forEach { addLog(it) }
                History.record(context, "DA & Auth Check", "$name: ${result.kindLabel}", true)
            }
        }
    }

    // (Judul layar di TopAppBar v1.3.0.)
    // v1.3.4: mesin deep link pencarian PENSIUN bersama destinasi
    // Cari — seksi lipat (advOpen/guideOpen/diagOpen/fwInfoOpen)
    // dibuka manual lewat judulnya, seperti sebelumnya lewat ketuk.

    SectionCard("Connection",
        infoTitle = "About Connection",
        infoText = "Proven on P661N (firmware V660): Read-Only Test, Send DA accepted + DAA passed, JUMP_DA, DA session synced, storage info read. Not yet proven: Upload DA2 + Partition Table, Backup NVRAM. Held PRELOADER session: enough for Read-Only Test & Send DA. Linecode: only from pure BROM (0x0003).") {
        // v1.4.3 (perintah user 18:06): label Experimental —
        // UI saja, perilaku BROM tidak berubah.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
            ExperimentalBadge()
            Text(
                "Not finished — some paths are not yet proven on a device.",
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
                "Target phone not ready to be caught yet. Unplug the cable, make sure the target phone is fully off, then plug in again.",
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
                        "Connected to PRELOADER — session held, ready to use."
                    sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER ->
                        "Connected to PRELOADER — handshake not successful yet."
                    handshakeOk -> "Connected to BROM — ready to use."
                    else -> "Connected — handshake not successful yet."
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (handshakeOk) StatusOk else StatusWarn,
            )
            if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                // v1.3.5 (C3): pendek & polos — detail PID/gerbang
                // teknis tinggal di log & laporan tes.
                Text(
                    "PRELOADER session, not BROM. Linecode cannot run from here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                "Auto-Detect active: plug in the powered-off target phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            stageInfo = "Observation finished: no USB device was seen at all during the observation window."
            stageAdvice = emptyList()
            addLog("Detection (watch): no USB device seen during the observation.")
        } else {
            val lines = sightings.map { s ->
                val stage = BromReadOnlyLogic.detectStage(s.key.vendorId, s.key.productId)
                "${s.key.label()} — ${BromReadOnlyLogic.stageLabel(stage)} " +
                    "[first seen +${"%.1f".format(s.firstSeenMs / 1000.0)} s, ${if (s.presentNow) "still connected" else "already gone"}]"
            }
            stageInfo = lines.joinToString("\n")
            lines.forEach { addLog("Detection (watch): $it") }
            stageAdvice = sightings
                .map { BromReadOnlyLogic.detectStage(it.key.vendorId, it.key.productId) }
                .distinct()
                .flatMap { BromReadOnlyLogic.stageExplanation(it) }
                .distinct()
            stageAdvice.forEach { addLog("Detection (watch) stage: $it") }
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
                            addLog("Detection (watch): seen ${ev.key.label()} (+$secs s)")
                        is BromReadOnlyLogic.SightingEvent.Detached ->
                            addLog("Detection (watch): gone ${ev.key.label()} (+$secs s)")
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
        infoText = "Upload DA1 to the target's SRAM + execute via JUMP_DA (SEND_DA + JUMP_DA).\n\n• Linecode — requirement: Stage 2 passed + MT6833_2.bin hash-verified. DA1 is hash-bound; the patched anti-rollback DA2 pair is for Upload DA2.\n\n• Classic — extract the DA1 region from the AllInOne container; a PRELOADER session only accepts the hash-pinned MT6833_2.bin (fd05df0a…).\n\nDA lives only in SRAM — no flash writes. To leave the DA session: unplug the cable, power the target on normally. The confirmation dialog shows the security gate (SBC/SLA/DAA) from the last Read-Only Test.") {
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
                            addLog("Last DA file used again: ${rec.name} (${formatSize(bytes.size.toLong())})")
                        } else {
                            addLog("The last DA file can no longer be read \u2014 select the DA file again.")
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
                    "AllInOne container detected: what is sent = DA1 region ${formatSize(daExtraction.bytes.size.toLong())} @0x%08X (sig ${daExtraction.region.sigLen} bytes) — NOT the whole file.".format(daExtraction.region.addr)
                } else {
                    "Not a recognized AllInOne container: file sent as-is as a raw DA image."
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
                "File hash matches the verified MT6833_2.bin, but the patched pair cannot be built from its structure — the ladder stops here; classic Send DA remains available.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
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
                    "PRELOADER session: file matches the verified MT6833_2.bin — Send DA can run from here. DA lives only in SRAM, does not write flash.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
                )
            } else {
                Text(
                    "PRELOADER session: Send DA only accepts the verified MT6833_2.bin. This file does not match.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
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
        infoText = "Experimental. This path loads the Kamakiri2 payload (612 bytes, SHA-256 pinned) into BROM SRAM via the 0xDA primitive, runs the payload, then sends DA1 from the ALREADY-patched pair container (MT6833_2-PAIR-KAMAKIRI.bin, SHA-256 ca053daf…). The same pair's DA2 is used by Stage 3b — 0x10A4C is checked for 00 20 70 47 before BOOT_TO.\n\nGate: active session + pure BROM stage (PID 0x0003) + handshake + pair container passes verifyPair + not busy. A PRELOADER session (0x2000) NEVER opens this mode.\n\nNo preloader crash command. No DA patching in the app. No stock DA2 on this path. Preloader is not touched at all. All device claims: UNSETTLED — never run on any unit.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
            ExperimentalBadge()
            Text(
                "Experimental — this path has never been run on a device.",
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
                    "Verified pair: DA1 ${check.evidence.da1Sha256.take(12)}… • DA2 ${check.evidence.da2NoSigSha256.take(12)}… • 0x10A4C = ${check.evidence.patchAt10A4C} • binding ${if (check.evidence.bindingOk) "MATCH" else "FAILED"}.",
                    style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = StatusOk,
                )
            }
            is DaPatchLogic.PairVerdict.Rejected -> {
                check.reasons.forEach { reason ->
                    Text("Rejected: $reason", style = MaterialTheme.typography.labelMedium, color = StatusWarn)
                }
            }
            null -> {
                Text(
                    "Select MT6833_2-PAIR-KAMAKIRI.bin in the Send DA section first. Other DA files do not open this mode.",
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
            "DA1 is only loaded into SRAM. No flash writes in this mode; Stage 3b afterwards stays read-only (PGPT).",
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
        infoText = "Sync + Storage Info: automatic after JUMP_DA on the same connection (DA1 does not re-enumerate; sync byte 0xC0; pre-sync DA1 lifetime ±20 seconds). PID 0x2001 scan = fallback.\n\nUpload DA2: upload the patched anti-rollback DA2, read PGPT + active slot from the misc partition. Backup NVRAM/NVDATA (read-only) opens afterwards.\n\nDA write commands (WRITE_DATA / FORMAT): built at the protocol layer, proven offline, DELIBERATELY not wired to a button yet — DA2 sessions are not proven on a device. DOWNLOAD / FORMAT_PARTITION are not built.\n\nThis section's buttons = the manual retry path when the automatic chain stops.") {
        if (daSyncedOnBrom && daSession == null) {
            Text(
                "DA is alive on the BROM connection — press Connect DA Session now, DA only lives ±20 seconds.", style = MaterialTheme.typography.labelMedium, color = StatusWarn,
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
                            addLog("DA Session: BROM connection endpoint not available — transport handoff cancelled, try Disconnect then reconnect BROM.")
                            return@FilledTonalButton
                        }
                        val session = DaSessionClient(brom.daConnection()) { addLog(it) }
                        val initial = brom.drainRx()
                        if (!session.attach(inEp, outEp, initial, syncBytePreConsumed = true, iface = brom.daInterface())) {
                            addLog("DA Session: transport handoff to the BROM connection failed.")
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
                        addLog("DA Session: connected through the same BROM connection. Continue to Stage 3a immediately — DA1 does not wait long.")
                        return@FilledTonalButton
                    }
                    // Fallback jujur: pindai perangkat yang sungguh
                    // re-enumerasi sebagai DA mode (PID 0x2001).
                    addLog("DA Session (fallback): no DA sync on this session's BROM connection — scanning for a DA mode device (0x0E8D:0x2001).")
                    val device = usbManager.deviceList.values.firstOrNull {
                        it.vendorId == BromReadOnlyLogic.VID_MEDIATEK && it.productId == 0x2001
                    }
                    if (device == null) {
                        addLog("DA Session: no DA mode device (0x0E8D:0x2001). DA must have jumped & re-enumerated first.")
                        return@FilledTonalButton
                    }
                    if (!usbManager.hasPermission(device)) {
                        addLog("DA Session: requesting USB permission — after it is granted, press this button again.")
                        requestUsbPermission(context, usbManager, device, ACTION_USB_PERMISSION_BROM)
                        return@FilledTonalButton
                    }
                    val conn = usbManager.openDevice(device)
                    if (conn == null) {
                        addLog("DA Session: failed to open the connection.")
                        return@FilledTonalButton
                    }
                    val session = DaSessionClient(conn) { addLog(it) }
                    if (!session.open(device)) {
                        conn.close()
                        addLog("DA Session: interface could not be opened.")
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
                    addLog("DA Session: connected to a DA mode device.")
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text("Connect DA Session")
            }
        } else {
            Text(
                if (daSession!!.sessionSynced) "DA Session synced (agent: ${daSession!!.connectionAgent ?: "?"})." else "DA Session connected — not synced yet.",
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
                invalidateStaleDaSession("before Stage 3a")
                val session = daSession ?: run { return@FilledTonalButton }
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
                        fsFile(), "Stage 3a sync + storage info",
                        info?.kindLabel ?: "not read", info != null,
                    )
                    if (info != null) {
                        daStorage = info
                        ladder = LinecodeLogic.onT3aPassed(ladder)
                        addLog("Stage 3a PASSED: DA1 alive, storage info read.")
                        History.record(context, "Linecode Stage 3a", "storage ${info.kindLabel} total ${info.totalSize}", true)
                    } else {
                        addLog("Stage 3a not passed yet — details in the DA session log.")
                        History.record(context, "Linecode Stage 3a", "storage info not read", false)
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
                "Sync is locked until DA jumps in this session (Send DA).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        daStorage?.let { info ->
            Text(
                "Storage read (3a): ${info.kindLabel}, block ${info.blockSize} bytes, total ${formatSize(info.totalSize)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = StatusOk,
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
                invalidateStaleDaSession("before Stage 3b")
                val session = daSession ?: run { return@FilledTonalButton }
                // v1.3.7 (A): sesi yang sudah ditolak BOOT_TO mati
                // untuk 3b — satu baris vonis netral, tanpa spam
                // ERROR generik 0xC0010001 seperti log v1.3.6.
                if (session.bootToRejected) {
                    addLog("Stage 3b: DA session already rejected by BOOT_TO — disconnect the session, power the target off completely, then Send DA again for a new session.")
                    return@FilledTonalButton
                }
                val pair = kamakiriPair?.pair ?: daPair
                val bytes = daBytes
                val kPair = kamakiriPair
                if (kPair == null && bytes == null) {
                    addLog("Stage 3b: DA file not loaded — select a DA file in the Send DA section first.")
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
                    addLog("Stage 3b: DA2 region cannot be extracted from the selected DA file — 3b needs a complete AllInOne container.")
                    return@FilledTonalButton
                }
                if (kPair != null) {
                    // v1.4.14: penanda patch diperiksa SEBELUM BOOT_TO.
                    // Salah penanda = slot mismatch; jangan kirim.
                    if (!Kamakiri2Logic.hasPatchMarker(da2)) {
                        addLog("Stage 3b (Kamakiri2): marker 0x10A4C is not 00 20 70 47 — slot mismatch, BOOT_TO cancelled.")
                        return@FilledTonalButton
                    }
                    addLog("Stage 3b (Kamakiri2): 0x10A4C = 00 20 70 47 verified before BOOT_TO.")
                }
                addLog("Stage 3b: upload DA2 ${if (kPair != null) "patched (Kamakiri2 pair)" else if (daSentPatched) "patched (ladder patched-DA1 pair)" else "stock unpatched (stock DA1 pair of this session)"} — ${da2.size} bytes.")
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        if (!session.bootToDa2(da2Addr, da2)) {
                            return@withContext if (kPair != null) {
                                "BOOT_TO DA2 failed — if the status is 0xC0070004 that is a slot/hash mismatch (pair DA2 does not match the running DA1); 3b cancelled, DA session dead for 3b."
                            } else {
                                "BOOT_TO DA2 failed — device status in the log. DA session dead for 3b; disconnect the session then Send DA again for a new session."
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
                            return@withContext "Partition table category = 0x%02X (not GPT 0x64 — PMT is not parsed by this app). DA2 is alive, but PGPT is not promised for PMT tables.".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("DA Session: UPLOAD PGPT failed — trying READ_DATA from the start of the user section.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                            }
                        }
                        if (block == null) {
                            return@withContext "PGPT could not be read via UPLOAD or READ_DATA."
                        }
                        val gpt = DaSessionLogic.parseGpt(block)
                            ?: return@withContext "PGPT block read but GPT parse failed (CRC/signature mismatch) — result not trusted."
                        pgptEntries = gpt.partitions
                        val misc = session.uploadPartition("misc")
                        activeSlotText = misc?.let { DaSessionLogic.parseActiveSlot(it) }
                        "PGPT read: ${gpt.partitions.size} partitions (sector ${gpt.sectorSize}). Active slot from misc: ${activeSlotText ?: "not read/no slot (mtkclient definition @0x800, not yet verified on P661N)"}."
                    }
                    // v1.3.5 (C1): penjaga pembatalan — sama seperti
                    // Tahap 3a di atas.
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Stage 3b: $outcome")
                    FlashSession.step(
                        fsFile(), "Stage 3b upload DA2 + read PGPT",
                        if (outcome.startsWith("PGPT read")) "PGPT read" else "failed",
                        outcome.startsWith("PGPT read"),
                    )
                    if (outcome.startsWith("PGPT read")) {
                        // Tangga tuntas — sesi flash ditutup berhasil.
                        FlashSession.end(fsFile(), true)
                        ladder = LinecodeLogic.onT3bPassed(ladder)
                        History.record(context, "Linecode Stage 3b", outcome, true)
                    } else {
                        History.record(context, "Linecode Stage 3b", outcome, false)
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
                "DA session rejected by BOOT_TO — disconnect the session, power the target off completely, then Send DA again.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v1.3.6 (A): syarat 3b dinyatakan di baris status —
        // tombol tidak lagi abu-abu tanpa penjelasan. 3b terbuka
        // di sesi tersinkron mana pun (klasik atau Linecode).
        if (!LinecodeLogic.canRunT3b(ladder) && !ladder.t3bPassed) {
            Text(
                "Upload DA2 is locked until the DA session is synced (Sync + Storage Info passed).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                invalidateStaleDaSession("before Probe DA1")
                val session = daSession ?: run { return@FilledTonalButton }
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        addLog("Probe DA1: sending GET_PARTITION_TBL_CATA + UPLOAD \"PGPT\" + READ_DATA at the DA1 stage (before BOOT_TO DA2).")
                        var unsupportedSeen = false
                        val cata = session.readPartitionTblCata()
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        pgptCata = cata
                        if (cata != null && cata != DaSessionLogic.PARTITION_TBL_CATA_GPT) {
                            return@withContext "DA1 answered partition table category = 0x%02X (not GPT 0x64 — PMT is not parsed by this app).".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("DA Session: UPLOAD PGPT failed — trying READ_DATA from the start of the user section.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                                if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                            }
                        }
                        when (DaSessionLogic.da1ProbeVerdict(cata, block != null, unsupportedSeen)) {
                            DaSessionLogic.Da1ProbeVerdict.READ -> {
                                val gpt = DaSessionLogic.parseGpt(block!!)
                                if (gpt == null) {
                                    "PGPT block read at the DA1 stage but GPT parse failed (CRC/signature mismatch) — result not trusted."
                                } else {
                                    pgptEntries = gpt.partitions
                                    "PASSED — PGPT read at the DA1 stage: ${gpt.partitions.size} partitions (sector ${gpt.sectorSize}); the DA1 stage serves partition table reads without BOOT_TO DA2."
                                }
                            }
                            DaSessionLogic.Da1ProbeVerdict.REJECTED ->
                                "DA1-stage read commands answered UNSUPPORTED_COMMAND (0xC0010003) — the DA1 stage does not serve CATA/UPLOAD/READ_DATA; the read-partitions-via-DA1 hypothesis is dead."
                            DaSessionLogic.Da1ProbeVerdict.TRANSPORT_FAILED ->
                                "transport stuck/timeout — no device status read as a verdict; the session may be dead. Disconnect the session, power the target off completely, then Send DA again for a new session."
                            DaSessionLogic.Da1ProbeVerdict.CATEGORY_NOT_GPT ->
                                // Sudah ditangani cabang kategori di atas.
                                "partition table category is not GPT."
                        }
                    }
                    // Penjaga pembatalan yang sama seperti Tahap 3a/3b.
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Probe DA1: $outcome")
                    val probeOk = outcome.startsWith("PASSED")
                    FlashSession.step(
                        fsFile(), "Probe DA1 read partition table",
                        if (probeOk) "PGPT read at DA1 stage" else "failed",
                        probeOk,
                    )
                    if (probeOk) {
                        History.record(context, "Probe DA1", outcome, true)
                    } else {
                        History.record(context, "Probe DA1", outcome, false)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !daSession!!.da2Stage && !busy,
        ) {
            Text("Partition Table via DA1")
        }
        Text(
            "Read the partition table at the DA1 stage: GET_PARTITION_TBL_CATA, UPLOAD PGPT, READ_DATA. No BOOT_TO DA2, read-only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (pgptEntries.isNotEmpty()) {
            Text(
                "PGPT (category 0x${pgptCata?.toString(16) ?: "?"}): ${pgptEntries.size} partitions", style = MaterialTheme.typography.titleSmall, color = StatusOk,
            )
            pgptEntries.forEach { p ->
                Text(
                    "%-16s @0x%08X  %s".format(p.name, p.address, formatSize(p.size)), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                )
            }
            activeSlotText?.let {
                Text("Active slot (from misc): $it", style = MaterialTheme.typography.labelMedium)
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
                invalidateStaleDaSession("before Probe DA1 v2")
                val session = daSession ?: run { return@FilledTonalButton }
                busy = true
                launchBrom {
                    val outcome = withContext(Dispatchers.IO) {
                        addLog("Probe DA1 v2: sending CATA as MAJOR command 0x00040009 + selector 0, then UPLOAD \"PGPT\" / READ_DATA at the DA1 stage.")
                        var unsupportedSeen = false
                        val cata = session.readPartitionTblCataMajor()
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        pgptCata = cata
                        if (cata != null && cata != DaSessionLogic.PARTITION_TBL_CATA_GPT) {
                            return@withContext "DA1 answered category (major) = 0x%02X (not GPT 0x64).".format(cata)
                        }
                        var block = session.uploadPartition("PGPT")
                        if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                        if (block == null) {
                            val info = session.storageInfo
                            if (info != null) {
                                addLog("DA Session: UPLOAD PGPT failed — trying READ_DATA from the start of the user section.")
                                block = session.readData(0, DaSessionLogic.GPT_READ_SIZE.toLong())
                                if (session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND) unsupportedSeen = true
                            }
                        }
                        when (ProbeV142Logic.cataMajorVerdict(-1, cata, block != null, unsupportedSeen)) {
                            ProbeV142Logic.CataMajorVerdict.READ -> {
                                val gpt = DaSessionLogic.parseGpt(block!!)
                                if (gpt == null) {
                                    "PGPT block read (major CATA) but GPT parse failed — result not trusted."
                                } else {
                                    pgptEntries = gpt.partitions
                                    "PASSED — PGPT read at the DA1 stage via major CATA: ${gpt.partitions.size} partitions (sector ${gpt.sectorSize})."
                                }
                            }
                            ProbeV142Logic.CataMajorVerdict.REJECTED ->
                                "Major CATA / read set answered UNSUPPORTED_COMMAND (0xC0010003) — major addressing is also rejected by the DA1 stage."
                            ProbeV142Logic.CataMajorVerdict.TRANSPORT_FAILED ->
                                "transport stuck/timeout with no verdict status — disconnect the session, power the target off completely, then Send DA again."
                            ProbeV142Logic.CataMajorVerdict.CATEGORY_NOT_GPT ->
                                "partition table category is not GPT."
                        }
                    }
                    if (!isActive) return@launchBrom
                    busy = false
                    addLog("Probe DA1 v2: $outcome")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !daSession!!.da2Stage && !busy,
        ) {
            Text("Partition Table via DA1 v2")
        }
        Text(
            "CATA as major command 0x00040009 (not DEVICE_CTRL), then UPLOAD PGPT / READ_DATA. No BOOT_TO DA2, read-only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // v1.4.2 (item 2): probe devinfo DA1 — devctrl GET yang
        // belum pernah dipakai aplikasi (RAM/USB speed/chip id/
        // random id/HRID/storage life cycle), berurutan, toleran
        // per item. Tanpa perintah SET.
        FilledTonalButton(
            onClick = {
                invalidateStaleDaSession("before Probe Devinfo DA1")
                val session = daSession ?: run { return@FilledTonalButton }
                busy = true
                launchBrom {
                    withContext(Dispatchers.IO) { session.runDa1DevinfoProbe() }
                    if (!isActive) return@launchBrom
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = daSession != null && daSession!!.sessionSynced && !busy,
        ) {
            Text("DA1 Devinfo Probe")
        }
        // ---- Backup NVRAM/NVDATA (E): read-only, hanya sesudah 3b ----
        Text(
            "Partition backup via DA session (read-only). No restore, no IMEI writing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            addLog("Backup ${partition.uppercase()} REJECTED: partition '$partition' is not in the PGPT read this session (${pgptEntries.size} partitions recorded) — the app does not read from guessed names/addresses.")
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
                                addLog("Backup $partition: partition not read from the DA session.")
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
                "Backup is locked until Stage 3b passes (PGPT read from DA2).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        infoText = "Read-only from a held BROM (0x0003) / preloader (0x2000) session: HW code, target config (SBC/SLA/DAA bits), SOC ID, ME ID. No SEND_AUTH, no SEND_DA, no answering auth challenges. The report states the stage as-is — a preloader session is never reported as BROM.\n\nWatch 15 seconds: monitor USB enumeration, record every MediaTek sighting + relative timestamp.") {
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
                    addLog("Detection (watch): observing USB for 15 seconds — plug in the target NOW (Auto-Detect is not needed for this).")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy || watching,
        ) {
            Text(
                if (watching) {
                    "Stop & View Results (${15 - (watchElapsedMs / 1000).toInt()} s left)"
                } else {
                    "Detect MediaTek Device (Watch 15 s)"
                }
            )
        }
        if (watching) {
            Text(
                "Observing… ${(watchElapsedMs / 1000).toInt()} / 15 s — ${watchSightings.size} distinct devices seen so far.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
            )
            watchSightings.forEach { s ->
                Text(
                    "${s.key.label()} — first +${"%.1f".format(s.firstSeenMs / 1000.0)} s${if (s.presentNow) "" else " (already gone)"}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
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
                    color = if (line.startsWith("Preloader ALIVE")) StatusWarn else Color.Unspecified,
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
                    line.startsWith("SLA: ACTIVE") || line.startsWith("DAA: ACTIVE") -> StatusWarn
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
                    "Current session is PRELOADER — Stage 1 only opens from a pure BROM session (0x0003), even though the Read-Only Test reads fine from a preloader session."
                hwCodeRead == null -> "Requirement: run the BROM Read-Only Test first until the HW code is read."
                hwCodeRead != LinecodeLogic.HW_CODE -> "HW code read 0x%04X — Linecode in this app is only for MT6833 (0x989). Stage 1 locked.".format(hwCodeRead)
                ladder.t1Passed -> "Stage 1 PASSED this session — the CDC bug is alive. Stage 2 open."
                else -> "HW code 0x989 matches. Stage 1 ready to run."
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
                        addLog("Linecode T1: wValue variant 0x02FF inconclusive — trying fallback 0x0200 (HOLE-1 spec).")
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
                        fsFile(), "Stage 1 read-only primitive",
                        "wValue 0x%04X — verdict %s".format(usedWValue, verdict.first.name),
                        verdict.first == LinecodeLogic.T1Verdict.ALIVE,
                    )
                    if (verdict.first == LinecodeLogic.T1Verdict.ALIVE) {
                        ladder = LinecodeLogic.onT1Passed(ladder)
                    } else {
                        // Vonis DEAD = tangga terbukti mati untuk unit
                        // ini — sesi ditutup tercatat. INCONCLUSIVE
                        // dibiarkan terbuka (boleh diulang; start T1
                        // berikutnya menimpa catatan dengan bersih).
                        if (verdict.first == LinecodeLogic.T1Verdict.DEAD) FlashSession.end(fsFile(), false)
                    }
                    History.record(context, "Linecode Stage 1", verdict.first.name, verdict.first == LinecodeLogic.T1Verdict.ALIVE)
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
                "Asset payload did not pass SHA-256 verification against the spec value — Stage 2 locked for safety.",
                // v1.3.6 (D): keadaan gerbang keamanan = abu penanda, bukan merah.
                style = MaterialTheme.typography.labelMedium, color = StatusWarn,
            )
        }
        when {
            ladder.t2Passed -> Text(
                "Stage 2 PASSED this session — BROM defused. Next rung: Send DA.", style = MaterialTheme.typography.labelMedium, color = StatusOk,
            )
            !ladder.t1Passed -> Text(
                "LOCKED — Stage 1 must succeed first in the same BROM session.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    "Known database: MATCH — ${known.displayName}", style = MaterialTheme.typography.titleSmall, color = knownColor,
                )
                Text(known.identity, style = MaterialTheme.typography.bodySmall)
            } else if (inspectSha256 != null) {
                Text(
                    "Not in the known hash database (small database — only files already dissected). Not a bad verdict; see the parse results below.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        "HW entry 0x%04X (sub 0x%04X): ${e.regions.size} regions — ".format(e.hwCode, e.hwSubCode) +
                            e.regions.joinToString("; ") { reg ->
                                "@0x%X length %d (sig %d)".format(reg.addr, reg.length, reg.sigLen)
                            }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    )
                }
            }
            if (r.gfhBlocks.isNotEmpty()) {
                Text(
                    "GFH blocks: " + r.gfhBlocks.joinToString(", ") { "${it.typeName} @0x%X (${it.size} B)".format(it.offset) }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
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
            "The P661N test point has never been published — do not trust test point photos of other models.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                "Most likely cause: ${diag.cause}", style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Proven way out: ${diag.provenExit}", style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Evidence class: ${diag.sourceClass}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            "Official P661N-GL OTA chain (checked 27 Nov 2026):", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FirmwareInfoLogic.chain.forEach { step ->
            Text(
                "${step.from} → ${step.to}  •  ${step.sizeLabel}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            )
        }
        Text(
            "Build fingerprint V660:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            title = { Text("Send DA now?") },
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
                        "\n\nLINECODE LADDER ACTIVE: what is sent = DA1 hash-bound to the patched DA2 (anti-rollback patched at ${daPair!!.antiRollbackPatched} points in DA2)."
                    ladder.t2Passed && ladderPairResult is DaPatchLogic.LadderPairResult.HashRejected ->
                        "\n\nLINECODE LADDER: this file is REJECTED for the ladder — its SHA-256 ${(ladderPairResult as DaPatchLogic.LadderPairResult.HashRejected).actualSha256} is not the verified MT6833_2.bin (fd05df0a…). Classic DA1 is sent; Upload DA2 is not possible from this file."
                    ladder.t2Passed ->
                        "\n\nLINECODE LADDER: this file is not a patched container — classic DA1 is sent. Upload DA2 needs MT6833_2.bin."
                    else -> ""
                }
                // v1.2.0: dari sesi PRELOADER, dialog menyatakan jalur
                // & sifat SRAM-nya secara eksplisit — DA dimuat ke
                // SRAM, bukan ditulis ke flash, dan keluarnya cabut +
                // nyalakan normal.
                val preloaderNote = if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) {
                    "\n\nPRELOADER PATH: hash-pinned MT6833_2.bin — signed DA, loaded into SRAM only, does NOT write flash. To leave the session: unplug the cable, power the target on as usual."
                } else {
                    ""
                }
                Text(
                    "File: $daName\nDestination: target RAM via ${if (sessionStage == BromReadOnlyLogic.MtkStage.PRELOADER) "preloader" else "BROM"}." + ladderNote + preloaderNote + "\n\n" +
                        if (gate != null) {
                            "Last gate (Read-Only Test): " +
                                "SBC=${if (gate.sbc) "ACTIVE" else "off"}, SLA=${if (gate.sla) "ACTIVE" else "off"}, DAA=${if (gate.daa) "ACTIVE" else "off"}." +
                                (if (gate.sla || gate.daa) {
                                    "\n\nWARNING: SLA/DAA active — a generic DA will almost certainly be rejected by BROM."
                                } else {
                                    "\n\nSLA & DAA off — the DA signature gate is open."
                                }) +
                                "\n\nWhat is sent: the extracted DA1 region. 'Sent' only succeeds if BROM answers OK."
                        } else {
                            "Security gate not read this session yet — run the Read-Only Test first. Sending can still be tried."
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
                                panelProgress("da-chain", "DA Chain: retrying SEND_DA — attempt $attemptsUsed/${DaChainLogic.MAX_CHAIN_ATTEMPTS}…")
                                addLog("DA Chain: retrying SEND_DA — attempt $attemptsUsed/${DaChainLogic.MAX_CHAIN_ATTEMPTS}…")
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
                                    "SEND_DA not accepted — details in the log."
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
                                        "DA sent, JUMP_DA not OK — see the log."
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
                                                "DA sent, but the DA alive sign (byte 0xC0) could not be read. Details in the log."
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
                                                    "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive. Press Connect DA Session, then Sync + Storage Info."
                                                } else {
                                                    attChainTried = true
                                                    val inEp = brom.daInEndpoint()
                                                    val outEp = brom.daOutEndpoint()
                                                    if (inEp == null || outEp == null) {
                                                        addLog("Automatic DA chain: BROM connection endpoint not available — chain stopped before attach. The 'Connect DA Session' button can still be tried while DA is alive.")
                                                        "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive, but the DA session could not be attached (endpoint not available). Details in the log."
                                                    } else {
                                                        val session = DaSessionClient(brom.daConnection()) { addLog(it) }
                                                        attSession = session
                                                        when {
                                                            !session.attach(inEp, outEp, brom.drainRx(), syncBytePreConsumed = true, iface = brom.daInterface()) ->
                                                                "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive, but the DA session could not be attached. Details in the log."
                                                            !session.syncSession() ->
                                                                "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive, but the DA session is not synced yet. Press Sync + Storage Info to try again — DA only lives ±20 seconds."
                                                            else -> {
                                                                val info = session.readStorageInfo()
                                                                attStorage = info
                                                                if (info != null) {
                                                                    session.readExpireDate()
                                                                    "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive, Stage 3a passed automatically (storage info read)."
                                                                } else {
                                                                    "DA JUMPED and sync byte 0xC0 read on the same connection — DA is alive and synced, but storage info could not be read. Details in the log."
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            else -> {
                                                attFailedStep = DaChainLogic.ChainStep.SYNC_BYTE
                                                "DA sent, but the first byte after the jump is 0x%02X — not the DA alive sign (0xC0). Details in the log.".format(syncByte)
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
                            addLog("DA chain FAILED after $attemptsUsed attempts — unplug-replug the target, then press Send DA again.")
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
                            FlashSession.step(fsFile(), "Send DA (ladder)", daName, jumpedOk)
                        }
                        // v1.0: lompatan DA yang OK membuka gerbang
                        // Tahap 3 (sesi DA) di tangga sesi ini.
                        if (jumpedOk && ladder.t2Passed) {
                            ladder = LinecodeLogic.onDaJumped(ladder)
                            addLog("Ladder: DA jumped after Stage 2 — Stage 3 (DA Session) open.")
                        } else if (jumpedOk) {
                            // v1.2.0: lompatan KLASIK (sesi BROM tanpa
                            // Tahap 2, atau sesi PRELOADER dengan DA
                            // terpin hash). v1.3.6 (A): membuka 3a DAN
                            // — sesudah sesi tersinkron — 3b; gerbang
                            // khusus-tangga lama dicabut (canRunT3b).
                            ladder = LinecodeLogic.onClassicDaJumped(ladder)
                            addLog("Classic Send DA: DA jumped — Sync + Storage Info opens from this classic jump; Upload DA2 also opens after the session is synced (v1.3.6).")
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
                            FlashSession.step(fsFile(), "Stage 3a sync + storage info (automatic)", chainInfo.kindLabel, true)
                            addLog("Stage 3a PASSED (automatic chain after the jump): DA alive, storage info read.")
                            History.record(context, "Linecode Stage 3a", "storage ${chainInfo.kindLabel} total ${chainInfo.totalSize} (automatic)", true)
                        } else if (autoChainTried) {
                            FlashSession.step(fsFile(), "Stage 3a sync + storage info (automatic)", "not read", false)
                            addLog("Stage 3a (automatic chain) not passed yet — see the DA session log for the rung that refused.")
                            History.record(context, "Linecode Stage 3a", "automatic chain: storage info not read", false)
                        }
                        addLog(outcome)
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
                    "This mode is only for units ALREADY parked in BROM (PID 0x0003) on their own. A preloader session is not enough and will not open this mode.\n\n" +
                        "Sequence executed: load the 612-byte Kamakiri2 payload (SHA-256 pinned) into SRAM via the 0xDA primitive → payload handshake (A0 0A 50 05) + ACK (A1 A2 A3 A4) → SEND_DA with DA1 from the already-patched pair container → JUMP_DA → automatic Stage 3a chain.\n\n" +
                        "Preloader is NOT touched. No crash command. No DA patching in the app. DA1 is only in SRAM, not a flash write. Afterwards Stage 3b uses the pair DA2 and checks 0x10A4C = 00 20 70 47 before BOOT_TO.\n\n" +
                        "This path has never been run on any device. Continue?",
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
                            addLog("Kamakiri2: gate rejected — ${kamakiriGate.text}")
                            return@Button
                        }
                        busy = true
                        launchBrom {
                            addLog("Kamakiri2: starting — BROM 0x0003 session, pair verified, payload pinned.")
                            val patch = withContext(Dispatchers.IO) { brom.kamakiri(payload, t1WValue) }
                            if (!isActive) return@launchBrom
                            if (patch.verdict != Kamakiri2Logic.StepVerdict.OK) {
                                val label = if (patch.verdict == Kamakiri2Logic.StepVerdict.TRANSPORT) "TRANSPORT" else "FAILED"
                                busy = false
                                kamakiriStatus = "Kamakiri2 FAILED ($label): ${patch.detail}."
                                addLog("Kamakiri2 FAILED ($label): ${patch.detail}.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "payload $label", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "payload $label", false)
                                return@launchBrom
                            }
                            addLog("Kamakiri2 PASSED: payload answered — handshake + ACK match.")
                            val pair = verified.pair
                            val da1Sent = withContext(Dispatchers.IO) {
                                brom.sendDa(pair.da1Patched, pair.da1SigLen.toInt(), Kamakiri2Logic.DA_LOAD_ADDR)
                            }
                            if (!isActive) return@launchBrom
                            if (!da1Sent) {
                                busy = false
                                kamakiriStatus = "Kamakiri2 FAILED: pair SEND_DA rejected by BROM."
                                addLog("Kamakiri2 FAILED: pair SEND_DA rejected by BROM — DA1 not accepted.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "SEND_DA rejected", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "SEND_DA rejected", false)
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
                                kamakiriStatus = "Kamakiri2 FAILED: JUMP_DA not OK."
                                addLog("Kamakiri2 FAILED: DA1 sent, JUMP_DA not OK — see the log.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "JUMP_DA failed", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "JUMP_DA failed", false)
                                return@launchBrom
                            }
                            val syncByte = withContext(Dispatchers.IO) { brom.consumeDaSyncByte() }
                            if (!isActive) return@launchBrom
                            if (syncByte == null || !DaSessionLogic.isDaSyncByte(syncByte)) {
                                busy = false
                                kamakiriStatus = "Kamakiri2 FAILED: DA alive sign (byte 0xC0) could not be read."
                                addLog("Kamakiri2 FAILED: DA1 sent and jumped, but byte 0xC0 could not be read.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "0xC0 not read", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "0xC0 not read", false)
                                return@launchBrom
                            }
                            ladder = LinecodeLogic.onClassicDaJumped(ladder)
                            addLog("Kamakiri2: DA1 jumped and byte 0xC0 read — attaching the DA session automatically.")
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
                                kamakiriStatus = "Kamakiri2 PASSED: payload + DA1 + JUMP + automatic Stage 3a (storage ${info.kindLabel})."
                                addLog("Kamakiri2 PASSED: payload, SEND_DA, JUMP_DA, 0xC0, DA session synced, storage info read.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "3a ${info.kindLabel}", true)
                                History.record(context, "BROM Patch (Kamakiri2)", "3a ${info.kindLabel}", true)
                            } else {
                                val why = when (code) {
                                    1 -> "BROM connection endpoint not available"
                                    2 -> "DA session could not be attached"
                                    3 -> "DA session not synced yet"
                                    else -> "storage info not read"
                                }
                                kamakiriStatus = "Kamakiri2: DA1 jumped, but Stage 3a has not passed yet ($why). Press Connect DA Session while DA is still alive."
                                addLog("Kamakiri2: DA1 jumped, but Stage 3a has not passed yet — $why.")
                                FlashSession.step(fsFile(), "BROM Patch (Kamakiri2)", "3a failed: $why", false)
                                History.record(context, "BROM Patch (Kamakiri2)", "3a failed: $why", false)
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
            title = { Text("Linecode Stage 2 — warning") },
            text = {
                Text(
                    "This stage WRITES the target phone's BROM session memory (SRAM): the Linecode payload is written to 0x100A00 and the execution pointer is aimed there.\n\n" +
                        "What is proven from the code of two reference implementations (mtkclient + Penumbra): this write only lives in the running BROM session — it does NOT write flash, is NOT permanent, and disappears completely when power is removed. Failing midway = target phone hangs in BROM; recovery is a power cycle (hold the power button / unplug-replug the cable), not a permanent brick.\n\n" +
                        "Even so: this is the first writing stage on this app's BROM path and has NEVER been tested on any phone. Continue?",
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
                            FlashSession.step(fsFile(), "Stage 2 trigger payload", "SRAM 0x100A00", ok)
                            if (ok) {
                                ladder = LinecodeLogic.onT2Passed(ladder)
                                t2DoneText = "Stage 2 PASSED — the SRAM write-read test proves BROM is defused (details in the log)."
                                History.record(context, "Linecode Stage 2", "SRAM write-read test passed", true)
                            } else {
                                t2DoneText = "Stage 2 FAILED — defuse not proven yet (details in the log). If the target phone hangs in BROM: power cycle."
                                History.record(context, "Linecode Stage 2", "SRAM write-read test failed", false)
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

