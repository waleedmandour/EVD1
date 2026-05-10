package com.evconnect.byd.data.store

import com.evconnect.byd.data.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.Date
import java.util.concurrent.CopyOnWriteArrayList

object AppStore {
    // Connection state
    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _connectionMode = MutableStateFlow<ConnectionMode?>(null)
    val connectionMode: StateFlow<ConnectionMode?> = _connectionMode.asStateFlow()

    // Vehicle data
    private val _vehicleData = MutableStateFlow(VehicleData())
    val vehicleData: StateFlow<VehicleData> = _vehicleData.asStateFlow()

    // Charging data
    private val _chargingData = MutableStateFlow(ChargingData())
    val chargingData: StateFlow<ChargingData> = _chargingData.asStateFlow()

    // Histories
    private val _batteryHistory = MutableStateFlow<List<BatteryHistoryEntry>>(emptyList())
    val batteryHistory: StateFlow<List<BatteryHistoryEntry>> = _batteryHistory.asStateFlow()

    private val _speedHistory = MutableStateFlow<List<Float>>(emptyList())
    val speedHistory: StateFlow<List<Float>> = _speedHistory.asStateFlow()

    private val _powerHistory = MutableStateFlow<List<Float>>(emptyList())
    val powerHistory: StateFlow<List<Float>> = _powerHistory.asStateFlow()

    // Diagnostics
    private val _dtcs = MutableStateFlow<List<DiagnosticTroubleCode>>(emptyList())
    val dtcs: StateFlow<List<DiagnosticTroubleCode>> = _dtcs.asStateFlow()

    private val _monitorTests = MutableStateFlow<List<MonitorTest>>(emptyList())
    val monitorTests: StateFlow<List<MonitorTest>> = _monitorTests.asStateFlow()

    // Trip
    private val _tripData = MutableStateFlow(TripData())
    val tripData: StateFlow<TripData> = _tripData.asStateFlow()

    // Device info
    private val _deviceInfo = MutableStateFlow(DeviceInfo())
    val deviceInfo: StateFlow<DeviceInfo> = _deviceInfo.asStateFlow()

    // Eco score
    private val _ecoScore = MutableStateFlow(EcoScore())
    val ecoScore: StateFlow<EcoScore> = _ecoScore.asStateFlow()

    // Session logger
    private val _sessionLog = MutableStateFlow<List<SessionLogEntry>>(emptyList())
    val sessionLog: StateFlow<List<SessionLogEntry>> = _sessionLog.asStateFlow()
    private val _isLogging = MutableStateFlow(false)
    val isLogging: StateFlow<Boolean> = _isLogging.asStateFlow()

    // Smart alerts
    private val _alerts = MutableStateFlow<List<SmartAlert>>(emptyList())
    val alerts: StateFlow<List<SmartAlert>> = _alerts.asStateFlow()

    // Response time history for device view
    private val _responseTimeHistory = MutableStateFlow<List<Float>>(emptyList())
    val responseTimeHistory: StateFlow<List<Float>> = _responseTimeHistory.asStateFlow()

    // OBD command callback
    private val _obdCommandCallback = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val obdCommandCallback: SharedFlow<String> = _obdCommandCallback

    // Connection callbacks
    private val _bleCommandCallback = MutableSharedFlow<(String) -> Unit>(extraBufferCapacity = 1)
    val bleCommandCallback: SharedFlow<(String) -> Unit> = _bleCommandCallback

    // --- Actions ---

    fun setConnectionStatus(status: ConnectionStatus) { _connectionStatus.value = status }

    fun setConnectionMode(mode: ConnectionMode?) { _connectionMode.value = mode }

    fun updateVehicleData(update: (VehicleData) -> VehicleData) {
        _vehicleData.value = update(_vehicleData.value)
    }

    fun updateChargingData(update: (ChargingData) -> ChargingData) {
        _chargingData.value = update(_chargingData.value)
    }

    fun setChargingType(type: ChargingType) {
        _chargingData.value = _chargingData.value.copy(type = type, isActive = type != ChargingType.OFF)
    }

    fun addBatteryHistory(entry: BatteryHistoryEntry) {
        val list = _batteryHistory.value.toMutableList()
        list.add(entry)
        if (list.size > 120) list.removeAt(0)
        _batteryHistory.value = list
    }

    fun addSpeedHistory(value: Float) {
        val list = _speedHistory.value.toMutableList()
        list.add(value)
        if (list.size > 60) list.removeAt(0)
        _speedHistory.value = list
    }

    fun addPowerHistory(value: Float) {
        val list = _powerHistory.value.toMutableList()
        list.add(value)
        if (list.size > 60) list.removeAt(0)
        _powerHistory.value = list
    }

    fun setDTCs(codes: List<DiagnosticTroubleCode>) { _dtcs.value = codes }

    fun clearDTCs() { _dtcs.value = emptyList() }

    fun setMonitorTests(tests: List<MonitorTest>) { _monitorTests.value = tests }

    fun updateTripData(update: (TripData) -> TripData) {
        _tripData.value = update(_tripData.value)
    }

    fun resetTrip() { _tripData.value = TripData() }

    fun setDeviceInfo(update: (DeviceInfo) -> DeviceInfo) {
        _deviceInfo.value = update(_deviceInfo.value)
    }

