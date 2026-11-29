import com.khajat.p661nrescue.usb.FullFlashMethod
import com.khajat.p661nrescue.usb.FullFlashMethods

var failures = 0
var total = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    total++
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun main() {
    // =====================================================================
    // Konsolidasi Full Flash v0.30 — logika murni pemilihan metode.
    // Mengunci kontrak desain yang diminta user: tepat tiga metode,
    // Scatter pertama + satu-satunya REKOMENDASI + bawaan terpilih,
    // judul & tagline persis teks kartu di UI.
    // =====================================================================
    val all = FullFlashMethods.ALL

    check("tepat 3 metode", all.size == 3, "n=${all.size}")
    check(
        "urutan kartu: SCATTER, GROUP, UPGRADE",
        all.map { it.method } == listOf(
            FullFlashMethod.SCATTER, FullFlashMethod.GROUP, FullFlashMethod.UPGRADE,
        ),
        all.map { it.method.name }.toString(),
    )
    check(
        "semua metode enum terwakili tepat sekali",
        all.map { it.method }.toSet() == FullFlashMethod.values().toSet(),
    )
    check("bawaan terpilih = SCATTER", FullFlashMethods.DEFAULT == FullFlashMethod.SCATTER)
    check(
        "bawaan adalah kartu pertama",
        all.first().method == FullFlashMethods.DEFAULT,
    )
    check(
        "tepat satu metode berlabel rekomendasi",
        all.count { it.recommended } == 1,
        "n=${all.count { it.recommended }}",
    )
    check(
        "yang direkomendasikan = SCATTER",
        all.first { it.recommended }.method == FullFlashMethod.SCATTER,
    )

    val scatter = FullFlashMethods.info(FullFlashMethod.SCATTER)
    check("judul Scatter persis", scatter.title == "Full Flash Scatter", scatter.title)
    // v1.3.6 (E + standar penjelasan singkat TEKNIS, koreksi user
    // 09:28 — pengungkapan perubahan pin): judul metode Group jadi
    // nama Inggris polos dan ketiga tagline ditulis ulang padat-
    // teknis. Pin mengikuti redaksi final v1.3.6 persis.
    check(
        "tagline Scatter persis",
        scatter.tagline == "Rencana flash dari file scatter paket firmware; dry-run sebelum eksekusi",
        scatter.tagline,
    )
    val group = FullFlashMethods.info(FullFlashMethod.GROUP)
    check("judul Cara Grup persis", group.title == "Full Flash (Group)", group.title)
    check(
        "tagline Cara Grup persis (teknis v1.3.6)",
        group.tagline == "Resep grup: 7 partisi inti + odm/odm_dlkm ke slot A+B, super, vbmeta stok",
        group.tagline,
    )
    val upgrade = FullFlashMethods.info(FullFlashMethod.UPGRADE)
    check("judul Upgrade persis", upgrade.title == "Upgrade Firmware", upgrade.title)
    check(
        "tagline Upgrade persis",
        upgrade.tagline == "Upgrade firmware: vbmeta disable-verity, flash firmware + super, format data opsional",
        upgrade.tagline,
    )

    check(
        "info() konsisten dengan ALL untuk semua metode",
        FullFlashMethod.values().all { m -> FullFlashMethods.info(m) == all.first { it.method == m } },
    )
    check(
        "tidak ada judul/tagline kosong",
        all.all { it.title.isNotBlank() && it.tagline.isNotBlank() },
    )
    check(
        "judul ketiga metode saling beda",
        all.map { it.title }.toSet().size == 3,
    )

    println("----")
    println("Total: $total, gagal: $failures")
    println(if (failures == 0) "SEMUA UJI LULUS" else "ADA UJI GAGAL")
    if (failures > 0) kotlin.system.exitProcess(1)
}
