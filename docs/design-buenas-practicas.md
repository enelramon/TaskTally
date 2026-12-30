# Documento de diseño — Aplicación de buenas prácticas (android-kotlin-dev)

## Contexto

Este documento describe el diseño técnico para alinear **TaskTally** con las reglas
de calidad de `android-kotlin-dev.md` que **sí aplican** al stack actual del
proyecto (Kotlin + Jetpack Compose + Hilt + Room + Retrofit + API propia).

La guía está escrita para el stack de FacturaGo (Firebase/Firestore, Credential
Manager, Navigation 3, dinero en centavos). Esas piezas no existen en TaskTally y
la propia guía ordena *"seguir las convenciones existentes del repo antes de
introducir otras nuevas"*. Por eso **este diseño no migra el stack**: no sustituye
Retrofit/Room por Firebase ni Navigation Compose por Navigation 3. Se limita a las
reglas transversales de seguridad, logging, build y patrón MVI.

### Limitación de validación

El entorno de trabajo no tiene Android SDK y la red es restringida, así que no se
puede ejecutar `./gradlew test`/`lint`/`build`. La verificación de este diseño se
hace por revisión de código y por compilación/pruebas en una máquina con el SDK
(responsabilidad de quien integre el PR). Los criterios de aceptación de cada
cambio quedan definidos abajo para que esa verificación sea objetiva.

## Requisitos que cubre (alcance C)

| ID | Requisito (derivado de la guía) | Estado actual |
|----|---------------------------------|---------------|
| R1 | No registrar datos sensibles en logs (tokens, datos de usuario). | `HttpLoggingInterceptor.Level.BODY` fijo en todos los builds. |
| R2 | Logging mediante **Timber**. | No se usa Timber; no hay árbol de logging inicializado. |
| R3 | Validar límites de confianza; comparar hosts/rutas de forma explícita. | `AuthInterceptor` usa `pathSegments.contains("auth")` (frágil). |
| R4 | Fijar versiones desde `gradle/libs.versions.toml`; sin duplicados. | Versiones hardcodeadas en `app/build.gradle.kts`; duplicados y conflictos. |
| R5 | Config de build idiomática y sin restos obsoletos. | `kotlinCompilerExtensionVersion = "1.1.1"` innecesario con el plugin Compose de Kotlin 2.0. |
| R6 | Patrón MVI: efectos de una sola vez por `Channel`/`receiveAsFlow`. | Los eventos únicos (errores) viven en el `UiState`; ningún `UiEffect`. |

Fuera de alcance (documentado para evitar malentendidos): migración a
Firebase/Firestore, Credential Manager, Navigation 3, Material 3 Expressive,
Crashlytics y manejo de dinero. Ninguno aplica al dominio o stack actual.

---

## R1 — Eliminar fuga de datos sensibles en logs

### Problema

`di/ApiModule.kt` crea **dos** `OkHttpClient` (uno `@Named("basic")`, otro por
defecto), ambos con:

```kotlin
HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
```

`Level.BODY` escribe en Logcat la línea de petición, todas las cabeceras (incluida
`Authorization: Bearer <token>`) y los cuerpos completos de petición y respuesta
(credenciales de login, datos de usuario, puntos). Esto ocurre en builds de release
igual que en debug.

### Diseño

El nivel de logging debe depender del tipo de build:

- **Debug:** `Level.BODY` es aceptable para desarrollo, pero se redacta la cabecera
  `Authorization` para no exponer tokens ni siquiera en desarrollo.
- **Release:** `Level.NONE`.

La discriminación se hace con `BuildConfig.DEBUG`, lo que exige habilitar
`buildConfig` en `app/build.gradle.kts`:

```kotlin
android {
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
```

Se extrae un único proveedor del interceptor de logging para no duplicar la lógica
en los dos clients:

```kotlin
@Provides
@Singleton
fun providesLoggingInterceptor(): HttpLoggingInterceptor =
    HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
        redactHeader("Authorization")   // nunca exponer el Bearer token
    }
```

