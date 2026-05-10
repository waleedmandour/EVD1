package com.evconnect.byd.data.model

import java.util.Date

enum class ConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }
enum class ConnectionMode(val label: String) { BLUETOOTH("BT"), WIFI("WiFi"), DEMO("DEMO") }
enum class ChargingType(val label: String) { OFF("Off"), AC_L1("AC L1 1.8kW"), AC_L2("AC L2 7.2kW"), DC_FAST("DC Fast 60kW") }
enum class DtcStatus { CONFIRMED, PENDING, PERMANENT }

data class VehicleData(
    var speed: Float = 0f,           // km/h
    var rpm: Float = 0f,             // Motor RPM
    var batterySOC: Float = 0f,      // % (0-100)
    var batteryVoltage: Float = 0f,  // V (pack voltage)
    var batteryCurrent: Float = 0f,  // A
    var batteryPower: Float = 0f,    // kW (negative = regen)
    var batteryTemp: Float = 25f,    // °C
    var motorTemp: Float = 25f,      // °C
    var cabinTemp: Float = 25f,      // °C
    var ambientTemp: Float = 30f,    // °C
    var estimatedRange: Float = 0f,  // km
    var odometer: Float = 0f,        // km
    var isCharging: Boolean = false,
    var chargingPower: Float = 0f,   // kW
    var hvacActive: Boolean = false,
    var regenBraking: Boolean = false,
    var driveMode: String = "PARK"   // ECO/NORMAL/SPORT/PARK
)

data class DiagnosticTroubleCode(
    val code: String,
    val description: String,
    val status: DtcStatus = DtcStatus.CONFIRMED,
    val milOn: Boolean = false
)

data class TripData(
    var distance: Float = 0f,          // km
    var avgSpeed: Float = 0f,          // km/h
    var maxSpeed: Float = 0f,          // km/h
    var avgConsumption: Float = 0f,    // Wh/km
    var totalConsumption: Float = 0f,  // kWh
    var regenEnergy: Float = 0f,       // kWh
    var duration: Long = 0L,           // seconds
    var startedAt: Date? = null
)

data class BatteryHistoryEntry(
    val time: Long = System.currentTimeMillis(),
    val soc: Float,
    val voltage: Float,
    val temp: Float
)

data class ChargingData(
    var isActive: Boolean = false,
    var type: ChargingType = ChargingType.OFF,
    var power: Float = 0f,             // kW
    var voltage: Float = 0f,           // V
    var current: Float = 0f,           // A
    var startedSOC: Float = 0f,
    var energyAdded: Float = 0f,       // kWh
    var elapsedSeconds: Long = 0L,
    var estimatedMinutesLeft: Int = 0,
    var chargeEfficiency: Float = 0f,  // 0-100%
    var batteryTemp: Float = 25f,
    var cabinPreconditioning: Boolean = false,
    var cellMaxVoltage: Float = 0f,    // V
    var cellMinVoltage: Float = 0f,    // V
    var cellDelta: Float = 0f,         // mV
    var chargerName: String = "",
    var connectorType: String = ""     // CCS2/Type 2/GB/T
)

data class DeviceInfo(
    var adapterType: String = "",
    var firmwareVersion: String = "",
    var protocol: String = "",
    var voltage: String = "",
    var adapterVoltage: Float = 0f,
    var supportedPIDs: List<Int> = emptyList(),
    var vin: String = "",
    var connectionType: String = "",
    var wifiIp: String = "",
    var wifiPort: Int = 35000,
    var lastPing: Long = 0L,
    var signalStrength: Int = 0,
    var responseTime: Int = 0,         // ms
    var chipset: String = "",
    var bleVersion: String = "",
    var deviceId: String = ""
)

data class EcoScore(
    var overall: Int = 0,
    var acceleration: Int = 0,
    var braking: Int = 0,
    var speed: Int = 0,
    var efficiency: Int = 0,
    var history: List<Int> = emptyList()
)

data class SessionLogEntry(
    val time: Long = System.currentTimeMillis(),
    val speed: Float = 0f,
    val rpm: Float = 0f,
    val soc: Float = 0f,
    val voltage: Float = 0f,
    val current: Float = 0f,
    val power: Float = 0f,
    val batteryTemp: Float = 0f,
    val motorTemp: Float = 0f,
    val ambientTemp: Float = 0f,
    val regenBraking: Boolean = false
)

data class SmartAlert(
    val id: String,
    val type: AlertType,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class AlertType { DANGER, WARNING, INFO, SUCCESS }

data class MonitorTest(
    val name: String,
    val status: MonitorStatus
)

enum class MonitorStatus { PASS, FAIL, N_A }

data class ChargingHistoryPoint(
    val time: Long = System.currentTimeMillis(),
    val soc: Float,
    val power: Float,
    val voltage: Float,
    val temp: Float
)

data class OBDCommand(
    val mode: Int,
    val pid: Int,
    val description: String,
    val unit: String,
    val min: Float,
    val max: Float,
    val bytes: Int,
    val decode: (ByteArray) -> Float
)
