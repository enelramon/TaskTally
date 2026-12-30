# Plan de Remediación — TaskTally (`android-kotlin-dev.md`)

Auditoría del código fuente actual de **TaskTally** frente a las reglas de [android-kotlin-dev.md](../android-kotlin-dev.md) y hoja de ruta incremental por fases (PRs pequeños e independientes hacia `master`).

> [!IMPORTANT]
> **Lo que ya está bien encaminado (mantener):**
> - Version Catalog consolidado en [gradle/libs.versions.toml](../gradle/libs.versions.toml) y `BuildConfig` habilitado.
> - `HttpLoggingInterceptor` seguro con `redactHeader("Authorization")` y `Level.NONE` en release en [ApiModule.kt](../app/src/main/java/edu/ucne/tasktally/di/ApiModule.kt).
> - `UNAUTHENTICATED_PATHS` explícitas en [AuthInterceptor.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/interceptors/AuthInterceptor.kt).
> - `Timber.DebugTree()` inicializado solo en debug en [TaskTallyApplication.kt](../app/src/main/java/edu/ucne/tasktally/TaskTallyApplication.kt).
> - Patrón MVI con `UiEffect` + `Channel` y composable stateless ya implementado en `presentation/gema/tareas/` y `presentation/gema/tienda/`.
> - Cero usos de `SavedStateHandle` en ViewModels y workflow de CI activo en [android-ci.yml](../.github/workflows/android-ci.yml).

---

## Mapa de brechas detectadas

| Área | Severidad | Hallazgo verificado | Evidencia principal |
|------|-----------|---------------------|---------------------|
| **Build / Dependencias** | Crítica (P0) | Dependencias sin uso (`androidx.compose.material`, `protolite-well-known-types`) y clase muerta `MyWorkerFactory`. | [app/build.gradle.kts](../app/build.gradle.kts), [MyWorkerFactory.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/sync/MyWorkerFactory.kt) |
| **Logging / Privacidad** | Crítica (P0) | 6 archivos aún usan `android.util.Log` (incluye log del código de acceso `zoneCode` en release). `SyncWorker` captura y silencia excepciones sin loguear. | [RemoteDataSource.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/RemoteDataSource.kt), [JoinZoneRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt), [SyncWorker.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/sync/SyncWorker.kt) |
| **Null-safety / Auth** | Alta (P0) | 9 usos de `!!` (5 en red/auth) y ausencia de límite de reintentos 401 en `TokenAuthenticator`. | [TokenAuthenticator.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/interceptors/TokenAuthenticator.kt), [AuthRepository.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/AuthRepository.kt) |
| **Reglas de negocio** | Alta (P1) | `canjearRecompensa` no valida saldo suficiente ni evita doble canje (puede dejar puntos negativos). | [GemaRepositoryImpl.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/GemaRepositoryImpl.kt), [CanjearRecompensaUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/tienda/CanjearRecompensaUseCase.kt) |
| **Pureza de `domain/`** | Alta (P1) | `domain/` importa clases de `data/` (`Resource`, `AuthRepository`, DTOs) y de Android (`Log`, `WorkManager`). Dos casos de uso sin `operator fun invoke`. | [GemaRepository.kt](../app/src/main/java/edu/ucne/tasktally/domain/repository/GemaRepository.kt), [TriggerSyncUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/sync/TriggerSyncUseCase.kt), [UpdateZoneNameLocalUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/zona/UpdateZoneNameLocalUseCase.kt) |
| **Capa remota** | Media (P1) | `RemoteDataSource` solo cubre 3 endpoints y lanza `Exception` cruda en lugar de devolver `Result<Dto>`; el resto de repositorios llama a Retrofit directamente. | [RemoteDataSource.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/RemoteDataSource.kt) |
| **Navegación y ciclo de vida** | Media (P1–P2) | 5 usos de `collectAsState()` sin ciclo de vida; `BottomNavBar` y `NavigationGuard` reciben `NavController` en vez de callbacks/estado. | [TaskTallyApp.kt](../app/src/main/java/edu/ucne/tasktally/presentation/TaskTallyApp.kt), [TaskTallyNavHost.kt](../app/src/main/java/edu/ucne/tasktally/presentation/navigation/TaskTallyNavHost.kt), [BottomNavBar.kt](../app/src/main/java/edu/ucne/tasktally/presentation/componentes/BottomNavBar/BottomNavBar.kt) |
| **MVI en pantallas legacy** | Media (P2) | 9 de 11 ViewModels aún no usan `UiEffect`/`Channel` ni `Timber`; 6 `UiState` mantienen errores/mensajes/`navigateBack`; 3 pantallas sin `@Preview` y 2 sin composable stateless. | `presentation/auth/`, `presentation/mentor/`, `presentation/zona/` |
| **Pruebas** | Media (P2) | Solo existen 4 tests de repositorios; faltan tests de `AuthInterceptor`, `TokenAuthenticator`, `RemoteDataSource`, `UseCases` y `ViewModels`. | `app/src/test/java/edu/ucne/tasktally/` |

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
   - Eliminar [MyWorkerFactory.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/sync/MyWorkerFactory.kt) si no tiene usos (la aplicación inyecta directamente `HiltWorkerFactory`).
