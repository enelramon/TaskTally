package com.sagrd.tasktally.data.remote.DTOs.gema.recompensa

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class CanjearRecompensaRequest(
    @Json(name = "gemaId") val gemaId: Int,
    @Json(name = "recompensaId") val recompensaId: Int
)