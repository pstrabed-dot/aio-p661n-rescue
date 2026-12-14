package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur "Diagnosis Brick" (v0.28) — konversi F3
 * dari RISET-GELOMBANG-5-MATOT.md §1 (peta kelas brick × solusi ×
 * status bukti) + §5. TANPA dependensi Android; isinya DATA STATIS
 * dari dokumen riset itu — tidak ada solusi yang dikarang di sini:
 * kelas yang belum punya solusi gratis terbukti tertulis begitu,
 * persis vonis dokumennya.
 *
 * Fitur ini tidak menyentuh perangkat sama sekali. Ia menjawab:
 * gejala ini kelas brick apa, penyebab paling mungkin apa, jalan
 * keluar yang TERBUKTI apa (dan buktinya kelas apa), dan fitur
 * aplikasi mana yang relevan — atau pengakuan jujur bahwa aplikasi
 * ini tidak bisa, beserta jalur yang terbukti di luar aplikasi.
 */
object BrickDiagnosisLogic {

    /** Fitur aplikasi yang relevan untuk satu kelas brick. */
    enum class AppTarget { FASTBOOT_WIZARD, BROM_TEST, BROM_GUIDE, NONE }

    data class BrickClass(
        val id: String,
        /** Gejala sebagaimana dipilih pengguna dari daftar. */
        val symptom: String,
        /** Penyebab paling mungkin menurut peta gelombang 5. */
        val cause: String,
        /** Jalan keluar yang terbukti (+ kelas buktinya). */
        val provenExit: String,
        /** Kelas sumber bukti: komunitas / AMT / teknisi / generik. */
        val sourceClass: String,
        val appTarget: AppTarget,
        /** Catatan jujur soal relevansi aplikasi untuk kelas ini. */
        val appNote: String,
    )

