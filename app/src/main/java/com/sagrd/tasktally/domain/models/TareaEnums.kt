package com.sagrd.tasktally.domain.models

enum class AlcanceTarea(val raw: String) {
    CADA_GEMA("cada_gema"),
    COMPARTIDA("compartida");

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: CADA_GEMA
    }
}

enum class PeriodicidadTarea(val raw: String) {
    DIARIA("diaria"),
    DIAS_SEMANA("dias_semana"),
    SEMANAL("semanal"),
    MENSUAL("mensual"),
    UNA_VEZ("una_vez");

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: DIARIA
    }
}

enum class EstadoEjecucion(val raw: String) {
    PENDIENTE("pendiente"),
    EN_PROGRESO("en_progreso"),
    COMPLETADA("completada");

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: PENDIENTE
    }
}
