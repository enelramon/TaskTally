# Plan de migración: API REST a Firebase

Estado: **en implementación** (fases 0 a 3 en `master`, commit `6800472`, CI en
verde). Ver el progreso abajo.

En este documento "tutor" es el rol que el código llama `mentor`. Los nombres del
código no cambian.

## Progreso

| Fase | Estado | PR | Notas |
|------|--------|----|-------|
| 0. Preparación | Completa | #17, #18 | Paquete `com.sagrd.tasktally`, Auth, Firestore, App Check, Crashlytics y `google-services.json` desde un secreto del CI. |
| 1. IDs | Completa en dominio y presentación | #15 | Room y los DTOs conservan `Int`; se eliminan en la fase 6. |
| 2. Reglas | **Requiere correcciones** | #16 | Reglas, pruebas y job de CI creados. Ver los huecos abajo. |
| 3. Tutor | Completa en código | #19 | Google Sign-In, aprovisionamiento del tutor y zonas en Firestore. No se verificó en un dispositivo. |
| 4. Gemas y QR | Pendiente | | |
| 5. Tareas y puntos | Pendiente | | `GemaRepositoryImpl` y `MentorRepositoryImpl` todavía usan la API. |
| 6. Limpieza | Pendiente | | |

Además, #13 actualizó a AGP 9, Gradle 9.1 y JDK 25, y se agregó un workflow manual
de release firmado.

### Huecos en `firestore.rules`

Identificados leyendo las reglas; falta reproducirlos en el emulador.

| # | Problema | Corrección propuesta |
|---|----------|----------------------|
| H1 | `vinculoPorQr()` no comprueba ninguna invitación. Un usuario anónimo que conozca `zonaId` y `gemaId` puede apropiarse de una Gema y gastar sus puntos. | Exigir con `getAfter()` un `vinculos/{uid}` para esa zona y Gema, creado en el mismo batch. |
| H2 | `completarTarea()` acepta una ejecución que ya estaba completada. Se pueden sumar sus puntos repetidas veces. | Exigir que la ejecución no estuviera completada antes del batch. |
| H3 | Crear un documento en `canjes` no exige descontar el saldo. | Exigir en `canjes` que `gemas/{gemaId}` apunte a ese canje y baje el saldo en el mismo batch; impedir reutilizar un canje existente. |
| H4 | Cualquier usuario anónimo puede leer una zona y sus colecciones si conoce el `zonaId`, sin estar vinculado. | Exigir un vínculo vigente (`vinculos/{uid}` y `dispositivoUid`) para leer. |

H1 a H3 deben corregirse antes de la fase 4, y cada uno necesita una prueba negativa.

## 1. Objetivo y alcance

