# Tasas elTOQUE

Aplicación Android para consultar las tasas del mercado informal de divisas en Cuba usando la **API oficial de elTOQUE**.

[![Release](https://img.shields.io/github/v/release/kakycu/TasasElToque?label=release)](https://github.com/kakycu/TasasElToque/releases/latest)
[![Android CI](https://github.com/kakycu/TasasElToque/actions/workflows/android.yml/badge.svg)](https://github.com/kakycu/TasasElToque/actions/workflows/android.yml)

---

## Descripción

**Tasas elTOQUE** replica el modal de tasas de elTOQUE en una app nativa de Android. Muestra el valor en CUP de las monedas del mercado informal, la variación frente al día anterior y la fecha/hora de publicación.

La app consulta directamente `https://tasas.eltoque.com/v1/trmi` con el token de elTOQUE configurado en tiempo de compilación. No usa servidores intermediarios, scrapers ni enlaces de terceros.

## Características

- Tasas en CUP con el diseño oscuro, cian y tipografías del modal original.
- Banderas e iconos de criptomonedas incluidos en la app.
- Variaciones diarias: ▲ subida, ▼ bajada, • sin cambios.
- Temas **Oscuro**, **Claro** y **Azul**.
- Splash screen, menú inferior, ayuda y diálogo «Acerca de».
- Actualización de tasas deslizando hacia abajo o desde el menú.
- Caché local de la última consulta y datos de referencia incluidos para abrir sin conexión.
- **Actualizaciones desde GitHub Releases**: comprueba la última versión publicada, descarga el APK dentro de la app y abre el instalador de Android.
- Compatible con Android 7.0 (API 24) en adelante.

## Fuente de datos

| Dato | Valor |
|---|---|
| Endpoint | `https://tasas.eltoque.com/v1/trmi` |
| Autenticación | `Authorization: Bearer <token>` |
| Monedas del TRMI | `USD`, `EUR` (`ECU`), `MLC`, `USDT_TRC20`, `BTC`, `BNB`, `TRX` |
| Variaciones | Consulta del día anterior con `date_from` / `date_to` |
| Caché de variaciones | 6 horas |

> El catálogo visual también contempla `CAD`, `MXN`, `ZELLE` y `CLA`. Si la API llegara a devolver esas claves, la app las mostrará automáticamente; el TRMI actual solo devuelve las siete monedas indicadas arriba.

### Token de elTOQUE

El token **no se guarda en el repositorio**. Se inyecta en el APK al compilar desde una de estas fuentes:

1. `local.properties` (recomendado para desarrollo local):

   ```properties
   eltoque.token=TU_TOKEN_DE_ELTOQUE
   ```

2. Variable de entorno:

   ```powershell
   $env:ELTOQUE_API_TOKEN = "TU_TOKEN_DE_ELTOQUE"
   ```

3. GitHub Actions: secreto `ELTOQUE_API_TOKEN` del repositorio.

El APK final sí contiene el token para poder consultar la API sin pedir credenciales al usuario. Si el token se filtra, rótalo en el panel de elTOQUE y actualiza `local.properties` y el secreto de GitHub.

## Instalación

1. Abre la página de [releases](https://github.com/kakycu/TasasElToque/releases/latest).
2. Descarga `TasasElToque.apk`.
3. Permite la instalación de apps de origen desconocido para el navegador o el gestor de archivos.
4. Instala y abre la app.

Las versiones se firman con la misma clave incluida en el repositorio (`app/debug.keystore`), de modo que las actualizaciones se instalan encima de la versión anterior sin desinstalarla. Para publicar en Google Play se debe configurar una clave de producción.

## Actualizaciones desde GitHub

Desde el menú **Actualizar APK**:

1. La app consulta `https://api.github.com/repos/kakycu/TasasElToque/releases/latest`.
2. Compara la etiqueta de la release (`v1.2.3`) con `BuildConfig.VERSION_NAME`.
3. Si hay una versión más reciente, muestra las notas y ofrece **Descargar**.
4. El APK se descarga en la caché privada de la app con barra de progreso.
5. Al terminar, se abre el instalador del sistema.

Si la API de GitHub no responde o limita las peticiones, se usa como respaldo:

```text
https://raw.githubusercontent.com/kakycu/TasasElToque/main/version.json
```

El archivo `version.json` se actualiza con cada release y apunta siempre al último APK publicado.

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

Crea `local.properties` con la ruta del SDK y el token:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
eltoque.token=TU_TOKEN_DE_ELTOQUE
```

Compila el APK de depuración:

```powershell
.\gradlew.bat assembleDebug
```

El APK queda en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Para generar una versión release firmada con la clave incluida:

```powershell
.\gradlew.bat assembleRelease
```

## Control de versiones y releases

El proyecto usa [Versionado Semántico](https://semver.org/lang/es/): `MAYOR.MENOR.PARCHE`.

- `MAYOR`: cambios incompatibles o rediseños importantes.
- `MENOR`: nuevas funciones compatibles.
- `PARCHE`: correcciones y ajustes.

Cada release se publica con una etiqueta `vX.Y.Z`. El flujo de GitHub Actions compila el APK, lo renombra a `TasasElToque.apk` y lo adjunta a la release.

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
│  │  │  ├─ ElToqueApi.kt
│  │  │  ├─ RatesRepository.kt
│  │  │  ├─ RateModels.kt
│  │  │  ├─ UpdateChecker.kt
│  │  │  ├─ UpdateDownloader.kt
│  │  │  └─ ThemeManager.kt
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

Esta aplicación no está afiliada a elTOQUE. Los valores son de referencia, provienen de la API oficial de elTOQUE y pueden variar respecto al precio final de compraventa. No son tasas oficiales del Banco Central de Cuba.

## Créditos

- Datos: [elTOQUE](https://eltoque.com).
- Tipografías: Bebas Neue y Exo 2 (Google Fonts), Font Awesome Free.
- Desarrollo: UnicornioSoftware.
