# Corrección de resolución de plugins Gradle

Se actualizó `settings.gradle.kts` para resolver explícitamente:
- `com.android.application` -> `com.android.tools.build:gradle`
- plugins Kotlin -> `org.jetbrains.kotlin:kotlin-gradle-plugin`

## Cómo aplicar
1. Cierra Android Studio.
2. Descomprime este ZIP en una carpeta nueva (no encima del proyecto anterior).
3. Android Studio > Open > selecciona `DORIS-Native-Migration`.
4. Comprueba que Gradle Offline esté desactivado: Settings > Build, Execution, Deployment > Gradle > desmarca Offline work (si aparece).
5. Comprueba conexión a Internet y pulsa Sync Project with Gradle Files.

## Si vuelve a aparecer "could not resolve"
Este error también puede deberse a que la computadora no puede acceder a Google Maven o Maven Central (proxy, firewall, antivirus, DNS o conexión). En ese caso:
- No cambies versiones al azar.
- Abre View > Tool Windows > Build y copia el primer error `Could not GET` / `UnknownHostException` / `PKIX path building failed` / `Read timed out`.
- Si Android Studio está configurado con proxy, verifica Settings > Appearance & Behavior > System Settings > HTTP Proxy.
- Asegúrate de usar JDK 17 para Gradle: Settings > Build Tools > Gradle > Gradle JDK > Embedded JDK 17.

La corrección de repositorios no convierte por sí sola el proyecto en la aplicación comercial completa. La entrega sigue siendo una base nativa de consulta de la base importada; las operaciones CRUD y los flujos de ventas/compras/contabilidad aún deben migrarse y probarse.
