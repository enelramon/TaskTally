package com.sagrd.tasktally.presentation.zona

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sagrd.tasktally.presentation.componentes.QrCode
import com.sagrd.tasktally.domain.qr.QrInvitationCodec
import com.sagrd.tasktally.domain.models.Gema
import com.sagrd.tasktally.domain.models.Zona
import com.sagrd.tasktally.ui.theme.TaskTallyTheme

@Composable
fun ZonaScreen(
    zonaId: String,
    isMentor: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ZonaViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(zonaId, isMentor) {
        viewModel.onEvent(ZonaUiEvent.LoadZona(zonaId, isMentor))
    }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(ZonaUiEvent.UserMessageShown)
        }
    }

    ZonaContent(
        state = state,
        isMentor = isMentor,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}

@Composable
fun ZonaContent(
    state: ZonaUiState,
    isMentor: Boolean,
    snackbarHostState: SnackbarHostState,
    onEvent: (ZonaUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isMentor) "Mi Zona" else "Zona de Gemas",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                IconButton(
                    onClick = { onEvent(ZonaUiEvent.Refresh) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualizar"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.zona != null) {
                if (isMentor) {
                    MentorZoneContent(
                        state = state,
                        onEvent = onEvent
                    )
                } else {
                    GemaZoneContent(
                        state = state
                    )
                }
            } else {
                EmptyZoneContent(isMentor = isMentor)
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun MentorZoneContent(
    state: ZonaUiState,
    onEvent: (ZonaUiEvent) -> Unit
) {
    Column {
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nombre de la Zona",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (!state.isEditingName) {
                        IconButton(
                            onClick = { onEvent(ZonaUiEvent.StartEditingName) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar nombre"
                            )
                        }
                    }
                }

                if (state.isEditingName) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = state.zonaName,
                            onValueChange = { onEvent(ZonaUiEvent.OnZonaNameChange(it)) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Nombre de la zona") }
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = { onEvent(ZonaUiEvent.SaveZonaName) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Guardar"
                            )
                        }

                        IconButton(
                            onClick = { onEvent(ZonaUiEvent.CancelEditingName) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancelar"
                            )
                        }
                    }
                } else {
                    Text(
                        text = state.zona?.nombre ?: "",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Gemas (${state.gemas.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(onClick = { onEvent(ZonaUiEvent.ShowNuevaGema) }) {
                    Text("Agregar Gema")
                }
                if (state.gemas.isEmpty()) {
                    Text(
                        text = "Agrega una Gema y muéstrale su código QR.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn {
                        items(state.gemas, key = { it.gemaId }) { gema ->
                            StudentItem(gema = gema) {
                                Row {
                                    TextButton(onClick = { onEvent(ZonaUiEvent.MostrarQr(gema.gemaId)) }) {
                                        Text("Mostrar QR")
                                    }
                                    if (gema.vinculada) {
                                        TextButton(onClick = { onEvent(ZonaUiEvent.Desvincular(gema.gemaId)) }) {
                                            Text("Desvincular")
                                        }
                                    }
                                    TextButton(onClick = { onEvent(ZonaUiEvent.PedirEliminarGema(gema)) }) {
                                        Text("Eliminar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    GemaDialogs(state = state, onEvent = onEvent)
}

@Composable
private fun GemaDialogs(state: ZonaUiState, onEvent: (ZonaUiEvent) -> Unit) {
    state.nuevaGemaNombre?.let { nombre ->
        AlertDialog(
            onDismissRequest = { onEvent(ZonaUiEvent.CancelarNuevaGema) },
            title = { Text("Nueva Gema") },
            text = {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { onEvent(ZonaUiEvent.OnNuevaGemaNombreChange(it)) },
                    label = { Text("Nombre") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(ZonaUiEvent.ConfirmarNuevaGema) }) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(ZonaUiEvent.CancelarNuevaGema) }) { Text("Cancelar") }
            }
        )
    }
    state.invitacion?.let { invitacion ->
        AlertDialog(
            onDismissRequest = { onEvent(ZonaUiEvent.CerrarQr) },
            title = { Text("Vincular teléfono") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("En el teléfono de la Gema toca \"Soy Gema: escanear QR\". Vence en 14 minutos.")
                    Spacer(modifier = Modifier.height(12.dp))
                    QrCode(contenido = QrInvitationCodec.encode(invitacion))
                }
            },
            confirmButton = {
                TextButton(onClick = { onEvent(ZonaUiEvent.CerrarQr) }) { Text("Cerrar") }
            }
        )
    }
    state.gemaPorEliminar?.let { gema ->
        AlertDialog(
            onDismissRequest = { onEvent(ZonaUiEvent.CancelarEliminarGema) },
            title = { Text("Eliminar Gema") },
            text = { Text("¿Eliminar a ${gema.nombre}? Su teléfono perderá el acceso.") },
            confirmButton = {
                TextButton(onClick = { onEvent(ZonaUiEvent.ConfirmarEliminarGema) }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(ZonaUiEvent.CancelarEliminarGema) }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun GemaZoneContent(
    state: ZonaUiState
) {
    Column {
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = state.zona?.nombre ?: "",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Compañeros Gema (${state.gemas.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.gemas.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay otras gemas en esta zona",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn {
                items(state.gemas) { gema ->
                    StudentItem(gema = gema)
                }
            }
        }
    }
}

@Composable
private fun StudentItem(
    gema: Gema,
    acciones: @Composable () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = gema.nombre,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )

                if (gema.puntosActuales > 0) {
                    Text(
                        text = "${gema.puntosActuales} puntos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                acciones()
            }
        }
    }
}

@Composable
private fun EmptyZoneContent(isMentor: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isMentor) "No tienes una zona asignada" else "No estás en ninguna zona",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isMentor)
                        "Verifica tu conexión para terminar de crear tu zona"
                    else
                        "Solicita el código QR de vinculación a tu tutor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ZonaMentorContentPreview() {
    TaskTallyTheme {
        ZonaContent(
            state = ZonaUiState(
                isMentor = true,
                zona = Zona(
                    zonaId = "zona-1",
                    nombre = "Familia Pérez",
                    mentorId = "uid-mentor"
                ),
                gemas = listOf(
                    Gema(gemaId = "g1", nombre = "Sofía", puntosActuales = 120),
                    Gema(gemaId = "g2", nombre = "Mateo", puntosActuales = 80)
                )
            ),
            isMentor = true,
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ZonaEmptyContentPreview() {
    TaskTallyTheme {
        ZonaContent(
            state = ZonaUiState(isMentor = false),
            isMentor = false,
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {}
        )
    }
}
