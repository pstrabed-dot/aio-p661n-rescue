// ui/components/Navigation.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.usb.AppNavLogic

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
internal object Anim {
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
internal fun Modifier.pressShrink(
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
internal fun FloatingNav(
    current: AppNavLogic.Destination,
    darkTheme: Boolean,
    onSelect: (AppNavLogic.Destination) -> Unit,
) {
    val items = listOf(
        Triple(AppNavLogic.Destination.BERANDA, Icons.Outlined.Home, Icons.Filled.Home),
        Triple(AppNavLogic.Destination.TENTANG, Icons.Outlined.Person, Icons.Filled.Person),
    )
    Row(
        modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (item, outlined, filled) ->
            NavButton(item, outlined, filled, current == item, darkTheme) { onSelect(item) }
        }
    }
}

@Composable
internal fun NavButton(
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

