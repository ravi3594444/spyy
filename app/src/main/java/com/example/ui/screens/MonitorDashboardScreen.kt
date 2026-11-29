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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk

private enum class DashboardFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    CCTV("CCTV"),
    FRIENDS("Friends"),
}

@Composable
fun MonitorDashboardScreen(
    sessionsState: UiState<List<StreamSession>>,
    currentUserId: String,
    onCreateLinkClick: (SessionMode) -> Unit,
    onOpenViewer: (StreamSession) -> Unit,
    onEndSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onLinkCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(DashboardFilter.ALL) }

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
                            it.statusEnum == SessionStatus.LIVE || it.statusEnum == SessionStatus.WAITING
                        }
                        DashboardFilter.CCTV -> allSessions.filter { it.modeEnum == SessionMode.CCTV }
                        DashboardFilter.FRIENDS -> allSessions.filter { it.modeEnum == SessionMode.FRIEND_FUN }
                    }
                }

                val liveCount = allSessions.count { it.statusEnum == SessionStatus.LIVE }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(
                        start = Grid.Space16,
                        end = Grid.Space16,
                        top = Grid.Space16,
                        bottom = Grid.Space24,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Grid.Space12),
                ) {
                    // Branded Top App Bar (8dp grid)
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

                                Surface(
                                    shape = CircleShape,
                                    color = if (liveCount > 0) SoftNeonGreenTint else PureWhite,
                                    border = BorderStroke(
                                        Grid.Hairline,
                                        if (liveCount > 0) SoftNeonGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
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
                                                .background(if (liveCount > 0) SoftNeonGreen else MaterialTheme.colorScheme.outline)
                                        )
                                        Text(
                                            text = if (liveCount > 0) "$liveCount LIVE" else "READY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (liveCount > 0) OnSoftNeonGreenTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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

                    // Unified Studio Vector Empty State OR Pro Feed Cards
                    if (filteredSessions.isEmpty()) {
                        item(key = "empty") {
                            StaggeredEntrance(index = 3) {
                                StudioEmptyMonitorCard(
                                    hasAnySessions = allSessions.isNotEmpty(),
                                    onCreateClick = { onCreateLinkClick(SessionMode.CCTV) },
                                )
                            }
                        }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            SessionMonitorCard(
                                session = session,
                                isHost = session.hostUid == currentUserId,
                                onWatch = { onOpenViewer(session) },
                                onShare = { shareInviteLink(context, session) },
                                onCopy = {
                                    copyInviteLink(context, session)
                                    onLinkCopied()
                                },
                                onTurnOff = { onEndSession(session.id) },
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
    isHost: Boolean,
    onWatch: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onTurnOff: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnded = session.statusEnum == SessionStatus.ENDED
    val isLive = session.statusEnum == SessionStatus.LIVE
    val accentRailColor = when (session.statusEnum) {
        SessionStatus.LIVE -> SoftNeonGreen
        SessionStatus.WAITING -> SoftNeonBlue
        SessionStatus.PAUSED -> SoftNeonBlue.copy(alpha = 0.45f)
        SessionStatus.ENDED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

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
            // Tier 1: Accent Rail + Title/Code + Telemetry Badges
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
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(accentRailColor)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.titleLarge,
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
                            text = if (isLive) "Live" else "Open",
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
                        CompactIconButton(
                            icon = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Turn off",
                            containerColor = SoftCrimsonTint,
                            iconTint = SoftCrimson,
                            visualSize = 36.dp,
                            iconSize = 16.dp,
                            onClick = onTurnOff,
                            modifier = Modifier.testTag("turn_off_${session.id}"),
                        )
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
