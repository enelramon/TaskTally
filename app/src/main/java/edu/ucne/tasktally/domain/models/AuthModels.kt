package edu.ucne.tasktally.domain.models

data class LoginResult(
    val message: String? = null,
    val userId: Int,
    val username: String,
    val role: String? = null
)

data class RegisterResult(
    val message: String? = null,
    val userId: Int? = null,
    val role: String? = null,
    val zoneId: Int? = null,
    val zoneName: String? = null,
    val joinCode: String? = null
)
