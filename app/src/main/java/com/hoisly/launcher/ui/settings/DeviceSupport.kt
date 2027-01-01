package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.Build
import android.os.Vibrator
import com.hoisly.launcher.controlcenter.HoislyVolumeHud

/** Only what cannot work on THIS phone, as (feature, reason). Anything that works is not listed. */
internal fun unsupportedFeatures(context: Context): List<Pair<String, String>> = buildList {
    val pm = context.packageManager
    val sensors = context.getSystemService(SensorManager::class.java)
    fun sensor(type: Int) = sensors?.getDefaultSensor(type) != null
    fun missing(feature: String, name: String, reason: String) {
        if (!pm.hasSystemFeature(feature)) add(name to reason)
    }

    if (Build.VERSION.SDK_INT < 33) {
        add("Liquid glass (kaca cair)" to "Butuh Android 13")
        add("Jam layar kunci kaca cair" to "Butuh Android 13")
        add("Ikon bertema monokrom" to "Butuh Android 13")
    }
    if (HoislyVolumeHud.isUnsupported(context) ||
        context.getSystemService(AudioManager::class.java)?.isVolumeFixed == true
    ) add("Volume Hoisly" to "Ditolak HP ini")

    missing(PackageManager.FEATURE_CAMERA_FLASH, "Senter", "Tidak ada lampu flash")
    missing(PackageManager.FEATURE_NFC, "NFC", "Tidak ada NFC")
    missing(PackageManager.FEATURE_BLUETOOTH, "Bluetooth", "Tidak ada Bluetooth")
    missing(PackageManager.FEATURE_WIFI, "Wi-Fi dan hotspot", "Tidak ada Wi-Fi")
    missing(PackageManager.FEATURE_TELEPHONY, "Data seluler", "Tidak ada seluler")
    missing(PackageManager.FEATURE_CAMERA_ANY, "Pintasan kamera", "Tidak ada kamera")

    if (!sensor(Sensor.TYPE_STEP_COUNTER)) add("Penghitung langkah" to "Tidak ada sensor")
    if (!sensor(Sensor.TYPE_GRAVITY) && !sensor(Sensor.TYPE_ACCELEROMETER)) {
        add("Parallax wallpaper" to "Tidak ada sensor")
        if (!sensor(Sensor.TYPE_GAME_ROTATION_VECTOR)) add("Cahaya kaca miring" to "Tidak ada sensor")
    }
    if (context.getSystemService(Vibrator::class.java)?.hasVibrator() != true) add("Getaran" to "Tidak ada motor")
    if (runCatching { pm.getPackageInfo("moe.shizuku.privileged.api", 0) }.isFailure) {
        add("Saklar langsung Control Center" to "Butuh Shizuku")
    }
}
