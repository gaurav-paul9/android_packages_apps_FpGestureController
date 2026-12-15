package com.rmx1971.fpgesture.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rmx1971.fpgesture.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val settings = SettingsRepository(context).settingsFlow.first()
                    if (settings.masterEnabled && settings.keepAliveNotification) {
                        KeepAliveService.start(context)
                    }
                }
                pending.finish()
            }
        }
    }
}
