package com.family.netstatus

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.widget.RemoteViews

enum class NetState(val label: String, val color: Int) {
    WIFI("WIFI", 0xFF00E676.toInt()),
    MOBILE("MOBILE DATA", 0xFFFF1744.toInt()),
    OFFLINE("OFFLINE", 0xFFAAAAAA.toInt())
}

object NetUtil {
    fun stateOf(caps: NetworkCapabilities?): NetState = when {
        caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NetState.OFFLINE
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetState.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetState.MOBILE
        else -> NetState.OFFLINE
    }

    fun current(context: Context): NetState {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetState.OFFLINE
        val net = cm.activeNetwork ?: return NetState.OFFLINE
        return stateOf(cm.getNetworkCapabilities(net))
    }

    /** State to show after a default-network loss callback. */
    fun afterLost(context: Context, lost: Network): NetState {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetState.OFFLINE
        val active = cm.activeNetwork
        return if (active == null || active == lost) NetState.OFFLINE else current(context)
    }

    fun startService(context: Context) {
        try {
            context.startForegroundService(Intent(context, NetworkMonitorService::class.java))
        } catch (e: Exception) {
            // Background start may be restricted by the OS; the widget still refreshes on tap.
        }
    }
}

class NetStatusWidget : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        NetUtil.startService(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        push(context, manager, ids, NetUtil.current(context))
        NetUtil.startService(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateAll(context, NetUtil.current(context))
            NetUtil.startService(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.family.netstatus.ACTION_REFRESH"

        fun updateAll(context: Context, state: NetState) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NetStatusWidget::class.java))
            if (ids.isNotEmpty()) push(context, manager, ids, state)
        }

        private fun push(context: Context, manager: AppWidgetManager, ids: IntArray, state: NetState) {
            val views = RemoteViews(context.packageName, R.layout.widget_net_status)
            views.setTextViewText(R.id.widgetText, state.label)
            views.setTextColor(R.id.widgetText, state.color)
            val refresh = Intent(context, NetStatusWidget::class.java).setAction(ACTION_REFRESH)
            val pending = PendingIntent.getBroadcast(
                context, 0, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, pending)
            manager.updateAppWidget(ids, views)
        }
    }
}
