package edu.ucne.tasktally.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import edu.ucne.tasktally.presentation.auth.LoginViewModel
import edu.ucne.tasktally.presentation.componentes.BottomNavBar.BottomNavBar
import edu.ucne.tasktally.presentation.navigation.Screen
import edu.ucne.tasktally.presentation.navigation.TaskTallyNavHost

@Composable
fun TaskTallyApp(
    loginViewModel: LoginViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val currentUser by loginViewModel.uiState.collectAsStateWithLifecycle()
    val isMentor = currentUser.currentUser?.role == "mentor"

    val isAuthScreen = currentRoute == Screen.Login::class.qualifiedName ||
            currentRoute == Screen.Register::class.qualifiedName ||
            currentRoute == Screen.ZoneAccess::class.qualifiedName

    val showBottomBar = !isAuthScreen &&
            currentRoute != Screen.CreateTarea::class.qualifiedName &&
            currentRoute != Screen.CreateRecompensa::class.qualifiedName &&
            currentRoute != Screen.ListTareas::class.qualifiedName &&
            currentRoute != Screen.ListRecompensas::class.qualifiedName

    val onBottomNavSelected: (Screen) -> Unit = { screen ->
        navController.navigate(screen) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    currentRoute = currentRoute,
                    onNavigate = onBottomNavSelected,
                    isMentor = isMentor
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            TaskTallyNavHost(
                navHostController = navController,
                loginViewModel = loginViewModel
            )
        }
    }
}
