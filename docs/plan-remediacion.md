# Plan de Remediación — TaskTally (`android-kotlin-dev.md`)

> [!NOTE]
> **Estado: Completado (100%).** Todas las fases (1 a 6, incluida la migración opcional a Jetpack Navigation 3 y la unificación a MVI de estado único sin `Channel`) fueron implementadas, validadas y fusionadas en `master`.

Auditoría del código fuente de **TaskTally** frente a las reglas de [android-kotlin-dev.md](../android-kotlin-dev.md) y hoja de ruta ejecutada por fases hacia `master`.

> [!IMPORTANT]
> **Lo que ya está bien encaminado (mantener):**
> - Version Catalog consolidado en [gradle/libs.versions.toml](../gradle/libs.versions.toml) y `BuildConfig` habilitado.
> - `HttpLoggingInterceptor` seguro con `redactHeader("Authorization")` y `Level.NONE` en release en [ApiModule.kt](../app/src/main/java/com/sagrd/tasktally/di/ApiModule.kt).
> - `UNAUTHENTICATED_PATHS` explícitas en [AuthInterceptor.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/interceptors/AuthInterceptor.kt).
> - `Timber.DebugTree()` inicializado solo en debug en [TaskTallyApplication.kt](../app/src/main/java/com/sagrd/tasktally/TaskTallyApplication.kt).
> - Patrón MVI de estado único (`StateFlow<XxxUiState>` + `onEvent`, sin `Channel`) con composables stateless y `@Preview` en `TaskTallyTheme`.
> - Cero usos de `SavedStateHandle` en ViewModels y workflow de CI activo en [android-ci.yml](../.github/workflows/android-ci.yml).

---

## Mapa de brechas detectadas

| Área | Severidad | Hallazgo verificado | Evidencia principal |
|------|-----------|---------------------|---------------------|
| **Build / Dependencias** | Crítica (P0) | Dependencias sin uso (`androidx.compose.material`, `protolite-well-known-types`) y clase muerta `MyWorkerFactory`. | [app/build.gradle.kts](../app/build.gradle.kts), [MyWorkerFactory.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/sync/MyWorkerFactory.kt) |
| **Logging / Privacidad** | Crítica (P0) | 6 archivos aún usan `android.util.Log` (incluye log del código de acceso `zoneCode` en release). `SyncWorker` captura y silencia excepciones sin loguear. | [RemoteDataSource.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/RemoteDataSource.kt), [JoinZoneRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt), [SyncWorker.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/sync/SyncWorker.kt) |
| **Null-safety / Auth** | Alta (P0) | 9 usos de `!!` (5 en red/auth) y ausencia de límite de reintentos 401 en `TokenAuthenticator`. | [TokenAuthenticator.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/interceptors/TokenAuthenticator.kt), [AuthRepository.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/AuthRepository.kt) |
| **Reglas de negocio** | Alta (P1) | `canjearRecompensa` no valida saldo suficiente ni evita doble canje (puede dejar puntos negativos). | [GemaRepositoryImpl.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/GemaRepositoryImpl.kt), [CanjearRecompensaUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/tienda/CanjearRecompensaUseCase.kt) |
| **Pureza de `domain/`** | Alta (P1) | `domain/` importa clases de `data/` (`Resource`, `AuthRepository`, DTOs) y de Android (`Log`, `WorkManager`). Dos casos de uso sin `operator fun invoke`. | [GemaRepository.kt](../app/src/main/java/com/sagrd/tasktally/domain/repository/GemaRepository.kt), [TriggerSyncUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/sync/TriggerSyncUseCase.kt), [UpdateZoneNameLocalUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/zona/UpdateZoneNameLocalUseCase.kt) |
| **Capa remota** | Media (P1) | `RemoteDataSource` solo cubre 3 endpoints y lanza `Exception` cruda en lugar de devolver `Result<Dto>`; el resto de repositorios llama a Retrofit directamente. | [RemoteDataSource.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/RemoteDataSource.kt) |
| **Navegación y ciclo de vida** | Media (P1–P2) | 5 usos de `collectAsState()` sin ciclo de vida; `BottomNavBar` y `NavigationGuard` reciben `NavController` en vez de callbacks/estado. | [TaskTallyApp.kt](../app/src/main/java/com/sagrd/tasktally/presentation/TaskTallyApp.kt), [TaskTallyNavHost.kt](../app/src/main/java/com/sagrd/tasktally/presentation/navigation/TaskTallyNavHost.kt), [BottomNavBar.kt](../app/src/main/java/com/sagrd/tasktally/presentation/componentes/BottomNavBar/BottomNavBar.kt) |
| **MVI en pantallas** | Media (P2) | Unificar todos los ViewModels bajo MVI de estado único (`UiState` + `UiEvent`, sin `Channel`), logging con `Timber`, composables stateless y `@Preview` en `TaskTallyTheme`. | `presentation/` |
| **Pruebas** | Media (P2) | Solo existen 4 tests de repositorios; faltan tests de `AuthInterceptor`, `TokenAuthenticator`, `RemoteDataSource`, `UseCases` y `ViewModels`. | `app/src/test/java/com/sagrd/tasktally/` |

