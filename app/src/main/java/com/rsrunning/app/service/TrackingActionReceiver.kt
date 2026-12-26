package com.rsrunning.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TrackingActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val serviceIntent = Intent(context, TrackingForegroundService::class.java).apply {
            this.action = action
        }
        context.startService(serviceIntent)
    }
}