Ambos proveedores de `OkHttpClient` reciben ese interceptor por inyección en lugar
de construirlo en línea.

### Criterio de aceptación

- En un build de release, ninguna petición HTTP escribe cuerpos ni la cabecera
  `Authorization` en Logcat.
- En debug, el cuerpo se ve, pero el valor de `Authorization` aparece como
  `██` (redactado).
- No queda ninguna instancia de `HttpLoggingInterceptor` construida fuera del
  proveedor común.

---

## R2 — Logging con Timber

### Problema

El proyecto no tiene una fachada de logging. Los mensajes de error se arman como
strings y se propagan por el `UiState`; no hay `Log`/`Timber` centralizado ni un
árbol que se desactive en release.

### Diseño

1. Añadir Timber como dependencia (ver R4; entrada en el version catalog).
2. Plantar el árbol en `TaskTallyApplication.onCreate()`, solo en debug:

```kotlin
@HiltAndroidApp
class TaskTallyApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
```

3. Reemplazar los `catch (e: Exception)` que hoy descartan la excepción o solo
   copian `e.message` al estado, por un `Timber.e(e, "mensaje")` **sin incluir
   datos sensibles** (nunca token, contraseña ni contenido de usuario en el
   mensaje). El `UiState`/`UiEffect` sigue mostrando el texto apto para UI; Timber
   registra el diagnóstico técnico.

En release no hay árbol plantado, de modo que las llamadas a Timber son no-ops.

### Criterio de aceptación

- `Timber.plant` se llama exactamente una vez, condicionado a `BuildConfig.DEBUG`.
- Ningún `Timber.*(...)` recibe token, contraseña, email ni cuerpo de usuario.
- Los `catch` que antes se tragaban la excepción ahora la registran con Timber.

---

## R3 — Comparación explícita de rutas en AuthInterceptor

### Problema

```kotlin
if (originalRequest.url.pathSegments.contains("auth")) {
    return chain.proceed(originalRequest)
}
```

`contains("auth")` hace coincidir *cualquier* segmento igual a `auth` en toda la
ruta, no solo los endpoints de autenticación previstos. Es una comprobación frágil
e implícita; la guía pide comparar rutas de forma explícita.

### Diseño

Decidir el salto del token a partir del prefijo de ruta real de los endpoints que
no deben llevar `Authorization` (login, register, refresh). Se define una lista
explícita y se compara el inicio de la ruta:

```kotlin
private companion object {
    // Endpoints públicos que no deben enviar el token de acceso.
    val UNAUTHENTICATED_PATHS = listOf(
        "/api/auth/login",
        "/api/auth/register",
        "/api/auth/refresh",
    )
}

override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val path = request.url.encodedPath
    if (UNAUTHENTICATED_PATHS.any { path.equals(it, ignoreCase = true) }) {
        return chain.proceed(request)
    }
    // ... adjuntar Bearer token
}
```

Los prefijos exactos se ajustarán a las rutas reales declaradas en `AuthApi`
(se leen de sus anotaciones `@POST`/`@GET` durante la implementación). La intención
del diseño es sustituir la coincidencia difusa por una comparación explícita y
cerrada de rutas.

### Criterio de aceptación

- Solo los endpoints listados explícitamente omiten la cabecera `Authorization`.
- Una ruta autenticada que contenga por casualidad un segmento `auth` (p. ej.
  `/api/authors`) sí recibe el token.

---

## R4 — Consolidar dependencias en el version catalog

### Problema

`app/build.gradle.kts` mezcla `libs.*` con muchas coordenadas hardcodeadas y tiene
duplicados y conflictos de versión:

- `androidx.datastore:datastore-preferences:1.0.0` declarado **dos veces**.
- Material 3 declarado en varias versiones a la vez:
  `1.5.0-alpha09`, `libs.androidx.compose.material3` (`1.4.0`) y `libs.androidx.material3` (sin versión, vía BOM).
