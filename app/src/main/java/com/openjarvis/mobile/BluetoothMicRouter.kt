package com.openjarvis.mobile

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.os.Build
import android.os.SystemClock

/** Best-effort Bluetooth SCO/BLE headset microphone routing with post-start verification. */
object BluetoothMicRouter {
    private var previousMode: Int? = null
    private var communicationDeviceSet = false
    private var legacyScoStarted = false
    private var selectedCommunicationAddress: String? = null

    @Suppress("DEPRECATION")
    @Synchronized
    fun prepare(context: Context, recorder: AudioRecord): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val hasPermission = Build.VERSION.SDK_INT < 31 ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return "Bluetooth-разрешение отсутствует; используется микрофон телефона."
        return try {
            previousMode = audio.mode
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= 31) {
                val output = audio.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                if (output == null) {
                    release(context)
                    return "Android не видит Bluetooth-гарнитуру как устройство связи; используется микрофон телефона."
                }
                communicationDeviceSet = audio.setCommunicationDevice(output)
                if (!communicationDeviceSet) {
                    release(context)
                    return "Android не переключил аудиосвязь на Bluetooth; используется микрофон телефона."
                }
                selectedCommunicationAddress = output.address.takeIf { it.isNotBlank() }
            } else {
                audio.startBluetoothSco()
                audio.isBluetoothScoOn = true
                legacyScoStarted = true
            }

            // The route switch is asynchronous on many Android builds.
            var btInput: AudioDeviceInfo? = null
            val deadline = SystemClock.elapsedRealtime() + 5_000L
            while (SystemClock.elapsedRealtime() < deadline) {
                val bluetoothInputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS)
                    .filter(::isBluetoothInput)
                btInput = selectedCommunicationAddress?.let { address ->
                    bluetoothInputs.firstOrNull { it.address == address }
                } ?: bluetoothInputs.firstOrNull()
                if (btInput != null) break
                Thread.sleep(100)
            }
            val input = btInput ?: run {
                release(context)
                return "Bluetooth-микрофон не появился; используется микрофон телефона."
            }
            if (recorder.setPreferredDevice(input)) {
                "Выбран вход Bluetooth-гарнитуры; проверяю фактический маршрут."
            } else {
                release(context)
                "Android не принял Bluetooth-вход; используется микрофон телефона."
            }
        } catch (_: SecurityException) {
            release(context)
            "Нет доступа к Bluetooth-гарнитуре; используется микрофон телефона."
        } catch (_: Throwable) {
            release(context)
            "Не удалось переключить Bluetooth-микрофон; используется микрофон телефона."
        }
    }

    /** Call only after AudioRecord.startRecording(); reports the route Android actually selected. */
    fun confirmActiveRoute(recorder: AudioRecord): String {
        val deadline = SystemClock.elapsedRealtime() + 1_500L
        var routed: AudioDeviceInfo? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            routed = runCatching { recorder.routedDevice }.getOrNull()
            if (routed != null) break
            Thread.sleep(100)
        }
        return when {
            routed != null && isBluetoothInput(routed) ->
                "Фактический микрофон: Bluetooth-гарнитура."
            routed != null ->
                "Bluetooth-вход не активен; фактический микрофон: ${deviceLabel(routed)}."
            else ->
                "Android не сообщил активный аудиовход; проверь микрофон гарнитуры."
        }
    }

    private fun isBluetoothInput(device: AudioDeviceInfo): Boolean =
        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= 31 && device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    private fun deviceLabel(device: AudioDeviceInfo): String = when (device.type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "телефон"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "проводная гарнитура"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-гарнитура"
        else -> "другое устройство"
    }

    @Suppress("DEPRECATION")
    @Synchronized
    fun release(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && communicationDeviceSet) audio.clearCommunicationDevice()
            if (Build.VERSION.SDK_INT < 31 && legacyScoStarted) {
                audio.isBluetoothScoOn = false
                audio.stopBluetoothSco()
            }
            previousMode?.let { audio.mode = it }
        }
        previousMode = null
        communicationDeviceSet = false
        legacyScoStarted = false
        selectedCommunicationAddress = null
    }
}
