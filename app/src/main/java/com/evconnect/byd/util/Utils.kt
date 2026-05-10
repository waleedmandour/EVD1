package com.evconnect.byd.util

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Utils {

    fun formatSpeed(speed: Float): String = "${speed.roundToInt()}"
    fun formatSOC(soc: Float): String = "${soc.roundToInt()}%"
    fun formatPower(power: Float): String = "${String.format(Locale.US, "%.1f", power)} kW"
    fun formatVoltage(voltage: Float): String = "${String.format(Locale.US, "%.1f", voltage)} V"
    fun formatCurrent(current: Float): String = "${String.format(Locale.US, "%.1f", current)} A"
    fun formatTemp(temp: Float): String = "${temp.roundToInt()}°C"
    fun formatRange(range: Float): String = "${range.roundToInt()} km"
    fun formatRPM(rpm: Float): String = "${rpm.roundToInt()}"
    fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%dh %02dm".format(h, m) else "%dm %02ds".format(m, s)
    }
    fun formatTimeRemaining(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "%dh %02dm".format(h, m) else "%dm".format(m)
    }
    fun formatEnergy(kwh: Float): String = "${String.format(Locale.US, "%.2f", kwh)} kWh"
    fun formatEfficiency(whKm: Float): String = "${whKm.roundToInt()} Wh/km"
    fun formatCost(kwh: Float): Pair<String, String> {
        val omr = String.format(Locale.US, "%.3f", kwh * 0.050)
        val usd = String.format(Locale.US, "%.2f", kwh * 0.13)
        return "OMR $omr" to "USD $usd"
    }
    fun formatDateTime(timestamp: Long): String {
        return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp))
    }

    fun getSOHColor(soh: Float): Int = when {
        soh >= 80 -> android.graphics.Color.parseColor("#34D399") // emerald
        soh >= 60 -> android.graphics.Color.parseColor("#FBBF24") // amber
        else -> android.graphics.Color.parseColor("#F87171") // red
    }

    fun getPowerColor(power: Float): Int = when {
        power > 60 -> android.graphics.Color.parseColor("#F87171") // red
        power > 30 -> android.graphics.Color.parseColor("#FBBF24") // amber
        power < -20 -> android.graphics.Color.parseColor("#8B5CF6") // violet (regen)
        power < 0 -> android.graphics.Color.parseColor("#34D399") // emerald (light regen)
        else -> android.graphics.Color.parseColor("#22D3EE") // cyan
    }

    fun getSOCEmeraldColor(soc: Float): Int = when {
        soc >= 40 -> android.graphics.Color.parseColor("#34D399")
        soc >= 20 -> android.graphics.Color.parseColor("#FBBF24")
        else -> android.graphics.Color.parseColor("#F87171")
    }

    fun exportSessionLogToCsv(context: Context, log: List<com.evconnect.byd.data.model.SessionLogEntry>): File? {
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(downloadsDir, "evd_session_$timestamp.csv")

            FileWriter(file).use { writer ->
                writer.append("Time,Speed,RPM,SOC,Voltage,Current,Power,BatteryTemp,MotorTemp,AmbientTemp,Regen\n")
                for (entry in log) {
                    writer.append("${formatDateTime(entry.time)},${entry.speed},${entry.rpm},${entry.soc},${entry.voltage},${entry.current},${entry.power},${entry.batteryTemp},${entry.motorTemp},${entry.ambientTemp},${entry.regenBraking}\n")
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun clamp(value: Float, min: Float, max: Float): Float = value.coerceIn(min, max)
}
