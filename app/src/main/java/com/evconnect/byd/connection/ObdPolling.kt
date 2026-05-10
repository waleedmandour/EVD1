package com.evconnect.byd.connection

import com.evconnect.byd.data.model.*
import kotlin.math.abs
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.util.Utils
import kotlinx.coroutines.*
import java.util.Date

class ObdPolling(
    private val sendCommand: (String) -> Unit,
    private val isBLE: Boolean = false
) {
    companion object {
        // Fast PIDs (polled 3x per cycle)
        private val FAST_PIDS = listOf("010D", "010C", "0142", "0104")
        // Slow PIDs (polled 1x per cycle)
        private val SLOW_PIDS = listOf("0105", "010F", "0146", "0161", "0111")

        private const val BLE_INTERVAL = 250L
        private const val WIFI_INTERVAL = 300L
        private const val MAX_ERRORS = 10
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var pollingJob: Job? = null
    private var consecutiveErrors = 0
    private var tickCount = 0
    private var tripStartTime: Date? = null

    fun start() {
        stop()
        consecutiveErrors = 0
        tickCount = 0
        tripStartTime = Date()
        AppStore.updateTripData { it.copy(startedAt = tripStartTime) }

        val interval = if (isBLE) BLE_INTERVAL else WIFI_INTERVAL

        pollingJob = scope.launch {
            while (isActive) {
                // Build command sequence: 3x fast + 1 slow interleaved
                val slowIdx = tickCount % SLOW_PIDS.size
                val commands = mutableListOf<String>()
                for (i in 0 until 3) {
                    commands.add(FAST_PIDS[i % FAST_PIDS.size])
                }
                commands.add(SLOW_PIDS[slowIdx])

                for (cmd in commands) {
                    if (!isActive) break
                    sendCommand(cmd)
                    delay(interval)
                }

                tickCount++

                // Update histories every 5 ticks
                if (tickCount % 5 == 0) {
                    updateHistories()
                }

                // Update trip data
                updateTripData()
            }
        }
    }

    fun stop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun updateHistories() {
        val vd = AppStore.vehicleData.value

        AppStore.addBatteryHistory(
            BatteryHistoryEntry(
                soc = vd.batterySOC,
                voltage = vd.batteryVoltage,
                temp = vd.batteryTemp
            )
        )
        AppStore.addSpeedHistory(vd.speed)
        AppStore.addPowerHistory(vd.batteryPower)

        // Log if recording
        if (AppStore.isLogging.value) {
            AppStore.addSessionLog(
                SessionLogEntry(
                    speed = vd.speed,
                    rpm = vd.rpm,
                    soc = vd.batterySOC,
                    voltage = vd.batteryVoltage,
                    current = vd.batteryCurrent,
                    power = vd.batteryPower,
                    batteryTemp = vd.batteryTemp,
                    motorTemp = vd.motorTemp,
                    ambientTemp = vd.ambientTemp,
                    regenBraking = vd.regenBraking
                )
            )
        }
    }

    private fun updateTripData() {
        val vd = AppStore.vehicleData.value
        val startTime = tripStartTime ?: return
        val duration = ((System.currentTimeMillis() - startTime.time) / 1000).coerceAtLeast(0)

        AppStore.updateTripData { trip ->
            val currentDistance = trip.distance + (vd.speed / 3600f) * (if (isBLE) 0.75f else 0.9f)
            val newDuration = duration.toLong()

            // Calculate averages
            val avgSpeed = if (newDuration > 0) (currentDistance / (newDuration / 3600f)) else 0f
            val totalConsumption = (currentDistance * 16f) / 1000f // ~16 Wh/km average
            val avgConsumption = if (currentDistance > 0) (totalConsumption * 1000f / currentDistance) else 0f

            trip.copy(
                distance = currentDistance,
                avgSpeed = avgSpeed,
                maxSpeed = maxOf(trip.maxSpeed, vd.speed),
                avgConsumption = avgConsumption,
                totalConsumption = totalConsumption,
                duration = newDuration,
                regenEnergy = if (vd.batteryPower < 0) trip.regenEnergy + abs(vd.batteryPower) * (if (isBLE) 0.000208f else 0.000250f) else trip.regenEnergy
            )
        }
    }

    fun incrementError() {
        consecutiveErrors++
        if (consecutiveErrors >= MAX_ERRORS) {
            stop()
            AppStore.setConnectionStatus(ConnectionStatus.ERROR)
        }
    }

    fun resetErrors() {
        consecutiveErrors = 0
    }
}
