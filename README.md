# Mink’a Android

App nativa de Mink’a: trueque comunitario y economía circular al alcance de tu comunidad.

El plan completo (alcance, arquitectura, stack, backend y fases) está en [PLAN.md](PLAN.md).

## Requisitos

- JDK 21 (Gradle usa un toolchain compatible).
- Android SDK con la plataforma 37.1 (`ANDROID_HOME` configurado, o `sdk.dir` en `local.properties`).
- Android Studio (opcional, recomendado).

## Comandos

```bash
./gradlew assembleDebug          # compila el APK de debug
./gradlew testDebugUnitTest      # tests unitarios
./gradlew connectedDebugAndroidTest  # tests de UI de Compose (necesita un dispositivo o emulador)
./gradlew installDebug           # instala en un dispositivo o emulador conectado
./gradlew assembleRelease        # APK de release optimizado con R8 (firmado si existe keystore.properties)
```

## Release

El build de release pasa por R8 (código y recursos). Las reglas propias van en `app/src/main/keepRules/*.keep` y los recursos que se cargan por nombre, en `app/src/main/res/raw/keep.xml`. Antes de repartir un build, instálalo y recorre el ciclo completo: R8 solo rompe cosas en release.

### Clave de firma

La clave de subida es del dueño del proyecto y nunca entra al repositorio (`*.jks`, `*.keystore` y `keystore.properties` están en `.gitignore`). Se crea una sola vez:

```bash
keytool -genkeypair -v -keystore ~/keys/minka-upload.jks -alias upload \
  -keyalg RSA -keysize 4096 -validity 10000
```

Guarda el archivo `.jks` y sus contraseñas en dos lugares seguros (por ejemplo, un gestor de contraseñas y un respaldo cifrado). Si se pierde, los testers que instalaron el APK directo tienen que desinstalar la app para recibir la siguiente versión; en Play, con la firma de apps de Google Play activa, la clave de subida se puede reemplazar.

Luego crea `keystore.properties` en la raíz del proyecto:

```properties
storeFile=/home/<usuario>/keys/minka-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

Con ese archivo, `./gradlew assembleRelease` deja el APK firmado en `app/build/outputs/apk/release/app-release.apk`; sin él, el APK sale sin firmar (`app-release-unsigned.apk`) y solo sirve para revisar el build.

### Versiones

- `versionName` sigue a `CHANGELOG.md` con SemVer: cada build que se reparte tiene su entrada en el changelog y su tag `vX.Y.Z` en `main` (rama `release/X.Y.Z` de Git Flow).
- `versionCode` sube de uno en uno con cada build que se entrega a testers o se sube a Play, aunque sea una corrección; nunca se reutiliza. Android no instala encima un `versionCode` menor.
- Ambos se cambian en `app/build.gradle.kts`, en el mismo commit que la entrada del changelog.

## Mock API

Profile endpoints require a bearer session token and use `/me/profile` rather than client-supplied user IDs.
Signing out revokes the mock session when online; local sign-out still succeeds offline. Mock credentials use salted
password hashes; the demo password remains `Minka2026!` for sign-in.

La app no tiene backend: responde un mock API que corre dentro de ella (Ktor `MockEngine`, ver [PLAN.md](PLAN.md#4-backend)). Lo que se crea en la app (cuentas, etc.) queda guardado en el dispositivo; para empezar de cero, borra los datos de la app.

| Para | Usa |
|---|---|
| Iniciar sesión | `ana.quispe@gmail.com` o `987654321`, contraseña `Minka2026!`; la cuenta ya completó la configuración en Miraflores (intereses Hogar, Libros y Plantas) |
| Código de verificación del registro | `482915` (el mock no envía correos ni SMS) |
| Bloqueo de cuenta | 5 contraseñas incorrectas seguidas bloquean el acceso 15 minutos |
| Recuperar contraseña | Cualquier correo o teléfono válido recibe la misma respuesta (no revela si la cuenta existe); no se envía ningún enlace real y se puede reenviar a los 60 segundos |
| "Usar mi ubicación" (perfil) | Pide solo la ubicación aproximada y elige el distrito de Lima más cercano a ella; si el dispositivo no tiene ninguna, preselecciona Miraflores. Distritos e intereses salen del mock |
| Retomar el perfil | Si cierras la app a mitad del perfil (distrito, intereses, notificaciones), al volver abre el paso pendiente; las cuentas que solo inician sesión van directo a Inicio |
| Sin conexión (1.22) | Solo en builds de debug: `adb shell run-as com.trinitybytes.minka touch files/mock_offline` hace que el mock responda como si no hubiera red, en cualquier paso; `adb shell run-as com.trinitybytes.minka rm files/mock_offline` la devuelve y "Reintentar" repite lo último con lo que escribiste |

## Estructura

```text
app/src/main/java/com/trinitybytes/minka
├── core/          ← sistema de diseño y piezas transversales
├── features/      ← una carpeta por feature: domain, application, infrastructure, presentation
└── navigation/    ← NavHost y rutas
```

## Convenciones

- Commits con [Conventional Commits](https://www.conventionalcommits.org/).
- Ramas con Git Flow: `main` (releases) y `develop` (integración); features en `feat/*`.
- Textos de UI en español; código e identificadores en inglés.