---

## Secuencia recomendada de ejecución

```mermaid
flowchart LR
    F1["Fase 1 (P0)<br/>Build, Timber y Null-Safety"] --> F2["Fase 2 (P1)<br/>Dominio y Reglas de Negocio"]
    F1 --> F3["Fase 3 (P1)<br/>RemoteDataSource y Red"]
    F2 --> F4["Fase 4 (P1-P2)<br/>Navegación y Lifecycle"]
    F3 --> F4
    F4 --> F5["Fase 5 (P2)<br/>MVI en Pantallas Legacy"]
    F5 --> F6["Fase 6 (P2)<br/>Cobertura de Pruebas"]
```

---

## Fase 1 — Build, logging seguro y estabilidad crítica (P0)

**Objetivo:** corregir errores latentes de configuración, fugas en logs y crashes potenciales por `!!` o bucles 401.

### Tareas
1. **Limpiar dependencias y código muerto** en [app/build.gradle.kts](../app/build.gradle.kts) y [gradle/libs.versions.toml](../gradle/libs.versions.toml):
   - Eliminar `libs.androidx.compose.material` (Material 2 sin usos) y `libs.protolite.well-known-types` (sin referencias).
   - Eliminar [MyWorkerFactory.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/sync/MyWorkerFactory.kt) si no tiene usos (la aplicación inyecta directamente `HiltWorkerFactory`).
2. **Migrar todo `android.util.Log` a `Timber`** (sin registrar datos sensibles):
   - [RemoteDataSource.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/RemoteDataSource.kt)
   - [ZonaRepositoryImpl.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/ZonaRepositoryImpl.kt)
   - [JoinZoneRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt) *(retirar `zoneCode` del log)*
   - [LeaveZoneRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/zona/LeaveZoneRemoteUseCase.kt)
   - [GemaTareaCard.kt](../app/src/main/java/com/sagrd/tasktally/presentation/componentes/TareaCard/GemaTareaCard.kt) y [TareaCard.kt](../app/src/main/java/com/sagrd/tasktally/presentation/componentes/TareaCard/TareaCard.kt)
   - Registrar el fallo en [SyncWorker.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/sync/SyncWorker.kt) con `Timber.e(e, "SyncWorker falló")`.
3. **Eliminar `!!` y endurecer `TokenAuthenticator`**:
   - Sustituir `response.body()!!` por manejo seguro (`val body = response.body() ?: return ...`) en [TokenAuthenticator.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/interceptors/TokenAuthenticator.kt) y [AuthRepository.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/AuthRepository.kt).
   - Eliminar `!!` en [GemaRepositoryImpl.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/GemaRepositoryImpl.kt), [RecompensaViewModel.kt](../app/src/main/java/com/sagrd/tasktally/presentation/mentor/recompensas/RecompensaViewModel.kt), [TareaViewModel.kt](../app/src/main/java/com/sagrd/tasktally/presentation/mentor/tareas/TareaViewModel.kt) y [ZonaScreen.kt](../app/src/main/java/com/sagrd/tasktally/presentation/zona/ZonaScreen.kt).
   - Agregar conteo de `priorResponse` (p. ej. máximo 1–2 intentos) y `Timber.w` en [TokenAuthenticator.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/interceptors/TokenAuthenticator.kt) para cortar bucles 401.

### Criterios de aceptación
- Cero coincidencias de `android.util.Log` y de `!!` en `app/src/main/java/`.
- `./gradlew :app:lintDebug testDebugUnitTest assembleDebug assembleRelease` en verde.

---

## Fase 2 — Pureza de `domain/` y reglas de negocio (P1)

**Objetivo:** que `domain/` no dependa de `data/` ni del SDK de Android, y proteger las invariantes de puntos y tareas.

### Tareas
1. **Validaciones de negocio en `domain/usecases/`**:
   - En [CanjearRecompensaUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/tienda/CanjearRecompensaUseCase.kt) y [GemaRepositoryImpl.kt](../app/src/main/java/com/sagrd/tasktally/data/repositories/GemaRepositoryImpl.kt): validar que la recompensa exista, no esté `canjeada` y `puntosDisponibles >= recompensa.precio` antes de descontar (evitar saldos negativos). Devolver resultado tipado (`Resource` o `sealed interface`) en lugar de `Unit` silencioso.
   - En [IniciarTareaUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/tareas/IniciarTareaUseCase.kt) y [CompletarTareaUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/tareas/CompletarTareaUseCase.kt): validar transiciones válidas de estado para evitar acreditar puntos duplicados.
   - Validar `puntos > 0` / `precio > 0` en los casos de uso de creación y edición del Mentor.
