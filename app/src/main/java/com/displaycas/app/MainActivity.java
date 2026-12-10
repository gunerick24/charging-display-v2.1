package com.displaycas.app;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private int batteryLevel = 50;
    private boolean isCharging = false;
    private float batteryTemp = 30.0f;
    private int batteryVoltage = 3800;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) {
                batteryLevel = (int) ((level / (float) scale) * 100f);
            }
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING ||
                          status == BatteryManager.BATTERY_STATUS_FULL);
            int temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300);
            batteryTemp = temp / 10.0f;
            batteryVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3800);

            if (webView != null) {
                webView.post(() -> webView.evaluateJavascript(
                    "if(window.onNativeBatteryUpdate){window.onNativeBatteryUpdate(" +
                    batteryLevel + "," + isCharging + "," + batteryTemp + "," + batteryVoltage + ");}",
                    null
                ));
            }
        }
    };

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            );
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // Daftarkan JobScheduler (tanpa memunculkan notifikasi jika tidak sedang dicas)
        SharedPreferences prefs = getSharedPreferences("charging_prefs", MODE_PRIVATE);
        if (prefs.getBoolean("auto_launch_enabled", true)) {
            ChargingScheduler.scheduleChargingJob(this);
        }

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.addJavascriptInterface(new BatteryBridge(), "AndroidBattery");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                    "if(window.onNativeBatteryUpdate){window.onNativeBatteryUpdate(" +
                    batteryLevel + "," + isCharging + "," + batteryTemp + "," + batteryVoltage + ");}",
                    null
                );
            }
        });

        setContentView(webView);
        hideSystemUI();
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(closeReceiver, new IntentFilter(ChargingMonitorService.ACTION_CLOSE_DISPLAY), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(closeReceiver, new IntentFilter(ChargingMonitorService.ACTION_CLOSE_DISPLAY));
        }
        if (webView != null) {
            webView.evaluateJavascript("if(window.syncServiceState){window.syncServiceState();}", null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(batteryReceiver);
            unregisterReceiver(closeReceiver);
        } catch (Exception ignored) {}
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    public class BatteryBridge {
        @JavascriptInterface
        public int getLevel() { return batteryLevel; }

        @JavascriptInterface
        public boolean getCharging() { return isCharging; }

        @JavascriptInterface
        public float getTemperature() { return batteryTemp; }

        @JavascriptInterface
        public int getVoltage() { return batteryVoltage; }

        @JavascriptInterface
        public boolean hasOverlayPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                return Settings.canDrawOverlays(MainActivity.this);
            }
            return true;
        }

        @JavascriptInterface
        public void requestOverlayPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            }
        }

        @JavascriptInterface
        public boolean isAutoLaunchEnabled() {
            return getSharedPreferences("charging_prefs", MODE_PRIVATE)
                .getBoolean("auto_launch_enabled", true);
        }

        @JavascriptInterface
        public void setAutoLaunchEnabled(boolean enabled) {
            getSharedPreferences("charging_prefs", MODE_PRIVATE)
                .edit().putBoolean("auto_launch_enabled", enabled).apply();
            if (enabled) {
                ChargingScheduler.scheduleChargingJob(MainActivity.this);
            } else {
                ChargingScheduler.cancelChargingJob(MainActivity.this);
            }
        }

        @JavascriptInterface
        public boolean isAutoCloseEnabled() {
            return getSharedPreferences("charging_prefs", MODE_PRIVATE)
                .getBoolean("auto_close_unplugged", true);
        }

        @JavascriptInterface
        public void setAutoCloseEnabled(boolean enabled) {
            getSharedPreferences("charging_prefs", MODE_PRIVATE)
                .edit().putBoolean("auto_close_unplugged", enabled).apply();
        }

        @JavascriptInterface
        public void openScreenSaverSettings() {
            try {
                startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
            }
        }

        @JavascriptInterface
        public void closeApp() {
            runOnUiThread(() -> finish());
        }
    }
}
