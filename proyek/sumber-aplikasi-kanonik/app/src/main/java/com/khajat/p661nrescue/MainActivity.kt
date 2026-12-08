// MainActivity.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.List
import com.khajat.p661nrescue.ui.AioApp
import com.khajat.p661nrescue.ui.BANNER_PHOTOS

internal const val ACTION_USB_PERMISSION = "com.khajat.p661nrescue.USB_PERMISSION"

internal const val ACTION_USB_PERMISSION_FLASH = "com.khajat.p661nrescue.USB_PERMISSION_FLASH"

internal const val ACTION_USB_PERMISSION_BROM = "com.khajat.p661nrescue.USB_PERMISSION_BROM"

internal const val ACTION_USB_PERMISSION_ADB = "com.khajat.p661nrescue.USB_PERMISSION_ADB"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rotasi banner: tiap cold start aplikasi maju 1 dari 7.
        // Rotasi layar (recreate) TIDAK memajukan — tampilkan yang sedang jalan.
        val prefs = getSharedPreferences("aio_prefs", MODE_PRIVATE)
        val idx = prefs.getInt("banner_idx", 0)
        if (savedInstanceState == null) {
            prefs.edit().putInt("banner_idx", (idx + 1) % BANNER_PHOTOS.size).apply()
        }
        val shown = if (savedInstanceState == null) idx
        else (idx + BANNER_PHOTOS.size - 1) % BANNER_PHOTOS.size
        setContent { AioApp(BANNER_PHOTOS[shown]) }
    }
}

internal fun extractDevice(intent: Intent): UsbDevice? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
    } else {
        @Suppress("DEPRECATION") intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
    }

internal fun requestUsbPermission(context: Context, usbManager: UsbManager, device: UsbDevice, action: String) {
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    val intent = PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), flags)
    usbManager.requestPermission(device, intent)
}

internal fun registerUsbReceiver(
    context: Context,
    actions: List<String>,
    onEvent: (Intent) -> Unit,
): BroadcastReceiver {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = onEvent(intent)
    }
    val filter = IntentFilter()
    actions.forEach { filter.addAction(it) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
        @Suppress("UnspecifiedRegisterExportedReceiver")
        context.registerReceiver(receiver, filter)
    }
    return receiver
}

