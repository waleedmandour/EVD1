package com.evconnect.byd.connection

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.app.ActivityCompat
import com.evconnect.byd.data.model.ConnectionMode
import com.evconnect.byd.data.model.ConnectionStatus
import com.evconnect.byd.data.store.AppStore
import kotlinx.coroutines.*
import java.util.UUID

class BleConnection(private val context: Context) {
    companion object {
        // vGate iCar Pro
        val VGATE_SERVICE = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb")
        val VGATE_WRITE = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")
        val VGATE_NOTIFY = UUID.fromString("0000ffe2-0000-1000-8000-00805f9b34fb")

        // Nordic UART Service (NUS)
        val NUS_SERVICE = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
        val NUS_RX = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
        val NUS_TX = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")

        private const val SCAN_TIMEOUT = 10000L
    }

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    private var responseBuffer = StringBuilder()
    private var isVgate = false
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var onResponseCallback: ((String) -> Unit)? = null
    private var onConnectionLost: (() -> Unit)? = null

    init {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bluetoothAdapter = bm?.adapter
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val isBluetoothAvailable: Boolean
        get() = bluetoothAdapter != null && bluetoothAdapter!!.isEnabled

    fun setOnResponseCallback(callback: (String) -> Unit) {
        onResponseCallback = callback
    }

    fun setOnConnectionLost(callback: () -> Unit) {
        onConnectionLost = callback
    }

    @SuppressLint("MissingPermission")
    fun connectVgate() {
        if (!checkPermissions()) return

        AppStore.setConnectionStatus(ConnectionStatus.CONNECTING)
        AppStore.setConnectionMode(ConnectionMode.BLUETOOTH)

        val scanner = bluetoothAdapter?.bluetoothLeScanner ?: run {
            AppStore.setConnectionStatus(ConnectionStatus.ERROR)
            return
        }

        val scanFilter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(VGATE_SERVICE))
            .build()
        val scanSettings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        var foundDevice: BluetoothDevice? = null

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                foundDevice = result.device
                scanner.stopScan(this)
                connectToDevice(foundDevice!!, true)
            }
            override fun onScanFailed(errorCode: Int) {
                AppStore.setConnectionStatus(ConnectionStatus.ERROR)
            }
        }

        scanner.startScan(listOf(scanFilter), scanSettings, scanCallback)

        // Timeout
        scope.launch {
            delay(SCAN_TIMEOUT)
            if (foundDevice == null) {
                scanner.stopScan(scanCallback)
                if (AppStore.connectionStatus.value == ConnectionStatus.CONNECTING) {
                    AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectGeneric() {
        if (!checkPermissions()) return

        AppStore.setConnectionStatus(ConnectionStatus.CONNECTING)
        AppStore.setConnectionMode(ConnectionMode.BLUETOOTH)

        val scanner = bluetoothAdapter?.bluetoothLeScanner ?: run {
            AppStore.setConnectionStatus(ConnectionStatus.ERROR)
            return
        }

        val scanFilter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(NUS_SERVICE))
            .build()
        val scanSettings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        var foundDevice: BluetoothDevice? = null
        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                foundDevice = result.device
                scanner.stopScan(this)
                connectToDevice(foundDevice!!, false)
            }
            override fun onScanFailed(errorCode: Int) {
                // Fallback: try accepting all devices
                val allScanFilter = ScanFilter.Builder().build()
                scanner.startScan(listOf(allScanFilter), scanSettings, object : ScanCallback() {
                    override fun onScanResult(callbackType: Int, result: ScanResult) {
                        foundDevice = result.device
                        scanner.stopScan(this)
                        connectToDevice(foundDevice!!, false)
                    }
                    override fun onScanFailed(e: Int) {
                        AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                    }
                })
            }
        }

        scanner.startScan(listOf(scanFilter), scanSettings, scanCallback)

        scope.launch {
            delay(SCAN_TIMEOUT)
            if (foundDevice == null) {
                scanner.stopScan(scanCallback)
                if (AppStore.connectionStatus.value == ConnectionStatus.CONNECTING) {
                    AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(device: BluetoothDevice, vgate: Boolean) {
        isVgate = vgate
        responseBuffer.clear()
        AppStore.setDeviceInfo { it.copy(deviceId = device.address, adapterType = if (vgate) "vGate iCar Pro" else "Generic BLE") }

        bluetoothGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (hasBluetoothConnectPermission()) {
                        gatt.requestMtu(512)
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (AppStore.connectionStatus.value == ConnectionStatus.CONNECTED) {
                        AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                        onConnectionLost?.invoke()
                    }
                    writeCharacteristic = null
                    notifyCharacteristic = null
                    responseBuffer.clear()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (hasBluetoothConnectPermission()) {
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                return
            }

            val serviceUuid = if (isVgate) VGATE_SERVICE else NUS_SERVICE
            val service = gatt.getService(serviceUuid) ?: run {
                // Try finding NUS if vGate not found
                gatt.getService(NUS_SERVICE)
            }

            if (service == null) {
                AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                return
            }

            if (isVgate) {
                writeCharacteristic = service.getCharacteristic(VGATE_WRITE)
                notifyCharacteristic = service.getCharacteristic(VGATE_NOTIFY)
            } else {
                writeCharacteristic = service.getCharacteristic(NUS_RX)
                notifyCharacteristic = service.getCharacteristic(NUS_TX)
            }

            if (notifyCharacteristic != null) {
                gatt.setCharacteristicNotification(notifyCharacteristic, true)

                // Setup notification descriptor
                val descriptor = notifyCharacteristic!!.getDescriptor(
                    UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                )
                if (descriptor != null) {
                    descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    gatt.writeDescriptor(descriptor)
                }
            }

            if (writeCharacteristic != null) {
                scope.launch { initializeAdapter() }
            } else {
                AppStore.setConnectionStatus(ConnectionStatus.ERROR)
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val data = String(characteristic.getValue() ?: ByteArray(0))
            responseBuffer.append(data)

            while (true) {
                val bufStr = responseBuffer.toString()
                val crIndex = bufStr.indexOf('\r')
                val gtIndex = bufStr.indexOf('>')

                if (crIndex >= 0) {
                    val line = bufStr.substring(0, crIndex).trim()
                    responseBuffer.delete(0, crIndex + 1)
                    if (line.isNotEmpty()) {
                        onResponseCallback?.invoke(line)
                    }
                } else if (gtIndex >= 0) {
                    val line = bufStr.substring(0, gtIndex).trim()
                    responseBuffer.delete(0, gtIndex + 1)
                    if (line.isNotEmpty()) {
                        onResponseCallback?.invoke(line)
                    }
                    break
                } else if (responseBuffer.length > 512) {
                    val line = responseBuffer.toString().trim()
                    responseBuffer.clear()
                    if (line.isNotEmpty()) {
                        onResponseCallback?.invoke(line)
                    }
                    break
                } else {
                    break
                }
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            // Notification descriptor written
        }
    }

    private suspend fun initializeAdapter() {
        val commands = listOf(
            "ATZ" to 3000L,
            "ATE0" to 300L,
            "ATL0" to 300L,
            "ATH1" to 300L,
            "ATS0" to 300L,
            "ATSTFF" to 300L,
            "ATSP6" to 300L,
            "ATDP" to 300L,
            "ATRV" to 300L,
            "ATI" to 300L,
        )

        for ((cmd, delay) in commands) {
            sendCommand(cmd)
            delay(delay)
        }

        withContext(Dispatchers.Main) {
            AppStore.setConnectionStatus(ConnectionStatus.CONNECTED)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCommand(command: String) {
        writeCharacteristic?.let { char ->
            val bytes = "$command\r".toByteArray(Charsets.UTF_8)
            char.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            char.setValue(bytes)
            bluetoothGatt?.writeCharacteristic(char)
        }
    }

    private fun checkPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        } else {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try {
            if (checkPermissions()) {
                bluetoothGatt?.disconnect()
            }
            bluetoothGatt?.close()
        } catch (_: Exception) {}
        bluetoothGatt = null
        writeCharacteristic = null
        notifyCharacteristic = null
        responseBuffer.clear()
        AppStore.reset()
    }
}
