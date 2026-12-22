package com.marinov.clearcache.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.marinov.clearcache.ui.CleanCacheDialogActivity

class LaunchActivityReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val activityIntent = Intent(context, CleanCacheDialogActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(activityIntent)
    }
}
