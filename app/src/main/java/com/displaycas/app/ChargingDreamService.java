package com.displaycas.app;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.BatteryManager;
import android.service.dreams.DreamService;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class ChargingDreamService extends DreamService {

    private WebView webView;
    private int batteryLevel = 50;
    private boolean isCharging = true;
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
            batteryTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) / 10.0f;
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

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(true);
        setFullscreen(true);
        setScreenBright(false);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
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
        webView.loadUrl("file:///android_asset/index.html");
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override
    public void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        try {
            unregisterReceiver(batteryReceiver);
        } catch (Exception ignored) {}
    }
}
