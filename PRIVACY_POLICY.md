# Política de Privacidad — TravelRoulette24

**Última actualización:** 2026-11-28  
**Aplicación:** TravelRoulette24 (`com.travelroulette24.app`)  
**Contacto del desarrollador:** `[TU_CORREO_DE_SOPORTE_EN_PLAY_CONSOLE]`

---

## Español

### 1. Principio general y ausencia de servidor propio
TravelRoulette24 es una aplicación de exploración de viajes bajo arquitectura **BYOK (Bring Your Own Key)** y fuentes públicas. El desarrollador **no opera servidores propios**, no exige registro ni cuentas de usuario, **no muestra publicidad**, no integra SDKs de analítica ni rastreo, y no vende ni alquila datos personales.

### 2. Datos almacenados localmente en tu dispositivo
La aplicación guarda de forma local en el almacenamiento privado de Android (`SharedPreferences` en modo `Context.MODE_PRIVATE` y base de datos SQLite local):
- Viajes guardados de últimas 24h, historial de precios mínimos observados, destinos favoritos, reglas de alerta de precio, presupuesto y preferencias de idioma/moneda.
- Credenciales API BYOK introducidas voluntariamente por el usuario (excluidas explícitamente de Google Auto Backup y transferencias en la nube mediante `backup_rules.xml` y `data_extraction_rules.xml`).

### 3. Permisos del dispositivo
- **Ubicación en primer plano (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`, opcional):** Se solicita únicamente cuando la aplicación está abierta para detectar aeropuertos, estaciones de tren y puertos cercanos. **Nunca** solicita ubicación en segundo plano (`ACCESS_BACKGROUND_LOCATION`). Si la deniegas, la app estima tu ciudad mediante IP pública o te permite usar ubicación manual.
- **Notificaciones (`POST_NOTIFICATIONS`, opcional en Android 13+):** Se utiliza únicamente para mostrar alertas locales de ofertas cuando activas el radar en segundo plano mediante `WorkManager`.
- **Acceso a red (`INTERNET`, `ACCESS_NETWORK_STATE`) y vibración (`VIBRATE`):** Necesarios para consultar APIs externas bajo HTTPS y dar respuesta háptica al girar la ruleta.

### 4. Comunicación con servicios de terceros
Al usar el **Modo Demo**, la aplicación simula ofertas localmente sin consultar APIs de reserva.  
Al activar el **Modo Real** o funciones en línea, tu dispositivo envía solicitudes directamente por **HTTPS** únicamente a los servicios que corresponda según tu acción:
- **Resolución geográfica y terminales:** `api.bigdatacloud.net` (geocodificación inversa), `overpass-api.de` (terminales cercanas), `ipwho.is` / `get.geojs.io` (ciudad aproximada por IP si no hay GPS).
- **Clima, divisas y catálogo:** `api.open-meteo.com` / `geocoding-api.open-meteo.com` (clima y búsqueda de destinos), `open.er-api.com` / `v6.exchangerate-api.com` (tipos de cambio).
- **Proveedores de viaje y enriquecimiento (solo si los activas o configuras sus claves BYOK):** Open-HAFAS (`v6.db.transport.rest`), Amadeus, Kiwi Tequila, TravelPayouts, RapidAPI Skyscanner, Navitia, AviationStack, OpenTripMap, Unsplash, Google Gemini API, APIs REST personalizadas, acortador TinyURL (solo al acortar enlaces manualmente) o un servidor **Trip Hub** configurado por ti.

Cada proveedor externo trata las consultas recibidas conforme a su propia política de privacidad.

### 5. Retención y eliminación de datos
Tienes control total sobre tus datos locales:
- Toca **"Borrar todas las claves"** en Ajustes para eliminar de inmediato tus credenciales BYOK.
- Desinstala la aplicación o borra sus datos desde *Ajustes de Android > Aplicaciones > TravelRoulette24* para eliminar de forma permanente toda la información almacenada.

### 6. Privacidad infantil y cambios
TravelRoulette24 está dirigida a usuarios mayores de **13 años** y no está diseñada para menores de esa edad. Cualquier actualización de esta política se publicará en esta misma URL y dentro de la aplicación.

---

## English

### 1. Overview & No Developer Backend
TravelRoulette24 is a travel discovery app built on a **BYOK (Bring Your Own Key)** and public-API architecture. The developer operates **no backend servers**, requires no user accounts, displays **no ads**, includes no analytics or tracking SDKs, and never sells or shares personal data with advertisers.

### 2. Data Stored Locally on Device
The app stores the following strictly in your device's private Android sandbox (`Context.MODE_PRIVATE` `SharedPreferences` and local SQLite):
- Saved 24h trips, historical lowest observed prices, favorite destinations, price alert rules, budget limits, and currency/language preferences.
- User-entered BYOK API keys (explicitly excluded from Google Cloud Auto Backup and device transfer via `backup_rules.xml` and `data_extraction_rules.xml`).

### 3. Device Permissions
- **Foreground Location (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`, optional):** Requested only while using the app to identify nearby airports, rail stations, and ports. Background location (`ACCESS_BACKGROUND_LOCATION`) is **never** requested. If denied, the app falls back to approximate IP city lookup or manual city selection.
- **Notifications (`POST_NOTIFICATIONS`, optional on Android 13+):** Used solely to display local deal alerts scheduled via `WorkManager`.
- **Network & Vibration (`INTERNET`, `ACCESS_NETWORK_STATE`, `VIBRATE`):** Used for HTTPS API queries and roulette haptic feedback.

### 4. Third-Party API Requests
In **Demo Mode**, fares are simulated locally.  
In **Real Mode** or online enrichment flows, your device connects directly over **HTTPS** only to the external providers needed for your query (e.g., `open-meteo.com`, `bigdatacloud.net`, `overpass-api.de`, `ipwho.is`, `get.geojs.io`, `open.er-api.com`, `v6.db.transport.rest`, or BYOK/optional services you explicitly configure such as Amadeus, Kiwi, TravelPayouts, RapidAPI, Navitia, AviationStack, OpenTripMap, Unsplash, Gemini API, TinyURL, or a custom Trip Hub endpoint). Each third-party service governs its own data handling under its respective privacy policy.

### 5. Data Deletion & Retention
- Tap **"Clear All Keys"** in Settings to permanently erase all BYOK credentials.
- Clear app storage or uninstall TravelRoulette24 to delete all local trips, alerts, and price history.

### 6. Children's Privacy & Contact
TravelRoulette24 is intended for users aged **13 and older** and is not directed at children under 13. For privacy questions or deletion requests, contact `[YOUR_PLAY_CONSOLE_SUPPORT_EMAIL]`.
