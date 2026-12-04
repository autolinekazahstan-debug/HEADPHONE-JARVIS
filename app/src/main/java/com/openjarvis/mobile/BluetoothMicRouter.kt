package com.openjarvis.mobile

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.os.Build
import android.os.SystemClock

/** Routes capture exclusively to a connected headset; never falls back to the phone mic. */
object BluetoothMicRouter {
    private var previousMode: Int? = null
    private var communicationDeviceSet = false
    private var legacyScoStarted = false
    private var selectedCommunicationAddress: String? = null

    @Suppress("DEPRECATION")
    @Synchronized
    fun prepare(context: Context, recorder: AudioRecord): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val hasBluetoothPermission = Build.VERSION.SDK_INT < 31 ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        return try {
            previousMode = audio.mode
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            val inputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS).filter(::isHeadsetInput)
            val bluetoothInput = inputs.firstOrNull(::isBluetoothInput)
            val wiredInput = inputs.firstOrNull(::isWiredOrUsbInput)
            val selectedInput = if (bluetoothInput != null) {
                check(hasBluetoothPermission) { "Нужно разрешение «Устройства поблизости» для Bluetooth-наушников" }
                if (Build.VERSION.SDK_INT >= 31) {
                    val output = audio.availableCommunicationDevices.firstOrNull {
                        isBluetoothCommunicationDevice(it) &&
                            (it.address.isBlank() || bluetoothInput.address.isBlank() || it.address == bluetoothInput.address)
                    } ?: error("Android не предоставил Bluetooth-гарнитуру как устройство связи")
                    communicationDeviceSet = audio.setCommunicationDevice(output)
                    check(communicationDeviceSet) { "Android не переключил аудиосвязь на Bluetooth-гарнитуру" }
                    selectedCommunicationAddress = output.address.takeIf { it.isNotBlank() }
                } else {
                    audio.startBluetoothSco()
                    audio.isBluetoothScoOn = true
                    legacyScoStarted = true
                }
                waitForInput(audio, bluetooth = true, address = selectedCommunicationAddress)
            } else {
                val input = wiredInput ?: error("Подключи наушники с микрофоном. Микрофон телефона не используется.")
                if (Build.VERSION.SDK_INT >= 31) {
                    val output = audio.availableCommunicationDevices.firstOrNull {
                        it.type == input.type && (it.address.isBlank() || input.address.isBlank() || it.address == input.address)
                    } ?: error("Android не предоставил проводную гарнитуру как устройство связи")
                    communicationDeviceSet = audio.setCommunicationDevice(output)
                    check(communicationDeviceSet) { "Android не переключил аудио на проводную гарнитуру" }
                    selectedCommunicationAddress = output.address.takeIf { it.isNotBlank() }
                }
                waitForInput(audio, bluetooth = false, address = selectedCommunicationAddress)
            }
            check(recorder.setPreferredDevice(selectedInput)) { "Android не принял вход микрофона гарнитуры" }
            "Выбран микрофон гарнитуры; проверяю фактический маршрут."
        } catch (error: Throwable) {
            release(context)
            throw IllegalStateException(
                error.message ?: "Не удалось подключить микрофон наушников. Микрофон телефона не используется.",
                error
            )
        }
    }

    private fun waitForInput(audio: AudioManager, bluetooth: Boolean, address: String?): AudioDeviceInfo {
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            val inputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS)
                .filter { if (bluetooth) isBluetoothInput(it) else isWiredOrUsbInput(it) }
            val match = address?.let { target -> inputs.firstOrNull { it.address == target } } ?: inputs.firstOrNull()
            if (match != null) return match
            Thread.sleep(100)
        }
        error("Микрофон гарнитуры не появился в Android. Микрофон телефона не используется.")
    }

    /** Call after AudioRecord.startRecording(); reject any route other than a headset mic. */
    fun confirmActiveRoute(recorder: AudioRecord): String {
        val deadline = SystemClock.elapsedRealtime() + 1_500L
        var routed: AudioDeviceInfo? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            routed = runCatching { recorder.routedDevice }.getOrNull()
            if (routed != null && isHeadsetInput(routed)) break
            Thread.sleep(100)
        }
        val active = routed
        check(active != null && isHeadsetInput(active)) {
            "Android направил запись не на микрофон наушников. Прослушивание остановлено, микрофон телефона не используется."
        }
        return "Фактический микрофон: " + deviceLabel(active)
    }

    fun isHeadsetInput(device: AudioDeviceInfo?): Boolean =
        device != null && (isBluetoothInput(device) || isWiredOrUsbInput(device))

    private fun isBluetoothInput(device: AudioDeviceInfo): Boolean =
        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= 31 && device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    private fun isBluetoothCommunicationDevice(device: AudioDeviceInfo): Boolean =
        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= 31 && device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    private fun isWiredOrUsbInput(device: AudioDeviceInfo): Boolean =
        device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || device.type == AudioDeviceInfo.TYPE_USB_HEADSET

    private fun deviceLabel(device: AudioDeviceInfo): String = when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth-наушников (SCO)"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "проводной гарнитуры"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-гарнитуры"
        else -> "Bluetooth-наушников (BLE)"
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
