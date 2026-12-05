package com.khajat.p661nrescue

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.khajat.p661nrescue.usb.Sfx
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * v1.4.5 — Banner animasi pembuka Beranda (perintah user 2 Des
 * 19:54, membatalkan pembekuan 19:35; standar fidelitas user
 * 19:58: "100% persis, cuma tulisan aja yg diganti"; suara WAJIB
 * user 19:56; crossfade halus user 19:55).
 *
 * Rekonstruksi prosedural Compose/Canvas dari teaser referensi
 * (OpenAI DevDay, 12,16 dtk, bedah frame di spec-v145): BUKAN
 * file video/GIF. Urutan adegan, timing relatif, warna & ekspresi
 * wajah meniru aslinya sedekat yang dicapai animasi prosedural;
 * yang diganti HANYA teks/branding:
 *   adegan 5 titik membentuk "AIO" (asli "1 day."),
 *   adegan 6 baris bersih "AIO P661N Rescue." (asli
 *   "1 day. 20+ launches."),
 *   adegan 7 baris brand "AIO P661N Rescue [Built by
 *   @Evenimaycry7]" segmen putih/hijau/putih/ungu/putih (asli
 *   "OpenAI DevDay [2026]").
 * Diputar SATU KALI saat aplikasi dibuka (state introPlayed di
 * AioApp — tidak muter ulang saat ganti tab), lalu CROSSFADE
 * ±500 ms ke foto banner statis; chip status tetap di atasnya
 * (digambar pemanggil sesudah lapisan ini).
 *
 * SUARA (syarat rilis user 19:56 — animasi TIDAK boleh bisu):
 * jam animasi baru mulai SETELAH Sfx.coreLoaded() true (atau
 * timeout 1,5 dtk sebagai pengaman), supaya tidak ada ketukan
 * yang jatuh ke sampel belum termuat. Titik suara pada timeline:
 *   0,06 dtk pop     — kartu/lingkaran masuk (adegan 1)
 *   2,35 dtk boing   — lingkaran warna mengintip & menumpuk (3)
 *   3,05 dtk pop     — tumpukan wajah penuh (adegan 4)
 *   4,60/4,90/5,20/5,50 dtk tap ×4 — titik oranye berkumpul
 *                        membentuk "AIO" (adegan 5)
 *   6,15 dtk pop     — baris utama muncul (adegan 6)
 *   8,95 dtk success — baris brand akhir masuk (adegan 7)
 * Semua lewat jalur Sfx yang sama (stream media, load-guard).
 *
 * Penyimpangan yang diketahui dari asli (dicatat juga di
 * STATUS): (a) huruf titik adegan 5 di asli berupa outline
 * vektor tipis bertitik node oranye; di sini matriks titik
 * oranye berkumpul membentuk huruf lalu terisi putih — pola
 * gerak & warna sama, konstruksi huruf berbeda; (b) glitch
 * baris akhir berupa geseran irisan horizontal prosedural,
 * bukan glitch piksel per piksel seperti render aslinya;
 * (c) kanvas menyesuaikan rasio banner (±2,1:1) sedangkan
 * video asli 16:9 — posisi elemen dinyatakan relatif terhadap
 * kanvas sehingga komposisi tetap sebanding.
 */
private const val INTRO_TOTAL_MS = 12160f

private val IntroBlack = Color(0xFF000000)
private val FaceGray = Color(0xFFE9E9E9)
private val FacePurple = Color(0xFF8B46FF)
private val FaceOrange = Color(0xFFFF6B1A)
private val FaceGreen = Color(0xFF00C95B)
private val FaceBlue = Color(0xFF1E6BFF)
private val FaceCharcoal = Color(0xFF2B2B2B)
private val GlyphBlack = Color(0xFF111111)
private val DotOrange = Color(0xFFFF7A1A)

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun seg(t: Float, from: Float, to: Float): Float = clamp01((t - from) / (to - from))
private fun easeOutCubic(p: Float): Float = 1f - (1f - p) * (1f - p) * (1f - p)
private fun easeInOut(p: Float): Float =
    if (p < 0.5f) 2f * p * p else 1f - ((-2f * p + 2f) * (-2f * p + 2f)) / 2f
