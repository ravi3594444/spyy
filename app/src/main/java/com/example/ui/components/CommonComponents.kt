package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.CameraRear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CameraFacing
import com.example.data.InviteLinkHelper
import com.example.data.QualityMode
import com.example.data.SessionMode
import com.example.data.SessionStatus
import com.example.data.StreamSession
import com.example.data.StreamSource
import com.example.streaming.FrameEncoder
import com.example.ui.theme.OnSoftNeonBlueTint
import com.example.ui.theme.OnSoftNeonGreenTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun shareInviteLink(context: Context, session: StreamSession) {
    val shareText = InviteLinkHelper.buildShareMessage(session)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "LensLink: ${session.title}")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Send Link"))
}

fun copyInviteLink(context: Context, session: StreamSession) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = ClipData.newPlainText(
        "LensLink",
        InviteLinkHelper.buildWebShareLink(session.id),
    )
    clipboard?.setPrimaryClip(clip)
}

/**
 * Tactile Uber-style spring press animation for cards & buttons.
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "springPress",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Staggered spring entrance animation for flagship launch polish.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(6) * 45L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                initialOffsetY = { it / 5 },
            ),
    ) {
        content()
    }
}

@Composable
fun UberSheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(34.dp)
            .height(3.5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    )
}

/**
 * Compact circular icon button with accessible 48dp touch target & spring scale.
 */
@Composable
fun CompactIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color = SurfaceMuted,
    iconTint: Color = UberInk,
    visualSize: Dp = 38.dp,
    iconSize: Dp = 18.dp,
    border: BorderStroke? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animBg by animateColorAsState(
        targetValue = if (enabled) containerColor else SurfaceMuted.copy(alpha = 0.45f),
        animationSpec = tween(200),
        label = "iconBg",
    )
    val animTint by animateColorAsState(
        targetValue = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        animationSpec = tween(200),
        label = "iconTint",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .springClickable(enabled = enabled, pressedScale = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(visualSize),
            shape = CircleShape,
            color = animBg,
            border = border,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = animTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/**
 * Compact Uber-style labeled icon circle for control sheets.
 */
@Composable
fun UberActionCircle(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    activeAccent: Color = SoftNeonBlue,
    activeContainer: Color = SoftNeonBlueTint,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> SurfaceMuted.copy(alpha = 0.45f)
            active -> activeContainer
            else -> SurfaceMuted
        },
        animationSpec = tween(220),
        label = "circleBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            active -> activeAccent
            else -> UberInk
        },
        animationSpec = tween(220),
        label = "circleFg",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .springClickable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = containerColor,
            border = if (active && enabled) BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.55f)) else null,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (enabled) UberInk else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LiveStatusBadge(
    status: SessionStatus,
    activeSource: StreamSource = StreamSource.NONE,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseScale",
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseAlpha",
    )

    val (bg, fg, dotColor, label) = when (status) {
        SessionStatus.LIVE -> {
            val suffix = when (activeSource) {
                StreamSource.CAMERA -> " CAM"
                StreamSource.SCREEN -> " SCR"
                StreamSource.NONE -> ""
            }
            BadgeStyle(SoftNeonGreenTint, OnSoftNeonGreenTint, SoftNeonGreen, "LIVE$suffix")
        }
        SessionStatus.WAITING -> BadgeStyle(SoftNeonBlueTint, OnSoftNeonBlueTint, SoftNeonBlue, "WAIT")
        SessionStatus.PAUSED -> BadgeStyle(SoftNeonBlueTint.copy(alpha = 0.7f), OnSoftNeonBlueTint, SoftNeonBlue, "STANDBY")
        SessionStatus.ENDED -> BadgeStyle(SurfaceMuted, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outline, "UNLINKED")
    }

    val shouldPulse = status == SessionStatus.LIVE || status == SessionStatus.WAITING

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (shouldPulse) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                                alpha = pulseAlpha
                            }
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private data class BadgeStyle(
    val bg: Color,
    val fg: Color,
    val dot: Color,
    val label: String,
)

