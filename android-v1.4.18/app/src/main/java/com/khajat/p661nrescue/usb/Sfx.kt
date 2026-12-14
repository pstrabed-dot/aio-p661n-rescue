package com.khajat.p661nrescue.usb

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import com.khajat.p661nrescue.R

/**
 * Sound in this app — as of v1.4.17 this class contains ONLY
 * the USB plug/unplug event sounds. Nothing else.
 *
 * v1.4.17 (user order 6 Dec 2026, FINAL): ALL success/error
 * sound effects are REMOVED — the methods, the media SoundPool,
 * the res/raw/success.ogg & res/raw/error.ogg files, and every
 * call site. The old synthesized success blip (0.117 s) was
 * the user's complaint ("cempreng"); after rejecting every
 * replacement candidate the user decided the app should have
 * no success/failure sounds at all.
 *
 * The ONLY sounds left, kept EXACTLY as the user chose them
 * on 3 Dec 2026 ("udah bagus perfect itu"):
 * - USB plug/unplug = the original Windows 10 "Hardware
 *   Insert/Remove" sounds (verbatim WAV files in
 *   res/raw/usb_connect.wav & res/raw/usb_disconnect.wav),
 *   played through a dedicated SoundPool with USAGE_ALARM and
 *   a FIXED gain (USB_GAIN 0.7 — static, medium, does not
 *   follow the phone's media volume, never raised to 1.0).
 * - Debounce is mandatory: one attach/detach event = one
 *   sound; repeat calls from any detection path inside
 *   USB_DEBOUNCE_MS are swallowed by the guards below.
 *
 * The banner video's audio is NOT a sound effect — it is the
 * video file's own original audio track, played by
 * MediaPlayer on the default media stream (follows the
 * phone's media volume). It is untouched by this removal.
 *
 * Tap/click sounds remain absent, as since v1.4.6.
 * The system volume settings are never touched by this class.
 */
class Sfx(context: Context) {
    private val appContext = context.applicationContext

    /** Always active — there is no switch. */
    val enabled: Boolean = true

    private val alarmPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val alarmLoadedIds = mutableSetOf<Int>()
    private val alarmPendingVol = mutableMapOf<Int, Float>()
    private var usbConnectId = 0
    private var usbDisconnectId = 0

    // USB sound debounce: last-play timestamps per event kind.
    private var lastUsbConnectAt = 0L
    private var lastUsbDisconnectAt = 0L

    init {
        // The load listener is installed BEFORE the first load
        // (load() is asynchronous; without this, an early play()
        // would fail silently — a play requested before loading
        // finished is recorded as pending and played once when
        // the sample is ready).
        alarmPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                val pending: Float?
                synchronized(alarmLoadedIds) { alarmLoadedIds.add(sampleId) }
                synchronized(alarmPendingVol) { pending = alarmPendingVol.remove(sampleId) }
                if (pending != null) {
                    alarmPool.play(sampleId, pending, pending, 1, 0, 1f)
                }
            }
        }
        usbConnectId = alarmPool.load(appContext, R.raw.usb_connect, 1)
        usbDisconnectId = alarmPool.load(appContext, R.raw.usb_disconnect, 1)
    }

    private fun playAlarm(id: Int) {
        if (!enabled || id == 0) return
        val ready = synchronized(alarmLoadedIds) { alarmLoadedIds.contains(id) }
        if (ready) {
            alarmPool.play(id, USB_GAIN, USB_GAIN, 1, 0, 1f)
        } else {
            synchronized(alarmPendingVol) { alarmPendingVol[id] = USB_GAIN }
        }
    }

    /** USB plug sound (Windows Hardware Insert). Once per
     *  attach event — repeat calls from any detection path
     *  within USB_DEBOUNCE_MS are swallowed by this guard. */
    fun usbConnect() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUsbConnectAt < USB_DEBOUNCE_MS) return
        lastUsbConnectAt = now
        playAlarm(usbConnectId)
    }

    /** USB unplug sound (Windows Hardware Remove). Once per
     *  detach event, with its own separate time guard. */
    fun usbDisconnect() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUsbDisconnectAt < USB_DEBOUNCE_MS) return
        lastUsbDisconnectAt = now
        playAlarm(usbDisconnectId)
    }

    companion object {
        /** Fixed USB sound gain (user, 3 Dec: static MEDIUM —
         *  the Win10 files peak around ±0.35/±0.26, so 0.7 stays
         *  clear without startling; do NOT raise to 1.0 without
         *  the user's verdict). */
        const val USB_GAIN = 0.7f

        /** Debounce window for USB sounds, per event kind. */
        const val USB_DEBOUNCE_MS = 1500L
    }
}
