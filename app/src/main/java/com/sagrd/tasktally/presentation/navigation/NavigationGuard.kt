package com.sagrd.tasktally.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
fun NavigationGuard(
    isLoggedIn: Boolean,
    userRole: String?,
    hasZoneAccess: Boolean,
    requiredRole: String,
    onRedirect: (Screen) -> Unit,
    content: @Composable () -> Unit
) {
    LaunchedEffect(isLoggedIn, userRole, hasZoneAccess) {
        if (!isLoggedIn) {
            onRedirect(Screen.Login)
            return@LaunchedEffect
        }

        if (userRole != null && userRole != requiredRole) {
            val correctDestination = when (userRole) {
                "mentor" -> Screen.MentorTareas
                "gema" -> if (hasZoneAccess) Screen.Tareas else Screen.ZoneAccess
                else -> Screen.Login
            }
            onRedirect(correctDestination)
        }
    }

    if (isLoggedIn && userRole == requiredRole) {
        content()
    }
}
