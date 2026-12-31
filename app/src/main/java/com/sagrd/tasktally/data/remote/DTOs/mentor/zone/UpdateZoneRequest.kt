package com.sagrd.tasktally.data.remote.DTOs.mentor.zone

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class UpdateZoneRequest(
    @Json(name = "zoneName") val zoneName: String
)