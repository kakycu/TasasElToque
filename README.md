# Tasas elTOQUE

Aplicación Android para consultar las tasas del mercado informal de divisas en Cuba con los datos de elTOQUE.

[![Release](https://img.shields.io/github/v/release/kakycu/TasasElToque?label=release)](https://github.com/kakycu/TasasElToque/releases/latest)
[![Android CI](https://github.com/kakycu/TasasElToque/actions/workflows/android.yml/badge.svg)](https://github.com/kakycu/TasasElToque/actions/workflows/android.yml)

---

## Descripción

**Tasas elTOQUE** replica el modal de tasas de elTOQUE en una app nativa de Android. Muestra el valor en CUP de las monedas del mercado informal, la variación frente al día anterior y la fecha/hora de publicación.

La app obtiene los datos directamente de elTOQUE con la credencial configurada en tiempo de compilación. No usa servidores intermediarios ni enlaces de terceros.

## Características

- Tasas en CUP con el diseño oscuro, cian y tipografías del modal original.
- Banderas e iconos de criptomonedas incluidos en la app.
- Variaciones diarias: ▲ subida, ▼ bajada, • sin cambios.
- Temas **Oscuro**, **Claro** y **Azul**.
- Splash screen, menú inferior, ayuda y diálogo «Acerca de».
- Actualización de tasas deslizando hacia abajo o desde el menú.
- Caché local de la última consulta y datos de referencia incluidos para abrir sin conexión.
- **Actualizaciones desde GitHub Releases**: comprueba la última versión publicada, descarga el APK dentro de la app y abre el instalador de Android.
- Todas las versiones se firman con la misma clave para que las actualizaciones se instalen encima sin errores.
- Compatible con Android 7.0 en adelante.

## Datos

| Dato | Valor |
|---|---|
| Dirección de datos | `https://tasas.eltoque.com/v1/trmi` |
| Credencial | `Authorization: Bearer <credencial>` |
| Monedas del TRMI | `USD`, `EUR` (`ECU`), `MLC`, `USDT_TRC20`, `BTC`, `BNB`, `TRX` |
| Variaciones | Consulta del día anterior con `date_from` / `date_to` |
| Caché de variaciones | 6 horas |

> El catálogo visual también contempla `CAD`, `MXN`, `ZELLE` y `CLA`. Si el servicio llegara a devolver esas claves, la app las mostrará automáticamente; el TRMI actual solo devuelve las siete monedas indicadas arriba.

### Credencial de elTOQUE

La credencial **no se guarda en el repositorio**. Se inyecta en el APK al compilar desde una de estas fuentes:

1. `local.properties` (recomendado para desarrollo local):

   ```properties
   eltoque.token=TU_CREDENCIAL_DE_ELTOQUE
   ```

2. Variable de entorno:

   ```powershell
   $env:ELTOQUE_TOKEN = "TU_CREDENCIAL_DE_ELTOQUE"
   ```

3. GitHub Actions: secreto `ELTOQUE_TOKEN` del repositorio.

El APK final sí contiene la credencial para poder consultar los datos sin pedirle nada al usuario. Si se filtra, rótala en el panel de elTOQUE y actualiza `local.properties` y el secreto de GitHub.

## Instalación

1. Abre la página de [releases](https://github.com/kakycu/TasasElToque/releases/latest).
2. Descarga `TasasElToque.apk`.
3. Permite la instalación de apps de origen desconocido para el navegador o el gestor de archivos.
4. Instala y abre la app.

## Actualizaciones desde GitHub

Desde el menú **Actualizar APK**:

1. La app consulta la última release publicada en GitHub.
2. Compara la etiqueta (`v1.2.3`) con `BuildConfig.VERSION_NAME`.
3. Si hay una versión más reciente, muestra las notas y ofrece **Descargar**.
4. El APK se descarga en la caché privada de la app con barra de progreso.
5. Al terminar, se abre el instalador del sistema.

Si GitHub no responde o limita las peticiones, se usa como respaldo:

```text
https://raw.githubusercontent.com/kakycu/TasasElToque/main/version.json
```

El archivo `version.json` se actualiza con cada release y apunta siempre al último APK publicado.

## Firma de la APK

Todas las releases se firman con la **misma clave de producción**. Esto es obligatorio para que Android permita instalar una actualización sobre la versión existente sin el error «firma de la app no coincide».

- La clave se guarda en `.signing/tasas-eltoque-release.keystore` (carpeta ignorada por Git).
- Las contraseñas y el alias están en `.signing/credenciales.txt` (también ignorado).
- GitHub Actions recibe la clave y las contraseñas mediante los secretos `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD`.
- **No regeneres la clave ni cambies las contraseñas.** Si se pierde, las instalaciones existentes tendrán que desinstalar la app antes de instalar una versión nueva.

Guarda una copia de seguridad de la carpeta `.signing/` fuera del equipo. Los secretos de GitHub también conservan una copia de la clave para las compilaciones automáticas.

## Compilar

### Requisitos

- Android Studio reciente o JDK 17.
- Android SDK con `compileSdk 35` y `build-tools 34.0.0` o superior.
- Gradle se descarga automáticamente mediante el wrapper (8.7).

### Desarrollo local

```powershell
git clone https://github.com/kakycu/TasasElToque.git
cd TasasElToque
```

Crea `local.properties` con la ruta del SDK, la credencial y la firma:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
eltoque.token=TU_CREDENCIAL_DE_ELTOQUE
release.storeFile=C:/ruta/a/.signing/tasas-eltoque-release.keystore
release.storePassword=TU_CONTRASENA
release.keyAlias=tasaseltoque
release.keyPassword=TU_CONTRASENA
```

Compila el APK de depuración:

```powershell
.\gradlew.bat assembleDebug
```

El APK queda en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Para generar una versión release firmada con la clave de producción:

```powershell
.\gradlew.bat assembleRelease
```

> Los APK de depuración usan otra clave. No los instales encima de una release: Android los rechazará por firma distinta. Para probar actualizaciones, usa siempre `assembleRelease`.

## Control de versiones y releases

El proyecto usa [Versionado Semántico](https://semver.org/lang/es/): `MAYOR.MENOR.PARCHE`.

- `MAYOR`: cambios incompatibles o rediseños importantes.
- `MENOR`: nuevas funciones compatibles.
- `PARCHE`: correcciones y ajustes.

Cada release se publica con una etiqueta `vX.Y.Z`. El flujo de GitHub Actions compila el APK, verifica la firma, lo renombra a `TasasElToque.apk` y lo adjunta a la release.

### Publicar una nueva versión

Opción manual:

```powershell
git tag v1.0.1
git push origin v1.0.1
```

Opción con el script incluido (actualiza `version.json`, crea el commit y envía la etiqueta):

```powershell
powershell -ExecutionPolicy Bypass -File tools/release.ps1 -Version 1.0.1 -Notes "Correcciones y mejoras"
```

El workflow `.github/workflows/android.yml` se encarga del resto.

## Estructura del proyecto

```text
TasasElToque/
├─ app/
│  ├─ src/main/
│  │  ├─ java/com/unicorniosoftware/eltoquetasas/
│  │  │  ├─ MainActivity.kt
│  │  │  ├─ SplashActivity.kt
│  │  │  ├─ ElToqueClient.kt
│  │  │  ├─ RatesRepository.kt
│  │  │  ├─ RateModels.kt
│  │  │  ├─ UpdateChecker.kt
│  │  │  ├─ UpdateDownloader.kt
│  │  │  ├─ ThemeManager.kt
│  │  │  ├─ FontUtils.kt
│  │  │  ├─ MetallicButton.kt
│  │  │  └─ PulseDotsView.kt
│  │  ├─ res/                 # Layouts, temas, fuentes, banderas e iconos
│  │  └─ assets/rates.json    # Datos de referencia sin conexión
│  └─ build.gradle.kts
├─ .github/workflows/android.yml
├─ tools/release.ps1
├─ version.json
├─ CHANGELOG.md
└─ README.md
```

## Aviso legal

Esta aplicación no está afiliada a elTOQUE. Los valores son de referencia, provienen de elTOQUE y pueden variar respecto al precio final de compraventa. No son tasas oficiales del Banco Central de Cuba.

## Créditos

- Datos: [elTOQUE](https://eltoque.com).
- Tipografías: Bebas Neue y Exo 2 (Google Fonts), Font Awesome Free.
- Desarrollo: UnicornioSoftware.
