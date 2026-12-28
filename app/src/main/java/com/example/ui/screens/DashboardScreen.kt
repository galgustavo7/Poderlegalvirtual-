package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.repository.CacheTelemetry
import com.example.ui.components.QueuePriorityBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PoderTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.PipelineUiState
import com.example.ui.viewmodel.QueueSummary

@Composable
fun DashboardScreen(
    cacheTelemetry: CacheTelemetry,
    totalAcuerdos: Int,
    sentAlerts: Int,
    duplicatesBlocked: Int,
    failedCount: Int,
    pipelineState: PipelineUiState,
    queueSummaries: List<QueueSummary>,
    onRunPipeline: () -> Unit,
    onOpenBlueprint: () -> Unit,
    onOpenSqlSchemas: () -> Unit,
    onNavigate: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            item {
                BrandHeaderRow(onOpenBlueprint = onOpenBlueprint)
            }

            item {
                HeroBannerCard(
                    isRunning = pipelineState.isRunning,
                    onRunPipeline = onRunPipeline
                )
            }

            item {
                KpiGridSection(
                    cacheTelemetry = cacheTelemetry,
                    totalAcuerdos = totalAcuerdos,
                    sentAlerts = sentAlerts,
                    duplicatesBlocked = duplicatesBlocked
                )
            }

            item {
                EndToEndPipelineCard(
                    pipelineState = pipelineState,
                    onRunPipeline = onRunPipeline
                )
            }

            item {
                PriorityQueuesPreviewCard(
                    queueSummaries = queueSummaries,
                    failedCount = failedCount,
                    onOpenQueues = { onNavigate(AppTab.QUEUES) }
                )
            }

            item {
                ArchitectureLayersStrip(
                    onOpenBlueprint = onOpenBlueprint,
                    onOpenSqlSchemas = onOpenSqlSchemas,
                    onOpenCases = { onNavigate(AppTab.CASES) }
                )
            }
        }
    }
}

@Composable
private fun BrandHeaderRow(onOpenBlueprint: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
            onClick = onOpenBlueprint,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.testTag("open_blueprint_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Architecture,
                contentDescription = stringResource(R.string.cd_blueprint),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.blueprint_button),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun HeroBannerCard(
    isRunning: Boolean,
    onRunPipeline: () -> Unit
) {
    val semantic = PoderTheme.semantic
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_legal_hero_1798487101811)
    } else {
        null
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9.2f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = R.drawable.img_legal_hero_1798487101811,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                semantic.heroScrimStart,
                                semantic.heroScrimStart.copy(alpha = 0.78f),
                                semantic.heroScrimEnd
                            )
                        )
                    )
            )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                Surface(
                    color = Color(0x33FFFFFF),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0x4DFFFFFF))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3FC2A5))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.hero_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth(0.76f)) {
                    Text(
                        text = stringResource(R.string.hero_headline),
                        style = MaterialTheme.typography.displaySmall.copy(
                            color = Color.White,
                            fontSize = MaterialTheme.typography.headlineMedium.fontSize,
                            lineHeight = MaterialTheme.typography.headlineMedium.lineHeight
                        ),
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRunPipeline,
                        enabled = !isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD4A24C),
                            contentColor = Color(0xFF0F233F),
                            disabledContainerColor = Color(0x99D4A24C),
                            disabledContentColor = Color(0xFF0F233F)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("run_e2e_pipeline_hero_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                color = Color(0xFF0F233F),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunning) "Ejecutando..." else stringResource(R.string.hero_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiGridSection(
    cacheTelemetry: CacheTelemetry,
    totalAcuerdos: Int,
    sentAlerts: Int,
    duplicatesBlocked: Int
) {
    val semantic = PoderTheme.semantic
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            KpiMetricCard(
                label = "Caché Redis",
                value = "${cacheTelemetry.hitRatePercent}%",
                caption = "Última lectura: ${cacheTelemetry.lastLatencyMs} ms",
                icon = Icons.Outlined.Speed,
                accentColor = semantic.cacheHit,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                label = "Acuerdos indexados",
                value = totalAcuerdos.toString(),
                caption = "Índice local paginado",
                icon = Icons.Outlined.Search,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            KpiMetricCard(
                label = "Alertas enviadas",
                value = sentAlerts.toString(),
                caption = "SES / Mailgun sin bloqueo",
                icon = Icons.Outlined.Email,
                accentColor = semantic.queueMatching,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                label = "Duplicados evitados",
                value = duplicatesBlocked.toString(),
                caption = "Guardia idempotente SHA-256",
                icon = Icons.Outlined.Shield,
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    caption: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EndToEndPipelineCard(
    pipelineState: PipelineUiState,
    onRunPipeline: () -> Unit
) {
    val stages = listOf(
        Triple("1. Ingesta", "Scheduler → ingest", Icons.Outlined.CloudDownload),
        Triple("2. Detección", "matching → reglas", Icons.Outlined.Hub),
        Triple("3. Alerta", "notifications → SES", Icons.Outlined.Bolt),
        Triple("4. Consulta", "API síncrona → Redis", Icons.Outlined.Memory)
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Flujo de Punta a Punta",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = pipelineState.stageMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stages.forEachIndexed { index, (title, subtitle, icon) ->
                    val isDone = pipelineState.activeStage > index
                    val isActive = pipelineState.isRunning && pipelineState.activeStage == index
                    val bg by animateColorAsState(
                        targetValue = when {
                            isActive -> MaterialTheme.colorScheme.secondaryContainer
                            isDone -> PoderTheme.semantic.cacheHitContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = spring(),
                        label = "stage_bg"
                    )
                    val accent = when {
                        isActive -> MaterialTheme.colorScheme.secondary
                        isDone -> PoderTheme.semantic.cacheHit
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        color = bg,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Rounded.CheckCircle else icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isActive) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (isDone) {
                                Text(
                                    text = "OK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRunPipeline,
                enabled = !pipelineState.isRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("simulate_e2e_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (pipelineState.isRunning) "Procesando etapas asíncronas..." else "Simular nuevo acuerdo de punta a punta",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PriorityQueuesPreviewCard(
    queueSummaries: List<QueueSummary>,
    failedCount: Int,
    onOpenQueues: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenQueues)
            .testTag("dashboard_queues_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Colas Separadas por Prioridad",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Un scraping lento nunca retrasa alertas ni facturación",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            queueSummaries.forEach { summary ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    QueuePriorityBadge(queueName = summary.queueName)
                    Text(
                        text = "${summary.pendingCount} pend. · ${summary.completedCount} ok",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (failedCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$failedCount trabajo(s) en failed_jobs listos para inspección o reintento",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchitectureLayersStrip(
    onOpenBlueprint: () -> Unit,
    onOpenSqlSchemas: () -> Unit,
    onOpenCases: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Capas Activas y Esquemas SQL",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "1. Cliente rápido  ·  2. API + Caché LRU  ·  3. MySQL / PostgreSQL  ·  4. Colas Horizon",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenSqlSchemas,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("open_sql_schemas_button")
                ) {
                    Text("SQL MySQL / PG")
                }
                OutlinedButton(
                    onClick = onOpenBlueprint,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Blueprint")
                }
                OutlinedButton(
                    onClick = onOpenCases,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("open_cases_cta")
                ) {
                    Text("Expedientes")
                }
            }
        }
    }
}
