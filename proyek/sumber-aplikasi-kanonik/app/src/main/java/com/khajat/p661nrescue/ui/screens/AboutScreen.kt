// ui/screens/AboutScreen.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.ui.components.InfoRow
import com.khajat.p661nrescue.ui.components.SectionCard
import com.khajat.p661nrescue.usb.AppNavLogic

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
internal fun AboutScreen(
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
            "Rescue Itel P55 5G (P661N) via USB OTG dari HP kedua, tanpa PC.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            "Penumbra" to "Referensi jalur Linecode (WRITE32 dan payload SRAM) serta patch DA anti-rollback.",
            "mtkclient" to "Referensi protokol BROM/DA, percakapan XFlash, dan penanganan sesi DA.",
            "R0rt1z2" to "Referensi mekanisme Force Fastboot.",
            "USB CDC ACM" to "Implementasi serial berdasarkan fork ardiandideyashidiq, dilisensikan di bawah GPL-3.0.",
            "MT6833_2.bin" to "Berkas DA dari indeks mtkescape (diablosat); hash terverifikasi dan DAA lolos pada P661N (V660).",
        ).forEach { (name, desc) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

