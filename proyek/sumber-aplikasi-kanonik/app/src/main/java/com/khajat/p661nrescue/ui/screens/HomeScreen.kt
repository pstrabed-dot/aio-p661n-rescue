// ui/screens/HomeScreen.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.screens

import android.hardware.usb.UsbDevice
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.ui.BANNER_VIDEO_MAX_INTERRUPTIONS
import com.khajat.p661nrescue.ui.BannerVideo
import com.khajat.p661nrescue.ui.StaticBanner
import com.khajat.p661nrescue.ui.StatusBad
import com.khajat.p661nrescue.ui.StatusOk
import com.khajat.p661nrescue.ui.StatusWarn
import com.khajat.p661nrescue.ui.components.Anim
import com.khajat.p661nrescue.ui.components.ExpandableSection
import com.khajat.p661nrescue.ui.components.ExperimentalBadge
import com.khajat.p661nrescue.ui.components.InfoRow
import com.khajat.p661nrescue.ui.components.SectionCard
import com.khajat.p661nrescue.ui.components.StatusChip
import com.khajat.p661nrescue.ui.components.pressShrink
import com.khajat.p661nrescue.ui.modeColor
import com.khajat.p661nrescue.usb.AppNavLogic
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.MtkDevices
import java.io.File
import kotlinx.coroutines.launch

@Composable
internal fun HomeScreen(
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
    val videoFade = remember { Animatable(1f) }
    val videoScope = rememberCoroutineScope()
    fun fadeVideoLayerOut() {
        videoScope.launch {
            videoFade.animateTo(0f, tween(500, easing = Anim.Ease))
            videoLayer = false
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
            StaticBanner(resId = bannerRes, modifier = Modifier.fillMaxSize())
            if (videoLayer) {
                BannerVideo(
                    modifier = Modifier.fillMaxSize().alpha(videoFade.value),
                    onCompleted = {
                        onBannerVideoCompleted()
                        fadeVideoLayerOut()
                    },
                    onFailed = {
                        fadeVideoLayerOut()
                    },
                    onInterrupted = onBannerVideoInterrupted,
                )
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(
                    if (connected) "Terhubung" else "Tidak terhubung",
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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
                "Wizard ${isess.wizard} (mulai ${History.timeLabel(isess.startedAt)}) tidak tercatat selesai — aplikasi kemungkinan tertutup / prosesnya mati di tengah sesi.", style = MaterialTheme.typography.bodySmall, color = StatusWarn,
            )
            if (isess.steps.isEmpty()) {
                Text(
                    "Belum ada langkah yang tercatat selesai.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            } else {
                Text(
                    "Langkah tercatat: ${isess.steps.count { it.ok }} selesai, ${isess.steps.count { !it.ok }} gagal/tertunda.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
                val last = isess.steps.last()
                Text(
                    "Langkah terakhir tercatat: ${last.step} (${last.target}) — ${if (last.ok) "selesai" else "GAGAL/tertunda"}.", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                "PERINGATAN: jangan ulangi flash secara buta — cek dulu HP target sampai langkah mana. Sesi ini TIDAK dilanjutkan otomatis.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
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
                            if (e.ok) "OK" else "GAGAL",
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

