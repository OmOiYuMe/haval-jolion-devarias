# Android Auto en la central Harman gwmv2 (Haval Jolion HEV)

Investigación y resultados de hacer andar **Android Auto inalámbrico** en la central **Harman gwmv2** del Haval Jolion, con un teléfono **Android**. Complementa la sección de CarPlay/DiPlay del repo (esa es para iPhone; esta es el equivalente para Android).

> Probado en una unidad **HEV**, firmware **GWM_OS_A01H_R7.10** (modelo Harman `A01GHEV`, hardware `gwmv2_extend`), Android 8.1, Intel x86. Según tu firmware puede variar.

---

## Resumen de lo que se logró

| Cosa | Estado |
|---|---|
| Android Auto **inalámbrico** | ✅ Funciona (vía DiAuto) |
| Touch correcto | ✅ Funciona (con un ajuste) |
| Ocultar el reloj/card del OEM | ✅ Funciona (parche app-level del bit `0x8`) |
| Pantalla completa **ancha** (1920x720, sin barras negras) | ✅ Funciona: 1080p + hotspot en 5 GHz (secciones 4 y 5) |
| Hotspot en 5 GHz automático al arrancar | ✅ App **Jolion 5 GHz** (sección 5) |
| Datos del motor (Tablero) | ⚠️ Parcial (agua, velocidad, encendido) |

---

## 1. Android Auto inalámbrico con DiAuto

