package com.hoisly.launcher.statusbar

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Everything the status bar shows. */
data class StatusBarState(
    val time: String = "",
    val silent: Boolean = false,
    /** System Do Not Disturb / Zen Mode is active. */
    val doNotDisturb: Boolean = false,
    val airplane: Boolean = false,
    /** Lit cellular bars, 0..4. */
    val signalLevel: Int = 0,
    /** "5G", "4G", "3G", "2G" or empty when unknown. */
    val networkLabel: String = "",
    /** The default network is mobile data (Wi-Fi is not carrying traffic). */
    val cellularData: Boolean = false,
    val wifiConnected: Boolean = false,
    /** Lit Wi-Fi arcs, 1..3. */
    val wifiLevel: Int = 3,
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val powerSave: Boolean = false,
    val bluetooth: Boolean = false,
    val alarm: Boolean = false,
    val headphones: Boolean = false,
    /** A Bluetooth audio device (earbuds / headset) is connected. Wired headphones never set this. */
    val bluetoothAudio: Boolean = false,
    /** Battery of the connected Bluetooth earbuds/headset, 0..100, or -1 when unknown (or none connected). */
    val headsetBattery: Int = -1,
    val vpn: Boolean = false,
    /** Android location services are on (iOS arrow). */
    val location: Boolean = false,
    /** Auto-rotate is off (portrait locked). */
    val rotationLock: Boolean = false,
    /** Green camera dot / orange microphone dot. */
    val cameraActive: Boolean = false,
    val micActive: Boolean = false,
    /** Service pills (priority in the view: recording > call > FaceTime > SharePlay > navigation). */
    val callActive: Boolean = false,
    val screenRecording: Boolean = false,
    val faceTime: Boolean = false,
    val sharePlay: Boolean = false,
    val navigation: Boolean = false,
)

/**
 * Live device data (clock, ringer, airplane mode, cellular signal and type, Wi-Fi, active data
 * network, battery), delivered on the main thread whenever something changes.
 */
