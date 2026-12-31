package com.sagrd.tasktally.data.remote.DTOs.mentor.zone

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UpdateZoneCodeResponse(
    val zoneCode: String
)
