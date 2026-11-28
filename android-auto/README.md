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
| Pantalla completa **ancha** (sin barras negras) | ⚠️ En prueba: necesita el hotspot en 5 GHz (ver sección 4) |
| Datos del motor (Tablero) | ⚠️ Parcial (agua, velocidad, encendido) |

---

## 1. Android Auto inalámbrico con DiAuto

[**DiAuto**](https://github.com/shihabal3amri/DiAuto) (mismo autor que DiPlay, AGPL v3) es un receptor de Android Auto que corre **en la central**. Trae libs **x86**, así que instala y corre en esta plataforma Intel.

**Config que funciona en esta central:**
- **Wireless Mode:** `Native`
- **Transporte (AP Transport):** `Hotspot` (la central hostea su propio AP; el teléfono se une)
- **Resolución:** `1280x720` · **FPS:** `60` · **Codec:** `H.264` · decoder de hardware
- Instalar el APK con el truco del `sh` (igual que el resto de apps del repo)

**Notas importantes de esta plataforma:**
- La central **no puede hacer WiFi Direct** (`createGroup` → *Internal Error*). Por eso se usa el transporte **Hotspot**.
- Radio WiFi **única**: cuando la central hostea el AP, se cae de otras redes WiFi. Para instalar/depurar por ADB conviene usar el hotspot del teléfono con el AP del auto apagado.

## 2. Arreglar el touch

Si el táctil responde corrido/mal dentro de AA: en DiAuto desactivá **"Announce rotary support"** (anuncia una perilla física que esta central no tiene y descalibra el touch). Usá **View mode: SurfaceView**.

## 3. El reloj / card del sistema (pantalla dividida Harman)

La central reserva un tercio derecho para una **card del sistema** (reloj), vía `GwmCardView` (de `com.android.systemui`). El layout es fijo: barra de nav izquierda (160px) + área de app (1278px) + card (482px).

**Cómo DiPlay lo resuelve (y DiAuto no, de fábrica):** un bit no documentado `0x8` (`OEM_FULLSCREEN_BIT`) en `systemUiVisibility` que el firmware Harman respeta para dar pantalla completa, incluida la zona de la card. DiPlay lo tiene (`HarmanFullscreenCompat`), DiAuto no.

Reportado a DiAuto como feature + se verificó que **funciona en A01H** aplicando el bit en la projection activity. Hay que **re-aplicarlo con un pequeño delay** tras conectar (la card del sistema se dibuja después), si no queda el reloj hasta hacer home + reentrar. El fix fue enviado como PR a DiAuto (bit `0x8` + re-aplicación con delay): https://github.com/shihabal3amri/DiAuto/pull/91

## 4. El límite de la pantalla ancha (importante)

El panel es **1920x720** (ultra-wide ~2.67:1), pero Android Auto solo negocia resoluciones **16:9** (480p/720p/1080p). Para llenar el ancho hace falta el codec **1920x1080 + margin_height 360** (área visible 1920x720). DiAuto ya calcula esos márgenes solo.

**Por qué 1080p "se cae":** en todos los intentos (H.264 hw, ffmpeg, H.265) pasa lo mismo: se arma la sesión y el **teléfono cierra la conexión antes de mandar un solo frame**. No es el decoder: es el comportamiento que el propio autor de DiAuto documentó en `VideoStarvationPolicy.kt` — sobre un hotspot de **2.4 GHz** el teléfono no se anima a mandar 1080p y corta; en **5 GHz** sí aguanta.

**El problema:** el hotspot de esta central queda en 2.4 GHz porque el firmware no trae **código de país** y Android no levanta un AP en 5 GHz sin él. Con root se puede fijar el país (`setCountryCode` del servicio WiFi corriendo como `system`, igual que el ApFix) y pasar el hotspot a 5 GHz canal 36. **Esto está en prueba**; si funciona, AA en 1080p llenaría el ancho real del panel. Mientras tanto, lo estable es **720p (16:9, con barras negras a los costados)**.

## 5. Datos del motor (Tablero)

Con **root** (método hkey, ver sección de root del repo) + la app Tablero: de los 8 permisos de auto, `pm grant` solo otorga los de protección "runtime" (**CAR_SPEED**, **CAR_MILEAGE**); los otros 6 son "firma" y no se pueden sin app privilegiada. Resultado real en esta unidad HEV:

- ✅ **Velocidad**, **temperatura de agua/refrigerante**, **estado de encendido** (IGNITION_STATE)
- ⛔ RPM, aceite, nafta, marcha (bloqueados por permiso de firma — ni con el motor térmico encendido aparecen)

Para el resto haría falta una app privilegiada (DiMagisk).

---

## Conclusión

Con DiAuto se logra **Android Auto inalámbrico estable** en la Harman gwmv2, con touch correcto y el reloj ocultable. La pantalla ancha real depende de poner el hotspot en 5 GHz (en prueba). Los sensores privilegiados necesitan una app de sistema, que es el camino del **AA nativo vía DiMagisk** (de [DymOK93](https://github.com/DymOK93/DiMagisk)), pendiente de validar por firmware.

*Investigado en comunidad. El código de los fixes de video/fullscreen pertenece a DiAuto (AGPL v3) — se contribuye upstream, no se redistribuye modificado acá.*
