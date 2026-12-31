# Plan de migración: API REST a Firebase

Estado: **propuesta, sin implementar**. Basado en `master` (`6858f54`).

En este documento "tutor" es el rol que el código llama `mentor`. Los nombres del
código no cambian.

## 1. Objetivo y alcance

Eliminar la API `tasktallyapp.runasp.net` (C# + SQL Server) y usar Firebase
Authentication, Cloud Firestore (con persistencia offline), Security Rules y App Check.

Definiciones de producto:

- No hay usuarios ni datos que conservar.
- El tutor crea las Gemas. Una Gema no se registra ni tiene contraseña: entra
  escaneando un QR que muestra la app del tutor.
- El tutor crea las tareas desde su app.
- No se dispone del código de la API. El comportamiento lo define este plan.

No se necesita Firebase Storage (las imágenes son drawables de la app) ni Cloud
Functions, así que el plan Spark gratuito es suficiente para este diseño.

## 2. Supuestos por confirmar

| # | Supuesto |
|---|----------|
| S1 | Cada Gema usa su propio dispositivo (o comparte uno y se vuelve a vincular). |
| S2 | Las tareas son de una sola vez, con una fecha, asignadas a una o varias Gemas. No hay repetición automática; hoy la pantalla tampoco permite elegirla. |
| S3 | Cada Gema puede canjear una misma recompensa una sola vez, como hoy. |
| S4 | Una zona tiene un solo tutor. |

## 3. Arquitectura objetivo

```
Screen -> ViewModel -> UseCase -> Repository (interfaz) -> Firestore / FirebaseAuth
                                                          (caché offline del SDK)
```

Se conservan `presentation/`, los casos de uso y el patrón de repositorios. Room,
los flags `isPending*` y `SyncWorker` desaparecen: la caché y la cola de
escrituras de Firestore los reemplazan.

## 4. Diseño

### 4.1 Cuentas

| | Tutor | Gema |
|---|-------|------|
| Firebase Auth | Email y contraseña | Anónimo |
| Cómo entra | Login y registro | Escanea el QR |
| Identidad en los datos | UID | `gemaId`, independiente del dispositivo |

El email del tutor es obligatorio. El tipo de cuenta lo determina el proveedor de
Auth, así que no hace falta un campo de rol que proteger.

### 4.2 Vinculación por QR

1. El tutor crea la Gema (nombre) y pulsa "Mostrar QR".
2. Su app crea `invitaciones/{token}`: token de 128 bits con `SecureRandom`,
   `zonaId`, `gemaId` y vencimiento a 10 minutos.
3. El QR contiene `zonaId`, `gemaId` y `token`.
4. La app de la Gema inicia sesión anónima y en un solo batch escribe
   `vinculos/{uid}`, guarda su UID en `gemas/{gemaId}.dispositivoUid` y borra la
   invitación.
5. Las reglas aceptan el batch solo si la invitación existe, corresponde a esa
   Gema y no ha vencido.

El QR sirve una sola vez. Vincular otro dispositivo (teléfono nuevo, app
reinstalada, datos borrados o sesión cerrada) requiere un QR nuevo, y el
dispositivo anterior pierde el acceso. El tutor también puede desvincular sin
generar QR. La vinculación necesita conexión en ambos dispositivos.

Librerías propuestas: `play-services-code-scanner` para escanear (no pide permiso
de cámara, requiere Google Play Services) y `zxing:core` para generar el QR.

### 4.3 Modelo de datos

```
usuarios/{uid}                     (solo tutores) nombre, zonaId
vinculos/{uid}                     (solo dispositivos de Gema) zonaId, gemaId, token
invitaciones/{token}               zonaId, gemaId, expiraEn
zonas/{zonaId}                     nombre, mentorUid
  gemas/{gemaId}                   nombre, dispositivoUid, puntosDisponibles, puntosGastados, activo, ultimaOperacion
  tareas/{tareaId}                 grupoId, gemaId, titulo, descripcion, puntos, fecha, estado, imagen
  recompensas/{recompensaId}       titulo, descripcion, precio, disponible, imagen
  canjes/{recompensaId_gemaId}     gemaId, recompensaId, precio, fecha
```

Al asignar una tarea a varias Gemas se crea un documento por Gema con el mismo
`grupoId`. Editar o borrar el grupo solo afecta las tareas no completadas.

### 4.4 Puntos y operaciones offline

[Las transacciones de Firestore fallan sin conexión](https://firebase.google.com/docs/firestore/manage-data/transactions).
Completar y canjear usan **batched writes**, que se encolan offline, y las reglas
validan el resultado con `getAfter()`.

| Operación | El batch escribe | La regla exige |
|-----------|------------------|----------------|
| Completar tarea | `tareas/{id}.estado` y `gemas/{gemaId}` | Tarea propia y no completada; el saldo sube exactamente `tarea.puntos`. |
| Canjear | crear `canjes/{id}` y actualizar `gemas/{gemaId}` | El canje no existe; precio igual al de la recompensa; el saldo baja ese precio y queda `>= 0`. |

`ultimaOperacion` guarda el ID de la tarea o del canje para que la regla sepa qué
documento verificar. Boceto para completar una tarea (sin probar):

```
match /zonas/{z}/gemas/{g} {
  allow update: if resource.data.dispositivoUid == request.auth.uid
    && request.resource.data.diff(resource.data).affectedKeys()
         .hasOnly(['puntosDisponibles', 'ultimaOperacion'])
    && tarea(z).data.gemaId == g
    && tarea(z).data.estado != 'completada'
    && tareaDespues(z).data.estado == 'completada'
    && request.resource.data.puntosDisponibles - resource.data.puntosDisponibles
         == tarea(z).data.puntos;
}
```

`tarea` y `tareaDespues` son funciones que hacen `get()` y `getAfter()` del
documento indicado por `ultimaOperacion`. La regla de `tareas` debe exigir lo
inverso: una Gema solo la pasa a `completada` si en el mismo batch sube su saldo.

Reglas de implementación:

- No hacer `await()` sobre escrituras: offline no terminan hasta que responde el servidor.
- Observar el fallo de cada escritura. Si las reglas la rechazan al reconectar, el
  SDK revierte el cambio local y la app lo muestra en `userMessage`.
- Antes de cerrar sesión, esperar `waitForPendingWrites()` (avisando si no hay
  red) y limpiar la persistencia.

La Gema puede marcar como completada una tarea que no hizo, igual que hoy. Las
reglas protegen los montos, no la veracidad.

### 4.5 Cambios visibles en la app

| Se quita | Se agrega |
|----------|-----------|
| Opción Gema en el registro | "Soy Gema: escanear QR" en el login |
| `ZoneAccessScreen`, unirse y salir de zona | Gestión de Gemas del tutor: crear, ver, mostrar QR, desvincular, desactivar |
| Código de acceso de la zona (ver y regenerar) | Selección de Gemas y fecha al crear una tarea |
| | Aviso al cerrar sesión como Gema: se necesita otro QR |

Registrar un tutor crea en un batch su usuario y su zona.

## 5. Fases

Cada fase es uno o más PRs a `master` con el CI en verde. Como no hay usuarios, no
se mantiene la API en paralelo ni se usa un flag de build. Entre las fases 3 y 5
la app de `master` estará incompleta.

| Fase | Trabajo | Salida |
|------|---------|--------|
| 0. Preparación | Proyectos Firebase de desarrollo y producción, `google-services.json`, habilitar email y anónimo. Comprobar la compatibilidad de Firebase con Kotlin 2.0.21 ([otro proyecto tuvo que actualizar](https://github.com/alexandreffaria/tem-sinal/pull/240)): fijar un BoM compatible o actualizar Kotlin, KSP y Hilt. Usar los módulos principales, porque [los `-ktx` ya no se publican](https://firebase.google.com/docs/android/kotlin-migration). | `assembleDebug` y `assembleRelease` pasan con Auth y Firestore. |
| 1. IDs | Cambiar `userId`, `gemaId`, `mentorId`, `zoneId` y `remoteId` de `Int` a `String`. | Compila y pasan las pruebas. |
| 2. Reglas | `firestore.rules`, índices, `firestore-tests/` y el job `firestore-rules` en el CI (el que se omitió en el PR #2). | Las pruebas negativas de la sección 6 pasan. |
| 3. Tutor | Auth con email, creación de zona, repositorio de zonas. Quitar `getAccessToken()`. | Registro, login y sesión persistente. |
| 4. Gemas y QR | Gestión de Gemas, invitaciones, escáner, sesión anónima y navegación por tipo de cuenta. | Un dispositivo se vincula escaneando el QR de otro. |
| 5. Tareas y puntos | Tareas, recompensas y canjes con listeners (`callbackFlow`). Mapeo explícito sin `toObject()`, para no depender de reflexión con R8. | Flujos completos, incluido completar y canjear en modo avión y reconectar. |
| 6. Limpieza | Borrar `data/remote/`, `data/local/`, mappers de DTO y entidad, `ApiModule`, `DatabaseModule`, `SyncScheduler`, WorkManager, y las dependencias Retrofit, Moshi, OkHttp, Room, startup y DataStore. Activar App Check (primero en monitoreo). Actualizar `android-kotlin-dev.md` y el README. | No queda código de la API. |

## 6. Pruebas

Las reglas deben rechazar, con una prueba por caso:

- Leer o escribir en una zona ajena.
- Listar invitaciones; usar una vencida, ya usada o de otra Gema.
- Que un dispositivo desvinculado siga leyendo.
- Que una Gema cree tareas, recompensas o Gemas.
- Sumar puntos sin completar una tarea, o completarla dos veces.
- Canjear sin saldo o dos veces.

En la app: se eliminan `AuthInterceptorTest`, `TokenAuthenticatorTest`,
`RemoteDataSourceTest` y `MoshiCodegenTest`; las 4 pruebas de repositorios se
reescriben contra el emulador o con fakes; el escáner va detrás de una interfaz
para probar la vinculación sin cámara.

## 7. Riesgos

| Riesgo | Mitigación |
|--------|-----------|
| Incompatibilidad de Kotlin con Firebase | Fase 0, antes de cualquier otro cambio |
| Reglas permisivas permiten inventar puntos | Pruebas negativas de la fase 2 |
| Escritura offline rechazada sin que el usuario lo note | Manejo de fallos y prueba en modo avión |
| Alguien fotografía el QR | Un solo uso, 10 minutos, el tutor ve si quedó vinculado |
| Gema sin Google Play Services | El escáner y Play Integrity no funcionarán; confirmar los dispositivos objetivo |
| Superar la cuota gratuita | Listeners acotados por zona y fecha; alertas de uso |
| Datos de menores | Guardar solo el nombre de la Gema y revisar la política de privacidad |
