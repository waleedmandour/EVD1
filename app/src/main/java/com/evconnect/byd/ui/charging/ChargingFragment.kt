package com.evconnect.byd.ui.charging

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.model.ChargingType
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.ui.views.SparkLineChart
import com.evconnect.byd.util.Utils
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class ChargingFragment : Fragment() {

    private lateinit var stopBtn: MaterialButton
    private lateinit var chargingHeader: View
    private lateinit var socText: TextView
    private lateinit var socBar: ProgressBar
    private lateinit var powerText: TextView
    private lateinit var voltageText: TextView
    private lateinit var currentText: TextView
    private lateinit var timeRemainingText: TextView
    private lateinit var energyAddedText: TextView
    private lateinit var costOmrText: TextView
    private lateinit var costUsdText: TextView
    private lateinit var powerChart: SparkLineChart
    private lateinit var socChart: SparkLineChart
    private lateinit var tempChart: SparkLineChart
    private lateinit var cellMaxText: TextView
    private lateinit var cellMinText: TextView
    private lateinit var cellDeltaText: TextView
    private lateinit var typeGroup: RadioGroup

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_charging, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        stopBtn = view.findViewById(R.id.charging_stop_button)
        chargingHeader = view.findViewById(R.id.charging_header)
        socText = view.findViewById(R.id.charging_soc_text)
        socBar = view.findViewById(R.id.charging_soc_progress)
        powerText = view.findViewById(R.id.charging_power_text)
        voltageText = view.findViewById(R.id.charging_voltage_text)
        currentText = view.findViewById(R.id.charging_current_text)
        timeRemainingText = view.findViewById(R.id.charging_time_text)
        energyAddedText = view.findViewById(R.id.charging_energy_text)
        costOmrText = view.findViewById(R.id.charging_cost_omr_text)
        costUsdText = view.findViewById(R.id.charging_cost_usd_text)
        powerChart = view.findViewById(R.id.charging_power_chart)
        socChart = view.findViewById(R.id.charging_soc_chart)
        tempChart = view.findViewById(R.id.charging_temp_chart)
        cellMaxText = view.findViewById(R.id.charging_max_cell_text)
        cellMinText = view.findViewById(R.id.charging_min_cell_text)
        cellDeltaText = view.findViewById(R.id.charging_cell_delta_text)
        typeGroup = view.findViewById(R.id.charging_type_group)

        powerChart.setColor(Color.parseColor("#34D399"))
        socChart.setColor(Color.parseColor("#8B5CF6"))
        socChart.setRange(0f, 100f)
        tempChart.setColor(Color.parseColor("#FB923C"))
        tempChart.setRange(15f, 55f)

        stopBtn.setOnClickListener {
            AppStore.updateChargingData { it.copy(isActive = false, type = ChargingType.OFF) }
            AppStore.updateVehicleData { it.copy(isCharging = false) }
        }

        typeGroup.setOnCheckedChangeListener { _, checkedId ->
            val type = when (checkedId) {
                R.id.charging_dc_fast -> ChargingType.DC_FAST
                R.id.charging_ac_l2 -> ChargingType.AC_L2
                R.id.charging_ac_l1 -> ChargingType.AC_L1
                else -> ChargingType.OFF
            }
            if (type != ChargingType.OFF) {
                AppStore.setChargingType(type)
            }
        }

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    AppStore.vehicleData.collect { vd ->
                        socText.text = "${vd.batterySOC.toInt()}%"
                        socBar.progress = vd.batterySOC.toInt()
                        socBar.progressDrawable?.setTint(Utils.getSOCEmeraldColor(vd.batterySOC))
                    }
                }
                launch {
                    AppStore.chargingData.collect { cd ->
                        val isCharging = cd.isActive
                        chargingHeader.visibility = if (isCharging) View.VISIBLE else View.GONE
                        typeGroup.visibility = if (isCharging) View.GONE else View.VISIBLE

                        powerText.text = Utils.formatPower(cd.power)
                        voltageText.text = Utils.formatVoltage(cd.voltage)
                        currentText.text = Utils.formatCurrent(cd.current)
                        timeRemainingText.text =
                            Utils.formatTimeRemaining(cd.estimatedMinutesLeft)
                        energyAddedText.text = Utils.formatEnergy(cd.energyAdded)
                        val (omr, usd) = Utils.formatCost(cd.energyAdded)
                        costOmrText.text = omr
                        costUsdText.text = usd
                        cellMaxText.text =
                            "${String.format("%.3f", cd.cellMaxVoltage)} V"
                        cellMinText.text =
                            "${String.format("%.3f", cd.cellMinVoltage)} V"
                        cellDeltaText.text = "${cd.cellDelta.toInt()} mV"
                    }
                }
                launch {
                    AppStore.batteryHistory.collect { history ->
                        socChart.setData(history.map { it.soc })
                        tempChart.setData(history.map { it.temp })
                    }
                }
                launch {
                    AppStore.powerHistory.collect {
                        powerChart.setData(it)
                    }
                }
            }
        }
    }
}
