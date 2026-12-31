package com.sagrd.tasktally.data.remote.DTOs.mentor.recompensa

import com.squareup.moshi.JsonClass

import com.squareup.moshi.Json

@JsonClass(generateAdapter = true)
data class CreateRecompensaRequest(
    @Json(name = "titulo") val titulo: String,
    @Json(name = "descripcion") val descripcion: String,
    @Json(name = "precio") val precio: Int,
    @Json(name = "isDisponible") val isDisponible: Boolean = true,
    val nombreImgVector: String
)