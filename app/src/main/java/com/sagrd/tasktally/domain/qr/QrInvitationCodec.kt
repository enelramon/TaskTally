package com.sagrd.tasktally.domain.qr

import com.sagrd.tasktally.domain.models.QrInvitationPayload
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** Formato del QR: `{"v":1,"z":"<zonaId>","g":"<gemaId>","t":"<token>"}`. */
object QrInvitationCodec {
    const val MENSAJE_INVALIDO = "El código QR no corresponde a una invitación de TaskTally."
    private const val VERSION = 1

    fun encode(payload: QrInvitationPayload): String = buildJsonObject {
        put("v", VERSION)
        put("z", payload.zonaId)
        put("g", payload.gemaId)
        put("t", payload.token)
    }.toString()

    /** Devuelve `null` si el texto no es una invitación válida. */
    fun parse(texto: String): QrInvitationPayload? {
        val json = runCatching { Json.parseToJsonElement(texto) as? JsonObject }.getOrNull()
            ?: return null
        if ((json["v"] as? JsonPrimitive)?.intOrNull != VERSION) return null
        fun campo(nombre: String): String? = (json[nombre] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.takeIf { valor -> valor.isNotEmpty() && valor.none { it == '/' || it.isWhitespace() } }
        val zonaId = campo("z") ?: return null
        val gemaId = campo("g") ?: return null
        val token = campo("t")?.takeIf { it.length in 16..64 } ?: return null
        return QrInvitationPayload(zonaId, gemaId, token)
    }
}