2. **Desacoplar `domain/` de `data/` y Android**:
   - Mover `Resource<T>` a `domain/common/Resource.kt` (o paquete equivalente en `domain/`) y actualizar imports.
   - Definir `domain/repository/AuthRepository.kt` + `domain/models/UserData.kt` y vincular `AuthRepositoryImpl` en [RepositoryModule.kt](../app/src/main/java/com/sagrd/tasktally/di/RepositoryModule.kt).
   - Extraer `SyncScheduler` (interfaz en `domain/`) implementada con `WorkManager` en `data/remote/sync/`, quitando el import de Android de [TriggerSyncUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/sync/TriggerSyncUseCase.kt).
   - Quitar `android.util.Log` e imports de DTOs en [JoinZoneRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt), [LeaveZoneRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/gema/zona/LeaveZoneRemoteUseCase.kt) y [UpdateZoneCodeRemoteUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/mentor/zona/UpdateZoneCodeRemoteUseCase.kt) (delegando en `ZonaRepository`).
3. **Uniformar casos de uso**: añadir `operator fun invoke` a [UpdateZoneNameLocalUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/zona/UpdateZoneNameLocalUseCase.kt) y [UpsertZonaLocalUseCase.kt](../app/src/main/java/com/sagrd/tasktally/domain/usecases/zona/UpsertZonaLocalUseCase.kt).

### Criterios de aceptación
- Cero imports de `android.*` y de `com.sagrd.tasktally.data.*` dentro de `domain/`.
- Todos los `UseCase` implementan `operator fun invoke`.
- Los tests unitarios de `GemaRepositoryImplTest` y los nuevos tests de `CanjearRecompensaUseCase` garantizan que nunca se producen saldos negativos.

---

## Fase 3 — Estandarización de la capa remota (`RemoteDataSource`) (P1)

**Objetivo:** unificar el manejo de red bajo la cadena `Api (Response<Dto>)` → `RemoteDataSource (Result<Dto>)` → `RepositoryImpl (Resource<T>)`.

### Tareas
1. Refactorizar [RemoteDataSource.kt](../app/src/main/java/com/sagrd/tasktally/data/remote/RemoteDataSource.kt) con un helper seguro (`safeApiCall`) que:
   - Valide `response.isSuccessful` y cuerpo no nulo sin `!!`.
   - Capture `HttpException`, `IOException` y `Exception`, registre con `Timber.e` (sin credenciales ni tokens) y retorne `Result<T>`.
2. Migrar gradualmente las llamadas directas a `TaskTallyApi` / `AuthApi` dentro de `AuthRepository`, `GemaRepositoryImpl`, `MentorRepositoryImpl` y `ZonaRepositoryImpl` para pasar por `RemoteDataSource` (o datasources por área: `AuthRemoteDataSource`, `GemaRemoteDataSource`, `MentorRemoteDataSource`, `ZonaRemoteDataSource`), conservando el comportamiento offline-first con Room.

### Criterios de aceptación
- Ningún método de `RemoteDataSource` lanza excepciones sin capturar ni usa `!!`.
- Los 4 tests de repositorios existentes pasan (actualizando mocks al datasource cuando corresponda).

---

## Fase 4 — Navegación, ciclo de vida y state hoisting (P1–P2)

**Objetivo:** evitar recolección de flujos fuera de ciclo de vida y desacoplar los componentes UI de `NavController`.

### Tareas
1. **Reemplazar `collectAsState()` por `collectAsStateWithLifecycle()`** en:
   - [TaskTallyApp.kt](../app/src/main/java/com/sagrd/tasktally/presentation/TaskTallyApp.kt)
   - [TaskTallyNavHost.kt](../app/src/main/java/com/sagrd/tasktally/presentation/navigation/TaskTallyNavHost.kt)
   - [NavigationGuard.kt](../app/src/main/java/com/sagrd/tasktally/presentation/navigation/NavigationGuard.kt)
2. **State hoisting en navegación**:
   - En [BottomNavBar.kt](../app/src/main/java/com/sagrd/tasktally/presentation/componentes/BottomNavBar/BottomNavBar.kt): pasar `currentRoute: String?` y `onNavigate: (Screen) -> Unit` desde `TaskTallyApp` en lugar de recibir `NavController`, y corregir `BottomNavBarPreview` para renderizar `XrNavigationBar` envuelto en `TaskTallyTheme` (sin `NavController(LocalContext.current)`).
   - En [NavigationGuard.kt](../app/src/main/java/com/sagrd/tasktally/presentation/navigation/NavigationGuard.kt): recibir callbacks `onUnauthenticated` y `onUnauthorizedRole` (o el estado de sesión ya colectado por `TaskTallyNavHost`) en vez de `NavController` y un segundo `hiltViewModel<LoginViewModel>()`.
