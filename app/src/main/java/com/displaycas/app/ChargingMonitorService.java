package com.displaycas.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import androidx.core.app.NotificationCompat;

public class ChargingMonitorService extends Service {

    public static final String CHANNEL_ID = "display_cas_channel";
    public static final String ACTION_CLOSE_DISPLAY = "com.displaycas.app.ACTION_CLOSE_DISPLAY";

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;

            SharedPreferences prefs = getSharedPreferences("charging_prefs", MODE_PRIVATE);
            boolean enabled = prefs.getBoolean("auto_launch_enabled", true);
            boolean autoClose = prefs.getBoolean("auto_close_unplugged", true);

            if (Intent.ACTION_SCREEN_ON.equals(action)) {
                if (enabled && ChargingScheduler.isCurrentlyCharging(context)) {
                    launchDisplayCas(context);
                }
            } else if (Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
                if (autoClose) {
                    sendBroadcast(new Intent(ACTION_CLOSE_DISPLAY));
                }
                // Matikan service agar notifikasi langsung hilang saat tidak dicas!
                stopForeground(true);
                stopSelf();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        // Pastikan HP memang sedang dicas; jika tidak, langsung hentikan service
        if (!ChargingScheduler.isCurrentlyCharging(this)) {
            stopSelf();
            return;
        }

        createNotificationChannel();
        startForeground(101, buildNotification());

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(stateReceiver, filter);

        // Langsung tampilkan layar baterai saat mulai mengecas
        SharedPreferences prefs = getSharedPreferences("charging_prefs", MODE_PRIVATE);
        if (prefs.getBoolean("auto_launch_enabled", true)) {
            launchDisplayCas(this);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!ChargingScheduler.isCurrentlyCharging(this)) {
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(stateReceiver);
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void launchDisplayCas(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return;
        }
        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK |
            Intent.FLAG_ACTIVITY_SINGLE_TOP |
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        );
        context.startActivity(launchIntent);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Status Pengisian Daya",
                NotificationManager.IMPORTANCE_MIN
            );
            channel.setDescription("Hanya muncul sementara perangkat sedang diisi daya");
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Display Cas Aktif")
            .setContentText("Ketuk untuk membuka indikator baterai")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build();
    }
}
