package com.suptek.overlayfx

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as LP

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Settings.canDrawOverlays(c)) c.startForegroundService(Intent(c, FxService::class.java))
    }
}

class FxService : Service() {
    companion object {
        val HEAD = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_USB_HEADSET)
    }
    private lateinit var wm: WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var view: FxView? = null
    private val last = HashMap<String, Long>()
    private val t0 = SystemClock.uptimeMillis()

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { fire("charger") }
    }
    private val audioCb = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(d: Array<AudioDeviceInfo>) {
            if (d.any { it.isSink && it.type in HEAD }) fire("headset")
        }
    }
    private val camCb = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(id: String) { fire("camera") }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("fx", "OverlayFx", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "fx").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("OverlayFx включён").build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
        registerReceiver(power, IntentFilter(Intent.ACTION_POWER_CONNECTED))
        (getSystemService(AUDIO_SERVICE) as AudioManager).registerAudioDeviceCallback(audioCb, h)
        (getSystemService(CAMERA_SERVICE) as CameraManager).registerAvailabilityCallback(camCb, h)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        i?.getStringExtra("test")?.let { play(it) }
        return START_STICKY
    }

    private fun fire(e: String) {
        val now = SystemClock.uptimeMillis()
        if (now - t0 < 2500 || now - (last[e] ?: 0L) < 3000 || !Cfg.sp(this).getBoolean("on_$e", true)) return
        last[e] = now
        play(e)
    }

    private fun play(e: String) {
        if (!Settings.canDrawOverlays(this)) return
        rm(view)
        val sp = Cfg.sp(this)
        val v = FxView(this).apply {
            fx = sp.getInt("fx_$e", Cfg.FX0[e]!!); hue = sp.getFloat("hue_$e", Cfg.HUE[e]!!)
            size = sp.getFloat("size", 1f); ax = sp.getFloat("x", .5f); ay = sp.getFloat("y", .5f)
        }
        val lp = LP(-1, -1, LP.TYPE_APPLICATION_OVERLAY,
            LP.FLAG_NOT_FOCUSABLE or LP.FLAG_NOT_TOUCHABLE or LP.FLAG_LAYOUT_IN_SCREEN or LP.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
        lp.layoutInDisplayCutoutMode = LP.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        wm.addView(v, lp); view = v
        v.play((sp.getFloat("dur", 2.2f) * 1000).toLong()) { rm(v) }
    }

    private fun rm(v: FxView?) {
        v ?: return
        v.stop()
        try { wm.removeView(v) } catch (_: Exception) {}
        if (view === v) view = null
    }

    override fun onDestroy() {
        unregisterReceiver(power)
        (getSystemService(AUDIO_SERVICE) as AudioManager).unregisterAudioDeviceCallback(audioCb)
        (getSystemService(CAMERA_SERVICE) as CameraManager).unregisterAvailabilityCallback(camCb)
        rm(view)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
