# Especificación Técnica (Spec): Migración de TaskTally a Firebase

- **Estado:** En implementación; el progreso está en [plan-migracion-firebase.md](plan-migracion-firebase.md#progreso)
- **Base del repositorio:** `master` (AGP `9.0.1`, Gradle `9.1.0`, Built-in Kotlin `2.2.21`, KSP `2.3.6`, Hilt `2.59.2`, Navigation 3 `1.2.2`, R8 activo, Robolectric `4.18.1`, JaCoCo `0.8.14`)
- **Documento origen:** [plan-migracion-firebase.md](./plan-migracion-firebase.md)
- **Referencia arquitectónica probada:** `FacturaGo` (Firebase BoM `34.4.0`, `google-services` `4.4.3`, `AppCheckInitializer` por variante, mappers explícitos sin `toObject()`, emulador Firestore en CI)
- **Convención de nombres:** en la especificación "tutor" corresponde al rol `mentor` en el código fuente; los nombres de paquetes y clases existentes se conservan salvo donde se indica explícitamente.

---

## 1. Propósito, alcance y supuestos

### 1.1 Objetivo
Sustituir por completo el backend REST heredado (`https://tasktallyapp.runasp.net/`, C# + SQL Server) y la capa de sincronización manual (Room + `SyncWorker` + DataStore de tokens) por una arquitectura **serverless offline-first** sobre **Firebase** en el **plan Spark (gratuito)**:

- **Firebase Authentication** (Google Sign-In vía Credential Manager para tutores, Anónimo para Gemas).
- **Cloud Firestore** con caché persistente del SDK y escrituras atómicas en lote (*batched writes*).
- **Firestore Security Rules** validadas automáticamente contra el Firestore Emulator.
- **Firebase App Check** (`DebugAppCheckProviderFactory` en debug, `PlayIntegrityAppCheckProviderFactory` en release).

### 1.2 Reglas de producto fijadas
1. **Corte limpio:** no existen usuarios ni datos productivos a migrar.
2. **Identidad de Gema sin cuenta personal:** el tutor crea la Gema con su nombre; la Gema no se registra ni tiene email/contraseña. Vincula su teléfono escaneando un QR de un solo uso generado por la app del tutor.
3. **Tareas no asignadas individualmente:** el tutor define la tarea a nivel de zona con una **periodicidad** (diaria por defecto) y un **alcance** (`CADA_GEMA` por defecto o `COMPARTIDA`).
4. **Canjes repetibles:** una Gema puede canjear una recompensa disponible tantas veces como su saldo `puntosDisponibles` permita (se elimina el estado único `canjeada`).
5. **Topología:** cada zona tiene un único tutor (`mentorUid`); cada Gema usa su propio teléfono (`dispositivoUid`).
6. **Sin Cloud Functions ni Firebase Storage:** las imágenes siguen siendo recursos drawables locales de la app y toda la integridad se garantiza con Security Rules + batches determinísticos.

### 1.3 Fuera de alcance
- Migración de datos históricos desde SQL Server.
- Soporte multi-tutor por zona o cambio de zona sin nuevo QR.
- Notificaciones push (FCM) o Firebase Storage.
- Modo paralelo API REST + Firebase (no se usará feature flag de backend).

---

## 2. Identidad, autenticación y vinculación por QR

### 2.1 Modelo de cuentas

| Aspecto | Tutor (`mentor`) | Gema (`gema`) |
|---|---|---|
| Proveedor Firebase Auth | `google.com` (Google Sign-In con Credential Manager) | `anonymous` |
| Entrada en la app | Botón *"Continuar con Google"* en `LoginScreen` (sin `RegisterScreen` ni contraseñas) | Botón *"Soy Gema: escanear QR"* en `LoginScreen` |
| Identificador de negocio | `uid` de Firebase Auth | `gemaId` (ID de documento en `zonas/{z}/gemas/{gemaId}`) |
| Identificación en Security Rules | `request.auth.token.firebase.sign_in_provider != 'anonymous'` | `request.auth.token.firebase.sign_in_provider == 'anonymous'` |

### 2.2 Inicio de sesión y aprovisionamiento de tutor con Google (Credential Manager)
1. `GoogleCredentialClient.getGoogleIdToken(filterByAuthorizedAccounts = false)` solicita un `idToken` de Google usando `GetGoogleIdOption` con `R.string.default_web_client_id` y un `Context` de `Activity`.
2. Se ejecuta `firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()`.
3. Se verifica `usuarios/{uid}` en Firestore. Si **no existe** (primer ingreso o **recuperación idempotente** tras un fallo parcial de red o cierre de app después del paso 2), se ejecuta en un solo `WriteBatch`:
   - `usuarios/{uid}`: `{ nombre, zonaId, createdAt, updatedAt }` (donde `nombre = firebaseUser.displayName?.trim()?.take(100)?.ifEmpty { "Tutor" } ?: "Tutor"`).
   - `zonas/{zonaId}`: `{ nombre: "Zona de <nombre>", mentorUid: uid, schemaVersion: 1, createdAt, updatedAt }`.
4. Al cerrar sesión, además de `firebaseAuth.signOut()`, se llama a `GoogleCredentialClient.clearCredentialState()` para permitir elegir otra cuenta de Google al reingresar.

### 2.3 Protocolo de vinculación por QR

#### Generación del QR (app del tutor)
1. El tutor selecciona una Gema activa (`activo == true`) y pulsa *"Mostrar QR"*.
2. Se genera un `token` criptográficamente seguro de **128 bits** (`SecureRandom`) codificado en **Base64 URL-safe sin padding** (22 caracteres).
3. Se escribe `invitaciones/{token}` con `expiraEn = Timestamp(now + 15 min)` (requiere conexión; esperar confirmación del servidor antes de mostrar el QR).
4. Se genera el bitmap del QR con `com.google.zxing:core` codificando un JSON compacto (`kotlinx.serialization`):

```json
{"v":1,"z":"<zonaId>","g":"<gemaId>","t":"<token>"}
```

#### Validación estricta del parser (`QrInvitationParser` en `domain/`)
- `v` debe ser `1`.
- `z`, `g` y `t` deben ser strings no vacíos, sin `/` ni espacios, con `t.length in 16..64`.
- Cualquier texto que no cumpla el formato devuelve un error tipado en español (*"El código QR no corresponde a una invitación de TaskTally."*).

#### Escaneo y vinculación atómica (app de la Gema)
```mermaid
sequenceDiagram
    participant G as App Gema
    participant Auth as FirebaseAuth
    participant FS as Cloud Firestore

    G->>G: QrScannerClient.scan() -> QrInvitationParser.parse()
    G->>Auth: signInAnonymously() -> uid
    G->>FS: WriteBatch (requiere red)
    Note over FS: 1. set vinculos/{uid} {zonaId, gemaId, token, createdAt}<br/>2. update zonas/{z}/gemas/{g} {dispositivoUid: uid, updatedAt}<br/>3. delete invitaciones/{token}
    FS-->>G: OK (vinculado) o PERMISSION_DENIED (vencido/usado)
```

- **Un solo uso atómico:** las reglas verifican `exists(invitaciones/{token})` antes del batch y `!existsAfter(invitaciones/{token})` después del batch.
- **Revocación instantánea:** si el tutor desvincula (`dispositivoUid = null`), desactiva (`activo = false`) o genera un nuevo QR y vincula otro teléfono (`dispositivoUid = newUid`), el teléfono anterior pierde acceso en la siguiente lectura/escritura porque todas las reglas bajo `zonas/{z}/**` validan `gemas/{g}.dispositivoUid == request.auth.uid && gemas/{g}.activo == true`.
- **Interfaz del escáner:**
  ```kotlin
  interface QrScannerClient {
      suspend fun scanQrCode(): Result<String>
  }
  ```
  Implementado con `GmsBarcodeScanning` (`play-services-code-scanner:16.1.0`, sin permiso de cámara). Si Google Play Services no está disponible o el usuario cancela, se reporta un mensaje claro en `UiState.userMessage`. En tests se inyecta un fake sin cámara.

---

## 3. Modelo de datos en Cloud Firestore

### 3.1 Jerarquía de colecciones

```text
usuarios/{uid}
vinculos/{uid}
invitaciones/{token}
zonas/{zonaId}
  ├── gemas/{gemaId}
  ├── tareas/{tareaId}
  ├── ejecuciones/{ejecucionId}
  ├── recompensas/{recompensaId}
  └── canjes/{canjeId}
```

### 3.2 Esquema exacto por colección

#### `usuarios/{uid}` *(solo tutores)*
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `nombre` | `string` | Sí | `1..100` caracteres |
| `zonaId` | `string` | Sí | ID de zona existente/creada en el mismo batch, inmutable |
| `createdAt` | `timestamp` | Sí | `== request.time` al crear |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `vinculos/{uid}` *(solo dispositivos de Gema)*
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `zonaId` | `string` | Sí | Debe coincidir con `invitaciones/{token}.zonaId` |
| `gemaId` | `string` | Sí | Debe coincidir con `invitaciones/{token}.gemaId` |
| `token` | `string` | Sí | Token usado para la vinculación |
| `createdAt` | `timestamp` | Sí | `== request.time` |

#### `invitaciones/{token}` *(efímera, 15 minutos, un solo uso)*
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `zonaId` | `string` | Sí | Zona del tutor autenticado |
| `gemaId` | `string` | Sí | Gema activa dentro de `zonaId` |
| `expiraEn` | `timestamp` | Sí | `> request.time` y `<= request.time + duration.value(15, 'm')` |
| `createdAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `nombre` | `string` | Sí | `1..100` caracteres |
| `mentorUid` | `string` | Sí | `== request.auth.uid` al crear; inmutable |
| `schemaVersion` | `int` | Sí | `== 1` |
| `createdAt` | `timestamp` | Sí | `== request.time` al crear |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}/gemas/{gemaId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `nombre` | `string` | Sí | `1..80` caracteres |
| `dispositivoUid` | `string \| null` | Sí | `null` al crear; UID anónimo al vincular |
| `puntosDisponibles` | `int` | Sí | `>= 0` (`0` al crear) |
| `puntosGastados` | `int` | Sí | `>= 0` (`0` al crear) |
| `activo` | `bool` | Sí | `true` al crear; borrado suave con `false` |
| `ultimaOperacionTipo` | `string \| null` | No | `null`, `"completar"` o `"canje"` |
| `ultimaOperacionId` | `string \| null` | No | ID de la ejecución o canje del mismo batch |
| `createdAt` | `timestamp` | Sí | `== request.time` al crear |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}/tareas/{tareaId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `titulo` | `string` | Sí | `1..100` caracteres |
| `descripcion` | `string` | Sí | `0..500` caracteres |
| `puntos` | `int` | Sí | `> 0` y `<= 10000` |
| `alcance` | `string` | Sí | `"cada_gema"` (default) o `"compartida"` |
| `periodicidad` | `string` | Sí | `"diaria"` (default), `"dias_semana"`, `"semanal"`, `"mensual"`, `"una_vez"` |
| `diasSemana` | `list<int>` | Sí | Valores ISO `1..7` (vacío salvo si `periodicidad == "dias_semana"`) |
| `activa` | `bool` | Sí | `true` al crear; borrado suave con `false` |
| `imagen` | `string \| null` | No | Nombre del recurso drawable (`<= 80` chars) |
| `createdAt` | `timestamp` | Sí | `== request.time` al crear |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}/ejecuciones/{ejecucionId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `tareaId` | `string` | Sí | Debe existir en `tareas/{tareaId}` y estar `activa == true` |
| `periodo` | `int` | Sí | `0` si `una_vez`, si no `epochDay` dentro de ventana válida |
| `gemaId` | `string` | Sí | Gema vinculada al `request.auth.uid` |
| `estado` | `string` | Sí | `"en_progreso"` o `"completada"` (nunca retrocede desde `"completada"`) |
| `puntos` | `int` | Sí | `== tarea.puntos` |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}/recompensas/{recompensaId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `titulo` | `string` | Sí | `1..100` caracteres |
| `descripcion` | `string` | Sí | `0..500` caracteres |
| `precio` | `int` | Sí | `> 0` y `<= 100000` |
| `disponible` | `bool` | Sí | `true` al crear; desactivar con `false` |
| `imagen` | `string \| null` | No | Nombre del recurso drawable (`<= 80` chars) |
| `createdAt` | `timestamp` | Sí | `== request.time` al crear |
| `updatedAt` | `timestamp` | Sí | `== request.time` |

#### `zonas/{zonaId}/canjes/{canjeId}`
| Campo | Tipo | Obligatorio | Restricción |
|---|---|---|---|
| `gemaId` | `string` | Sí | Gema vinculada al `request.auth.uid` |
| `recompensaId` | `string` | Sí | Debe existir y tener `disponible == true` |
| `precio` | `int` | Sí | `== recompensa.precio` |
| `fecha` | `timestamp` | Sí | `== request.time` |

### 3.3 Índices compuestos (`firestore.indexes.json`)
- `ejecuciones`: `(periodo ASC, gemaId ASC)` para consultar historial/día de una Gema sin escanear toda la colección.
- `canjes`: `(gemaId ASC, fecha DESC)` para historial de canjes por Gema.
- `tareas`: `(activa ASC, createdAt DESC)` para listar tareas activas del tutor y de las Gemas.
- `recompensas`: `(disponible ASC, precio ASC)` para la tienda de Gemas.

---

## 4. Motor de periodicidad y ejecuciones (`PeriodoCalculator`)

Lógica 100% pura en `domain/usecases/tarea/PeriodoCalculator.kt` (sin dependencias de Android ni Firebase):

### 4.1 Enums de dominio
```kotlin
enum class AlcanceTarea(val raw: String) {
    CADA_GEMA("cada_gema"),
    COMPARTIDA("compartida")
}

enum class PeriodicidadTarea(val raw: String) {
    DIARIA("diaria"),
    DIAS_SEMANA("dias_semana"),
    SEMANAL("semanal"),
    MENSUAL("mensual"),
    UNA_VEZ("una_vez")
}

enum class EstadoEjecucion(val raw: String) {
    PENDIENTE("pendiente"),
    EN_PROGRESO("en_progreso"),
    COMPLETADA("completada")
}
```

### 4.2 Cálculo de `periodo` y `ejecucionId`
- Dado `fecha: LocalDate` (zona horaria local del dispositivo):
  - `DIARIA`: `fecha.toEpochDay()` (aplica todos los días).
  - `DIAS_SEMANA`: `fecha.toEpochDay()` (solo aplica si `fecha.dayOfWeek.value` está en `tarea.diasSemana`).
  - `SEMANAL`: `fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()`.
  - `MENSUAL`: `fecha.withDayOfMonth(1).toEpochDay()`.
  - `UNA_VEZ`: `0L`.
- Identificador determinístico:
  - `CADA_GEMA`: `"${tareaId}_${periodo}_${gemaId}"`
  - `COMPARTIDA`: `"${tareaId}_${periodo}"`
- **Ventana temporal validada en Security Rules:**
  - `hoyUtc = math.floor(request.time.toMillis() / 86400000)`
  - Para `UNA_VEZ`: `periodo == 0`.
  - Para `DIARIA` / `DIAS_SEMANA`: `periodo <= hoyUtc + 1 && periodo >= hoyUtc - 7`.
  - Para `SEMANAL`: `periodo <= hoyUtc + 1 && periodo >= hoyUtc - 14` (semana actual + 7 días de gracia tras el fin de semana).
  - Para `MENSUAL`: `periodo <= hoyUtc + 1 && periodo >= hoyUtc - 38` (mes actual + 7 días de gracia).

### 4.3 Reglas de transición y conflictos
- `PENDIENTE` (sin documento en `ejecuciones/`) → `EN_PROGRESO` (iniciar) o `COMPLETADA` (completar directamente).
- `EN_PROGRESO` → `COMPLETADA` (solo por la misma `gemaId` si `alcance == COMPARTIDA`).
- `COMPLETADA` es terminal para ese `ejecucionId`.
- **Conflicto offline en tarea compartida:** si dos Gemas completan la misma tarea compartida sin conexión, ambas crean el mismo `ejecucionId = "${tareaId}_${periodo}"`. Al reconectar, la primera pasa las reglas; la segunda falla con `PERMISSION_DENIED`, el SDK revierte su caché local automáticamente y `addOnFailureListener` muestra en `UiState.userMessage`: *"Otra Gema ya completó esta tarea."*

---

## 5. Operaciones offline, batched writes y ciclo de vida

### 5.1 Batched writes críticos

| Acción | Documentos en el `WriteBatch` | Mutaciones |
|---|---|---|
| **Vincular Gema (online)** | `vinculos/{uid}`, `zonas/{z}/gemas/{g}`, `invitaciones/{token}` | `set` vínculo, `update` `dispositivoUid` + `updatedAt`, `delete` invitación |
| **Iniciar tarea** | `zonas/{z}/ejecuciones/{id}` | `set` con `estado = "en_progreso"`, `gemaId`, `tareaId`, `periodo`, `puntos`, `updatedAt = serverTimestamp()` |
| **Completar tarea** | `zonas/{z}/ejecuciones/{id}`, `zonas/{z}/gemas/{g}` | `set` ejecución con `estado = "completada"`, `update` Gema con `FieldValue.increment(+puntos)` en `puntosDisponibles`, `ultimaOperacionTipo = "completar"`, `ultimaOperacionId = id`, `updatedAt = serverTimestamp()` |
| **Canjear recompensa** | `zonas/{z}/canjes/{canjeId}`, `zonas/{z}/gemas/{g}` | `set` canje (`UUID`), `update` Gema con `FieldValue.increment(-precio)` en `puntosDisponibles`, `FieldValue.increment(+precio)` en `puntosGastados`, `ultimaOperacionTipo = "canje"`, `ultimaOperacionId = canjeId`, `updatedAt = serverTimestamp()` |

### 5.2 Reglas de concurrencia y persistencia del SDK
1. **Nunca bloquear con `.await()` en escrituras de negocio** (`iniciar`, `completar`, `canjear`, CRUD de tareas/recompensas): en modo avión el `Task` no resuelve hasta reconectar. Ejecutar `batch.commit()` y registrar `addOnFailureListener` para notificar rechazos en `UiState.userMessage` y registrar en `Timber.w`.
2. **Usar `.await()` únicamente en operaciones estrictamente online:** `signInWithCredential` (Google), `signInAnonymously`, generar QR (`invitaciones/{token}`) y vinculación QR.
3. **Indicador de sincronización:** los mappers leen `snapshot.metadata.hasPendingWrites()` para exponer un `Boolean` (`isPendingSync`) en modelos de UI sin mantener flags `isPending*` en base de datos.
4. **Cierre de sesión seguro con Hilt:**
   - Cancelar listeners activos reactivamente mediante `flatMapLatest` sobre el flujo de `FirebaseAuth`.
   - Esperar `firestore.waitForPendingWrites()` con `withTimeoutOrNull(3_000)` antes de `auth.signOut()`; si hay escrituras pendientes sin red, advertir al usuario.
   - En el tutor, invocar también `GoogleCredentialClient.clearCredentialState()` para permitir cambiar de cuenta de Google al reingresar.
   - **No llamar** a `firestore.terminate()` + `clearPersistence()` en caliente sobre el singleton inyectado por Hilt (invalida la instancia para la siguiente sesión).

---

## 6. Especificación de Security Rules (`firestore.rules`) y App Check

### 6.1 Matriz de acceso

| Colección | Tutor dueño de la zona | Gema activa y vinculada de la zona | Gema desvinculada / inactiva | Otra zona / No autenticado |
|---|---|---|---|---|
| `usuarios/{uid}` | `read`, `create`, `update` (propio) | Denegado | Denegado | Denegado |
| `vinculos/{uid}` | Denegado | `get`, `create` (propio con token válido) | `get` (propio) | Denegado |
| `invitaciones/{token}` | `create`, `delete` (su zona) | `get` (por token exacto), `delete` (en batch de vínculo); `list` **denegado** | `list` **denegado** | `list` **denegado** |
| `zonas/{z}` | `read`, `create`, `update` | `get` | Denegado | Denegado |
| `zonas/{z}/gemas/{g}` | `read`, `create`, `update` (nombre/activo/desvincular) | `read` (lista de zona), `update` (solo propio: vínculo, completar o canjear) | Denegado | Denegado |
| `zonas/{z}/tareas/{t}` | `read`, `create`, `update` | `read` | Denegado | Denegado |
| `zonas/{z}/ejecuciones/{e}` | `read` | `read`, `create`/`update` (solo propio y válido) | Denegado | Denegado |
| `zonas/{z}/recompensas/{r}` | `read`, `create`, `update` | `read` | Denegado | Denegado |
| `zonas/{z}/canjes/{c}` | `read` | `read` (propios), `create` (en batch con descuento) | Denegado | Denegado |

### 6.2 Presupuesto de lecturas en Security Rules (límite de Firestore: 20/batch, 10/doc)
- **Batch Completar tarea (2 docs):**
  - En `gemas/{g}`: `exists(ejecucion)` (1) + `get(ejecucion)` si existe (1) + `getAfter(ejecucion)` (1) = **3 lecturas**.
  - En `ejecuciones/{e}`: `get(gema)` (1) + `get(tarea)` (1) + `getAfter(gema)` (1) = **3 lecturas**.
  - **Total batch:** **6 lecturas** (margen amplio bajo el límite de 20; no se consulta `vinculos/{uid}` porque `gemas/{g}.dispositivoUid == request.auth.uid` ya autentica al dispositivo).
- **Batch Canjear recompensa (2 docs):**
  - En `gemas/{g}`: `exists(canje)` (1) + `getAfter(canje)` (1) = **2 lecturas**.
  - En `canjes/{c}`: `get(gema)` (1) + `get(recompensa)` (1) + `getAfter(gema)` (1) = **3 lecturas**.
  - **Total batch:** **5 lecturas**.
- **Batch Vinculación QR (3 docs):**
  - `invitaciones/{t}` + `vinculos/{uid}` + `gemas/{g}`: **≤ 8 lecturas** totales.

### 6.3 App Check y arranque (`TaskTallyApplication`)
Siguiendo el patrón de **FacturaGo**:
- `src/debug/.../AppCheckInitializer.kt` → `DebugAppCheckProviderFactory.getInstance()` (`debugImplementation(libs.firebase.appcheck.debug)`).
- `src/release/.../AppCheckInitializer.kt` → `PlayIntegrityAppCheckProviderFactory.getInstance()` (`releaseImplementation(libs.firebase.appcheck.playintegrity)`).
- `TaskTallyApplication.onCreate()` ejecuta en orden: `Timber` → `configureFirestoreOfflinePersistence()` → `AppCheckInitializer.install()`.
- En Fase 6, habilitar App Check primero en modo **Monitoreo** en consola Firebase y pasar a **Enforcement** solo tras confirmar métricas válidas.

---

## 7. Arquitectura Android, contratos Kotlin y Navigation 3

### 7.1 Estructura objetivo bajo `com.sagrd.tasktally`

```text
data/
  firebase/
    AppCheckInitializer.kt       (en src/debug y src/release)
    GoogleCredentialClient.kt    (Credential Manager + Google ID)
    QrScannerClientImpl.kt       (play-services-code-scanner)
    mapper/
      ZonaMapper.kt
      GemaMapper.kt
      TareaMapper.kt
      EjecucionMapper.kt
      RecompensaMapper.kt
      CanjeMapper.kt
  repositories/
    AuthRepositoryImpl.kt        (FirebaseAuth + usuarios/vinculos/invitaciones)
    GemaRepositoryImpl.kt        (Firestore listeners + batches)
    MentorRepositoryImpl.kt      (Firestore listeners + CRUD)
    ZonaRepositoryImpl.kt        (Firestore zona + gestión de Gemas + invitaciones QR)
di/
  FirebaseModule.kt              (provee Firebase.auth, Firebase.firestore)
  RepositoryModule.kt            (@Binds de repositorios y QrScannerClient)
domain/
  common/Resource.kt
  models/                        (IDs String, AlcanceTarea, PeriodicidadTarea, EstadoEjecucion, QrInvitationPayload)
  repository/                    (AuthRepository, GemaRepository, MentorRepository, ZonaRepository, QrScannerClient)
  usecases/                      (incluye PeriodoCalculator y QrInvitationParser puros)
presentation/                    (MVI estado único sin Channel + Navigation 3 sin SavedStateHandle)
```

### 7.2 Cambios en contratos de `domain/repository/`
1. **IDs `Int` → `String` (Fase 1):** `userId`, `gemaId`, `mentorId`, `zoneId` en `UserData`, `Zona`, `Gema`, `Mentor`, `TareaGema`, `TareaMentor`, `RecompensaGema`, `RecompensaMentor`, `Transaccion` y firmas de casos de uso y repositorios.
2. **`AuthRepository`:**
   - `signInWithGoogle(idToken: String): Resource<LoginResult>`
   - `linkGemaWithQr(payload: QrInvitationPayload): Resource<UserData>`
   - `logout(): Resource<Unit>`
   - `isLoggedIn(): Flow<Boolean>` y `getCurrentUser(): Flow<UserData?>`
   - Se eliminan `register(...)` y `getAccessToken()`.
3. **`GemaRepository` y `MentorRepository`:**
   - Se eliminan `getTareasRemote`, `getRecompensasRemote`, `postPending*` y `deleteAll*`.
   - `observeTareas(zonaId: String, ...)` y `observeRecompensas(zonaId: String)` devuelven `Flow<List<...>>` respaldados por `callbackFlow` + `addSnapshotListener` de Firestore.
4. **`ZonaRepository`:**
   - Se eliminan `joinZone`, `leaveZone`, `updateZoneCode`.
   - Se agregan `observeZona(zonaId: String)`, `createGema(zonaId: String, nombre: String)`, `createInvitacionQr(zonaId: String, gemaId: String)`, `desvincularGema(zonaId: String, gemaId: String)` y `desactivarGema(zonaId: String, gemaId: String)`.

### 7.3 Cambios en Navigation 3 (`presentation/navigation/`)
- **`Screen.kt` (`@Serializable sealed interface Screen : NavKey`):**
  - Se retiran `Screen.Register` y `Screen.ZoneAccess`.
  - Se agregan `Screen.ScanQr` (disponible cuando `!isLoggedIn`, `showsBottomBar = false`) y `Screen.GestionGemas` (disponible cuando `isLoggedIn && role == "mentor"`, `showsBottomBar = false` o accesible desde `MentorPerfil`/`Zona`).
  - `Screen.isAllowedFor(isLoggedIn, userRole)` simplifica el control de acceso (ya no existe el estado intermedio `hasZoneAccess == false` porque la Gema solo inicia sesión al vincularse por QR).
- **`TaskTallyNavDisplay.kt`:** actualiza `entryProvider` y el `LaunchedEffect` de redirección reactiva según el tipo de proveedor Auth.
- **Reglas MVI preservadas:** todo en `UiState` (sin `Channel`/`SharedFlow`), ViewModels puros sin `SavedStateHandle`, state hoisting en todas las pantallas y `@Preview` en `TaskTallyTheme`.

---

## 8. Dependencias, entorno Firebase y CI/CD

### 8.1 Dependencias a añadir (`gradle/libs.versions.toml`)
- `googleServices = "4.4.3"` (`com.google.gms.google-services`)
- `firebaseBom = "34.4.0"` (`firebase-auth`, `firebase-firestore`, `firebase-appcheck-debug`, `firebase-appcheck-playintegrity`)
- `kotlinxCoroutinesPlayServices = "1.10.2"` (`org.jetbrains.kotlinx:kotlinx-coroutines-play-services`)
- `credentials = "1.6.0"` (`androidx.credentials:credentials`, `androidx.credentials:credentials-play-services-auth`)
- `googleid = "1.1.1"` (`com.google.android.libraries.identity.googleid:googleid`)
- `playServicesCodeScanner = "16.1.0"` (`com.google.android.gms:play-services-code-scanner`)
- `zxingCore = "3.5.3"` (`com.google.zxing:core`)
- `turbine = "1.2.1"` (`app.cash.turbine:turbine` en `testImplementation`)

### 8.2 Dependencias a retirar en Fase 6
Retrofit, `converter-moshi`, `moshi`, `moshi-kotlin-codegen`, `okhttp-logging-interceptor`, Room (`runtime`, `ktx`, `compiler`), WorkManager, `hilt-work`, `hilt-compiler` (AndroidX), `startup-runtime` y `datastore-preferences`.

### 8.3 Estrategia de `google-services.json` y CI
- Separar proyecto Firebase **dev** y **prod** mediante `app/src/debug/google-services.json` (dev) y `app/src/release/google-services.json` (prod).
- Antes de descargar cada `google-services.json`, habilitar los proveedores **Google** y **Anónimo** en *Firebase Authentication* y registrar los **SHA-1** correspondientes (debug / release / Play App Signing) para que el JSON incluya el cliente OAuth tipo 3 que genera el recurso `default_web_client_id`.
- En `.github/workflows/android-ci.yml`:
  - `build` (JDK **25**): decodificar `GOOGLE_SERVICES_DEBUG_B64` / `GOOGLE_SERVICES_RELEASE_B64` desde GitHub Secrets (o usar `src/debug/google-services.json` de dev si se decide versionar el de dev) antes de ejecutar `:app:lintDebug :app:testDebugUnitTest :app:jacocoTestReport :app:assembleDebug` y `:app:assembleRelease`.
  - `firestore-rules` (JDK **21** + Node.js **22**): ejecutar `npm ci && npm test` dentro de `firestore-tests/` (`firebase emulators:exec --only firestore --project tasktally-test "mocha --timeout 20000 rules.test.js"`) y publicar el resumen en `$GITHUB_STEP_SUMMARY`.

---

## 9. Plan de implementación y criterios de aceptación

| Fase | Entregables principales | Criterio de salida (Definition of Done) |
|---|---|---|
| **Fase 0 — Preparación** | Proyectos Firebase dev/prod, habilitar **Google** y **Anónimo**, registrar SHA-1 y descargar `google-services.json` (con `default_web_client_id`), `libs.versions.toml` (incluyendo `credentials` y `googleid`), `FirebaseModule`, `AppCheckInitializer` (`debug`/`release`), persistencia offline en `TaskTallyApplication`, soporte de secretos en `android-ci.yml`. | `lintDebug`, `testDebugUnitTest`, `jacocoTestReport`, `assembleDebug` y `assembleRelease` (R8) en verde en JDK 25 y CI. |
| **Fase 1 — IDs `String`** | Migrar `userId`, `gemaId`, `mentorId`, `zoneId` de `Int` a `String` en `domain/`, `data/` y `presentation/` (manteniendo `remoteId` temporalmente hasta Fase 6). | 0 warnings, todas las pruebas unitarias y Robolectric UI en verde. |
| **Fase 2 — Security Rules y Emulador** | `firebase.json`, `firestore.rules` completas, `firestore.indexes.json`, `firestore-tests/` (package.json + `rules.test.js`) y job `firestore-rules` en CI. | 100% de los casos positivos y negativos de la sección 10.1 pasan en local y CI. |
| **Fase 3 — Tutor y Zonas** | `GoogleCredentialClient` (Credential Manager) + `AuthRepositoryImpl` con `signInWithCredential(GoogleAuthProvider)` y aprovisionamiento/recuperación idempotente, `ZonaRepositoryImpl` en Firestore con `ZonaMapper`, quitar `getAccessToken()` y eliminar `RegisterScreen` / `Screen.Register`. | Login con Google, recuperación ante fallo parcial, `clearCredentialState()` en logout y sesión persistente probados. |
| **Fase 4 — Gemas y QR** | Gestión de Gemas del tutor, generador QR (`zxing:core`), `QrInvitationParser`, `QrScannerClient`, vinculación anónima atómica, nuevas rutas en Navigation 3 (`Screen.ScanQr`, `Screen.GestionGemas`) y eliminación de `ZoneAccessScreen`. | Vinculación real QR entre dos dispositivos/emuladores y revocación inmediata probadas; UI tests de Navigation 3 actualizados. |
| **Fase 5 — Tareas, Periodicidad y Puntos** | `PeriodoCalculator` puro en `domain/`, `TareaMapper`/`EjecucionMapper`/`RecompensaMapper`/`CanjeMapper`, listeners `callbackFlow`, `FieldValue.increment(...)`, canjes repetibles, manejo de conflictos offline y confirmación de logout para Gema. | Completar y canjear funcionan en modo avión y sincronizan al reconectar; rechazo por conflicto compartida muestra aviso en `SnackbarHost`. |
| **Fase 6 — Limpieza y App Check** | Eliminar `data/remote/`, `data/local/`, `ApiModule`, `DatabaseModule`, `SyncScheduler`, WorkManager, Retrofit/Moshi/Room/DataStore y tests legacy. Activar App Check (monitoreo → enforcement). Actualizar `android-kotlin-dev.md` y `README.md`. | 0 referencias a Retrofit/Moshi/Room/WorkManager; CI completo (`build` + `firestore-rules`) en verde; APK release optimizado con R8. |

---

## 10. Matriz de pruebas

### 10.1 Pruebas de Security Rules (`firestore-tests/rules.test.js`)
Cada caso debe tener una prueba dedicada en Mocha contra el Firestore Emulator:
1. Acceso cruzado entre zonas: lectura/escritura denegada para tutor o Gema de otra zona.
2. `invitaciones/`: `list` denegado; uso de token vencido, inexistente, de otra Gema o sin borrarlo en el mismo batch (`!existsAfter`) denegado.
3. Revocación: Gema con `dispositivoUid` cambiado/`null` o `activo == false` no puede leer ni escribir bajo `zonas/{z}/**`.
4. Autorización por rol: Gema no puede crear/editar/desactivar tareas, recompensas ni otras Gemas.
5. Integridad de puntos al completar: sumar puntos sin crear/completar ejecución, completar dos veces en el mismo periodo, monto distinto a `tarea.puntos`, periodo futuro (> +1 día), vencido (> 7 días) o tarea `activa == false` -> todos denegados.
6. Alcance de ejecución: `ejecucionId` incompatible con `alcance`, o completar una tarea `compartida` en `en_progreso` de otra Gema -> denegado.
7. Integridad de canjes: saldo negativo, `puntosGastados` sin incremento equivalente, recompensa `disponible == false`, precio alterado o dos canjes contra un solo descuento -> denegado.
8. Esquema estricto: inyectar campos fuera de `hasOnly` o superar límites de longitud en textos -> denegado.
9. Casos positivos: registro tutor, vinculación QR válida, iniciar y completar (`cada_gema` y `compartida`), canje repetible válido y desvinculación por tutor.

### 10.2 Pruebas Android (JUnit 4 + MockK + Turbine + Robolectric + JaCoCo)
- **Dominio puro:** `PeriodoCalculatorTest` (diaria, días de la semana, lunes semanal, día 1 del mes, años bisiestos, cambio de año, `una_vez`), `QrInvitationParserTest` (JSON válido, versión inválida, campos vacíos/maliciosos) y validaciones de casos de uso.
- **Repositorios y ViewModels:** pruebas con fakes/mocks y **Turbine** para `callbackFlow` de listeners; pruebas de vinculación QR con `FakeQrScannerClient`.
- **UI Tests con Robolectric (`app/src/test/`):** actualizar `LoginScreenUiTest` (botón Google + botón QR), `GemaTiendaScreenUiTest` (canjes repetibles sin estado `canjeada`) y `BottomNavBarAndNav3UiTest` (nuevas rutas `ScanQr` / `GestionGemas`, sin `Register` ni `ZoneAccess`).
- **Eliminados:** `RegisterViewModelTest` y `RegisterScreenUiTest` (en Fase 3 al retirar `RegisterScreen`); `AuthInterceptorTest`, `TokenAuthenticatorTest`, `RemoteDataSourceTest` y `MoshiCodegenTest` (en Fase 6).