[**DiAuto**](https://github.com/shihabal3amri/DiAuto) (mismo autor que DiPlay, AGPL v3) es un receptor de Android Auto que corre **en la central**. Trae libs **x86**, así que instala y corre en esta plataforma Intel.

**Qué APK usar:** el DiAuto oficial anda, pero para el reloj y el 1080p ancho hacen falta dos correcciones que todavía están como PR upstream ([#91](https://github.com/shihabal3amri/DiAuto/pull/91), [#92](https://github.com/shihabal3amri/DiAuto/pull/92)). Mientras no las incorporen, hay una build con las dos en el fork **[OmOiYuMe/DiAuto — release v0.3.12-harman.1](https://github.com/OmOiYuMe/DiAuto/releases/tag/v0.3.12-harman.1)** (AGPL v3, fuente en el mismo tag). Está firmada con otra clave: desinstalá el DiAuto oficial antes de instalarla.

**Configuración en un paso:** importá [`diauto-jolion-settings.json`](diauto-jolion-settings.json) en DiAuto → *Settings* → *Import settings*. Trae todo lo de abajo (no incluye teléfonos, MACs ni claves: el teléfono se empareja una vez).

**Config que funciona en esta central:**
- **Wireless Mode:** `Native`
- **Transporte (AP Transport):** `Hotspot` (la central hostea su propio AP; el teléfono se une)
- **Resolución:** `Auto` (= `1920x1080` en este panel) **@60 fps** (con el hotspot en 5 GHz, sección 5) · si no, `1280x720` · **Codec:** `H.264` · decoder de hardware
- **Pause Other Audio During Playback:** `Always` (si no, no hay sonido — sección 6)
- **Forced Scale (legacy scale):** desactivado
- Instalar el APK con el truco del `sh` (igual que el resto de apps del repo)
- Para cambiar WiFi/Hotspot sin la terminal: [`apps/ajustes-android.apk`](../apps/README.md) abre los Ajustes de Android desde un ícono

**Notas importantes de esta plataforma:**
- La central **no puede hacer WiFi Direct** (`createGroup` → *Internal Error*). Por eso se usa el transporte **Hotspot**.
- Radio WiFi **única**: cuando la central hostea el AP, se cae de otras redes WiFi. Para instalar/depurar por ADB conviene usar el hotspot del teléfono con el AP del auto apagado.

## 2. Arreglar el touch

Si el táctil responde corrido/mal dentro de AA: en DiAuto desactivá **"Announce rotary support"** (anuncia una perilla física que esta central no tiene y descalibra el touch). Usá **View mode: SurfaceView**.

## 3. El reloj / card del sistema (pantalla dividida Harman)

La central reserva un tercio derecho para una **card del sistema** (reloj), vía `GwmCardView` (de `com.android.systemui`). El layout es fijo: barra de nav izquierda (160px) + área de app (1278px) + card (482px).

**Cómo DiPlay lo resuelve (y DiAuto no, de fábrica):** un bit no documentado `0x8` (`OEM_FULLSCREEN_BIT`) en `systemUiVisibility` que el firmware Harman respeta para dar pantalla completa, incluida la zona de la card. DiPlay lo tiene (`HarmanFullscreenCompat`), DiAuto no.

Reportado a DiAuto como feature + se verificó que **funciona en A01H** aplicando el bit en la projection activity. Hay que **re-aplicarlo con un pequeño delay** tras conectar (la card del sistema se dibuja después), si no queda el reloj hasta hacer home + reentrar. El fix fue enviado como PR a DiAuto (bit `0x8` + re-aplicación con delay): https://github.com/shihabal3amri/DiAuto/pull/91

## 4. Pantalla ancha real (1920x720)

El panel es **1920x720** (~2.67:1), pero Android Auto solo negocia resoluciones **16:9** (480p/720p/1080p). Para llenar el ancho se pide **1920x1080 + margin_height 360**: el teléfono dibuja solo la franja central de 1920x720. DiAuto ya calcula esos márgenes solo.

**Por qué 1080p "se caía":** se armaba la sesión y el **teléfono cerraba la conexión antes de mandar un frame**. No era el decoder: sobre un hotspot de **2.4 GHz** el teléfono no se anima a mandar 1080p (lo documenta el propio DiAuto en `VideoStarvationPolicy.kt`). En **5 GHz** aguanta → ver sección 5.

**Por qué después se veía chico en el centro (con el touch a pantalla completa):** al conectar, la card del reloj todavía está y la superficie mide 1438x720; DiAuto le manda al teléfono márgenes para 1438 de ancho. Cuando la card se oculta (bit `0x8`) la superficie vuelve a 1920, pero DiAuto no le re-avisa al teléfono, que sigue dibujando angosto. Son dos detalles de `HeadUnitScreenConfig.updateSurfaceDimensions` / `AapProjectionActivity.onSurfaceChanged`:
1. ignora el cambio si **un solo** eje coincide con la resolución negociada (1920 = ancho de 1080p); debería ignorarlo solo si coinciden **los dos**;
2. decide si avisarle al teléfono comparando contra su config local, no contra lo último que le mandó (en el ida y vuelta 1438→1920→1438→1920 la config local "vuelve sola" a 1920 y el último aviso al teléfono queda en 1438).

Con esas dos correcciones (probadas en esta unidad) AA llena los 1920x720. Enviadas upstream como [PR #92](https://github.com/shihabal3amri/DiAuto/pull/92); mientras tanto, APK compilado en el [fork](https://github.com/OmOiYuMe/DiAuto/releases/tag/v0.3.12-harman.1). Como DiAuto es AGPL v3, el APK modificado no se redistribuye en este repo (MIT): se enlaza al fork, que publica la fuente exacta.

## 5. Hotspot en 5 GHz automático: app "Jolion 5 GHz"

**El problema:** el firmware OVERSEA no trae **código de país** y Android no levanta un AP en 5 GHz sin país (por eso Harman/ApFix lo dejan en 2.4). El país lo puede fijar solo un proceso **system** (`setCountryCode`) y **se pierde al reiniciar**. Si se guarda la banda en 5 GHz y se reinicia, **el hotspot no levanta**.

**La app** ([`apps/jolion5g.apk`](../apps/jolion5g.apk), fuente en [`source/jolion5g`](../source/jolion5g)) lo resuelve sola en cada arranque (o al tocar su ícono):
1. Se conecta al **ADB de la propia central** (`127.0.0.1:5555`, sin autorización en este firmware). Si no responde, apaga/prende la depuración (`adb_enabled`, igual que el botón ADB WiFi: la central la apaga en cada arranque).
2. Activa **root** con el hkey y, con `CountryFix` (incluido), fija país **AR**, guarda banda **5 GHz** y apaga el hotspot.
3. **La app** prende el hotspot (permiso "modificar ajustes"). Ojo: al apagar el AP el sistema mata con `SIGKILL` todo proceso suelto lanzado por ADB, por eso no se puede prender desde ADB.
4. Vuelve a **guardar 2.4 GHz** (sin cortar el AP que ya está en 5 GHz): si algún arranque falla, el hotspot igual levanta en 2.4. Si 5 GHz no levanta, lo prende en 2.4.
5. Al arrancar, si algo corta la conexión ADB a mitad de camino (la central apaga la depuración por su cuenta mientras bootea), **reintenta hasta 3 veces**.

**Nombre y clave del hotspot:** con ADB por red abierto (ver abajo), la clave del hotspot es lo único que protege la central, así que la app **nunca usa una clave fija**. La primera vez que la abrís genera una aleatoria legible (tipo `jolion-kbsr-vnxy-tqnh`, ~55 bits) y la muestra arriba en verde; con **Cambiar red** ponés la tuya (mejor larga que rebuscada: 14+ caracteres). No usar claves derivadas del VIN/serie: son públicas o casi.

**DiAuto y DiPlay se actualizan solos:** los dos guardan su propia copia del SSID/clave del hotspot y la **priorizan** sobre la del sistema (si queda la vieja, el teléfono no conecta). En cada corrida la app compara y, si difiere, detiene esa app y reescribe sus campos (con root). DiAuto: `hotspot-ssid`/`hotspot-password`. DiPlay: `manual_hotspot_ssid`/`manual_hotspot_passphrase`, solo si DiPlay ya tiene hotspot manual configurado. Probado con DiAuto (cambio de clave → AA reconecta sin tocar nada); con DiPlay solo está probado el caso "no instalado". DiPlay también guarda banda/canal del hotspot manual, que la app no toca.

Por eso en Ajustes → Hotspot se ve "2.4 GHz": es lo **guardado**; lo que está al aire es 5 GHz (se ve en el teléfono, en los detalles de la red).

**Qué cubre de lo que ya había en el repo:**
- **ADB WiFi** (`adbwifi.apk`): al arrancar, si ADB no responde, la app apaga/prende la depuración igual que el botón, así que ADB por red queda activo después de cada reinicio. Diferencia: abrirla a mano *solo* para reactivar ADB también reinicia el hotspot (unos segundos sin WiFi) y deja adbd como root hasta el próximo reinicio. Para eso, el botón ADB WiFi sigue siendo lo más liviano.
- **ApFix** (`carplay-fix/`): en cada corrida deja **guardado 2.4 GHz** (lo mismo que hace ApFix, persistente) y además sube a 5 GHz durante la sesión. SSID/clave: en vez de fijarlos como ApFix (`jolionCP`/`carplay123`, pública), genera una clave aleatoria o usa la que elijas, y la copia sola a DiAuto/DiPlay.

Debería servir igual para **CarPlay inalámbrico** (DiPlay) sobre el mismo hotspot, ahora en 5 GHz, pero **no está probado con CarPlay** (esta unidad se probó con Android).

**Instalación (una vez, con ADB):**
```bash
# instalar con el truco del sh (ver apps/README.md), y después:
adb shell pm grant com.devarias.jolion5g android.permission.WRITE_SECURE_SETTINGS
adb shell setprop persist.adb.tcp.port 5555     # ADB por red persistente (lo usa la app)
```
Abrila una vez a mano (ahí genera la clave nueva: anotala o cambiala). Desde ahí, en cada arranque JOLION aparece solo en 5 GHz (~30-50 s después de que bootea Android).

> ⚠️ `persist.adb.tcp.port` deja ADB (con root vía hkey) accesible para cualquiera conectado al hotspot JOLION. Está protegido por la clave del hotspot: por eso la app genera una aleatoria y no trae ninguna por defecto. Para sacarlo: `adb shell setprop persist.adb.tcp.port ""`.

## 6. Sin sonido en AA

DiAuto, en modo **"Pause Other Audio During Playback = Automatic"**, no pide el foco de audio si ve un enlace de **audio Bluetooth** activo (normalmente el mismo teléfono). En la Harman el amplificador solo suena para quien tiene el foco → AA "reproduce" pero no se oye. **Solución (probada):** poner esa opción en **Always**. Alternativa si con Always la música se corta a los segundos: dejarla en Automatic y en el teléfono desactivar **"Audio multimedia"** en el Bluetooth del auto (las llamadas siguen por BT; el audio de AA va por WiFi).

## 7. Datos del motor (Tablero)

Con **root** (método hkey, ver sección de root del repo) + la app Tablero: de los 8 permisos de auto, `pm grant` solo otorga los de protección "runtime" (**CAR_SPEED**, **CAR_MILEAGE**); los otros 6 son "firma" y no se pueden sin app privilegiada. Resultado real en esta unidad HEV:

- ✅ **Velocidad**, **temperatura de agua/refrigerante**, **estado de encendido** (IGNITION_STATE)
- ⛔ RPM, aceite, nafta, marcha (bloqueados por permiso de firma — ni con el motor térmico encendido aparecen)

Para el resto haría falta una app privilegiada (DiMagisk).

---

## Conclusión

Con DiAuto se logra **Android Auto inalámbrico estable** en la Harman gwmv2, con touch correcto y el reloj ocultable. Con el hotspot en 5 GHz (app Jolion 5 GHz) y los dos ajustes de márgenes en DiAuto, AA llena el panel ancho de 1920x720. Los sensores privilegiados necesitan una app de sistema, que es el camino del **AA nativo vía DiMagisk** (de [DymOK93](https://github.com/DymOK93/DiMagisk)), pendiente de validar por firmware.

*Investigado en comunidad. El código de los fixes de video/fullscreen pertenece a DiAuto (AGPL v3) — se contribuye upstream, no se redistribuye modificado acá.*
