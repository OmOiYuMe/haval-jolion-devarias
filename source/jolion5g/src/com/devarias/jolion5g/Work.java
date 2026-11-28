package com.devarias.jolion5g;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.IBinder;
import android.os.ResultReceiver;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Pasa el hotspot JOLION a 5 GHz (para Android Auto 1080p) sin intervención.
 *
 * Por qué así: el firmware OVERSEA no tiene código de país y sin país Android no levanta un AP
 * en 5 GHz. El país solo lo puede fijar "system", y se pierde al reiniciar. Entonces:
 *  1. por ADB local (127.0.0.1:5555) + root hkey: país AR, banda 5 GHz y se apaga el hotspot
 *     (el sistema mata los procesos sueltos de ADB al apagar el AP, por eso no lo prende ADB);
 *  2. esta app prende el hotspot (permiso "modificar ajustes", igual que Ajustes);
 *  3. se deja GUARDADO 2.4 GHz, así tras un reinicio sin país el hotspot igual levanta.
 *  Si 5 GHz no levanta, se vuelve a prender en 2.4.
 */
class Work {
    interface Log { void line(String s); }

    static final String DEX = "/data/local/tmp/countryfix.dex";
    static final String CF = "CLASSPATH=" + DEX + " app_process /system/bin CountryFix ";
    static final String HKEY = "setprop service.adb.root.hkey $(printf \"%sHarman@SH--\" \"$(getprop ro.serialno)\" | md5sum | cut -d\" \" -f1)";
    static final int AP_DISABLED = 11, AP_ENABLED = 13, AP_FAILED = 14;

    private final Context ctx;
    private final Log log;
    private Adb adb;
    private String newSsid, newPass;   // red pedida por el usuario ("Cambiar red"), o null
    private boolean initCreds;         // primera vez desde la pantalla: generar clave aleatoria

    Work(Context ctx, Log log) { this.ctx = ctx; this.log = log; }

    /** Cambiar nombre/clave del hotspot en esta corrida. */
    Work withCreds(String ssid, String pass) { newSsid = ssid; newPass = pass; return this; }

    /** Si el hotspot nunca pasó por la app, ponerle una clave aleatoria (solo desde la pantalla). */
    Work initCredsIfNeeded() { initCreds = true; return this; }

