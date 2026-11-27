import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

// Vuelca los nombres reales de los tipos de sensor del auto (definitivo, no adivinado).
public class SensorNames {
    public static void main(String[] a) {
        String[] classes = {
            "android.car.hardware.CarSensorManager",
            "android.car.hardware.property.CarPropertyManager",
            "android.car.VehiclePropertyIds"
        };
        for (String cn : classes) {
            try {
                Class<?> c = Class.forName(cn);
                System.out.println("=== " + cn + " ===");
                for (Field f : c.getFields()) {
                    if (Modifier.isStatic(f.getModifiers()) && f.getType() == int.class
                        && (f.getName().startsWith("SENSOR_TYPE") || cn.endsWith("VehiclePropertyIds"))) {
                        System.out.println(f.getInt(null) + " = " + f.getName());
                    }
                }
            } catch (Throwable t) {
                System.out.println("=== " + cn + " NO DISPONIBLE: " + t.getClass().getSimpleName() + " ===");
            }
        }
    }
}
