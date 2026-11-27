# Haval Jolion HEV — Central Harman (byferarias)

Apps, herramientas y guía para sacarle más a la central multimedia **Harman gwmv2** del **Haval Jolion HEV** (Android 8.1, Intel x86).
Hecho y probado en mi propio auto. Pensado para que lo pueda hacer **cualquier dueño con una notebook**, sin ser técnico.

> ⚠️ **Todo esto es bajo tu propia responsabilidad.** Instalar apps es seguro y se deshace. Lo que es peligroso (flashear) **no está acá a propósito** — ver el final.

---

## ¿Qué hay en este repo?

| Carpeta | Qué es | Riesgo |
|---|---|---|
| **`apps/`** | Mis dos apps compiladas, listas para instalar: botón de ADB y tablero con relojes | Nulo (se desinstalan) |
| **`carplay-fix/`** | El arreglo del **CarPlay inalámbrico** (por qué no andaba y cómo se arregla) | Requiere root |
| **`tools/`** | Utilidades para leer datos del auto | Solo lectura |
| **`source/`** | El código fuente de las apps (por transparencia) | — |

---

## 📱 Las apps (lo más fácil)

### `apps/adbwifi.apk` — Botón de ADB WiFi
En esta central, cada vez que apagás y prendés el auto se te desactiva la depuración USB y perdés el ADB. Esta app es **un botón** que la vuelve a activar en un toque, sin tener que entrar a los menús cada vez.

### `apps/tablero.apk` — Tablero (byferarias)
Una pantalla con **relojes/gauges** que muestra datos que el tablero de fábrica no te muestra: **temperatura de agua (refrigerante), aceite, RPM, velocidad, nafta**, etc. Lee los sensores reales del auto.

**Cómo instalarlas:** ver [`apps/README.md`](apps/README.md) o la guía de más abajo.

---

## 📶 CarPlay inalámbrico — ¡funciona!

La central **soporta CarPlay inalámbrico** vía la app open-source [**DiPlay**](https://github.com/shihabal3amri/DiPlay), pero por defecto **el hotspot no levantaba**.

**Por qué:** Harman dejó el hotspot configurado en **5 GHz**, y el firmware OVERSEA no trae "código de país" → el sistema **aborta** el armado del hotspot en 5 GHz. La solución es pasarlo a **2.4 GHz** (ahí no pide país y arranca).

El cómo, el código y el detalle técnico están en [`carplay-fix/`](carplay-fix/README.md).

---

## 🧭 Guía rápida (paso a paso)

1. **Preparar la notebook:** instalá las *SDK Platform Tools* de Google (trae `adb`).
2. **Entrar al menú oculto de la central:** mantené apretada la **esquina inferior izquierda** y, sin soltar, tocá **5 veces la esquina inferior derecha**. Repetí hasta que aparezca el menú de ingeniería.
3. **Activar depuración:** desde ese menú → `Launch Debug App → GWMV2Terminal`, abrí Ajustes (`am start --user 0 com.android.settings`), tocá 7 veces el número de compilación y activá **Depuración USB**.
4. **Conectar por WiFi:** poné el auto y la notebook en el mismo hotspot → `adb connect <IP-del-auto>:5555`.
5. **Instalar las apps** de `apps/` (ver [`apps/README.md`](apps/README.md)).

Hay una **guía web más completa y linda** (con botones de copiar) que comparto aparte.

---

## 📥 Apps de terceros recomendadas (NO las rehospedo — bajalas de la fuente oficial)

La central es **Intel x86**, así que elegí versiones **x86/x86_64 o "universal"**:

- **YouTube sin cuenta:** [NewPipe](https://newpipe.net/) · [LibreTube](https://libretube.dev/)
- **Video:** [VLC](https://www.videolan.org/vlc/download-android.html)
- **CarPlay inalámbrico:** [DiPlay](https://github.com/shihabal3amri/DiPlay/releases)

---

## 🚫 Lo que NO vas a encontrar acá (y por qué)

- **DiMagisk / boot parcheado / root por flasheo:** es trabajo de **Dmitry (DymOK93)**, él lo distribuye por su cuenta ([4PDA](https://4pda.to/forum/index.php?showtopic=1047354) / Telegram). Además **todavía no está validado para el firmware HEV (A02H)** — meterlo sin una versión probada para tu auto puede **brickearte la central**. No lo redistribuyo.
- **APKs del sistema de Harman/GWM** (Carplay, IAP2, framework): son propietarias, no se redistribuyen.

---

## Reglas de oro

- **Nunca flashees** sin una imagen validada para TU firmware exacto.
- Instalar apps es reversible: si algo no te gusta, lo desinstalás.
- Al terminar de usar ADB por cable: en la central, **USB Role → host**.

---

*Probado y documentado por **byferarias**. Sin garantía.*