    val classes: List<BrickClass> = listOf(
        BrickClass(
            id = "bootloop_fastboot",
            symptom = "Bootloop — fastboot still accessible",
            cause = "Boot/system/vendor partition damaged or mismatched (interrupted flash, failed OTA, or wrong-version image). The bootloader itself is still alive.",
            provenExit = "Full flash of stock firmware. Four routes: Vbmeta Off, Lock BL Prep, Full Flash Scatter, or manual per-partition flashing (disable vbmeta if the phone refuses to boot).",
            sourceClass = "P661N community (proven method); execution from this app has never been tested on a real phone",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "This is the Flasher tab's main territory — all the full-flash wizards live there.",
        ),
        BrickClass(
            id = "bootloop_fastbootd_only",
            symptom = "Bootloader fastboot dead — only fastbootd (from recovery) is alive",
            cause = "lk (bootloader) damaged/failed, while recovery can still start fastbootd for logical partitions.",
            provenExit = "Flash the logical partitions (super etc.) via fastbootd and restore boot/vendor_boot from stock. The hard limit: if lk is what is damaged, fastbootd is NOT enough — the rest is BROM/auth territory.",
            sourceClass = "Generic MTK/Android; zero indexed P661N-specific cases",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "This app's super sender (SparseFlasher) does work from fastbootd — relevant to the first half of the exit route above.",
        ),
        BrickClass(
            id = "recovery_only",
            symptom = "Only recovery is accessible",
            cause = "The system cannot boot but recovery (stock/custom) is still alive — usually damaged data/system, bootloader intact.",
            provenExit = "Wipe from recovery; or from fastboot: erase userdata → flash super (Global package) → fastboot -w. The V612 TWRP build can decrypt data to flash super.",
            sourceClass = "Partially proven on P661N (community recipe + Hovatek thread-49411)",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Half of that recipe's fastboot steps are in the Flasher tab (flash super + erase userdata).",
        ),
        BrickClass(
            id = "red_state",
            symptom = "Red State — 'device has failed verification' / red warning, refuses to boot",
            cause = "lk (bootloader) judges the boot as FAILED verification on that very boot — Red State is not a flag stored somewhere, but a conclusion redrawn every time the phone powers on from two ingredients: the lock status in the seccfg partition and the vbmeta verification result + partition contents. That is why there are TWO different classes with different cures: (1) the LOCK class — appears after a lock/relock while the partition contents no longer match; the enemy is the lock status itself. (2) the VBMETA class on a phone that is STILL UNLOCKED — vbmeta/partitions mismatched while the bootloader stays open.",
            provenExit = "LOCK class: only two proven named routes — auth-based AMT (Infinix Note 30 5G X6711, MT6833, recovered via an AMT technician) and re-unlocking via force-fastboot Android Utility on a PC (one X6711 case, medium confidence — reporter's claim). A fastboot full flash CANNOT cure this class: fastboot refuses writes while locked, so the flash itself never runs. VBMETA class (still unlocked): a two-slot stock full flash + super + stock vbmeta makes sense by AVB mechanism and is what this app's wizards contain — BUT for the P661N there is not a single named case proving it; its status is strong theory, NOT proven. The DA (Download Agent) route: by mechanism there IS a candidate path — DA writes flash below lk, is not held back by lock status like fastboot, and PC tools (mtkclient/Penumbra) have seccfg write code to flip the lock status — but for the P661N/Transsion MT6833 that candidate has NEVER been proven in a single named case; its historical failure is precisely at the DA gate (SP Flash/mtkclient rejected by the device). An UNRESOLVED class is also real: the P661N case of Harold M. Serrano — Auth Bypass/SP Flash/Bypass Utility/MTKClient all failed, never recovered.",
            sourceClass = "Cross-verified in Research Wave 6 §3: only 4 named Transsion MT6833 cases, all self-reported on XDA without logs/video; ZERO recovered via a fastboot full flash. seccfg/DA mechanism: dissection of mtkclient source (seccfg.py) + Penumbra (Seccfg.md, protocol.rs) in this project's rea-cases",
            appTarget = AppTarget.NONE,
            appNote = "Honestly: this app does NOT promise a Red State cure. DA has indeed been proven accepted by this phone (passed DAA on firmware V660) — but this app's DA session is read-only BY DESIGN: DA write/format commands are deliberately disabled in its general command path, so the DA route above is NOT a feature of this app and nobody has ever tried it on a P661N. If your phone is still UNLOCKED, a stock full flash in the Flasher tool is the route that makes sense (strong theory, not yet proven on the P661N). If Red State appeared AFTER a lock/relock, the app cannot help — the only proven routes are AMT / re-unlock via PC. The app's real role for this class is PREVENTION: the gated Lock BL wizard prevents lock-class Red State from happening.",
        ),
        BrickClass(
            id = "orange_state",
            symptom = "Orange State — 'bootloader unlocked' warning at power-on, but the phone still boots normally",
            cause = "This is NOT a brick. Orange State is a normal, permanent marker while the bootloader is open (UBL).",
            provenExit = "No exit needed — the phone is healthy. The warning only disappears if the bootloader is locked again, and locking without full stock is exactly what triggers post-lock Red State/bootloop.",
            sourceClass = "Proven on P661N (community)",
            appTarget = AppTarget.NONE,
            appNote = "Do not 'fix' it. The app shows this class purely as education so nobody treats a healthy phone.",
        ),
        BrickClass(
            id = "dm_verity",
            symptom = "'Your device is corrupt' — dm-verity corruption",
            cause = "Verity/vbmeta metadata does not match the partition contents (common after system modification or a partial flash), while lk is still intact, so fastboot is still there.",
            provenExit = "Flash STOCK vbmeta with verity disabled: fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img. Success reports on other MT6833 devices also mention fastboot oem cdms. The limit: the P661N case that lost fastboot (Hovatek 46669) is stuck without a solution — that is already hard-brick class.",
            sourceClass = "Proven on MT6833; P661N cases split (those that still have fastboot were helped, those that do not are stuck)",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Flashing vbmeta with the disable flags exactly as above is available in the Up FW wizard (vbmeta flags patched) and manual flashing in the Flasher tab.",
        ),
        BrickClass(
            id = "bootloop_after_lock",
            symptom = "Bootloop AFTER locking the bootloader (flashing lock)",
            cause = "When the lock was pressed, there was still a non-stock partition/slot (most often a leftover slot B or odm/odm_dlkm not yet stock). The locked bootloader rejects that image and re-unlocking is refused.",
            provenExit = "Proven recovery: only auth-based AMT/service. Proven prevention: the community safe-lock protocol — stock on ALL slots + normal boot test + lock from slot A. The Alif case (P661N, AUP auto-lock): no public follow-up was found — the fate of his phone is unknown; do not trust free recovery claims for this class.",
            sourceClass = "Proven P661N incident; free solution NOT verified anywhere",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "What the app provides for this class is its PREVENTION: the gated Lock BL wizard in the Flasher tab (stock check on all slots + odm + boot test + slot A). For a unit already stuck in a post-lock bootloop, the app has no proven route yet.",
        ),
        BrickClass(
            id = "dead_brom_only",
            symptom = "Completely dead — only detected as BROM (0x0003) over USB",
            cause = "The preloader cannot run at all (damaged/erased/wrongly flashed), so the Boot ROM stops in USB listening mode. This is the definition of an MTK hard brick.",
            provenExit = "Proven today: paid AMT (Transsion server auth). Free: NOTHING proven yet for the P661N — the 2025 Transsion DA pair is in hand, but whether it passes is decided by that unit's own SLA/DAA configuration.",
            sourceClass = "Proven for AMT; free route not yet proven (active research gate)",
            appTarget = AppTarget.BROM_TEST,
            appNote = "The app's contribution here: the Read-Only BROM Test reads this unit's SLA/DAA gate — the only way to know whether the DA door has a chance of opening, before paying for anything or trying anything.",
        ),
        BrickClass(
            id = "dead_no_usb",
            symptom = "Completely dead — not detected over USB at all",
            cause = "No USB stage powers on: suspects in order are battery/board, connector, storage path (UFS), or PMIC — hardware territory, not software.",
            provenExit = "Technician: board inspection and, as the last resort proven on the P661N, UFS chip-off (Alifa Flasher — there is video evidence of a unit coming back to life). Paid service, needs physical tools & skill.",
            sourceClass = "Technician (chip-off proven on P661N); the app cannot reach this class",
            appTarget = AppTarget.NONE,
            appNote = "Honestly: the app can do nothing for this class — there is no phone to talk to. The proven route is the technician/chip-off above.",
        ),
        BrickClass(
            id = "system_destroyed",
            symptom = "'System has been destroyed' (this exact text)",
            cause = "Important note: the text 'System has been destroyed' is a XIAOMI term. Not a single P661N case with this exact text was found — on the P661N its equivalent appears as Red State / dm-verity corruption.",
            provenExit = "Treat it as the Red State or dm-verity class in this list (pick the symptom closest to what your screen shows), not as a class of its own.",
            sourceClass = "Generic MTK — deliberately NOT mapped 1:1 to the P661N",
            appTarget = AppTarget.NONE,
            appNote = "The app does not invent an equivalent: read the two classes referenced above, then decide from your phone's actual display.",
        ),
        BrickClass(
            id = "nvram_imei",
            symptom = "IMEI lost / baseband unknown (phone powers on normally)",
            cause = "NVRAM/NVDATA partition damaged or erased (often after a careless format/flash). Documented P661N case: IMEI read as FFFFFFFFFFFFFFF.",
            provenExit = "Restore the NVRAM/NVDATA backup OF THAT UNIT ITSELF (a backup from another unit is not valid & does not match); baseband unknown → flash stock (secro) first; rewrite only the unit's OWN ORIGINAL IMEI via Modem META/SN Writer. The P661N case recovered via Android Utility v168 + stock flash via UAT Pro (paid).",
            sourceClass = "Proven on P661N (Martview — paid route); restoring your own backup = the legitimate generic MTK route",
            appTarget = AppTarget.NONE,
            appNote = "This app does not write IMEIs and does not provide NVRAM restore — the only legitimate and safe thing stressed here is: your own unit's backup is the only correct restore source. Make that backup WHILE the unit is healthy.",
        ),
        BrickClass(
            id = "frp",
            symptom = "FRP locked — asks for the old Google account after a reset",
            cause = "Factory Reset Protection: after a reset, Android demands the Google account previously synced on that unit.",
            provenExit = "Legitimate route: sign in with the OWNER'S OWN Google account, or official service with proof of ownership. Paid technician routes exist (TSM Tool Pro logs a P661N 'Removing frp lock [META-TRN]: OK'); 'free' FRP bypass claims for the P661N are unverified.",
            sourceClass = "Proven on P661N for the paid technician route; legitimate route = the owner's own account",
            appTarget = AppTarget.NONE,
            appNote = "This app does NOT build an FRP bypass — deliberately. Only the legitimate guidance above is shown.",
        ),
        BrickClass(
            id = "dead_wrong_preloader",
            symptom = "Dead after WRONGLY flashing the preloader",
            cause = "The flashed preloader is not for this board/version (or was interrupted midway), so the boot chain breaks before any stage can power on normally.",
            provenExit = "Hovatek's repair ladder for this class is blocked by the same DA wall as an ordinary hard brick. The last resort PROVEN on the P661N: UFS chip-off by a technician (Alifa Flasher, video evidence of a unit coming back to life).",
            sourceClass = "Generic MTK + chip-off proven on P661N",
            appTarget = AppTarget.BROM_TEST,
            appNote = "If the unit is still briefly detected as BROM, the Read-Only BROM Test can read its gate — but the complete solution for this class, by the available evidence, is a technician/chip-off, not the app.",
        ),
    )

    fun byId(id: String): BrickClass? = classes.firstOrNull { it.id == id }

    /** Label tombol lompat untuk target aplikasi satu kelas. */
    fun appTargetLabel(target: AppTarget): String? = when (target) {
        AppTarget.FASTBOOT_WIZARD -> "Open the Flasher Tab"
        AppTarget.BROM_TEST -> "Go to the Read-Only BROM Test (in this tab)"
        AppTarget.BROM_GUIDE -> "Open the BROM Entry Guide"
        AppTarget.NONE -> null
    }
}
