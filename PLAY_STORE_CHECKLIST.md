# Guía Completa de Lanzamiento en Google Play Store — TravelRoulette24

Esta lista resume todo lo que ya quedó configurado en el código y los pasos obligatorios que debes completar en **Google Play Console** antes de enviar la app a revisión.

---

## 1. Configuración técnica ya verificada en el proyecto

- **ID de aplicación (`applicationId`):** `com.travelroulette24.app`
- **Versión visible (`versionName`):** `1.0.1` (`versionCode = 2`; recuerda incrementar `versionCode` en `app/build.gradle.kts` cada vez que subas un nuevo `.aab` a Play Console).
- **SDK objetivo (`targetSdk`):** `36` (Android 16 — cumple con el requisito vigente de Google Play).
- **SDK mínimo (`minSdk`):** `30` (Android 11+).
- **Símbolos nativos en App Bundle:** `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` configurado en `buildTypes.release` para incluir símbolos de `libandroidx.graphics.path.so` en futuros `.aab` (asegúrate de tener instalado **NDK (Side by side)** en el SDK Manager de Android Studio).
- **Seguridad de credenciales:** `backup_rules.xml` y `data_extraction_rules.xml` excluyen `byok_credentials_prefs.xml` y `byok_quota_governor_prefs.xml` de copias de seguridad en la nube.
- **Tráfico cifrado:** `usesCleartextTraffic` desactivado por defecto (HTTPS obligatorio para APIs).
- **Permisos mínimos (Play Policy):**
  - Sin permisos amplios de almacenamiento (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`).
  - Sin ubicación en segundo plano (`ACCESS_BACKGROUND_LOCATION`).
  - Solo `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (primer plano), `POST_NOTIFICATIONS` (Android 13+, opcional), `INTERNET`, `ACCESS_NETWORK_STATE`, `VIBRATE`.
- **Nombre de la app:** `TravelRoulette24` (16 caracteres ≤ 30, sin emojis ni palabras promocionales prohibidas).

---

## 2. Política de privacidad (URL pública obligatoria)

Google Play exige una **URL HTTPS pública y accesible sin iniciar sesión** en **Play Console > Contenido de la aplicación > Política de privacidad** y en la ficha de la tienda:
1. Toma el archivo `PRIVACY_POLICY.md` de la raíz del proyecto, reemplaza `[TU_CORREO_DE_SOPORTE_EN_PLAY_CONSOLE]` por tu correo real de soporte y publícalo en una URL pública (por ejemplo, **GitHub Pages** o tu sitio web).
2. Verifica que la URL cargue en HTTPS con código 200 antes de enviarla.
3. La app también incluye el texto completo actualizado en **Ajustes > Licencias y Términos Legales > Privacidad**.

---

## 3. Declaraciones en Google Play Console ("Contenido de la aplicación")

### A. Seguridad de los datos (Data Safety)
Al no existir servidor propio del desarrollador ni SDKs de analítica/publicidad, pero sí envío directo por HTTPS a APIs externas desde el dispositivo (clima, IP/geocodificación, Open-HAFAS o proveedores BYOK que active el usuario):
- **¿Recopila o comparte la app alguno de los tipos de datos de usuario obligatorios?**
  - **Ubicación aproximada / precisa:** **Sí** (se accede/transmite de forma efímera a servicios de geocodificación/clima/terminales solo cuando se busca ubicación, o para mostrar resultados; **no** se vende ni se comparte con fines publicitarios; el permiso es **opcional**).
  - **Actividad en la app / Información y rendimiento / Otros:** Si el usuario configura proveedores externos o Trip Hub, las consultas de búsqueda salen por **HTTPS** únicamente hacia los proveedores activados.
- **¿Los datos se cifran en tránsito?** **Sí** (HTTPS/TLS).
- **¿Ofreces una forma de solicitar la eliminación de los datos?** **Sí** (borrado inmediato en el dispositivo con *"Borrar todas las claves"*, borrado de datos de la app o desinstalación; además, no hay servidor del desarrollador que retenga datos).

### B. Público objetivo y contenido
- **Público objetivo:** **13 años en adelante** (por ejemplo: 13–15, 16–17 y 18+). **NO** marques niños menores de 13 años para evitar requisitos de la política de Familias.
- **Anuncios:** **No**, la aplicación no contiene anuncios.
- **Acceso a la app:** Todas las funciones están disponibles sin inicio de sesión (Modo Demo funciona sin claves; puedes indicar en las instrucciones para el revisor que el Modo Demo permite probar toda la ruleta y funciones sin registrar API keys).
- **Apps gubernamentales / Noticias / Salud / Finanzas:** **No**.
- **Clasificación de contenido (IARC):** Completa el cuestionario (viajes/utilidad sin violencia, apuestas reales ni contenido adulto → suele resultar en **PEGI 3 / Everyone**).

---

## 4. Ficha de Google Play Store (Activos y textos)

- **Título de la app (máx. 30 caracteres):** `TravelRoulette24` (no uses "Gratis", "Mejor", "#1", emojis ni MAYÚSCULAS totales).
- **Descripción breve (máx. 80 caracteres):** Describe fielmente qué hace la app (ej.: *"Ruleta de viajes espontáneos y alertas de ofertas en vuelos, trenes y ferries."*).
- **Descripción completa:** Explica claramente el **Modo Demo** vs **Modo Real (Open-HAFAS + BYOK)**, que **no vende boletos directamente** (redirige a operadores oficiales) y que **las tarifas son dinámicas**.
- **Gráficos obligatorios:**
  - Ícono de alta resolución: `512 × 512 px` (PNG 32 bits, sin transparencia si no aplica, coherente con `ic_launcher`).
  - Gráfico de funciones (Feature Graphic): `1024 × 500 px` (JPG o PNG de 24 bits).
  - Capturas de pantalla de teléfono: mínimo **2 capturas** reales de la app (recomendado 4–6 en formato 9:16 mostrando la ruleta, tarjeta ganadora, filtros y alertas).

---

## 5. Generación del App Bundle firmado (`.aab`) y pruebas previas

1. En Android Studio: **Build > Generate Signed Bundle / APK > Android App Bundle** (habilita **Play App Signing** en Play Console y guarda bien tu Upload Key `.jks` y contraseñas; **nunca subas el keystore privado a Git**).
2. Verifica antes de subir:
   - `versionCode` incrementado respecto a envíos anteriores (actualmente `2`; usa `3` en el próximo envío).
   - `targetSdk = 36` y `versionName = "1.0.1"`.
   - **Símbolos nativos (opcional/informativo):** `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` ya está configurado en `release`; el único binario `.so` (`libandroidx.graphics.path.so` de Jetpack Compose) viene pre-stripped desde Jetpack, por lo que el aviso en Play Console es meramente informativo y **no bloquea** la publicación.
3. **Prueba cerrada (si tu cuenta personal de desarrollador es nueva):** Google Play exige actualmente **12 testers activos durante 14 días continuos** en prueba cerrada antes de habilitar Producción para cuentas personales nuevas.
