package com.evconnect.byd.ui.connect

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.evconnect.byd.MainActivity
import com.evconnect.byd.R
import com.google.android.material.button.MaterialButton

class ConnectFragment : Fragment() {

    private lateinit var wifiForm: LinearLayout
    private lateinit var wifiIpInput: EditText
    private lateinit var wifiPortInput: EditText
    private lateinit var errorText: TextView
    private var wifiExpanded = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_connect, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        wifiForm = view.findViewById(R.id.wifi_form)
        wifiIpInput = view.findViewById(R.id.wifi_ip_input)
        wifiPortInput = view.findViewById(R.id.wifi_port_input)
        errorText = view.findViewById(R.id.connect_error)

        view.findViewById<View>(R.id.btn_vgate).setOnClickListener {
            errorText.visibility = View.GONE
            (activity as? MainActivity)?.connectVgate()
        }

        view.findViewById<View>(R.id.btn_generic_ble).setOnClickListener {
            errorText.visibility = View.GONE
            (activity as? MainActivity)?.connectGenericBLE()
        }

        view.findViewById<View>(R.id.btn_wifi).setOnClickListener {
            wifiExpanded = !wifiExpanded
            wifiForm.visibility = if (wifiExpanded) View.VISIBLE else View.GONE
        }

        view.findViewById<MaterialButton>(R.id.btn_wifi_connect).setOnClickListener {
            errorText.visibility = View.GONE
            val ip = wifiIpInput.text.toString().trim()
            val port = wifiPortInput.text.toString().trim().toIntOrNull() ?: 35000
            if (ip.isNotEmpty()) {
                (activity as? MainActivity)?.connectWiFi(ip, port)
            } else {
                errorText.text = "Please enter adapter IP address"
                errorText.visibility = View.VISIBLE
            }
        }

        view.findViewById<View>(R.id.btn_demo).setOnClickListener {
            errorText.visibility = View.GONE
            (activity as? MainActivity)?.startDemo()
        }
    }
}