3. ***(Opcional — PR separado bajo decisión explícita)*** **Migración a Navigation 3**:
   - Sustituir `navigation-compose` por `androidx.navigation3:navigation3-runtime` y `navigation3-ui`.
   - Hacer que `Screen` implemente `NavKey`, reemplazar `rememberNavController()` + `NavHost` por `rememberNavBackStack(...)` + `NavDisplay` + `entryProvider`, manteniendo los ViewModels sin `SavedStateHandle`.

### Criterios de aceptación
- Cero usos de `collectAsState()` sin ciclo de vida en `presentation/`.
- Ningún componente reutilizable (`presentation/componentes/`) recibe `NavController`.

---

## Fase 5 — Unificación MVI de estado único en todas las pantallas (P2)

**Objetivo:** alinear todos los flujos al estándar MVI de estado único (`StateFlow<XxxUiState>` sin `Channel` ni `*UiEffect`, `onEvent` único, consumo explícito con `UserMessageShown`/`NavigationHandled`, `Timber`, composable stateful + stateless y `@Preview` en `TaskTallyTheme`):

1. **Flujos `gema/`** (`GemaTareas` y `GemaTienda`): mover mensajes de error/éxito a `UiState` (retirando `Channel` y `*UiEffect`) y limpiar vía evento `UserMessageShown`.
2. **Flujo `auth/`** (`Login` y `Register`): `UiState` + `UiEvent`, resolver manejo de errores con `SnackbarHost`, separar `LoginContent`/`RegisterContent` stateless y añadir `@Preview` en `TaskTallyTheme`.
3. **Flujo `zona/`** (`Zona` y `ZoneAccess`): `UiState` + `UiEvent`, `Timber`, separar `ZonaContent`/`ZoneAccessContent` stateless y añadir `@Preview` en `TaskTallyTheme`.
4. **Flujos `mentor/`** (`CreateTarea`, `ListTarea`, `CreateRecompensa`, `ListRecompensa`, `Perfil`): unificar `onEvent`, `SnackbarHost` sin ocultar datos locales ante fallo remoto, `Timber`, desacoplar `PerfilViewModel` hacia `GetCurrentUserUseCase` y pulir `@Preview`.

### Criterios de aceptación
- Cero usos de `Channel` o `*UiEffect` en `presentation/`.
- Todos los ViewModels exponen `StateFlow<XxxUiState>` con `onEvent(...)` y `Timber`, y cada pantalla cuenta con composable stateless y `@Preview` en `TaskTallyTheme`.

---

## Fase 6 — Cobertura de pruebas y verificación continua (P2)

**Objetivo:** blindar las partes críticas de seguridad, dominio y presentación con pruebas unitarias rápidas (JUnit 4 + MockK + `coroutines-test`).

### Tareas
1. **Seguridad y red:**
   - `AuthInterceptorTest`: verificar que `/api/auth/login`, `/api/auth/register` y `/api/auth/refresh` omiten `Authorization`, mientras que `/api/auth/me`, `/api/auth/logout` y rutas como `/api/authors` sí reciben el token Bearer.
   - `TokenAuthenticatorTest`: verificar refresco exitoso, limpieza de sesión al fallar y corte del límite de reintentos 401.
   - `RemoteDataSourceTest`: verificar manejo de 2xx con body nulo, HTTP 4xx/5xx e `IOException`.
2. **Dominio y ViewModels:**
   - Tests de `CanjearRecompensaUseCase` (saldo insuficiente, recompensa ya canjeada, canje válido).
   - Tests de `GemaTareasViewModel` y `GemaTiendaViewModel` (exposición de `userMessage` en `UiState`, limpieza vía `UserMessageShown`, actualización de estado y llamada a `TriggerSyncUseCase`).
   - Tests de `LoginViewModel` y `TareaViewModel` tras su migración a MVI.

### Validación obligatoria por cada PR
```bash
./gradlew :app:lintDebug testDebugUnitTest assembleDebug assembleRelease --stacktrace
```
*(Si se valida UI interactivamente con `android` CLI: `android run` + `android layout`/`android screen` o renderizado de `@Preview` en Compose Preview.)*

---

## Nota sobre Navigation 3

Las Fases 1–3 y 4.1–4.2 se completaron primero sobre `navigation-compose`, y posteriormente la **Fase 4.3 (migración a Navigation 3)** se ejecutó y fusionó en un PR independiente (`PR #7`).
