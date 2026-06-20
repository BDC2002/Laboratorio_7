package com.illareklab.demodata.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.NotificationAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.illareklab.demodata.workers.DelayedNotificationWorker
import java.util.UUID
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun NotificationsScreen() {
    val context = LocalContext.current
    var mensaje             by remember { mutableStateOf("") }
    var ultimoEnvio         by remember { mutableStateOf<String?>(null) }
    var contadorProgramadas by remember { mutableStateOf(0) }

    // EJERCICIO 3: UUID del WorkRequest pendiente (null = no hay nada programado)
    var pendingWorkId by remember { mutableStateOf<UUID?>(null) }

    val notifPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
    } else null
    val tienePermiso = notifPermission?.status?.isGranted ?: true

    // EJERCICIO 3: observa el estado del work pendiente para limpiar el botón
    // "Cancelar" automáticamente cuando la notificación ya se disparó
    val workInfo by produceState<WorkInfo?>(initialValue = null, pendingWorkId) {
        val id = pendingWorkId
        if (id == null) {
            value = null
            return@produceState
        }
        WorkManager.getInstance(context)
            .getWorkInfoByIdLiveData(id)
            .observeForever { info -> value = info }
    }

    LaunchedEffect(workInfo?.state) {
        if (workInfo?.state?.isFinished == true) {
            pendingWorkId = null
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Notificaciones", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Programa notificaciones locales con WorkManager",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (!tienePermiso) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Se requiere permiso para mostrar notificaciones.", color = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { notifPermission?.launchPermissionRequest() }) { Text("Conceder permiso") }
                }
            }
            return@Column
        }
        OutlinedTextField(
            value         = mensaje,
            onValueChange = { mensaje = it },
            label         = { Text("Mensaje de la notificación") },
            placeholder   = { Text("Ej: Revisar inventario") },
            modifier      = Modifier.fillMaxWidth(),
            minLines      = 2,
            maxLines      = 4,
            enabled       = pendingWorkId == null // EJERCICIO 3: bloquea mientras hay una pendiente
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                val request = OneTimeWorkRequestBuilder<DelayedNotificationWorker>()
                    .setInitialDelay(10, TimeUnit.SECONDS)
                    .setInputData(workDataOf(DelayedNotificationWorker.INPUT_MESSAGE to mensaje))
                    .build()
                WorkManager.getInstance(context).enqueue(request)
                pendingWorkId = request.id // EJERCICIO 3: guarda el UUID para poder cancelarlo
                ultimoEnvio = mensaje
                contadorProgramadas++
                mensaje = ""
            },
            enabled  = mensaje.isNotBlank() && pendingWorkId == null,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Icon(Icons.Default.NotificationAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Programar notificación (10 s)")
        }

        // EJERCICIO 3: botón Cancelar — solo visible mientras hay un WorkRequest pendiente
        if (pendingWorkId != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    pendingWorkId?.let { id ->
                        WorkManager.getInstance(context).cancelWorkById(id)
                    }
                    pendingWorkId = null
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.Default.Cancel, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cancelar notificación programada")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Notificaciones programadas en esta sesión: $contadorProgramadas",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (ultimoEnvio != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Último mensaje: \"$ultimoEnvio\"", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}