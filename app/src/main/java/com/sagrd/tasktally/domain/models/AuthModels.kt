package com.sagrd.tasktally.domain.models

data class LoginResult(
    val message: String? = null,
    val userId: String,
    val username: String,
    val role: String? = null
)
