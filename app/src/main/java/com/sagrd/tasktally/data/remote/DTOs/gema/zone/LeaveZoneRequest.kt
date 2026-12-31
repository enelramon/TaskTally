package com.sagrd.tasktally.data.remote.DTOs.gema.zone

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class LeaveZoneRequest(
    @Json(name = "gemaId") val gemaId: Int
)