// ui/components/LogPanel.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.ui.Spacing
import com.khajat.p661nrescue.ui.logLineColorThemed
import com.khajat.p661nrescue.usb.Sfx

@Composable
internal fun LogPanel(
    logs: MutableList<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    sfx: Sfx? = null,
    onExportLog: (() -> Unit)? = null,
    onClearLog: (() -> Unit)? = null,
    // v1.3.4: bagikan log ter-mask (aksi manual user).
    onShareLog: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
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
                    "LOG", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!expanded) {
                    val lastLine = logs.lastOrNull() ?: "Belum ada aktivitas"
                    Text(
                        lastLine.substringAfter("  "), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                        color = if (logs.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else logLineColorThemed(lastLine),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    )
                }
                if (expanded) {
                    Row {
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
                        TextButton(onClick = { clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }) {
                            Text("Copy", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { logs.clear(); onClearLog?.invoke() }) {
                            Text("Clear", style = MaterialTheme.typography.bodySmall)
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
                    itemsIndexed(logs) { _, line ->
                        Text(
                            line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                            color = logLineColorThemed(line),
                        )
                    }
                }
            }
        }
    }
}