2. **Migrar todo `android.util.Log` a `Timber`** (sin registrar datos sensibles):
   - [RemoteDataSource.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/RemoteDataSource.kt)
   - [ZonaRepositoryImpl.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/ZonaRepositoryImpl.kt)
   - [JoinZoneRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt) *(retirar `zoneCode` del log)*
   - [LeaveZoneRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/zona/LeaveZoneRemoteUseCase.kt)
   - [GemaTareaCard.kt](../app/src/main/java/edu/ucne/tasktally/presentation/componentes/TareaCard/GemaTareaCard.kt) y [TareaCard.kt](../app/src/main/java/edu/ucne/tasktally/presentation/componentes/TareaCard/TareaCard.kt)
   - Registrar el fallo en [SyncWorker.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/sync/SyncWorker.kt) con `Timber.e(e, "SyncWorker falló")`.
3. **Eliminar `!!` y endurecer `TokenAuthenticator`**:
   - Sustituir `response.body()!!` por manejo seguro (`val body = response.body() ?: return ...`) en [TokenAuthenticator.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/interceptors/TokenAuthenticator.kt) y [AuthRepository.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/AuthRepository.kt).
   - Eliminar `!!` en [GemaRepositoryImpl.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/GemaRepositoryImpl.kt), [RecompensaViewModel.kt](../app/src/main/java/edu/ucne/tasktally/presentation/mentor/recompensas/RecompensaViewModel.kt), [TareaViewModel.kt](../app/src/main/java/edu/ucne/tasktally/presentation/mentor/tareas/TareaViewModel.kt) y [ZonaScreen.kt](../app/src/main/java/edu/ucne/tasktally/presentation/zona/ZonaScreen.kt).
   - Agregar conteo de `priorResponse` (p. ej. máximo 1–2 intentos) y `Timber.w` en [TokenAuthenticator.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/interceptors/TokenAuthenticator.kt) para cortar bucles 401.

### Criterios de aceptación
- Cero coincidencias de `android.util.Log` y de `!!` en `app/src/main/java/`.
- `./gradlew :app:lintDebug testDebugUnitTest assembleDebug assembleRelease` en verde.

---

## Fase 2 — Pureza de `domain/` y reglas de negocio (P1)

**Objetivo:** que `domain/` no dependa de `data/` ni del SDK de Android, y proteger las invariantes de puntos y tareas.

### Tareas
1. **Validaciones de negocio en `domain/usecases/`**:
   - En [CanjearRecompensaUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/tienda/CanjearRecompensaUseCase.kt) y [GemaRepositoryImpl.kt](../app/src/main/java/edu/ucne/tasktally/data/repositories/GemaRepositoryImpl.kt): validar que la recompensa exista, no esté `canjeada` y `puntosDisponibles >= recompensa.precio` antes de descontar (evitar saldos negativos). Devolver resultado tipado (`Resource` o `sealed interface`) en lugar de `Unit` silencioso.
   - En [IniciarTareaUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/tareas/IniciarTareaUseCase.kt) y [CompletarTareaUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/tareas/CompletarTareaUseCase.kt): validar transiciones válidas de estado para evitar acreditar puntos duplicados.
   - Validar `puntos > 0` / `precio > 0` en los casos de uso de creación y edición del Mentor.
