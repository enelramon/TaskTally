# Plan de migración: API REST a Firebase

Estado: **propuesta, sin implementar**. Basado en `master` (`6858f54`).

## 1. Objetivo y alcance

Eliminar la dependencia de la API `tasktallyapp.runasp.net` (C# + SQL Server) y usar:

- **Firebase Authentication** para registro, login y sesión.
- **Cloud Firestore** para datos, con su persistencia offline.
- **Security Rules** para la autorización y la integridad de los puntos.
- **App Check** (Play Integrity) para limitar clientes no legítimos.

No se necesita Firebase Storage: las imágenes son drawables incluidos en la app y
solo se guarda su nombre (`nombreImgVector`). Crashlytics queda fuera.

## 2. Decisiones pendientes

Cada una tiene una recomendación. El plan asume la recomendación mientras no se decida otra cosa.

| # | Pregunta | Recomendación |
|---|----------|---------------|
| D1 | ¿Hay usuarios y datos reales que conservar? | Si no los hay, omitir la fase 6. |
| D2 | ¿Se puede compartir el código de la API? | Necesario. Define cómo se generan las tareas de cada Gema, qué hace `repetir`, y qué pasa con los puntos al salir de una zona. |
| D3 | ¿Plan Spark (gratis) o Blaze? | Spark. El diseño no usa Cloud Functions, que requieren Blaze. |
| D4 | ¿Cómo entra un usuario sin email? | Ver 4.1. |
| D5 | ¿Mantener Room o usar solo la caché de Firestore? | Solo Firestore. Ver 3. |

## 3. Arquitectura objetivo

```
Screen -> ViewModel -> UseCase -> Repository (interfaz) -> Firestore / FirebaseAuth
                                                          (caché offline del SDK)
```

| Opción | A favor | En contra |
|--------|---------|-----------|
| **A. Solo Firestore (recomendada)** | Elimina DAOs, entidades, flags `isPending*`, `SyncWorker` y la reconciliación por título. | La caché solo contiene lo que ya se consultó. Las pruebas de repositorio pasan a usar el emulador. |
| B. Room + Firestore | Control total del modelo local. | Dos cachés y una sincronización propia que mantener. |

Se conservan `presentation/`, los casos de uso y el patrón de repositorios.

## 4. Diseño

### 4.1 Autenticación

Hoy se entra con usuario y contraseña, y el email es opcional. Firebase Auth con
contraseña exige un email.

Recomendación:

- **Mentor:** email real obligatorio. Permite recuperar la contraseña.
- **Gema:** usuario y contraseña. La app construye un email interno
  `usuario@<dominio propio>`, lo que además garantiza que el usuario sea único.
- El campo de login acepta ambos: si contiene `@` es un email.

Costos de esta opción: los Mentores pasan a entrar con email, y una Gema que
olvide su contraseña **no puede recuperarla** desde la app.

El UID de Firebase es el único identificador de propiedad. El rol se guarda en
`usuarios/{uid}` y las reglas impiden cambiarlo.

### 4.2 Modelo de datos

```
usuarios/{uid}                        nombre, rol, zonaId
codigosZona/{codigo}                  zonaId
zonas/{zonaId}                        nombre, mentorUid, codigo
  miembros/{uid}                      nombre, puntosDisponibles, puntosGastados, activo, ultimaOperacion
  plantillasTarea/{plantillaId}       titulo, descripcion, puntos, dias, repetir, imagen
  tareas/{plantillaId_uid_fecha}      plantillaId, gemaUid, fecha, estado, puntos
  recompensas/{recompensaId}          titulo, descripcion, precio, disponible, imagen
  canjes/{recompensaId_uid}           gemaUid, recompensaId, precio, fecha
```

- Los IDs compuestos hacen que generar una tarea o canjear dos veces no duplique datos.
- Las tareas diarias las genera el cliente de la Gema al abrir la pantalla, a
  partir de las plantillas. Así no hace falta un proceso programado en el
  servidor. Este punto depende de D2.

### 4.3 Puntos y operaciones offline

[Las transacciones de Firestore fallan sin conexión](https://firebase.google.com/docs/firestore/manage-data/transactions).
Por eso completar y canjear usan **batched writes**, que se encolan offline, y las
reglas validan el resultado con `getAfter()`.

| Operación | El batch escribe | La regla exige |
|-----------|------------------|----------------|
| Completar tarea | `tareas/{id}.estado` y `miembros/{uid}` | Tarea propia, no completada antes; el saldo sube exactamente `tarea.puntos`. |
| Canjear | crear `canjes/{id}` y actualizar `miembros/{uid}` | El canje no existe; precio igual al de la recompensa; el saldo baja ese precio y queda `>= 0`. |

`miembros/{uid}.ultimaOperacion` guarda el ID de la tarea o del canje para que la
regla sepa qué documento verificar. Boceto para completar una tarea (sin probar;
la fase 2 lo valida en el emulador):

```
match /zonas/{z}/miembros/{uid} {
  allow update: if request.auth.uid == uid
    && request.resource.data.diff(resource.data).affectedKeys()
         .hasOnly(['puntosDisponibles', 'ultimaOperacion'])
    && get(/databases/$(database)/documents/zonas/$(z)/tareas/$(request.resource.data.ultimaOperacion))
         .data.estado != 'completada'
    && getAfter(/databases/$(database)/documents/zonas/$(z)/tareas/$(request.resource.data.ultimaOperacion))
         .data.estado == 'completada'
    && request.resource.data.puntosDisponibles - resource.data.puntosDisponibles
         == get(/databases/$(database)/documents/zonas/$(z)/tareas/$(request.resource.data.ultimaOperacion))
              .data.puntos;
}
```

La regla de `tareas` debe exigir lo inverso: que una tarea solo pase a
`completada` si en el mismo batch sube el saldo, y que `puntos` coincida con la
plantilla al crearla.

Reglas de implementación:

- No hacer `await()` sobre escrituras: offline no terminan hasta que responde el servidor.
- Observar el fallo de cada escritura. Si las reglas la rechazan al reconectar, el
  SDK revierte el cambio local y la app debe mostrarlo en `userMessage`.
- Al cerrar sesión, esperar `waitForPendingWrites()` (avisando si no hay red) y
  limpiar la persistencia para no mezclar usuarios.

La alternativa es validar en Cloud Functions: reglas más simples, pero requiere
Blaze y canjear no funcionaría offline.

Con este diseño el niño sigue pudiendo marcar como completada una tarea que no
hizo, igual que hoy. Las reglas protegen los montos, no la veracidad.

### 4.4 Zonas

- Registrar un Mentor crea en un batch el usuario, la zona y su código.
- El código se genera con `SecureRandom`, 8 caracteres.
- `codigosZona` permite `get` a usuarios autenticados y **prohíbe `list`**.
- Unirse a una zona crea `miembros/{uid}` incluyendo el código; la regla comprueba
  que corresponde a esa zona.
- Regenerar el código borra el anterior y crea el nuevo en el mismo batch.
- Salir de una zona marca `activo = false`. El tratamiento de puntos depende de D2.

### 4.5 Mapeo de endpoints

| Endpoint actual | Reemplazo |
|-----------------|-----------|
| `auth/login`, `auth/register` | `signInWithEmailAndPassword`, `createUserWithEmailAndPassword` + documento de usuario |
| `auth/refresh`, `auth/logout`, `auth/me` | SDK de Auth (`signOut`, `currentUser`) |
| `auth/assign-role` | Campo `rol` al registrar |
| `Gemas/join-zone`, `leave-zone` | Batch sobre `miembros` y `usuarios` |
| `Gemas/{id}/tareas`, `recompensas` | Listeners |
| `tareas/bulk-update-estado` | Batch de 4.3 |
| `canjear-recompensa` | Batch de 4.3 |
| `Mentors/{id}/tareas-recompensas` | Listeners |
| `Mentors/tareas/bulk`, `recompensas/bulk` | Escrituras directas sobre `plantillasTarea` y `recompensas` |
| `zone/update-code`, `zone/name` | Batch / update sobre `zonas` |
| `Zones/{id}/info` (ambos) | Listener de `zonas/{id}` y `miembros` |

## 5. Fases

Cada fase es uno o más PRs a `master` con el CI en verde. Firebase se desarrolla
detrás de un flag de build (`USE_FIREBASE`, apagado) hasta el corte: no se pueden
mezclar backends en una misma sesión, porque las reglas dependen de Firebase Auth.

### Fase 0. Preparación y prueba de compatibilidad
- Crear proyectos Firebase de desarrollo y producción.
- Añadir `google-services.json` y decidir si va al repo o a un secreto del CI. No
  es una credencial, pero conviene restringir la API key.
- **Verificar la versión de Kotlin.** El proyecto usa 2.0.21 y las versiones
  recientes de Firebase se compilan con Kotlin más nuevo
  ([ejemplo de un proyecto que tuvo que actualizar](https://github.com/alexandreffaria/tem-sinal/pull/240)).
  Elegir entre fijar un BoM compatible o actualizar Kotlin, KSP y Hilt en un PR aparte.
- Usar los módulos principales: [los `-ktx` ya no se publican](https://firebase.google.com/docs/android/kotlin-migration).
- Confirmar que Auth acepta el dominio interno de 4.1.

**Salida:** `assembleDebug` y `assembleRelease` pasan con Auth y Firestore añadidos.

### Fase 1. IDs de `Int` a `String`
- Cambiar `userId`, `gemaId`, `mentorId`, `zoneId` y `remoteId` a `String` en
  dominio y presentación, convirtiendo en los mappers mientras siga la API.
- Es el cambio más extenso: 66 archivos de `main` declaran estos IDs como `Int`.

**Salida:** la app se comporta igual contra la API actual.

### Fase 2. Reglas de seguridad y emulador
- `firestore.rules`, `firestore.indexes.json`, `firebase.json`.
- Carpeta `firestore-tests/` con `@firebase/rules-unit-testing`.
- Añadir el job `firestore-rules` al CI (JDK 21, Node 22). Es el job que se omitió
  en el PR #2; ahora sí aplica.

**Salida:** pruebas que demuestran que se rechaza: leer otra zona, listar códigos,
cambiar de rol, sumar puntos sin completar, completar dos veces, canjear sin
saldo y canjear dos veces.

### Fase 3. Autenticación
- `FirebaseAuthRepositoryImpl` detrás de `AuthRepository`.
- `UserData` sale de `FirebaseAuth` + `usuarios/{uid}` + `miembros/{uid}`.
- Quitar `getAccessToken()` de la interfaz.
- Actualizar `RegisterUseCase` (email obligatorio para Mentor) y la pantalla de registro.

**Salida:** registro, login, logout y sesión persistente funcionan contra el emulador.

### Fase 4. Datos
En este orden: zonas, plantillas y recompensas (Mentor), tareas y canjes (Gema).
- Implementaciones Firestore de `ZonaRepository`, `MentorRepository`, `GemaRepository`.
- Listeners expuestos como `Flow` con `callbackFlow` y `awaitClose`.
- Quitar de las interfaces `postPending*`, `get*Remote` y `SyncSummary`.
- Mapear documentos con funciones explícitas, sin `toObject()`: con R8 activo la
  reflexión exige reglas `keep`.

**Salida:** los flujos de Mentor y Gema funcionan con el flag encendido, incluido
completar y canjear en modo avión y reconectar.

### Fase 5. Corte y limpieza
Encender el flag, probar en dispositivo y, en un PR posterior, borrar:

- `data/remote/` completo (APIs, DTOs, interceptores, `SafeApiCall`, `sync/`).
- `data/local/` completo, `data/mappers/` de DTO/entidad y `AuthPreferencesManager`.
- `ApiModule`, `DatabaseModule`, `SyncScheduler`, `TriggerSyncUseCase`.
- Configuración de WorkManager en `TaskTallyApplication` y en el manifest.
- Dependencias: Retrofit, Moshi, OkHttp, Room, WorkManager, `hilt-work`, startup, DataStore.
- El flag `USE_FIREBASE`.

Activar App Check en modo monitoreo y exigirlo cuando el tráfico legítimo pase.
Actualizar `android-kotlin-dev.md` y el README: hoy describen Room, Retrofit y la
API, y quedarían contradiciendo el código.

### Fase 6. Migración de datos (solo si D1 es sí)
1. Exportar SQL Server.
2. Importar usuarios con `auth:import`, conservando una tabla `id antiguo -> UID`.
   Las contraseñas solo se conservan si el hash de la API usa un
   [algoritmo admitido](https://firebase.google.com/docs/cli/auth-import)
   en un formato convertible. Si no, hay que restablecerlas, y las Gemas sin
   email real necesitarán un script administrativo.
3. Cargar Firestore con un script Admin SDK repetible y probado primero en desarrollo.
4. Congelar la API, pedir a los usuarios sincronizar antes de actualizar (los
   cambios pendientes en Room se pierden), migrar y publicar.
5. Mantener la API en solo lectura un periodo de reversa.

## 6. Pruebas

| Hoy | Después |
|-----|---------|
| `AuthInterceptorTest`, `TokenAuthenticatorTest`, `RemoteDataSourceTest`, `MoshiCodegenTest` | Se eliminan |
| 4 pruebas de repositorios | Se reescriben contra el emulador o con fakes |
| Pruebas de ViewModels, UI y navegación | Se adaptan al tipo de ID |
| Sin pruebas de autorización | `firestore-tests/` |

## 7. Riesgos

| Riesgo | Mitigación |
|--------|-----------|
| Incompatibilidad de Kotlin con Firebase | Fase 0, antes de cualquier otro cambio |
| Lógica del servidor desconocida | Resolver D2 antes de la fase 4 |
| Reglas permisivas permiten inventar puntos | Pruebas negativas de la fase 2 |
| Escritura offline rechazada sin que el usuario lo note | Manejo de fallos y prueba en modo avión |
| Fuerza bruta de códigos de zona | 8 caracteres, sin `list`, App Check |
| Superar la cuota gratuita | Listeners acotados por zona y fecha; alertas de uso |
| Datos de menores | Guardar lo mínimo y revisar la política de privacidad antes de publicar |

La reversa antes de la fase 5 consiste en apagar el flag. Después del corte, lo
escrito en Firestore no vuelve a SQL Server.
