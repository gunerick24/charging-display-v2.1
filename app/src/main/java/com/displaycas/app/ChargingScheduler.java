package com.displaycas.app;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;

public class ChargingScheduler {

    public static final int JOB_ID = 2026;

    public static void scheduleChargingJob(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;

        ComponentName componentName = new ComponentName(context, ChargingJobService.class);
        JobInfo.Builder builder = new JobInfo.Builder(JOB_ID, componentName)
            .setRequiresCharging(true)
            .setPersisted(true);

        scheduler.schedule(builder.build());

        // Jika saat ini memang sedang dicas, langsung nyalakan service sekarang juga
        if (isCurrentlyCharging(context)) {
            startChargingService(context);
        }
    }

    public static void cancelChargingJob(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            scheduler.cancel(JOB_ID);
        }
        context.stopService(new Intent(context, ChargingMonitorService.class));
    }

    public static boolean isCurrentlyCharging(Context context) {
        IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = context.registerReceiver(null, ifilter);
        if (batteryStatus == null) return false;
        int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
               status == BatteryManager.BATTERY_STATUS_FULL;
    }

    public static void startChargingService(Context context) {
        Intent serviceIntent = new Intent(context, ChargingMonitorService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }
}
