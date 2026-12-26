package com.miaoxin.island.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.miaoxin.island.data.AppPrefs

/** 开机 / 应用更新后自动恢复灵动岛 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val prefs = AppPrefs.get(context)
        if (!prefs.islandEnabled) return
        if (!Settings.canDrawOverlays(context)) return

        runCatching { IslandService.start(context) }
    }
}
