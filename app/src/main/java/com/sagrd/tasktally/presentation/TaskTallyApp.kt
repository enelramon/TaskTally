package com.sagrd.tasktally.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.rememberNavBackStack
import com.sagrd.tasktally.presentation.auth.LoginViewModel
import com.sagrd.tasktally.presentation.componentes.BottomNavBar.BottomNavBar
import com.sagrd.tasktally.presentation.navigation.Screen
import com.sagrd.tasktally.presentation.navigation.TaskTallyNavDisplay
import com.sagrd.tasktally.presentation.navigation.TaskTallyNavigator

@Composable
fun TaskTallyApp(
    loginViewModel: LoginViewModel = hiltViewModel()
) {
    val backStack = rememberNavBackStack(Screen.Login)
    val navigator = remember(backStack) { TaskTallyNavigator(backStack) }

    val currentUser by loginViewModel.uiState.collectAsStateWithLifecycle()
    val isMentor = currentUser.currentUser?.role == "mentor"
    val currentScreen = navigator.currentScreen
    val showBottomBar = currentScreen?.showsBottomBar == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    currentScreen = currentScreen,
                    onNavigate = { screen ->
                        navigator.navigateTopLevel(destination = screen, isMentor = isMentor)
                    },
                    isMentor = isMentor
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            TaskTallyNavDisplay(
                backStack = backStack,
                navigator = navigator,
                loginViewModel = loginViewModel
            )
        }
    }
}
