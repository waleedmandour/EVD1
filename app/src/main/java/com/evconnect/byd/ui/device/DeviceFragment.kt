package com.evconnect.byd.ui.device

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.R
import com.evconnect.byd.data.model.ConnectionStatus
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.ui.views.SparkLineChart
import kotlinx.coroutines.launch

class DeviceFragment : Fragment() {

    private lateinit var statusText: TextView
    private lateinit var typeText: TextView
    private lateinit var firmwareText: TextView
    private lateinit var protocolText: TextView
    private lateinit var voltageText: TextView
    private lateinit var chipsetText: TextView
    private lateinit var bleVersionText: TextView
    private lateinit var deviceIdText: TextView
    private lateinit var signalText: TextView
    private lateinit var responseText: TextView
    private lateinit var wifiCard: CardView
    private lateinit var wifiIpText: TextView
    private lateinit var responseChart: SparkLineChart
    private lateinit var vinText: TextView
    private lateinit var vehicleText: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_device, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        statusText = view.findViewById(R.id.device_status_text)
        typeText = view.findViewById(R.id.device_adapter_type)
        firmwareText = view.findViewById(R.id.device_firmware_text)
        protocolText = view.findViewById(R.id.device_protocol_detail)
        voltageText = view.findViewById(R.id.device_voltage_text)
        chipsetText = view.findViewById(R.id.device_chipset_text)
        bleVersionText = view.findViewById(R.id.device_ble_version)
        deviceIdText = view.findViewById(R.id.device_id_text)
        signalText = view.findViewById(R.id.device_signal_text)
        responseText = view.findViewById(R.id.device_response_time_text)
        wifiCard = view.findViewById(R.id.device_wifi_card)
        wifiIpText = view.findViewById(R.id.device_wifi_ip)
        responseChart = view.findViewById(R.id.device_response_chart)
        vinText = view.findViewById(R.id.device_vin_text)
        vehicleText = view.findViewById(R.id.device_vehicle_text)

        responseChart.setColor(Color.parseColor("#22D3EE"))

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    AppStore.connectionStatus.collect { status ->
                        statusText.text = when (status) {
                            ConnectionStatus.CONNECTED -> "Online"
                            ConnectionStatus.CONNECTING -> "Connecting..."
                            else -> "Idle"
                        }
                        statusText.setTextColor(
                            when (status) {
                                ConnectionStatus.CONNECTED -> Color.parseColor("#34D399")
                                ConnectionStatus.CONNECTING -> Color.parseColor("#FBBF24")
                                else -> Color.parseColor("#64748B")
                            }
                        )
                    }
                }
                launch {
                    AppStore.deviceInfo.collect { info ->
                        typeText.text = info.adapterType.ifEmpty { "N/A" }
                        firmwareText.text = info.firmwareVersion.ifEmpty { "N/A" }
                        protocolText.text = info.protocol.ifEmpty { "N/A" }
                        voltageText.text =
                            if (info.adapterVoltage > 0) "${String.format("%.1f", info.adapterVoltage)} V"
                            else "N/A"
                        chipsetText.text = info.chipset.ifEmpty { "N/A" }
                        bleVersionText.text = info.bleVersion.ifEmpty { "N/A" }
                        deviceIdText.text = info.deviceId.ifEmpty { "N/A" }
                        signalText.text = "${info.signalStrength}%"
                        responseText.text = "${info.responseTime} ms"

                        wifiCard.visibility =
                            if (info.connectionType == "WiFi") View.VISIBLE else View.GONE
                        if (info.connectionType == "WiFi") {
                            wifiIpText.text = info.wifiIp.ifEmpty { "N/A" }
                        }

                        vinText.text = info.vin.ifEmpty { "N/A" }
                        vehicleText.text = "BYD Yuan Plus (Atto 3)"
                    }
                }
                launch {
                    AppStore.responseTimeHistory.collect {
                        responseChart.setData(it)
                    }
                }
            }
        }
    }
}
