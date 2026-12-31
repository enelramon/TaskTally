package com.sagrd.tasktally.data.mappers

import com.sagrd.tasktally.data.local.entidades.TransaccionEntity
import com.sagrd.tasktally.domain.models.Transaccion

fun TransaccionEntity.toTransaccionDomain() = Transaccion(
    transaccionId = transaccionId,
    remoteId = remoteId,
    gemaId = gemaId?.toString(),
    recompensaId = recompensaId?.toString(),
    precio = precio,
    fecha = fecha,
    isPendingCreate = isPendingCreate,
    isPendingUpdate = isPendingUpdate,
    isPendingDelete = isPendingDelete
)

fun Transaccion.toTransaccionEntity() = TransaccionEntity(
    transaccionId = transaccionId,
    remoteId = remoteId,
    gemaId = gemaId?.toIntOrNull(),
    recompensaId = recompensaId?.toIntOrNull(),
    precio = precio,
    fecha = fecha,
    isPendingCreate = isPendingCreate,
    isPendingUpdate = isPendingUpdate,
    isPendingDelete = isPendingDelete
)
