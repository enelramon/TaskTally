package com.sagrd.tasktally.data.remote.DTOs.auth

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "userName") val userName: String,
    @Json(name = "password") val password: String
)
