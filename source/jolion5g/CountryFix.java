import android.os.IBinder;
import java.lang.reflect.Method;

/**
 * CountryFix — fija el código de país del WiFi en la central Harman gwmv2 (Android 8.1).
 *
 * Por qué: el firmware OVERSEA no trae país (no hay SIM y ro.boot.wificountrycode está vacía), y
 * SoftApManager se niega a levantar un hotspot en 5 GHz sin país. setCountryCode() es la misma
 * entrada que usa telefonía; llamada como uid system (1000) desde root, le da un país al WiFi.
 * No es persistente: se pierde al reiniciar la central.
 *
 * Uso (con root): CLASSPATH=/data/local/tmp/countryfix.dex app_process /system/bin CountryFix [get|set AR]
 */
public class CountryFix {
    public static void main(String[] a) {
        String mode = a.length > 0 ? a[0] : "get";
        if (mode.equals("diauto") || mode.equals("diplay")) { receiver(a); return; } // como root
        try {
            android.system.Os.setuid(1000); // root -> system (CONNECTIVITY_INTERNAL)
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "wifi");
            Object wifi = Class.forName("android.net.wifi.IWifiManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, b);

            System.out.println("pais antes: " + call(wifi, "getCountryCode"));
            if (mode.equals("auto")) { auto(wifi, a.length > 1 ? Integer.parseInt(a[1]) : 36); return; }
            // Pasos sueltos (cada uno en su propio proceso: al apagar el AP el sistema mata al que lo pidió)
            if (mode.equals("stop")) { cm("stopTethering").invoke(cmObj(), 0, "android"); System.out.println("stop enviado"); return; }
            if (mode.equals("start")) {
                waitAp(wifi, 11, 8000);
                cm("startTethering").invoke(cmObj(), 0, new android.os.ResultReceiver(null), false, "android");
                int st = waitAp(wifi, 13, 20000);
                System.out.println("estado AP " + st + (st == 13 ? " OK" : " FALLO"));
                return;
            }
            if (mode.equals("show") || mode.equals("creds")) {
                android.net.wifi.WifiConfiguration cur =
                    (android.net.wifi.WifiConfiguration) find(wifi, "getWifiApConfiguration").invoke(wifi);
                if (cur == null) throw new RuntimeException("sin config de hotspot");
                if (mode.equals("show")) {
                    System.out.println("ssid=" + cur.SSID);
                    System.out.println("pass=" + cur.preSharedKey);
                    return;
                }
                // creds SSID CLAVE: cambia nombre y clave (WPA2), conserva banda/canal y campos de Harman
                if (a.length < 3) throw new RuntimeException("uso: creds SSID CLAVE");
                String ssid = a[1], pass = a[2];
                if (ssid.isEmpty() || ssid.length() > 32) throw new RuntimeException("SSID de 1 a 32 caracteres");
                if (pass.length() < 8 || pass.length() > 63) throw new RuntimeException("clave de 8 a 63 caracteres");
                android.net.wifi.WifiConfiguration n = (android.net.wifi.WifiConfiguration)
                    android.net.wifi.WifiConfiguration.class.getConstructor(android.net.wifi.WifiConfiguration.class).newInstance(cur);
                n.SSID = ssid;
                n.preSharedKey = pass;
                n.allowedKeyManagement.clear();
                n.allowedKeyManagement.set(4); // KeyMgmt.WPA2_PSK
                setApConfig(wifi, n);
                System.out.println("creds OK ssid=" + ssid);
                return;
            }
            if (mode.equals("state")) { System.out.println("estado AP " + find(wifi, "getWifiApEnabledState").invoke(wifi)); return; }
            if (mode.equals("set")) {
                String cc = a.length > 1 ? a[1].toUpperCase() : "AR";
                Method set = null;
                for (Method m : wifi.getClass().getMethods())
                    if (m.getName().equals("setCountryCode")) { set = m; break; }
                if (set == null) throw new RuntimeException("este firmware no tiene setCountryCode");
                if (set.getParameterTypes().length == 2) set.invoke(wifi, cc, Boolean.TRUE);
                else set.invoke(wifi, cc);
                Thread.sleep(500);
                System.out.println("pais despues: " + call(wifi, "getCountryCode"));
            } else if (mode.equals("ap5") || mode.equals("ap2")) {
                // Cambia solo banda/canal del hotspot, conservando SSID, clave y campos de Harman.
                int band = mode.equals("ap5") ? 1 : 0;
                int ch = a.length > 1 ? Integer.parseInt(a[1]) : (band == 1 ? 36 : 6);
                android.net.wifi.WifiConfiguration cur = null;
                for (Method m : wifi.getClass().getMethods())
                    if (m.getName().equals("getWifiApConfiguration") && m.getParameterTypes().length == 0)
                        cur = (android.net.wifi.WifiConfiguration) m.invoke(wifi);
                if (cur == null) throw new RuntimeException("sin config de hotspot");
                android.net.wifi.WifiConfiguration n = (android.net.wifi.WifiConfiguration)
                    android.net.wifi.WifiConfiguration.class
                        .getConstructor(android.net.wifi.WifiConfiguration.class).newInstance(cur);
                android.net.wifi.WifiConfiguration.class.getField("apBand").setInt(n, band);
                android.net.wifi.WifiConfiguration.class.getField("apChannel").setInt(n, ch);
                Method set = null;
                for (Method m : wifi.getClass().getMethods())
                    if (m.getName().equals("setWifiApConfiguration")) { set = m; break; }
                Object r = set.getParameterTypes().length == 2 ? set.invoke(wifi, n, "android") : set.invoke(wifi, n);
                System.out.println("hotspot " + cur.SSID + " -> banda " + (band == 1 ? "5 GHz" : "2.4 GHz")
                    + " canal " + ch + " (set=" + r + "). Apaga y prende el hotspot para aplicarlo.");
            }
        } catch (Throwable t) {
            Throwable r = t;
            while (r.getCause() != null) r = r.getCause();
            System.out.println("ERROR " + r.getClass().getName() + ": " + r.getMessage());
        }
    }

