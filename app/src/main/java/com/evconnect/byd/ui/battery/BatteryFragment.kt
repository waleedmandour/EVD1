package com.evconnect.byd.ui.battery

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.ui.views.SparkLineChart
import com.evconnect.byd.util.Utils
import kotlinx.coroutines.launch

class BatteryFragment : Fragment() {

    private lateinit var socText: TextView
    private lateinit var socBar: ProgressBar
    private lateinit var voltageText: TextView
    private lateinit var currentText: TextView
    private lateinit var tempText: TextView
    private lateinit var rangeText: TextView
    private lateinit var socChart: SparkLineChart
    private lateinit var voltageChart: SparkLineChart
    private lateinit var tempChart: SparkLineChart
    private lateinit var sohText: TextView
    private lateinit var cellBalancing: TextView
    private lateinit var insulationText: TextView
    private lateinit var cycleCount: TextView
    private lateinit var maxCellText: TextView
    private lateinit var minCellText: TextView
    private lateinit var deltaText: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_battery, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        socText = view.findViewById(R.id.battery_soc_text)
        socBar = view.findViewById(R.id.battery_soc_progress)
        voltageText = view.findViewById(R.id.battery_voltage_text)
        currentText = view.findViewById(R.id.battery_current_text)
        tempText = view.findViewById(R.id.battery_temp_text)
        rangeText = view.findViewById(R.id.battery_range_text)
        socChart = view.findViewById(R.id.battery_soc_chart)
        voltageChart = view.findViewById(R.id.battery_voltage_chart)
        tempChart = view.findViewById(R.id.battery_temp_chart)
        sohText = view.findViewById(R.id.battery_soh_text)
        cellBalancing = view.findViewById(R.id.battery_balancing_text)
        insulationText = view.findViewById(R.id.battery_insulation_text)
        cycleCount = view.findViewById(R.id.battery_cycle_text)
        maxCellText = view.findViewById(R.id.battery_max_cell_text)
        minCellText = view.findViewById(R.id.battery_min_cell_text)
        deltaText = view.findViewById(R.id.battery_cell_delta_text)

        socChart.setColor(Color.parseColor("#34D399"))
        socChart.setRange(0f, 100f)
        voltageChart.setColor(Color.parseColor("#8B5CF6"))
        voltageChart.setRange(300f, 420f)
        tempChart.setColor(Color.parseColor("#FB923C"))
        tempChart.setRange(15f, 55f)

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
                        voltageText.text = Utils.formatVoltage(vd.batteryVoltage)
                        currentText.text =
                            if (vd.batteryCurrent >= 0) Utils.formatCurrent(vd.batteryCurrent)
                            else "${String.format("%.1f", vd.batteryCurrent)} A"
                        tempText.text = Utils.formatTemp(vd.batteryTemp)
                        rangeText.text = Utils.formatRange(vd.estimatedRange)
                    }
                }
                launch {
                    AppStore.batteryHistory.collect { history ->
                        socChart.setData(history.map { it.soc })
                        voltageChart.setData(history.map { it.voltage })
                        tempChart.setData(history.map { it.temp })
                    }
                }
            }
        }
    }
}
