package com.khajat.p661nrescue.usb

import android.hardware.usb.UsbDevice

/** Identitas USB perangkat MediaTek yang relevan untuk Itel P55 5G (P661N). */
object MtkDevices {
    const val VID_MEDIATEK = 0x0E8D
    const val PID_PRELOADER = 0x2000
    const val PID_BROM = 0x0003
    const val PID_FASTBOOT_MTK = 0x201C

    /** PID fastboot MTK kedua yang muncul sesudah re-enumerasi dari preloader (per implementasi referensi force-fastboot). */
    const val PID_FASTBOOT_MTK_ALT = 0x2024

    const val VID_GOOGLE = 0x18D1
    const val PID_FASTBOOT_GOOGLE = 0xD00D

    enum class Mode { PRELOADER, BROM, FASTBOOT, UNKNOWN }

    fun classify(device: UsbDevice): Mode = classify(device.vendorId, device.productId)

    fun classify(vendorId: Int, productId: Int): Mode = when {
        vendorId == VID_MEDIATEK && productId == PID_PRELOADER -> Mode.PRELOADER
        vendorId == VID_MEDIATEK && productId == PID_BROM -> Mode.BROM
        vendorId == VID_MEDIATEK && (productId == PID_FASTBOOT_MTK || productId == PID_FASTBOOT_MTK_ALT) -> Mode.FASTBOOT
        vendorId == VID_GOOGLE && productId == PID_FASTBOOT_GOOGLE -> Mode.FASTBOOT
        else -> Mode.UNKNOWN
    }

    fun isKnown(device: UsbDevice): Boolean = classify(device) != Mode.UNKNOWN

    fun idString(device: UsbDevice): String =
        "VID 0x%04X / PID 0x%04X".format(device.vendorId, device.productId)
}
