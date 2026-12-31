package com.sagrd.tasktally.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen : NavKey {
    @Serializable
    data object Login : Screen

    @Serializable
    data object Register : Screen

    @Serializable
    data object Tareas : Screen

    @Serializable
    data object Tienda : Screen

    @Serializable
    data object Perfil : Screen

    @Serializable
    data object Zona : Screen

    @Serializable
    data object ZoneAccess : Screen

    @Serializable
    data object CreateTarea : Screen

    @Serializable
    data class EditTarea(val tareaId: String) : Screen

    @Serializable
    data object ListTareas : Screen

    @Serializable
    data object CreateRecompensa : Screen

    @Serializable
    data class EditRecompensa(val recompensaId: String) : Screen

    @Serializable
    data object ListRecompensas : Screen

    @Serializable
    data object MentorTareas : Screen

    @Serializable
    data object MentorTienda : Screen

    @Serializable
    data object MentorPerfil : Screen

    val showsBottomBar: Boolean
        get() = when (this) {
            Tareas,
            Tienda,
            Perfil,
            Zona,
            MentorTareas,
            MentorTienda,
            MentorPerfil -> true

            Login,
            Register,
            ZoneAccess,
            CreateTarea,
            is EditTarea,
            ListTareas,
            CreateRecompensa,
            is EditRecompensa,
            ListRecompensas -> false
        }

    fun isAllowedFor(
        isLoggedIn: Boolean,
        userRole: String?,
        hasZoneAccess: Boolean
    ): Boolean = when (this) {
        Login,
        Register -> !isLoggedIn

        ZoneAccess -> isLoggedIn && userRole == "gema" && !hasZoneAccess

        Tareas,
        Tienda,
        Perfil -> isLoggedIn && userRole == "gema" && hasZoneAccess

        Zona -> isLoggedIn && (userRole == "mentor" || (userRole == "gema" && hasZoneAccess))

        MentorTareas,
        MentorTienda,
        MentorPerfil,
        CreateTarea,
        is EditTarea,
        ListTareas,
        CreateRecompensa,
        is EditRecompensa,
        ListRecompensas -> isLoggedIn && userRole == "mentor"
    }
}
