// RUEX TEAM (Android) — BootReceiver.kt · เปิดเครื่องแล้วให้ปุ่มลอยกลับมาเอง · © 2026 RECO STUDIO
package xyz.xreco.ruexteam

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) try { RX.startBubble(ctx) } catch (_: Exception) {}
    }
}