private fun easeOutBack(p: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    return 1f + c3 * (p - 1f) * (p - 1f) * (p - 1f) + c1 * (p - 1f) * (p - 1f)
}

/** Satu lingkaran bermuka pada adegan tumpukan. Posisi & radius
 *  relatif terhadap tinggi kanvas (dari bedah frame asli). */
private data class PileFace(
    val cxF: Float, val cyF: Float, val rF: Float,
    val color: Color, val glyph: String, val glyphColor: Color,
    val appearMs: Float,
)

private val PILE = listOf(
    PileFace(0.30f, 0.30f, 0.62f, FacePurple, "O", GlyphBlack, 2350f),
    PileFace(1.55f, 0.16f, 0.66f, FaceOrange, "–", GlyphBlack, 2450f),
    PileFace(1.10f, 0.55f, 0.72f, FaceGray, ">", GlyphBlack, 2250f),
    PileFace(2.00f, 0.58f, 0.66f, FaceGreen, "+", GlyphBlack, 2550f),
    PileFace(0.38f, 0.86f, 0.66f, FaceCharcoal, "^", Color.White, 2650f),
    PileFace(1.45f, 0.98f, 0.60f, FaceBlue, ">", GlyphBlack, 2750f),
)

// Matriks titik 5x7 untuk adegan 5 — "AIO".
private val DOT_FONT: Map<Char, List<String>> = mapOf(
    'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    'I' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "11111"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
)

@Composable
fun BannerIntro(
    sfx: Sfx,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
) {
    var timeMs by remember { mutableStateOf(0f) }
    var fading by remember { mutableStateOf(false) }
    val fadeAlpha by animateFloatAsState(
        targetValue = if (fading) 0f else 1f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "introCrossfade",
    )
    val glyphPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val textPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    LaunchedEffect(Unit) {
        // Gerbang suara (user 19:56): jam TIDAK mulai sebelum
        // semua sampel Sfx termuat; timeout pengaman 1,5 dtk
        // supaya banner tidak tertahan bila satu sampel gagal.
        var waited = 0L
        while (!sfx.coreLoaded() && waited < 1500L) {
            delay(30)
            waited += 30
        }
        // Titik suara pada timeline (urutan menaik wajib).
        val cues: List<Pair<Float, () -> Unit>> = listOf(
            60f to { sfx.pop() },
            2350f to { sfx.boing() },
            3050f to { sfx.pop() },
            4600f to { sfx.tap() },
            4900f to { sfx.tap() },
            5200f to { sfx.tap() },
            5500f to { sfx.tap() },
            6150f to { sfx.pop() },
            8950f to { sfx.success() },
        )
        var fired = 0
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val t = (nowNs - startNs) / 1_000_000f
            timeMs = t
            while (fired < cues.size && t >= cues[fired].first) {
                cues[fired].second.invoke()
                fired++
            }
            if (t >= INTRO_TOTAL_MS) break
        }
        // Crossfade halus ke foto statis (user 19:55): tidak ada
        // potong kaku di titik selesai.
        fading = true
        delay(520)
        onFinished()
    }

    Canvas(modifier = modifier.graphicsLayer { alpha = fadeAlpha }) {
        drawIntroScene(timeMs, glyphPaint, textPaint)
    }
}

private fun DrawScope.drawFace(
    cx: Float, cy: Float, r: Float,
    color: Color, glyph: String, glyphColor: Color,
    paint: AndroidPaint,
    glyphDx: Float = 0f, glyphDy: Float = 0f, secondGlyph: String = glyph,
) {
    drawCircle(color = color, radius = r, center = Offset(cx, cy))
    if (glyph.isEmpty() || r <= 4f) return
    val size = r * 0.62f
    paint.textSize = size
    paint.color = glyphColor.toArgb()
    val gap = r * 0.42f
    val baseY = cy + glyphDy + size * 0.34f
    drawContext.canvas.nativeCanvas.drawText(glyph, cx - gap + glyphDx, baseY, paint)
    drawContext.canvas.nativeCanvas.drawText(secondGlyph, cx + gap + glyphDx, baseY, paint)
}

