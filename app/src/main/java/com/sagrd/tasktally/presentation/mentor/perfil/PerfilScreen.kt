package com.sagrd.tasktally.presentation.mentor.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sagrd.tasktally.presentation.componentes.CircularLoadingIndicator
import com.sagrd.tasktally.presentation.componentes.ProfileHeader.ProfileHeader
import com.sagrd.tasktally.ui.theme.TaskTallyTheme

@Composable
fun PerfilScreen(
    viewModel: PerfilViewModel = hiltViewModel(),
    onLogout: () -> Unit = {},
    onNavigateToZona: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(PerfilUiEvent.UserMessageShown)
        }
    }

    LaunchedEffect(state.navigateToZona) {
        if (state.navigateToZona) {
            viewModel.onEvent(PerfilUiEvent.NavigationHandled)
            onNavigateToZona()
        }
    }

    LaunchedEffect(state.shouldLogout) {
        if (state.shouldLogout) {
            viewModel.onEvent(PerfilUiEvent.NavigationHandled)
            onLogout()
        }
    }

    if (state.confirmarSalida) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(PerfilUiEvent.DismissLogout) },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Para volver a entrar necesitarás que tu tutor te muestre un QR nuevo.") },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(PerfilUiEvent.ConfirmLogout) }) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onEvent(PerfilUiEvent.DismissLogout) }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularLoadingIndicator()
            }
        } else {
            PerfilBody(
                state = state,
                onEvent = viewModel::onEvent,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
fun PerfilBody(
    state: PerfilUiState,
    onEvent: (PerfilUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        ProfileHeader(
            userName = state.userName,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onEvent(PerfilUiEvent.OnNavigateToZona) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = "Zona",
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = "Mi Zona",
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { onEvent(PerfilUiEvent.OnLogout) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text(
                text = "Cerrar Sesión",
                color = MaterialTheme.colorScheme.onError
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun PerfilScreenPreview() {
    TaskTallyTheme {
        PerfilBody(
            state = PerfilUiState(
                isLoading = false,
                userName = "Esthiber",
                completedTasks = 12,
                currentStreak = 5,
                totalPoints = 250
            ),
            onEvent = {}
        )
    }
}
