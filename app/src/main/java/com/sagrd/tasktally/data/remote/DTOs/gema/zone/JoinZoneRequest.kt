package com.sagrd.tasktally.data.remote.DTOs.gema.zone

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class JoinZoneRequest(
    @field:Json(name = "gemaId") val gemaId: Int,
    @field:Json(name = "zoneCode") val zoneCode: String
)

@JsonClass(generateAdapter = true)
data class JoinZoneResponse(
    @field:Json(name = "zoneId") val zoneId: Int? = null,
    @field:Json(name = "zoneName") val zoneName: String? = null
)