2. **Desacoplar `domain/` de `data/` y Android**:
   - Mover `Resource<T>` a `domain/common/Resource.kt` (o paquete equivalente en `domain/`) y actualizar imports.
   - Definir `domain/repository/AuthRepository.kt` + `domain/models/UserData.kt` y vincular `AuthRepositoryImpl` en [RepositoryModule.kt](../app/src/main/java/edu/ucne/tasktally/di/RepositoryModule.kt).
   - Extraer `SyncScheduler` (interfaz en `domain/`) implementada con `WorkManager` en `data/remote/sync/`, quitando el import de Android de [TriggerSyncUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/sync/TriggerSyncUseCase.kt).
   - Quitar `android.util.Log` e imports de DTOs en [JoinZoneRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/zona/JoinZoneRemoteUseCase.kt), [LeaveZoneRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/gema/zona/LeaveZoneRemoteUseCase.kt) y [UpdateZoneCodeRemoteUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/mentor/zona/UpdateZoneCodeRemoteUseCase.kt) (delegando en `ZonaRepository`).
3. **Uniformar casos de uso**: añadir `operator fun invoke` a [UpdateZoneNameLocalUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/zona/UpdateZoneNameLocalUseCase.kt) y [UpsertZonaLocalUseCase.kt](../app/src/main/java/edu/ucne/tasktally/domain/usecases/zona/UpsertZonaLocalUseCase.kt).

### Criterios de aceptación
- Cero imports de `android.*` y de `edu.ucne.tasktally.data.*` dentro de `domain/`.
- Todos los `UseCase` implementan `operator fun invoke`.
- Los tests unitarios de `GemaRepositoryImplTest` y los nuevos tests de `CanjearRecompensaUseCase` garantizan que nunca se producen saldos negativos.

---

## Fase 3 — Estandarización de la capa remota (`RemoteDataSource`) (P1)

**Objetivo:** unificar el manejo de red bajo la cadena `Api (Response<Dto>)` → `RemoteDataSource (Result<Dto>)` → `RepositoryImpl (Resource<T>)`.

### Tareas
1. Refactorizar [RemoteDataSource.kt](../app/src/main/java/edu/ucne/tasktally/data/remote/RemoteDataSource.kt) con un helper seguro (`safeApiCall`) que:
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
   - [TaskTallyApp.kt](../app/src/main/java/edu/ucne/tasktally/presentation/TaskTallyApp.kt)
   - [TaskTallyNavHost.kt](../app/src/main/java/edu/ucne/tasktally/presentation/navigation/TaskTallyNavHost.kt)
   - [NavigationGuard.kt](../app/src/main/java/edu/ucne/tasktally/presentation/navigation/NavigationGuard.kt)
2. **State hoisting en navegación**:
   - En [BottomNavBar.kt](../app/src/main/java/edu/ucne/tasktally/presentation/componentes/BottomNavBar/BottomNavBar.kt): pasar `currentRoute: String?` y `onNavigate: (Screen) -> Unit` desde `TaskTallyApp` en lugar de recibir `NavController`, y corregir `BottomNavBarPreview` para renderizar `XrNavigationBar` envuelto en `TaskTallyTheme` (sin `NavController(LocalContext.current)`).
   - En [NavigationGuard.kt](../app/src/main/java/edu/ucne/tasktally/presentation/navigation/NavigationGuard.kt): recibir callbacks `onUnauthenticated` y `onUnauthorizedRole` (o el estado de sesión ya colectado por `TaskTallyNavHost`) en vez de `NavController` y un segundo `hiltViewModel<LoginViewModel>()`.
3. ***(Opcional — PR separado bajo decisión explícita)*** **Migración a Navigation 3**:
   - Sustituir `navigation-compose` por `androidx.navigation3:navigation3-runtime` y `navigation3-ui`.
   - Hacer que `Screen` implemente `NavKey`, reemplazar `rememberNavController()` + `NavHost` por `rememberNavBackStack(...)` + `NavDisplay` + `entryProvider`, manteniendo los ViewModels sin `SavedStateHandle`.

### Criterios de aceptación
- Cero usos de `collectAsState()` sin ciclo de vida en `presentation/`.
- Ningún componente reutilizable (`presentation/componentes/`) recibe `NavController`.

---

## Fase 5 — Migración incremental a MVI completo en pantallas legacy (P2)

