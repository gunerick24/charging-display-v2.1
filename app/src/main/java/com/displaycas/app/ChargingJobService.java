package com.displaycas.app;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.SharedPreferences;

public class ChargingJobService extends JobService {

    @Override
    public boolean onStartJob(JobParameters params) {
        SharedPreferences prefs = getSharedPreferences("charging_prefs", MODE_PRIVATE);
        if (prefs.getBoolean("auto_launch_enabled", true)) {
            ChargingScheduler.startChargingService(this);
        }
        return true; // Tetap aktif selama status charging terpenuhi
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // Sistem menghentikan job saat kabel dicabut -> jadwalkan ulang untuk pengecasan berikutnya
        SharedPreferences prefs = getSharedPreferences("charging_prefs", MODE_PRIVATE);
        return prefs.getBoolean("auto_launch_enabled", true);
    }
}
