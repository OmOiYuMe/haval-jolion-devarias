import android.net.wifi.WifiConfiguration;
import android.os.IBinder;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * ApFix — fix quirurgico del SoftAP en la central Harman gwmv2 (Android 8.1).
 *
 * CAUSA RAIZ (verificada en el codigo descompilado de wifi-service):
 *  1) Harman cambio el default de WifiConfiguration.apBand a 1 (5 GHz) para su CarPlay nativo.
 *  2) SoftApManager.startSoftAp aborta si apBand==1 y el pais esta vacio
 *     ("Invalid country code, required for setting up soft ap in 5GHz").
 *  3) El pais solo sale de telefonia (la central no tiene SIM) o de ro.boot.wificountrycode
 *     (vacia en el build OVERSEA). Settings wifi_country_code NO se usa.
 *  => Con apBand=0 (2.4 GHz) no hay chequeo de pais y el AP arranca.
 *
 * Se ejecuta como root via app_process y baja a uid 1000 (system) para que el framework
 * acepte get/setWifiApConfiguration (exige OVERRIDE_WIFI_CONFIG). El framework escribe
 * softap.conf con SU formato extendido (persistente) y actualiza la config en memoria.
 *
 * Uso: CLASSPATH=apfix.dex app_process /system/bin ApFix dump
 *      CLASSPATH=apfix.dex app_process /system/bin ApFix fix [ssid] [pass] [canal]
 *      CLASSPATH=apfix.dex app_process /system/bin ApFix restore5g      (vuelve a 5 GHz)
 */
public class ApFix {
    static Object wifi;

    public static void main(String[] a) {
        String mode = a.length > 0 ? a[0] : "dump";
        try {
            android.system.Os.setuid(1000); // root -> system
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "wifi");
            wifi = Class.forName("android.net.wifi.IWifiManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, b);

            WifiConfiguration cur = get();
            System.out.println("=== CONFIG ACTUAL (backup) ===");
            print(cur);
            if (mode.equals("dump")) return;

            WifiConfiguration n = new WifiConfiguration(cur); // copia: conserva campos Harman
            if (mode.equals("fix")) {
                n.SSID = a.length > 1 ? a[1] : "jolionCP";
                n.preSharedKey = a.length > 2 ? a[2] : "carplay123";
                setInt(n, "apBand", 0);                                   // 2.4 GHz
                setInt(n, "apChannel", a.length > 3 ? Integer.parseInt(a[3]) : 6);
            } else if (mode.equals("restore5g")) {
                setInt(n, "apBand", 1);
                setInt(n, "apChannel", 0);
            }
            n.allowedKeyManagement.clear();
            n.allowedKeyManagement.set(4); // WPA2_PSK (como el default de Harman)

            Method set = null;
            for (Method m : wifi.getClass().getMethods())
                if (m.getName().equals("setWifiApConfiguration")) { set = m; break; }
            Object r = set.getParameterTypes().length == 2 ? set.invoke(wifi, n, "android") : set.invoke(wifi, n);
            System.out.println("=== setWifiApConfiguration -> " + r + " ===");

            System.out.println("=== CONFIG NUEVA (releida del framework) ===");
            print(get());
        } catch (Throwable t) {
            Throwable r = t;
            while (r.getCause() != null) r = r.getCause();
            System.out.println("ERROR " + r.getClass().getName() + ": " + r.getMessage());
        }
    }

    static WifiConfiguration get() throws Exception {
        for (Method m : wifi.getClass().getMethods())
            if (m.getName().equals("getWifiApConfiguration") && m.getParameterTypes().length == 0)
                return (WifiConfiguration) m.invoke(wifi);
        throw new RuntimeException("sin getWifiApConfiguration");
    }

    static void setInt(Object o, String f, int v) throws Exception {
        WifiConfiguration.class.getField(f).setInt(o, v);
    }

    static void print(WifiConfiguration c) {
        String auth = "?";
        try { auth = String.valueOf(WifiConfiguration.class.getMethod("getAuthType").invoke(c)); } catch (Throwable t) {}
        System.out.println("  SSID=" + c.SSID + "  authType=" + auth + "  psk=" + c.preSharedKey);
        for (String f : new String[]{"apBand", "apChannel", "agoSSIDPrefix", "p2pDeviceName",
                "AgoPreSharedKey", "agoBand", "allowedNumOfStationsToAP", "allowedNumOfStationsToAGO", "isHotspotOnAGO"}) {
            try { System.out.println("  " + f + "=" + WifiConfiguration.class.getField(f).get(c)); }
            catch (Throwable t) { System.out.println("  " + f + " -> n/a"); }
        }
        try {
            byte[] ie = (byte[]) WifiConfiguration.class.getField("vendorIEBuffer").get(c);
            System.out.println("  vendorIEBuffer=" + (ie == null ? "null" : ie.length + " bytes"));
        } catch (Throwable t) { System.out.println("  vendorIEBuffer -> n/a"); }
    }
}
