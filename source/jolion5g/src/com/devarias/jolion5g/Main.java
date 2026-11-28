package com.devarias.jolion5g;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Al abrirla, pasa JOLION a 5 GHz y muestra el progreso. Si sale bien se cierra sola. */
public class Main extends Activity {
    private TextView tv, net;
    private Button retry;
    private final Handler h = new Handler();
    private volatile boolean running;
    private boolean firstCreds; // si se generó/cambió la clave, no cerrar solo: hay que poder leerla
    private final Runnable close = this::finish;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0e1116"));
        root.setPadding(48, 40, 48, 40);

        net = new TextView(this);
        net.setTextSize(22);
        net.setTextColor(Color.parseColor("#7ee787"));
        net.setPadding(0, 0, 0, 24);
        root.addView(net);
        showNet();

        tv = new TextView(this);
        tv.setTextSize(22);
        tv.setTextColor(Color.WHITE);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        retry = button("Reintentar", "#1f6feb");
        retry.setOnClickListener(v -> start(null, null));
        Button change = button("Cambiar red", "#30363d");
        change.setOnClickListener(v -> askCreds());
        LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpc.leftMargin = 32;
        Button exit = button("Cerrar", "#30363d");
        exit.setOnClickListener(v -> finish());
        row.addView(retry, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = 32;
        row.addView(change, lpc);
        row.addView(exit, lp);
        root.addView(row);
        setContentView(root);
        start(null, null);
    }

    private void showNet() {
        android.content.SharedPreferences p = Work.prefs(this);
        net.setText(p.getBoolean("creds", false)
            ? "Red: " + p.getString("ssid", "") + "    Clave: " + p.getString("pass", "")
            : "Red: (la que ya tenía el hotspot)");
    }

    private void askCreds() {
        if (running) return;
        android.content.SharedPreferences p = Work.prefs(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 0);
        EditText ssid = new EditText(this);
        ssid.setHint("Nombre de la red (SSID)");
        ssid.setText(p.getString("ssid", "JOLION"));
        EditText pass = new EditText(this);
        pass.setHint("Clave (8 a 63 caracteres)");
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        pass.setText(p.getString("pass", ""));
        box.addView(ssid);
        box.addView(pass);
        new AlertDialog.Builder(this)
            .setTitle("Red del hotspot")
            .setMessage("El teléfono va a olvidar la red una vez. Con Android Auto se reconecta solo; en DiPlay hay que cargar la clave nueva.")
            .setView(box)
            .setPositiveButton("Aplicar", (d, w) -> {
                String s1 = ssid.getText().toString().trim(), s2 = pass.getText().toString();
                if (s1.isEmpty() || s1.length() > 32 || s2.length() < 8 || s2.length() > 63) {
                    tv.setText("✗ SSID de 1 a 32 caracteres y clave de 8 a 63.\n");
                    return;
                }
                start(s1, s2);
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private Button button(String text, String color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(22);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(color));
        b.setPadding(40, 36, 40, 36);
        return b;
    }

    private void start(String ssid, String pass) {
        if (running) return;
        running = true;
        firstCreds = !Work.prefs(this).getBoolean("creds", false);
        h.removeCallbacks(close);
        retry.setEnabled(false);
        tv.setText("Jolion 5 GHz\n\n");
        new Thread(() -> {
            Work w = new Work(this, s -> h.post(() -> tv.append(s + "\n"))).initCredsIfNeeded();
            if (ssid != null) w.withCreds(ssid, pass);
            boolean ok = w.run(5000);
            h.post(() -> {
                running = false;
                showNet();
                retry.setEnabled(true);
                if (ok && ssid == null && !firstCreds) {
                    tv.append("\nSe cierra en 5 segundos…");
                    h.postDelayed(close, 5000);
                }
            });
        }).start();
    }

    @Override protected void onDestroy() {
        h.removeCallbacks(close);
        super.onDestroy();
    }
}
