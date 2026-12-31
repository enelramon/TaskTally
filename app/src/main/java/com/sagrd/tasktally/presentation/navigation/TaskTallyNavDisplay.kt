package com.sagrd.tasktally.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.sagrd.tasktally.presentation.auth.LoginScreen
import com.sagrd.tasktally.presentation.auth.LoginUiEvent
import com.sagrd.tasktally.presentation.auth.LoginViewModel
import com.sagrd.tasktally.presentation.auth.RegisterScreen
import com.sagrd.tasktally.presentation.gema.tareas.GemaTareasScreen
import com.sagrd.tasktally.presentation.gema.tienda.GemaTiendaScreen
import com.sagrd.tasktally.presentation.mentor.perfil.PerfilScreen
import com.sagrd.tasktally.presentation.mentor.recompensas.CreateRecompensaScreen
import com.sagrd.tasktally.presentation.mentor.recompensas.list.ListRecompensaScreen
import com.sagrd.tasktally.presentation.mentor.tareas.CreateTareaScreen
import com.sagrd.tasktally.presentation.mentor.tareas.list.ListTareaScreen
import com.sagrd.tasktally.presentation.zona.ZonaScreen
import com.sagrd.tasktally.presentation.zona.ZoneAccessScreen

@Composable
fun TaskTallyNavDisplay(
    backStack: NavBackStack<NavKey>,
    navigator: TaskTallyNavigator,
    loginViewModel: LoginViewModel = hiltViewModel()
) {
    val isLoggedIn by loginViewModel.isLoggedIn.collectAsStateWithLifecycle()
    val currentUser by loginViewModel.uiState.collectAsStateWithLifecycle()

    val redirectClearingBackStack: (Screen) -> Unit = { destination ->
        navigator.replaceAll(destination)
    }

    LaunchedEffect(isLoggedIn, currentUser.currentUser?.role, currentUser.hasZoneAccess) {
        val user = currentUser.currentUser
        val current = navigator.currentScreen

        if (isLoggedIn && user != null) {
            val targetDestination = when (user.role) {
                "mentor" -> Screen.MentorTareas
                "gema" -> if (currentUser.hasZoneAccess) Screen.Tareas else Screen.ZoneAccess
                else -> {
                    loginViewModel.onEvent(LoginUiEvent.Logout)
                    Screen.Login
                }
            }

            val isCurrentValid = current?.isAllowedFor(
                isLoggedIn = true,
                userRole = user.role,
                hasZoneAccess = currentUser.hasZoneAccess
            ) == true

            if (!isCurrentValid) {
                navigator.replaceAll(targetDestination)
            }
        } else if (!isLoggedIn) {
            val isAuthFlow = current == Screen.Login || current == Screen.Register
            if (!isAuthFlow) {
                navigator.replaceAll(Screen.Login)
            }
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { navigator.goBack() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<Screen.Login> {
                LoginScreen(
                    onNavigateToRegister = {
                        navigator.navigate(Screen.Register)
                    },
                    onLoginSuccess = {}
                )
            }

            entry<Screen.Register> {
                RegisterScreen(
                    onNavigateBack = { navigator.goBack() },
                    onRegisterSuccess = { navigator.goBack() }
                )
            }

            entry<Screen.ZoneAccess> {
                ZoneAccessScreen(
                    onZoneAccessGranted = { loginViewModel.onEvent(LoginUiEvent.RefreshZoneAccess) },
                    onLogout = { loginViewModel.onEvent(LoginUiEvent.Logout) }
                )
            }

            entry<Screen.Tareas> {
                GemaTareasScreen()
            }

            entry<Screen.Tienda> {
                NavigationGuard(
                    isLoggedIn = isLoggedIn,
                    userRole = currentUser.currentUser?.role,
                    hasZoneAccess = currentUser.hasZoneAccess,
                    requiredRole = "gema",
                    onRedirect = redirectClearingBackStack
                ) {
                    GemaTiendaScreen()
                }
            }

            entry<Screen.Perfil> {
                NavigationGuard(
                    isLoggedIn = isLoggedIn,
                    userRole = currentUser.currentUser?.role,
                    hasZoneAccess = currentUser.hasZoneAccess,
                    requiredRole = "gema",
                    onRedirect = redirectClearingBackStack
                ) {
                    PerfilScreen(
                        onLogout = { loginViewModel.onEvent(LoginUiEvent.Logout) },
                        onNavigateToZona = {
                            navigator.navigate(Screen.Zona)
                        }
                    )
                }
            }

            entry<Screen.Zona> {
                val user = currentUser.currentUser
                if (user != null) {
                    ZonaScreen(
                        userId = (user.gemaId ?: user.mentorId) ?: "",
                        isMentor = user.role == "mentor"
                    )
                }
            }

            entry<Screen.MentorTareas> {
                ListTareaScreen(
                    onNavigateToCreate = {
                        navigator.navigate(Screen.CreateTarea)
                    },
                    onNavigateToEdit = { tareaId ->
                        navigator.navigate(Screen.EditTarea(tareaId))
                    }
                )
            }

            entry<Screen.ListTareas> {
                ListTareaScreen(
                    onNavigateToCreate = {
                        navigator.navigate(Screen.CreateTarea)
                    },
                    onNavigateToEdit = { tareaId ->
                        navigator.navigate(Screen.EditTarea(tareaId))
                    }
                )
            }

            entry<Screen.CreateTarea> {
                CreateTareaScreen(
                    tareaId = null,
                    onNavigateBack = { navigator.goBack() }
                )
            }

            entry<Screen.EditTarea> { key ->
                CreateTareaScreen(
                    tareaId = key.tareaId,
                    onNavigateBack = { navigator.goBack() }
                )
            }

            entry<Screen.MentorTienda> {
                ListRecompensaScreen(
                    onNavigateToCreate = {
                        navigator.navigate(Screen.CreateRecompensa)
                    },
                    onNavigateToEdit = { recompensaId ->
                        navigator.navigate(Screen.EditRecompensa(recompensaId))
                    }
                )
            }

            entry<Screen.ListRecompensas> {
                ListRecompensaScreen(
                    onNavigateToCreate = {
                        navigator.navigate(Screen.CreateRecompensa)
                    },
                    onNavigateToEdit = { recompensaId ->
                        navigator.navigate(Screen.EditRecompensa(recompensaId))
                    }
                )
            }

            entry<Screen.CreateRecompensa> {
                CreateRecompensaScreen(
                    recompensaId = null,
                    onNavigateBack = { navigator.goBack() }
                )
            }

            entry<Screen.EditRecompensa> { key ->
                CreateRecompensaScreen(
                    recompensaId = key.recompensaId,
                    onNavigateBack = { navigator.goBack() }
                )
            }

            entry<Screen.MentorPerfil> {
                PerfilScreen(
                    onLogout = { loginViewModel.onEvent(LoginUiEvent.Logout) },
                    onNavigateToZona = {
                        navigator.navigate(Screen.Zona)
                    }
                )
            }
        }
    )
}
