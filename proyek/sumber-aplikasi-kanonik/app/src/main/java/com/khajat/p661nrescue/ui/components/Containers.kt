// ui/components/Containers.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.ui.StatusBad
import com.khajat.p661nrescue.ui.StatusOk
import com.khajat.p661nrescue.ui.StatusWarn
import com.khajat.p661nrescue.usb.CommandGuardLogic
import kotlinx.coroutines.delay

@Composable
internal fun ExpandableSection(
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
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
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
                    contentDescription = if (expanded) "Tutup" else "Buka",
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
internal fun DangerCountdownButton(
    label: String,
    onClick: () -> Unit,
) {
    var remaining by remember { mutableStateOf(5) }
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
internal fun GuardedCommandDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { Button(onClick = onContinue) { Text(confirmLabel) } },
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
internal fun InfoHint(title: String, text: String) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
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

@Composable
internal fun SectionCard(
    title: String,
    // v1.3.1: penjelasan di balik tombol info (opsional).
    infoTitle: String? = null,
    infoText: String? = null,
    body: @Composable () -> Unit,
) {
    // Judul grup polos di LUAR kartu; isi di kartu tonal
    // surfaceContainerLow (v1.3.0: hierarki tonal Material 3).
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
internal fun EmptyState(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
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

/**
 * v1.4.3: checklist langkah wizard bersama (Full Flash + tahapan
 * lain) — status langkah yang SUDAH ada digambar sebagai baris
 * checklist Material 3: selesai = CheckCircle hijau, berjalan =
 * CircularProgressIndicator kecil, gagal = Close merah, belum =
 * lingkaran abu (border). Murni gambar; state & urutan langkah
 * pemanggil tidak berubah.
 */
@Composable
internal fun WizardStepChecklist(steps: List<Pair<String, String>>) {
    steps.forEach { (label, status) ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.SM),
        ) {
            when (status) {
                "Selesai", "Dilewati" -> Icon(
                    Icons.Filled.CheckCircle, contentDescription = status,
                    tint = if (status == "Selesai") StatusOk else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                "Berjalan" -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                "Gagal" -> Icon(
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
            Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                color = when (status) {
                    "Selesai" -> StatusOk
                    "Gagal" -> StatusBad
                    "Berjalan" -> StatusWarn
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

/**
 * Badge "Experimental" (perintah user 2 Des 18:06) — label UI
 * SAJA untuk bagian yang belum tuntas: chip tonal peringatan
 * M3 (tertiaryContainer) + ikon Info. Dipakai di kartu alat
 * BROM di Beranda dan di atas layar BROM. Tidak mengubah
 * logika/perilaku apa pun di tempat pemakaiannya.
 */
@Composable
internal fun ExperimentalBadge(compact: Boolean = false) {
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

