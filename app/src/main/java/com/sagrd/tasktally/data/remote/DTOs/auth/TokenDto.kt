package com.sagrd.tasktally.data.remote.DTOs.auth

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json


@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refreshToken") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class RefreshTokenResponse(
    @Json(name = "success") val success: Boolean,
    @Json(name = "token") val token: String?,
    @Json(name = "refreshToken") val refreshToken: String?,
    @Json(name = "expiresAt") val expiresAt: String?
)

@JsonClass(generateAdapter = true)
data class LogoutRequest(
    @Json(name = "refreshToken") val refreshToken: String
)

