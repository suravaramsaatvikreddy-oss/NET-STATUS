package com.family.netstatus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder

class NetworkMonitorService : Service() {

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            NetStatusWidget.updateAll(applicationContext, NetUtil.current(applicationContext))
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            NetStatusWidget.updateAll(applicationContext, NetUtil.stateOf(caps))
        }

        override fun onLost(network: Network) {
            NetStatusWidget.updateAll(applicationContext, NetUtil.afterLost(applicationContext, network))
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            cm.registerDefaultNetworkCallback(callback)
            registered = true
        } catch (e: Exception) {
            registered = false
        }
        NetStatusWidget.updateAll(applicationContext, NetUtil.current(applicationContext))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NetStatusWidget.updateAll(applicationContext, NetUtil.current(applicationContext))
        return START_STICKY
    }

    override fun onDestroy() {
        if (registered) {
            try {
                getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback)
            } catch (e: Exception) {
            }
            registered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        nm.createNotificationChannel(channel)

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(open)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "net_status_monitor"
        private const val NOTIF_ID = 1001
    }
}
