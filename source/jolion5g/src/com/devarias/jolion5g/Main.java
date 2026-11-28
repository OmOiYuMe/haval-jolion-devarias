package com.devarias.jolion5g;

import android.app.Activity;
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
    private TextView tv;
    private Button retry;
    private final Handler h = new Handler();
    private volatile boolean running;
    private final Runnable close = this::finish;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0e1116"));
        root.setPadding(48, 40, 48, 40);

        tv = new TextView(this);
        tv.setTextSize(22);
        tv.setTextColor(Color.WHITE);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        retry = button("Reintentar", "#1f6feb");
        retry.setOnClickListener(v -> start());
        Button exit = button("Cerrar", "#30363d");
        exit.setOnClickListener(v -> finish());
        row.addView(retry, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = 32;
        row.addView(exit, lp);
        root.addView(row);
        setContentView(root);
        start();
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

    private void start() {
        if (running) return;
        running = true;
        h.removeCallbacks(close);
        retry.setEnabled(false);
        tv.setText("Jolion 5 GHz\n\n");
        new Thread(() -> {
            boolean ok = new Work(this, s -> h.post(() -> tv.append(s + "\n"))).run(5000);
            h.post(() -> {
                running = false;
                retry.setEnabled(true);
                if (ok) {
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
