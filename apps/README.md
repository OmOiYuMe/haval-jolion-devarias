# Apps

Dos apps compiladas y firmadas, listas para instalar en la central.

## Instalar (con ADB ya conectado)

En esta central el `adb install` directo a veces lo corta el sistema (`error: closed`). El método que funciona siempre es empujar el APK y correr `pm install` con `sh` (ver punto 5 del README principal):

```bash
# 1) empujar el apk
adb push tablero.apk /sdcard/Download/tablero.apk

# 2) archivo instalar.sh con una línea:
#    pm install -r -g /sdcard/Download/tablero.apk
adb push instalar.sh /data/local/tmp/instalar.sh
adb shell sh /data/local/tmp/instalar.sh     # "Success" = instalada
```

## `adbwifi.apk` — Botón de ADB WiFi · `com.devarias.adbwifi`
Reactiva la Depuración USB (`adb_enabled`) de un toque, porque la central la desactiva en cada arranque. Necesita el permiso `WRITE_SECURE_SETTINGS`, que se otorga una vez por ADB:
```bash
adb shell pm grant com.devarias.adbwifi android.permission.WRITE_SECURE_SETTINGS
```

## `tablero.apk` — Tablero · `com.devarias.tablero`
Relojes con datos reales del auto (agua/refrigerante, aceite, RPM, velocidad, nafta). Lee el `CarSensorManager` del sistema por reflexión. Algunos sensores piden permisos de auto (`android.car.permission.*`) que se otorgan por ADB con root.

## Desinstalar
```bash
adb shell pm uninstall com.devarias.adbwifi
adb shell pm uninstall com.devarias.tablero
```
