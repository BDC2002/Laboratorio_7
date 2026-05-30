package com.illareklab.demodata.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.illareklab.demodata.DemoDataApp
import com.illareklab.demodata.services.GpsCaptureService
import com.illareklab.demodata.ui.viewmodel.ComparativeGpsRecord
import com.illareklab.demodata.ui.viewmodel.GpsViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private fun haversineMeters(
    lat1: Double, lon1: Double,
    lat2: Double, lon2: Double
): Double {
    val R = 6_371_000.0          // radio de la Tierra en metros
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
    return R * 2 * atan2(sqrt(a), sqrt(1 - a))
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun GpsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as DemoDataApp
    val vm: GpsViewModel = viewModel(factory = GpsViewModel.Factory(app.gpsRepository))
    val scope = rememberCoroutineScope()

    val googlePoints  by vm.googlePoints.collectAsStateWithLifecycle()
    val sensorsPoints by vm.sensorsPoints.collectAsStateWithLifecycle()
    val history       by vm.comparativeHistory.collectAsStateWithLifecycle()

    var capturando by remember { mutableStateOf(false) }

    val permisos = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val estadoPermisos = rememberMultiplePermissionsState(permissions = permisos)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("GNSS Tracking", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Captura simultánea Google FLP + sensores crudos cada 5 s",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (!estadoPermisos.allPermissionsGranted) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Se requieren permisos de ubicación y notificaciones.",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { estadoPermisos.launchMultiplePermissionRequest() }) {
                        Text("Conceder permisos")
                    }
                }
            }
            return@Column
        }

        Button(
            onClick = {
                val intent = Intent(context, GpsCaptureService::class.java)
                if (!capturando) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                        context.startForegroundService(intent)
                    else
                        context.startService(intent)
                } else {
                    context.stopService(intent)
                }
                capturando = !capturando
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (capturando)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(
                if (capturando) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (capturando) "Detener captura" else "Capturar coordenada (cada 5 s)")
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { scope.launch { app.gpsRepository.clearAll() } },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.Default.Delete, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Limpiar historial")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Google FLP",         style = MaterialTheme.typography.labelMedium,  color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${googlePoints.size}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("registros",           style = MaterialTheme.typography.bodySmall,    color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Sensores GNSS",        style = MaterialTheme.typography.labelMedium,  color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("${sensorsPoints.size}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("registros",             style = MaterialTheme.typography.bodySmall,    color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Historial Comparativo (Sincronizado)", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))

        val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = history, key = { it.timestamp }) { record ->
                ComparativeCaptureCard(record, dateFormat)
            }
        }
    }
}

@Composable
private fun ComparativeCaptureCard(
    record: ComparativeGpsRecord,
    dateFormat: SimpleDateFormat
) {

    val distanciaMetros: Double? = remember(record.timestamp) {
        val g = record.google
        val s = record.sensors
        if (g?.latitude != null && g.longitude != null &&
            s?.latitude != null && s.longitude != null) {
            haversineMeters(g.latitude, g.longitude, s.latitude, s.longitude)
        } else null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Instante: ${dateFormat.format(Date(record.timestamp))}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "ID: ${record.timestamp % 10000}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            if (distanciaMetros != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Δ distancia FLP vs GNSS: ${"%.2f".format(distanciaMetros)} m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {

                Column(modifier = Modifier.weight(1f)) {
                    val gHasSignal = record.google?.latitude != null
                    Text(
                        "GOOGLE FLP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (gHasSignal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    record.google?.let { g ->
                        if (gHasSignal) {
                            Text(
                                String.format(Locale.US, "%.5f\n%.5f", g.latitude!!, g.longitude!!),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                "Acc: ±${g.accuracy?.toInt() ?: "—"}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        } else {
                            Text("SIN SEÑAL", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    } ?: Text("—", style = MaterialTheme.typography.bodySmall)
                }

                VerticalDivider(
                    modifier = Modifier.height(60.dp).padding(horizontal = 8.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Column(modifier = Modifier.weight(1f)) {
                    val hasSignal = record.sensors?.latitude != null
                    Text(
                        "SENSOR GNSS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSignal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                    )
                    record.sensors?.let { s ->
                        if (hasSignal) {
                            Text(
                                String.format(Locale.US, "%.5f\n%.5f", s.latitude!!, s.longitude!!),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                "Alt: ${s.altitude?.toInt() ?: "—"}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        } else {
                            Text("SIN SEÑAL", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            Text("Indoors", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error)
                        }
                    } ?: Text("—", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}