private fun DrawScope.drawIntroScene(t: Float, glyphPaint: AndroidPaint, textPaint: AndroidPaint) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    drawRect(color = IntroBlack)

    // ---------- Adegan 1 (0–0,5 dtk): kartu abu bermata asterisk
    // memenuhi layar MORPH jadi lingkaran besar.
    if (t < 500f) {
        val p = easeInOut(seg(t, 0f, 500f))
        val rectW = w * (0.99f - 0.99f * p) + h * 0.92f * p
        val rectH = h * (0.97f - 0.05f * p)
        val radius = (h * 0.06f) * (1f - p) + (h * 0.46f) * p
        drawRoundRect(
            color = FaceGray,
            topLeft = Offset(cx - rectW / 2f, cy - rectH / 2f),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(radius, radius),
        )
        val size = h * 0.34f
        glyphPaint.textSize = size
        glyphPaint.color = GlyphBlack.toArgb()
        val gap = w * 0.21f * (1f - p) + h * 0.19f * p
        drawContext.canvas.nativeCanvas.drawText("*", cx - gap, cy + size * 0.34f, glyphPaint)
        drawContext.canvas.nativeCanvas.drawText("*", cx + gap, cy + size * 0.34f, glyphPaint)
        return
    }

    // ---------- Adegan 2 (0,5–2,25 dtk): satu lingkaran abu di
    // tengah; mata asterisk MELIRIK, kedip "- -", lalu "O O".
    if (t < 2250f) {
        val r = h * 0.46f
        val look = when {
            t < 900f -> -1f * easeInOut(seg(t, 550f, 900f))
            t < 1300f -> -1f + 2f * easeInOut(seg(t, 950f, 1300f))
            t < 1450f -> 1f - 1f * easeInOut(seg(t, 1300f, 1450f))
            else -> 0f
        }
        val glyph = when {
            t < 1450f -> "*"
            t < 1620f -> "–"
            else -> "O"
        }
        drawFace(cx, cy, r, FaceGray, glyph, GlyphBlack, glyphPaint, glyphDx = look * r * 0.13f)
        return
    }

    // ---------- Adegan 3–4 (2,25–4,5 dtk): muka "> <"; lingkaran
    // warna mengintip dari tepi lalu MENUMPUK memenuhi layar,
    // bergoyang, menyusut pergi — sisa 3 lingkaran kecil kiri bawah.
    if (t < 4500f) {
        // Lingkaran utama abu "> <" menyusut ke posisi tumpukan.
        val mainP = easeOutCubic(seg(t, 2250f, 2600f))
        val mCx = cx + (w * 0.55f - cx) * mainP
        val mCy = cy + (h * 0.55f - cy) * mainP
        val mR = h * (0.46f - 0.10f * mainP)
        // Fase pergi (4,25–4,5): semua mengecil ke kiri bawah.
        val leaveP = easeInOut(seg(t, 4250f, 4500f))
        for (face in PILE) {
            // Abu utama digambar terpisah (kerangka geraknya beda:
            // ia menyusut dari adegan 2 ke posisi tumpukan).
            if (face.color == FaceGray) continue
            val appear = easeOutBack(seg(t, face.appearMs, face.appearMs + 380f))
            if (appear <= 0f) continue
            val jiggle = if (t in 3000f..4250f) {
                val ph = face.appearMs * 0.01f
                Offset(sin(t * 0.011f + ph) * h * 0.008f, cos(t * 0.013f + ph) * h * 0.008f)
            } else Offset.Zero
            val fx = w * (face.cxF / 2.2f) + jiggle.x
            val fy = h * face.cyF + jiggle.y
            val fr = h * face.rF * 0.5f * appear
            val lx = fx + (w * 0.08f - fx) * leaveP
            val ly = fy + (h * 0.92f - fy) * leaveP
            val lr = fr * (1f - leaveP)
            drawFace(lx, ly, lr, face.color, face.glyph, face.glyphColor, glyphPaint)
        }
        // Lingkaran utama abu "> <": posisi tumpukan + goyangan,
        // lalu ikut menyusut pergi bersama yang lain.
        val mJiggle = if (t in 3000f..4250f) Offset(sin(t * 0.011f) * h * 0.008f, cos(t * 0.012f) * h * 0.008f) else Offset.Zero
        val mLx = (mCx + mJiggle.x) + (w * 0.08f - (mCx + mJiggle.x)) * leaveP
        val mLy = (mCy + mJiggle.y) + (h * 0.92f - (mCy + mJiggle.y)) * leaveP
        drawFace(mLx, mLy, mR * (1f - leaveP), FaceGray, ">", GlyphBlack, glyphPaint, secondGlyph = "<")
        if (leaveP > 0f) {
            // Sisa 3 lingkaran kecil di kiri bawah.
            val small = listOf(
                Triple(w * 0.05f, h * 0.90f, FaceGray),
                Triple(w * 0.115f, h * 0.94f, FaceGreen),
                Triple(w * 0.18f, h * 0.90f, FaceOrange),
            )
            for ((sx, sy, sc) in small) {
                drawCircle(color = sc, radius = h * 0.05f * leaveP, center = Offset(sx, sy))
            }
        }
        return
    }

    // ---------- Adegan 5 (4,5–6,0 dtk): titik oranye berkumpul
    // membentuk teks titik "AIO" → terisi putih, titik oranye
    // tetap menempel sebagai node di hurufnya.
    // ---------- Adegan 6 (6,0–8,5 dtk): mengecil ke tengah jadi
    // satu baris bersih "AIO P661N Rescue.", tahan.
    if (t < 8500f) {
        val word = "AIO"
        val cell = h * 0.052f
        val dotR = cell * 0.30f
        val gridW = cell * (word.length * 6 - 1)
        val gridH = cell * 7f
        val originX = cx - gridW / 2f
        val originY = cy - gridH / 2f
        // Skala adegan 6: kelompok titik mengecil ke tengah.
        val shrink = easeInOut(seg(t, 6000f, 6800f))
        val groupScale = 1f - 0.62f * shrink
        val dotsAlpha = 1f - seg(t, 6400f, 7000f)
        val rnd = Random(4217)
        data class Dot(val tx: Float, val ty: Float, val sx: Float, val sy: Float, val delayMs: Float, val node: Boolean)
        val dots = mutableListOf<Dot>()
        var index = 0
        word.forEachIndexed { ci, ch ->
            val rows = DOT_FONT.getValue(ch)
            rows.forEachIndexed { ry, row ->
                row.forEachIndexed { rx, bit ->
                    if (bit == '1') {
                        val tx = originX + (ci * 6 + rx) * cell + cell / 2f
                        val ty = originY + ry * cell + cell / 2f
                        dots += Dot(
                            tx = tx, ty = ty,
                            sx = cx + (rnd.nextFloat() - 0.5f) * w * 1.1f,
                            sy = cy + (rnd.nextFloat() - 0.5f) * h * 1.6f,
                            delayMs = (index % 9) * 55f,
                            node = index % 4 == 0,
                        )
                        index++
                    }
                }
            }
        }
        // Isi putih huruf (muncul 5,7–6,0 dtk di balik titik).
        val fillAlpha = seg(t, 5700f, 6000f) * (1f - seg(t, 6300f, 6800f))
        if (fillAlpha > 0f) {
            textPaint.textSize = gridH * 1.02f
            textPaint.color = Color.White.copy(alpha = fillAlpha).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                word, cx, cy + gridH * 0.36f, textPaint,
            )
        }
        if (dotsAlpha > 0f) {
            for (d in dots) {
                val p = easeOutCubic(seg(t, 4500f + d.delayMs, 4500f + d.delayMs + 800f))
                if (p <= 0f) continue
                val fx = d.sx + (d.tx - d.sx) * p
                val fy = d.sy + (d.ty - d.sy) * p
                // Terapkan penyusutan kelompok ke tengah.
                val px = cx + (fx - cx) * groupScale
                val py = cy + (fy - cy) * groupScale
                val col = if (d.node || t < 5700f) DotOrange else Color.White
                drawCircle(
                    color = col.copy(alpha = dotsAlpha),
                    radius = dotR * groupScale * (0.7f + 0.3f * p),
                    center = Offset(px, py),
                )
            }
        }
        // Baris bersih adegan 6.
        val lineAlpha = seg(t, 6400f, 7000f) * (1f - seg(t, 8500f, 8900f))
        if (lineAlpha > 0f && t >= 6300f) {
            val line = "AIO P661N Rescue."
            var ts = h * 0.135f
            textPaint.textSize = ts
            val measured = textPaint.measureText(line)
            if (measured > w * 0.92f) {
                ts *= (w * 0.92f) / measured
                textPaint.textSize = ts
            }
            textPaint.color = Color.White.copy(alpha = clamp01(lineAlpha)).toArgb()
            drawContext.canvas.nativeCanvas.drawText(line, cx, cy + ts * 0.36f, textPaint)
            // Sisa titik oranye menguap di atas kata terakhir
            // (glitch titik asli sampai ±7,2 dtk).
            val sparkle = 1f - seg(t, 6400f, 7200f)
            if (sparkle > 0f) {
                val srnd = Random(97)
                repeat(14) {
                    val sx = cx + (srnd.nextFloat() - 0.5f) * w * 0.5f
                    val sy = cy + (srnd.nextFloat() - 0.5f) * h * 0.16f
                    drawCircle(
                        color = DotOrange.copy(alpha = sparkle * 0.8f),
                        radius = h * 0.008f,
                        center = Offset(sx, sy),
                    )
                }
            }
        }
        return
    }

    // ---------- Adegan 7 (8,5–12,16 dtk): baris brand GLITCH
    // masuk, posisi tengah: "AIO P661N" putih, "Rescue" hijau,
    // "[" putih, "Built by @Evenimaycry7" ungu, "]" putih.
    val glitchP = seg(t, 8900f, 9700f)
    val amp = (1f - easeOutCubic(glitchP)) * w * 0.012f
    val jrnd = Random((t / 50f).toInt())
    val jx = if (glitchP < 1f) (jrnd.nextFloat() - 0.5f) * 2f * amp else 0f
    var ts = h * 0.125f
    val parts = listOf(
        "AIO P661N" to Color.White,
        " Rescue" to FaceGreen,
        " [" to Color.White,
        "Built by @Evenimaycry7" to FacePurple,
        "]" to Color.White,
    )
    textPaint.textAlign = AndroidPaint.Align.LEFT
    fun totalWidth(size: Float): Float {
        textPaint.textSize = size
        return parts.sumOf { textPaint.measureText(it.first).toDouble() }.toFloat()
    }
    var total = totalWidth(ts)
    if (total > w * 0.94f) {
        ts *= (w * 0.94f) / total
        total = totalWidth(ts)
    }
    var x = cx - total / 2f + jx
    val baseY = h * 0.64f + ts * 0.36f
    textPaint.textSize = ts
    for ((text, color) in parts) {
        textPaint.color = color.copy(alpha = clamp01(glitchP * 1.6f)).toArgb()
        drawContext.canvas.nativeCanvas.drawText(text, x, baseY, textPaint)
        x += textPaint.measureText(text)
    }
    textPaint.textAlign = AndroidPaint.Align.CENTER
}