Eliminar la API `tasktallyapp.runasp.net` (C# + SQL Server) y usar Firebase
Authentication, Cloud Firestore (con persistencia offline), Security Rules y App Check.

Definiciones de producto:

- No hay usuarios ni datos que conservar.
- El tutor crea las Gemas. Una Gema no se registra ni tiene contraseña: entra
  escaneando un QR que muestra la app del tutor.
- El tutor crea las tareas desde su app. Se repiten a diario por defecto, pueden
  tener otra periodicidad y no se asignan a una Gema en particular.
- Una Gema puede canjear una recompensa todas las veces que su saldo permita.
- Cada Gema usa su propio teléfono y cada zona tiene un solo tutor.
- No se dispone del código de la API. El comportamiento lo define este plan.

No se necesita Firebase Storage (las imágenes son drawables de la app) ni Cloud
Functions, así que el plan Spark gratuito es suficiente para este diseño.

## 2. Decisiones de producto confirmadas

- **Alcance por tarea**, elegido por el tutor:
  - *Cada Gema* (por defecto): cada una puede completarla una vez por periodo.
  - *Compartida*: se completa una vez por periodo entre todas; la primera se lleva los puntos.
- **Periodicidades:** diaria (por defecto), días de la semana, semanal, mensual y una sola vez.
- **Iniciar:** marca la tarea en curso. En una compartida, además la reserva para esa Gema hasta que termine el periodo.

## 3. Arquitectura objetivo y patrones base (reutilizados de FacturaGo)

```
Screen -> ViewModel -> UseCase -> Repository (interfaz) -> Firestore / FirebaseAuth
                                                          (caché offline del SDK)
```

Se conservan `presentation/` (MVI de estado único sin `Channel` y Navigation 3),
los casos de uso puros en `domain/` y las interfaces de `domain/repository/`.
Room, los flags `isPending*` y `SyncWorker` desaparecen: la caché persistente y
la cola de escrituras de Firestore los reemplazan.

Patrones técnicos validados en **FacturaGo** que se adoptan directamente:

- **Arranque único en `TaskTallyApplication.onCreate()`:**
  1. Instalar `Timber` (solo debug; opcionalmente Crashlytics en release).
  2. Configurar persistencia offline una sola vez con `firestoreSettings { setLocalCacheSettings(persistentCacheSettings {}) }`.
  3. Instalar `AppCheckInitializer.install()` dividido por variante (`src/debug/` con `firebase-appcheck-debug` y `src/release/` con `firebase-appcheck-playintegrity`).
- **DI en `di/FirebaseModule.kt`:** proveer únicamente los singletons ya inicializados (`Firebase.auth` y `Firebase.firestore`), sin configurar settings dentro del módulo Hilt.
- **Mappers explícitos sin reflexión:** cada colección usa un `*Mapper` con `object Fields` (constantes de nombres de campo), `toCreateMap(...)` y `fromSnapshot(DocumentSnapshot)` (sin `toObject()`, 100% seguro bajo R8). El indicador de sincronización pendiente se deriva de `snapshot.metadata.hasPendingWrites()`.
- **Dependencias verificadas compatibles con AGP 9 + Built-in Kotlin 2.2 + Hilt 2.59.2:**
  - `com.google.gms.google-services:4.4.3`
  - `com.google.firebase:firebase-bom:34.4.0` (`firebase-auth`, `firebase-firestore`, `firebase-appcheck-debug` en `debugImplementation`, `firebase-appcheck-playintegrity` en `releaseImplementation`; sin módulos `-ktx`, ya descontinuados)
  - `org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2` (para `.await()` en Auth y lecturas puntuales)
  - `com.google.android.gms:play-services-code-scanner:16.1.0` + `com.google.zxing:core`
  - `androidx.credentials:credentials:1.6.0`, `androidx.credentials:credentials-play-services-auth:1.6.0` y `com.google.android.libraries.identity.googleid:googleid:1.1.1` (Credential Manager + Google ID, patrón FacturaGo)
  - `app.cash.turbine:turbine:1.2.1` (para probar `callbackFlow` de listeners en tests unitarios)

## 4. Diseño

### 4.1 Cuentas

| | Tutor | Gema |
|---|-------|------|
| Firebase Auth | Google Sign-In (Credential Manager) | Anónimo |
| Cómo entra | Botón "Continuar con Google" | Escanea el QR |
| Identidad en los datos | UID | `gemaId`, independiente del dispositivo |

La autenticación del tutor usa **únicamente Google Sign-In** (sin contraseña ni
`RegisterScreen`): un mismo botón cubre el primer ingreso y los inicios de sesión
posteriores. El tipo de cuenta lo determina el proveedor de Auth
(`request.auth.token.firebase.sign_in_provider != 'anonymous'` para tutor y
`== 'anonymous'` para Gema), así que no hace falta un campo de rol que proteger.

**Recuperación ante fallo parcial en aprovisionamiento de tutor:** si
`signInWithCredential` tiene éxito pero el batch que crea `usuarios/{uid}` y
`zonas/{zonaId}` falla por corte de red, al volver a iniciar sesión la app detecta
que el usuario autenticado no tiene documento en `usuarios/{uid}` y completa la
creación de su zona de forma idempotente (usando `displayName` de Google o `"Tutor"`
como respaldo) para evitar cuentas huérfanas.

### 4.2 Vinculación por QR

1. El tutor crea la Gema (nombre) y pulsa "Mostrar QR".
2. Su app crea `invitaciones/{token}`: token de 128 bits en Base64 URL-safe con
   `SecureRandom`, `zonaId`, `gemaId` y vencimiento a 15 minutos (`Timestamp`).
3. El QR contiene un JSON compacto con `zonaId`, `gemaId` y `token`.
4. La app de la Gema inicia sesión anónima (`signInAnonymously()`) y en un solo
   batch escribe `vinculos/{uid}`, guarda su UID en `gemas/{gemaId}.dispositivoUid`
   y borra `invitaciones/{token}`.
5. Las reglas aceptan el batch solo si:
   - `invitaciones/{token}` existe antes del batch (`exists`), corresponde a esa
     `zonaId` y `gemaId`, y `expiraEn > request.time`.
   - `invitaciones/{token}` deja de existir tras el batch (`!existsAfter`),
     garantizando un único uso atómico.
   - La Gema tiene `activo == true` y solo cambia `dispositivoUid` (`hasOnly(['dispositivoUid'])`).
   - `allow list: if false` en `invitaciones/` para impedir enumeración de tokens.

El QR sirve una sola vez. Vincular otro dispositivo (teléfono nuevo, app
reinstalada, datos borrados o sesión cerrada) requiere un QR nuevo, y el
dispositivo anterior pierde el acceso de inmediato: todas las reglas de lectura y
escritura de Gema dentro de `zonas/{z}/**` verifican que la Gema siga teniendo
`dispositivoUid == request.auth.uid` y `activo == true` (no basta con que exista
`vinculos/{uid}`). El tutor también puede desvincular (`dispositivoUid = null`)
sin generar QR. La vinculación necesita conexión en ambos dispositivos.

El escáner (`play-services-code-scanner:16.1.0`, que no pide permiso de cámara) se
encapsula detrás de una interfaz `QrScannerClient` (similar a `GoogleCodeScannerClient`
en FacturaGo) para testear la vinculación con un fake sin cámara. Si el dispositivo
no tiene Google Play Services o falla el módulo de escaneo, mostrar un mensaje claro
en `UiState.userMessage`.

### 4.3 Modelo de datos

```
usuarios/{uid}                     (solo tutores) nombre, zonaId, createdAt, updatedAt
vinculos/{uid}                     (solo dispositivos de Gema) zonaId, gemaId, token, createdAt
invitaciones/{token}               zonaId, gemaId, expiraEn, createdAt
zonas/{zonaId}                     nombre, mentorUid, schemaVersion, createdAt, updatedAt
  gemas/{gemaId}                   nombre, dispositivoUid, puntosDisponibles, puntosGastados,
                                   activo, ultimaOperacionTipo, ultimaOperacionId, createdAt, updatedAt
  tareas/{tareaId}                 titulo, descripcion, puntos, alcance, periodicidad,
                                   diasSemana, activa, imagen, createdAt, updatedAt
  ejecuciones/{ejecucionId}        tareaId, periodo, gemaId, estado, puntos, updatedAt
  recompensas/{recompensaId}       titulo, descripcion, precio, disponible, imagen, createdAt, updatedAt
  canjes/{canjeId}                 gemaId, recompensaId, precio, fecha
```

Todas las reglas de creación y actualización aplican validación estricta de esquema
(estilo FacturaGo): `keys().hasOnly([...])`, `diff(resource.data).affectedKeys().hasOnly([...])`,
tipos explícitos (`is string`, `is int`, `is bool`), límites de tamaño en textos
(p. ej. `titulo.size() <= 100`, `descripcion.size() <= 500`, `nombre.size() <= 100`)
y `request.time` para marcas de tiempo del servidor (`createdAt`, `updatedAt`, `fecha`).

Las tareas no se asignan a una Gema. El tutor define la tarea una vez y la app
calcula cuáles tocan hoy (mediante `PeriodoCalculator` puro en `domain/`). El
documento de `ejecuciones` se crea cuando una Gema la inicia o la completa; si no
existe, la tarea está pendiente. No hace falta un servidor ni que el tutor abra su
app para generar las repeticiones.

`periodo` es un número de día (`LocalDate.toEpochDay()`, días desde 1970-01-01,
según la fecha local):

| Periodicidad | `periodo` |
|--------------|-----------|
| Diaria o días de la semana | `fecha.toEpochDay()` |
| Semanal | `toEpochDay()` del lunes de esa semana |
| Mensual | `toEpochDay()` del día 1 del mes |
| Una sola vez | `0` |

El ID de la ejecución impide que la tarea se complete dos veces en el periodo:

| Alcance | `ejecucionId` |
|---------|---------------|
| Cada Gema (por defecto) | `${tareaId}_${periodo}_${gemaId}` |
| Compartida | `${tareaId}_${periodo}` |

Las reglas exigen el formato que corresponde al `alcance` de la tarea.
Las reglas rechazan periodos futuros (con un día de margen por zona horaria) y los
que terminaron hace más de 7 días. Por tanto, una tarea completada sin conexión
debe sincronizarse dentro de esos 7 días, y una Gema que cambie el reloj solo
podría reclamar tareas sin hacer de esa ventana. Borrar una tarea la marca
`activa = false` para conservar el historial.

### 4.4 Puntos y operaciones offline

[Las transacciones de Firestore fallan sin conexión](https://firebase.google.com/docs/firestore/manage-data/transactions).
Completar y canjear usan **batched writes** con `FieldValue.increment(...)`, que se
encolan offline sin sobreescribir deltas concurrentes, y las reglas validan el
resultado con `getAfter()`.

| Operación | El batch escribe | La regla exige |
|-----------|------------------|----------------|
| Completar tarea | `ejecuciones/{id}` y `gemas/{gemaId}` (`FieldValue.increment(+puntos)`, `ultimaOperacionTipo = "completar"`, `ultimaOperacionId = id`) | Gema activa y vinculada; tarea activa; periodo válido; no completada antes (ni reservada por otra Gema si es compartida); `puntosDisponibles` sube exactamente `tarea.puntos`. |
| Canjear | crear `canjes/{id}` y actualizar `gemas/{gemaId}` (`FieldValue.increment(-precio)` en `puntosDisponibles`, `FieldValue.increment(+precio)` en `puntosGastados`, `ultimaOperacionTipo = "canje"`, `ultimaOperacionId = id`) | Gema activa y vinculada; canje nuevo (`!exists`); recompensa disponible y mismo precio; `puntosDisponibles` baja `precio` y queda `>= 0`; `puntosGastados` sube exactamente `precio`. |

Separar `ultimaOperacionTipo` (`"completar"` | `"canje"`) y `ultimaOperacionId`
evita colisiones entre IDs de `ejecuciones/` y `canjes/` y simplifica la auditoría
de las reglas. Boceto para completar una tarea (a validar con el emulador en Fase 2):

```
match /zonas/{z}/gemas/{g} {
  allow update: if resource.data.dispositivoUid == request.auth.uid
    && resource.data.activo == true
    && request.resource.data.diff(resource.data).affectedKeys()
         .hasOnly(['puntosDisponibles', 'ultimaOperacionTipo', 'ultimaOperacionId', 'updatedAt'])
    && request.resource.data.ultimaOperacionTipo == 'completar'
    && !yaCompletada(z, request.resource.data.ultimaOperacionId)
    && ejecucionDespues(z, request.resource.data.ultimaOperacionId).data.gemaId == g
    && ejecucionDespues(z, request.resource.data.ultimaOperacionId).data.estado == 'completada'
    && request.resource.data.puntosDisponibles - resource.data.puntosDisponibles
         == ejecucionDespues(z, request.resource.data.ultimaOperacionId).data.puntos;
}
```

**Presupuesto de lecturas en reglas:** Firestore limita un batch a **20 llamadas**
combinadas de `get()` / `exists()` / `getAfter()` (máximo 10 por documento). Cada
batch de completar o canjear toca 2 documentos y debe mantenerse en <= 8–10 lecturas
totales, evitando lecturas redundantes de `vinculos/{uid}` cuando `gemas/{g}.dispositivoUid == request.auth.uid` ya valida identidad y vigencia.

Si dos Gemas completan la misma tarea compartida sin conexión, gana la que sincronice
primero. A la otra se le rechaza la escritura, el SDK revierte el cambio local y la
app muestra el aviso en `UiState.userMessage`.

Reglas de implementación:

- **No hacer `await()` bloqueante sobre escrituras de negocio** (`completar`,
  `canjear`, `iniciar`, crear/editar): offline no completan hasta reconectar.
  Adjuntar `addOnFailureListener` para notificar fallos en `UiState.userMessage`
  si las reglas rechazan el batch al reconectar.
- **Cerrar sesión de forma segura:** cancelar primero los listeners activos (vía
  `flatMapLatest` sobre el flujo de `FirebaseAuth`), esperar
  `waitForPendingWrites()` con un timeout breve (avisando al usuario si está sin
  conexión antes de descartar cambios pendientes), ejecutar `auth.signOut()` y,
  para el tutor, llamar también a `GoogleCredentialClient.clearCredentialState()`
  para permitir cambiar de cuenta de Google al reingresar.
  *Nota del SDK:* `clearPersistence()` exige llamar antes a `firestore.terminate()`
  e invalida la instancia singleton inyectada por Hilt; evitar `terminate()`/`clearPersistence()`
  en caliente a menos que se reinicie el proceso o se gestione un proveedor recreable.

La Gema puede marcar como completada una tarea que no hizo, igual que hoy. Las
reglas protegen los montos, no la veracidad.

### 4.5 Cambios visibles en la app y Navigation 3

| Se quita | Se agrega |
|----------|-----------|
| `RegisterScreen` / `Screen.Register` y campos de email/contraseña en `LoginScreen` | Botones "Continuar con Google" (Tutor) y "Soy Gema: escanear QR" (Gema) en `LoginScreen` |
| `ZoneAccessScreen`, unirse y salir de zona | Gestión de Gemas del tutor: crear, ver, mostrar QR, desvincular, desactivar |
| Código de acceso de la zona (ver y regenerar) | Selección de periodicidad (diaria por defecto) y alcance (cada Gema por defecto) al crear/editar una tarea |
| | Aviso de confirmación al cerrar sesión como Gema: se necesitará otro QR |

En **Navigation 3**, se actualizan `Screen.kt` (retirar `Screen.Register` y
`Screen.ZoneAccess`, agregar `Screen.ScanQr` y `Screen.GestionGemas` implementando
`NavKey`, junto con `showsBottomBar` e `isAllowedFor`), `TaskTallyNavDisplay.kt` y
las pruebas `TaskTallyNavigatorTest` y `BottomNavBarAndNav3UiTest`.

## 5. Fases

Cada fase es uno o más PRs a `master` con el CI en verde. Como no hay usuarios, no
se mantiene la API en paralelo ni se usa un flag de build. Entre las fases 3 y 5
la app de `master` estará incompleta.

| Fase | Trabajo | Salida |
|------|---------|--------|
| 0. Preparación | Crear proyectos Firebase de desarrollo y producción, habilitar Auth (**Google** y **Anónimo**), registrar SHA-1 de debug/release en Firebase Console antes de descargar `google-services.json` (para generar `default_web_client_id`) y habilitar Firestore. Añadir `google-services:4.4.3`, `firebase-bom:34.4.0` (`firebase-auth`, `firebase-firestore`, `firebase-appcheck-debug`/`playintegrity`), `kotlinx-coroutines-play-services:1.10.2`, `androidx-credentials:1.6.0`, `androidx-credentials-play-services-auth:1.6.0`, `googleid:1.1.1` y `turbine:1.2.1` en `libs.versions.toml`. Crear `di/FirebaseModule.kt`, `AppCheckInitializer` (`src/debug` + `src/release`) y configurar persistencia offline en `TaskTallyApplication`. Definir estrategia de `google-services.json` para CI (flavors `dev`/`prod` o `src/debug` + `src/release`, o secreto en GitHub Actions). | `lintDebug`, `testDebugUnitTest`, `assembleDebug` y `assembleRelease` (R8) pasan en JDK 25 con Auth y Firestore inicializados. |
| 1. IDs | Cambiar `userId`, `gemaId`, `mentorId`, `zoneId` y `remoteId` de `Int` a `String` en `domain/`, `data/` y `presentation/`. | Compila y pasan las pruebas. |
| 2. Reglas | Añadir `firebase.json` (emulador Firestore en `127.0.0.1:8080`, `singleProjectMode: true`), `firestore.rules` (con validación estricta `hasOnly` + límites de tamaño), `firestore.indexes.json` y `firestore-tests/` (`@firebase/rules-unit-testing ^4.0.1`, `firebase ^11.2.0`, `firebase-tools ^14.0.0`, `mocha ^10.8.2`). Agregar el job `firestore-rules` en `.github/workflows/android-ci.yml` con **JDK 21 + Node 22** y resumen en `$GITHUB_STEP_SUMMARY`. | Todas las pruebas negativas y positivas de la sección 6 pasan en local y CI. |
| 3. Tutor | `GoogleCredentialClient` (Credential Manager) + `FirebaseAuth` con `GoogleAuthProvider.getCredential(idToken, null)`, creación atómica (e idempotente) de `usuarios/{uid}` + `zonas/{zonaId}`, repositorio de zonas en Firestore con `*Mapper` explícito. Eliminar `RegisterScreen` / `Screen.Register` y quitar `getAccessToken()`. | Login con Google, aprovisionamiento/recuperación idempotente, `clearCredentialState()` en logout y sesión persistente. |
| 4. Gemas y QR | Gestión de Gemas del tutor, generación de QR (`zxing:core`), `QrScannerClient` (`play-services-code-scanner:16.1.0`), vinculación anónima atómica y actualización de rutas en Navigation 3. | Un dispositivo se vincula escaneando el QR de otro y pierde acceso al desvincularse. |
| 5. Tareas y puntos | `PeriodoCalculator` puro en `domain/`, tareas con periodicidad y alcance, recompensas y canjes repetibles (retirar estado `canjeada`) con listeners (`callbackFlow`), `FieldValue.increment(...)` y `hasPendingWrites()`. Mapeo explícito sin `toObject()`. | Flujos completos, incluido completar y canjear en modo avión y reconectar. |
| 6. Limpieza | Borrar `data/remote/`, `data/local/`, mappers de DTO y entidad, `ApiModule`, `DatabaseModule`, `SyncScheduler`, WorkManager, y las dependencias Retrofit, Moshi (`moshi` + `moshi-kotlin-codegen`), OkHttp, Room, startup y DataStore. Activar App Check en Enforcement tras validar monitoreo. Actualizar `android-kotlin-dev.md` y el README. | No queda código de la API ni de Room; `assembleRelease` con R8 en verde. |

## 6. Pruebas

### Reglas de Firestore (`firestore-tests/` en emulador)
Siguiendo el setup de FacturaGo (`firebase emulators:exec --only firestore --project tasktally-test "mocha --timeout 20000 rules.test.js"`), las reglas deben rechazar, con una prueba por caso:

- Leer o escribir en una zona ajena.
- Listar invitaciones; usar una vencida, ya usada o de otra Gema; reutilizar un token sin borrarlo en el mismo batch.
- Que un dispositivo desvinculado (`dispositivoUid` cambiado o `null`) o una Gema inactiva (`activo == false`) siga leyendo o escribiendo.
- Que una Gema cree o modifique tareas, recompensas o Gemas.
- Sumar puntos sin completar una tarea, o completarla dos veces en un periodo.
- Completar un periodo futuro, vencido (> 7 días) o una tarea inactiva.
- Usar un ID de ejecución que no corresponda al alcance, o completar una tarea compartida reservada por otra Gema.
- Canjear sin saldo, no incrementar `puntosGastados` en el mismo monto, o crear dos canjes con un solo descuento.
- Inyectar campos desconocidos o superar límites de longitud en textos (`hasOnly` y `size()`).

### App Android (JUnit + Turbine + Robolectric + JaCoCo)
- **Se eliminan:** `AuthInterceptorTest`, `TokenAuthenticatorTest`, `RemoteDataSourceTest`, `MoshiCodegenTest`, `RegisterViewModelTest` y `RegisterScreenUiTest`.
- **Se agregan:** pruebas unitarias puras de `PeriodoCalculator` (límites de día, lunes semanal, día 1 del mes, años bisiestos, una sola vez y margen de zona horaria), pruebas de `callbackFlow` con **Turbine** y pruebas de vinculación QR con un fake de `QrScannerClient`.
- **Se actualizan:** las 4 suites de repositorios (contra fakes o Firestore Emulator), los ViewModels impactados y los **Compose UI tests con Robolectric** (`LoginScreenUiTest` con Google + QR, `GemaTiendaScreenUiTest`, `BottomNavBarAndNav3UiTest`).
- **CI:** el job `build` corre en **JDK 25** (tests Android + JaCoCo + R8) y el job `firestore-rules` corre en **JDK 21 + Node 22**, ambos publicando resultados en `$GITHUB_STEP_SUMMARY`.

## 7. Riesgos

| Riesgo | Mitigación |
|--------|-----------|
| `google-services.json` faltante en GitHub Actions | Definir estrategia (`dev` versionado o secreto en CI) en Fase 0 |
| Límite de 20 llamadas `get()`/`exists()`/`getAfter()` por batch en Security Rules | Diseñar reglas con <= 10 lecturas por batch y validarlo en `firestore-tests/` |
| Reglas permisivas permiten inventar puntos o duplicar canjes | Pruebas negativas exhaustivas de la Fase 2 + `ultimaOperacionTipo`/`Id` + `hasOnly` |
| Dos Gemas completan la misma tarea compartida sin conexión | Gana la primera en sincronizar; revertir local y avisar en `userMessage` |
| Cálculo de periodos con errores de zona horaria o cambio de mes/año | Lógica pura en `domain/` con tests unitarios en bordes |
| `clearPersistence()` en caliente tras `terminate()` rompe singleton de Hilt | No destruir el singleton en logout; cancelar listeners y hacer `waitForPendingWrites()` con timeout |
| Cuenta de tutor huérfana si falla el batch tras `signInWithCredential` | Recuperación idempotente al iniciar sesión si falta `usuarios/{uid}` |
| `default_web_client_id` faltante en `google-services.json` | Registrar SHA-1 de debug/release y habilitar proveedor Google en Firebase Console antes de descargar el JSON |
| Alguien fotografía el QR | Un solo uso (`!existsAfter`), 15 minutos, el tutor ve si quedó vinculado |
| Dispositivo sin Google Play Services | Google Sign-In (tutor), el escáner QR y Play Integrity no funcionarán; validar disponibilidad con aviso claro |
| Superar la cuota gratuita | Listeners acotados por zona y periodo; alertas de uso |
| Datos de menores | Guardar solo el nombre de la Gema y revisar la política de privacidad |