    // ---- modo auto: país AR + hotspot en 5 GHz SOLO en esta sesión ----
    // Prende el AP en 5 GHz y después deja guardada la config en 2.4 GHz: así, si al próximo
    // arranque no hay país (se pierde al reiniciar), el hotspot igual levanta en 2.4 GHz.
    // Si 5 GHz no levanta, vuelve a prender en 2.4. Estados AP: 10 apagando, 11 apagado,
    // 12 prendiendo, 13 prendido, 14 falló.
    static void auto(Object wifi, int ch5) throws Throwable {
        Method setCc = find(wifi, "setCountryCode");
        if (setCc.getParameterTypes().length == 2) setCc.invoke(wifi, "AR", Boolean.TRUE); else setCc.invoke(wifi, "AR");
        Thread.sleep(500);
        System.out.println("pais: " + call(wifi, "getCountryCode"));

        android.net.wifi.WifiConfiguration cur =
            (android.net.wifi.WifiConfiguration) find(wifi, "getWifiApConfiguration").invoke(wifi);
        if (cur == null) throw new RuntimeException("sin config de hotspot");
        android.net.wifi.WifiConfiguration five = withBand(cur, 1, ch5);
        android.net.wifi.WifiConfiguration two = withBand(cur, 0, bandOf(cur) == 0 ? chOf(cur) : 6);

        setApConfig(wifi, five);
        int st = restartTethering(wifi);
        boolean ok = st == 13;
        setApConfig(wifi, two); // lo guardado queda en 2.4 para el próximo arranque
        if (ok) {
            System.out.println("OK hotspot " + cur.SSID + " en 5 GHz canal " + ch5);
        } else {
            System.out.println("5 GHz no levanto (estado " + st + "), vuelvo a 2.4 GHz");
            st = restartTethering(wifi);
            System.out.println((st == 13 ? "OK" : "FALLO") + " hotspot en 2.4 GHz (estado " + st + ")");
        }
    }

