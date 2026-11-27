# Fix del CarPlay inalámbrico (SoftAP)

## El problema
La central soporta CarPlay inalámbrico (vía [DiPlay](https://github.com/shihabal3amri/DiPlay)), pero el **hotspot del auto (SoftAP) no levantaba**, así que el iPhone nunca se enganchaba.

## La causa (verificada descompilando el `wifi-service`)
1. Harman cambió el default de `WifiConfiguration.apBand` a **1 (5 GHz)** para su CarPlay nativo.
2. `SoftApManager.startSoftAp` **aborta** si `apBand==1` y el país está vacío:
   *"Invalid country code, required for setting up soft ap in 5GHz."*
3. El país solo sale de la SIM (la central no tiene) o de `ro.boot.wificountrycode` (vacío en el build OVERSEA). El `wifi_country_code` de Settings **no se usa**.

**Resultado:** en 5 GHz sin país → el hotspot nunca arranca.

## La solución
Pasar el hotspot a **2.4 GHz** (`apBand=0`). Ahí no hay chequeo de país y el AP levanta. CarPlay se engancha.

## Cómo aplicarlo
`ApFix.java` hace exactamente eso, de forma limpia: corre como root, baja a uid `system`, copia la config actual **conservando los campos propios de Harman**, y solo cambia la banda a 2.4 GHz (y SSID/clave/canal). Es reversible (`restore5g` vuelve a 5 GHz).

```bash
# compilar a dex (en la notebook, con el android.jar de tu build-tools) y empujar:
adb push apfix.dex /data/local/tmp/apfix.dex

# ver la config actual (backup):
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix dump"

# aplicar el fix (SSID, clave, canal):
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix fix jolionCP carplay123 6"

# si alguna vez querés volver a 5 GHz:
adb shell "CLASSPATH=/data/local/tmp/apfix.dex app_process /system/bin ApFix restore5g"
```

> Requiere **root** (ver el método hkey en la guía). El cambio es **persistente** (sobrevive reinicios) porque el framework lo escribe en `softap.conf`.

## Nota de rendimiento
En 2.4 GHz anda, pero si estás en una zona con **mucho WiFi** (tu casa) puede ir lento por saturación. Andando en la calle, con menos interferencia, va más fluido.

- `ApFix.java` — el fix (fuente).
- `ApConfig.java` — versión anterior / utilidades de diagnóstico de la config del AP.
