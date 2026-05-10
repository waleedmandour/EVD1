package com.evconnect.byd

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.evconnect.byd.connection.BleConnection
import com.evconnect.byd.connection.ObdPolling
import com.evconnect.byd.connection.WifiConnection
import com.evconnect.byd.data.model.ConnectionMode
import com.evconnect.byd.data.model.ConnectionStatus
import com.evconnect.byd.data.model.ChargingType
import com.evconnect.byd.data.store.AppStore
import com.evconnect.byd.simulator.Simulator
import com.evconnect.byd.ui.connect.ConnectFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var connectContainer: FrameLayout
    private lateinit var header: LinearLayout
    private lateinit var navHost: FrameLayout
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var headerStatus: TextView
    private lateinit var headerSOC: TextView
    private lateinit var disconnectBtn: ImageButton

    private var bleConnection: BleConnection? = null
    private var wifiConnection: WifiConnection? = null
    private var obdPolling: ObdPolling? = null
    private var simulator: Simulator? = null
    private var currentFragment: Fragment? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Toast.makeText(this, "Permissions granted", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        connectContainer = findViewById(R.id.connect_container)
        header = findViewById(R.id.header)
        navHost = findViewById(R.id.nav_host_fragment)
        bottomNav = findViewById(R.id.bottom_nav)
        headerStatus = findViewById(R.id.header_connection_status)
        headerSOC = findViewById(R.id.header_battery_soc)
        disconnectBtn = findViewById(R.id.header_disconnect)

        // Load connect fragment
        supportFragmentManager.beginTransaction()
            .replace(R.id.connect_container, ConnectFragment())
            .commit()

        disconnectBtn.setOnClickListener { disconnect() }

        bottomNav.setOnItemSelectedListener { item ->
            val fragmentClass = when (item.itemId) {
                R.id.navigation_dashboard -> com.evconnect.byd.ui.dashboard.DashboardFragment::class.java
                R.id.navigation_battery -> com.evconnect.byd.ui.battery.BatteryFragment::class.java
                R.id.navigation_charging -> com.evconnect.byd.ui.charging.ChargingFragment::class.java
                R.id.navigation_device -> com.evconnect.byd.ui.device.DeviceFragment::class.java
                R.id.navigation_diagnostics -> com.evconnect.byd.ui.diagnostics.DiagnosticsFragment::class.java
                R.id.navigation_session -> com.evconnect.byd.ui.session.SessionFragment::class.java
                R.id.navigation_controls -> com.evconnect.byd.ui.controls.ControlsFragment::class.java
                else -> return@setOnItemSelectedListener false
            }
            switchFragment(fragmentClass)
            true
        }

        observeConnectionState()
    }

    private fun observeConnectionState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                launch { AppStore.connectionStatus.collect { status ->
                    when (status) {
                        ConnectionStatus.CONNECTED -> showMainApp()
                        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> showConnectScreen()
                        ConnectionStatus.CONNECTING -> {} // wait
                    }
                } }
                launch { AppStore.connectionMode.collect { mode ->
                    headerStatus.text = mode?.label ?: "OFF"
                    val bgColor = when (mode) {
                        ConnectionMode.DEMO -> R.drawable.badge_amber
                        ConnectionMode.WIFI -> R.drawable.badge_cyan
                        ConnectionMode.BLUETOOTH -> R.drawable.badge_emerald
                        null -> R.drawable.badge_emerald
                    }
                    headerStatus.setBackgroundResource(bgColor)
                } }
                launch { AppStore.vehicleData.collect { vd ->
                    headerSOC.text = "${vd.batterySOC.toInt()}%"
                } }
            }
        }
    }

    fun connectVgate() {
        requestBluetoothPermissions {
            bleConnection = BleConnection(this)
            setupBLEResponseHandler(bleConnection!!)
            bleConnection!!.connectVgate()
        }
    }

    fun connectGenericBLE() {
        requestBluetoothPermissions {
            bleConnection = BleConnection(this)
            setupBLEResponseHandler(bleConnection!!)
            bleConnection!!.connectGeneric()
        }
    }

    fun connectWiFi(ip: String, port: Int) {
        wifiConnection = WifiConnection()
        setupWiFiResponseHandler(wifiConnection!!)
        wifiConnection!!.connect(ip, port)
    }

    fun startDemo() {
        AppStore.setConnectionStatus(ConnectionStatus.CONNECTED)
        AppStore.setConnectionMode(ConnectionMode.DEMO)
        simulator = Simulator()
        simulator!!.startDriving()
    }

    fun startChargingDemo(type: ChargingType) {
        AppStore.setConnectionStatus(ConnectionStatus.CONNECTED)
        AppStore.setConnectionMode(ConnectionMode.DEMO)
        if (simulator == null) simulator = Simulator()
        simulator!!.startCharging(type)
    }

    private fun setupBLEResponseHandler(ble: BleConnection) {
        ble.setOnResponseCallback { response ->
            val handled = AppStore.processOBDResponse(response)
            if (handled) obdPolling?.resetErrors()
        }
        ble.setOnConnectionLost {
            runOnUiThread { Toast.makeText(this, "Connection lost", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun setupWiFiResponseHandler(wifi: WifiConnection) {
        wifi.setOnResponseCallback { response ->
            val handled = AppStore.processOBDResponse(response)
            if (handled) obdPolling?.resetErrors()
        }
        wifi.setOnConnectionLost {
            runOnUiThread { Toast.makeText(this, "Connection lost", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun showMainApp() {
        connectContainer.visibility = android.view.View.GONE
        header.visibility = android.view.View.VISIBLE
        navHost.visibility = android.view.View.VISIBLE
        bottomNav.visibility = android.view.View.VISIBLE

        // Start OBD polling for real connections
        if (AppStore.connectionMode.value != ConnectionMode.DEMO && obdPolling == null) {
            val isBLE = AppStore.connectionMode.value == ConnectionMode.BLUETOOTH
            val sendCmd: (String) -> Unit = { cmd ->
                when (AppStore.connectionMode.value) {
                    ConnectionMode.BLUETOOTH -> bleConnection?.sendCommand(cmd)
                    ConnectionMode.WIFI -> wifiConnection?.sendCommand(cmd)
                    else -> {}
                }
            }
            obdPolling = ObdPolling(sendCmd, isBLE)
            obdPolling!!.start()
        }

        // Navigate to dashboard if no fragment
        if (currentFragment == null) {
            switchFragment(com.evconnect.byd.ui.dashboard.DashboardFragment::class.java)
            bottomNav.selectedItemId = R.id.navigation_dashboard
        }
    }

    private fun showConnectScreen() {
        connectContainer.visibility = android.view.View.VISIBLE
        header.visibility = android.view.View.GONE
        navHost.visibility = android.view.View.GONE
        bottomNav.visibility = android.view.View.GONE
        currentFragment = null
        disconnect()
        simulator?.stopAll()
        simulator = null
        obdPolling?.stop()
        obdPolling = null
    }

    private fun switchFragment(fragmentClass: Class<out Fragment>) {
        val fragment = fragmentClass.getConstructor().newInstance()
        currentFragment = fragment
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commitAllowingStateLoss()
    }

    private fun disconnect() {
        obdPolling?.stop()
        obdPolling = null
        bleConnection?.disconnect()
        bleConnection = null
        wifiConnection?.disconnect()
        wifiConnection = null
        AppStore.reset()
    }

    private fun requestBluetoothPermissions(onGranted: () -> Unit) {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION)

        if (perms.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            onGranted()
        } else {
            permissionLauncher.launch(perms.toTypedArray())
            // Assume granted for now and try
            onGranted()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        disconnect()
        simulator?.stopAll()
    }
}
