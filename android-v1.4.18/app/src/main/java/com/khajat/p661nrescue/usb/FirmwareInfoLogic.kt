package com.khajat.p661nrescue.usb

/**
 * Info rantai versi firmware P661N (v1.0, konversi riset gelombang
 * 6 §5) — DATA STATIS. Rantai OTA dari repo transsion-ota-prober
 * (Riset Gelombang 4), dengan ujung rantai DIKOREKSI 27 Nov 2026
 * dari kanal resmi @TranssionUpdatesTracker: langkah terakhir
 * adalah V641 -> V660 (incremental 99,9 MB, diposting 4 Agu 2025,
 * build P661N-H334IJKLN-T-GL-250514V641-250723V660). Sesudah V660
 * terbukti tidak ada apa pun di kanal: tidak ada paket "from V660",
 * tidak ada V7xx, tidak ada full OTA/firmware. Ukuran = ukuran
 * paket OTA inkremental.
 */
object FirmwareInfoLogic {

    data class OtaStep(val from: String, val to: String, val sizeLabel: String)

    val chain: List<OtaStep> = listOf(
        OtaStep("V80", "V87", "423.8 MB"),
        OtaStep("V87", "V124", "1,479 MB"),
        OtaStep("V124", "V437", "326.8 MB"),
        OtaStep("V437", "V612", "582.6 MB"),
        OtaStep("V612", "V631", "88.5 MB"),
        OtaStep("V631", "V641", "99.6 MB"),
        OtaStep("V641", "V660", "99.9 MB (Aug 2025)"),
    )

    const val FINGERPRINT =
        "Itel/P661N-GL/itel-P661N:13/TP1A.220624.014/250723V660:user/release-keys"

    const val NOTE =
        "The official P661N-GL OTA chain ends at V660 — its last step is " +
            "V641 -> V660 (incremental, recorded on the @TranssionUpdatesTracker channel, " +
            "4 Aug 2025). After V660 there is no recorded continuation of any kind: " +
            "no \"from V660\" package, no V7xx series, no full OTA " +
            "on the official channel (checked 27 Nov 2026). The stock full-flash (scatter) package " +
            "remains the verifiable version source for recovery."

    const val KERNEL_NOTE =
        "Important per-version difference: V124 = kernel 4.19 (recovery inside boot); " +
            "V612 and above = kernel 5.10 (recovery in vendor_boot). Mismatching the package version " +
            "with the phone's version is the most common cause of bricks — match them first."
}
