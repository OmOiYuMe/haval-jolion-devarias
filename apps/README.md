# Apps

Dos apps propias, compiladas y firmadas, listas para instalar en la central.

## Instalar (con ADB ya conectado)

En esta central el `adb install` directo a veces lo bloquea el sistema (da `error: closed`). El truco que funciona siempre es empujar el APK y correr `pm install` con `sh`:

```bash
# 1) empujar el apk al auto
adb push adbwifi.apk /sdcard/Download/adbwifi.apk

# 2) crear un archivo instalar.sh con esta única línea:
#    pm install -r -g /sdcard/Download/adbwifi.apk
adb push instalar.sh /data/local/tmp/instalar.sh
adb shell sh /data/local/tmp/instalar.sh
```

Si dice **Success**, ya está en el menú de apps. Para la otra app, igual pero con `tablero.apk`.

## `adbwifi.apk` — Botón de ADB WiFi
Reactiva la depuración USB (`adb_enabled`) de un toque. Útil porque la central la desactiva en cada arranque.
Necesita el permiso `WRITE_SECURE_SETTINGS`, que se otorga una vez por ADB:
```bash
adb shell pm grant com.fer.adbwifi android.permission.WRITE_SECURE_SETTINGS
```

## `tablero.apk` — Tablero (byferarias)
Relojes con datos reales del auto (agua, aceite, RPM, velocidad, nafta). Lee el `CarSensorManager` del sistema.
Algunos sensores requieren permisos de auto que se otorgan por ADB (`android.car.permission.*`).

## Desinstalar
```bash
adb shell pm uninstall com.fer.adbwifi
adb shell pm uninstall com.ferarias.tablero
```
