package com.sagrd.tasktally.data.remote.DTOs.gema.recompensa

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RecompensasGemaResponse(
    val recompensaId: Int = 0,
    val titulo:String,
    val descripcion: String = "",
    val precio: Int = 0,
    val nombreImgVector: String = "",
    val canjeada: Boolean = false,
    val transaccionId: Int?
)