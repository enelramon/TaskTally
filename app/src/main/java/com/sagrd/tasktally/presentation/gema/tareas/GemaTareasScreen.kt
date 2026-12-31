package com.sagrd.tasktally.presentation.gema.tareas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sagrd.tasktally.domain.models.TareaGema
import com.sagrd.tasktally.presentation.componentes.CircularLoadingIndicator
import com.sagrd.tasktally.presentation.componentes.TareaCard.GemaTareaCard
import com.sagrd.tasktally.ui.theme.TaskTallyTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Composable con estado: obtiene el ViewModel, colecta estado y efectos,
 * y delega el cuerpo al composable stateless.
 */
@Composable
fun GemaTareasScreen(
    modifier: Modifier = Modifier,
    viewModel: GemaTareasViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(GemaTareasUiEvent.UserMessageShown)
        }
    }

    GemaTareasContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}

/**
 * Composable sin estado: recibe el estado y lambdas. Apto para @Preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GemaTareasContent(
    uiState: GemaTareasUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (GemaTareasUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Mis Tareas",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            actions = {
                IconButton(
                    onClick = { showDatePicker = true }
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "Filtrar por fecha"
                    )
                }

                IconButton(
                    onClick = { onEvent(GemaTareasUiEvent.RefreshTareas) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refrescar"
                    )
                }
            }
        )

        if (uiState.selectedDay != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Fecha: ${uiState.selectedDay}",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    TextButton(
                        onClick = {
                            onEvent(GemaTareasUiEvent.FilterByDay(null))
                        }
                    ) {
                        Text("Limpiar")
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            when {
                uiState.isLoading -> {
                    CircularLoadingIndicator()
                }

                uiState.tareas.isEmpty() -> {
                    EmptyTasksMessage()
                }

                else -> {
                    TasksList(
                        tareas = uiState.tareas,
                        processingTaskId = uiState.processingTaskId,
                        onIniciarTarea = { tareaId ->
                            onEvent(GemaTareasUiEvent.IniciarTarea(tareaId))
                        },
                        onCompletarTarea = { tareaId ->
                            onEvent(GemaTareasUiEvent.CompletarTarea(tareaId))
                        }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDateSelected = { date ->
                onEvent(GemaTareasUiEvent.FilterByDay(date))
                showDatePicker = false
            },
            onDismiss = {
                showDatePicker = false
            }
        )
    }
    }
}

@Composable
private fun TasksList(
    tareas: List<TareaGema>,
    processingTaskId: String?,
    onIniciarTarea: (String) -> Unit,
    onCompletarTarea: (String) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        items(
            items = tareas,
            key = { it.tareaId }
        ) { tarea ->
            GemaTareaCard(
                tarea = tarea,
                isProcessing = processingTaskId == tarea.tareaId,
                onIniciarClick = onIniciarTarea,
                onCompletarClick = onCompletarTarea
            )
        }
    }
}

@Composable
private fun EmptyTasksMessage() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.DateRange,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No hay tareas disponibles",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Cuando tu mentor te asigne tareas, aparecerán aquí.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun GemaTareasContentEmptyPreview() {
    TaskTallyTheme {
        GemaTareasContent(
            uiState = GemaTareasUiState(isLoading = false, tareas = emptyList()),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun GemaTareasContentPopulatedPreview() {
    TaskTallyTheme {
        GemaTareasContent(
            uiState = GemaTareasUiState(
                isLoading = false,
                tareas = listOf(
                    TareaGema(
                        tareaId = "1",
                        titulo = "Ordenar la habitación",
                        descripcion = "Guardar juguetes y tender la cama",
                        puntos = 50,
                        estado = "pendiente",
                        nombreImgVector = "img0_yellow_tree"
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}

@Composable
private fun DatePickerDialog(
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState()

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = LocalDate.ofEpochDay(millis / (24 * 60 * 60 * 1000L))
                        val formattedDate = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        onDateSelected(formattedDate)
                    }
                }
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
