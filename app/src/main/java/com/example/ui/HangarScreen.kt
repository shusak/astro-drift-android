package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.MissionRun
import com.example.data.PilotProfile
import com.example.data.PilotSessionController
import com.example.data.UiState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldRepair
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.OnCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.TelemetryMuted
import com.example.ui.theme.VioletChrono
import com.example.ui.theme.VoidBlack
import java.text.DateFormat
import java.util.Date

@Composable
fun HangarScreen(
    viewModel: PilotSessionController,
    fallbackDisplayName: String?,
    onLaunchMission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val runsState by viewModel.recentRunsState.collectAsStateWithLifecycle()
    val syncError by viewModel.lastSyncError.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var guestAuthError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_galaxy_cosmos_1797295928712),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.85f,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidBlack.copy(alpha = 0.32f),
                            VoidBlack.copy(alpha = 0.68f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            val isWide = maxWidth >= 680.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    val profile = (profileState as? UiState.Success)?.data
                    val pilotName = if (viewModel.isGuest) {
                        stringResource(R.string.guest_callsign)
                    } else {
                        profile?.displayName
                            ?: fallbackDisplayName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.pilot_callsign_fallback)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.hangar_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                                if (viewModel.isGuest) {
                                    Surface(
                                        color = SolarAmber.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f)),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = stringResource(R.string.guest_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGlow,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = pilotName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = StarlightWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (viewModel.isGuest) {
                            TextButton(
                                onClick = {
                                    guestAuthError = null
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { guestAuthError = null },
                                        onAuthError = { msg -> guestAuthError = msg },
                                        scope = scope
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("guest_sign_in_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.sign_in_short),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = stringResource(R.string.sign_out),
                                    tint = TelemetryMuted
                                )
                            }
                        }
                    }
                }

                val activeError = syncError ?: guestAuthError
                if (activeError != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = activeError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    viewModel.dismissSyncError()
                                    guestAuthError = null
                                }) {
                                    Text(text = stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }

                // Hero Launch CTA Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.9f)),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = ElectricCyan.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = ElectricCyan
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = StarlightWhite
                                    )
                                    Text(
                                        text = stringResource(R.string.tagline),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TelemetryMuted
                                    )
                                }
                            }

                            Button(
                                onClick = onLaunchMission,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = OnCyan
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .testTag("launch_mission_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.launch_mission),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Telemetry Summary Grid
                item {
                    when (val state = profileState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = ElectricCyan)
                            }
                        }
                        is UiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            val p: PilotProfile? = state.data
                            TelemetryGrid(
                                highScore = p?.highScore ?: 0L,
                                bestSector = p?.highestLevel ?: 1L,
                                totalRuns = p?.totalRuns ?: 0L,
                                totalCaptured = p?.totalPowerUpsCaptured ?: 0L,
                                isWide = isWide
                            )
                        }
                    }
                }

                // Field Manual: Asteroids & Capturable Power-Ups
                item {
                    FieldManualCard()
                }

                // Recent Flight Logs Header
                item {
                    val runs = (runsState as? UiState.Success)?.data.orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.recent_logs_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = StarlightWhite
                            )
                        }

                        if (runs.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.clearHistory(runs) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_logs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = TelemetryMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.clear_logs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TelemetryMuted
                                )
                            }
                        }
                    }
                }

                when (val state = runsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = ElectricCyan,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonAlert
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.78f)),
                                    border = BorderStroke(1.dp, HudBorder),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stars,
                                            contentDescription = null,
                                            tint = TelemetryMuted,
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.empty_logs_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StarlightWhite
                                        )
                                        Text(
                                            text = stringResource(R.string.empty_logs_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TelemetryMuted
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.data, key = { it.id }) { run ->
                                MissionRunRow(run = run)
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun TelemetryGrid(
    highScore: Long,
    bestSector: Long,
    totalRuns: Long,
    totalCaptured: Long,
    isWide: Boolean
) {
    val stats = listOf(
        Triple(stringResource(R.string.stat_high_score), highScore.toString(), AmberGlow),
        Triple(stringResource(R.string.stat_best_sector), "S$bestSector", CyanGlow),
        Triple(stringResource(R.string.stat_missions), totalRuns.toString(), StarlightWhite),
        Triple(stringResource(R.string.stat_powerups), totalCaptured.toString(), VioletChrono)
    )

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            stats.forEach { (label, value, color) ->
                StatTile(label = label, value = value, valueColor = color, modifier = Modifier.weight(1f))
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(label = stats[0].first, value = stats[0].second, valueColor = stats[0].third, modifier = Modifier.weight(1f))
                StatTile(label = stats[1].first, value = stats[1].second, valueColor = stats[1].third, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(label = stats[2].first, value = stats[2].second, valueColor = stats[2].third, modifier = Modifier.weight(1f))
                StatTile(label = stats[3].first, value = stats[3].second, valueColor = stats[3].third, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.84f)),
        border = BorderStroke(1.dp, HudBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TelemetryMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = valueColor
            )
        }
    }
}

@Composable
private fun FieldManualCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.84f)),
        border = BorderStroke(1.dp, HudBorder),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.field_manual_title),
                style = MaterialTheme.typography.labelLarge,
                color = SolarAmber
            )

            ManualIntelRow(
                dotColor = TelemetryMuted,
                title = stringResource(R.string.asteroid_small_title),
                subtitle = stringResource(R.string.asteroid_small_desc)
            )
            ManualIntelRow(
                dotColor = SolarAmber,
                title = stringResource(R.string.asteroid_medium_title),
                subtitle = stringResource(R.string.asteroid_medium_desc)
            )
            ManualIntelRow(
                dotColor = CrimsonAlert,
                title = stringResource(R.string.asteroid_large_title),
                subtitle = stringResource(R.string.asteroid_large_desc)
            )
            ManualIntelRow(
                dotColor = ElectricCyan,
                title = stringResource(R.string.asteroid_prism_title),
                subtitle = stringResource(R.string.asteroid_prism_desc)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PowerUpChip(
                    icon = Icons.Rounded.Shield,
                    label = stringResource(R.string.powerup_shield_name),
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                PowerUpChip(
                    icon = Icons.Rounded.Favorite,
                    label = stringResource(R.string.powerup_repair_name),
                    color = EmeraldRepair,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PowerUpChip(
                    icon = Icons.Rounded.HourglassBottom,
                    label = stringResource(R.string.powerup_chrono_name),
                    color = VioletChrono,
                    modifier = Modifier.weight(1f)
                )
                PowerUpChip(
                    icon = Icons.Rounded.Bolt,
                    label = stringResource(R.string.powerup_nova_name),
                    color = SolarAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ManualIntelRow(
    dotColor: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StarlightWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TelemetryMuted
            )
        }
    }
}

@Composable
private fun PowerUpChip(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudSurfaceElevated,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StarlightWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MissionRunRow(run: MissionRun) {
    val dateLabel = remember(run.createdAt) {
        val date = run.createdAt?.toDate() ?: Date()
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(date)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.8f)),
        border = BorderStroke(1.dp, HudBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${run.score} PTS",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberGlow
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ElectricCyan.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "S${run.levelReached}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = VioletChrono,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${run.powerUpsCaptured}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StarlightWhite
                    )
                }
            }
        }
    }
}
