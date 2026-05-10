package com.evconnect.byd.ui.dashboard

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.model.AlertType
import com.evconnect.byd.data.model.SmartAlert
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.ui.views.GaugeCircleView
import com.evconnect.byd.ui.views.SpeedGaugeView
import com.evconnect.byd.util.Utils
import com.evconnect.byd.ui.views.SparkLineChart
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private lateinit var speedGauge: SpeedGaugeView
    private lateinit var socGauge: GaugeCircleView
    private lateinit var powerGauge: GaugeCircleView
    private lateinit var badgeDriveMode: TextView
    private lateinit var badgeRegen: TextView
    private lateinit var badgeHvac: TextView
    private lateinit var statRange: TextView
    private lateinit var statRpm: TextView
    private lateinit var statVoltage: TextView
    private lateinit var chartSpeed: SparkLineChart
    private lateinit var chartPower: SparkLineChart
    private lateinit var alertsCard: CardView
    private lateinit var alertsContainer: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_dashboard, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        speedGauge = view.findViewById(R.id.speed_gauge)
        socGauge = view.findViewById(R.id.soc_gauge)
        powerGauge = view.findViewById(R.id.power_gauge)
        badgeDriveMode = view.findViewById(R.id.badge_drive_mode)
        badgeRegen = view.findViewById(R.id.badge_regen)
        badgeHvac = view.findViewById(R.id.badge_hvac)
        statRange = view.findViewById(R.id.stat_range)
        statRpm = view.findViewById(R.id.stat_rpm)
        statVoltage = view.findViewById(R.id.stat_voltage)
        chartSpeed = view.findViewById(R.id.chart_speed)
        chartPower = view.findViewById(R.id.chart_power)
        alertsCard = view.findViewById(R.id.alerts_card)
        alertsContainer = view.findViewById(R.id.alerts_container)

        chartSpeed.setColor(Color.parseColor("#34D399"))
        chartPower.setColor(Color.parseColor("#8B5CF6"))
        chartPower.setRange(-40f, 60f)
        chartPower.setShowZeroLine(true)

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    AppStore.vehicleData.collect { vd ->
                        speedGauge.setSpeed(vd.speed)
                        socGauge.setValue(
                            vd.batterySOC,
                            unit = "%",
                            color = Utils.getSOCEmeraldColor(vd.batterySOC)
                        )
                        powerGauge.setValue(
                            kotlin.math.abs(vd.batteryPower),
                            unit = "kW",
                            color = Utils.getPowerColor(vd.batteryPower)
                        )

                        badgeDriveMode.text = vd.driveMode
                        badgeRegen.visibility =
                            if (vd.regenBraking) View.VISIBLE else View.GONE
                        badgeHvac.visibility =
                            if (vd.hvacActive) View.VISIBLE else View.GONE

                        statRange.text = "${vd.estimatedRange.toInt()} km"
                        statRpm.text = "${vd.rpm.toInt()}"
                        statVoltage.text = "${String.format("%.1f", vd.batteryVoltage)}V"

                        // Temperature bars
                        updateTempBar(
                            requireView(),
                            R.id.temp_motor_bar,
                            R.id.temp_motor_value,
                            vd.motorTemp,
                            100f,
                            75f,
                            90f
                        )
                        updateTempBar(
                            requireView(),
                            R.id.temp_battery_bar,
                            R.id.temp_battery_value,
                            vd.batteryTemp,
                            55f,
                            42f,
                            48f
                        )
                        updateTempBar(
                            requireView(),
                            R.id.temp_cabin_bar,
                            R.id.temp_cabin_value,
                            vd.cabinTemp,
                            45f,
                            999f,
                            999f
                        )
                        updateTempBar(
                            requireView(),
                            R.id.temp_ambient_bar,
                            R.id.temp_ambient_value,
                            vd.ambientTemp,
                            55f,
                            999f,
                            999f
                        )

                        // Smart alerts
                        updateAlerts(vd)
                    }
                }
                launch { AppStore.speedHistory.collect { chartSpeed.setData(it) } }
                launch { AppStore.powerHistory.collect { chartPower.setData(it) } }
            }
        }
    }

    private fun updateTempBar(
        view: View,
        barId: Int,
        valueId: Int,
        temp: Float,
        max: Float,
        warnAt: Float,
        critAt: Float
    ) {
        val bar = view.findViewById<ProgressBar>(barId)
        val text = view.findViewById<TextView>(valueId)
        if (bar != null && text != null) {
            bar.progress = ((temp / max) * 100).toInt().coerceIn(0, 100)
            bar.progressDrawable?.setTint(
                when {
                    temp >= critAt -> Color.parseColor("#F87171")
                    temp >= warnAt -> Color.parseColor("#FBBF24")
                    else -> Color.parseColor("#34D399")
                }
            )
            text.text = "${temp.toInt()}°C"
        }
    }

    private fun updateAlerts(vd: com.evconnect.byd.data.model.VehicleData) {
        alertsContainer.removeAllViews()
        val alerts = mutableListOf<SmartAlert>()
        if (vd.batterySOC < 20) alerts.add(
            SmartAlert(
                "low_bat",
                AlertType.DANGER,
                "Low Battery",
                "SOC is below 20%"
            )
        )
        if (vd.motorTemp > 75) alerts.add(
            SmartAlert(
                "motor_hot",
                AlertType.WARNING,
                "Motor Overheating",
                "Motor temp: ${vd.motorTemp.toInt()}°C"
            )
        )
        if (vd.batteryTemp > 42) alerts.add(
            SmartAlert(
                "bat_hot",
                AlertType.WARNING,
                "Battery Warning",
                "Battery temp: ${vd.batteryTemp.toInt()}°C"
            )
        )
        if (vd.batteryPower > 80) alerts.add(
            SmartAlert(
                "high_pow",
                AlertType.WARNING,
                "High Power Draw",
                "${vd.batteryPower.toInt()} kW"
            )
        )
        if (vd.estimatedRange < 50 && vd.estimatedRange > 0) alerts.add(
            SmartAlert(
                "low_range",
                AlertType.INFO,
                "Low Range",
                "${vd.estimatedRange.toInt()} km remaining"
            )
        )

        if (alerts.isNotEmpty()) {
            alertsCard.visibility = View.VISIBLE
            for (alert in alerts) {
                val tv = TextView(requireContext())
                tv.text = "${alert.title}: ${alert.message}"
                tv.setPadding(8, 4, 8, 4)
                tv.setTextColor(
                    when (alert.type) {
                        AlertType.DANGER -> Color.parseColor("#F87171")
                        AlertType.WARNING -> Color.parseColor("#FBBF24")
                        AlertType.INFO -> Color.parseColor("#22D3EE")
                        AlertType.SUCCESS -> Color.parseColor("#34D399")
                    }
                )
                tv.textSize = 12f
                alertsContainer.addView(tv)
            }
        } else {
            alertsCard.visibility = View.GONE
        }
    }

}
