package com.devarias.adbwifi;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0e1116"));
        root.setPadding(80, 60, 80, 60);

        TextView title = new TextView(this);
        title.setText("ADB WiFi — Jolion");
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#9aa4b2"));
        status.setTextSize(17);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 28, 0, 44);
        root.addView(status);

        Button btn = new Button(this);
        btn.setText("ACTIVAR ADB WIFI");
        btn.setTextSize(24);
        btn.setAllCaps(true);
        btn.setBackgroundColor(Color.parseColor("#1f6feb"));
        btn.setTextColor(Color.WHITE);
        btn.setPadding(60, 50, 60, 50);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v -> restartAdb());
        root.addView(btn);

        setContentView(root);
        showInfo(null);
    }

    private String getIp() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int ip = wm.getConnectionInfo().getIpAddress();
            if (ip == 0) return null;
            return Formatter.formatIpAddress(ip);
        } catch (Exception e) {
            return null;
        }
    }

    private void showInfo(String banner) {
        String ip = getIp();
        String s = "IP del auto: " + (ip == null ? "(sin WiFi)" : ip)
                + "\nEn la compu:  adb connect " + (ip == null ? "<IP>" : ip) + ":5555";
        if (banner != null) s = banner + "\n\n" + s;
        status.setText(s);
    }

    private void restartAdb() {
        try {
            Settings.Global.putInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0);
            showInfo("Reiniciando ADB…");
            new Handler().postDelayed(() -> {
                try {
                    Settings.Global.putInt(getContentResolver(), Settings.Global.ADB_ENABLED, 1);
                    showInfo("✓ ADB WiFi ACTIVADO");
                    Toast.makeText(this, "ADB WiFi activado", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    showInfo("ERROR: falta el permiso WRITE_SECURE_SETTINGS");
                }
            }, 1500);
        } catch (SecurityException e) {
            showInfo("ERROR: falta permiso.\nUna vez por ADB:\npm grant com.fer.adbwifi android.permission.WRITE_SECURE_SETTINGS");
        } catch (Exception e) {
            showInfo("ERROR: " + e.getMessage());
        }
    }
}