    fun updateEcoScore(update: (EcoScore) -> EcoScore) {
        _ecoScore.value = update(_ecoScore.value)
    }

    fun addSessionLog(entry: SessionLogEntry) {
        val list = _sessionLog.value.toMutableList()
        list.add(entry)
        if (list.size > 10000) list.removeAt(0)
        _sessionLog.value = list
    }

    fun clearSessionLog() { _sessionLog.value = emptyList() }

    fun setIsLogging(logging: Boolean) { _isLogging.value = logging }

    fun addAlert(alert: SmartAlert) {
        val list = _alerts.value.toMutableList()
        list.add(0, alert)
        if (list.size > 50) list.removeAt(list.size - 1)
        _alerts.value = list
    }

    fun clearAlerts() { _alerts.value = emptyList() }

    fun addResponseTime(ms: Float) {
        val list = _responseTimeHistory.value.toMutableList()
        list.add(ms)
        if (list.size > 30) list.removeAt(0)
        _responseTimeHistory.value = list
    }

    fun sendOBDCommand(cmd: String) {
        _obdCommandCallback.tryEmit(cmd)
    }

    fun setBleCommandCallback(callback: (String) -> Unit) {
        _bleCommandCallback.tryEmit(callback)
    }

    // --- OBD Response Parser ---
    fun processOBDResponse(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false

        // Parse "41 XX YY..." format
        if (trimmed.startsWith("41")) {
            val pid = trimmed.substring(2, 4).uppercase()
            val dataBytes = trimmed.substring(4).trim().split(" ").filter { it.isNotEmpty() }

            val vehicleData = _vehicleData.value
            var updated = vehicleData

            when (pid) {
                "0D" -> { // Speed
                    if (dataBytes.isNotEmpty()) {
                        val speed = dataBytes[0].toIntOrNull() ?: 0
                        updated = updated.copy(speed = speed.toFloat())
                    }
                }
                "0C" -> { // RPM
                    if (dataBytes.size >= 2) {
                        val a = dataBytes[0].toIntOrNull() ?: 0
                        val b = dataBytes[1].toIntOrNull() ?: 0
                        updated = updated.copy(rpm = ((a * 256 + b) / 4).toFloat())
                    }
                }
                "05" -> { // Coolant/Motor Temp
                    if (dataBytes.isNotEmpty()) {
                        val temp = (dataBytes[0].toIntOrNull() ?: 40) - 40
                        updated = updated.copy(motorTemp = temp.toFloat())
                    }
                }
                "0F" -> { // Intake Air Temp (use as ambient)
                    if (dataBytes.isNotEmpty()) {
                        val temp = (dataBytes[0].toIntOrNull() ?: 40) - 40
                        updated = updated.copy(ambientTemp = temp.toFloat())
                    }
                }
                "42" -> { // Control Module Voltage
                    if (dataBytes.size >= 2) {
                        val a = dataBytes[0].toIntOrNull() ?: 0
                        val b = dataBytes[1].toIntOrNull() ?: 0
                        updated = updated.copy(batteryVoltage = ((a * 256 + b) / 1000).toFloat())
                    }
                }
                "04" -> { // Engine Load -> Power estimate
                    if (dataBytes.isNotEmpty()) {
                        val load = dataBytes[0].toIntOrNull() ?: 0
                        val power = (load / 255f) * 150f * 0.7f
                        updated = updated.copy(batteryPower = power)
                    }
                }
                "61" -> { // Driver Demand Torque
                    if (dataBytes.isNotEmpty()) {
                        val val_ = (dataBytes[0].toIntOrNull() ?: 125) - 125
                        updated = updated.copy(regenBraking = val_ < -5)
                    }
                }
                "46" -> { // Ambient Air Temp
                    if (dataBytes.isNotEmpty()) {
                        val temp = (dataBytes[0].toIntOrNull() ?: 40) - 40
                        updated = updated.copy(ambientTemp = temp.toFloat())
                    }
                }
            }

            if (updated != vehicleData) {
                _vehicleData.value = updated
                return true
            }
        }

        // Parse voltage responses "12.8V"
        if (trimmed.endsWith("V") && trimmed.removeSuffix("V").toFloatOrNull() != null) {
            val v = trimmed.removeSuffix("V").toFloatOrNull() ?: 0f
            setDeviceInfo { it.copy(adapterVoltage = v) }
            return true
        }

        // Parse protocol "ISO 15765-4 CAN"
        if (trimmed.contains("ISO") || trimmed.contains("CAN")) {
            setDeviceInfo { it.copy(protocol = trimmed) }
            return true
        }

        // Parse ELM version
        if (trimmed.startsWith("ELM") || trimmed.startsWith("v1") || trimmed.startsWith("v2")) {
            setDeviceInfo { it.copy(firmwareVersion = trimmed) }
            return true
        }

        return false
    }

    fun reset() {
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
        _connectionMode.value = null
        _vehicleData.value = VehicleData()
        _chargingData.value = ChargingData()
        _batteryHistory.value = emptyList()
        _speedHistory.value = emptyList()
        _powerHistory.value = emptyList()
        _dtcs.value = emptyList()
        _monitorTests.value = emptyList()
        _deviceInfo.value = DeviceInfo()
        _alerts.value = emptyList()
        _responseTimeHistory.value = emptyList()
    }
}
