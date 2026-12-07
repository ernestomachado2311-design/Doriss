# DORIS — proyecto Android nativo (base de migración)

## Importante
Este paquete es un **primer esqueleto nativo**, no una migración funcional completa. No usa WebView, Flask ni Termux. Incluye la base SQLite original y una interfaz Android nativa de consulta. Las operaciones que crean o modifican documentos todavía no se han migrado. No usarlo en producción ni como sustituto del sistema original.

## Qué contiene
- `app/`: aplicación Kotlin + Jetpack Compose.
- `app/src/main/assets/doris_seed.db`: copia de la base SQLite entregada.
- `referencia_backend_original/`: backend original preservado para portar sus reglas sin perder el código fuente.
- `MATRIZ_MIGRACION.md`: inventario de tablas, estado de migración y pendientes.

## Abrir y generar APK sin CMD
1. Instala **Android Studio** en una computadora.
2. Descomprime `DORIS-Native-Migration.zip`.
3. En Android Studio selecciona **Open** y elige la carpeta `DORIS-Native-Migration`.
4. Espera la sincronización de Gradle y acepta instalar el Android SDK 35 si Android Studio lo solicita.
5. Cuando termine la sincronización, selecciona **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. Android Studio mostrará una notificación con **Locate**. Pulsa ahí para abrir la carpeta del APK.
7. Pasa el APK al teléfono, ábrelo y autoriza la instalación si Android lo solicita.

> En esta sesión no fue posible ejecutar Gradle ni Android SDK, así que el proyecto no ha sido compilado ni probado. Si Android Studio no puede sincronizar el proyecto por ausencia del Gradle Wrapper, crea un proyecto nuevo de tipo **Empty Activity** con Kotlin y Compose, y copia `app/src/main` y `app/build.gradle.kts` sobre el módulo `app` generado. Conserva los valores `namespace` y `applicationId` `com.doris.nativeapp`.

## Primer inicio
La primera apertura solicita crear una contraseña local de al menos 10 caracteres. Esa contraseña protege el acceso a esta aplicación. No cambia la contraseña ni los roles del usuario guardados en la base de datos original; la autenticación y permisos originales todavía deben migrarse.

## Datos
La aplicación copia `doris_seed.db` al almacenamiento privado de la aplicación la primera vez. Las siguientes aperturas utilizan esa copia privada. Desinstalar la aplicación puede borrar sus datos; exporta una copia antes de desinstalar o actualizar.

## Próximo trabajo obligatorio
Completar operaciones y reglas del backend original: ventas, compras, inventario, contabilidad, nomencladores, usuarios/permisos, reportes, importación, respaldos y sincronización manual. Ver `MATRIZ_MIGRACION.md`.
