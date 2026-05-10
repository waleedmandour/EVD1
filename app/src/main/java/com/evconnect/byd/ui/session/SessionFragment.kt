package com.evconnect.byd.ui.session

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.ui.views.SparkLineChart
import com.evconnect.byd.util.Utils
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class SessionFragment : Fragment() {

    private lateinit var ecoScoreText: TextView
    private lateinit var accelBar: ProgressBar
    private lateinit var brakeBar: ProgressBar
    private lateinit var speedBar: ProgressBar
    private lateinit var efficiencyBar: ProgressBar
    private lateinit var accelVal: TextView
    private lateinit var brakeVal: TextView
    private lateinit var speedVal: TextView
    private lateinit var efficiencyVal: TextView
    private lateinit var ecoChart: SparkLineChart
    private lateinit var startBtn: MaterialButton
    private lateinit var stopBtn: MaterialButton
    private lateinit var exportBtn: MaterialButton
    private lateinit var clearBtn: MaterialButton
    private lateinit var liveSpeed: TextView
    private lateinit var livePower: TextView
    private lateinit var liveSoc: TextView
    private lateinit var liveRegen: TextView
    private lateinit var liveMode: TextView
    private lateinit var liveTemp: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_session, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ecoScoreText = view.findViewById(R.id.session_eco_score_text)
        accelBar = view.findViewById(R.id.session_accel_bar)
        brakeBar = view.findViewById(R.id.session_brake_bar)
        speedBar = view.findViewById(R.id.session_speed_bar)
        efficiencyBar = view.findViewById(R.id.session_efficiency_bar)
        accelVal = view.findViewById(R.id.session_accel_score)
        brakeVal = view.findViewById(R.id.session_brake_score)
        speedVal = view.findViewById(R.id.session_speed_score)
        efficiencyVal = view.findViewById(R.id.session_efficiency_score)
        ecoChart = view.findViewById(R.id.session_score_chart)
        startBtn = view.findViewById(R.id.session_start_record)
        stopBtn = view.findViewById(R.id.session_stop_record)
        exportBtn = view.findViewById(R.id.session_export_csv)
        clearBtn = view.findViewById(R.id.session_clear_log)
        liveSpeed = view.findViewById(R.id.session_live_speed)
        livePower = view.findViewById(R.id.session_live_power)
        liveSoc = view.findViewById(R.id.session_live_soc)
        liveRegen = view.findViewById(R.id.session_live_regen)
        liveMode = view.findViewById(R.id.session_live_mode)
        liveTemp = view.findViewById(R.id.session_live_temp)

        ecoChart.setColor(Color.parseColor("#34D399"))
        ecoChart.setRange(0f, 100f)

        startBtn.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                AppStore.setIsLogging(true)
                AppStore.clearSessionLog()
                Toast.makeText(context, "Logging started", Toast.LENGTH_SHORT).show()
            } else {
                requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 100)
            }
        }

        stopBtn.setOnClickListener {
            AppStore.setIsLogging(false)
            Toast.makeText(context, "Logging stopped", Toast.LENGTH_SHORT).show()
        }

        exportBtn.setOnClickListener {
            val log = AppStore.sessionLog.value
            if (log.isEmpty()) {
                Toast.makeText(context, "No data to export", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val file = Utils.exportSessionLogToCsv(requireContext(), log)
            if (file != null) {
                Toast.makeText(context, "Exported to ${file.name}", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }

        clearBtn.setOnClickListener {
            AppStore.clearSessionLog()
            Toast.makeText(context, "Log cleared", Toast.LENGTH_SHORT).show()
        }

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { AppStore.ecoScore.collect { eco ->
                    ecoScoreText.text = "${eco.overall}"
                    ecoScoreText.setTextColor(
                        if (eco.overall >= 70) Color.parseColor("#34D399")
                        else if (eco.overall >= 40) Color.parseColor("#FBBF24")
                        else Color.parseColor("#F87171")
                    )
                    accelBar.progress = eco.acceleration
                    accelVal.text = "${eco.acceleration}"
                    brakeBar.progress = eco.braking
                    brakeVal.text = "${eco.braking}"
                    speedBar.progress = eco.speed
                    speedVal.text = "${eco.speed}"
                    efficiencyBar.progress = eco.efficiency
                    efficiencyVal.text = "${eco.efficiency}"
                    ecoChart.setData(eco.history.map { it.toFloat() })
                } }
                launch { AppStore.vehicleData.collect { vd ->
                    liveSpeed.text = Utils.formatSpeed(vd.speed) + " km/h"
                    livePower.text = Utils.formatPower(vd.batteryPower)
                    liveSoc.text = Utils.formatSOC(vd.batterySOC)
                    liveRegen.text = if (vd.regenBraking) "Active" else "Off"
                    liveMode.text = vd.driveMode
                    liveTemp.text = Utils.formatTemp(vd.batteryTemp)
                } }
                launch { AppStore.isLogging.collect { logging ->
                    startBtn.isEnabled = !logging
                    stopBtn.isEnabled = logging
                } }
            }
        }
    }
}
