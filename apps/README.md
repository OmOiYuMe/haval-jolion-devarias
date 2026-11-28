# Apps

Apps compiladas y firmadas, listas para instalar en la central.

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

## `jolion5g.apk` — Jolion 5 GHz · `com.devarias.jolion5g`
Pone el hotspot JOLION en **5 GHz** en cada arranque (para Android Auto 1080p / CarPlay más fluido), sin terminal. Usa el ADB de la propia central + root hkey para fijar el código de país (el firmware OVERSEA no trae, y se pierde al reiniciar). Deja guardado 2.4 GHz como red de seguridad. **Cubre lo que hacen ADB WiFi y ApFix** (reactiva ADB al arrancar y deja el hotspot persistente en 2.4 GHz). Pone una clave aleatoria al hotspot (cambiable desde la app) y la copia a DiAuto/DiPlay. Con CarPlay en 5 GHz todavía no está probado. Detalle e instalación en [`android-auto/README.md`, sección 5](../android-auto/README.md). Una vez por ADB:
```bash
adb shell pm grant com.devarias.jolion5g android.permission.WRITE_SECURE_SETTINGS
adb shell setprop persist.adb.tcp.port 5555
```

## `ajustes-android.apk` — Ajustes Android · `com.devarias.settingsshortcut`
Un ícono en el menú de apps que abre los **Ajustes de Android** completos (`com.android.settings`), los mismos que se abren con `am start --user 0 com.android.settings` desde GWMV2Terminal. Sirve para entrar a WiFi, Hotspot, Apps u Opciones de desarrollador sin pasar por el menú de ingeniería. No pide permisos: abre los Ajustes y se cierra. Fuente en [`source/settings_shortcut`](../source/settings_shortcut).

## Desinstalar
```bash
adb shell pm uninstall com.devarias.adbwifi
adb shell pm uninstall com.devarias.tablero
adb shell pm uninstall com.devarias.jolion5g
adb shell pm uninstall com.devarias.settingsshortcut
```
