package com.vd.bankvoice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { KeepAliveService.start(c); KeepAliveService.hardRebind(c) }
}
