package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SessionMode
import com.example.data.SessionStatus
import com.example.data.StreamSession
import com.example.data.UiState
import com.example.streaming.FrameEncoder
import com.example.ui.components.CompactIconButton
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.ModeBadge
import com.example.ui.components.OpticalRadarPulse
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.copyInviteLink
import com.example.ui.components.shareInviteLink
import com.example.ui.components.springClickable
import com.example.ui.theme.Grid
import com.example.ui.theme.OnSoftNeonBlueTint
import com.example.ui.theme.OnSoftNeonGreenTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCrimson
import com.example.ui.theme.SoftCrimsonTint
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk
import com.example.ui.theme.ViewportObsidian
import com.example.viewmodel.DecodedLiveFrame

private enum class DashboardFilter(val label: String) {
    ALL("All"),
    LIVE("Active"),
    CCTV("CCTV"),
    FRIENDS("Friends"),
}

@Composable
fun MonitorDashboardScreen(
    sessionsState: UiState<List<StreamSession>>,
    liveFramesBySession: Map<String, DecodedLiveFrame>,
    currentUserId: String,
    onCreateLinkClick: (SessionMode) -> Unit,
    onOpenViewer: (StreamSession) -> Unit,
    onToggleStandby: (StreamSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onLinkCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(DashboardFilter.ALL) }
    var multiGridMode by remember { mutableStateOf(true) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (sessionsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = SoftNeonBlue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(Grid.Space24),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Grid.Space8),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Error",
                        tint = SoftCrimson,
                        modifier = Modifier.size(32.dp),
                    )
                    Text("Sync error", style = MaterialTheme.typography.titleLarge, color = UberInk)
                    Text(
                        text = sessionsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is UiState.Success -> {
                val allSessions = sessionsState.data
                val filteredSessions = remember(allSessions, selectedFilter) {
                    when (selectedFilter) {
                        DashboardFilter.ALL -> allSessions
                        DashboardFilter.LIVE -> allSessions.filter {
                            it.statusEnum == SessionStatus.LIVE ||
                                it.statusEnum == SessionStatus.PAUSED ||
                                it.statusEnum == SessionStatus.WAITING
                        }
                        DashboardFilter.CCTV -> allSessions.filter { it.modeEnum == SessionMode.CCTV }
                        DashboardFilter.FRIENDS -> allSessions.filter { it.modeEnum == SessionMode.FRIEND_FUN }
                    }
                }

                val liveCount = allSessions.count { it.statusEnum == SessionStatus.LIVE }
                val standbyCount = allSessions.count { it.statusEnum == SessionStatus.PAUSED }
                val gridRows = remember(filteredSessions) { filteredSessions.chunked(2) }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(
                        start = Grid.Space16,
                        end = Grid.Space16,
                        top = Grid.Space16,
                        bottom = Grid.Space24,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Grid.Space12),
                ) {
                    // Branded Top App Bar with Multi-Stream Grid Toggle
                    item(key = "header") {
                        StaggeredEntrance(index = 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Grid.Space8),
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_lenslink_mark),
                                        contentDescription = "LensLink",
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = "LensLink",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = UberInk,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (allSessions.isNotEmpty()) {
                                        CompactIconButton(
                                            icon = if (multiGridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                            contentDescription = if (multiGridMode) "Switch to list view" else "Switch to multi-mobile grid",
                                            containerColor = PureWhite,
                                            iconTint = UberInk,
                                            visualSize = 34.dp,
                                            iconSize = 17.dp,
                                            border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
                                            onClick = { multiGridMode = !multiGridMode },
                                            modifier = Modifier.testTag("toggle_multigrid_button"),
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = when {
                                            liveCount > 0 -> SoftNeonGreenTint
                                            standbyCount > 0 -> SoftNeonBlueTint
                                            else -> PureWhite
                                        },
                                        border = BorderStroke(
                                            Grid.Hairline,
                                            when {
                                                liveCount > 0 -> SoftNeonGreen.copy(alpha = 0.55f)
                                                standbyCount > 0 -> SoftNeonBlue.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            },
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            liveCount > 0 -> SoftNeonGreen
                                                            standbyCount > 0 -> SoftNeonBlue
                                                            else -> MaterialTheme.colorScheme.outline
                                                        }
                                                    )
                                            )
                                            Text(
                                                text = when {
                                                    liveCount > 0 -> "$liveCount LIVE"
                                                    standbyCount > 0 -> "$standbyCount CACHED"
                                                    else -> "READY"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    liveCount > 0 -> OnSoftNeonGreenTint
                                                    standbyCount > 0 -> OnSoftNeonBlueTint
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Uber-Style Primary Action Pill Bar
                    item(key = "uber_bar") {
                        StaggeredEntrance(index = 1) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .springClickable { onCreateLinkClick(SessionMode.CCTV) }
                                    .testTag("uber_create_link_bar"),
                                shape = RoundedCornerShape(18.dp),
                                color = PureWhite,
                                border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 1.5.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Grid.Space12, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Grid.Space12),
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(36.dp),
                                            shape = CircleShape,
                                            color = SoftNeonBlueTint,
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AddLink,
                                                    contentDescription = "New link",
                                                    tint = SoftNeonBlue,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Create live link",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = UberInk,
                                        )
                                    }

                                    Surface(
                                        modifier = Modifier.size(34.dp),
                                        shape = CircleShape,
                                        color = UberInk,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Create",
                                                tint = SoftNeonGreen,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2-Column Studio SVG Bento Quick-Launch Grid
                    item(key = "shortcuts") {
                        StaggeredEntrance(index = 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Grid.Space12),
                            ) {
                                BentoSvgQuickTile(
                                    drawableRes = R.drawable.ic_svg_cctv_node,
                                    title = "CCTV",
                                    accentColor = SoftNeonGreen,
                                    onClick = { onCreateLinkClick(SessionMode.CCTV) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("shortcut_cctv"),
                                )
                                BentoSvgQuickTile(
                                    drawableRes = R.drawable.ic_svg_friend_cast,
                                    title = "Friend",
                                    accentColor = SoftNeonBlue,
                                    onClick = { onCreateLinkClick(SessionMode.FRIEND_FUN) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("shortcut_friend"),
                                )
                            }
                        }
                    }

                    // Compact Filter Chips
                    if (allSessions.isNotEmpty()) {
                        item(key = "filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(Grid.Space8),
                            ) {
                                DashboardFilter.entries.forEach { filter ->
                                    val isSelected = selectedFilter == filter
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedFilter = filter },
                                        label = {
                                            Text(
                                                text = filter.label,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        },
                                        shape = CircleShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = PureWhite,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            selectedContainerColor = UberInk,
                                            selectedLabelColor = PureWhite,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                                            selectedBorderColor = UberInk,
                                        ),
                                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Empty State OR Multi-Mobile Live Stream Wall OR Compact List Cards
                    if (filteredSessions.isEmpty()) {
                        item(key = "empty") {
                            StaggeredEntrance(index = 3) {
                                StudioEmptyMonitorCard(
                                    hasAnySessions = allSessions.isNotEmpty(),
                                    onCreateClick = { onCreateLinkClick(SessionMode.CCTV) },
                                )
                            }
                        }
                    } else if (multiGridMode && filteredSessions.size > 1) {
                        items(
                            items = gridRows,
                            key = { row -> row.joinToString("_") { it.id } },
                        ) { rowSessions ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(),
                                horizontalArrangement = Arrangement.spacedBy(Grid.Space12),
                            ) {
                                rowSessions.forEach { session ->
                                    MultiMobileStreamTile(
                                        session = session,
                                        liveFrame = liveFramesBySession[session.id],
                                        onWatch = { onOpenViewer(session) },
                                        onToggleStandby = { onToggleStandby(session) },
                                        onShare = { shareInviteLink(context, session) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowSessions.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            SessionMonitorCard(
                                session = session,
                                liveFrame = liveFramesBySession[session.id],
                                isHost = session.hostUid == currentUserId,
                                onWatch = { onOpenViewer(session) },
                                onShare = { shareInviteLink(context, session) },
                                onCopy = {
                                    copyInviteLink(context, session)
                                    onLinkCopied()
                                },
                                onToggleStandby = { onToggleStandby(session) },
                                onDelete = { onDeleteSession(session.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiMobileStreamTile(
    session: StreamSession,
    liveFrame: DecodedLiveFrame?,
    onWatch: () -> Unit,
    onToggleStandby: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLive = session.statusEnum == SessionStatus.LIVE
    val isPaused = session.statusEnum == SessionStatus.PAUSED
    val canToggleStandby = isLive || isPaused
    val coverBitmap = remember(session.coverPhotoBase64) {
        if (session.coverPhotoBase64.isNotBlank()) {
            FrameEncoder.decodeBase64ToBitmap(session.coverPhotoBase64)
        } else {
            null
        }
    }
    val displayBitmap = if (isLive && liveFrame?.bitmap != null) liveFrame.bitmap else coverBitmap

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(Grid.CardRadius))
            .springClickable(pressedScale = 0.97f, onClick = onWatch)
            .testTag("multi_tile_${session.id}"),
        shape = RoundedCornerShape(Grid.CardRadius),
        color = PureWhite,
        border = BorderStroke(
            width = if (isLive) 1.35.dp else Grid.Hairline,
            color = when {
                isLive -> SoftNeonGreen.copy(alpha = 0.72f)
                isPaused -> SoftNeonBlue.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        shadowElevation = if (isLive) 2.5.dp else 1.dp,
    ) {
        Column {
            // Live Feed / Cover Photo Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 4.2f)
                    .background(if (displayBitmap != null) ViewportObsidian else SurfaceMuted.copy(alpha = 0.6f)),
            ) {
                if (displayBitmap != null) {
                    val img = remember(displayBitmap) { displayBitmap.asImageBitmap() }
                    Image(
                        bitmap = img,
                        contentDescription = session.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (!isLive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f))
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        OpticalRadarPulse(
                            modifier = Modifier.size(54.dp),
                            primaryColor = if (isPaused) SoftNeonBlue else SoftNeonBlue,
                            secondaryColor = SoftNeonGreen,
                        )
                    }
                }

                // Top Status + Mic Indicators
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent)
                            )
                        )
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveStatusBadge(
                        status = session.statusEnum,
                        activeSource = session.activeSourceEnum,
                    )
                    if (session.allowMic && session.micGranted && isLive) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Mic live",
                                tint = SoftNeonGreen,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(12.dp),
                            )
                        }
                    }
                }

                if (isPaused) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = "CACHED · TAP WAKE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Compact Tile Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = UberInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = session.senderDeviceName.ifBlank { session.id },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (canToggleStandby) {
                    CompactIconButton(
                        icon = Icons.Rounded.PowerSettingsNew,
                        contentDescription = if (isPaused) "Wake stream" else "Standby off",
                        containerColor = if (isPaused) SoftNeonGreenTint else SoftCrimsonTint,
                        iconTint = if (isPaused) SoftNeonGreenDeep else SoftCrimson,
                        visualSize = 32.dp,
                        iconSize = 15.dp,
                        onClick = onToggleStandby,
                        modifier = Modifier.testTag("tile_power_${session.id}"),
                    )
                } else if (session.statusEnum == SessionStatus.WAITING) {
                    CompactIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share link",
                        containerColor = SoftNeonBlueTint,
                        iconTint = OnSoftNeonBlueTint,
                        visualSize = 32.dp,
                        iconSize = 15.dp,
                        onClick = onShare,
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoSvgQuickTile(
    drawableRes: Int,
    title: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(18.dp))
            .springClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Grid.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = title,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = UberInk,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Composable
private fun StudioEmptyMonitorCard(
    hasAnySessions: Boolean,
    onCreateClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Grid.CardRadius),
        color = PureWhite,
        border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Grid.Space20, vertical = Grid.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Grid.Space16),
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                OpticalRadarPulse(
                    modifier = Modifier.fillMaxSize(),
                    primaryColor = SoftNeonBlue,
                    secondaryColor = SoftNeonGreen,
                )
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = PureWhite,
                    shadowElevation = 3.dp,
                    border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_lenslink_mark),
                            contentDescription = "No feeds",
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            Text(
                text = if (hasAnySessions) "No feeds in filter" else "No active feeds",
                style = MaterialTheme.typography.titleLarge,
                color = UberInk,
            )

            Button(
                onClick = onCreateClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_create_link_button"),
                shape = RoundedCornerShape(Grid.InnerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UberInk,
                    contentColor = PureWhite,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddLink,
                    contentDescription = null,
                    tint = SoftNeonGreen,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Grid.Space8))
                Text(
                    text = "New Link",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SessionMonitorCard(
    session: StreamSession,
    liveFrame: DecodedLiveFrame?,
    isHost: Boolean,
    onWatch: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onToggleStandby: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnded = session.statusEnum == SessionStatus.ENDED
    val isLive = session.statusEnum == SessionStatus.LIVE
    val isPaused = session.statusEnum == SessionStatus.PAUSED
    val accentRailColor = when (session.statusEnum) {
        SessionStatus.LIVE -> SoftNeonGreen
        SessionStatus.WAITING -> SoftNeonBlue
        SessionStatus.PAUSED -> SoftNeonBlue.copy(alpha = 0.65f)
        SessionStatus.ENDED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    val coverBitmap = remember(session.coverPhotoBase64) {
        if (session.coverPhotoBase64.isNotBlank()) {
            FrameEncoder.decodeBase64ToBitmap(session.coverPhotoBase64)
        } else {
            null
        }
    }
    val thumbBitmap = if (isLive && liveFrame?.bitmap != null) liveFrame.bitmap else coverBitmap

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Grid.CardRadius))
            .springClickable(pressedScale = 0.985f, onClick = onWatch)
            .testTag("session_card_${session.id}"),
        shape = RoundedCornerShape(Grid.CardRadius),
        color = PureWhite,
        border = BorderStroke(
            width = if (isLive) 1.25.dp else Grid.Hairline,
            color = if (isLive) SoftNeonGreen.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        shadowElevation = if (isLive) 2.dp else 0.75.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Grid.Space16, vertical = Grid.Space12),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Tier 1: Accent Rail + Optional Live/Cover Thumb + Title + Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (thumbBitmap != null) {
                        val img = remember(thumbBitmap) { thumbBitmap.asImageBitmap() }
                        Image(
                            bitmap = img,
                            contentDescription = session.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(accentRailColor)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = UberInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(session.senderDeviceName.ifBlank { session.id })
                                if (session.allowMic) append(" · Mic")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LiveStatusBadge(status = session.statusEnum, activeSource = session.activeSourceEnum)
                    ModeBadge(mode = session.modeEnum)
                }
            }

            HorizontalDivider(
                thickness = Grid.Hairline,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // Tier 2: Compact Action Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .springClickable(onClick = onWatch)
                        .testTag("watch_session_${session.id}"),
                    shape = CircleShape,
                    color = if (isLive) SoftNeonBlue else UberInk,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Watch",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = when {
                                isLive -> "Live"
                                isPaused -> "Cached"
                                else -> "Open"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!isEnded) {
                        CompactIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share link",
                            containerColor = SoftNeonBlueTint,
                            iconTint = OnSoftNeonBlueTint,
                            visualSize = 36.dp,
                            iconSize = 16.dp,
                            onClick = onShare,
                            modifier = Modifier.testTag("share_code_${session.id}"),
                        )
                        CompactIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy link",
                            containerColor = SurfaceMuted,
                            iconTint = UberInk,
                            visualSize = 36.dp,
                            iconSize = 16.dp,
                            onClick = onCopy,
                            modifier = Modifier.testTag("copy_code_${session.id}"),
                        )
                        if (isLive || isPaused) {
                            CompactIconButton(
                                icon = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (isPaused) "Wake stream" else "Standby off",
                                containerColor = if (isPaused) SoftNeonGreenTint else SoftCrimsonTint,
                                iconTint = if (isPaused) SoftNeonGreenDeep else SoftCrimson,
                                visualSize = 36.dp,
                                iconSize = 16.dp,
                                onClick = onToggleStandby,
                                modifier = Modifier.testTag("turn_off_${session.id}"),
                            )
                        }
                    }
                    if (isHost) {
                        CompactIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete",
                            containerColor = Color.Transparent,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            visualSize = 36.dp,
                            iconSize = 17.dp,
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_session_${session.id}"),
                        )
                    }
                }
            }
        }
    }
}