class DeviceStatusMonitor(
    context: Context,
    private val onChange: (StatusBarState) -> Unit,
) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val telephony: TelephonyManager? = app.getSystemService(TelephonyManager::class.java)
    private val connectivity: ConnectivityManager? = app.getSystemService(ConnectivityManager::class.java)
    private val wifiManager: WifiManager? = app.getSystemService(WifiManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    private var state = StatusBarState(time = formatTime())
    private var started = false
    private var telephonyCallback: TelephonyCallback? = null
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null
    private var defaultCallback: ConnectivityManager.NetworkCallback? = null
    private var defaultNetwork: Network? = null
    private var audioDeviceCallback: android.media.AudioDeviceCallback? = null
    private var rotationObserver: android.database.ContentObserver? = null
    private var modeListener: AudioManager.OnModeChangedListener? = null
    private var recordingCallback: AudioManager.AudioRecordingCallback? = null
    private var cameraCallback: android.hardware.camera2.CameraManager.AvailabilityCallback? = null
    private val busyCameras = HashSet<String>()

    /** Last battery level broadcast per Bluetooth address (the platform only pushes changes, so it is cached). */
    private val btLevels = HashMap<String, Int>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> state = state.copy(powerSave = isPowerSave())
                Intent.ACTION_BATTERY_CHANGED -> applyBattery(intent)
                AudioManager.RINGER_MODE_CHANGED_ACTION -> state = state.copy(silent = isSilent())
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> state = state.copy(airplane = isAirplane())
                android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED -> state = state.copy(
                    bluetooth = intent.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, -1) == android.bluetooth.BluetoothAdapter.STATE_ON,
                ).withHeadset()
                BT_BATTERY_CHANGED -> {
                    val address = btDevice(intent)?.address
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY, -1)
                    if (address != null) {
                        if (level in 0..100) btLevels[address] = level else btLevels.remove(address)
                    }
                    state = state.withHeadset()
                }
                android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    btDevice(intent)?.address?.let { btLevels.remove(it) }
                    state = state.withHeadset()
                }
                android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED -> state = state.withHeadset()
                android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> state = state.copy(alarm = hasAlarm())
                Intent.ACTION_HEADSET_PLUG -> state = state.copy(headphones = intent.getIntExtra("state", 0) == 1).withHeadset()
                android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED ->
                    state = state.copy(doNotDisturb = isDoNotDisturb())
                LOCATION_MODE_CHANGED, android.location.LocationManager.PROVIDERS_CHANGED_ACTION ->
                    state = state.copy(location = isLocationOn())
                else -> state = state.copy(time = formatTime())
            }
            publish()
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(BT_BATTERY_CHANGED)
            addAction(LOCATION_MODE_CHANGED)
            addAction(android.location.LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        val sticky = ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        state = state.copy(time = formatTime(), silent = isSilent(), doNotDisturb = isDoNotDisturb(), airplane = isAirplane(),
            bluetooth = isBluetoothOn(), alarm = hasAlarm(), headphones = hasHeadphones(), location = isLocationOn(), powerSave = isPowerSave()).withHeadset()
        if (sticky?.action == Intent.ACTION_BATTERY_CHANGED) applyBattery(sticky)
        publish()
        startTelephony()
        startConnectivity()
        startAudioDevices()
        startServiceStatus()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { app.unregisterReceiver(receiver) }
        stopTelephony()
        stopConnectivity()
        audioDeviceCallback?.let { runCatching { audio?.unregisterAudioDeviceCallback(it) } }
        audioDeviceCallback = null
        stopServiceStatus()
    }

    // ---- iOS service status: rotation lock, call, camera and microphone ---------------------------

    private fun isRotationLocked(): Boolean =
        Settings.System.getInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0

    private fun startServiceStatus() {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        state = state.copy(rotationLock = isRotationLocked())
        runCatching {
            val obs = object : android.database.ContentObserver(main) {
                override fun onChange(selfChange: Boolean) { state = state.copy(rotationLock = isRotationLocked()); publish() }
            }
            app.contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, obs)
            rotationObserver = obs
        }
        val am = audio
        if (am != null) {
            runCatching {
                val l = AudioManager.OnModeChangedListener { mode ->
                    state = state.copy(callActive = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION)
                    publish()
                }
                am.addOnModeChangedListener(ContextCompat.getMainExecutor(app), l)
                modeListener = l
                state = state.copy(callActive = am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION)
            }
            runCatching {
                val cb = object : AudioManager.AudioRecordingCallback() {
                    override fun onRecordingConfigChanged(configs: MutableList<android.media.AudioRecordingConfiguration>) {
                        state = state.copy(micActive = configs.any { it.usesRealMic() }); publish()
                    }
                }
                am.registerAudioRecordingCallback(cb, main)
                recordingCallback = cb
            }
        }
        runCatching {
            val cm = app.getSystemService(android.hardware.camera2.CameraManager::class.java)
            val cb = object : android.hardware.camera2.CameraManager.AvailabilityCallback() {
                override fun onCameraUnavailable(cameraId: String) { busyCameras.add(cameraId); state = state.copy(cameraActive = true); publish() }
                override fun onCameraAvailable(cameraId: String) { busyCameras.remove(cameraId); state = state.copy(cameraActive = busyCameras.isNotEmpty()); publish() }
            }
            cm.registerAvailabilityCallback(ContextCompat.getMainExecutor(app), cb)
            cameraCallback = cb
        }
    }

    private fun stopServiceStatus() {
        rotationObserver?.let { runCatching { app.contentResolver.unregisterContentObserver(it) } }
        rotationObserver = null
        modeListener?.let { runCatching { audio?.removeOnModeChangedListener(it) } }
        modeListener = null
        recordingCallback?.let { runCatching { audio?.unregisterAudioRecordingCallback(it) } }
        recordingCallback = null
        cameraCallback?.let { runCatching { app.getSystemService(android.hardware.camera2.CameraManager::class.java).unregisterAvailabilityCallback(it) } }
        cameraCallback = null
        busyCameras.clear()
    }

    /** Call after READ_PHONE_STATE is granted so the 5G/4G label can appear. */
    fun refreshTelephony() {
        if (!started) return
        stopTelephony()
        startTelephony()
    }

    private fun applyBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val percent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100)
        else state.batteryPercent
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        // Some ROMs report wireless/slow charging as UNKNOWN or DISCHARGING for a moment while a power
        // source is attached, so the plugged state counts too (unless the battery is deliberately held).
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        state = state.copy(
            batteryPercent = percent,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged && status != BatteryManager.BATTERY_STATUS_NOT_CHARGING,
        )
    }

    private fun isPowerSave(): Boolean =
        app.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true

    private fun isSilent(): Boolean = audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL

    private fun isDoNotDisturb(): Boolean =
        Settings.Global.getInt(app.contentResolver, "zen_mode", 0) != 0

    private fun isAirplane(): Boolean =
        Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    private fun isLocationOn(): Boolean = runCatching {
        androidx.core.location.LocationManagerCompat.isLocationEnabled(app.getSystemService(android.location.LocationManager::class.java))
    }.getOrDefault(false)

    private fun isBluetoothOn(): Boolean = try {
        android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
    } catch (_: SecurityException) { false }

    private fun hasAlarm(): Boolean = try {
        app.getSystemService(android.app.AlarmManager::class.java)?.nextAlarmClock != null
    } catch (_: SecurityException) { false }

    private fun hasHeadphones(): Boolean = try {
        audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.any { device ->
            device.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                device.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                device.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        } == true
    } catch (_: Throwable) { false }

    private fun btDevice(intent: Intent): android.bluetooth.BluetoothDevice? =
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, android.bluetooth.BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE)
        }

    /** Addresses of the Bluetooth audio outputs that are connected right now (A2DP, SCO, LE Audio headset). */
    private fun bluetoothAudioAddresses(): List<String> = try {
        audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.filter { device ->
            device.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                device.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET
        }?.map { it.address }?.filter { it.isNotEmpty() }.orEmpty()
    } catch (_: Throwable) { emptyList() }

    /**
     * Battery of one connected device: the last broadcast value, else the platform's own reading
     * (`BluetoothDevice.getBatteryLevel`, hidden on some builds, so it is optional and failure just means "unknown").
     */
    private fun batteryOf(address: String): Int? {
        btLevels[address]?.let { return it }
        return runCatching {
            val device = android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(address) ?: return null
            val level = android.bluetooth.BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as? Int
            level?.takeIf { it in 0..100 }?.also { btLevels[address] = it }
        }.getOrNull()
    }

    /** Re-reads the Bluetooth audio device and its battery (the lowest one when several are connected). */
    private fun StatusBarState.withHeadset(): StatusBarState {
        val addresses = bluetoothAudioAddresses()
        val level = addresses.mapNotNull { batteryOf(it) }.minOrNull() ?: -1
        return copy(bluetoothAudio = addresses.isNotEmpty(), headsetBattery = level)
    }

    private fun formatTime(): String {
        val pattern = if (DateFormat.is24HourFormat(app)) "HH:mm" else "h:mm"
        return SimpleDateFormat(pattern, Locale.US).format(Date())
    }

    private fun publish() = onChange(state)

    // ---- Wi-Fi and active data network -----------------------------------------------------

    private fun startConnectivity() {
        val cm = connectivity ?: return
        runCatching {
            val wifi = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    state = state.copy(wifiConnected = true)
                    publish()
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    state = state.copy(wifiConnected = true, wifiLevel = wifiArcs(caps.signalStrength))
                    publish()
                }

                override fun onLost(network: Network) {
                    state = state.copy(wifiConnected = false)
                    publish()
                }
            }
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifi, main,
            )
            wifiCallback = wifi

            val default = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    defaultNetwork = network
                    setCellularData(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
                    val hasVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    if (state.vpn != hasVpn) { state = state.copy(vpn = hasVpn); publish() }
                }

                override fun onLost(network: Network) {
                    // A newer default network may already be reported; only the current one can clear it.
                    if (network == defaultNetwork) {
                        defaultNetwork = null
                        setCellularData(false)
                        if (state.vpn) { state = state.copy(vpn = false); publish() }
                    }
                }
            }
            cm.registerDefaultNetworkCallback(default, main)
            defaultCallback = default
        }
    }


    private fun startAudioDevices() {
        val manager = audio ?: return
        val callback = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<android.media.AudioDeviceInfo>) {
                state = state.copy(headphones = hasHeadphones()).withHeadset(); publish()
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<android.media.AudioDeviceInfo>) {
                state = state.copy(headphones = hasHeadphones()).withHeadset(); publish()
            }
        }
        runCatching { manager.registerAudioDeviceCallback(callback, main); audioDeviceCallback = callback }
        state = state.copy(headphones = hasHeadphones()).withHeadset()
    }

    private fun stopConnectivity() {
        val cm = connectivity ?: return
        wifiCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        defaultCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        wifiCallback = null
        defaultCallback = null
        defaultNetwork = null
    }

    private fun setCellularData(active: Boolean) {
        if (state.cellularData == active) return
        state = state.copy(cellularData = active)
        publish()
    }

    /** RSSI (dBm) to 1..3 arcs; unknown strength counts as full. */
    private fun wifiArcs(rssi: Int): Int {
        if (rssi == Int.MIN_VALUE || rssi >= 0) return 3
        val manager = wifiManager ?: return 3
        return when (manager.calculateSignalLevel(rssi)) {
            0, 1 -> 1
            2 -> 2
            else -> 3
        }
    }

    // ---- cellular signal & network type ----------------------------------------------------

    private fun hasPhonePermission() =
        ContextCompat.checkSelfPermission(app, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    private fun startTelephony() {
        val tm = telephony ?: return
        try {
            val cb: TelephonyCallback = if (hasPhonePermission()) FullCallback() else SignalCallback()
            tm.registerTelephonyCallback(app.mainExecutor, cb)
            telephonyCallback = cb
            if (hasPhonePermission()) {
                val info = tm.dataNetworkType
                val label = typeLabel(info)
                if (label.isNotEmpty()) { state = state.copy(networkLabel = label); publish() }
            }
        } catch (_: SecurityException) {
            // Signal stays at its last value and the network label stays hidden.
        }
    }

    private fun stopTelephony() {
        val cb = telephonyCallback ?: return
        runCatching { telephony?.unregisterTelephonyCallback(cb) }
        telephonyCallback = null
    }

    private fun onSignal(level: Int) {
        state = state.copy(signalLevel = level.coerceIn(0, 4))
        publish()
    }

    private inner class SignalCallback : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) = onSignal(signalStrength.level)
    }

    private inner class FullCallback : TelephonyCallback(),
        TelephonyCallback.SignalStrengthsListener,
        TelephonyCallback.DisplayInfoListener {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) = onSignal(signalStrength.level)

        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
            val override = telephonyDisplayInfo.overrideNetworkType
            val label = if (
                override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
            ) "5G" else typeLabel(telephonyDisplayInfo.networkType)
            state = state.copy(networkLabel = label)
            publish()
        }
    }

    private fun typeLabel(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G"
        TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_TD_SCDMA,
        TelephonyManager.NETWORK_TYPE_EVDO_0, TelephonyManager.NETWORK_TYPE_EVDO_A,
        TelephonyManager.NETWORK_TYPE_EVDO_B -> "3G"
        TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_CDMA, TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN, TelephonyManager.NETWORK_TYPE_GSM -> "2G"
        else -> ""
    }

    private companion object {
        const val LOCATION_MODE_CHANGED = "android.location.MODE_CHANGED"
        const val BT_BATTERY_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BT_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}

/** Perekaman suara internal (REMOTE_SUBMIX, dipakai perekam layar) bukan pemakaian mikrofon. */
internal fun android.media.AudioRecordingConfiguration.usesRealMic(): Boolean =
    !isClientSilenced && clientAudioSource != android.media.MediaRecorder.AudioSource.REMOTE_SUBMIX &&
        audioDevice?.type != 25 // AudioDeviceInfo.TYPE_REMOTE_SUBMIX
