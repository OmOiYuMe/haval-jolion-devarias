package com.omoiyume.jolion5g;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

/** Al arrancar la central: espera a que el hotspot esté arriba y lo pasa a 5 GHz. */
public class Svc extends Service {
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("j5", "Jolion 5 GHz", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "j5")
            .setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("Pasando JOLION a 5 GHz…").build());
        new Thread(() -> {
            Work w = new Work(this, s -> Log.i("Jolion5G", s));
            try { w.waitAp(Work.AP_ENABLED, 2000); } catch (InterruptedException ignored) { }
            // Al bootear la central apaga la depuración por su cuenta y puede cortar la conexión ADB
            // a mitad de camino (Broken pipe). Todos los pasos se pueden repetir: reintentar.
            for (int i = 1; i <= 3; i++) {
                if (w.run(3000)) break;
                Log.i("Jolion5G", "Intento " + i + " falló, reintento en 5 s");
                try { Thread.sleep(5000); } catch (InterruptedException ignored) { }
            }
            stopForeground(true);
            stopSelf();
        }).start();
        return START_NOT_STICKY;
    }
}
