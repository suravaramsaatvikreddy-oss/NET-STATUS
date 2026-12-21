package com.family.netstatus

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.app.Activity

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread { render(NetUtil.current(this@MainActivity)) }
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            runOnUiThread { render(NetUtil.stateOf(caps)) }
        }

        override fun onLost(network: Network) {
            runOnUiThread { render(NetUtil.afterLost(this@MainActivity, network)) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)

        findViewById<Button>(R.id.btnAddWidget).setOnClickListener { pinWidget() }
        findViewById<Button>(R.id.btnBattery).setOnClickListener { requestBatteryExemption() }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        NetUtil.startService(this)
    }

    override fun onStart() {
        super.onStart()
        render(NetUtil.current(this))
        try {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(callback)
            registered = true
        } catch (e: Exception) {
            registered = false
        }
    }

    override fun onStop() {
        if (registered) {
            try {
                getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback)
            } catch (e: Exception) {
            }
            registered = false
        }
        super.onStop()
    }

    private fun render(state: NetState) {
        statusText.text = state.label
        statusText.setTextColor(state.color)
        NetStatusWidget.updateAll(applicationContext, state)
    }

    private fun pinWidget() {
        val manager = getSystemService(AppWidgetManager::class.java)
        if (manager != null && manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, NetStatusWidget::class.java), null, null)
        } else {
            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, R.string.battery_already, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.battery_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
}
