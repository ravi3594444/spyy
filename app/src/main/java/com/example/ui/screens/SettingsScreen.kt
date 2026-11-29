package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.QualityMode
import com.example.data.UserPreferences
import com.example.ui.components.CompactIconButton
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.springClickable
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCrimson
import com.example.ui.theme.SoftCrimsonTint
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk

@Composable
fun SettingsScreen(
    userEmail: String?,
    preferences: UserPreferences,
    onSavePreferences: (
        displayName: String,
        defaultQuality: QualityMode,
        cctvDimEnabled: Boolean,
        keepAwakeEnabled: Boolean,
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayName by remember(preferences.displayName) { mutableStateOf(preferences.displayName) }
    var defaultQuality by remember(preferences.defaultQuality) { mutableStateOf(preferences.qualityEnum) }
    var cctvDimEnabled by remember(preferences.cctvDimEnabled) { mutableStateOf(preferences.cctvDimEnabled) }
    var keepAwakeEnabled by remember(preferences.keepAwakeEnabled) { mutableStateOf(preferences.keepAwakeEnabled) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StaggeredEntrance(index = 0) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = UberInk,
                )
            }

            // Compact Account Card with Icon Sign-Out
            StaggeredEntrance(index = 1) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = SoftNeonBlueTint,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Account",
                                    tint = SoftNeonBlue,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preferences.displayName.ifBlank { "Host" },
                                style = MaterialTheme.typography.titleMedium,
                                color = UberInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = userEmail ?: "Signed in",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        CompactIconButton(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            containerColor = SoftCrimsonTint,
                            iconTint = SoftCrimson,
                            visualSize = 38.dp,
                            iconSize = 18.dp,
                            onClick = onSignOut,
                            modifier = Modifier.testTag("settings_sign_out_button"),
                        )
                    }
                }
            }

            // Compact Preferences Card
            StaggeredEntrance(index = 2) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 60) displayName = it },
                            placeholder = { Text("Host name", style = MaterialTheme.typography.bodyMedium) },
                            textStyle = MaterialTheme.typography.bodyLarge,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_display_name_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SoftNeonBlue,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = SurfaceMuted.copy(alpha = 0.45f),
                            ),
                        )

                        // Quality Segmented Selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "QUALITY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceMuted,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    QualityMode.entries.forEach { quality ->
                                        val selected = defaultQuality == quality
                                        val chipBg by animateColorAsState(
                                            targetValue = if (selected) PureWhite else Color.Transparent,
                                            animationSpec = tween(180),
                                            label = "setQBg",
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .springClickable(pressedScale = 0.96f) {
                                                    defaultQuality = quality
                                                },
                                            shape = RoundedCornerShape(9.dp),
                                            color = chipBg,
                                            shadowElevation = if (selected) 1.dp else 0.dp,
                                        ) {
                                            Text(
                                                text = quality.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) UberInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                modifier = Modifier.padding(vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        CompactSwitchRow(
                            icon = Icons.Rounded.Brightness2,
                            label = "CCTV Auto-Dim",
                            checked = cctvDimEnabled,
                            accent = SoftNeonGreen,
                            onCheckedChange = { cctvDimEnabled = it },
                            switchTestTag = "settings_cctv_dim_switch",
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        CompactSwitchRow(
                            icon = Icons.Rounded.PhonelinkLock,
                            label = "Keep Awake",
                            checked = keepAwakeEnabled,
                            accent = SoftNeonBlue,
                            onCheckedChange = { keepAwakeEnabled = it },
                            switchTestTag = "settings_keep_awake_switch",
                        )

                        Button(
                            onClick = {
                                onSavePreferences(
                                    displayName,
                                    defaultQuality,
                                    cctvDimEnabled,
                                    keepAwakeEnabled,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UberInk,
                                contentColor = PureWhite,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Minimal 1-line Privacy Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = SoftNeonGreenDeep,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Widget-free · Consent-first",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CompactSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = UberInk,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = accent,
            ),
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}
