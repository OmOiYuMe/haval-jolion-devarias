import android.net.wifi.WifiConfiguration;
import android.os.IBinder;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

// Setea la config del SoftAP del auto con un CANAL FIJO 2.4GHz (evita el bug
// "get_channel when STA is not connected" del driver Marvell).
// Uso:  CLASSPATH=apcfg.dex app_process /system/bin ApConfig [ssid] [pass] [band] [chan]
public class ApConfig {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("writefile")) { writeFile(args); return; }
        try {
            String ssid = args.length > 0 ? args[0] : "jolionCP";
            String pass = args.length > 1 ? args[1] : "carplay123";
            int band    = args.length > 2 ? Integer.parseInt(args[2]) : 0; // 0 = 2.4GHz
            int chan    = args.length > 3 ? Integer.parseInt(args[3]) : 6;

            IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "wifi");
            Object wifi = Class.forName("android.net.wifi.IWifiManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, b);

            WifiConfiguration c = new WifiConfiguration();
            c.SSID = ssid;
            c.preSharedKey = pass;
            c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
            try { Field f = WifiConfiguration.class.getField("apBand");    f.setInt(c, band); } catch (Exception e) { System.out.println("no apBand: " + e); }
            try { Field f = WifiConfiguration.class.getField("apChannel"); f.setInt(c, chan); } catch (Exception e) { System.out.println("no apChannel: " + e); }

            Method set = null;
            for (Method m : wifi.getClass().getMethods())
                if (m.getName().equals("setWifiApConfiguration")) { set = m; break; }
            if (set == null) { System.out.println("ERROR: no setWifiApConfiguration"); return; }
            Object res = (set.getParameterTypes().length == 2)
                ? set.invoke(wifi, c, "com.android.shell")
                : set.invoke(wifi, c);
            System.out.println("AP_CONFIG_SET band=" + band + " chan=" + chan + " ssid=" + ssid + " res=" + res);

            for (Method m : wifi.getClass().getMethods())
                if (m.getName().equals("getWifiApConfiguration") && m.getParameterTypes().length == 0) {
                    Object got = m.invoke(wifi);
                    Field fb = WifiConfiguration.class.getField("apBand");
                    Field fc = WifiConfiguration.class.getField("apChannel");
                    System.out.println("READBACK ssid=" + ((WifiConfiguration) got).SSID
                        + " band=" + fb.getInt(got) + " chan=" + fc.getInt(got));
                    break;
                }
        } catch (Throwable t) {
            Throwable r = t;
            while (r instanceof java.lang.reflect.InvocationTargetException && r.getCause() != null) r = r.getCause();
            System.out.println("ERROR " + r.getClass().getName() + ": " + r.getMessage());
        }
    }

    // Escribe /data/misc/wifi/softap.conf directamente (sin API => sin chequeo de permiso).
    // Formato AOSP O (version 2): int ver, UTF ssid, int apBand, int apChannel, int authType, [UTF psk]
    // Uso: ... ApConfig writefile <path> <ssid> <pass> <band> <chan> <ver>
    private static void writeFile(String[] a) {
        String path = a.length > 1 ? a[1] : "/data/misc/wifi/softap.conf";
        String ssid = a.length > 2 ? a[2] : "jolionCP";
        String pass = a.length > 3 ? a[3] : "carplay123";
        int band    = a.length > 4 ? Integer.parseInt(a[4]) : 0;
        int chan    = a.length > 5 ? Integer.parseInt(a[5]) : 6;
        int ver     = a.length > 6 ? Integer.parseInt(a[6]) : 2;
        try {
            java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.FileOutputStream(path));
            o.writeInt(ver);
            o.writeUTF(ssid);
            o.writeInt(band);
            o.writeInt(chan);
            o.writeInt(1); // getAuthType WPA_PSK (WPA2-PSK usa este valor en AOSP)
            o.writeUTF(pass);
            o.close();
            System.out.println("WROTE " + path + " ver=" + ver + " ssid=" + ssid + " band=" + band + " chan=" + chan);
        } catch (Throwable t) {
            System.out.println("ERROR write " + t);
        }
    }
}
