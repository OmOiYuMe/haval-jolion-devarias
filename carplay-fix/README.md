# CarPlay inalámbrico — qué hubo que hacer (conclusiones)

Esto documenta **todo lo que hubo que hacer** para tener CarPlay inalámbrico andando, y **lo que todavía falta** para el modo nativo. No entra en el reversing interno: son las **conclusiones y los parches**.

---

## El problema
La central soporta CarPlay inalámbrico, pero **el hotspot del auto (SoftAP) no levantaba**, así que el iPhone nunca se enganchaba.

## La causa (conclusión)
Harman dejó el hotspot configurado en **5 GHz**, y este firmware (OVERSEA) **no trae "código de país"**. El sistema **exige país para armar un hotspot en 5 GHz** → como está vacío, **aborta** y el hotspot nunca arranca.
El `wifi_country_code` de los Ajustes **no sirve** para esto (lo probamos): el país solo lo toma de la SIM (no hay) o de una propiedad de fábrica que viene vacía.

## La solución actual: app Jolion 5 GHz
La app [Jolion 5 GHz](../android-auto/README.md#5-hotspot-en-5-ghz-automático-app-jolion-5-ghz) ataca la causa de frente: **fija el país en cada arranque** y levanta el hotspot en **5 GHz** (más fluido que 2.4 GHz), dejando 2.4 GHz guardado como red de seguridad. En vez de una clave fija, pone una aleatoria (o la que elijas) y la copia sola a DiPlay si tiene hotspot manual configurado. Instalación en el link. **Es lo recomendado.**

Lo que sigue (ApFix, 2.4 GHz) es el **método manual anterior**. Queda documentado porque explica la causa y sirve si no querés dejar ADB por red abierto, que Jolion 5 GHz necesita.

## El parche anterior: pasar a 2.4 GHz
**Pasar el hotspot de 5 GHz a 2.4 GHz** (`apBand = 0`). En 2.4 GHz **no se pide país**, así que el hotspot levanta y CarPlay engancha.

Esto lo hace el programita `ApFix` (en esta carpeta), que corre con **root** y cambia la banda de forma **limpia y persistente** (conserva el resto de la config de Harman y sobrevive reinicios). Es **reversible** (`restore5g`).

### Paso 1 — compilar `ApFix` a `.dex` (en la notebook)
Con las build-tools de Android (ajustá las rutas):
```bash
javac --release 8 -classpath android.jar ApFix.java -d out
d8 --release --lib android.jar --min-api 24 --output out out/ApFix.class
mv out/classes.dex apfix.dex
```

### Paso 2 — correrlo en la central (con root ya activo)
```bash
adb push apfix.dex /data/local/tmp/apfix.dex

# ver la config actual (backup, por las dudas):
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix dump"

# aplicar el fix: SSID, clave y canal del hotspot
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix fix jolionCP carplay123 6"

# (si alguna vez querés volver a 5 GHz)
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix restore5g"
```
Internamente baja de root a usuario `system` para que el framework acepte el cambio y lo escriba en `softap.conf` (por eso queda persistente). Verificado: tras reiniciar, el hotspot sigue en 2.4 GHz.

### Paso 3 — configurar DiPlay (el receptor CarPlay)
Instalá [DiPlay](https://github.com/shihabal3amri/DiPlay) (APK x86_64/universal, con el truco del `sh` del README principal) y en la pantalla:
1. Modo **"Hotspot del auto" (SoftAP)**.
2. Cargá el **SSID, la contraseña y el cifrado EXACTOS** del hotspot (los mismos que pusiste en el `ApFix fix`: `jolionCP` / `carplay123`, WPA2).
3. Activá **"Pantalla completa Harman (experimental)"**.
4. En el iPhone: Bluetooth ON, emparejás cuando DiPlay lo pide, y aceptás el permiso de **"VPN local"** (es el túnel de CarPlay).

### Paso 4 — que el WiFi no se pelee (importante)
La central tiene **una sola radio WiFi**. Si DiPlay queda en modo "auto" reintentando el hotspot cada pocos segundos, **se pelea con el WiFi normal** y el módulo se prende y apaga solo. Conclusión: dejá DiPlay en modo **manual / opt-in** (que **no** reintente el tethering solo), y lo activás vos cuando vas a usar CarPlay. Así deja de cortarse.

## Resultado
**Funciona.** Con ApFix (2.4 GHz), en casa o zonas con mucho WiFi va **más lento** porque 2.4 GHz se satura; andando en la calle va **más fluido**. Con Jolion 5 GHz se evita esa saturación. Es la misma pantalla de CarPlay de Apple.

---

## ⏳ Lo que TODAVÍA falta: CarPlay NATIVO

Lo de arriba es CarPlay **vía DiPlay** (una app que hace de receptor). El **CarPlay nativo** (el de fábrica, sin app intermedia, más rápido) **está en el firmware pero apagado** por un interruptor de software: el recurso **`onlyUSBCarPlay = true`** (que fuerza a que CarPlay sea solo por cable).

Para prenderlo de verdad hay **dos caminos**, los dos **pendientes de hacer andar**:

1. **Overlay en `/data`** (sin flashear): poner un overlay que ponga `onlyUSBCarPlay = false`. En las pruebas el sistema lo rechazaba, pero **Dmitry confirmó que en Android 8.1 los overlays en /data SÍ se soportan sin root** → hay que reintentarlo **instalándolo bien como paquete** (`pm install` + `cmd overlay enable --user 0` como system). **Si esto anda, es CarPlay nativo sin tocar nada del sistema.** ← el próximo intento.

2. **DiMagisk** (requiere flasheo, en validación para A02H): los hooks **GwmAaHook + TODCarHmiHook** prenden el nativo y evitan que se corte. Más potente, pero necesita el boot parcheado (ver README principal, sección 9).

**Estado honesto:** el inalámbrico **por DiPlay ya anda**; el **nativo todavía no** — falta el intento del overlay /data (lo más prometedor y sin riesgo) o el DiMagisk.

---

## Archivos
- `ApFix.java` — el parche del hotspot (fuente, comentada con la causa raíz).
- `ApConfig.java` — utilidades de diagnóstico de la config del AP.
