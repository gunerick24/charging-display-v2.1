package com.displaycas.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            SharedPreferences prefs = context.getSharedPreferences("charging_prefs", Context.MODE_PRIVATE);
            if (prefs.getBoolean("auto_launch_enabled", true)) {
                ChargingScheduler.scheduleChargingJob(context);
            }
        }
    }
}