    static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("j5", Context.MODE_PRIVATE); }

    boolean run(long adbWaitMs) {
        try {
            log.line("Conectando a ADB local...");
            adb = connect(adbWaitMs);
            if (adb == null && restartAdb()) {
                // Igual que el botón ADB WiFi de devarias: apagar/prender la depuración reinicia adbd,
                // y al arrancar toma persist.adb.tcp.port (al bootear a veces no lo toma).
                log.line("Reiniciando ADB...");
                adb = connect(20000);
            }
            if (adb == null) {
                log.line("✗ ADB por red no está activo.\nEn GWMV2Terminal:\n  setprop service.adb.tcp.port 5555\n  setprop ctl.restart adbd\ny tocá Reintentar.");
                return false;
            }
            if (!canWriteSecure()) sh("pm grant " + ctx.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS");
            if (!adb.shell("id", 5000).contains("uid=0")) {
                log.line("Activando root...");
                adb.shell(HKEY, 5000);
                adb.exec("root:", 5000);
                adb.close();
                Thread.sleep(3000);
                adb = connect(30000);
                if (adb == null || !adb.shell("id", 5000).contains("uid=0")) { log.line("✗ No se pudo activar root"); return false; }
            }
            log.line("Root OK");

            File f = new File(ctx.getFilesDir(), "countryfix.dex");
            try (InputStream i = ctx.getAssets().open("countryfix.dex"); OutputStream o = new FileOutputStream(f)) {
                byte[] b = new byte[8192]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n);
            }
            sh("cp " + f.getAbsolutePath() + " " + DEX + " && chmod 644 " + DEX);
            sh("appops set " + ctx.getPackageName() + " WRITE_SETTINGS allow");

            applyCreds();
            syncReceivers();
            log.line(last(sh(CF + "set AR")));
            sh(CF + "ap5 36");
            log.line("Reiniciando hotspot en 5 GHz...");
            sh(CF + "stop");
            int st = restartFromApp();
            // guardado = 2.4 GHz para el próximo arranque (no corta el AP que está andando)
            String saved = sh(CF + "ap2 6");
            if (!saved.contains("2.4 GHz")) saved = sh(CF + "ap2 6");
            log.line(saved.contains("2.4 GHz") ? "Guardado 2.4 GHz para el próximo arranque" : "⚠ No pude guardar 2.4 GHz: " + last(saved));
            if (st == AP_ENABLED) {
                log.line("✓ JOLION en 5 GHz (Android Auto / CarPlay inalámbrico).");
                return true;
            }
            log.line("5 GHz no levantó (estado " + st + "). Vuelvo a 2.4 GHz...");
            sh(CF + "stop");
            st = restartFromApp();
            log.line(st == AP_ENABLED ? "✓ JOLION en 2.4 GHz (más lento: en Android Auto usá 720p)" : "✗ El hotspot no levantó: prendelo desde Ajustes");
            return false;
        } catch (Throwable t) {
            log.line("✗ Error: " + t);
            return false;
        } finally {
            if (adb != null) adb.close();
        }
    }

    /**
     * Nombre y clave del hotspot. Con root ADB abierto en JOLION, la clave del hotspot es lo único
     * que protege la central: nunca una clave fija/pública. La primera vez se genera una aleatoria.
     * La clave no se escribe en logcat (Log solo muestra el SSID).
     */
    private void applyCreds() throws Exception {
        android.content.SharedPreferences p = prefs(ctx);
        String ssid = newSsid, pass = newPass;
        if (ssid == null && initCreds && !p.getBoolean("creds", false)) {
            String cur = sh(CF + "show");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("ssid=(.*)").matcher(cur);
            ssid = m.find() ? m.group(1).trim().replaceAll("^\"|\"$", "") : "";
            if (ssid.isEmpty() || ssid.equals("null")) ssid = "JOLION";
            pass = randomPass();
            log.line("Primera vez: clave nueva aleatoria para el hotspot");
        }
        if (ssid == null || pass == null) return;
        String r = sh(CF + "creds " + q(ssid) + " " + q(pass));
        if (r.contains("creds OK")) {
            p.edit().putBoolean("creds", true).putString("ssid", ssid).putString("pass", pass).apply();
            log.line("Red: " + ssid + " (clave cambiada)");
        } else {
            log.line("⚠ No pude cambiar la red: " + last(r));
        }
    }

    /**
     * DiAuto y DiPlay usan sus propios campos de hotspot antes que los del sistema: si no coinciden
     * con la red actual (clave cambiada, o app reinstalada después), el teléfono no conecta. Se
     * comparan en cada corrida y solo si difieren se detiene esa app y se reescriben.
     */
    private void syncReceivers() throws Exception {
        android.content.SharedPreferences p = prefs(ctx);
        if (!p.getBoolean("creds", false)) return;
        String ssid = p.getString("ssid", ""), pass = p.getString("pass", "");
        String[][] apps = {
            {"diauto", "com.andrerinas.headunitrevived", "DiAuto"},
            {"diplay", "com.shilapi.xcertplay", "DiPlay"},
        };
        for (String[] app : apps) {
            String c = sh(CF + app[0] + " " + q(ssid) + " " + q(pass) + " check");
            if (!c.contains(app[0] + " distinto")) continue; // igual, no instalada o sin hotspot manual
            sh("am force-stop " + app[1]);
            String d = sh(CF + app[0] + " " + q(ssid) + " " + q(pass));
            log.line(d.contains(app[0] + " OK") ? app[2] + " actualizado con la red actual"
                : "⚠ No pude actualizar " + app[2] + ": " + last(d) + " (cargá la clave a mano)");
        }
    }

    /** "jolion-" + 12 minúsculas al azar en grupos de 4 (ej. jolion-kbsr-vnxy-tqnh), ~55 bits. */
    private static String randomPass() {
        String abc = "abcdefghijkmnpqrstuvwxyz"; // sin l ni o
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder b = new StringBuilder("jolion-");
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) b.append('-');
            b.append(abc.charAt(r.nextInt(abc.length())));
        }
        return b.toString();
    }

    /** Comillas simples para el shell. */
    private static String q(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    private boolean canWriteSecure() {
        return ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
            == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** Apaga y prende "depuración USB": reinicia adbd. Necesita WRITE_SECURE_SETTINGS. */
    private boolean restartAdb() {
        if (!canWriteSecure()) return false;
        try {
            android.content.ContentResolver cr = ctx.getContentResolver();
            android.provider.Settings.Global.putInt(cr, android.provider.Settings.Global.ADB_ENABLED, 0);
            Thread.sleep(1500);
            android.provider.Settings.Global.putInt(cr, android.provider.Settings.Global.ADB_ENABLED, 1);
            Thread.sleep(2000);
            return true;
        } catch (Exception e) { return false; }
    }

    private String sh(String cmd) throws Exception {
        try {
            return adb.shell(cmd, 15000);
        } catch (Exception e) { // la sesión pudo caerse al apagar el AP: reconectar y reintentar
            adb.close();
            adb = connect(15000);
            if (adb == null) throw e;
            return cmd.endsWith("stop") ? "" : adb.shell(cmd, 15000);
        }
    }

    private Adb connect(long waitMs) throws InterruptedException {
        long end = System.currentTimeMillis() + waitMs;
        do {
            try { return Adb.connect("127.0.0.1", 5555); } catch (Exception e) { Thread.sleep(1500); }
        } while (System.currentTimeMillis() < end);
        return null;
    }

    private int restartFromApp() throws Exception {
        waitAp(AP_DISABLED, 8000);
        Thread.sleep(800);
        IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
            .getMethod("getService", String.class).invoke(null, "connectivity");
        Object cm = Class.forName("android.net.IConnectivityManager$Stub")
            .getMethod("asInterface", IBinder.class).invoke(null, b);
        cm.getClass().getMethod("startTethering", int.class, ResultReceiver.class, boolean.class, String.class)
            .invoke(cm, 0, new ResultReceiver(null), false, ctx.getPackageName());
        return waitAp(AP_ENABLED, 20000);
    }

    int apState() {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return (Integer) WifiManager.class.getMethod("getWifiApState").invoke(wm);
        } catch (Exception e) { return -1; }
    }

    int waitAp(int want, long ms) throws InterruptedException {
        long end = System.currentTimeMillis() + ms;
        int st = apState();
        while (st != want && System.currentTimeMillis() < end) {
            if (want == AP_ENABLED && st == AP_FAILED) break;
            Thread.sleep(300);
            st = apState();
        }
        return st;
    }

    private static String last(String s) {
        s = s.trim(); int i = s.lastIndexOf('\n'); return i < 0 ? s : s.substring(i + 1);
    }
}
