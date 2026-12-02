# Haval Jolion HEV — Central Harman gwmv2: ingeniería inversa y conclusiones

Documentación de todo lo que se investigó y se confirmó sobre la central multimedia **Harman gwmv2** del **Haval Jolion HEV**, con los pasos reales para reproducirlo. No es teoría: cada conclusión se verificó en el equipo o descompilando su software.

**La central:** plataforma **Intel Atom "broxton" (x86_64)**, **Android 8.1**, firmware **A02H** (`GWM_OS_A02H_R2.22`), slots A/B, bootloader de fábrica. La parte de Android Auto se probó además en una unidad con firmware **A01H** (`GWM_OS_A01H_R7.10`). Esto importa: **las apps tienen que ser x86/x86_64** (no ARM) — ver más abajo.

> ⚠️ **Todo bajo tu propia responsabilidad.** Conectarse y leer datos no rompe nada. Instalar apps es reversible. Lo único que puede dejar la central inservible es **flashear** — y eso no está en este repo a propósito (ver el final).

---

## Índice
1. [Entrar al menú oculto de ingeniería](#1-entrar-al-menú-oculto-de-ingeniería)
2. [Activar Opciones de desarrollador + Depuración USB](#2-activar-opciones-de-desarrollador--depuración-usb)
3. [Conectarse por ADB (USB o WiFi)](#3-conectarse-por-adb)
4. [Activar root (método hkey)](#4-activar-root-método-hkey)
5. [El truco para instalar: `pm`/`cmd` dan "closed"](#5-el-truco-para-instalar)
6. [Instalar apps (x86, sin Google)](#6-instalar-apps)
7. [CarPlay inalámbrico: causa raíz y fix](#7-carplay-inalámbrico)
8. [Android Auto inalámbrico (DiAuto) + hotspot en 5 GHz](#8-android-auto-inalámbrico)
9. [Datos del tablero (sensores reales)](#9-datos-del-tablero)
10. [CarPlay nativo / DiMagisk: estado real](#10-carplay-nativo--dimagisk)
11. [Cámaras y dashcam](#11-cámaras-y-dashcam)
12. [Qué más se puede hacer (mapa de capacidades)](#qué-más-se-puede-hacer-mapa-de-capacidades)
13. [Lo que NO está acá y por qué](#12-lo-que-no-está-acá)

---

## 1. Entrar al menú oculto de ingeniería

La central trae un **menú de ingeniería de fábrica** oculto detrás de un gesto en la pantalla. Es la puerta de entrada a todo lo demás: desde ahí se abre una terminal de shell real.

**Condición previa:** auto en **P (estacionado) + READY** (encendido). La pantalla principal visible.

**El gesto exacto (confirmado en el Jolion):**
> Con **un dedo mantené apretada la esquina inferior izquierda** de la pantalla y, **sin soltar ese dedo**, con **otro dedo tocá 5 veces la esquina inferior derecha**.

Detalles que importan:
- **No sale a la primera casi nunca.** Repetí la secuencia **varias veces** (soltar todo y volver a empezar) hasta que aparezca el menú. Es cuestión de insistir.
- Los toques de la derecha tienen que ser **mientras seguís apretando la izquierda**. Si soltás la izquierda, no cuenta.

**Qué hay en ese menú (lo que nos sirve):**
- **`Launch Debug App → GWMV2Terminal`** → una **terminal de shell** dentro de la central. Acá corrés todos los comandos de esta guía.
- **`USB Role`** → cambia el puerto USB entre `host` (normal, para pendrives) y `peripheral` (para conectar la central a una compu por cable y hacer ADB).
- Opciones de pantalla, versión de firmware, etc.

> ⚠️ **NO toques** dentro de ese menú: WDG, FOTA Server, HUT UPDATE, USB ONE-KEY UPGRADE, DISPLAY UPGRADE, Fota usb upgrade, el *engineering mode* de la radio, ni el KitchenSink power test. Esos sí pueden **dañar o brickear** el equipo o descodificar el vehículo.

---

## 2. Activar Opciones de desarrollador + Depuración USB

Desde **GWMV2Terminal**, abrí los Ajustes de Android:
```bash
am start --user 0 com.android.settings
```
> Una vez que tengas ADB, podés instalar [`apps/ajustes-android.apk`](apps/README.md) para tener un ícono que abre estos Ajustes sin pasar por la terminal.

Dentro de Ajustes → **Acerca de** → tocá **7 veces** el número de compilación → entrá a **Opciones de desarrollador** → activá **Depuración USB**.

> **Conclusión importante:** en esta central la Depuración USB **se desactiva en cada arranque**. Por eso incluimos una app (`apps/adbwifi.apk`) que la reactiva de un toque. La app **Jolion 5 GHz** (punto 8) también la reactiva sola en cada arranque.

---

## 3. Conectarse por ADB

Hay dos caminos.

### Forma A — Cable USB
Tiene que ser **USB-A ↔ USB-A** (los dos extremos rectangulares). **USB-A ↔ USB-C NO funciona** para datos en esta central (conclusión verificada).
Auto en P + READY → menú de ingeniería → **USB Role → peripheral** → enchufás el cable → `adb devices` → aceptás el cartel en pantalla.

### Forma B — WiFi (la más cómoda)
Auto y notebook en el **mismo hotspot**. En GWMV2Terminal:
```bash
setprop service.adb.tcp.port 5555      # abre el puerto ADB por red
ip addr show wlan0                      # anotá la IP del auto (ej 172.20.10.2)
```
Desde la compu:
```bash
adb connect 172.20.10.2:5555           # usá tu IP
adb devices                            # tiene que aparecer como "device"
```
La primera vez, en la pantalla del auto aceptás "¿Permitir depuración?" + "Permitir siempre".

> **Dato:** si se corta seguido, el auto se cayó del hotspot (es radio única y se pelea con otras funciones WiFi). Reconectá y repetí `adb connect`.

---

## 4. Activar root (método hkey)

Para apps simples **no** hace falta root. Sí lo necesitás para el fix de CarPlay, leer el tablero y DiMagisk.

### De dónde salió este método
Este no es un root cualquiera: **Harman dejó en su `adbd` un desbloqueo de root basado en el número de serie**. El método (la "sal" exacta `Harman@SH--` y que la llave es el **MD5 del serial + esa sal**) **lo descubrió y compartió la comunidad** (foros tipo 4PDA y las herramientas de Dmitry/DymOK93). O sea: no es un exploit raro, es una **puerta de servicio** que venía en el firmware; lo que aportó la comunidad fue **la fórmula de la llave**.

### Por qué funciona
El `adbd` de la central, cuando le seteás la propiedad `service.adb.root.hkey` con el valor correcto, **se convence de que sos el técnico autorizado** y te da `adb root` → `uid=0`. Como la llave depende de **tu** serial, cada auto tiene la suya (por eso la generás en el equipo). Además este build corre con **SELinux en `permissive`**, lo que después deja hacer varias cosas (como el fix de WiFi) sin que el sistema las bloquee.

### Los pasos
En GWMV2Terminal:
```bash
# genera un hash de 32 caracteres a partir del serial — copialo:
printf '%sHarman@SH--' "$(getprop ro.serialno)" | md5sum

# seteá la llave con ese hash:
setprop service.adb.root.hkey <PEGÁ_EL_HASH>
```
Desde la compu:
```bash
adb root
adb connect <IP>:5555
adb shell id      # si ves uid=0 (context u:r:su:s0), tenés root
```

> **Conclusión:** el root se **pierde cuando el adbd se reinicia** (reboot, etc.). Si lo perdés, repetís los dos pasos. SELinux está en **permissive** en este build, lo que habilita varias de las cosas de abajo.

---

## 5. El truco para instalar

**Conclusión clave:** en esta central, el `adb install` directo y muchos comandos `pm`/`cmd` fallan con **`error: closed`** (el adbd los corta). La vuelta que **sí funciona**: escribir un script y correrlo con `sh` (el adbd ve "sh" y lo deja pasar).

```bash
# 1) archivo instalar.sh con la línea de instalación:
#    pm install -r -g /sdcard/Download/miapp.apk
adb push instalar.sh /data/local/tmp/instalar.sh
adb shell sh /data/local/tmp/instalar.sh     # si dice "Success", listo
```
Este mismo truco sirve para cualquier comando que te dé "closed".

---

## 6. Instalar apps

**La central es Intel x86** (`abilist = x86_64,x86`, **sin libhoudini**). Conclusión: **las apps ARM no corren** (se instalan pero crashean). Elegí APKs **x86 / x86_64 / "universal"**.

Apps open-source que andan bien:
- **YouTube sin cuenta:** [NewPipe](https://newpipe.net) · [LibreTube](https://libretube.dev)
- **Video:** [VLC](https://www.videolan.org/vlc/download-android.html)

Instalalas con el truco del punto 5. Para desinstalar: `adb shell pm uninstall <paquete>`.

---

## 7. CarPlay inalámbrico

La central soporta CarPlay inalámbrico vía la app open-source [**DiPlay**](https://github.com/shihabal3amri/DiPlay), pero **el hotspot del auto (SoftAP) no levantaba**, así que el iPhone nunca enganchaba.

**Causa raíz (descompilando el `wifi-service`):**
1. Harman dejó el default de `WifiConfiguration.apBand` en **1 (5 GHz)**.
2. `SoftApManager.startSoftAp` **aborta** si `apBand==1` y el país está vacío: *"Invalid country code, required for setting up soft ap in 5GHz"*.
3. El país solo sale de la SIM (no hay) o de `ro.boot.wificountrycode` (vacío en el build OVERSEA). El `wifi_country_code` de Settings **no se usa**.

**El fix: app [Jolion 5 GHz](apps/README.md)** (detalle en el punto 8). En cada arranque fija el código de país, levanta el hotspot en **5 GHz** (más rápido y sin la saturación de 2.4 GHz) y deja guardado 2.4 GHz como red de seguridad por si algo falla. Pone una clave aleatoria al hotspot (o la que elijas) y la copia sola a DiPlay. Sin terminal ni pasos manuales después de instalarla.

> **Método anterior (manual):** pasar el hotspot a **2.4 GHz** (`apBand=0`) → no hay chequeo de país → el AP levanta y CarPlay engancha. Está en [`carplay-fix/`](carplay-fix/README.md) (ApFix). Anda, pero en zonas con mucho WiFi va lento por saturación y usa una clave fija pública. Sirve para entender la causa o si no querés dejar ADB por red abierto (que Jolion 5 GHz necesita).

---

## 8. Android Auto inalámbrico

El equivalente de CarPlay para teléfonos **Android**. Funciona con la app open-source [**DiAuto**](https://github.com/shihabal3amri/DiAuto) (mismo autor que DiPlay, AGPL v3), que corre en la central y trae libs x86. **No hace falta DiMagisk ni flashear.** Todo el detalle está en [`android-auto/README.md`](android-auto/README.md).

| Cosa | Estado |
|---|---|
| Android Auto **inalámbrico** | ✅ Funciona (DiAuto, transporte **Hotspot**: la central no puede hacer WiFi Direct) |
| Touch correcto | ✅ Desactivando *Announce rotary support* en DiAuto |
| Ocultar el reloj/card del OEM | ✅ Bit `0x8` de Harman en la projection activity ([PR #91](https://github.com/shihabal3amri/DiAuto/pull/91)) |
| Pantalla completa **ancha** (1920x720, sin barras) | ✅ 1080p@60 + márgenes ([PR #92](https://github.com/shihabal3amri/DiAuto/pull/92)) + hotspot en 5 GHz |
| Sonido | ✅ *Pause Other Audio During Playback* = **Always** |
| Hotspot en 5 GHz automático al arrancar | ✅ App **Jolion 5 GHz** |

**Lo que hay que instalar:**
1. **DiAuto** — mientras los dos fixes no estén en la versión oficial, usá la build del fork [OmOiYuMe/DiAuto v0.3.12-harman.1](https://github.com/OmOiYuMe/DiAuto/releases/tag/v0.3.12-harman.1) (fuente en el mismo tag; desinstalá antes el DiAuto oficial, está firmada con otra clave). El APK modificado no se redistribuye acá porque DiAuto es AGPL y este repo es MIT.
2. **Configuración de DiAuto en un paso:** importá [`android-auto/diauto-jolion-settings.json`](android-auto/diauto-jolion-settings.json) (*Settings → Import settings*). No trae teléfonos, MACs ni claves.
3. **[`apps/jolion5g.apk`](apps/README.md)** — fija el código de país (el firmware OVERSEA no trae y se pierde al reiniciar) y levanta el hotspot JOLION en **5 GHz** en cada arranque. Sin 5 GHz el teléfono no se anima a mandar 1080p. Genera una **clave aleatoria** para el hotspot (cambiable desde la app con *Cambiar red*) y la copia sola a DiAuto/DiPlay. También reactiva ADB al arrancar y deja guardado 2.4 GHz por si algo falla, o sea que **cubre lo que hacen el botón ADB WiFi y ApFix**.
4. *(Opcional)* **[`apps/ajustes-android.apk`](apps/README.md)** — un ícono que abre los Ajustes de Android completos, para entrar a WiFi/Hotspot sin pasar por el menú de ingeniería.

> ⚠️ Jolion 5 GHz necesita `persist.adb.tcp.port 5555`: ADB (con root vía hkey) queda accesible para cualquiera conectado al hotspot. Lo único que lo protege es la clave del hotspot, por eso la app nunca usa una clave fija. Instalación y cómo sacarlo en [`android-auto/README.md`, sección 5](android-auto/README.md#5-hotspot-en-5-ghz-automático-app-jolion-5-ghz).

---

## 9. Datos del tablero

La central **mide** mucho que el tablero no muestra. Se accede por el **`CarSensorManager`** del sistema (vía `android.car`, con root/permisos). Reflejando las constantes `SENSOR_TYPE_*` en el equipo se encontraron los **nombres reales**:

| ID | Sensor | ID | Sensor |
|----|--------|----|--------|
| 2  | CAR_SPEED (velocidad) | 13 | CURRENT_GEAR (marcha) |
| 3  | RPM | 15 | **ENGINE_COOLANT_TEMP** (agua) |
| 4  | ODOMETER | 16 | **ENGINE_OIL_TEMP** (aceite) |
| 5  | FUEL_LEVEL (nafta) | 22 | IGNITION_STATE |

La app [`apps/tablero.apk`](apps/README.md) muestra esto con relojes/gauges. La temperatura de agua se leyó en vivo (ej. 80 °C). La herramienta que lista los sensores está en [`tools/SensorNames.java`](tools/SensorNames.java).

> **Ojo con los permisos:** `pm grant` solo otorga los permisos de auto "runtime" (`CAR_SPEED`, `CAR_MILEAGE`). En la unidad A01H probada eso da **velocidad, temperatura de agua y encendido**; RPM, aceite, nafta y marcha piden permisos de **firma** y necesitan una app privilegiada (DiMagisk). Detalle en [`android-auto/README.md`, sección 7](android-auto/README.md#7-datos-del-motor-tablero).

---

## 10. CarPlay nativo / DiMagisk

**CarPlay nativo** (el de fábrica, apagado por software por tema de licencia Apple por mercado) está en el firmware pero bloqueado por el recurso `onlyUSBCarPlay=true`. Prenderlo de verdad necesita **root persistente**: ahí entra **DiMagisk** (de **Dmitry / DymOK93**, [repo](https://github.com/DymOK93/DiMagisk)), que da root systemless (Magisk + LSPosed) + módulos.

**Estado para el firmware HEV (A02H):**
- Se analizó a fondo: el boot de A02H es **estructuralmente compatible** con los que soporta DiMagisk.
- El CarPlay nativo real se logra con los hooks LSPosed **GwmAaHook + TODCarHmiHook** (enganchan por nombre → portables).
- **Dmitry va a revisar el boot** antes de dar una versión validada.
- **Hasta entonces, instalarlo igual es riesgo de brick.** No se apura.

**¿Cambia el aspecto?** DiMagisk por sí solo es **invisible** (solo agrega las apps Magisk y LSPosed). **No hay ningún launcher que reemplace la pantalla de inicio** — el home queda el de fábrica. Pero el paquete trae **módulos opcionales que sí cambian la cara** si los prendés: `GwmSystemUI` (reemplaza barra de estado / panel rápido / Recents), `GwmMods` (botones y reloj con temperatura en la barra) y unos overlays que dejan textos **en ruso**. Si se instala **solo núcleo + CarPlay + apps**, la pantalla queda **igual a la de fábrica**.

---

## 11. Cámaras y dashcam

- Las cámaras del auto van por **EVS** (`android.hardware.automotive.evs`), **no** por Camera2.
- El **DVR/dashcam** es un **módulo aparte por Ethernet** (otra ECU, 172.16.0.91). En esta unidad `ro.hardware.DVR=No` → **no trae esa cajita**.
- **No está en DiMagisk.** Un dashcam real sería un **cliente EVS propio** (leer cámaras + grabar), viable con root pero es un proyecto aparte.

---

## Qué más se puede hacer (mapa de capacidades)

Resumen de todo lo que esta central permite una vez que tenés acceso, y de los límites reales (para no vender humo).

**Sin root (solo ADB):**
- Instalar / desinstalar apps (x86) y darles permisos.
- Leer props y estado del sistema (`getprop`, `dumpsys`, `logcat`).
- Cambiar ajustes no protegidos.

**Con root (uid=0):**
- **Leer TODOS los sensores del auto** (agua, aceite, RPM, velocidad, marcha, nafta, encendido…) vía `CarSensorManager` → es lo que hace el Tablero.
- **Arreglar el CarPlay inalámbrico** (hotspot en 5 GHz con Jolion 5 GHz, o 2.4 GHz con ApFix) — ver punto 7.
- **Android Auto inalámbrico a pantalla completa** (DiAuto) y **hotspot en 5 GHz en cada arranque** (app Jolion 5 GHz) — ver punto 8.
- **Configurar WiFi/hotspot:** banda, canal, SSID, clave (incluso forzar comportamiento que la UI no deja).
- **Cambiar ajustes protegidos** (`secure`/`global`), ej. reactivar la Depuración USB (lo hace el botón ADB).
- **Descompilar y analizar las apps del sistema** (así se encontró la causa del CarPlay y el recurso `onlyUSBCarPlay`).
- **Ver el hardware de cámaras** (`lshal | grep evs`) y el resto de servicios HAL.
- Desactivar apps del sistema sin desinstalarlas (`pm disable-user`) — reversible.

**Con DiMagisk (requiere flasheo — todavía en validación para A02H):**
- **CarPlay y Android Auto NATIVOS** inalámbricos (más rápidos que DiPlay/DiAuto).
- **Apps ARM** (Netflix, SmartTube…) vía **Houdini** (traductor ARM→x86).
- **WiFi 5 GHz permanente** a nivel sistema (editando el país del módulo). Sin DiMagisk, la app Jolion 5 GHz logra lo mismo en la práctica reaplicándolo en cada arranque.
- **Todos los sensores del tablero** (RPM, aceite, nafta, marcha), que piden permisos de firma.
- Módem USB, ajustes de audio/DTS, y más módulos.

**Lo que NO se puede (límites honestos):**
- Apps ARM **sin** Houdini → crashean.
- CarPlay **nativo** sin DiMagisk (o sin que ande el overlay en /data, en revisión).
- **Dashcam** si tu auto no trae la ECU de DVR (`ro.hardware.DVR=No`) — sería un cliente EVS propio, proyecto aparte.
- Cambios permanentes en `/system` o `/vendor` sin flashear (son de solo lectura / con verificación).

---

## 12. Lo que NO está acá

- **DiMagisk / boot parcheado / root por flasheo:** es trabajo de **Dmitry**, él lo distribuye por su lado ([repo](https://github.com/DymOK93/DiMagisk) / 4PDA / Telegram **@DymOK93**), y **todavía no está validado para A02H**. Redistribuir un boot sin validar = brickear autos ajenos. No va.
- **APKs del sistema Harman/GWM** (Carplay, IAP2, framework): propietarias, no se redistribuyen.
- **El APK modificado de DiAuto:** DiAuto es AGPL v3 y este repo es MIT, así que se enlaza al [fork](https://github.com/OmOiYuMe/DiAuto/releases/tag/v0.3.12-harman.1), que publica la fuente exacta, y los fixes se mandan upstream.

---

## Contenido del repo

| Carpeta | Qué es |
|---|---|
| `apps/` | Apps compiladas: botón ADB WiFi, Tablero, Jolion 5 GHz y Ajustes Android (ver [apps/README](apps/README.md)) |
| `android-auto/` | Android Auto inalámbrico con DiAuto: investigación completa + settings importables |
| `carplay-fix/` | Causa raíz del SoftAP + el fix manual anterior a 2.4 GHz (ApFix) |
| `tools/` | Utilidad para listar los sensores del auto |
| `source/` | Código fuente de las apps (`adb_button`, `tablero`, `jolion5g`, `settings_shortcut`) |

## Reglas de oro
- **Nunca flashees** sin una imagen validada para TU firmware exacto.
- Conectarse, leer datos e instalar apps es seguro/reversible.
- Al terminar de usar ADB por cable: en la central, **USB Role → host**.

---

*Documentación comunitaria. Sin garantía. Alias: **devarias**.*
