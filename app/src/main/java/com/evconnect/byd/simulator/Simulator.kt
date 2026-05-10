package com.evconnect.byd.simulator

import com.evconnect.byd.data.model.*
import com.evconnect.byd.data.store.AppStore
import kotlinx.coroutines.*
import kotlin.math.abs
import kotlin.random.Random

class Simulator {
    companion object {
        private const val BATTERY_CAPACITY = 60.48f // kWh
        private const val MOTOR_POWER = 150f // kW
        private const val TICK_MS = 100L
        private const val HISTORY_TICKS = 5
        private const val CHARGE_HISTORY_TICKS = 10
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var drivingJob: Job? = null
    private var chargingJob: Job? = null

    // Driving state
    private var phase = "stationary"
    private var targetSpeed = 0f
    private var ecoAccel = 75
    private var ecoBrake = 75
    private var ecoSpeed = 75
    private var ecoEfficiency = 75

    fun startDriving() {
        stopAll()
        phase = "stationary"
        targetSpeed = 0f
        ecoAccel = 75
        ecoBrake = 75
        ecoSpeed = 75
        ecoEfficiency = 75

        // Set initial vehicle data
        AppStore.updateVehicleData {
            it.copy(
                batterySOC = Random.nextInt(40, 90).toFloat(),
                batteryTemp = 25f + Random.nextFloat() * 5f,
                motorTemp = 25f + Random.nextFloat() * 3f,
                cabinTemp = 22f + Random.nextFloat() * 4f,
                ambientTemp = 28f + Random.nextFloat() * 7f,
                driveMode = "ECO"
            )
        }

        // Set demo DTCs
        AppStore.setDTCs(listOf(
            DiagnosticTroubleCode("P0A80", "Drive Motor Inverter Performance", DtcStatus.CONFIRMED, true),
            DiagnosticTroubleCode("P0C00", "Drive Motor Phase U Current Circuit/Open", DtcStatus.PENDING, false)
        ))

        // Set monitor tests
        AppStore.setMonitorTests(listOf(
            MonitorTest("Catalyst", MonitorStatus.PASS),
            MonitorTest("Heated Catalyst", MonitorStatus.PASS),
            MonitorTest("EVAP System", MonitorStatus.PASS),
            MonitorTest("Secondary Air", MonitorStatus.N_A),
            MonitorTest("O2 Sensor", MonitorStatus.PASS),
            MonitorTest("O2 Heater", MonitorStatus.PASS),
            MonitorTest("EGR System", MonitorStatus.N_A),
            MonitorTest("Fuel System", MonitorStatus.PASS)
        ))

        AppStore.setDeviceInfo {
            it.copy(
                adapterType = "Demo Simulator",
                firmwareVersion = "v1.0.0",
                protocol = "ISO 15765-4 CAN (11 bit, 500 kbaud)",
                vin = "LGXC76D16N0000001",
                chipset = "Simulated"
            )
        }

        var tickCount = 0
        drivingJob = scope.launch {
            while (isActive) {
                tickCount++
                tickDriving()
                if (tickCount % HISTORY_TICKS == 0) {
                    updateDrivingHistories()
                }
                updateEcoScore()
                delay(TICK_MS)
            }
        }
    }

    private fun tickDriving() {
        val vd = AppStore.vehicleData.value

        // Phase transition
        val roll = Random.nextFloat()
        when (phase) {
            "stationary" -> {
                targetSpeed = 0f
                if (roll < 0.03) { phase = "accelerating"; targetSpeed = 40f + Random.nextFloat() * 80f }
                else if (roll < 0.05) { phase = "city_driving"; targetSpeed = 30f + Random.nextFloat() * 40f }
            }
            "accelerating" -> {
                if (roll < 0.05) phase = "cruising"
                else if (roll < 0.07) phase = "decelerating"
            }
            "cruising" -> {
                if (roll < 0.04) phase = "decelerating"
                else if (roll < 0.06) { phase = "accelerating"; targetSpeed = vd.speed + 20f + Random.nextFloat() * 40f }
            }
            "decelerating" -> {
                if (roll < 0.08) { phase = "regen_braking"; targetSpeed = 5f + Random.nextFloat() * 15f }
                else if (roll < 0.1) phase = "stationary"
            }
            "regen_braking" -> {
                if (roll < 0.1) phase = "stationary"
                else if (roll < 0.15) { phase = "accelerating"; targetSpeed = 30f + Random.nextFloat() * 60f }
            }
            "city_driving" -> {
                if (roll < 0.06) phase = "decelerating"
                else if (roll < 0.08) phase = "accelerating"
                else if (roll < 0.1) { phase = "stationary" }
                else targetSpeed = 25f + Random.nextFloat() * 35f
            }
        }

        // Speed smoothing
        val speedLerp = when (phase) {
            "accelerating" -> 0.04f
            "decelerating" -> 0.06f
            "regen_braking" -> 0.08f
            else -> 0.02f
        }
        val newSpeed = lerp(vd.speed, targetSpeed, speedLerp).coerceIn(0f, 180f)

        // Power model
        var power = 2f + newSpeed * 0.15f + newSpeed * newSpeed * 0.002f
        if (phase == "regen_braking") {
            power = -(10f + newSpeed * 0.3f)
        } else if (phase == "decelerating" && newSpeed > 10f) {
            power = -(2f + newSpeed * 0.05f)
        }
        power = power.coerceIn(-40f, 120f)

        // SOC
        val energyDelta = power * (TICK_MS / 3600000f) // kWh per tick
        val socDelta = (energyDelta / BATTERY_CAPACITY) * 100f
        val newSOC = (vd.batterySOC - socDelta).coerceIn(5f, 100f)

        // Voltage
        val loadDrop = abs(power) * 0.1f
        val noise = (Random.nextFloat() - 0.5f) * 4f
        val newVoltage = (340f + (newSOC / 100f) * 65f - loadDrop + noise).coerceIn(300f, 420f)

        // Current
        val newCurrent = if (newVoltage > 0) (power * 1000f) / newVoltage else 0f

        // RPM (simplified: proportional to speed)
        val newRPM = (newSpeed * 50f + Random.nextFloat() * 20f).coerceIn(0f, 12000f)

        // Temperature
        val motorHeat = newSpeed / 180f * 2f
        val batteryHeat = abs(power) / 120f * 1.5f
        val newMotorTemp = lerp(vd.motorTemp, 35f + motorHeat, 0.005f).coerceIn(20f, 95f)
        val newBatteryTemp = lerp(vd.batteryTemp, 28f + batteryHeat, 0.003f).coerceIn(18f, 48f)

        // Range
        val newRange = (newSOC / 100f * BATTERY_CAPACITY * 1000f) / 16f

        // Drive mode
        val driveMode = when {
            newSpeed < 1f -> "PARK"
            power < -5f -> "REGEN"
            power > 50f -> "SPORT"
            Random.nextFloat() < 0.01f -> if (Random.nextFloat() < 0.5f) "ECO" else "NORMAL"
            else -> vd.driveMode
        }

        // HVAC
        val hvacActive = newSOC > 20f && Random.nextFloat() < 0.7f

        AppStore.updateVehicleData {
            it.copy(
                speed = newSpeed,
                rpm = newRPM,
                batterySOC = newSOC,
                batteryVoltage = newVoltage,
                batteryCurrent = newCurrent,
                batteryPower = power,
                batteryTemp = newBatteryTemp,
                motorTemp = newMotorTemp,
                estimatedRange = newRange,
                isCharging = false,
                regenBraking = power < 0,
                driveMode = driveMode,
                hvacActive = hvacActive
            )
        }
    }

    private fun updateDrivingHistories() {
        val vd = AppStore.vehicleData.value
        AppStore.addBatteryHistory(BatteryHistoryEntry(soc = vd.batterySOC, voltage = vd.batteryVoltage, temp = vd.batteryTemp))
        AppStore.addSpeedHistory(vd.speed)
        AppStore.addPowerHistory(vd.batteryPower)
    }

    private fun updateEcoScore() {
        val vd = AppStore.vehicleData.value

        // Update eco scores based on driving behavior
        when (phase) {
            "accelerating" -> ecoAccel = (ecoAccel - Random.nextInt(0, 2)).coerceIn(20, 98)
            "regen_braking" -> ecoBrake = (ecoBrake + Random.nextInt(0, 2)).coerceIn(20, 98)
            "cruising" -> ecoSpeed = (ecoSpeed + Random.nextInt(0, 1)).coerceIn(20, 98)
        }
        if (vd.batteryPower < 0) ecoEfficiency = (ecoEfficiency + Random.nextInt(0, 1)).coerceIn(20, 98)
        else ecoEfficiency = (ecoEfficiency - Random.nextInt(0, 1)).coerceIn(20, 98)

        val overall = (ecoAccel * 30 + ecoBrake * 25 + ecoSpeed * 25 + ecoEfficiency * 20) / 100

        AppStore.updateEcoScore { eco ->
            val history = eco.history.toMutableList()
            history.add(overall)
            if (history.size > 60) history.removeAt(0)
            eco.copy(
                overall = overall,
                acceleration = ecoAccel,
                braking = ecoBrake,
                speed = ecoSpeed,
                efficiency = ecoEfficiency,
                history = history
            )
        }
    }

    fun startCharging(type: ChargingType) {
        stopAll()

        val maxPower = when (type) {
            ChargingType.DC_FAST -> 60f
            ChargingType.AC_L2 -> 7.2f
            ChargingType.AC_L1 -> 1.8f
            ChargingType.OFF -> return
        }
        val taperSOC = when (type) {
            ChargingType.DC_FAST -> 78f
            ChargingType.AC_L2 -> 92f
            ChargingType.AC_L1 -> 95f
            ChargingType.OFF -> 100f
        }
        val connectorType = when (type) {
            ChargingType.DC_FAST -> "CCS2"
            ChargingType.AC_L2 -> "Type 2"
            ChargingType.AC_L1 -> "GB/T"
            ChargingType.OFF -> ""
        }

        val startSOC = Random.nextInt(15, 55).toFloat()
        AppStore.updateVehicleData { it.copy(batterySOC = startSOC, batteryTemp = 25f, driveMode = "PARK", speed = 0f, rpm = 0f, batteryPower = 0f) }
        AppStore.updateChargingData {
            it.copy(
                isActive = true, type = type, startedSOC = startSOC, connectorType = connectorType,
                chargerName = when(type) { ChargingType.DC_FAST -> "DC Fast Charger"; ChargingType.AC_L2 -> "AC Level 2 Charger"; else -> "AC Level 1 Charger" }
            )
        }

        var elapsed = 0L
        var tickCount = 0

        chargingJob = scope.launch {
            while (isActive) {
                tickCount++
                elapsed += 100

                val vd = AppStore.vehicleData.value
                val cd = AppStore.chargingData.value

                // Charging power
                val power = if (vd.batterySOC >= taperSOC) {
                    maxPower * Math.exp(-0.05 * (vd.batterySOC - taperSOC)).toFloat()
                } else {
                    maxPower * (0.85f + Random.nextFloat() * 0.15f)
                }.coerceIn(0f, maxPower)

                val voltage = (340f + (vd.batterySOC / 100f) * 65f + Random.nextFloat() * 5f).coerceIn(300f, 420f)
                val current = if (voltage > 0) (power * 1000f) / voltage else 0f

                val energyDelta = power * (100 / 3600000f)
                val socDelta = (energyDelta / BATTERY_CAPACITY) * 100f
                val newSOC = (vd.batterySOC + socDelta).coerceIn(0f, 100f)

                val energyAdded = cd.energyAdded + energyDelta

                // Cell voltages
                val baseCellV = 3.2f + (newSOC / 100f) * 0.45f
                val cellMax = baseCellV + Random.nextFloat() * 0.008f
                val cellMin = baseCellV - Random.nextFloat() * 0.008f
                val cellDelta = (cellMax - cellMin) * 1000f

                // Temperature
                val targetTemp = 30f + (power / maxPower) * 8f
                val newBatteryTemp = lerp(vd.batteryTemp, targetTemp, 0.005f).coerceIn(20f, 45f)

                // Efficiency
                val efficiency = (90f + Random.nextFloat() * 8f).coerceIn(85f, 99f)

                // Time remaining
                val remainingSOC = 100f - newSOC
                val estimatedMin = if (power > 0) ((remainingSOC / 100f * BATTERY_CAPACITY) / power * 60f).toInt() else 0

                AppStore.updateVehicleData {
                    it.copy(batterySOC = newSOC, batteryVoltage = voltage, isCharging = true, chargingPower = power, batteryTemp = newBatteryTemp)
                }
                AppStore.updateChargingData {
                    it.copy(power = power, voltage = voltage, current = current, energyAdded = energyAdded, elapsedSeconds = elapsed / 1000, estimatedMinutesLeft = estimatedMin, chargeEfficiency = efficiency, batteryTemp = newBatteryTemp, cellMaxVoltage = cellMax, cellMinVoltage = cellMin, cellDelta = cellDelta)
                }

                // Stop at 100%
                if (newSOC >= 100f) {
                    AppStore.updateVehicleData { it.copy(isCharging = false) }
                    AppStore.updateChargingData { it.copy(isActive = false, type = ChargingType.OFF) }
                    break
                }

                // History
                if (tickCount % CHARGE_HISTORY_TICKS == 0) {
                    AppStore.addBatteryHistory(BatteryHistoryEntry(soc = newSOC, voltage = voltage, temp = newBatteryTemp))
                    AppStore.addSpeedHistory(0f)
                    AppStore.addPowerHistory(power)
                }

                delay(TICK_MS)
            }
        }
    }

    fun stopAll() {
        drivingJob?.cancel()
        chargingJob?.cancel()
        drivingJob = null
        chargingJob = null
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