    /**
     * Copia la red del hotspot a los campos de una app receptora, que los priorizan sobre la config
     * del sistema (si quedan con la clave vieja, el teléfono no conecta).
     *   diauto SSID CLAVE [check]  -> DiAuto: settings.xml hotspot-ssid / hotspot-password
     *   diplay SSID CLAVE [check]  -> DiPlay: xcertplay_airplay.xml manual_hotspot_ssid / _passphrase
     *                                 (solo si DiPlay ya tiene hotspot manual configurado)
     * "check" solo compara. Para escribir, la app tiene que estar detenida (am force-stop).
     * Corre como root: los datos de esas apps no son accesibles para system.
     */
    static void receiver(String[] a) {
        boolean diplay = a[0].equals("diplay");
        String f = diplay
            ? "/data/data/com.shilapi.xcertplay/shared_prefs/xcertplay_airplay.xml"
            : "/data/data/com.andrerinas.headunitrevived/shared_prefs/settings.xml";
        String kSsid = diplay ? "manual_hotspot_ssid" : "hotspot-ssid";
        String kPass = diplay ? "manual_hotspot_passphrase" : "hotspot-password";
        String tag = a[0];
        try {
            java.io.File file = new java.io.File(f);
            if (!file.exists()) { System.out.println(tag + ": no instalado o sin config"); return; }
            String x = new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8");
            if (diplay && !x.contains("name=\"" + kSsid + "\"")) { System.out.println(tag + ": sin hotspot manual"); return; }
            String y = putString(putString(x, kSsid, a[1]), kPass, a[2]);
            if (a.length > 3 && a[3].equals("check")) {
                System.out.println(tag + (y.equals(x) ? " igual" : " distinto"));
                return;
            }
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(file)) { o.write(y.getBytes("UTF-8")); }
            System.out.println(tag + " OK");
        } catch (Throwable t) {
            System.out.println(tag + " ERROR " + t);
        }
    }

    static String putString(String xml, String name, String value) {
        String v = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;");
        String line = "<string name=\"" + name + "\">" + v + "</string>";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
            "<string name=\"" + java.util.regex.Pattern.quote(name) + "\"(?:\\s*/>|>[^<]*</string>)");
        java.util.regex.Matcher m = p.matcher(xml);
        if (m.find()) return xml.substring(0, m.start()) + line + xml.substring(m.end());
        int end = xml.lastIndexOf("</map>");
        return xml.substring(0, end) + "    " + line + "\n" + xml.substring(end);
    }

    static Object cmObj() throws Throwable {
        IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
            .getMethod("getService", String.class).invoke(null, "connectivity");
        return Class.forName("android.net.IConnectivityManager$Stub")
            .getMethod("asInterface", IBinder.class).invoke(null, b);
    }
    static Method cm(String name) throws Throwable { return find(cmObj(), name); }

    static int restartTethering(Object wifi) throws Throwable {
        IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
            .getMethod("getService", String.class).invoke(null, "connectivity");
        Object cm = Class.forName("android.net.IConnectivityManager$Stub")
            .getMethod("asInterface", IBinder.class).invoke(null, b);
        find(cm, "stopTethering").invoke(cm, 0, "android");
        waitAp(wifi, 11, 10000);
        Thread.sleep(800);
        find(cm, "startTethering").invoke(cm, 0, new android.os.ResultReceiver(null), false, "android");
        return waitAp(wifi, 13, 20000);
    }

    static int waitAp(Object wifi, int want, long ms) throws Throwable {
        Method m = find(wifi, "getWifiApEnabledState");
        long end = System.currentTimeMillis() + ms;
        int st = (Integer) m.invoke(wifi);
        while (st != want && System.currentTimeMillis() < end) {
            if (want == 13 && st == 14) break;
            Thread.sleep(300);
            st = (Integer) m.invoke(wifi);
        }
        return st;
    }

    static android.net.wifi.WifiConfiguration withBand(android.net.wifi.WifiConfiguration cur, int band, int ch) throws Throwable {
        android.net.wifi.WifiConfiguration n = (android.net.wifi.WifiConfiguration)
            android.net.wifi.WifiConfiguration.class.getConstructor(android.net.wifi.WifiConfiguration.class).newInstance(cur);
        android.net.wifi.WifiConfiguration.class.getField("apBand").setInt(n, band);
        android.net.wifi.WifiConfiguration.class.getField("apChannel").setInt(n, ch);
        return n;
    }
    static int bandOf(android.net.wifi.WifiConfiguration c) throws Throwable { return android.net.wifi.WifiConfiguration.class.getField("apBand").getInt(c); }
    static int chOf(android.net.wifi.WifiConfiguration c) throws Throwable { return android.net.wifi.WifiConfiguration.class.getField("apChannel").getInt(c); }

    static void setApConfig(Object wifi, android.net.wifi.WifiConfiguration c) throws Throwable {
        Method set = find(wifi, "setWifiApConfiguration");
        if (set.getParameterTypes().length == 2) set.invoke(wifi, c, "android"); else set.invoke(wifi, c);
    }

    static Method find(Object o, String name) {
        for (Method m : o.getClass().getMethods()) if (m.getName().equals(name)) return m;
        throw new RuntimeException("no existe " + name);
    }

    static Object call(Object o, String name) {
        try {
            for (Method m : o.getClass().getMethods())
                if (m.getName().equals(name) && m.getParameterTypes().length == 0) return m.invoke(o);
            return "(sin " + name + ")";
        } catch (Throwable t) { return "(error " + t + ")"; }
    }
}
