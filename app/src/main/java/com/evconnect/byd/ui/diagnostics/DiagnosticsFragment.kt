package com.evconnect.byd.ui.diagnostics

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.model.DtcStatus
import com.evconnect.byd.data.model.MonitorStatus
import com.evconnect.byd.data.store.AppStore
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DiagnosticsFragment : Fragment() {

    private lateinit var scanBtn: MaterialButton
    private lateinit var milCard: CardView
    private lateinit var milIcon: ImageView
    private lateinit var milTitle: TextView
    private lateinit var milSubtitle: TextView
    private lateinit var dtcList: LinearLayout
    private lateinit var clearBtn: MaterialButton

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_diagnostics, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        scanBtn = view.findViewById(R.id.diag_scan_button)
        milCard = view.findViewById(R.id.diag_mil_card)
        milIcon = view.findViewById(R.id.diag_mil_icon)
        milTitle = view.findViewById(R.id.diag_mil_title)
        milSubtitle = view.findViewById(R.id.diag_mil_subtitle)
        dtcList = view.findViewById(R.id.diag_dtc_list)
        clearBtn = view.findViewById(R.id.diag_clear_button)

        scanBtn.setOnClickListener {
            scanBtn.text = "Scanning..."
            scanBtn.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                delay(2000) // Simulate scan time
                scanBtn.text = "Scan"
                scanBtn.isEnabled = true
            }
        }

        clearBtn.setOnClickListener {
            AppStore.clearDTCs()
            AppStore.setMonitorTests(emptyList())
        }

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { AppStore.dtcs.collect { codes ->
                    dtcList.removeAllViews()
                    val hasMIL = codes.any { it.milOn }

                    if (hasMIL) {
                        milIcon.setColorFilter(Color.parseColor("#F87171"))
                        milTitle.text = "Issues Detected"
                        milTitle.setTextColor(Color.parseColor("#F87171"))
                        milSubtitle.text = "MIL ON — Check Engine"
                    } else {
                        milIcon.setColorFilter(Color.parseColor("#34D399"))
                        milTitle.text = "No Issues Detected"
                        milTitle.setTextColor(Color.parseColor("#34D399"))
                        milSubtitle.text = "Malfunction Indicator Lamp (MIL) is OFF"
                    }

                    if (codes.isEmpty()) {
                        val emptyText = TextView(requireContext())
                        emptyText.text = "No trouble codes found"
                        emptyText.setTextColor(Color.parseColor("#64748B"))
                        emptyText.textSize = 14f
                        dtcList.addView(emptyText)
                    } else {
                        for (dtc in codes) {
                            val row = LinearLayout(requireContext()).apply {
                                orientation = LinearLayout.HORIZONTAL
                                setPadding(12, 8, 12, 8)
                            }
                            val codeText = TextView(requireContext()).apply {
                                text = dtc.code
                                textSize = 14f
                                typeface = android.graphics.Typeface.MONOSPACE
                                setTextColor(Color.WHITE)
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            }
                            val descText = TextView(requireContext()).apply {
                                text = dtc.description
                                textSize = 12f
                                setTextColor(Color.parseColor("#94A3B8"))
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f)
                            }
                            val statusBadge = TextView(requireContext()).apply {
                                text = when (dtc.status) {
                                    DtcStatus.CONFIRMED -> "Confirmed"
                                    DtcStatus.PENDING -> "Pending"
                                    DtcStatus.PERMANENT -> "Permanent"
                                }
                                textSize = 10f
                                setPadding(8, 2, 8, 2)
                                setTextColor(if (dtc.status == DtcStatus.CONFIRMED) Color.WHITE else Color.BLACK)
                                setBackgroundColor(
                                    if (dtc.status == DtcStatus.CONFIRMED) Color.parseColor("#EF4444")
                                    else Color.parseColor("#FBBF24")
                                )
                            }
                            row.addView(codeText)
                            row.addView(descText)
                            row.addView(statusBadge)
                            dtcList.addView(row)
                        }
                    }
                } }
                launch { AppStore.monitorTests.collect { tests ->
                    val monitorIds = listOf(
                        Triple(R.id.diag_monitor_catalyst_dot, 0, "Catalyst"),
                        Triple(R.id.diag_monitor_heated_cat_dot, 1, "Heated Catalyst"),
                        Triple(R.id.diag_monitor_evap_dot, 2, "EVAP System"),
                        Triple(R.id.diag_monitor_air_dot, 3, "Secondary Air"),
                        Triple(R.id.diag_monitor_o2_dot, 4, "O2 Sensor"),
                        Triple(R.id.diag_monitor_o2_heat_dot, 5, "O2 Heater"),
                        Triple(R.id.diag_monitor_egr_dot, 6, "EGR System"),
                        Triple(R.id.diag_monitor_fuel_dot, 7, "Fuel System")
                    )
                    val statusIds = listOf(
                        R.id.diag_monitor_catalyst_status,
                        R.id.diag_monitor_heated_cat_status,
                        R.id.diag_monitor_evap_status,
                        R.id.diag_monitor_air_status,
                        R.id.diag_monitor_o2_status,
                        R.id.diag_monitor_o2_heat_status,
                        R.id.diag_monitor_egr_status,
                        R.id.diag_monitor_fuel_status
                    )
                    for (i in monitorIds.indices) {
                        val dotView = view?.findViewById<View>(monitorIds[i].first)
                        val statusView = view?.findViewById<TextView>(statusIds[i])
                        if (dotView != null && statusView != null) {
                            val test = tests.getOrNull(monitorIds[i].second)
                            if (test != null) {
                                statusView.text = test.status.name
                                dotView.setBackgroundColor(when (test.status) {
                                    MonitorStatus.PASS -> Color.parseColor("#34D399")
                                    MonitorStatus.FAIL -> Color.parseColor("#F87171")
                                    MonitorStatus.N_A -> Color.parseColor("#64748B")
                                })
                                statusView.setTextColor(when (test.status) {
                                    MonitorStatus.PASS -> Color.parseColor("#34D399")
                                    MonitorStatus.FAIL -> Color.parseColor("#F87171")
                                    MonitorStatus.N_A -> Color.parseColor("#64748B")
                                })
                            } else {
                                statusView.text = "—"
                                dotView.setBackgroundColor(Color.parseColor("#64748B"))
                                statusView.setTextColor(Color.parseColor("#64748B"))
                            }
                        }
                    }
                } }
            }
        }
    }
}
