# Changelog

Todos los cambios importantes de **Tasas elTOQUE** se documentan en este archivo.
El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/)
y el proyecto usa [Versionado Semántico](https://semver.org/lang/es/).

## [1.0.1] - 2026-12-06

### Añadido

- Botón metálico **ENTRAR** en la pantalla de inicio, con un brillo que recorre su superficie hasta que se toca.
- Diálogo animado **«Actualizando listado de tasas…»** al actualizar desde el botón, el menú o el gesto de deslizar.
- Reintento automático de la consulta de tasas para redes con cortes intermitentes.

### Corregido

- Los iconos de Font Awesome ahora se aplican siempre, incluso con el tema global activo.
- El título del modal ya no se recorta.
- El splash permanece visible más tiempo antes de entrar.

## [1.0.0] - 2026-12-06

### Añadido

- Consulta de tasas desde el servicio de elTOQUE (`/v1/trmi`).
- Variaciones diarias frente al día anterior.
- Interfaz basada en el modal de tasas de elTOQUE, con banderas e iconos de criptomonedas.
- Temas Oscuro, Claro y Azul.
- Splash screen, menú inferior, ayuda y diálogo «Acerca de».
- Caché local y datos de referencia incluidos para uso sin conexión.
- Comprobación de actualizaciones desde GitHub Releases.
- Descarga del APK dentro de la app y apertura del instalador de Android.
- Workflow de GitHub Actions para compilar y publicar releases.
