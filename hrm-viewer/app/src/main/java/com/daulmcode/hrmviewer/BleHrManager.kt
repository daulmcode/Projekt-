package com.daulmcode.hrmviewer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import java.util.UUID

class BleHrManager(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onScanResult(device: BluetoothDevice)
        fun onScanFinished()
        fun onConnected(deviceName: String)
        fun onDisconnected()
        fun onHrSample(bpm: Int, rrIntervals: List<Int>)
    }

    companion object {
        private val HR_SERVICE_UUID = ParcelUuid.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        private val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val adapter
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var gatt: BluetoothGatt? = null
    private var scanning = false

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            listener.onScanResult(result.device)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            listener.onScanFinished()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    listener.onDisconnected()
                    g.close()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                g.disconnect()
                return
            }
            val service: BluetoothGattService? = g.getService(HR_SERVICE_UUID.uuid)
            val characteristic = service?.getCharacteristic(HR_MEASUREMENT_UUID)
            if (characteristic == null) {
                g.disconnect()
                return
            }
            g.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CCCD_UUID)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(descriptor)
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            parse(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            parse(value)
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || scanning) {
            listener.onScanFinished()
            return
        }
        scanning = true
        val filter = ScanFilter.Builder().setServiceUuid(HR_SERVICE_UUID).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (scanning) {
            try {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: SecurityException) {
            }
            scanning = false
        }
        listener.onScanFinished()
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        stopScan()
        gatt?.close()
        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnect() {
        try {
            gatt?.disconnect()
        } catch (_: SecurityException) {
        }
    }

    fun close() {
        stopScan()
        try {
            gatt?.close()
        } catch (_: SecurityException) {
        }
        gatt = null
    }

    private fun parse(data: ByteArray) {
        if (data.isEmpty()) return
        val flags = data[0].toInt() and 0xFF
        val bpm: Int
        var offset: Int
        if (flags and 0x01 != 0) {
            if (data.size < 3) return
            bpm = (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
            offset = 3
        } else {
            if (data.size < 2) return
            bpm = data[1].toInt() and 0xFF
            offset = 2
        }
        val rr = mutableListOf<Int>()
        if (flags and 0x10 != 0) {
            var i = offset
            while (i + 1 < data.size) {
                rr.add((data[i].toInt() and 0xFF) or ((data[i + 1].toInt() and 0xFF) shl 8))
                i += 2
            }
        }
        listener.onHrSample(bpm, rr)
    }
}