@Composable
fun ModeBadge(
    mode: SessionMode,
    modifier: Modifier = Modifier,
) {
    val isCctv = mode == SessionMode.CCTV
    val fg = if (isCctv) SoftNeonGreenDeep else SoftNeonBlue
    val bg = if (isCctv) SoftNeonGreenTint else SoftNeonBlueTint

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (isCctv) Icons.Rounded.Security else Icons.Rounded.Group,
                contentDescription = mode.label,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = if (isCctv) "CCTV" else "FUN",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun OpticalRadarPulse(
    modifier: Modifier = Modifier,
    primaryColor: Color = SoftNeonBlue,
    secondaryColor: Color = SoftNeonGreen,
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val progress1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "ring1",
    )
    val progress2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "ring2",
    )
    val progress3 by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "ring3",
    )

    Canvas(modifier = modifier) {
        val maxRadius = size.minDimension / 2f
        val p2 = progress2 % 1f
        val p3 = progress3 % 1f
        drawCircle(
            color = primaryColor.copy(alpha = (1f - progress1) * 0.45f),
            radius = maxRadius * progress1,
            style = Stroke(width = 3.5f),
        )
        drawCircle(
            color = secondaryColor.copy(alpha = (1f - p2) * 0.45f),
            radius = maxRadius * p2,
            style = Stroke(width = 3.5f),
        )
        drawCircle(
            color = primaryColor.copy(alpha = (1f - p3) * 0.3f),
            radius = maxRadius * p3,
            style = Stroke(width = 2.5f),
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.14f),
            radius = maxRadius * 0.26f,
        )
        drawCircle(
            color = primaryColor,
            radius = maxRadius * 0.10f,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateLinkBottomSheet(
    initialMode: SessionMode = SessionMode.CCTV,
    defaultQuality: QualityMode = QualityMode.BALANCED,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        mode: SessionMode,
        allowCamera: Boolean,
        allowScreen: Boolean,
        allowMic: Boolean,
        cameraFacing: CameraFacing,
        coverPhotoBase64: String,
        qualityMode: QualityMode,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var title by remember { mutableStateOf("") }
    var allowCamera by remember { mutableStateOf(true) }
    var allowScreen by remember(initialMode) { mutableStateOf(initialMode == SessionMode.FRIEND_FUN) }
    var allowMic by remember { mutableStateOf(true) }
    var cameraFacing by remember { mutableStateOf(CameraFacing.BACK) }
    var selectedQuality by remember(defaultQuality) { mutableStateOf(defaultQuality) }
    var coverPhotoBase64 by remember { mutableStateOf("") }
    var coverPhotoPreview by remember { mutableStateOf<Bitmap?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val encoded = FrameEncoder.encodeCoverPhotoFromUri(context, uri)
                if (!encoded.isNullOrBlank()) {
                    val bmp = FrameEncoder.decodeBase64ToBitmap(encoded)
                    withContext(Dispatchers.Main) {
                        coverPhotoBase64 = encoded
                        coverPhotoPreview = bmp
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        dragHandle = {
            Box(modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                UberSheetHandle()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Configure Link",
                style = MaterialTheme.typography.headlineSmall,
                color = UberInk,
            )

            // Compact Mode Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ModePillOption(
                    icon = Icons.Rounded.Security,
                    title = "CCTV",
                    selected = mode == SessionMode.CCTV,
                    accent = SoftNeonGreenDeep,
                    accentBg = SoftNeonGreenTint,
                    onClick = {
                        mode = SessionMode.CCTV
                        allowCamera = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_cctv_option"),
                )
                ModePillOption(
                    icon = Icons.Rounded.Group,
                    title = "Friend",
                    selected = mode == SessionMode.FRIEND_FUN,
                    accent = SoftNeonBlue,
                    accentBg = SoftNeonBlueTint,
                    onClick = {
                        mode = SessionMode.FRIEND_FUN
                        allowCamera = true
                        allowScreen = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_friend_option"),
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it },
                placeholder = {
                    Text(
                        text = if (mode == SessionMode.CCTV) "Camera name" else "Link name",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_link_title_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SoftNeonBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = SurfaceMuted.copy(alpha = 0.45f),
                ),
            )

            // Zero-Permission Photo Picker Cover Photo Card (shown when friend opens link in browser or app)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .springClickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("pick_cover_photo_button"),
                shape = RoundedCornerShape(14.dp),
                color = SurfaceMuted.copy(alpha = 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (coverPhotoPreview != null) SoftNeonBlue.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        val bmp = coverPhotoPreview
                        if (bmp != null) {
                            val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                            Image(
                                bitmap = imgBmp,
                                contentDescription = "Link cover photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = SoftNeonBlueTint,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "Add link photo",
                                        tint = SoftNeonBlue,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        Column {
                            Text(
                                text = if (coverPhotoPreview != null) "Cover photo attached" else "Add link photo",
                                style = MaterialTheme.typography.titleSmall,
                                color = UberInk,
                            )
                            Text(
                                text = "Shown in browser & app when link opens",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (coverPhotoPreview != null) {
                        CompactIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Remove cover photo",
                            containerColor = PureWhite,
                            iconTint = UberInk,
                            visualSize = 32.dp,
                            iconSize = 15.dp,
                            onClick = {
                                coverPhotoBase64 = ""
                                coverPhotoPreview = null
                            },
                        )
                    }
                }
            }

            // Configurable Permissions: Camera, Screen, Microphone
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompactToggleChip(
                    icon = Icons.Rounded.Videocam,
                    label = "Cam",
                    checked = allowCamera,
                    accent = SoftNeonGreenDeep,
                    accentBg = SoftNeonGreenTint,
                    onToggle = { if (!allowCamera || allowScreen || allowMic) allowCamera = !allowCamera },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_allow_camera"),
                )
                CompactToggleChip(
                    icon = Icons.Rounded.ScreenShare,
                    label = "Screen",
                    checked = allowScreen,
                    accent = SoftNeonBlue,
                    accentBg = SoftNeonBlueTint,
                    onToggle = { if (!allowScreen || allowCamera || allowMic) allowScreen = !allowScreen },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_allow_screen"),
                )
                CompactToggleChip(
                    icon = Icons.Rounded.Mic,
                    label = "Mic",
                    checked = allowMic,
                    accent = SoftNeonGreenDeep,
                    accentBg = SoftNeonGreenTint,
                    onToggle = { if (!allowMic || allowCamera || allowScreen) allowMic = !allowMic },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_allow_mic"),
                )
            }

            // Default Camera Lens Selector (Back vs Front) when Camera is enabled
            AnimatedVisibility(visible = allowCamera) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ModePillOption(
                        icon = Icons.Rounded.CameraRear,
                        title = "Back Cam",
                        selected = cameraFacing == CameraFacing.BACK,
                        accent = SoftNeonGreenDeep,
                        accentBg = SoftNeonGreenTint,
                        onClick = { cameraFacing = CameraFacing.BACK },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camera_lens_back"),
                    )
                    ModePillOption(
                        icon = Icons.Rounded.CameraFront,
                        title = "Front Cam",
                        selected = cameraFacing == CameraFacing.FRONT,
                        accent = SoftNeonBlue,
                        accentBg = SoftNeonBlueTint,
                        onClick = { cameraFacing = CameraFacing.FRONT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camera_lens_front"),
                    )
                }
            }

            // Quality Preset Segmented Selector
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
                        val selected = selectedQuality == quality
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) PureWhite else Color.Transparent,
                            animationSpec = tween(180),
                            label = "createQBg",
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .springClickable(pressedScale = 0.96f) { selectedQuality = quality },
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

            Button(
                onClick = {
                    onCreate(
                        title,
                        mode,
                        allowCamera,
                        allowScreen,
                        allowMic,
                        cameraFacing,
                        coverPhotoBase64,
                        selectedQuality,
                    )
                },
                enabled = !isCreating && (allowCamera || allowScreen || allowMic),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_link_submit_button"),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UberInk,
                    contentColor = PureWhite,
                ),
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = PureWhite,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.create_link_submit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ModePillOption(
    icon: ImageVector,
    title: String,
    selected: Boolean,
    accent: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (selected) accentBg else SurfaceMuted.copy(alpha = 0.5f), tween(200), label = "mBg")
    val borderCol by animateColorAsState(if (selected) accent else Color.Transparent, tween(200), label = "mBdr")

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .springClickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.5.dp, borderCol),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) UberInk else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CompactToggleChip(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    accent: Color,
    accentBg: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (checked) accentBg.copy(alpha = 0.8f) else PureWhite, tween(200), label = "tBg")
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .springClickable(onClick = onToggle),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (checked) UberInk else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
