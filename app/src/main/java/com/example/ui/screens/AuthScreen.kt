package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.StudioAmbientVectorBackdrop
import com.example.ui.components.StudioLiveLinkSvgHero
import com.example.ui.theme.Grid
import com.example.ui.theme.OnSoftNeonGreenTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.UberInk

@Composable
fun AuthScreen(
    pendingDeepLinkCode: String?,
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(Unit) {
        autoSignInJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
        )
    }

    Scaffold(
        containerColor = PureWhite,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            StudioAmbientVectorBackdrop()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Grid.Space20, vertical = Grid.Space16),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Grid.Space16)) {
                    StaggeredEntrance(index = 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Grid.Space8),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_lenslink_mark),
                                    contentDescription = "LensLink logo",
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "LensLink",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = UberInk,
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = SoftNeonGreenTint,
                                border = BorderStroke(Grid.Hairline, SoftNeonGreen.copy(alpha = 0.45f)),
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
                                            .background(SoftNeonGreen)
                                    )
                                    Text(
                                        text = "READY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSoftNeonGreenTint,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    StaggeredEntrance(index = 1) {
                        StudioLiveLinkSvgHero(pendingDeepLinkCode = pendingDeepLinkCode)
                    }

                    StaggeredEntrance(index = 2) {
                        Column(
                            modifier = Modifier.padding(top = Grid.Space4),
                            verticalArrangement = Arrangement.spacedBy(Grid.Space4),
                        ) {
                            Text(
                                text = "Live cam & screen links.",
                                style = MaterialTheme.typography.displaySmall,
                                color = UberInk,
                            )
                            Text(
                                text = "Share with friends or turn a spare phone into CCTV.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    StaggeredEntrance(index = 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Grid.Space12),
                        ) {
                            StudioSvgCapabilityTile(
                                drawableRes = R.drawable.ic_svg_cctv_node,
                                label = "CCTV Cam",
                                modifier = Modifier.weight(1f),
                            )
                            StudioSvgCapabilityTile(
                                drawableRes = R.drawable.ic_svg_friend_cast,
                                label = "Live Cast",
                                modifier = Modifier.weight(1f),
                            )
                            StudioSvgCapabilityTile(
                                drawableRes = R.drawable.ic_svg_shield_clean,
                                label = "Instant Off",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                StaggeredEntrance(index = 4) {
                    Column(
                        modifier = Modifier.padding(top = Grid.Space24),
                        verticalArrangement = Arrangement.spacedBy(Grid.Space12),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (errorMessage != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(Grid.InnerRadius),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(Grid.Space12),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                autoSignInJob?.cancel()
                                autoSignInJob = null
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    onAuthCancelled = { detail ->
                                        isLoading = false
                                        errorMessage = detail
                                    },
                                )
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UberInk,
                                contentColor = PureWhite,
                            ),
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(28.dp),
                                        shape = CircleShape,
                                        color = PureWhite,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_google_g),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.auth_sign_in_google),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = SoftNeonGreen,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Private · Widget-free · Consent-first",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSvgCapabilityTile(
    drawableRes: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(84.dp),
        shape = RoundedCornerShape(16.dp),
        color = PureWhite.copy(alpha = 0.94f),
        border = BorderStroke(Grid.Hairline, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Grid.Space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Grid.Space8, Alignment.CenterVertically),
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = label,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = UberInk,
                maxLines = 1,
            )
        }
    }
}
