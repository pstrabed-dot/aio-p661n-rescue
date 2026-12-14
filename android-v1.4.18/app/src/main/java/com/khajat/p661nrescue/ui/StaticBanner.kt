package com.khajat.p661nrescue.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * Banner foto STATIS Home (v1.3.6 G — perintah user 29 Nov 2026:
 * semua banner GIF dihapus; banner = foto, dan HANYA tiga foto
 * pilihan user). Tanpa animasi, tanpa decoder GIF, tanpa
 * dependensi: Image bawaan Compose + painterResource, dipotong
 * ContentScale.Crop memenuhi kotak. Foto berganti tiap cold start
 * (rotasi indeks yang sama seperti era GIF — mekanisme lama,
 * tanpa pengaturan baru). Bila sumber gagal dibaca, kotak hitam
 * polos — bukan crash.
 */
@Composable
fun StaticBanner(@DrawableRes resId: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Color.Black)) {
        Image(
            painter = painterResource(resId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
    }
}
