# Documento de Diseño: Migración de TaskTally a Firebase

- **Estado:** Diseño listo para implementación
- **Base del repositorio:** `master` (AGP `9.0.1`, Gradle `9.1.0`, Built-in Kotlin `2.2.21`, KSP `2.3.6`, Hilt `2.59.2`, Navigation 3 `1.2.2`, R8 activo, Robolectric `4.18.1`, JaCoCo `0.8.14`)
- **Documentos origen (requisitos):** [plan-migracion-firebase.md](../../../docs/plan-migracion-firebase.md) y [spec-migracion-firebase.md](../../../docs/spec-migracion-firebase.md)
- **Referencia arquitectónica probada:** `FacturaGo`
- **Convención de nombres:** "tutor" corresponde al rol `mentor` del código; los nombres de paquetes y clases existentes se conservan salvo donde se indique.

> Este documento es el nivel de diseño del flujo de especificación de Kiro (requisitos → diseño → tareas). Toma los requisitos ya expresados en el plan y la spec de migración y describe *cómo* se construye la solución: arquitectura, componentes, modelos de datos, manejo de errores y estrategia de pruebas. Las afirmaciones sobre el estado actual del código se verificaron contra el repositorio en `master`.

---

## 1. Visión general

TaskTally hoy depende de un backend REST propio (`https://tasktallyapp.runasp.net/`, C# + SQL Server) con una capa de sincronización manual: Room como caché local, `SyncWorker`/WorkManager para subir cambios pendientes, flags `isPending*` por entidad y DataStore para los tokens de acceso. Este diseño sustituye todo ese backend y toda esa maquinaria por una arquitectura **serverless offline-first** sobre Firebase en el plan Spark (gratuito):

- **Firebase Authentication** — Google Sign-In (Credential Manager) para tutores; Anónimo para Gemas.
- **Cloud Firestore** — caché persistente del SDK y escrituras en lote atómicas (*batched writes*) como única fuente de verdad y de sincronización.
- **Firestore Security Rules** — integridad del dominio validada en el servidor y cubierta por pruebas contra el Firestore Emulator.
- **Firebase App Check** — `DebugAppCheckProviderFactory` en debug y `PlayIntegrityAppCheckProviderFactory` en release.

No hay usuarios ni datos que migrar (corte limpio), no se usan Cloud Functions ni Firebase Storage (las imágenes son drawables locales) y no se mantiene el backend REST en paralelo.

### 1.1 Trazabilidad requisito → diseño

| # | Requisito (de plan/spec) | Dónde se resuelve en este diseño |
|---|---|---|
| R1 | Corte limpio, sin datos a migrar | §3 (modelo nuevo sin capa de compatibilidad) |
| R2 | Tutor con Google Sign-In (Credential Manager); aprovisionamiento/recuperación idempotente | §4.1, §5.1 |
| R3 | Gema sin cuenta: vincula teléfono por QR de un solo uso | §4.2, §5.2, §6 (reglas de vínculo) |
| R4 | Tareas a nivel de zona, con periodicidad y alcance | §4.3, §4.4, §6 |
| R5 | Canjes repetibles mientras haya saldo (sin estado `canjeada`) | §4.5, §6 |
| R6 | Operaciones offline-first sin transacciones (batched writes) | §4.5, §5.3 |
| R7 | Integridad de puntos y un solo uso garantizados en el servidor | §6 (Security Rules) |
| R8 | IDs de negocio como `String` | §4.6, §5.1 |
| R9 | Preservar MVI de estado único + Navigation 3 | §5.5 |
| R10 | CI en verde (build JDK 25 + reglas en emulador) | §7, §8.3 |

---

## 2. Arquitectura

### 2.1 Capas

Se conserva la arquitectura limpia actual; solo cambia la capa de datos de "Retrofit + Room + Sync" a "Firestore + FirebaseAuth".

```
Screen (Compose)
   │   state hoisting
   ▼
ViewModel (MVI: un único UiState, sin Channel/SharedFlow)
   │
   ▼
UseCase (domain/, puro)
   │
   ▼
Repository (interfaz en domain/repository/)
   │
   ▼
RepositoryImpl (data/) ──► FirebaseAuth
                       └─► Cloud Firestore (caché persistente del SDK)
```

Desaparecen de la capa de datos: `data/remote/` (Retrofit/Moshi/DTOs/interceptors), `data/local/` (Room/DAOs/entidades/DataStore), `data/remote/sync/` + `SyncWorker` + WorkManager, y los flags `isPending*`. La caché persistente de Firestore y su cola de escrituras encoladas reemplazan todo eso. El indicador de "pendiente de sincronizar" se deriva de `snapshot.metadata.hasPendingWrites()`.

### 2.2 Principios de diseño adoptados de FacturaGo

1. **Arranque único en `TaskTallyApplication.onCreate()`**, en este orden: `Timber` → configurar persistencia offline de Firestore una sola vez → `AppCheckInitializer.install()`.
2. **DI sin configuración de settings dentro de Hilt:** `FirebaseModule` solo provee los singletons ya inicializados (`Firebase.auth`, `Firebase.firestore`).
3. **Mappers explícitos sin reflexión:** cada colección tiene un `*Mapper` con un `object Fields` de constantes de nombre de campo, `toCreateMap(...)` y `fromSnapshot(DocumentSnapshot)`. No se usa `toObject()` (100% seguro bajo R8).
4. **App Check dividido por variante** vía *source sets* (`src/debug/` y `src/release/`), no por lógica en tiempo de ejecución.

### 2.3 Flujo offline-first (decisión clave)

Las [transacciones de Firestore fallan sin conexión](https://firebase.google.com/docs/firestore/manage-data/transactions), por lo que **no se usan transacciones**. Toda operación de negocio que debe funcionar offline (iniciar, completar, canjear, CRUD de tutor) se implementa como **batched write** con `FieldValue.increment(...)`:

- Los incrementos/decrementos relativos se encolan sin sobrescribir deltas concurrentes.
- La integridad se valida en el servidor con `getAfter()` al reconectar; si la regla rechaza, el SDK revierte la caché local y la app avisa vía `addOnFailureListener`.
- `.await()` solo se usa en operaciones estrictamente online (auth, generar QR, vincular).

---

## 3. Componentes e interfaces

### 3.1 Estructura objetivo bajo `com.sagrd.tasktally`

```text
data/
  firebase/
    AppCheckInitializer.kt       (uno en src/debug, otro en src/release)
    GoogleCredentialClient.kt    (Credential Manager + Google ID)
    QrScannerClientImpl.kt       (play-services-code-scanner)
    mapper/  ZonaMapper, GemaMapper, TareaMapper, EjecucionMapper, RecompensaMapper, CanjeMapper
  repositories/
    AuthRepositoryImpl, GemaRepositoryImpl, MentorRepositoryImpl, ZonaRepositoryImpl
di/
  FirebaseModule.kt              (provee Firebase.auth, Firebase.firestore)
  RepositoryModule.kt            (@Binds de repositorios y QrScannerClient)
domain/
  common/Resource.kt
  models/                        (IDs String + AlcanceTarea, PeriodicidadTarea, EstadoEjecucion, QrInvitationPayload)
  repository/                    (AuthRepository, GemaRepository, MentorRepository, ZonaRepository, QrScannerClient)
  usecases/                      (incluye PeriodoCalculator y QrInvitationParser puros)
presentation/                    (MVI estado único + Navigation 3)
```

### 3.2 Cambios en interfaces de `domain/repository/`

Estado actual verificado en el repositorio y transformación objetivo:

**`AuthRepository`**
- Actual: `login(username, password)`, `register(username, password, email?, role)`, `logout()`, `isLoggedIn()`, `getAccessToken()`, `getCurrentUser()`.
- Objetivo:
  - `signInWithGoogle(idToken: String): Resource<LoginResult>` (sustituye login/register con contraseña).
  - `linkGemaWithQr(payload: QrInvitationPayload): Resource<UserData>` (nuevo).
  - `logout(): Resource<Unit>`, `isLoggedIn(): Flow<Boolean>`, `getCurrentUser(): Flow<UserData?>`.
  - **Se eliminan** `register(...)` y `getAccessToken()`.

**`GemaRepository`**
- Actual: expone `getTareasRemote`, `getRecompensasRemote`, `postPendingEstadosTareas`, `postPendingCanjearRecompensas` y `observe*` sin parámetros.
- Objetivo: eliminar los `*Remote` y `postPending*`; `observeTareas(zonaId: String, ...)` y `observeRecompensas(zonaId: String)` devuelven `Flow<List<…>>` respaldados por `callbackFlow` + `addSnapshotListener`. `iniciar`/`completar`/`canjear` usan batched writes.

**`MentorRepository`**
- Actual: CRUD "local" (`*Local`), `deleteAll*`, `postPendingTareas/Recompensas`, `getTareasRecompensasMentor`.
- Objetivo: eliminar la semántica local/pendiente; CRUD directo a Firestore con `callbackFlow` para `observe*`.

**`ZonaRepository`**
- Actual: `joinZone`, `leaveZone`, `updateZoneCode`, `updateZoneCodeRemote`, `getZonaByJoinCode`, etc. (modelo de "código de zona").
- Objetivo: **eliminar** `joinZone`, `leaveZone`, `updateZoneCode(Remote)` y el concepto de código de acceso. **Añadir** `observeZona(zonaId: String)`, `createGema(zonaId, nombre)`, `createInvitacionQr(zonaId, gemaId)`, `desvincularGema(zonaId, gemaId)`, `desactivarGema(zonaId, gemaId)`.

**`QrScannerClient` (nueva interfaz en `domain/repository/`)**
```kotlin
interface QrScannerClient {
    suspend fun scanQrCode(): Result<String>
}
```
Implementada con `GmsBarcodeScanning` (`play-services-code-scanner:16.1.0`, sin permiso de cámara). En tests se inyecta un fake sin cámara. Si Google Play Services no está disponible o el usuario cancela, se reporta en `UiState.userMessage`.

### 3.3 Inicialización y DI

- `FirebaseModule`: `@Provides` de `FirebaseAuth` (`Firebase.auth`) y `FirebaseFirestore` (`Firebase.firestore`), sin tocar settings.
- `TaskTallyApplication.onCreate()`: configura persistencia offline una vez con `firestoreSettings { setLocalCacheSettings(persistentCacheSettings {}) }` y luego `AppCheckInitializer.install()`. El `HiltWorkerFactory`/WorkManager actual se retira en Fase 6.
- `AppCheckInitializer`: dos implementaciones por source set; la de `src/debug` usa `DebugAppCheckProviderFactory`, la de `src/release` usa `PlayIntegrityAppCheckProviderFactory`.

---

## 4. Diseño funcional

### 4.1 Cuentas

| | Tutor (`mentor`) | Gema (`gema`) |
|---|---|---|
| Proveedor Auth | `google.com` (Google Sign-In con Credential Manager) | `anonymous` |
| Entrada | Botón "Continuar con Google" (sin `RegisterScreen` ni contraseña) | Botón "Soy Gema: escanear QR" |
| Identidad en datos | `uid` | `gemaId` (ID de documento), independiente del dispositivo |
| Identidad en reglas | `sign_in_provider != 'anonymous'` | `sign_in_provider == 'anonymous'` |

El rol se deriva del proveedor de Auth, así que no hay un campo de rol que proteger en las reglas. En el primer ingreso del tutor (o si un fallo parcial dejó el usuario sin `usuarios/{uid}`), se crea el batch `usuarios/{uid}` + `zonas/{zonaId}` usando `displayName` de Google o `"Tutor"` como respaldo.

### 4.2 Vinculación por QR

1. El tutor crea la Gema (nombre) y pulsa "Mostrar QR".
2. Su app escribe `invitaciones/{token}` (token de 128 bits, Base64 URL-safe sin padding, `SecureRandom`) con `zonaId`, `gemaId` y `expiraEn = now + 15 min`. Requiere red; se espera confirmación del servidor.
3. El QR codifica un JSON compacto: `{"v":1,"z":"<zonaId>","g":"<gemaId>","t":"<token>"}`.
4. La app de la Gema hace `signInAnonymously()` y, en un **solo batch**: `set vinculos/{uid}`, `update gemas/{gemaId}.dispositivoUid = uid`, `delete invitaciones/{token}`.
5. Un solo uso atómico: la regla exige `exists(invitaciones/{token})` antes y `!existsAfter(...)` después.

Vincular un dispositivo nuevo requiere un QR nuevo; el anterior pierde acceso de inmediato porque toda regla bajo `zonas/{z}/**` valida `gemas/{g}.dispositivoUid == request.auth.uid && gemas/{g}.activo == true` (no basta con que exista `vinculos/{uid}`). El tutor también puede desvincular (`dispositivoUid = null`) o desactivar (`activo = false`).

El parser `QrInvitationParser` (puro, en `domain/`) valida: `v == 1`; `z`, `g`, `t` no vacíos, sin `/` ni espacios; `t.length in 16..64`. Cualquier texto inválido devuelve un error tipado en español.

### 4.3 Periodicidad y ejecuciones (`PeriodoCalculator`, puro en `domain/`)

Las tareas no se asignan a una Gema: el tutor las define una vez y la app calcula cuáles tocan hoy. El documento `ejecuciones/{id}` se crea al iniciar o completar; si no existe, la tarea está pendiente. Sin servidor ni generación programada de repeticiones.

`periodo` es un entero (día epoch) según la fecha local:

| Periodicidad | `periodo` |
|---|---|
| `DIARIA` / `DIAS_SEMANA` | `fecha.toEpochDay()` |
| `SEMANAL` | `toEpochDay()` del lunes (`previousOrSame(MONDAY)`) |
| `MENSUAL` | `toEpochDay()` del día 1 del mes |
| `UNA_VEZ` | `0` |

`ejecucionId` determinístico impide doble completado por periodo:

| Alcance | `ejecucionId` |
|---|---|
| `CADA_GEMA` (default) | `${tareaId}_${periodo}_${gemaId}` |
| `COMPARTIDA` | `${tareaId}_${periodo}` |

Ventana temporal (validada en reglas, con `hoyUtc = floor(request.time.toMillis()/86400000)`): `UNA_VEZ → periodo==0`; `DIARIA/DIAS_SEMANA → hoyUtc-7 .. hoyUtc+1`; `SEMANAL → hoyUtc-14 .. hoyUtc+1`; `MENSUAL → hoyUtc-38 .. hoyUtc+1`. Borrar una tarea es borrado suave (`activa = false`).

### 4.4 Alcance de tarea

- *Cada Gema* (default): cada Gema la completa una vez por periodo.
- *Compartida*: una sola vez por periodo entre todas; la primera que sincroniza gana, "Iniciar" la reserva para esa Gema hasta el fin del periodo.

### 4.5 Puntos y operaciones offline

| Operación | El batch escribe | La regla exige |
|---|---|---|
| Completar | `ejecuciones/{id}` (`estado="completada"`) y `gemas/{g}` (`increment(+puntos)`, `ultimaOperacionTipo="completar"`, `ultimaOperacionId=id`) | Gema activa y vinculada; tarea activa; periodo válido; no completada antes (ni reservada por otra si es compartida); `puntosDisponibles` sube exactamente `tarea.puntos` |
| Canjear | crear `canjes/{id}` y `gemas/{g}` (`increment(-precio)` en disponibles, `increment(+precio)` en gastados, `ultimaOperacionTipo="canje"`, `ultimaOperacionId=id`) | Gema activa y vinculada; canje nuevo (`!exists`); recompensa disponible y mismo precio; disponibles baja `precio` y queda `>= 0`; gastados sube exactamente `precio` |

Separar `ultimaOperacionTipo`/`ultimaOperacionId` evita colisiones entre IDs de `ejecuciones/` y `canjes/` y simplifica la auditoría en reglas. Las reglas protegen los montos, no la veracidad (una Gema puede marcar completada una tarea que no hizo, igual que hoy).

### 4.6 IDs `Int` → `String`

Estado actual verificado: `UserData` y los modelos usan IDs `Int?` (`userId`, `mentorId`, `gemaId`, `zoneId`). Las interfaces y casos de uso firman con `Int`. En la Fase 1 todos los IDs de negocio pasan a `String` en `domain/`, `data/` y `presentation/` (se conserva `remoteId` temporalmente hasta la limpieza final).

### 4.7 Cambios visibles y Navigation 3

| Se quita | Se agrega |
|---|---|
| `RegisterScreen` / `Screen.Register` y campos de email/contraseña en `LoginScreen` | Botones "Continuar con Google" (Tutor) y "Soy Gema: escanear QR" (Gema) en `LoginScreen` |
| `Screen.ZoneAccess`, unirse/salir de zona | Gestión de Gemas del tutor (crear, QR, desvincular, desactivar) |
| Código de acceso de zona (ver/regenerar) | Selección de periodicidad y alcance al crear/editar tarea |
| | Confirmación al cerrar sesión como Gema (necesitará otro QR) |

En `Screen.kt` (verificado: hoy contiene `ZoneAccess` y `isAllowedFor(..., hasZoneAccess)`): retirar `Screen.Register` y `Screen.ZoneAccess`, añadir `Screen.ScanQr` (`!isLoggedIn`, `showsBottomBar=false`) y `Screen.GestionGemas` (`isLoggedIn && role=="mentor"`). Como la Gema solo inicia sesión al vincularse, desaparece el estado intermedio `hasZoneAccess == false` y se simplifica `isAllowedFor`. Se actualizan `TaskTallyNavDisplay.kt`, `TaskTallyNavigatorTest` y `BottomNavBarAndNav3UiTest`.

---

## 5. Modelo de datos (Cloud Firestore)

```text
usuarios/{uid}            (solo tutores)
vinculos/{uid}            (solo dispositivos de Gema)
invitaciones/{token}      (efímera, 15 min, un solo uso)
zonas/{zonaId}
  ├── gemas/{gemaId}
  ├── tareas/{tareaId}
  ├── ejecuciones/{ejecucionId}
  ├── recompensas/{recompensaId}
  └── canjes/{canjeId}
```

Esquema por colección (campo : tipo : restricción principal):

- **`usuarios/{uid}`** — `nombre` string 1..100; `zonaId` string inmutable; `createdAt`/`updatedAt` timestamp `== request.time`.
- **`vinculos/{uid}`** — `zonaId`, `gemaId` (coinciden con la invitación), `token` string; `createdAt`.
- **`invitaciones/{token}`** — `zonaId`, `gemaId`; `expiraEn > request.time` y `<= request.time + 15 min`; `createdAt`.
- **`zonas/{zonaId}`** — `nombre` 1..100; `mentorUid == request.auth.uid` inmutable; `schemaVersion == 1`; `createdAt`/`updatedAt`.
- **`gemas/{gemaId}`** — `nombre` 1..80; `dispositivoUid` string|null (null al crear); `puntosDisponibles`/`puntosGastados` int `>= 0` (0 al crear); `activo` bool; `ultimaOperacionTipo` null|`"completar"`|`"canje"`; `ultimaOperacionId` string|null; `createdAt`/`updatedAt`.
- **`tareas/{tareaId}`** — `titulo` 1..100; `descripcion` 0..500; `puntos` int `1..10000`; `alcance` `"cada_gema"|"compartida"`; `periodicidad` `"diaria"|"dias_semana"|"semanal"|"mensual"|"una_vez"`; `diasSemana` list<int> ISO 1..7; `activa` bool; `imagen` string|null (`<=80`); `createdAt`/`updatedAt`.
- **`ejecuciones/{ejecucionId}`** — `tareaId` (existe y `activa`); `periodo` int en ventana; `gemaId` (vinculada al uid); `estado` `"en_progreso"|"completada"` (no retrocede); `puntos == tarea.puntos`; `updatedAt`.
- **`recompensas/{recompensaId}`** — `titulo` 1..100; `descripcion` 0..500; `precio` int `1..100000`; `disponible` bool; `imagen` string|null; `createdAt`/`updatedAt`.
- **`canjes/{canjeId}`** — `gemaId` (vinculada); `recompensaId` (existe y `disponible`); `precio == recompensa.precio`; `fecha == request.time`.

Toda creación/actualización aplica validación estricta: `keys().hasOnly([...])`, `diff(resource.data).affectedKeys().hasOnly([...])`, tipos explícitos, límites de `size()` en textos y `request.time` para marcas de tiempo.

### 5.1 Enums de dominio

```kotlin
enum class AlcanceTarea(val raw: String) { CADA_GEMA("cada_gema"), COMPARTIDA("compartida") }
enum class PeriodicidadTarea(val raw: String) { DIARIA("diaria"), DIAS_SEMANA("dias_semana"), SEMANAL("semanal"), MENSUAL("mensual"), UNA_VEZ("una_vez") }
enum class EstadoEjecucion(val raw: String) { PENDIENTE("pendiente"), EN_PROGRESO("en_progreso"), COMPLETADA("completada") }
```

### 5.2 Índices compuestos (`firestore.indexes.json`)

- `ejecuciones`: `(periodo ASC, gemaId ASC)`.
- `canjes`: `(gemaId ASC, fecha DESC)`.
- `tareas`: `(activa ASC, createdAt DESC)`.
- `recompensas`: `(disponible ASC, precio ASC)`.

### 5.3 Ciclo de vida del SDK y concurrencia

- **No bloquear con `.await()` en escrituras de negocio** (offline no resuelven hasta reconectar); usar `batch.commit()` + `addOnFailureListener` → `UiState.userMessage` + `Timber.w`.
- `.await()` solo en operaciones online (`signInWithCredential`, `signInAnonymously`, generar/usar QR).
- Cierre de sesión seguro: cancelar listeners (`flatMapLatest` sobre el flujo de `FirebaseAuth`), `waitForPendingWrites()` con `withTimeoutOrNull(3_000)` avisando si no hay red, `auth.signOut()` y, para el tutor, `GoogleCredentialClient.clearCredentialState()`. **No** llamar `terminate()`/`clearPersistence()` en caliente: invalida el singleton inyectado por Hilt.

---

## 6. Security Rules y App Check

### 6.1 Matriz de acceso (resumen)

| Colección | Tutor dueño | Gema activa+vinculada | Gema revocada/inactiva | Otra zona / anónimo ajeno |
|---|---|---|---|---|
| `usuarios/{uid}` | read/create/update propio | — | — | — |
| `vinculos/{uid}` | — | get/create propio (token válido) | get propio | — |
| `invitaciones/{token}` | create/delete | get por token, delete en batch; `list` denegado | `list` denegado | `list` denegado |
| `zonas/{z}` | read/create/update | get | — | — |
| `gemas/{g}` | read/create/update | read + update propio (vínculo/completar/canjear) | — | — |
| `tareas/{t}`, `recompensas/{r}` | read/create/update | read | — | — |
| `ejecuciones/{e}` | read | read + create/update propio y válido | — | — |
| `canjes/{c}` | read | read propios + create en batch | — | — |

### 6.2 Presupuesto de lecturas en reglas (límite Firestore: 20/batch, 10/doc)

- **Completar (2 docs):** `gemas/{g}` → `exists(ejec)` + `get(ejec)` + `getAfter(ejec)` = 3; `ejecuciones/{e}` → `get(gema)` + `get(tarea)` + `getAfter(gema)` = 3. **Total 6.**
- **Canjear (2 docs):** `gemas/{g}` → `exists(canje)` + `getAfter(canje)` = 2; `canjes/{c}` → `get(gema)` + `get(recompensa)` + `getAfter(gema)` = 3. **Total 5.**
- **Vinculación QR (3 docs):** `invitaciones` + `vinculos` + `gemas` ≤ 8.

No se consulta `vinculos/{uid}` en completar/canjear porque `gemas/{g}.dispositivoUid == request.auth.uid` ya autentica el dispositivo vigente.

### 6.3 App Check

`src/debug` → `DebugAppCheckProviderFactory`; `src/release` → `PlayIntegrityAppCheckProviderFactory`. En Fase 6, habilitar primero en **Monitoreo** y pasar a **Enforcement** solo tras confirmar métricas válidas.

---

## 7. Dependencias y entorno

**Añadir** (`gradle/libs.versions.toml`): `google-services 4.4.3`; `firebase-bom 34.4.0` (`firebase-auth`, `firebase-firestore`, `firebase-appcheck-debug` en `debugImplementation`, `firebase-appcheck-playintegrity` en `releaseImplementation`; sin módulos `-ktx`); `kotlinx-coroutines-play-services 1.10.2`; `credentials 1.6.0` (`androidx-credentials`, `androidx-credentials-play-services-auth`); `googleid 1.1.1`; `play-services-code-scanner 16.1.0`; `zxing:core 3.5.3`; `turbine 1.2.1` (`testImplementation`).

**Retirar en Fase 6** (presentes hoy, verificado): Retrofit, `converter-moshi`, `moshi`, `moshi-kotlin-codegen`, `okhttp-logging-interceptor`, Room (`runtime`/`ktx`/`compiler`), WorkManager (`work-runtime-ktx`, `hilt-work`, `androidx hilt-compiler`), `startup-runtime`, `datastore-preferences`.

**`google-services.json`:** proyectos Firebase dev/prod separados vía `app/src/debug/google-services.json` y `app/src/release/google-services.json` (con proveedores **Google** y **Anónimo** habilitados y SHA-1 debug/release registrados antes de descargar el archivo para generar `default_web_client_id`); en CI, decodificar `GOOGLE_SERVICES_DEBUG_B64`/`GOOGLE_SERVICES_RELEASE_B64` desde GitHub Secrets.

---

## 8. Estrategia de pruebas

### 8.1 Security Rules (`firestore-tests/` en Firestore Emulator)

`firebase emulators:exec --only firestore --project tasktally-test "mocha --timeout 20000 rules.test.js"`. Una prueba por caso negativo y los positivos:

1. Acceso cruzado entre zonas → denegado.
2. `invitaciones/`: `list` denegado; token vencido, inexistente, de otra Gema, o no borrado en el mismo batch → denegado.
3. Revocación: `dispositivoUid` cambiado/null o `activo == false` → sin lectura ni escritura bajo `zonas/{z}/**`.
4. Rol: Gema no crea/edita/desactiva tareas, recompensas ni Gemas.
5. Puntos al completar: sin ejecución, doble completado, monto distinto, periodo futuro/vencido, tarea inactiva → denegado.
6. Alcance: `ejecucionId` incompatible o compartida reservada por otra → denegado.
7. Canjes: saldo negativo, `puntosGastados` sin incremento equivalente, recompensa no disponible, precio alterado, dos canjes con un solo descuento → denegado.
8. Esquema estricto: campos fuera de `hasOnly` o superar `size()` → denegado.
9. Positivos: registro tutor, vínculo QR válido, iniciar/completar (`cada_gema` y `compartida`), canje repetible, desvinculación por tutor.

### 8.2 App Android (JUnit 4 + MockK + Turbine + Robolectric + JaCoCo)

- **Se eliminan:** `RegisterViewModelTest` y `RegisterScreenUiTest` (Fase 3); `AuthInterceptorTest`, `TokenAuthenticatorTest`, `RemoteDataSourceTest`, `MoshiCodegenTest` (Fase 6).
- **Se añaden:** `PeriodoCalculatorTest` (diaria, días de semana, lunes semanal, día 1 del mes, bisiestos, cambio de año, `una_vez`, margen de zona horaria), `QrInvitationParserTest`, pruebas de `callbackFlow` con Turbine y de vínculo QR con `FakeQrScannerClient`.
- **Se actualizan:** las 4 suites de repositorios (fakes o Emulator), los ViewModels impactados y los Compose UI tests con Robolectric (`LoginScreenUiTest` con Google + QR, `GemaTiendaScreenUiTest`, `BottomNavBarAndNav3UiTest`).

### 8.3 CI (`.github/workflows/android-ci.yml`)

El job `build` actual corre en JDK 25 (`:app:lintDebug :app:testDebugUnitTest :app:jacocoTestReport :app:assembleDebug` + `:app:assembleRelease`). Se añade el job `firestore-rules` (JDK 21 + Node 22) que corre `npm ci && npm test` en `firestore-tests/`. Ambos publican resumen en `$GITHUB_STEP_SUMMARY`.

---

## 9. Manejo de errores

| Situación | Manejo |
|---|---|
| Batch rechazado por reglas al reconectar | SDK revierte caché local; `addOnFailureListener` → `UiState.userMessage` + `Timber.w` |
| Dos Gemas completan la misma compartida offline | Gana la primera en sincronizar; a la segunda `PERMISSION_DENIED` → "Otra Gema ya completó esta tarea." |
| Fallo parcial en aprovisionamiento de tutor (batch falla tras `signInWithCredential`) | Recuperación idempotente: al reingresar, si falta `usuarios/{uid}` para un usuario no anónimo, recrear el batch `usuarios/{uid}` + `zonas/{zonaId}` |
| `GetCredentialCancellationException` / `NoCredentialException` en login Google | Traducir en `GoogleCredentialClient.describeError()` a mensaje claro en `UiState.userMessage` |
| QR vencido/usado | `PERMISSION_DENIED` en el batch de vínculo; mensaje claro, el tutor regenera |
| Sin Google Play Services (Google Sign-In / escáner / Play Integrity) | Validar disponibilidad; mensaje claro en `UiState.userMessage` |
| Logout sin red con escrituras pendientes | `waitForPendingWrites()` con timeout; advertir antes de descartar |
| QR fotografiado por un tercero | Un solo uso (`!existsAfter`) + 15 min + el tutor ve si quedó vinculado |

---

## 10. Fases de implementación (criterios de aceptación)

| Fase | Entregable | Definition of Done |
|---|---|---|
| 0. Preparación | Proyectos Firebase dev/prod, habilitar **Google** y **Anónimo**, registrar SHA-1 y descargar `google-services.json` (`default_web_client_id`), deps en catálogo (`credentials`, `googleid`), `FirebaseModule`, `AppCheckInitializer` (debug/release), persistencia offline en Application, secretos en CI | `lintDebug`, `testDebugUnitTest`, `jacocoTestReport`, `assembleDebug`, `assembleRelease` (R8) en verde en JDK 25 |
| 1. IDs `String` | Migrar `userId`/`gemaId`/`mentorId`/`zoneId` de `Int` a `String` en las tres capas (conservar `remoteId` hasta Fase 6) | 0 warnings; unit + Robolectric en verde |
| 2. Reglas y Emulador | `firebase.json`, `firestore.rules`, `firestore.indexes.json`, `firestore-tests/`, job `firestore-rules` en CI | 100% de casos §8.1 en verde (local y CI) |
| 3. Tutor y zonas | `GoogleCredentialClient` + `AuthRepositoryImpl` (`signInWithCredential` + recuperación idempotente), `ZonaRepositoryImpl` con `ZonaMapper`, quitar `getAccessToken()` y eliminar `RegisterScreen` / `Screen.Register` | Login Google, recuperación, `clearCredentialState()` y sesión persistente probados |
| 4. Gemas y QR | Gestión de Gemas, generador QR (`zxing`), `QrInvitationParser`, `QrScannerClient`, vínculo anónimo atómico, `Screen.ScanQr`/`Screen.GestionGemas`, retirar `ZoneAccessScreen` | Vínculo real entre dos dispositivos + revocación inmediata; UI tests Nav3 actualizados |
| 5. Tareas, periodicidad y puntos | `PeriodoCalculator`, mappers restantes, listeners `callbackFlow`, `FieldValue.increment`, canjes repetibles, conflicto compartida, confirmación de logout Gema | Completar/canjear en modo avión y sincronizar al reconectar; rechazo por conflicto avisa en `SnackbarHost` |
| 6. Limpieza y App Check | Borrar `data/remote/`, `data/local/`, `ApiModule`, `DatabaseModule`, `SyncScheduler`/WorkManager, Retrofit/Moshi/Room/DataStore y tests legacy; App Check Monitoreo → Enforcement; actualizar `android-kotlin-dev.md` y `README.md` | 0 referencias a Retrofit/Moshi/Room/WorkManager; CI completo en verde; release R8 optimizado |

---

## 11. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| `google-services.json` faltante en CI o sin `default_web_client_id` | Estrategia dev/prod + secretos definida en Fase 0; registrar SHA-1 y proveedor Google antes de descargar |
| Límite de 20 lecturas por batch en reglas | Diseño ≤ 10 lecturas/batch (§6.2) validado en `firestore-tests/` |
| Reglas permisivas (inventar puntos / duplicar canjes) | Pruebas negativas exhaustivas + `ultimaOperacionTipo/Id` + `hasOnly` |
| Conflicto en tarea compartida offline | Gana la primera en sincronizar; revertir local y avisar |
| Errores de zona horaria o cambio de mes/año en periodos | Lógica pura en `domain/` con tests en bordes |
| `clearPersistence()` en caliente rompe el singleton de Hilt | No destruir el singleton en logout; cancelar listeners + `waitForPendingWrites()` |
| Cuenta de tutor huérfana | Recuperación idempotente al iniciar sesión |
| Dispositivo sin Google Play Services | Validar disponibilidad (Google Sign-In, escáner, Play Integrity) con aviso claro |
| Superar cuota gratuita | Listeners acotados por zona y periodo; alertas de uso |
| Datos de menores | Guardar solo el nombre de la Gema; revisar política de privacidad |
