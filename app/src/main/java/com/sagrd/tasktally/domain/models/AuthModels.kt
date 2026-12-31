package com.sagrd.tasktally.domain.models

data class LoginResult(
    val message: String? = null,
    val userId: String,
    val username: String,
    val role: String? = null
)

data class RegisterResult(
    val message: String? = null,
    val userId: String? = null,
    val role: String? = null,
    val zoneId: String? = null,
    val zoneName: String? = null,
    val joinCode: String? = null
)