**Objetivo:** llevar el resto de flujos al estándar ya establecido en `GemaTareas` y `GemaTienda` (`UiState` sin eventos efímeros, `UiEvent`, `UiEffect` por `Channel`, composable stateful + stateless y `@Preview` en `TaskTallyTheme`), en **un PR por flujo**:

1. **PR 5.1 — Flujo `auth/`** ([LoginScreen.kt](../app/src/main/java/edu/ucne/tasktally/presentation/auth/LoginScreen.kt), [LoginViewModel.kt](../app/src/main/java/edu/ucne/tasktally/presentation/auth/LoginViewModel.kt), [RegisterScreen.kt](../app/src/main/java/edu/ucne/tasktally/presentation/auth/RegisterScreen.kt), [RegisterViewModel.kt](../app/src/main/java/edu/ucne/tasktally/presentation/auth/RegisterViewModel.kt)):
   - Extraer `LoginUiState`, `LoginUiEvent`, `LoginUiEffect` y `RegisterUiState`, `RegisterUiEvent`, `RegisterUiEffect`.
   - Resolver `// TODO Manejar ERRORESSSS` en [LoginScreen.kt](../app/src/main/java/edu/ucne/tasktally/presentation/auth/LoginScreen.kt) mediante `SnackbarHost` + `UiEffect.ShowError`.
   - Separar `LoginContent` stateless y agregar `@Preview` en `RegisterScreen` envuelto en `TaskTallyTheme`.
2. **PR 5.2 — Flujo `zona/`** (`ZonaScreen`/`ZonaViewModel` y `ZoneAccessScreen`/`ZoneAccessViewModel`):
   - Migrar mensajes/errores y redirección de acceso a `UiEffect` por `Channel`.
   - Separar composable stateless en `ZoneAccessScreen` y añadir `@Preview` en ambas pantallas.
3. **PR 5.3 — Flujo `mentor/tareas/`** (`CreateTarea` y `ListTarea`):
   - Migrar `error`, `message` y `navigateBack` de `UiState` a `UiEffect` (`ShowError`, `ShowMessage`, `NavigateBack`) eliminando `onNavigationHandled()` y `onMessageShown()`.
   - Añadir `Timber.e` en los `catch` y revisar los `TODO` de campos `repetir`/`dias` en [TareaViewModel.kt](../app/src/main/java/edu/ucne/tasktally/presentation/mentor/tareas/TareaViewModel.kt).
4. **PR 5.4 — Flujo `mentor/recompensas/`** (`CreateRecompensa` y `ListRecompensa`):
   - Migrar `error`, `message` y `navigateBack` de `UiState` a `UiEffect` y añadir `Timber.e`.
5. **PR 5.5 — Flujo `mentor/perfil/` y pulido de `@Preview`**:
   - Introducir `PerfilUiEvent` / `PerfilUiEffect` en `PerfilViewModel`.
   - Envolver en `TaskTallyTheme` el preview de [GemaTareasScreen.kt](../app/src/main/java/edu/ucne/tasktally/presentation/gema/tareas/GemaTareasScreen.kt) y reemplazar `TaskTallyAppPreview` si depende de `hiltViewModel()`.

### Criterios de aceptación
- Cada pantalla migrada cumple: `UiState` libre de flags efímeros, `UiEffect` con `Channel(Channel.BUFFERED).receiveAsFlow()`, composable stateless con al menos un `@Preview` en `TaskTallyTheme` y logging de errores vía `Timber`.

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
   - Tests de `GemaTareasViewModel` y `GemaTiendaViewModel` (emisión de `UiEffect` ante error, actualización de `UiState` y llamada a `TriggerSyncUseCase`).
   - Tests de `LoginViewModel` y `TareaViewModel` tras su migración a MVI.

### Validación obligatoria por cada PR
```bash
./gradlew :app:lintDebug testDebugUnitTest assembleDebug assembleRelease --stacktrace
```
*(Si se valida UI interactivamente con `android` CLI: `android run` + `android layout`/`android screen` o renderizado de `@Preview` en Compose Preview.)*

---

## Nota sobre Navigation 3

Se recomienda completar primero las Fases 1–3 y 4.1–4.2 sobre `navigation-compose` actual y dejar la migración a **Navigation 3** (Fase 4.3) como un PR independiente para aislar riesgos de cambio de librería de las mejoras de calidad y estabilidad.