- `com.google.dagger:hilt-android` en `2.51` pero el testing de Hilt en `2.48`.
- `ksp`/plugins con versiones repetidas en `build.gradle.kts` y `app/build.gradle.kts`.
- Versiones sueltas: Room `2.6.1`, Coil `2.5.0`, Retrofit `2.9.0`, Moshi `1.14.0`,
  WorkManager, startup, etc.

### Diseño

1. Mover **todas** las versiones a `[versions]` y las coordenadas a `[libraries]` /
   `[plugins]` en `gradle/libs.versions.toml`. Agrupar por área (compose, hilt,
   room, red, work, test).
2. Resolver los conflictos **antes** de escribir el catálogo, eligiendo una sola
   versión por artefacto:
   - **Material 3:** una sola entrada. Dado que el proyecto ya usa el Compose BOM,
     la opción idiomática es declarar `androidx.compose.material3:material3` **sin
     versión** y dejar que el BOM la fije. Si se requiere una API de
     `1.5.0-alpha09`, se sube el BOM a una versión que la incluya en lugar de
     clavar la versión del artefacto. (Decisión a confirmar en implementación según
     qué API alpha se use realmente; por defecto: gobernar con el BOM.)
   - **DataStore:** una sola declaración.
   - **Hilt:** una sola versión para runtime y testing (la `2.51` actual).
3. En `app/build.gradle.kts`, sustituir cada literal por su alias `libs.*`.
4. Unificar la declaración de plugins (`ksp`, `hilt`, `compose`, `room`,
   `serialization`) vía el bloque `[plugins]` del catálogo, eliminando los
   `id(...) version "..."` sueltos.
5. Añadir las entradas nuevas que piden otros requisitos: `timber` (R2).

Ejemplo de entradas nuevas en el catálogo:

```toml
[versions]
timber = "5.0.1"
hilt = "2.51"
room = "2.6.1"
retrofit = "2.9.0"
# ...

[libraries]
timber = { module = "com.jakewharton.timber:timber", version.ref = "timber" }
hilt-android = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler = { module = "com.google.dagger:hilt-android-compiler", version.ref = "hilt" }
# ...
```

### Criterio de aceptación

- `app/build.gradle.kts` no contiene literales de versión en `dependencies {}`
  (todo vía `libs.*`), salvo justificación puntual comentada.
- No hay artefactos declarados más de una vez.
- Material 3, DataStore y Hilt quedan con una sola versión efectiva.
- El árbol de dependencias (`./gradlew :app:dependencies`) no muestra conflictos de
  Material 3 ni de Hilt. *(Verificación en máquina con SDK.)*

---

## R5 — Limpiar configuración de build obsoleta

### Problema

```kotlin
composeOptions {
    kotlinCompilerExtensionVersion = "1.1.1"
}
```

El proyecto aplica `org.jetbrains.kotlin.plugin.compose` (compilador Compose de
Kotlin 2.0). Con ese plugin, `kotlinCompilerExtensionVersion` ya no se usa y además
`1.1.1` es una versión muy antigua y engañosa.

### Diseño

- Eliminar el bloque `composeOptions { kotlinCompilerExtensionVersion = ... }`.
- `compileSdk`/`targetSdk` se mantienen en 36 (los valores actuales del repo). La
  guía menciona 37, pero ese es el objetivo de FacturaGo; subir el SDK es un cambio
  aparte con su propio riesgo y queda fuera de este alcance. Se deja anotado como
  seguimiento, no se toca aquí.
- `sourceCompatibility`/`targetCompatibility`/`jvmTarget` se dejan en 11 salvo que
  la actualización de dependencias lo exija; cualquier cambio de nivel de Java se
  trataría como decisión separada.

### Criterio de aceptación

- No queda `kotlinCompilerExtensionVersion` en el proyecto.
- El módulo compila con el plugin de Compose de Kotlin 2.0 sin ese bloque.
  *(Verificación en máquina con SDK.)*

---

## R6 — Patrón MVI: efectos de una sola vez con Channel

### Problema

