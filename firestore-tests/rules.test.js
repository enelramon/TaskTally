/**
 * Pruebas de Security Rules de TaskTally contra el Firestore Emulator.
 * Cubre la matriz de la sección 10.1 del diseño: acceso cruzado, invitaciones,
 * revocación, rol, integridad de puntos al completar, alcance de ejecución,
 * integridad de canjes, esquema estricto y casos positivos.
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, deleteDoc, writeBatch, serverTimestamp, Timestamp, collection, getDocs } = require('firebase/firestore');

const PROJECT_ID = 'tasktally-test';
const RULES = fs.readFileSync(path.resolve(__dirname, '../firestore.rules'), 'utf8');

const TUTOR_UID = 'tutor-uid-1';
const TUTOR2_UID = 'tutor-uid-2';
const GEMA_UID = 'gema-uid-1';     // dispositivo anónimo vinculado
const GEMA2_UID = 'gema-uid-2';
const ZONA = 'zona1';
const ZONA2 = 'zona2';
const GEMA_ID = 'gemaA';
const GEMA_ID_2 = 'gemaB';

let testEnv;

// Día epoch de hoy (UTC), igual que hoyUtc() en las reglas.
const HOY = Math.floor(Date.now() / 86400000);

function tutorCtx(env, uid = TUTOR_UID) {
  return env.authenticatedContext(uid, { firebase: { sign_in_provider: 'password' } });
}
function gemaCtx(env, uid = GEMA_UID) {
  return env.authenticatedContext(uid, { firebase: { sign_in_provider: 'anonymous' } });
}

// Siembra datos base con reglas desactivadas (contexto privilegiado).
async function seed(env) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = Timestamp.now();
    await setDoc(doc(db, 'usuarios', TUTOR_UID), { nombre: 'Ana', zonaId: ZONA, createdAt: now, updatedAt: now });
    await setDoc(doc(db, 'zonas', ZONA), { nombre: 'Zona de Ana', mentorUid: TUTOR_UID, schemaVersion: 1, createdAt: now, updatedAt: now });
    await setDoc(doc(db, 'zonas', ZONA2), { nombre: 'Zona de Beto', mentorUid: TUTOR2_UID, schemaVersion: 1, createdAt: now, updatedAt: now });
    // Gema A: vinculada al dispositivo GEMA_UID, activa.
    await setDoc(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), {
      nombre: 'Gema Uno', dispositivoUid: GEMA_UID, puntosDisponibles: 50, puntosGastados: 0,
      activo: true, ultimaOperacionTipo: null, ultimaOperacionId: null, createdAt: now, updatedAt: now,
    });
    // Gema B: otra gema de la misma zona, vinculada a GEMA2_UID.
    await setDoc(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID_2), {
      nombre: 'Gema Dos', dispositivoUid: GEMA2_UID, puntosDisponibles: 10, puntosGastados: 0,
      activo: true, ultimaOperacionTipo: null, ultimaOperacionId: null, createdAt: now, updatedAt: now,
    });
    await setDoc(doc(db, 'vinculos', GEMA_UID), { zonaId: ZONA, gemaId: GEMA_ID, token: 'seed', createdAt: now });
    await setDoc(doc(db, 'vinculos', GEMA2_UID), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'seed', createdAt: now });
    // Tareas
    await setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tareaDiaria'), {
      titulo: 'Tender la cama', descripcion: '', puntos: 10, alcance: 'cada_gema',
      periodicidad: 'diaria', diasSemana: [], activa: true, imagen: null, createdAt: now, updatedAt: now,
    });
    await setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tareaCompartida'), {
      titulo: 'Sacar basura', descripcion: '', puntos: 20, alcance: 'compartida',
      periodicidad: 'diaria', diasSemana: [], activa: true, imagen: null, createdAt: now, updatedAt: now,
    });
    await setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tareaInactiva'), {
      titulo: 'Vieja', descripcion: '', puntos: 5, alcance: 'cada_gema',
      periodicidad: 'diaria', diasSemana: [], activa: false, imagen: null, createdAt: now, updatedAt: now,
    });
    // Recompensa
    await setDoc(doc(db, 'zonas', ZONA, 'recompensas', 'recompensaA'), {
      titulo: 'Helado', descripcion: '', precio: 30, disponible: true, imagen: null, createdAt: now, updatedAt: now,
    });
    await setDoc(doc(db, 'zonas', ZONA, 'recompensas', 'recompensaNo'), {
      titulo: 'Agotada', descripcion: '', precio: 15, disponible: false, imagen: null, createdAt: now, updatedAt: now,
    });
  });
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: RULES, host: '127.0.0.1', port: 8080 },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await seed(testEnv);
});

// ---------------------------------------------------------------------------
// 1. Acceso cruzado entre zonas
// ---------------------------------------------------------------------------
describe('1. Acceso cruzado entre zonas', () => {
  it('tutor no lee una zona ajena', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertFails(getDoc(doc(db, 'zonas', ZONA2)));
  });
  it('tutor no escribe tareas en zona ajena', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA2, 'tareas', 'x'), {
      titulo: 'X', descripcion: '', puntos: 1, alcance: 'cada_gema',
      periodicidad: 'diaria', diasSemana: [], activa: true, imagen: null,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
  it('tutor dueño sí lee su zona', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertSucceeds(getDoc(doc(db, 'zonas', ZONA)));
  });
});

// ---------------------------------------------------------------------------
// 2. Invitaciones
// ---------------------------------------------------------------------------
describe('2. Invitaciones', () => {
  it('list denegado (anti-enumeración)', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(getDocs(collection(db, 'invitaciones')));
  });
  it('tutor crea invitación válida de su zona', async () => {
    const db = tutorCtx(testEnv).firestore();
    const expira = Timestamp.fromMillis(Date.now() + 10 * 60 * 1000);
    await assertSucceeds(setDoc(doc(db, 'invitaciones', 'tok1'), {
      zonaId: ZONA, gemaId: GEMA_ID, expiraEn: expira, createdAt: serverTimestamp(),
    }));
  });
  it('tutor no crea invitación con expiración > 15 min', async () => {
    const db = tutorCtx(testEnv).firestore();
    const expira = Timestamp.fromMillis(Date.now() + 20 * 60 * 1000);
    await assertFails(setDoc(doc(db, 'invitaciones', 'tokLargo'), {
      zonaId: ZONA, gemaId: GEMA_ID, expiraEn: expira, createdAt: serverTimestamp(),
    }));
  });
  it('tutor no crea invitación de zona ajena', async () => {
    const db = tutorCtx(testEnv).firestore();
    const expira = Timestamp.fromMillis(Date.now() + 10 * 60 * 1000);
    await assertFails(setDoc(doc(db, 'invitaciones', 'tokAjeno'), {
      zonaId: ZONA2, gemaId: GEMA_ID, expiraEn: expira, createdAt: serverTimestamp(),
    }));
  });
});

// ---------------------------------------------------------------------------
// 2b/9. Vinculación QR (batch atómico de un solo uso)
// ---------------------------------------------------------------------------
describe('2b. Vinculación QR atómica', () => {
  async function crearInvitacion(token, gemaId = GEMA_ID, zonaId = ZONA, minutos = 10) {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'invitaciones', token), {
        zonaId, gemaId, expiraEn: Timestamp.fromMillis(Date.now() + minutos * 60000), createdAt: Timestamp.now(),
      });
    });
  }

  it('Gema vincula con batch válido (crea vinculo, set dispositivoUid, borra invitación)', async () => {
    await crearInvitacion('tokOk', GEMA_ID_2);
    const nuevoUid = 'nuevo-dispositivo';
    const db = testEnv.authenticatedContext(nuevoUid, { firebase: { sign_in_provider: 'anonymous' } }).firestore();
    const batch = writeBatch(db);
    batch.set(doc(db, 'vinculos', nuevoUid), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'tokOk', createdAt: serverTimestamp() });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID_2), { dispositivoUid: nuevoUid, updatedAt: serverTimestamp() });
    batch.delete(doc(db, 'invitaciones', 'tokOk'));
    await assertSucceeds(batch.commit());
  });

  it('falla si no borra la invitación en el mismo batch', async () => {
    await crearInvitacion('tokSinBorrar', GEMA_ID_2);
    const nuevoUid = 'disp2';
    const db = testEnv.authenticatedContext(nuevoUid, { firebase: { sign_in_provider: 'anonymous' } }).firestore();
    const batch = writeBatch(db);
    batch.set(doc(db, 'vinculos', nuevoUid), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'tokSinBorrar', createdAt: serverTimestamp() });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID_2), { dispositivoUid: nuevoUid, updatedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });

  it('falla con invitación vencida', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'invitaciones', 'tokVenc'), {
        zonaId: ZONA, gemaId: GEMA_ID_2, expiraEn: Timestamp.fromMillis(Date.now() - 1000), createdAt: Timestamp.now(),
      });
    });
    const nuevoUid = 'disp3';
    const db = testEnv.authenticatedContext(nuevoUid, { firebase: { sign_in_provider: 'anonymous' } }).firestore();
    const batch = writeBatch(db);
    batch.set(doc(db, 'vinculos', nuevoUid), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'tokVenc', createdAt: serverTimestamp() });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID_2), { dispositivoUid: nuevoUid, updatedAt: serverTimestamp() });
    batch.delete(doc(db, 'invitaciones', 'tokVenc'));
    await assertFails(batch.commit());
  });

  it('falla si el token no existe', async () => {
    const nuevoUid = 'disp4';
    const db = testEnv.authenticatedContext(nuevoUid, { firebase: { sign_in_provider: 'anonymous' } }).firestore();
    const batch = writeBatch(db);
    batch.set(doc(db, 'vinculos', nuevoUid), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'inexistente', createdAt: serverTimestamp() });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID_2), { dispositivoUid: nuevoUid, updatedAt: serverTimestamp() });
    batch.delete(doc(db, 'invitaciones', 'inexistente'));
    await assertFails(batch.commit());
  });
});

// ---------------------------------------------------------------------------
// 3. Revocación
// ---------------------------------------------------------------------------
describe('3. Revocación de acceso de Gema', () => {
  it('dispositivo desvinculado no lee la zona como Gema vigente (update rechazado)', async () => {
    // GEMA_ID está vinculada a GEMA_UID; un uid distinto no es vigente.
    const db = testEnv.authenticatedContext('uid-viejo', { firebase: { sign_in_provider: 'anonymous' } }).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'ejecuciones', `tareaDiaria_${HOY}_${GEMA_ID}`), {
      tareaId: 'tareaDiaria', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 10, updatedAt: serverTimestamp(),
    }));
  });
  it('Gema inactiva no puede completar', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'zonas', ZONA, 'gemas', GEMA_ID), { activo: false });
    });
    const db = gemaCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'ejecuciones', `tareaDiaria_${HOY}_${GEMA_ID}`), {
      tareaId: 'tareaDiaria', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 10, updatedAt: serverTimestamp(),
    }));
  });
});

// ---------------------------------------------------------------------------
// 4. Autorización por rol
// ---------------------------------------------------------------------------
describe('4. Rol: la Gema no administra', () => {
  it('Gema no crea tareas', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'tareas', 'nueva'), {
      titulo: 'X', descripcion: '', puntos: 1, alcance: 'cada_gema',
      periodicidad: 'diaria', diasSemana: [], activa: true, imagen: null,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
  it('Gema no crea recompensas', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'recompensas', 'nueva'), {
      titulo: 'X', descripcion: '', precio: 1, disponible: true, imagen: null,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
  it('Gema no crea ni modifica otras Gemas', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'gemas', 'gemaNueva'), {
      nombre: 'Intrusa', dispositivoUid: null, puntosDisponibles: 0, puntosGastados: 0,
      activo: true, ultimaOperacionTipo: null, ultimaOperacionId: null,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
});

// ---------------------------------------------------------------------------
// 5. Integridad de puntos al completar
// ---------------------------------------------------------------------------
describe('5. Integridad de puntos al completar', () => {
  function batchCompletar(db, { ejecId, tareaId, periodo, puntos, gemaId = GEMA_ID, deltaPuntos }) {
    const batch = writeBatch(db);
    batch.set(doc(db, 'zonas', ZONA, 'ejecuciones', ejecId), {
      tareaId, periodo, gemaId, estado: 'completada', puntos, updatedAt: serverTimestamp(),
    });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', gemaId), {
      puntosDisponibles: 50 + (deltaPuntos === undefined ? puntos : deltaPuntos),
      ultimaOperacionTipo: 'completar', ultimaOperacionId: ejecId, updatedAt: serverTimestamp(),
    });
    return batch.commit();
  }

  it('completar válido (cada_gema) suma los puntos exactos', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertSucceeds(batchCompletar(db, {
      ejecId: `tareaDiaria_${HOY}_${GEMA_ID}`, tareaId: 'tareaDiaria', periodo: HOY, puntos: 10,
    }));
  });
  it('sumar puntos sin crear la ejecución es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(updateDoc(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), {
      puntosDisponibles: 999, ultimaOperacionTipo: 'completar', ultimaOperacionId: 'fantasma', updatedAt: serverTimestamp(),
    }));
  });
  it('delta de puntos distinto a tarea.puntos es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(batchCompletar(db, {
      ejecId: `tareaDiaria_${HOY}_${GEMA_ID}`, tareaId: 'tareaDiaria', periodo: HOY, puntos: 10, deltaPuntos: 100,
    }));
  });
  it('periodo futuro (> hoy + 1) es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    const fut = HOY + 5;
    await assertFails(batchCompletar(db, {
      ejecId: `tareaDiaria_${fut}_${GEMA_ID}`, tareaId: 'tareaDiaria', periodo: fut, puntos: 10,
    }));
  });
  it('periodo vencido (> 7 días) es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    const viejo = HOY - 30;
    await assertFails(batchCompletar(db, {
      ejecId: `tareaDiaria_${viejo}_${GEMA_ID}`, tareaId: 'tareaDiaria', periodo: viejo, puntos: 10,
    }));
  });
  it('tarea inactiva es rechazada', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(batchCompletar(db, {
      ejecId: `tareaInactiva_${HOY}_${GEMA_ID}`, tareaId: 'tareaInactiva', periodo: HOY, puntos: 5,
    }));
  });
});

// ---------------------------------------------------------------------------
// 6. Alcance de ejecución
// ---------------------------------------------------------------------------
describe('6. Alcance de ejecución', () => {
  it('id con formato de compartida para tarea cada_gema es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    const batch = writeBatch(db);
    const ejecId = `tareaDiaria_${HOY}`; // falta _gemaId
    batch.set(doc(db, 'zonas', ZONA, 'ejecuciones', ejecId), {
      tareaId: 'tareaDiaria', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 10, updatedAt: serverTimestamp(),
    });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), {
      puntosDisponibles: 60, ultimaOperacionTipo: 'completar', ultimaOperacionId: ejecId, updatedAt: serverTimestamp(),
    });
    await assertFails(batch.commit());
  });
  it('completar compartida con id correcto es válido', async () => {
    const db = gemaCtx(testEnv).firestore();
    const batch = writeBatch(db);
    const ejecId = `tareaCompartida_${HOY}`;
    batch.set(doc(db, 'zonas', ZONA, 'ejecuciones', ejecId), {
      tareaId: 'tareaCompartida', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 20, updatedAt: serverTimestamp(),
    });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), {
      puntosDisponibles: 70, ultimaOperacionTipo: 'completar', ultimaOperacionId: ejecId, updatedAt: serverTimestamp(),
    });
    await assertSucceeds(batch.commit());
  });
  it('compartida ya completada no se vuelve a completar (estado terminal)', async () => {
    const ejecId = `tareaCompartida_${HOY}`;
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'zonas', ZONA, 'ejecuciones', ejecId), {
        tareaId: 'tareaCompartida', periodo: HOY, gemaId: GEMA_ID_2, estado: 'completada', puntos: 20, updatedAt: Timestamp.now(),
      });
    });
    const db = gemaCtx(testEnv).firestore();
    await assertFails(updateDoc(doc(db, 'zonas', ZONA, 'ejecuciones', ejecId), {
      tareaId: 'tareaCompartida', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 20, updatedAt: serverTimestamp(),
    }));
  });
});

// ---------------------------------------------------------------------------
// 7. Integridad de canjes
// ---------------------------------------------------------------------------
describe('7. Integridad de canjes', () => {
  function batchCanjear(db, { canjeId, recompensaId, precio, gemaId = GEMA_ID, disp, gast }) {
    const batch = writeBatch(db);
    batch.set(doc(db, 'zonas', ZONA, 'canjes', canjeId), {
      gemaId, recompensaId, precio, fecha: serverTimestamp(),
    });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', gemaId), {
      puntosDisponibles: disp, puntosGastados: gast,
      ultimaOperacionTipo: 'canje', ultimaOperacionId: canjeId, updatedAt: serverTimestamp(),
    });
    return batch.commit();
  }

  it('canje válido descuenta y acumula gastados', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertSucceeds(batchCanjear(db, {
      canjeId: 'canje1', recompensaId: 'recompensaA', precio: 30, disp: 20, gast: 30,
    }));
  });
  it('canje repetible: dos canjes en operaciones distintas con saldo', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertSucceeds(batchCanjear(db, { canjeId: 'c1', recompensaId: 'recompensaA', precio: 30, disp: 20, gast: 30 }));
    // segundo canje tras recargar saldo por regla disabled (simula estado previo)
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'zonas', ZONA, 'gemas', GEMA_ID), { puntosDisponibles: 60, puntosGastados: 30 });
    });
    const db2 = gemaCtx(testEnv).firestore();
    await assertSucceeds(batchCanjear(db2, { canjeId: 'c2', recompensaId: 'recompensaA', precio: 30, disp: 30, gast: 60 }));
  });
  it('saldo negativo rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    // Gema B solo tiene 10 puntos; canje de 30 dejaría negativo.
    await assertFails(batchCanjear(db, {
      canjeId: 'cNeg', recompensaId: 'recompensaA', precio: 30, gemaId: GEMA_ID_2, disp: -20, gast: 30,
    }));
  });
  it('no incrementar puntosGastados igual al precio es rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(batchCanjear(db, {
      canjeId: 'cGast', recompensaId: 'recompensaA', precio: 30, disp: 20, gast: 5,
    }));
  });
  it('recompensa no disponible rechazada', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(batchCanjear(db, {
      canjeId: 'cNo', recompensaId: 'recompensaNo', precio: 15, disp: 35, gast: 15,
    }));
  });
  it('precio alterado rechazado', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertFails(batchCanjear(db, {
      canjeId: 'cPrecio', recompensaId: 'recompensaA', precio: 5, disp: 45, gast: 5,
    }));
  });
});

// ---------------------------------------------------------------------------
// 8. Esquema estricto
// ---------------------------------------------------------------------------
describe('8. Esquema estricto', () => {
  it('campo desconocido en tarea rechazado', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tx'), {
      titulo: 'X', descripcion: '', puntos: 1, alcance: 'cada_gema', periodicidad: 'diaria',
      diasSemana: [], activa: true, imagen: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
      campoRaro: 'intruso',
    }));
  });
  it('título que supera 100 caracteres rechazado', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tLargo'), {
      titulo: 'a'.repeat(101), descripcion: '', puntos: 1, alcance: 'cada_gema', periodicidad: 'diaria',
      diasSemana: [], activa: true, imagen: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
  it('puntos fuera de rango rechazado', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertFails(setDoc(doc(db, 'zonas', ZONA, 'tareas', 'tPuntos'), {
      titulo: 'X', descripcion: '', puntos: 0, alcance: 'cada_gema', periodicidad: 'diaria',
      diasSemana: [], activa: true, imagen: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
});

// ---------------------------------------------------------------------------
// 9. Casos positivos adicionales
// ---------------------------------------------------------------------------
describe('9. Casos positivos', () => {
  it('tutor crea una tarea válida', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertSucceeds(setDoc(doc(db, 'zonas', ZONA, 'tareas', 'nuevaOk'), {
      titulo: 'Leer 20 min', descripcion: 'Lectura diaria', puntos: 15, alcance: 'cada_gema',
      periodicidad: 'diaria', diasSemana: [], activa: true, imagen: null,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });
  it('tutor desvincula una Gema (dispositivoUid = null)', async () => {
    const db = tutorCtx(testEnv).firestore();
    await assertSucceeds(updateDoc(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), {
      dispositivoUid: null, updatedAt: serverTimestamp(),
    }));
  });
  it('Gema lee las tareas de su zona', async () => {
    const db = gemaCtx(testEnv).firestore();
    await assertSucceeds(getDocs(collection(db, 'zonas', ZONA, 'tareas')));
  });
});

// ---------------------------------------------------------------------------
// 10. Regresiones de seguridad (H1 a H4)
// ---------------------------------------------------------------------------
describe('10. Huecos corregidos', () => {
  const extrano = () => testEnv.authenticatedContext('extrano', { firebase: { sign_in_provider: 'anonymous' } }).firestore();

  async function sembrar(ruta, datos) {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), ...ruta), datos);
    });
  }

  it('H1: un anónimo sin invitación no puede apropiarse de una Gema', async () => {
    await assertFails(updateDoc(doc(extrano(), 'zonas', ZONA, 'gemas', GEMA_ID), {
      dispositivoUid: 'extrano', updatedAt: serverTimestamp(),
    }));
  });

  it('H1: la invitación de una Gema no sirve para tomar otra', async () => {
    await sembrar(['invitaciones', 'tokB'], {
      zonaId: ZONA, gemaId: GEMA_ID_2, expiraEn: Timestamp.fromMillis(Date.now() + 600000), createdAt: Timestamp.now(),
    });
    const db = extrano();
    const batch = writeBatch(db);
    batch.set(doc(db, 'vinculos', 'extrano'), { zonaId: ZONA, gemaId: GEMA_ID_2, token: 'tokB', createdAt: serverTimestamp() });
    batch.update(doc(db, 'zonas', ZONA, 'gemas', GEMA_ID), { dispositivoUid: 'extrano', updatedAt: serverTimestamp() });
    batch.delete(doc(db, 'invitaciones', 'tokB'));
    await assertFails(batch.commit());
  });

  it('un anónimo no puede borrar invitaciones ajenas', async () => {
    await sembrar(['invitaciones', 'tokC'], {
      zonaId: ZONA, gemaId: GEMA_ID, expiraEn: Timestamp.fromMillis(Date.now() + 600000), createdAt: Timestamp.now(),
    });
    await assertFails(deleteDoc(doc(extrano(), 'invitaciones', 'tokC')));
  });

  it('H2: una tarea ya completada no se vuelve a cobrar', async () => {
    const ejecId = `tareaDiaria_${HOY}_${GEMA_ID}`;
    await sembrar(['zonas', ZONA, 'ejecuciones', ejecId], {
      tareaId: 'tareaDiaria', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 10, updatedAt: Timestamp.now(),
    });
    await assertFails(updateDoc(doc(gemaCtx(testEnv).firestore(), 'zonas', ZONA, 'gemas', GEMA_ID), {
      puntosDisponibles: 60, ultimaOperacionTipo: 'completar', ultimaOperacionId: ejecId, updatedAt: serverTimestamp(),
    }));
  });

  it('H2: no se puede marcar completada sin cobrar en el mismo batch', async () => {
    const ejecId = `tareaCompartida_${HOY}`;
    await assertFails(setDoc(doc(gemaCtx(testEnv).firestore(), 'zonas', ZONA, 'ejecuciones', ejecId), {
      tareaId: 'tareaCompartida', periodo: HOY, gemaId: GEMA_ID, estado: 'completada', puntos: 20, updatedAt: serverTimestamp(),
    }));
  });

  it('H3: no se puede crear un canje sin descontar el saldo', async () => {
    await assertFails(setDoc(doc(gemaCtx(testEnv).firestore(), 'zonas', ZONA, 'canjes', 'gratis'), {
      gemaId: GEMA_ID, recompensaId: 'recompensaA', precio: 30, fecha: serverTimestamp(),
    }));
  });

  it('H4: un anónimo sin vínculo no lee la zona', async () => {
    const db = extrano();
    await assertFails(getDoc(doc(db, 'zonas', ZONA)));
    await assertFails(getDocs(collection(db, 'zonas', ZONA, 'gemas')));
    await assertFails(getDocs(collection(db, 'zonas', ZONA, 'tareas')));
  });

  it('H4: un teléfono desvinculado deja de leer', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'zonas', ZONA, 'gemas', GEMA_ID), { dispositivoUid: null });
    });
    await assertFails(getDoc(doc(gemaCtx(testEnv).firestore(), 'zonas', ZONA, 'gemas', GEMA_ID)));
  });
});