Los eventos de una sola vez (mostrar un error, navegar) se modelan hoy dentro del
`UiState` (`errorMessage: String?`) y se limpian a mano con `clearError()`. Eso
provoca que un error se vuelva a mostrar tras una recomposición o un cambio de
configuración, y mezcla estado persistente con eventos efímeros. La guía pide
`sealed interface XxxUiEffect` emitido por `Channel(Channel.BUFFERED).receiveAsFlow()`.

### Diseño (pantalla piloto: `GemaTareas`)

Se aplica el patrón a **una** pantalla como referencia a seguir, sin reescribir
todas. `GemaTareas` es la candidata por ser representativa (carga, acciones,
errores).

1. Nuevo contrato de efectos `GemaTareasUiEffect`:

```kotlin
sealed interface GemaTareasUiEffect {
    data class ShowError(val message: String) : GemaTareasUiEffect
}
```

2. En `GemaTareasViewModel`, exponer el canal de efectos y dejar el `UiState` solo
   con estado persistente (se retira `errorMessage` del estado):

```kotlin
private val _uiEffect = Channel<GemaTareasUiEffect>(Channel.BUFFERED)
val uiEffect = _uiEffect.receiveAsFlow()

// en los catch, en vez de _uiState.update { it.copy(errorMessage = ...) }:
_uiEffect.send(GemaTareasUiEffect.ShowError("Error al iniciar tarea"))
Timber.e(e, "iniciarTarea falló")   // diagnóstico técnico sin datos sensibles
```

3. En `GemaTareasScreen`, colectar los efectos con el ciclo de vida y mostrarlos en
   un `SnackbarHostState`:

```kotlin
val snackbarHostState = remember { SnackbarHostState() }
LaunchedEffect(Unit) {
    viewModel.uiEffect.collect { effect ->
        when (effect) {
            is GemaTareasUiEffect.ShowError ->
                snackbarHostState.showSnackbar(effect.message)
        }
    }
}
```

4. Separar el composable **stateless** (recibe `uiState` y lambdas, apto para
   `@Preview`) del **stateful** (obtiene el ViewModel con `hiltViewModel()` y
   colecta estado y efectos). Hoy `GemaTareasScreen` mezcla ambos.

Las demás pantallas quedan como están en este PR; se documenta `GemaTareas` como el
patrón de referencia para migraciones futuras, para no inflar el alcance ni el
riesgo.

### Criterio de aceptación

- `GemaTareasUiState` ya no contiene `errorMessage`.
- Los errores de `GemaTareas` se emiten como `UiEffect` y se muestran una sola vez
  (no reaparecen tras recomposición ni rotación).
- Existe un composable stateless de `GemaTareas` renderizable en `@Preview`.

---

## Orden de implementación sugerido

1. **R4 + R5** (version catalog y limpieza de build) — habilita `buildConfig` y
   añade Timber; es la base de los demás.
2. **R1** (logging HTTP seguro) — depende de `BuildConfig.DEBUG`.
3. **R2** (Timber) — depende de la dependencia añadida en R4.
4. **R3** (rutas explícitas) — independiente, bajo riesgo.
5. **R6** (MVI effect piloto) — el más amplio; se deja al final.

Cada paso es un commit separado, en español e imperativo, siguiendo el estilo del
historial (`fix 🐛:`, `refactor ♻:`, `chore 🔨:`).

## Riesgos y mitigaciones

| Riesgo | Mitigación |
|--------|-----------|
| No se puede compilar aquí (sin SDK). | Criterios de aceptación objetivos por requisito; compilar/probar en el PR. |
| Resolver Material 3 vía BOM puede cambiar una versión usada por una API alpha. | Confirmar en implementación qué API alpha se usa; si es imprescindible, subir el BOM en vez de clavar el artefacto. |
| Retirar `errorMessage` del `UiState` rompe `GemaTareasScreen`. | El cambio de R6 toca estado, VM y pantalla en el mismo commit; es autocontenido. |
| Cambiar los prefijos de ruta de `AuthInterceptor` podría omitir un endpoint. | Derivar la lista de las anotaciones reales de `AuthApi` y revisar contra `TaskTallyApi`. |
